package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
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

public final class Calibration extends Facility implements OperatingCurve.Instrument {
    // At the original 65% operating point four 5-tick exposures make one reading.
    private static final int DOSE = 260;
    private static final int[] ANGLE = {-32, -26, -20, -14, -8, -4, 0, 4, 8, 14, 20, 26, 32};

    private enum Job {
        CORE(10, 120, 50, 0), PANEL(10, 120, 50, 1), PACK(16, 210, 90, 8);

        final int readings, power, coolant, panels;

        Job(int readings, int power, int coolant, int panels) {
            this.readings = readings;
            this.power = power;
            this.coolant = coolant;
            this.panels = panels;
        }

        static Job of(ItemStack input) {
            if (input.is(ModItems.RAW_CORE.get())) return CORE;
            if (input.is(ModItems.PANEL_BLANK.get())) return PANEL;
            if (input.is(ModItems.PANEL_PACK.get())) return PACK;
            return null;
        }

        ItemStack result(int lot) {
            return this == CORE ? new ItemStack(ModItems.CALIBRATED_CORE.get()) : OrbitalPanel.stamp(lot, panels);
        }
    }

    private Job job = Job.CORE;
    private int dose, lot;
    private boolean extraCooling, chilled;
    private ItemStack specimen = ItemStack.EMPTY;
    private int pauses;
    private long receipt;

    Calibration(BlockPos pos, BlockState state) { super(pos, state); }
    @Override protected Blueprint layout() {
        var b = new Blueprint.Builder(worldPosition, front(), 3, 3);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        b.add(0, 0, 2, ModBlocks.FE_INLET.get(), NORTH);
        b.add(1, 0, 1, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        b.add(-1, 0, 1, ModBlocks.COOLING_FIN.get());
        b.add(0, 0, 1, ModBlocks.OPTICAL_CRADLE.get());
        for (int side : new int[]{-1, 1}) {
            b.add(side, 0, 2, frame);
            b.add(side, 1, 2, frame);
            b.add(side, 2, 2, frame);
            b.add(side, 2, 1, frame);
        }
        b.add(0, 2, 2, frame);
        b.add(0, 2, 1, ModBlocks.OPTICAL_CRADLE.get());
        b.air(0, 1, 1);
        return b.build();
    }
    public static int settingsCount() { return ANGLE.length; }
    @Override public int settings() { return settingsCount(); }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return extraCooling; }
    @Override protected boolean option(ServerPlayer user, int code) {
        if (code == settings()) extraCooling = !extraCooling;
        else if (code < settings()) mode = code;
        else return false;
        return true;
    }

