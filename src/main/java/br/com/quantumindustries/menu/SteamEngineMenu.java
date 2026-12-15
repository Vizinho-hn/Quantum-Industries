package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.mechanical.StopReason;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class SteamEngineMenu extends SteamMachineMenu {
    public static final int RPM_DOWN = 121, RPM_UP = 122;
    public static final int RPM_STEP = 10;
    private static final int DATA_COUNT = 10;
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
        data = machine == null ? new SimpleContainerData(DATA_COUNT) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.steamReserve();
                    case 1 -> (int) Math.round(machine.rpm() * 10);
                    case 2 -> machine.isEnabled() ? 1 : 0;
                    case 3 -> machine.inletPressureKpa();
                    case 4 -> machine.sourceCapacity();
                    case 5 -> machine.rpmMax();
                    case 6 -> machine.throttled() ? 1 : 0;
                    case 7 -> machine.stopReason().ordinal();
                    case 8 -> machine.lastSteamDebit();
                    case 9 -> (int) Math.round(machine.effectiveRpmLimit() * 10);
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA_COUNT; }
        };
        addDataSlots(data);
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inventory, (i + 9) % 36, 128 + i % 9 * 18,
                    i < 27 ? 200 + i / 9 * 18 : 258));
        }
    }

    public int value(int index) { return data.get(index); }
    public int reserve() { return data.get(0); }
    public int rpmTenths() { return data.get(1); }
    public boolean enabled() { return data.get(2) != 0; }
    public int pressure() { return data.get(3); }
    public int capacity() { return data.get(4); }
    public int governor() { return data.get(5); }
    public boolean throttled() { return data.get(6) != 0; }
    public StopReason stopReason() {
        var reasons = StopReason.values();
        int id = data.get(7);
        return id < 0 || id >= reasons.length ? StopReason.NONE : reasons[id];
    }
    public int consumed() { return data.get(8); }
    public int limitTenths() { return data.get(9); }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (id != RPM_DOWN && id != RPM_UP) return super.clickMenuButton(player, id);
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)) return false;
        engine.setRpmMax(engine.rpmMax() + (id == RPM_UP ? RPM_STEP : -RPM_STEP));
        return true;
    }

    @Override public boolean stillValid(Player player) {
        return canUseMachine(player, engine) && stillValid(access, player, ModBlocks.STEAM_ENGINE.get());
    }

    @Override public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }
}
