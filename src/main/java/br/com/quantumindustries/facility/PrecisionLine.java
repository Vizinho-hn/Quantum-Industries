package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** Independently supplied workpieces share one gantry. Both feeds are reserved together. */
public final class PrecisionLine extends Facility implements OperatingCurve.Instrument {
    public enum Job {
        FUEL("fuel", ModItems.CERAMIC_SLUG, 4, ModItems.ALLOY_SLEEVE, ModItems.FUEL_BUNDLE, 1),
        SWARM("swarm", ModItems.GRAPHENE_FOIL, 2, ModItems.NANITE_SEED, ModItems.NANITE_CELL, 4);

        private final String id;
        private final Supplier<? extends Item> first, second, result;
        private final int needed, yield;
        Job(String id, Supplier<? extends Item> first, int needed, Supplier<? extends Item> second,
            Supplier<? extends Item> result, int yield) {
            this.id = id;
            this.first = first;
            this.needed = needed;
            this.second = second;
            this.result = result;
            this.yield = yield;
        }
        public ItemStack feed(int batches) { return new ItemStack(first.get(), needed * batches); }
        public ItemStack carrier(int batches) { return new ItemStack(second.get(), batches); }
        public ItemStack product(int batches) { return new ItemStack(result.get(), yield * batches); }
        private boolean compatible(ItemStack left, ItemStack right) {
            return (left.isEmpty() || left.is(first.get())) && (right.isEmpty() || right.is(second.get()));
        }
        private static Job read(String id) { return SWARM.id.equals(id) ? SWARM : FUEL; }
    }
    private static final int[] RATIO = {30, 45, 60, 80, 100, 125, 175, 250, 400};
    private boolean coolingEnabled, mismatch;
    private int batch, left, right, finished, fuel, capsules;
    private Job job = Job.FUEL;

    PrecisionLine(BlockPos pos, BlockState state) { super(pos, state); }

