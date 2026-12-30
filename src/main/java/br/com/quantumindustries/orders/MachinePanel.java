package br.com.quantumindustries.orders;

import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Server-only access to the actual upgrade slots and native screens of linked machines. */
public record MachinePanel(QuantumComputer desk, BlockEntity machine) {
    public interface Holder { void qiAttach(MachinePanel panel); }

    public boolean valid(ServerPlayer player) {
        var level = player.level();
        var pos = machine.getBlockPos();
        var base = desk.getBlockPos();
        return desk.canUse(player) && level.hasChunkAt(base) && level.getBlockEntity(base) == desk
                && level.hasChunkAt(pos) && level.getBlockEntity(pos) == machine && !machine.isRemoved()
                && !desk.hasLineJob(pos) && MachineReceiver.reachable(machine, player, pos.distSqr(base))
                && desk.boosts().connected(player, machine)
                && (!mek() || MekPanel.allowed(player, machine));
    }

    private boolean mek() {
        return BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()).getNamespace().equals("mekanism");
    }

    public boolean open(ServerPlayer player) {
        if (!valid(player)) return false;
        var previous = player.containerMenu;
        if (mek()) {
            if (!MekPanel.open(player, machine)) return false;
        } else if (!(machine instanceof MenuProvider provider)
                || player.openMenu(provider, machine.getBlockPos()).isEmpty()) return false;
        if (previous == player.containerMenu) return false;
        if (player.containerMenu instanceof Holder holder) {
            holder.qiAttach(this);
            return true;
        }
        player.closeContainer();
        return false;
    }

    public boolean install(ServerPlayer player, boolean speed) {
        if (!valid(player)) return false;
        var level = player.level();
        var net = WorkshopNetwork.scan(level, desk.getBlockPos());
        if (net.conflict() || net.oversized()) return false;
        var stock = new LineStock(level, player, desk, net);
        var local = stock.snapshot();
        String name = mek() ? "mekanism:upgrade_" + (speed ? "speed" : "energy")
                : "energizedpower:" + (speed ? "speed" : "energy_efficiency") + "_upgrade_module_";
        for (int source = 0; source < 2; source++) {
            for (int tier = mek() ? 1 : 8; tier > 0; tier--) {
                var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(mek() ? name : name + tier));
                if (item == Items.AIR) continue;
                var one = new ItemStack(item);
                if (source == 0 && local.stream().noneMatch(st -> ItemStack.isSameItemSameComponents(st, one))) continue;
                var insert = mek() ? MekPanel.insertion(machine, one, speed) : Power.insertion(machine, one);
                if (insert == null) continue;
                if (source == 0) {
                    if (!stock.submit(List.of(one), insert)) return false;
                } else {
                    if (TerminalLink.extract(player, desk, item, 1) != 1) continue;
                    if (!insert.getAsBoolean()) {
                        if (TerminalLink.insert(player, desk, item, 1) != 1) player.getInventory().placeItemBackInInventory(one);
                        return false;
                    }
                }
                player.sendOverlayMessage(Component.translatable("gui.quantumindustries.qui.terminal.hardware.sent", one.getHoverName()));
                return true;
            }
        }
        return false;
    }

    private static final class Power {
        static BooleanSupplier insertion(BlockEntity machine, ItemStack one) {
            if (!(machine instanceof me.jddev0.ep.block.entity.base.UpgradableInventoryEnergyStorageBlockEntity<?,?> device))
                return null;
            var inv = device.getUpgradeModuleInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (!inv.getItem(i).isEmpty() || !inv.canPlaceItem(i, one)) continue;
                int slot = i;
                return () -> {
                    if (machine.isRemoved() || !inv.getItem(slot).isEmpty() || !inv.canPlaceItem(slot, one)) return false;
                    inv.setItem(slot, one.copy());
                    machine.setChanged();
                    return true;
                };
            }
            return null;
        }
    }
}
