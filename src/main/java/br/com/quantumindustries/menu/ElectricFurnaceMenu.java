package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.OperatingState;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class ElectricFurnaceMenu extends PortConfigurationMenu {
    private static final int DATA_COUNT = 22;

    /** Places of the panel, shared by the slots and the drawing. Areas without a height hold one line of text. */
    public static final class Layout {
        public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
        public static final int INPUT_X = 45, INPUT_Y = 41, OUTPUT_X = 127, OUTPUT_Y = 41, HEATER_X = 86, HEATER_Y = 61;
        public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
        public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
        public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;
        public static final int PROGRESS_X = 69, PROGRESS_Y = 40, PROGRESS_W = 50, PROGRESS_H = 18;
        public static final int TEMPERATURE_X = 74, TEMPERATURE_Y = 27, TEMPERATURE_W = 60;
        public static final int ENERGY_X = 9, ENERGY_Y = 22, ENERGY_W = 11, ENERGY_H = 44;
        public static final int RATE_X = 9, RATE_Y = 69, RATE_W = 60;

        private Layout() {}
    }

    private final ContainerLevelAccess access;
    private final ElectricFurnaceBlockEntity furnace;
    private final ContainerData data;

    public ElectricFurnaceMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.ELECTRIC_FURNACE_MENU.get(), id, pos);
        Player player = inventory.player;
        access = ContainerLevelAccess.create(player.level(), pos);
        furnace = player.level() instanceof ServerLevel server
                && server.hasChunkAt(pos) && server.getBlockEntity(pos) instanceof ElectricFurnaceBlockEntity entity ? entity : null;
        var items = furnace == null ? new SimpleContainer(ElectricFurnaceBlockEntity.SLOT_COUNT) : furnace.menuInventory();
        data = furnace == null ? new SimpleContainerData(DATA_COUNT) : new ContainerData() {
            @Override
            public int get(int index) {
                var thermal = furnace.thermalBody();
                return switch (index) {
                    case 0 -> furnace.energy();
                    case 1 -> furnace.progress();
                    case 2 -> ElectricFurnaceBlockEntity.WORK_TICKS;
                    case 3 -> thermal.temperatureC();
                    case 4 -> furnace.requiredTemperatureC();
                    case 5 -> thermal.maxOperatingTempC();
                    case 6, 12, 13, 14, 15 -> (short) wideValue(index);
                    case 7 -> displayInt(thermal.lastHeatingRateTu());
                    case 8 -> displayInt(thermal.lastCoolingRateTu());
                    case 9 -> furnace.stateCode();
                    case 10 -> furnace.permitted() ? 1 : 0;
                    case 11 -> furnace.isHeating() ? 1 : 0;
                    case 16 -> furnace.heaterLastDebitFe();
                    case 17 -> (short) (wideValue(6) >>> 16);
                    case 18 -> (short) (wideValue(12) >>> 16);
                    case 19 -> (short) (wideValue(13) >>> 16);
                    case 20 -> (short) (wideValue(14) >>> 16);
                    case 21 -> (short) (wideValue(15) >>> 16);
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }

            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA_COUNT; }
        };

        addSlot(new Slot(items, ElectricFurnaceBlockEntity.INPUT_SLOT, Layout.INPUT_X, Layout.INPUT_Y) {
            @Override public boolean isActive() { return !showingFaces; }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return allowed(player) && (player.level().isClientSide() || furnace.canLoad(player, stack));
            }

            @Override public boolean mayPickup(Player taker) { return allowed(taker); }

            @Override
            public void onTake(Player taker, ItemStack stack) {
                super.onTake(taker, stack);
                if (furnace != null) furnace.onInputTaken();
            }
        });
        addSlot(new Slot(items, ElectricFurnaceBlockEntity.OUTPUT_SLOT, Layout.OUTPUT_X, Layout.OUTPUT_Y) {
            @Override public boolean isActive() { return !showingFaces; }

            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player taker) { return allowed(taker); }
        });
        addSlot(new Slot(items, ElectricFurnaceBlockEntity.HEATER_SLOT, Layout.HEATER_X, Layout.HEATER_Y) {
            @Override public boolean isActive() { return !showingFaces; }

            @Override public int getMaxStackSize() { return 1; }

            @Override
            public boolean mayPlace(ItemStack stack) {
                if (!allowed(player)) return false;
                if (furnace != null) return furnace.canInstallHeater(player, stack);
                return stack.is(br.com.quantumindustries.ModItems.COPPER_COIL.get())
                        || stack.is(br.com.quantumindustries.ModItems.CONSTANTAN_COIL.get());
            }

            @Override public boolean mayPickup(Player taker) { return allowed(taker); }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, Layout.INVENTORY_X + column * 18, Layout.INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, Layout.INVENTORY_X + column * 18, Layout.HOTBAR_Y));
        }
        addDataSlots(data);
    }

    private boolean allowed(Player player) {
        return player.level().isClientSide()
                || furnace != null && player.level() instanceof ServerLevel server
                && server.hasChunkAt(position) && server.getBlockEntity(position) == furnace
                && player.mayBuild() && server.mayInteract(player, position);
    }

    private int wideValue(int index) {
        return switch (index) {
            case 6 -> displayInt(furnace.thermalBody().thermalEnergyTu());
            case 12 -> furnace.heaterResistanceMilliOhms();
            case 13 -> {
                var reading = furnace.heaterCircuitReading();
                yield reading == null ? 0 : (int) Math.round(reading.voltageMv());
            }
            case 14 -> {
                var reading = furnace.heaterCircuitReading();
                yield reading == null ? 0 : (int) Math.round(reading.currentMa());
            }
            case 15 -> {
                var reading = furnace.heaterCircuitReading();
                yield reading == null ? 0 : (int) Math.round(reading.dissipatedFePerTick() * 1000);
            }
            default -> 0;
        };
    }

    private int wide(int lo, int hi) {
        return (data.get(lo) & 0xffff) | ((data.get(hi) & 0xffff) << 16);
    }

    private static int displayInt(long value) {
        return Math.clamp(value, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    public int energy() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int duration() { return data.get(2); }
    public int temperatureC() { return data.get(3); }
    public int requiredTempC() { return data.get(4); }
    public int maxTempC() { return data.get(5); }
    public int thermalEnergyTu() { return wide(6, 17); }
    public int heatingRateTu() { return data.get(7); }
    public int coolingRateTu() { return data.get(8); }
    public int stateCode() { return data.get(9); }
    public boolean permitted() { return data.get(10) != 0; }
    public boolean isHeating() { return data.get(11) != 0; }
    public int resistanceMilliOhms() { return wide(12, 18); }
    public int terminalMilliVolts() { return wide(13, 19); }
    public int currentMilliAmps() { return wide(14, 20); }
    public int powerMilliWatts() { return wide(15, 21); }
    public int debitedFe() { return data.get(16); }
    public OperatingState operatingState() { return OperatingState.fromCode(stateCode()); }

    @Override
    public boolean stillValid(Player player) {
        return allowed(player) && stillValid(access, player, ModBlocks.ELECTRIC_FURNACE.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        if (showingFaces) return moveWithinInventory(player, index);
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int machineSlots = ElectricFurnaceBlockEntity.SLOT_COUNT;
        int inputSlot = ElectricFurnaceBlockEntity.INPUT_SLOT;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            Slot heaterSlot = getSlot(ElectricFurnaceBlockEntity.HEATER_SLOT);
            if (heaterSlot.mayPlace(stack)) {
                if (!moveItemStackTo(stack, ElectricFurnaceBlockEntity.HEATER_SLOT,
                        ElectricFurnaceBlockEntity.HEATER_SLOT + 1, false)) return ItemStack.EMPTY;
            } else if (!getSlot(inputSlot).mayPlace(stack)
                    || !moveItemStackTo(stack, inputSlot, inputSlot + 1, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
