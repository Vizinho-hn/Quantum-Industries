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
    /** Places of the panel, shared by the slots and the drawing. */
    public static final class Layout {
        public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
        public static final int STEAM_X = 22, STEAM_Y = 22, STEAM_W = 24, STEAM_H = 44, STEAM_TEXT_X = 9, STEAM_TEXT_Y = 70, STEAM_TEXT_W = 50;
        public static final int RATE_X = 60, RATE_Y = 24, RATE_W = 50;
        public static final int PROGRESS_X = 60, PROGRESS_Y = 35, PROGRESS_W = 50, PROGRESS_H = 18;
        public static final int SPEED_X = 114, SPEED_Y = 28, SPEED_W = 58, POWER_X = 114, POWER_Y = 39, POWER_W = 58;
        public static final int SLOWER_X = 114, SLOWER_Y = 52, SLOWER_W = 14, SLOWER_H = 14, FASTER_X = 158, FASTER_Y = 52, FASTER_W = 14, FASTER_H = 14;
        public static final int LIMIT_X = 129, LIMIT_Y = 55, LIMIT_W = 28, LIMIT_TEXT_X = 114, LIMIT_TEXT_Y = 70, LIMIT_TEXT_W = 58;
        public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
        public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
        public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;

        private Layout() {}
    }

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
        for (int i = 0; i < 36; i++)
            addSlot(carried(inventory, (i + 9) % 36, Layout.INVENTORY_X + i % 9 * 18,
                    i < 27 ? Layout.INVENTORY_Y + i / 9 * 18 : Layout.HOTBAR_Y));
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