    public static int intensity(int angle, boolean cold) {
        double projection = Math.cos(Math.toRadians(Math.clamp(angle, -90, 90)));
        return (int) Math.round((cold ? 100 : 91) * projection * projection);
    }
    public static OperatingCurve model(int setting, boolean cold) {
        int angle = ANGLE[setting];
        return new OperatingCurve(-90, 90, angle, tr("optics.angle", angle), a -> intensity(a, cold));
    }
    @Override public OperatingCurve curve() { return model(mode, extraCooling); }
    public int efficiency() { return intensity(ANGLE[mode], extraCooling); }
    public ItemStack specimen() { return specimen.copy(); }
    @Override public java.util.List<ItemStack> workInProgress() { return java.util.List.of(specimen()); }
    public int readings() { return progress / 20; }
    public int lot() { return lot; }
    public int panels() { return job.panels; }
    public int pauses() { return pauses; }
    public int nitrogen() { return job.coolant + (chilled || extraCooling ? 10 : 0); }
    @Override public int duration() { return 20 * job.readings; }
    @Override public boolean hasClear() { return !specimen.isEmpty() && !enabled; }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(specimen);
        specimen = ItemStack.EMPTY;
        progress = dose = lot = 0;
        chilled = false;
        return true;
    }

    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("optics.readings", readings(), job.readings);
            case 1 -> tr("optics.price", job.power, nitrogen());
            case 2 -> job == Job.CORE ? tr("lab.supply") : tr("optics.output", panels(), lot);
            case 3 -> tr("lab.receipt", receipt, pauses);
            default -> tr("optics.tip");
        };
    }
    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        return switch (condition) {
            case INPUT -> tr("optics.need");
            case OUTPUT -> tr("optics.space", Math.max(1, panels()));
            case RUNNING -> tr("optics.light", ANGLE[mode], efficiency(), readings(), job.readings);
            case COMPLETE -> job == Job.CORE ? super.statusDetail() : tr("optics.done", panels(), lot);
            default -> super.statusDetail();
        };
    }

    @Override protected Condition operate(ServerLevel server) {
        var input = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        if (specimen.isEmpty()) {
            var stock = input.stock();
            var next = Job.of(stock);
            if (next == null) return cycles > 0 && stock.isEmpty() ? Condition.COMPLETE : Condition.INPUT;
            // One uncollected stack is one lot. Pipes may empty it even during the next measurement.
            int existing = OrbitalPanel.lot(output.product());
            if (job != next) {
                job = next;
                progress = lot = 0;
                changed();
            }
            if (!output.fits(job.result(existing))) return Condition.OUTPUT;
            var reason = payment(job.power, nitrogen());
            if (reason != null) return reason;
            specimen = input.pull(1);
            if (specimen.isEmpty()) return Condition.INPUT;
            lot = job == Job.CORE ? 0 : existing > 0 ? existing : server.getRandom().nextInt(900000) + 100000;
            progress = dose = 0;
        } else {
            if (!output.fits(job.result(lot))) return Condition.OUTPUT;
            var reason = payment(job.power, nitrogen());
            if (reason != null) return reason;
        }
        load = cooling = 1;
        heat = 180 + (progress % 20) * 20;
        int measured = readings();
        // Changing the knob cannot undo a cooling charge already incurred by the current exposure.
        chilled |= extraCooling;
        dose += efficiency();
        if (dose >= DOSE) {
            pay(job.power, nitrogen());
            dose -= DOSE;
            chilled = dose > 0 && extraCooling;
            measured++;
            server.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(),
                    net.minecraft.sounds.SoundSource.BLOCKS, .28f, .62f + measured / 16f);
        }
        changed();
        progress = measured * 20 + 20 * dose / DOSE;
        if (measured < job.readings) return Condition.RUNNING;
        if (!output.put(job.result(lot))) throw new IllegalStateException("Calibration outlet changed");
        specimen = ItemStack.EMPTY;
        progress = duration();
        dose = 0;
        chilled = false;
        cycles++;
        receipt = server.getGameTime();
        return Condition.COMPLETE;
    }
    @Override protected void stopped() {
        if (!specimen.isEmpty() && dose > 0) {
            progress -= progress % 20;
            dose = 0;
            chilled = false;
            pauses++;
            changed();
        }
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!specimen.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, specimen);
            specimen = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!specimen.isEmpty()) out.store("specimen", ItemStack.CODEC, specimen);
        out.putInt("pauses", pauses);
        out.putLong("receipt", receipt);
        out.putInt("batch", panels());
        out.putInt("lot", lot);
        out.putInt("dose", dose);
        out.putBoolean("extra_cooling", extraCooling);
        out.putBoolean("chilled", chilled);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        specimen = in.read("specimen", ItemStack.CODEC)
                .filter(s -> Job.of(s) != null && s.getCount() == 1).orElse(ItemStack.EMPTY);
        pauses = Math.max(0, in.getIntOr("pauses", 0));
        receipt = in.getLongOr("receipt", 0);
        job = specimen.isEmpty() ? switch (in.getIntOr("batch", 0)) {
            case 1 -> Job.PANEL;
            case 8 -> Job.PACK;
            default -> Job.CORE;
        } : Job.of(specimen);
        lot = job == Job.CORE ? 0 : Math.max(0, in.getIntOr("lot", 0));
        extraCooling = in.getBooleanOr("extra_cooling", false);
        dose = specimen.isEmpty() ? 0 : Math.clamp(in.getIntOr("dose", (progress % 20) * DOSE / 20), 0, DOSE - 1);
        chilled = dose > 0 && in.getBooleanOr("chilled", false);
        progress = specimen.isEmpty() ? (progress > 0 && cycles > 0 ? duration() : 0)
                : Math.clamp(readings(), 0, job.readings - 1) * 20 + dose * 20 / DOSE;
    }
}
