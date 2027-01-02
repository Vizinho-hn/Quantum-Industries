package br.com.quantumindustries.menu;

import br.com.quantumindustries.logistics.MachineFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public abstract class PortConfigurationMenu extends AbstractContainerMenu {
    public static final int OPEN_CODEX = 120;
    public static final int HIDE_MACHINE_SLOTS = 125, SHOW_MACHINE_SLOTS = 126;
    public final BlockPos position;
    public boolean showingFaces;
    /** Client only: the picture of the machine covers the inventory of the player. */
    public boolean coveringInventory;

    protected PortConfigurationMenu(MenuType<?> type, int id, BlockPos position) {
        super(type, id);
        this.position = position.immutable();
    }

    /** A replacement at the same coordinates has a different inventory, even if its block type matches. */
    /** Squared distance from which the panel stays open. */
    protected int reach() { return 64; }
    protected final boolean canUseMachine(Player player, BlockEntity bound) {
        return player.level().isClientSide()
                || bound != null && !bound.isRemoved() && player.isAlive() && player.mayBuild()
                && player.level() instanceof ServerLevel level && level.hasChunkAt(position)
                && level.getBlockEntity(position) == bound && level.mayInteract(player, position)
                && player.distanceToSqr(position.getCenter()) <= reach();
    }

    protected Block machineBlock(Player player) { return player.level().getBlockState(position).getBlock(); }

    /** Slot of the player, out of reach while something covers it. */
    protected final Slot carried(net.minecraft.world.Container inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y) {
            @Override public boolean isActive() { return !coveringInventory; }
        };
    }

    /** A hidden input must not become the target of a shift-click, drag or double-click. */
    @Override public void clicked(int index, int button, ContainerInput action, Player player) {
        if (index >= 0 && index < slots.size() && !getSlot(index).isActive()) return;
        super.clicked(index, button, action, player);
    }

    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.isActive() && super.canTakeItemForPickAll(stack, slot);
    }

    @Override public boolean canDragTo(Slot slot) {
        return slot.isActive() && super.canDragTo(slot);
    }

    /** The workshop layout ends with 27 inventory slots and the nine hotbar slots. */
    protected final ItemStack moveWithinInventory(Player player, int index) {
        int inventory = slots.size() - 36, hotbar = slots.size() - 9;
        Slot slot = getSlot(index);
        if (inventory < 0 || index < inventory || !slot.isActive() || !slot.hasItem()
                || slot.container != player.getInventory() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < hotbar ? moveItemStackTo(stack, hotbar, slots.size(), false)
                : moveItemStackTo(stack, inventory, hotbar, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer operator) || player.containerMenu != this || !stillValid(player)) return false;
        if (action == HIDE_MACHINE_SLOTS || action == SHOW_MACHINE_SLOTS) {
            showingFaces = action == HIDE_MACHINE_SLOTS;
            return true;
        }
        if (action == OPEN_CODEX) {
            var chapter = br.com.quantumindustries.item.QuantumGuidebookItem.chapterFor(machineBlock(player));
            if (chapter == null) return false;
            QuantumGuidebookMenu.open(operator, chapter.id());
            return true;
        }
        return MachineFaces.apply(this, operator, position, action);
    }
}
