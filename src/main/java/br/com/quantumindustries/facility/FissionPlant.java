package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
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

/** Ideal heat-engine trend for a fictional, sealed steam circuit. A stop never refunds burned fuel. */
public final class FissionPlant extends GeneratorFacility implements OperatingCurve.Instrument {
    private static final int[] KELVIN = {530, 550, 575, 600, 625, 650, 680};
    private static final double PEAK = 1 - 296d / 680;
    private int bundles, stored, trips;
    private boolean extraCooling = true;

    FissionPlant(BlockPos pos, BlockState state) { super(pos, state); }

    @Override protected Blueprint layout() { return ReactorVessel.plan(this, true); }
    public static int settingsCount() { return KELVIN.length; }
    @Override public int settings() { return settingsCount(); }
    public int hot() { return KELVIN[mode]; }
    public int baseline() { return tier == 2 ? 4 : 2; }
    @Override public int fullCooling() { return 4 + 2 * tier; }
    public int extra() { return extraCooling ? Math.clamp(fins() - baseline(), 0, fullCooling() - baseline()) : 0; }
    public int cold() { return 336 - 40 * extra() / (fullCooling() - baseline()); }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return extraCooling; }
    @Override public int pulseTicks() { return 5; }
    @Override public int fluidCost() { return 25 * (tier + 1) + 5 * extra(); }
    public int pulses() { return switch (tier) { case 0 -> 60; case 1 -> 72; default -> 80; }; }
    @Override public int duration() { return pulses() * pulseTicks(); }
    public int efficiency() { return performance(hot(), cold()); }
    public int maximumPower() { return 160 * (tier + 1); }
    @Override public int pulseFE() { return 5 * (maximumPower() * efficiency() / 100) * ServiceHatch.REACTOR_SCALE; }
    public int trips() { return trips; }
    public int bundles() { return bundles; }
    public int stored() { return stored; }
    public int idealLimit() { return (int) Math.round(100 * (1 - cold() / (double) hot())); }
    public static int performance(int hot, int cold) {
        int upper = Math.min(hot, 680);
        if (upper <= 0 || upper <= cold) return 0;
        return (int) Math.round(100 * (1 - Math.max(cold, 296) / (double) upper) / PEAK);
    }
    public static OperatingCurve model(int step, int cold) {
        int hot = KELVIN[step];
        return new OperatingCurve(296, 680, hot, tr("nuclear.temp", hot, cold), t -> performance(t, cold));
    }
    @Override public OperatingCurve curve() { return model(mode, cold()); }

    @Override protected boolean option(ServerPlayer user, int code) {
        if (code == settings()) extraCooling = !extraCooling;
        else if (code < settings()) mode = code;
        else return false;
        return true;
    }
    @Override protected void sample() {
        super.sample();
        var input = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        int fresh = input == null ? 0 : input.stock().getCount();
        int spent = output == null ? 0 : output.product().getCount();
        if (fresh != bundles || spent != stored) {
            bundles = fresh;
            stored = spent;
            changed();
        }
    }
    @Override protected boolean eligible(ServerLevel server) {
        if (server.hasNeighborSignal(worldPosition)) {
            hold = Condition.TRIPPED;
            condition = Condition.RESUME;
            changed();
            return false;
        }
        return super.eligible(server);
    }
    @Override protected void stopped() {
        if (enabled && hold == null && (progress > 0 || condition == Condition.TRIPPED)) {
            hold = condition;
            enabled = false;
            trips++;
            changed();
        }
    }
    @Override protected Condition checkSupply(ServerLevel server) {
        if (server.hasNeighborSignal(worldPosition)) return Condition.TRIPPED;
        var buffer = port(FE_OUTLET);
        if (buffer.capacity() - buffer.energy() < pulseFE()) return Condition.SATURATED;
        return port(WATER_INLET).water() < fluidCost() ? Condition.WATER : null;
    }
    @Override protected Condition pulse(ServerLevel server) {
        var input = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        if (progress == 0 && !input.stock().is(ModItems.FUEL_BUNDLE.get()))
            return cycles > 0 && input.stock().isEmpty() ? Condition.COMPLETE : Condition.INPUT;
        var spent = new ItemStack(ModItems.SPENT_BUNDLE.get());
        if (!output.fits(spent)) return Condition.OUTPUT;
        var reason = checkSupply(server);
        if (reason != null) return reason;
        if (progress == 0 && input.pull(1).isEmpty()) return Condition.INPUT;
        generate();
        heat = hot();
        br.com.quantumindustries.radiation.RadiationSystem.onReactorPulse(server, worldPosition);
        if (progress < duration()) return Condition.RUNNING;
        if (!output.put(spent)) throw new IllegalStateException("Spent fuel destination changed");
        cycles++;
        progress = 0;
        return Condition.COMPLETE;
    }
    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        if (hold == Condition.TRIPPED) return tr("nuclear.trip");
        if (hold != null) return super.statusDetail();
        return switch (condition) {
            case INPUT -> tr("nuclear.need");
            case OUTPUT -> tr("nuclear.empty");
            case WATER -> tr("nuclear.dry", fluidCost());
            case RUNNING -> tr("nuclear.run", progress / 5, pulses(), fluidCost(), idealLimit());
            case COMPLETE -> tr("nuclear.done", cycles, trips);
            default -> super.statusDetail();
        };
    }
    @Override public Component line(int line) {
        return switch (line) {
            case 0 -> tr("nuclear.rate", grouped(lastOutput()), grouped(ratedPower()));
            case 1 -> tr("nuclear.stock", bundles, stored, cycles);
            case 2 -> tr("nuclear.sink", extra(), fullCooling() - baseline(), fluidCost());
            case 3 -> tr("nuclear.product", grouped(generated()), used);
            default -> tr("nuclear.tip");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (progress > 0 && level instanceof ServerLevel server) {
            Block.popResource(server, pos, new ItemStack(ModItems.SPENT_BUNDLE.get()));
            br.com.quantumindustries.radiation.RadiationSystem.onReactorBreach(server, pos);
            progress = 0;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("bundles", bundles);
        out.putInt("stored", stored);
        out.putInt("trips", trips);
        out.putBoolean("extra_cooling", extraCooling);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        bundles = Math.clamp(in.getIntOr("bundles", 0), 0, 64);
        stored = Math.clamp(in.getIntOr("stored", 0), 0, 64);
        trips = Math.max(0, in.getIntOr("trips", 0));
        extraCooling = in.getBooleanOr("extra_cooling", true);
        progress = 5 * Math.clamp(progress / 5, 0, pulses() - 1);
    }
}
