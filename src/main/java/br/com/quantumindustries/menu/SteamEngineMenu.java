package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class SteamEngineMenu extends PortConfigurationMenu {
    public static final int RPM_DOWN = 121, RPM_UP = 122;
    public static final int RPM_STEP = 10;
    private static final int PLAYER_START = 0;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final RotaryConversionBlockEntity engine;

    public SteamEngineMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.STEAM_ENGINE_MENU.get(), id, pos);
        var level = inventory.player.level();
        access = ContainerLevelAccess.create(level, pos);
        var machine = !level.isClientSide() && level.getBlockEntity(pos) instanceof RotaryConversionBlockEntity e
                ? e : null;
        engine = machine;
        data = machine == null ? new SimpleContainerData(6) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.steamReserve();
                    case 1 -> (int) Math.round(machine.rpm());
                    case 2 -> machine.isEnabled() ? 1 : 0;
                    case 3 -> machine.rotorHeat();
                    case 4 -> machine.field();
                    case 5 -> machine.rpmMax();
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return 6; }
        };
        addDataSlots(data);
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inventory, (i + 9) % 36, 128 + i % 9 * 18,
                    i < 27 ? 200 + i / 9 * 18 : 258));
        }
    }

    public int value(int index) { return data.get(index); }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (id != RPM_DOWN && id != RPM_UP) return super.clickMenuButton(player, id);
        if (!(player instanceof ServerPlayer operator) || player.containerMenu != this || !stillValid(player)) return false;
        if (!(operator.level() instanceof ServerLevel level) || !level.mayInteract(operator, position)
                || !(level.getBlockEntity(position) instanceof RotaryConversionBlockEntity steamEngine)) return false;
        steamEngine.setRpmMax(steamEngine.rpmMax() + (id == RPM_UP ? RPM_STEP : -RPM_STEP));
        return true;
    }

    @Override public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.STEAM_ENGINE.get());
    }

    @Override public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }
}
