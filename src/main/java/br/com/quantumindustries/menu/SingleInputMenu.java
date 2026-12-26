package br.com.quantumindustries.menu;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One input and one output, both backed by the machine. Slot order is shared with the QUI. */
abstract class SingleInputMenu<T extends BlockEntity> extends PortConfigurationMenu {
    private final ContainerLevelAccess access;
    private final Block block;
    private final Player viewer;
    protected final T machine;

    SingleInputMenu(MenuType<?> type, int id, Inventory inventory, BlockPos pos, Block block, Class<T> kind) {
        super(type, id, pos);
        this.block = block;
        viewer = inventory.player;
        access = ContainerLevelAccess.create(viewer.level(), pos);
        var bound = viewer.level() instanceof ServerLevel server && server.hasChunkAt(pos)
                ? server.getBlockEntity(pos) : null;
        machine = kind.isInstance(bound) && bound.getBlockState().is(block) ? kind.cast(bound) : null;
    }

    protected final void addInventory(Inventory inventory, Container storage, Predicate<ItemStack> accepts) {
        addInventory(inventory, storage, accepts, 64, 322, 80, 128, 200, 258);
    }

    protected final void addInventory(Inventory inventory, Container storage, Predicate<ItemStack> accepts,
            int inputX, int outputX, int machineY, int left, int top, int hotbar) {
        checkContainerSize(storage, 2);
        for (int i = 0; i < 2; i++) {
            boolean input = i == 0;
            addSlot(new Slot(storage, i, input ? inputX : outputX, machineY) {
                @Override public boolean isActive() { return !showingFaces; }
                @Override public boolean mayPlace(ItemStack stack) { return input && accepts.test(stack); }
                @Override public void setChanged() {
                    super.setChanged();
                    if (machine != null && !machine.isRemoved()) inventoryChanged();
                }
            });
        }
        for (int i = 0; i < 36; i++)
            addSlot(carried(inventory, (i + 9) % 36, left + i % 9 * 18, i < 27 ? top + i / 9 * 18 : hotbar));
    }

    protected abstract void inventoryChanged();
    public abstract ItemStack result();

    public boolean outputBlocked() {
        var result = result();
        var stored = getSlot(1).getItem();
        return !result.isEmpty() && !stored.isEmpty() && (!ItemStack.isSameItemSameComponents(stored, result)
                || result.getCount() + stored.getCount() > stored.getMaxStackSize());
    }

    @Override public boolean stillValid(Player player) {
        return viewer == player && canUseMachine(player, machine) && stillValid(access, player, block);
    }

    @Override public final ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
        if (showingFaces) return moveWithinInventory(player, index);
        var slot = getSlot(index);
        var stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var original = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!getSlot(0).mayPlace(stack) || !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
