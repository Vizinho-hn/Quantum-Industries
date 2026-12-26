package br.com.quantumindustries.facility;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.BlockPos;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** The external port stores the FE. Generated, buffered and exported energy are different readings. */
public abstract class GeneratorFacility extends Facility {
    private long generated;
    private int lastOutput;
    private long lastPulse = -1;
    protected Condition hold;

    protected GeneratorFacility(BlockPos pos, BlockState state) { super(pos, state); }
    @Override public int tiers() { return 3; }
    @Override public int settings() { return 3; }
    public abstract int fullCooling();
    public abstract int pulseFE();
    public abstract int fluidCost();
    /** Water that leaves with each pulse. A closed circuit only has to be full. */
    protected int fluidLoss() { return fluidCost(); }
    public boolean wet() { return true; }
    public int pulseTicks() {
        return mode == 1 ? 5 : 5 * Math.max(1, Math.ceilDiv(fullCooling(), Math.max(1, fins())));
    }
    public int ratedPower() { return pulseFE() / pulseTicks(); }
    public int lastOutput() { return running() ? lastOutput : 0; }
    public long generated() { return generated; }
    public int margin() { return 100 * fins() / fullCooling() - 100; }
    public boolean needsReset() { return hold != null; }
    @Override protected int interval() { return !enabled ? 10 : early() ? (int) (lastPulse + pulseTicks() - level.getGameTime()) : pulseTicks(); }
    private boolean early() {
        long since = level == null || lastPulse < 0 ? -1 : level.getGameTime() - lastPulse;
        return since >= 0 && since < pulseTicks();
    }
    /** A button makes the console look again at once, but the heat of the last pulse still has to leave. */
    @Override protected final Condition operate(ServerLevel server) {
        return early() ? condition == Condition.COMPLETE ? condition : Condition.RUNNING : pulse(server);
    }
    protected abstract Condition pulse(ServerLevel server);
    @Override protected boolean eligible(ServerLevel server) { hold = null; return true; }
    @Override protected Condition resting() { return hold == null ? Condition.HALTED : Condition.RESUME; }
    @Override protected void sample() {
        var outlet = port(FE_OUTLET);
        var loop = port(wet() ? WATER_INLET : CRYOGENIC_INLET);
        setReadings(outlet == null ? 0 : outlet.energy(), loop == null ? 0 : wet() ? loop.water() : loop.coolant(),
                loop == null ? 0 : loop.product().getCount());
    }
    protected Condition checkSupply(ServerLevel server) {
        if (mode == 2 && !server.hasNeighborSignal(worldPosition)) return Condition.IDLE;
        if (mode == 1 && fins() < fullCooling()) return Condition.DISSIPATION;
        var outlet = port(FE_OUTLET);
        if (outlet.capacity() - outlet.energy() < pulseFE()) return Condition.SATURATED;
        if (wet()) return port(WATER_INLET).water() < fluidCost() ? Condition.WATER : null;
        return payment(0, fluidCost());
    }
    protected void generate() {
        // All checks run on the same server tick before either balance changes.
        if (wet()) {
            int loss = fluidLoss();
            if (loss > 0 && !port(WATER_INLET).consumeWater(loss)) throw new IllegalStateException("Fluid reservation lost");
            used += loss;
        } else pay(0, fluidCost());
        if (!port(FE_OUTLET).deposit(pulseFE())) throw new IllegalStateException("Output buffer changed during generation");
        generated += pulseFE();
        lastPulse = level.getGameTime();
        lastOutput = ratedPower();
        heat = Math.min(900, 150 + 500 * fullCooling() / Math.max(fullCooling(), fins()) * 5 / pulseTicks());
        progress += 5;
        changed();
    }
    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        if (hold != null) return tr("generator.reset", hold.text());
        if (condition == Condition.IDLE && mode == 2) return tr("generator.signal");
        return super.statusDetail();
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("generated_fe", generated);
        out.putInt("last_output", lastOutput);
        out.putLong("last_pulse", lastPulse);
        if (hold != null) out.putString("hold", hold.name());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        generated = Math.max(0, in.getLongOr("generated_fe", 0));
        lastOutput = Math.max(0, in.getIntOr("last_output", 0));
        lastPulse = in.getLongOr("last_pulse", -1);
        hold = null;
        String key = in.getStringOr("hold", "");
        for (var value : Condition.values()) if (value.name().equals(key)) hold = value;
    }
}
