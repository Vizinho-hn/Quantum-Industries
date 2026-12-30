package br.com.quantumindustries.orders;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The processor's own workpiece. Ingredients stay here, saved with the computer, until the craft is collected. */
final class QuantumBench implements WorkCell {
    static final int TICKS = 10, WIDTH = 4;
    private final QuantumComputer desk;
    private Commission commission;
    private final List<ItemStack> inputs = new ArrayList<>(), outputs = new ArrayList<>();
    private int progress, duration;

    QuantumBench(QuantumComputer desk) { this.desk = desk; }
    BlockPos pos() { return desk.getBlockPos(); }
    boolean idle() { return commission == null && inputs.isEmpty() && outputs.isEmpty(); }
    int percent() { return duration == 0 ? 0 : Math.min(100, 100 * progress / duration); }
    int left() { return Math.max(0, duration - progress); }
    List<ItemStack> contents() { return completed() ? outputs : inputs; }

    boolean begin(Commission ticket, List<ItemStack> feed, List<ItemStack> product) {
        if (!idle() || ticket == null) return false;
        fill(inputs, feed);
        fill(outputs, product);
        commission = ticket;
        progress = 0;
        duration = ticket.ticks(TICKS);
        return true;
    }
    /** Saved stacks obey the normal stack limit. */
    private static void fill(List<ItemStack> target, List<ItemStack> source) {
        for (var stack : source) for (int left = stack.getCount(); left > 0 && !stack.isEmpty(); ) {
            int n = Math.min(left, stack.getMaxStackSize());
            target.add(stack.copyWithCount(n));
            left -= n;
        }
    }
    boolean tick() {
        if (commission == null || progress >= duration) return false;
        progress++;
        return true;
    }
    @Override public Commission commission() { return commission; }
    @Override public boolean completed() { return commission != null && progress >= duration; }
    @Override public List<ItemStack> cargo() { return contents().stream().map(ItemStack::copy).toList(); }
    @Override public void release(Commission ticket, boolean transferred) {
        if (commission == null || !commission.equals(ticket)) return;
        if (!transferred) for (var stack : contents()) Block.popResource(desk.getLevel(), pos().above(), stack.copy());
        clear();
    }
    private void clear() {
        inputs.clear();
        outputs.clear();
        commission = null;
        progress = duration = 0;
    }
    void save(ValueOutput out) {
        if (commission == null) return;
        commission.write(out);
        out.putInt("progress", progress);
        out.putInt("duration", duration);
        write(out, "in", inputs);
        write(out, "out", outputs);
    }
    private static void write(ValueOutput out, String key, List<ItemStack> stacks) {
        var list = out.list(key, ItemStack.CODEC);
        stacks.forEach(list::add);
    }
    void load(ValueInput in) {
        clear();
        commission = Commission.read(in);
        if (commission == null) return;
        duration = Math.clamp(in.getIntOr("duration", 0), 0, TICKS);
        progress = Math.clamp(in.getIntOr("progress", 0), 0, duration);
        in.listOrEmpty("in", ItemStack.CODEC).forEach(inputs::add);
        in.listOrEmpty("out", ItemStack.CODEC).forEach(outputs::add);
        if (inputs.isEmpty()) clear();
        else if (outputs.isEmpty()) {
            // The product no longer exists after an update. Hand the ingredients back.
            outputs.addAll(inputs);
            progress = duration;
        }
    }
}
