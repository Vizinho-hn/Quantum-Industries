package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** A cyclic gas separator. Its fictional solute follows an ideal single-site adsorption isotherm. */
public final class SorptionColumn extends Facility implements OperatingCurve.Instrument {
    private static final int[] PRESSURE = {100, 150, 200, 250, 300, 350, 400};
    private static final int TARGET = 2000;
    private ItemStack samples = ItemStack.EMPTY;
    private int stock, stored, completed;
    private boolean coolingEnabled = true;

    SorptionColumn(BlockPos pos, BlockState state) { super(pos, state); }

    @Override public int tiers() { return 3; }
    public static int settingsCount() { return PRESSURE.length; }
    @Override public int settings() { return settingsCount(); }
    @Override public int duration() { return TARGET; }
    @Override public boolean locked() { return enabled || !samples.isEmpty(); }
    @Override public boolean hasClear() { return !enabled && !samples.isEmpty(); }
    @Override public List<ItemStack> workInProgress() { return List.of(samples.copy()); }
    public int batchLimit() { return 1 << tier; }
    public int samples() { return samples.getCount(); }
    public int total() { return completed; }
    public int pressure() { return PRESSURE[mode]; }
    public int coolingLimit() { return 2 + 2 * tier; }
    public int cooled() { return coolingEnabled ? Math.min(fins(), coolingLimit()) : 0; }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return coolingEnabled; }

    // Langmuir coverage θ = p / (p + p½). Normalize to θ(400 kPa, 25 kPa).
    // The bed is cooler with working fins. These two half-pressures are parameters for Enderin.
    public static int halfPressure(int working, int target) {
        return 65 - 40 * Math.clamp(working, 0, target) / Math.max(1, target);
    }
    public static int performance(int pressure, int half) {
        if (pressure <= 0) return 0;
        double p = Math.min(400, pressure);
        return Math.clamp((int) Math.round(100 * (p / (p + Math.max(25, half))) / (400d / 425)), 0, 100);
    }
    public int half() { return halfPressure(cooled(), coolingLimit()); }
    public int efficiency() { return performance(pressure(), half()); }
    public int workEnergy() { return (8 + mode * 2) * (tier + 2); }
    public int workGas() { return cooled() * 3; }
    public int remaining() { return progress >= duration() ? 0 : Math.ceilDiv(duration() - progress, efficiency()); }
    @Override public OperatingCurve curve() {
        return model(mode, half());
    }
    public static OperatingCurve model(int mode, int half) {
        int p = PRESSURE[mode];
        return new OperatingCurve(0, 400, p, tr("column.pressure", p), x -> performance(x, half));
    }

    @Override protected Blueprint layout() {
        int r = tier + 1, cap = 3 + tier * 2;
        var b = new Blueprint.Builder(worldPosition, front(), r * 2 + 1, cap + 1);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        b.add(-r, 0, r, ModBlocks.FE_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        for (int x = -r; x <= r; x++) for (int z = 0; z <= r * 2; z++) {
            if (b.free(x, 0, z) && (x == 0 || z == r || Math.abs(x) == r || z == 0 || z == r * 2))
                b.add(x, 0, z, frame);
        }
        for (int side : new int[]{-1, 1}) {
            for (int y = 1; y <= cap; y++) b.add(side * r, y, 2 * r, frame);
            for (int y = 1; y <= r; y++) b.extra(side * r, y, r, ModBlocks.COOLING_FIN.get());
            for (int x = 1; x < r; x++) b.add(side * x, cap, 2 * r, frame);
        }
        for (int z = r + 1; z <= 2 * r; z++) b.add(0, cap, z, frame);
        for (int y = 1; y < cap; y++) {
            b.add(0, y, r, ModBlocks.SORPTION_BED.get(), SOUTH);
            b.air(0, y, r - 1);
            if (r > 1) {
                b.add(-1, y, r + 1, ModBlocks.SORPTION_BED.get(), SOUTH);
                b.add(1, y, r + 1, ModBlocks.SORPTION_BED.get(), SOUTH);
            }
        }
        if (r > 1) for (int x : new int[]{-1, 1}) {
            b.add(x, 0, r + 1, frame);
            b.add(x, cap, r + 1, frame);
        }
        b.add(0, cap, r, ModBlocks.FRACTION_HEAD.get(), SOUTH);
        return b.build();
    }

    @Override protected boolean option(ServerPlayer user, int code) {
        if (code == settings()) coolingEnabled = !coolingEnabled;
        else if (code < settings()) mode = code;
        else return false;
        return true;
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(samples);
        samples = ItemStack.EMPTY;
        progress = 0;
        return true;
    }
    @Override protected void sample() {
        super.sample();
        var feed = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        int n = feed == null ? 0 : feed.stock().getCount();
        int o = output == null ? 0 : output.product().getCount();
        if (n != stock || o != stored) {
            stock = n;
            stored = o;
            changed();
        }
    }
    @Override protected Condition operate(ServerLevel server) {
        var feed = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        var item = feed.stock();
        if (samples.isEmpty() && !item.is(ModItems.CHORUS_SAMPLE.get()))
            return cycles > 0 && item.isEmpty() ? Condition.COMPLETE : Condition.INPUT;
        int amount = samples.isEmpty() ? Math.min(item.getCount(), batchLimit()) : samples();
        var product = new ItemStack(ModItems.ENDERIN_VIAL.get(), amount);
        if (!output.fits(product)) return Condition.OUTPUT;
        int energy = workEnergy(), gas = workGas();
        var hold = payment(energy, gas);
        if (hold != null) return hold;
        if (samples.isEmpty()) {
            samples = feed.pull(amount);
            if (samples.isEmpty()) return Condition.INPUT;
            progress = 0;
        }
        pay(energy, gas);
        progress = Math.min(duration(), progress + efficiency());
        heat = 150 + pressure() - 120 * cooled() / coolingLimit();
        if (progress < duration()) return Condition.RUNNING;
        if (!output.put(product)) throw new IllegalStateException("Reserved vial output changed");
        completed += amount;
        cycles++;
        samples = ItemStack.EMPTY;
        return Condition.COMPLETE;
    }
    @Override public Component statusDetail() {
        if (problem() == null) {
            if (condition == Condition.INPUT) return tr("column.mixture");
            if (condition == Condition.COOLANT) return tr("column.dry");
            if (condition == Condition.OUTPUT) return tr("column.full");
            if (running()) return tr("column.work", samples(), remaining() * interval(), half());
        }
        return super.statusDetail();
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("column.stock", stock, samples(), batchLimit());
            case 1 -> tr("column.made", stored, completed);
            case 2 -> tr("column.cost", workEnergy(), workGas());
            case 3 -> tr("column.sinks", cooled(), coolingLimit(), half());
            default -> tr("column.tip");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!samples.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, samples);
            samples = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!samples.isEmpty()) out.store("samples", ItemStack.CODEC, samples);
        out.putInt("stock", stock);
        out.putInt("stored", stored);
        out.putInt("vials", completed);
        out.putBoolean("cooling_on", coolingEnabled);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        samples = in.read("samples", ItemStack.CODEC)
                .filter(s -> s.is(ModItems.CHORUS_SAMPLE.get()) && s.getCount() <= batchLimit()).orElse(ItemStack.EMPTY);
        stock = Math.clamp(in.getIntOr("stock", 0), 0, 64);
        stored = Math.clamp(in.getIntOr("stored", 0), 0, 64);
        completed = Math.max(0, in.getIntOr("vials", 0));
        coolingEnabled = in.getBooleanOr("cooling_on", true);
        progress = samples.isEmpty() ? cycles == 0 ? 0 : duration() : Math.clamp(progress, 0, duration() - 1);
    }
}
