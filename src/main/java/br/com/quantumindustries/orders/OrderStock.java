package br.com.quantumindustries.orders;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Simulate a full transfer on copies before touching the actual stock or the remote workstation. */
final class OrderStock extends SimpleContainer {
    static final int INPUTS = 18, OUTPUTS = 4, SIZE = INPUTS + OUTPUTS;
    private final Runnable dirty;

    OrderStock(Runnable dirty) {
        super(SIZE);
        this.dirty = dirty;
    }
    static boolean plain(ItemStack item) {
        return !item.isEmpty() && ItemStack.isSameItemSameComponents(item, new ItemStack(item.getItem()));
    }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot < INPUTS && plain(stack); }
    @Override public void setChanged() { dirty.run(); }

    Map<Item, Integer> counts() {
        Map<Item, Integer> amounts = new HashMap<>();
        for (int i = 0; i < INPUTS; i++) {
            var stack = getItem(i);
            if (plain(stack)) amounts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return amounts;
    }
    int count(Item item, boolean delivered) {
        int total = 0;
        for (int i = delivered ? INPUTS : 0; i < (delivered ? SIZE : INPUTS); i++) {
            var stack = getItem(i);
            if (stack.is(item) && plain(stack)) total += stack.getCount();
        }
        return total;
    }
    int inlet(ItemStack offered) {
        if (!plain(offered)) return -1;
        int vacant = -1;
        for (int i = 0; i < INPUTS; i++) {
            var entry = getItem(i);
            if (entry.isEmpty()) {
                if (vacant == -1) vacant = i;
            } else if (entry.getCount() < entry.getMaxStackSize() && ItemStack.isSameItemSameComponents(offered, entry))
                return i;
        }
        return vacant;
    }
    boolean insert(ItemStack offered) {
        int lane = inlet(offered);
        if (lane == -1) return false;
        var entry = getItem(lane);
        int transfer = Math.min(offered.getCount(), offered.getMaxStackSize() - entry.getCount());
        if (transfer <= 0) return false;
        if (entry.isEmpty()) setItem(lane, offered.split(transfer));
        else {
            entry.grow(transfer);
            offered.shrink(transfer);
            setChanged();
        }
        return true;
    }
    private ItemStack[] copyInputs() {
        var copy = new ItemStack[INPUTS];
        for (int i = 0; i < INPUTS; i++) copy[i] = getItem(i).copy();
        return copy;
    }
    ItemStack[] afterWithdrawal(List<ItemStack> request) {
        var copy = copyInputs();
        for (var need : request) {
            if (need.isEmpty()) continue;
            int left = need.getCount();
            for (var entry : copy) {
                if (!entry.isEmpty() && ItemStack.isSameItemSameComponents(entry, need)) {
                    int taken = Math.min(left, entry.getCount());
                    entry.shrink(taken);
                    left -= taken;
                    if (left == 0) break;
                }
            }
            if (left > 0) return null;
        }
        return copy;
    }
    ItemStack[] afterReturn(List<ItemStack> cargo) {
        var copy = copyInputs();
        for (var entry : cargo) {
            int left = entry.getCount();
            if (entry.isEmpty()) continue;
            for (int pass = 0; pass < 2 && left > 0; pass++) {
                for (int i = 0; i < INPUTS && left > 0; i++) {
                    boolean vacant = copy[i].isEmpty();
                    if ((pass == 1) != vacant || !vacant && !ItemStack.isSameItemSameComponents(copy[i], entry)) continue;
                    int amount = Math.min(left, entry.getMaxStackSize() - copy[i].getCount());
                    if (amount <= 0) continue;
                    if (vacant) copy[i] = entry.copyWithCount(amount);
                    else copy[i].grow(amount);
                    left -= amount;
                }
            }
            if (left > 0) return null;
        }
        return copy;
    }
    void apply(ItemStack[] copy) {
        for (int i = 0; i < INPUTS; i++) getItems().set(i, copy[i].isEmpty() ? ItemStack.EMPTY : copy[i]);
        setChanged();
    }
    int deliver(Item target, int limit) {
        int ready = Math.min(limit, count(target, false));
        if (ready <= 0) return 0;
        for (int i = INPUTS; i < SIZE; i++) {
            var bin = getItem(i);
            if (!bin.isEmpty() && (!bin.is(target) || !plain(bin))) continue;
            var sample = new ItemStack(target);
            int units = Math.min(ready, sample.getMaxStackSize() - bin.getCount());
            if (units <= 0) continue;
            sample.setCount(units);
            var change = afterWithdrawal(List.of(sample));
            if (change == null) return 0;
            apply(change);
            setItem(i, sample.copyWithCount(bin.getCount() + units));
            return units;
        }
        return 0;
    }
}
