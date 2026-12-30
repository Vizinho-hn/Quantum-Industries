package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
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

public final class SteamBoilerMenu extends SteamMachineMenu {
    /** Places of the panel, shared by the slots and the drawing. */
    public static final class Layout {
        public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
        public static final int WATER_X = 22, WATER_Y = 22, WATER_W = 24, WATER_H = 44, STEAM_X = 134, STEAM_Y = 22, STEAM_W = 24, STEAM_H = 44;
        public static final int WATER_TEXT_X = 9, WATER_TEXT_Y = 70, WATER_TEXT_W = 50, STEAM_TEXT_X = 121, STEAM_TEXT_Y = 70, STEAM_TEXT_W = 50;
        public static final int RATE_X = 62, RATE_Y = 20, RATE_W = 56;
        public static final int PROGRESS_X = 65, PROGRESS_Y = 30, PROGRESS_W = 50, PROGRESS_H = 18;
        public static final int FUEL_X = 82, FUEL_Y = 55;
        public static final int FLAME_X = 101, FLAME_Y = 53, FLAME_W = 13, FLAME_H = 14;
        public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
        public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
        public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;

        private Layout() {}
    }

    private static final int FUEL_SLOT = 0, DATA_COUNT = 8;
    private static final int PLAYER_START = 1;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final SteamBoilerBlockEntity boiler;

    public SteamBoilerMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.STEAM_BOILER_MENU.get(), id, pos);
        var level = inventory.player.level();
        access = ContainerLevelAccess.create(level, pos);
        var machine = !level.isClientSide() && level.getBlockEntity(pos) instanceof SteamBoilerBlockEntity b
                ? b : null;
        boiler = machine;
        var fuel = machine == null ? new SimpleContainer(1) : machine.fuelContainer();
        addSlot(new Slot(fuel, FUEL_SLOT, Layout.FUEL_X, Layout.FUEL_Y) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) {
                return SteamBoilerBlockEntity.isFuel(stack);
            }
        });
        for (int i = 0; i < 36; i++)
            addSlot(carried(inventory, (i + 9) % 36, Layout.INVENTORY_X + i % 9 * 18,
                    i < 27 ? Layout.INVENTORY_Y + i / 9 * 18 : Layout.HOTBAR_Y));
        data = machine == null ? new SimpleContainerData(DATA_COUNT) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.storedFluid();
                    case 1 -> machine.steam();
                    case 2 -> machine.fuelCount();
                    case 3 -> machine.burnTicks();
                    case 4 -> machine.statusState().ordinal();
                    case 5 -> machine.outletPressureKpa();
                    case 6 -> machine.productionRate();
                    case 7 -> machine.lastExport();
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA_COUNT; }
        };
        addDataSlots(data);
    }

    public int value(int index) { return data.get(index); }
    public int water() { return data.get(0); }
    public int steam() { return data.get(1); }
    public int fuel() { return data.get(2); }
    public int burnTicks() { return data.get(3); }
    public int pressure() { return data.get(5); }
    public int production() { return data.get(6); }
    public int exported() { return data.get(7); }
    public int fuelTicks() { return burnTicks() + fuel() * SteamBoilerBlockEntity.BURN_TICKS; }
    public int remainingTicks() {
        return Math.min(fuelTicks(), water() / SteamBoilerBlockEntity.WATER_PER_TICK);
    }

    @Override public boolean stillValid(Player player) {
        return canUseMachine(player, boiler) && stillValid(access, player, ModBlocks.STEAM_BOILER.get());
    }

    @Override public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
        if (showingFaces) return moveWithinInventory(player, slotIndex);
        Slot slot = getSlot(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        boolean moved;
        if (slotIndex == FUEL_SLOT) {
            moved = moveItemStackTo(stack, PLAYER_START, slots.size(), true);
        } else if (SteamBoilerBlockEntity.isFuel(stack)) {
            moved = moveItemStackTo(stack, FUEL_SLOT, FUEL_SLOT + 1, false);
        } else {
            return ItemStack.EMPTY;
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
