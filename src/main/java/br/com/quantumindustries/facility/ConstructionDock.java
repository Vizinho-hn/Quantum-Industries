package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Material depot below a console. Inventory is real even when no console or player is present. */
public final class ConstructionDock extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int SIZE = 27;
    private static final int[] SLOTS = IntStream.range(0, SIZE).toArray();
    private NonNullList<ItemStack> parts = NonNullList.withSize(SLOTS.length, ItemStack.EMPTY);
    private UUID owner;

    public ConstructionDock(BlockPos pos, BlockState state) {
        super(ModBlocks.CONSTRUCTION_DOCK_ENTITY.get(), pos, state);
    }

    void assign(ServerPlayer player) {
        if (owner == null) {
            owner = player.getUUID();
            setChanged();
        }
    }

    boolean permits(ServerPlayer user) {
        return !isRemoved() && user.level() == level && user.isAlive() && !user.isSpectator() && user.mayBuild()
                && (owner == null || owner.equals(user.getUUID())) && level.mayInteract(user, worldPosition);
    }

    @Override public boolean stillValid(Player player) {
        return super.stillValid(player) && (!(player instanceof ServerPlayer user) || permits(user));
    }

    @Override public boolean canOpen(Player player) {
        return stillValid(player) && super.canOpen(player);
    }

    boolean open(ServerPlayer player) {
        if (!stillValid(player)) return false;
        if (player.openMenu(this).isEmpty()) return false;
        assign(player);
        return true;
    }

    public int stored(ItemStack type) {
        int count = 0;
        for (var stack : parts) if (ItemStack.isSameItemSameComponents(type, stack)) count += stack.getCount();
        return count;
    }

    /** Explicit operation only. Never inspect equipment or move customised parts. */
    int supply(ServerPlayer user, Blueprint plan) {
        var need = new java.util.LinkedHashMap<net.minecraft.world.level.block.Block, Integer>();
        for (var cell : plan.cells()) {
            if (!cell.optional() && cell.test(user.level()) == Blueprint.Fault.MISSING)
                need.merge(cell.block(), 1, Integer::sum);
        }
        int moved = 0;
        var inv = user.getInventory();
        for (var row : need.entrySet()) {
            var type = new ItemStack(row.getKey());
            int missing = row.getValue() - stored(type);
            while (missing > 0) {
                int source = inv.findSlotMatchingItem(type), slot = space(type);
                if (source < 0 || slot < 0) break;
                int n = Math.min(missing, getMaxStackSize(type) - getItem(slot).getCount());
                var taken = inv.removeItem(source, n);
                if (taken.isEmpty()) break;
                if (getItem(slot).isEmpty()) setItem(slot, taken);
                else getItem(slot).grow(taken.getCount());
                missing -= taken.getCount();
                moved += taken.getCount();
            }
        }
        if (moved > 0) {
            assign(user);
            setChanged();
            inv.setChanged();
        }
        return moved;
    }

    private int space(ItemStack type) {
        int vacant = -1;
        for (int i = 0; i < getContainerSize(); i++) {
            var stack = getItem(i);
            if (ItemStack.isSameItemSameComponents(type, stack) && stack.getCount() < getMaxStackSize(type)) return i;
            if (vacant < 0 && stack.isEmpty()) vacant = i;
        }
        return vacant;
    }

    @Override public int getContainerSize() { return SLOTS.length; }
    @Override protected NonNullList<ItemStack> getItems() { return parts; }
    @Override protected void setItems(NonNullList<ItemStack> items) { parts = items; }
    @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
    @Override protected ChestMenu createMenu(int id, Inventory inv) { return ChestMenu.threeRows(id, inv, this); }

    // Hoppers can deliver parts from any side. Only the operator and the construction crew take them out.
    @Override public int[] getSlotsForFace(Direction side) { return SLOTS; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) { return true; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
    @Override public boolean canTakeItem(Container target, int slot, ItemStack stack) { return false; }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.store("owner", UUIDUtil.CODEC, owner);
        ContainerHelper.saveAllItems(out, parts);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        parts = NonNullList.withSize(SLOTS.length, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in, parts);
    }
}
