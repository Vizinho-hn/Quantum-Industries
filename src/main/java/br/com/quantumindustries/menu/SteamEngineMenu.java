package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class SteamEngineMenu extends PortConfigurationMenu {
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
        data = new ContainerData() {
            @Override public int get(int index) {
                if (machine == null) return 0;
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

    @Override public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.STEAM_ENGINE.get());
    }

    @Override public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }
}