    public static int settingsCount() { return RATIO.length; }
    @Override public int settings() { return settingsCount(); }
    @Override public int tiers() { return 3; }
    @Override public int duration() { return 3000; }
    @Override public boolean locked() { return enabled || batch != 0; }
    @Override public boolean hasClear() { return !enabled && batch > 0; }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return coolingEnabled; }
    public boolean cold() { return coolingEnabled && fins() == lanes() + 1; }
    public int lanes() { return tier + 1; }
    public int batch() { return batch; }
    public Job job() { return job; }
    public int left() { return left; }
    public int right() { return right; }
    public int fuel() { return fuel; }
    public int capsules() { return capsules; }
    public int finished() { return finished; }
    public int steps() { return Math.ceilDiv(duration(), curve().percent()); }
    public int workEnergy(int n) { return 56 + 144 * n; }
    public int workGas(int n) { return (cold() ? 6 : 3) * n; }
    public int loading() { return batch == 0 ? Math.min(lanes(), Math.min(left / job.needed, right)) : batch; }
    @Override public List<ItemStack> workInProgress() {
        return batch == 0 ? List.of() : List.of(job.feed(batch), job.carrier(batch));
    }

    /** Normal-incidence energy transmission across two acoustic impedances. Ratio is in percent. */
    public static int transmission(int percent, boolean cooled) {
        double ratio = Math.max(0, percent) / 100.0;
        return (int) Math.round((cooled ? 100 : 91) * 4 * ratio / ((1 + ratio) * (1 + ratio)));
    }
    public static OperatingCurve model(int step, boolean cooled) {
        int x = RATIO[Math.clamp(step, 0, RATIO.length - 1)];
        return new OperatingCurve(0, 400, x, tr("line.ratio", x), v -> transmission(v, cooled));
    }
    @Override public OperatingCurve curve() { return model(mode, cold()); }
    @Override protected boolean option(ServerPlayer user, int code) {
        if (code < settings()) mode = code;
        else if (code == settings()) coolingEnabled = !coolingEnabled;
        else return false;
        return true;
    }
    @Override protected Blueprint layout() {
        int r = tier + 2;
        var b = new Blueprint.Builder(worldPosition, front(), r * 2 + 1, 4, 4, 0);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.section(1);
        b.add(-r, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.section(2);
        b.add(r, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.section(0);
        b.add(-r, 0, 2, ModBlocks.FE_INLET.get(), WEST);
        b.add(r, 0, 2, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        b.add(0, 0, 3, ModBlocks.MATERIAL_OUTLET.get(), NORTH);
        for (int x = -r; x <= r; x++) {
            if (x != 0 && Math.abs(x) != r) b.add(x, 0, 0, frame);
            boolean line = Math.abs(x) <= tier && (x + tier) % 2 == 0;
            if (line) {
                b.add(x, 0, 1, ModBlocks.INDEXING_BED.get(), SOUTH);
                b.add(x, 0, 2, ModBlocks.INDEXING_BED.get(), SOUTH);
                b.add(x, 3, 1, ModBlocks.BONDING_HEAD.get(), SOUTH);
                b.add(x, 3, 2, frame);
                b.add(x, 1, 3, ModBlocks.ACOUSTIC_PROBE.get(), SOUTH);
                b.add(x, 2, 3, ModBlocks.PULSE_WINDOW.get(), SOUTH);
                for (int z = 1; z <= 2; z++) for (int y = 1; y <= 2; y++) b.air(x, y, z);
            } else {
                b.add(x, 0, 1, frame);
                if (Math.abs(x) != r) b.add(x, 0, 2, frame);
                b.add(x, 3, 1, frame);
            }
            if (x != 0) b.add(x, 0, 3, frame);
        }
        for (int side : new int[]{-r, r}) {
            for (int y = 1; y <= 2; y++) b.add(side, y, 1, frame);
            b.add(side, 3, 2, frame);
        }
        for (int i = 0; i <= lanes(); i++) b.extra(i * 2 - lanes(), 3, 2, ModBlocks.COOLING_FIN.get());
        return b.build();
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        var held = workInProgress();
        batch = progress = 0;
        for (var stack : held) user.getInventory().placeItemBackInInventory(stack);
        return true;
    }
    @Override protected void sample() {
        super.sample();
        var a = survey.port(1, MATERIAL_INLET);
        var b = survey.port(2, MATERIAL_INLET);
        var c = port(MATERIAL_OUTLET);
        var l = a == null ? ItemStack.EMPTY : a.stock();
        var r = b == null ? ItemStack.EMPTY : b.stock();
        int n = c == null ? 0 : c.product().getCount();
        boolean invalid = false;
        Job next = job;
        if (batch == 0 && (!l.isEmpty() || !r.isEmpty())) {
            if (Job.FUEL.compatible(l, r)) next = Job.FUEL;
            else if (Job.SWARM.compatible(l, r)) next = Job.SWARM;
            else invalid = true;
        }
        if (left != l.getCount() || right != r.getCount() || finished != n || job != next || mismatch != invalid) {
            job = next;
            mismatch = invalid;
            left = l.getCount();
            right = r.getCount();
            finished = n;
            changed();
        }
    }
    @Override protected Condition operate(ServerLevel server) {
        if (server.hasNeighborSignal(worldPosition)) return Condition.HALTED;
        int n = loading();
        if (batch == 0 && (mismatch || n == 0))
            return !mismatch && left == 0 && right == 0 && cycles > 0 ? Condition.COMPLETE : Condition.INPUT;
        var result = job.product(n);
        if (!port(MATERIAL_OUTLET).fits(result)) return Condition.OUTPUT;
        var hold = payment(workEnergy(n), workGas(n));
        if (hold != null) return hold;
        if (batch == 0) {
            // Each hatch stores only plain, unmodified stacks. Both were scanned this tick.
            var first = survey.port(1, MATERIAL_INLET);
            var second = survey.port(2, MATERIAL_INLET);
            if (first.stock().getCount() < n * job.needed || second.stock().getCount() < n
                    || !job.compatible(first.stock(), second.stock())) return Condition.INPUT;
            first.pull(n * job.needed);
            second.pull(n);
            batch = n;
            progress = 0;
        }
        pay(workEnergy(n), workGas(n));
        progress = Math.min(duration(), progress + curve().percent());
        if (progress < duration()) return Condition.RUNNING;
        if (!port(MATERIAL_OUTLET).put(result)) throw new IllegalStateException("Reserved line output changed");
        if (job == Job.FUEL) fuel += n;
        else capsules += n * job.yield;
        cycles++;
        batch = 0;
        return Condition.COMPLETE;
    }
    @Override public Component statusDetail() {
        if (problem() == null) {
            if (condition == Condition.INPUT)
                return tr(mismatch ? "line.mixed" : job == Job.SWARM ? "line.nano" : "line.fuel");
            if (condition == Condition.HALTED && enabled) return tr("line.signal");
            if (condition == Condition.OUTPUT) return tr("line.blocked");
            if (running()) return tr(progress < 1000 ? "line.load" : progress < 2100 ? "line.bond" : "line.scan",
                    batch, Math.ceilDiv(duration() - progress, curve().percent()) * interval());
        }
        return super.statusDetail();
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr(job == Job.FUEL ? "line.nuclear" : "line.swarm", batch, lanes());
            case 1 -> tr("line.stock", left, right, finished);
            case 2 -> tr("line.done", fuel, capsules);
            case 3 -> tr("line.fins", fins(), lanes() + 1, steps() * interval());
            default -> tr("line.tip");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel world) {
            for (var stack : workInProgress()) Block.popResource(world, pos, stack);
            batch = 0;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("cold", coolingEnabled);
        out.putString("job", job.id);
        out.putInt("batch", batch);
        out.putInt("sealed", fuel);
        out.putInt("capsules", capsules);
        out.putInt("left", left);
        out.putInt("right", right);
        out.putInt("finished", finished);
        out.putBoolean("mixed", mismatch);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        coolingEnabled = in.getBooleanOr("cold", false);
        job = Job.read(in.getStringOr("job", "fuel"));
        batch = Math.clamp(in.getIntOr("batch", 0), 0, lanes());
        progress = batch == 0 ? (cycles == 0 ? 0 : duration()) : Math.clamp(progress, 0, duration() - 1);
        fuel = Math.max(0, in.getIntOr("sealed", 0));
        capsules = Math.max(0, in.getIntOr("capsules", 0));
        left = Math.clamp(in.getIntOr("left", 0), 0, 64);
        right = Math.clamp(in.getIntOr("right", 0), 0, 64);
        finished = Math.clamp(in.getIntOr("finished", 0), 0, 64);
        mismatch = in.getBooleanOr("mixed", false);
    }
}
