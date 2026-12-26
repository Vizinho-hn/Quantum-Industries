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

/** Pulsed D + He-3 reactor. All electrical values and the gain curve are game quantities. */
public final class FusionPlant extends Facility implements OperatingCurve.Instrument {
    private static final int[] CONFINEMENT = {95, 110, 125, 140, 160, 180, 200};
    private boolean coolingEnabled;
    private int warmup, pulse, deuterium, helium, waste, empties, buffer, lastOutput, rounds;
    private long generated, lastStep = -1;
    private boolean charged;

    FusionPlant(BlockPos pos, BlockState state) { super(pos, state); }
    public static int settingsCount() { return CONFINEMENT.length; }
    @Override public int settings() { return settingsCount(); }
    @Override public int tiers() { return 3; }
    public int outlets() { return 2 << tier; }
    public int baseline() { return 2 * (tier + 1); }
    public int finLimit() { return 2 * baseline(); }
    public boolean cold() { return coolingEnabled && fins() == finLimit(); }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return coolingEnabled; }
    public int pulses() { return 60 + 20 * tier; }
    public int warmSteps() { return 16 + 8 * tier; }
    public int startCost() { return 320 + tier * 160; }
    public int gasPerStep() { return 10 * (tier + 1) * (cold() ? 2 : 1); }
    public int capacity() { return outlets() * ServiceHatch.OUTLET_CAPACITY; }
    public int ratedPower() { return outlets() * (320 + tier * 80) * ServiceHatch.REACTOR_SCALE; }
    public int power() { return (320 + tier * 80) * outlets() * curve().percent() / 100 * ServiceHatch.REACTOR_SCALE; }
    public int lastOutput() { return running() || condition == Condition.COMPLETE ? lastOutput : 0; }
    public int buffer() { return buffer; }
    public int pulse() { return pulse; }
    public int warmup() { return warmup; }
    public int deuterium() { return deuterium; }
    public int helium() { return helium; }
    public int waste() { return waste; }
    public int empties() { return empties; }
    public int starts() { return rounds; }
    public boolean charged() { return charged; }
    public long generated() { return generated; }
    @Override public int duration() { return (warmSteps() + pulses()) * 5; }
    @Override public boolean locked() { return enabled || pulse != 0; }

    // Relative capture of a population with an exponential lifetime. This is not fusion efficiency.
    public static int response(int x, boolean cold) {
        double fraction = -Math.expm1(-Math.clamp(x, 0, 200) / 100d);
        return (int) Math.round((cold ? 100 : 92) * fraction / -Math.expm1(-2));
    }
    public static OperatingCurve model(int index, boolean cold) {
        int x = CONFINEMENT[Math.clamp(index, 0, CONFINEMENT.length - 1)];
        return new OperatingCurve(0, 200, x, tr("fusion.field", x), v -> response(v, cold));
    }
    @Override public OperatingCurve curve() { return model(mode, cold()); }
    @Override protected boolean option(ServerPlayer user, int code) {
        if (code < settings()) mode = code;
        else if (code == settings()) coolingEnabled = !coolingEnabled;
        else return false;
        return true;
    }
    @Override protected Blueprint layout() { return Torus.plan(this); }
    @Override protected int interval() {
        if (!enabled) return 15;
        long elapsed = level == null ? 0 : level.getGameTime() - lastStep;
        return lastStep >= 0 && elapsed > 0 && elapsed < 5 ? (int) (5 - elapsed) : 5;
    }

    private static int stock(ServiceHatch port, boolean input) {
        return port == null ? 0 : (input ? port.stock() : port.product()).getCount();
    }
    @Override protected void sample() {
        super.sample();
        int d = stock(survey.port(1, MATERIAL_INLET), true);
        int h = stock(survey.port(2, MATERIAL_INLET), true);
        int ash = stock(survey.port(1, MATERIAL_OUTLET), false);
        int n = stock(survey.port(2, MATERIAL_OUTLET), false);
        int energy = 0;
        for (var outlet : survey.all(FE_OUTLET)) energy += outlet.energy();
        if (deuterium != d || helium != h || waste != ash || empties != n || buffer != energy) {
            deuterium = d;
            helium = h;
            waste = ash;
            empties = n;
            buffer = energy;
            changed();
        }
    }

    @Override protected void stopped() {
        if (enabled && condition == Condition.COMPLETE) return;
        // Interruption quenches the field. A partly used pair never returns as fresh fuel.
        if (charged || warmup > 0 || lastOutput > 0) {
            charged = false;
            warmup = lastOutput = 0;
            progress = pulse * 5;
            changed();
        }
    }
    /** Prefer balanced extraction, then redirect any excess to the other outlets. */
    private static void distribute(List<ServiceHatch> terminals, int energy) {
        int left = energy;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            int n = terminals.size();
            for (var outlet : terminals) {
                int room = outlet.capacity() - outlet.energy();
                int add = Math.min(room, pass == 0 ? Math.ceilDiv(left, n) : left);
                if (add > 0 && !outlet.deposit(add)) throw new IllegalStateException("Fusion output lost");
                n--;
                left -= add;
            }
        }
        if (left != 0) throw new IllegalStateException("Unallocated pulse");
    }
    @Override protected Condition operate(ServerLevel server) {
        long now = server.getGameTime();
        if (server.hasNeighborSignal(worldPosition)) return Condition.HALTED;
        if (lastStep >= 0 && now >= lastStep && now - lastStep < 5) return condition;
        if (lastStep >= 0 && now - lastStep > 5 && warmup > 0) {
            charged = false;
            warmup = lastOutput = 0;
            progress = pulse * 5;
            changed();
        }
        var d = survey.port(1, MATERIAL_INLET);
        var h = survey.port(2, MATERIAL_INLET);
        var ash = survey.port(1, MATERIAL_OUTLET);
        var empty = survey.port(2, MATERIAL_OUTLET);
        var product = new ItemStack(ModItems.HELIUM4_CYLINDER.get());
        var shell = new ItemStack(ModItems.EMPTY_CYLINDER.get());
        if (pulse == 0 && (!d.stock().is(ModItems.DEUTERIUM_CYLINDER.get()) || !h.stock().is(ModItems.HELIUM3_CYLINDER.get())))
            return Condition.INPUT;
        if (!ash.fits(product) || !empty.fits(shell)) return Condition.OUTPUT;
        int energy = power() * 5;
        if (capacity() - buffer < energy) return Condition.SATURATED;
        var hold = payment(charged ? 0 : startCost(), gasPerStep());
        if (hold != null) return hold;
        lastStep = now;
        lastOutput = 0;
        if (!charged) {
            pay(startCost(), gasPerStep());
            if (++warmup == warmSteps()) {
                charged = true;
                rounds++;
            }
            progress = (warmup + pulse) * 5;
            return Condition.RUNNING;
        }
        if (pulse == 0) {
            d.pull(1);
            h.pull(1);
        }
        pay(0, gasPerStep());
        distribute(survey.all(FE_OUTLET), energy);
        generated += energy;
        lastOutput = energy / 5;
        progress = (warmup + ++pulse) * 5;
        if (pulse < pulses()) return Condition.RUNNING;
        if (!ash.put(product) || !empty.put(shell)) throw new IllegalStateException("Fusion exhaust changed");
        pulse = 0;
        cycles++;
        return Condition.COMPLETE;
    }
    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        return switch (condition) {
            case HALTED -> enabled ? tr("fusion.pause") : super.statusDetail();
            case INPUT -> tr("fusion.feed");
            case OUTPUT -> tr("fusion.drain");
            case SATURATED -> tr("fusion.full", outlets());
            case POWER -> tr("fusion.ignition", startCost());
            case COOLANT -> tr("fusion.dry", gasPerStep());
            case RUNNING -> lastOutput == 0 ? tr("fusion.ramp", warmup, warmSteps(), startCost())
                    : tr("fusion.firing", pulse, pulses(), grouped(lastOutput));
            case COMPLETE -> tr("fusion.done", cycles);
            default -> super.statusDetail();
        };
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("fusion.production", grouped(lastOutput()), grouped(power()));
            case 1 -> tr("fusion.stock", deuterium, helium, waste);
            case 2 -> tr("fusion.loops", fins(), finLimit(), gasPerStep());
            case 3 -> tr("fusion.grid", outlets(), grouped(buffer));
            default -> tr("fusion.tip");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && pulse > 0) {
            pulse = 0;
            Block.popResource(server, pos, new ItemStack(ModItems.EMPTY_CYLINDER.get(), 2));
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putLong("output_fe", generated);
        out.putLong("latest_pulse", lastStep);
        out.putInt("ramp", warmup);
        out.putInt("pulse", pulse);
        out.putInt("starts", rounds);
        out.putInt("deuterium", deuterium);
        out.putInt("helium3", helium);
        out.putInt("helium4", waste);
        out.putInt("empties", empties);
        out.putInt("storage", buffer);
        out.putInt("rate", lastOutput);
        out.putBoolean("extra", coolingEnabled);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        generated = Math.max(0, in.getLongOr("output_fe", 0));
        lastStep = in.getLongOr("latest_pulse", -1);
        warmup = Math.clamp(in.getIntOr("ramp", 0), 0, warmSteps());
        charged = warmup == warmSteps();
        pulse = Math.clamp(in.getIntOr("pulse", 0), 0, pulses() - 1);
        rounds = Math.max(0, in.getIntOr("starts", 0));
        deuterium = Math.clamp(in.getIntOr("deuterium", 0), 0, 64);
        helium = Math.clamp(in.getIntOr("helium3", 0), 0, 64);
        waste = Math.clamp(in.getIntOr("helium4", 0), 0, 64);
        empties = Math.clamp(in.getIntOr("empties", 0), 0, 64);
        buffer = Math.clamp(in.getIntOr("storage", 0), 0, capacity());
        lastOutput = Math.clamp(in.getIntOr("rate", 0), 0, ratedPower());
        coolingEnabled = in.getBooleanOr("extra", false);
        progress = Math.clamp(progress, 0, duration());
    }
}
