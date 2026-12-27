package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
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
import net.minecraft.world.item.Items;

public final class ThermalGeneratorMenu extends PortConfigurationMenu {
    private static final int MACHINE_SLOTS = 3;
    private static final int PLAYER_START = MACHINE_SLOTS;
    private final ContainerLevelAccess access;
    private final ThermalGeneratorBlockEntity bound;
    private final ContainerData data;

    public ThermalGeneratorMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.THERMAL_GENERATOR.get(), id, pos);
        var level = inventory.player.level();
        access = ContainerLevelAccess.create(level, pos);
        var machine = !level.isClientSide() && level.getBlockEntity(pos) instanceof ThermalGeneratorBlockEntity generator
                ? generator : null;
        bound = machine;
        var stock = machine == null ? new SimpleContainer(MACHINE_SLOTS) : machine.stock;

        addSlot(new Slot(stock, 0, BurnerLayout.FUEL_X, BurnerLayout.FUEL_Y) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(Items.COAL) || stack.is(Items.CHARCOAL); }
        });
        addSlot(new Slot(stock, 1, BurnerLayout.LAVA_X, BurnerLayout.LAVA_Y) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(Items.LAVA_BUCKET); }
        });
        addSlot(new Slot(stock, 2, BurnerLayout.EMPTY_X, BurnerLayout.EMPTY_Y) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });

        for (int i = 0; i < 36; i++)
            addSlot(carried(inventory, (i + 9) % 36, BurnerLayout.INVENTORY_X + i % 9 * 18,
                    i < 27 ? BurnerLayout.INVENTORY_Y + i / 9 * 18 : BurnerLayout.HOTBAR_Y));
        data = machine == null ? new SimpleContainerData(DATA_COUNT) : new ContainerData() {
            @Override public int get(int index) { return machine.reading(index); }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA_COUNT; }
        };
        addDataSlots(data);
    }

    private static final int DATA_COUNT = 74 + (ThermalGeneratorBlockEntity.HISTORY * 5);

    @Override public boolean clickMenuButton(Player player, int id) {
        if (id < 121 || id > 123) return super.clickMenuButton(player, id);
        if (player.containerMenu != this || !stillValid(player) || !player.mayBuild()
                || !(player.level() instanceof net.minecraft.server.level.ServerLevel level)
                || !level.mayInteract(player, position)) return false;
        if (!(level.getBlockEntity(position) instanceof ThermalGeneratorBlockEntity generator)) return false;
        generator.selectMode(id - 121);
        return true;
    }

    public int value(int index) { return data.get(index); }

    @Override public boolean stillValid(Player player) {
        return canUseMachine(player, bound) && stillValid(access, player, ModBlocks.THERMAL_GENERATOR.get());
    }

    @Override public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
        if (showingFaces) return moveWithinInventory(player, slotIndex);
        Slot slot = getSlot(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        boolean moved;
        if (slotIndex < MACHINE_SLOTS) {
            moved = moveItemStackTo(stack, PLAYER_START, slots.size(), true);
        } else if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
            moved = moveItemStackTo(stack, 0, 1, false);
        } else if (stack.is(Items.LAVA_BUCKET)) {
            moved = moveItemStackTo(stack, 1, 2, false);
        } else {
            return ItemStack.EMPTY;
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
