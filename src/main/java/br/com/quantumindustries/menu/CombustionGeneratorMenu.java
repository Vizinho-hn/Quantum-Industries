package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.energy.CombustionGeneratorModel;
import br.com.quantumindustries.energy.ThermalHistory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class CombustionGeneratorMenu extends PortConfigurationMenu {
    public static final int SLOTS = CombustionGeneratorBlockEntity.SLOT_COUNT;
    public static final int HEADER = 14;

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final CombustionGeneratorBlockEntity machine;

    public CombustionGeneratorMenu(int id, Inventory inv, BlockPos pos) {
        super(ModMenuTypes.COMBUSTION_GENERATOR_MENU.get(), id, pos);
        access = ContainerLevelAccess.create(inv.player.level(), pos);
        var entity = inv.player.level().getBlockEntity(pos);
        machine = entity instanceof CombustionGeneratorBlockEntity gen && !inv.player.level().isClientSide() ? gen : null;
        Container items = machine == null ? new SimpleContainer(SLOTS) : machine.inventory();

        int size = HEADER + ThermalHistory.CHANNELS * ThermalHistory.SIZE;
        data = machine == null ? new SimpleContainerData(size) : new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case 0 -> machine.energy();
                    case 1 -> machine.storedFluid();
                    case 2 -> machine.generation();
                    case 3 -> machine.temperatureC();
                    case 4 -> machine.ambientC();
                    case 5 -> machine.efficiencyBp();
                    case 6 -> Math.min(32767, machine.burnTicks());
                    case 7 -> Math.min(32767, machine.burnTotal());
                    // One full stack of coal blocks exceeds a signed menu short.
                    case 8 -> (machine.totalSolidRemainingTicks() / 20) & 0x7fff;
                    case 9 -> Math.min(32767, machine.totalLavaRemainingTicks() / 20);
                    case 10 -> machine.conditionCode();
                    case 11 -> machine.history().count();
                    case 12 -> machine.history().cursor();
                    case 13 -> (machine.totalSolidRemainingTicks() / 20) >>> 15;
                    default -> machine.history().physical((i - HEADER) / ThermalHistory.SIZE, (i - HEADER) % ThermalHistory.SIZE);
                };
            }

            @Override public void set(int i, int value) {}
            @Override public int getCount() { return size; }
        };

        // Slot 0: Solid fuel (coal, charcoal, coal block, wood, blaze rod)
        addSlot(new Slot(items, CombustionGeneratorBlockEntity.SOLID_SLOT, BurnerLayout.FUEL_X, BurnerLayout.FUEL_Y) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) {
                return allowed(inv.player) && CombustionGeneratorModel.isSolidFuel(stack);
            }
            @Override public boolean mayPickup(Player player) { return allowed(player); }
        });

        // Slot 1: Lava bucket input
        addSlot(new Slot(items, CombustionGeneratorBlockEntity.LAVA_BUCKET_SLOT, BurnerLayout.LAVA_X, BurnerLayout.LAVA_Y) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) {
                return allowed(inv.player) && CombustionGeneratorModel.isLavaContainer(stack);
            }
            @Override public boolean mayPickup(Player player) { return allowed(player); }
            @Override public int getMaxStackSize() { return 1; }
        });

        // Slot 2: Empty bucket return (take-only)
        addSlot(new Slot(items, CombustionGeneratorBlockEntity.BUCKET_OUT_SLOT, BurnerLayout.EMPTY_X, BurnerLayout.EMPTY_Y) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return allowed(player); }
        });

        for (int i = 0; i < 36; i++)
            addSlot(carried(inv, (i + 9) % 36, BurnerLayout.INVENTORY_X + i % 9 * 18,
                    i < 27 ? BurnerLayout.INVENTORY_Y + i / 9 * 18 : BurnerLayout.HOTBAR_Y));
        addDataSlots(data);
    }

    private boolean allowed(Player player) {
        return player.level().isClientSide()
                || machine != null && player.level().getBlockEntity(machine.getBlockPos()) == machine
                && machine.canConfigure(player);
    }

    public int value(int index) { return data.get(index); }
    public int energy() { return data.get(0); }
    public int lavaMb() { return data.get(1); }
    public int generation() { return data.get(2); }
    public int temperatureC() { return data.get(3); }
    public int ambientC() { return data.get(4); }
    public int efficiencyBp() { return data.get(5); }
    public int burnTicks() { return data.get(6); }
    public int burnTotal() { return data.get(7); }
    public int solidRemainingSeconds() { return data.get(8) | (data.get(13) << 15); }
    public int lavaRemainingSeconds() { return data.get(9); }
    public int conditionCode() { return data.get(10); }
    public int count() { return Math.clamp(data.get(11), 0, ThermalHistory.SIZE); }

    public int sample(int channel, int index) {
        int physical = Math.floorMod(data.get(12) - count() + index, ThermalHistory.SIZE);
        return data.get(HEADER + channel * ThermalHistory.SIZE + physical);
    }

    public ItemStack solidFuelStack() {
        return slots.get(CombustionGeneratorBlockEntity.SOLID_SLOT).getItem();
    }

    @Override
    public boolean stillValid(Player player) {
        return allowed(player) && stillValid(access, player, ModBlocks.COMBUSTION_GENERATOR.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!allowed(player) || index < 0 || index >= slots.size() || !slots.get(index).hasItem()) {
            return ItemStack.EMPTY;
        }
        if (showingFaces) return moveWithinInventory(player, index);
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else if (CombustionGeneratorModel.isLavaContainer(stack)) {
            if (!moveItemStackTo(stack, CombustionGeneratorBlockEntity.LAVA_BUCKET_SLOT,
                    CombustionGeneratorBlockEntity.LAVA_BUCKET_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (CombustionGeneratorModel.isSolidFuel(stack)) {
            if (!moveItemStackTo(stack, CombustionGeneratorBlockEntity.SOLID_SLOT,
                    CombustionGeneratorBlockEntity.SOLID_SLOT + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
