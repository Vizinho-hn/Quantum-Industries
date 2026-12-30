package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Four successive measurements on one reserved cartridge batch. Never reissue a completed lap. */
public final class Synchrotron extends Facility implements OperatingCurve.Instrument {
    private static final int ARC = 1000, QUARTERS = 4;
    private static final int[] PHASE = {45, 50, 55, 60, 65, 70, 75, 80, 85, 90};
    private ItemStack carriers = ItemStack.EMPTY;
    private int made, interrupted, scans, resets, stock, stored;
    private boolean enhanced = true, gap, docked;
    private long lastPass;

    Synchrotron(BlockPos pos, BlockState state) { super(pos, state); }

    public static int settingsCount() { return PHASE.length; }
    @Override public int settings() { return settingsCount(); }
    @Override public int tiers() { return 3; }
    @Override public int duration() { return QUARTERS * ARC; }
    @Override public boolean locked() { return enabled || !carriers.isEmpty(); }
    @Override public boolean hasClear() { return !enabled && !carriers.isEmpty(); }
    @Override public List<ItemStack> workInProgress() { return List.of(carriers.copy()); }
    public int radius() { return 4 + 3 * tier; }
    public int plane() { return 1 + tier; }
    public BlockPos trapPosition() { return worldPosition.relative(front().getOpposite(), 2 * radius() + 5 + 2 * tier); }
    public boolean docked() { return docked; }
    public int phase() { return PHASE[mode]; }
    public int capacity() { return 1 << tier; }
    public int samples() { return carriers.getCount(); }
    public int completed() { return made; }
    public int marks() { return progress / ARC; }
    public int scans() { return scans; }
    public int resets() { return resets; }
    public int interruptions() { return interrupted; }
    public long lastPass() { return lastPass; }
    public int maxFins() { return 2 + 2 * tier; }
    public int workingFins() { return enhanced ? Math.min(fins(), maxFins()) : 0; }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return enhanced; }
    public int stability() { return 91 + 9 * workingFins() / maxFins(); }
    public int workEnergy() { return (40 + 2 * mode) * (tier + 2); }
    public int workGas() { return 4 + 2 * tier + 2 * workingFins(); }
    public int efficiency() { return performance(phase(), stability()); }

    /** Relative energy gain from one sinusoidal RF cavity. The stability discount is game balance. */
    public static int performance(int degrees, int stability) {
        double gain = Math.sin(Math.toRadians(Math.clamp(degrees, 0, 90)));
        return (int) Math.floor(gain * Math.clamp(stability, 0, 100) + 1.0e-9);
    }
    public static OperatingCurve model(int mode, int stability) {
        return new OperatingCurve(0, 90, PHASE[mode], tr("ring.phase", PHASE[mode]), d -> performance(d, stability));
    }
    @Override public OperatingCurve curve() { return model(mode, stability()); }

    private void segment(Blueprint.Builder b, int x, int z, int offset, Direction face) {
        int h = plane();
        if (offset == 0 || Math.abs(offset) % 3 == 0) {
            for (int y = 0; y < h; y++) {
                if (b.free(x, y, z)) b.add(x, y, z, ModBlocks.INVAR_FRAME.get());
            }
        }
        b.add(x, h, z, offset == 0 ? ModBlocks.RF_CAVITY.get() : ModBlocks.PULSE_GUIDE.get(), face);
        b.air(x, h + 1, z);
    }
    @Override protected Blueprint layout() {
        int r = radius(), h = plane(), end = 2 * r;
        var b = new Blueprint.Builder(worldPosition, front(), end + 1, 2 * h + 1);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(-2, 0, 0, ModBlocks.FE_INLET.get(), SOUTH);
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        b.add(2, 0, 0, ModBlocks.CRYOGENIC_INLET.get(), SOUTH);
        for (int i = -r + 1; i < r; i++) {
            segment(b, i, 0, i, SOUTH);
            segment(b, i, end, i, NORTH);
            segment(b, -r, r + i, i, WEST);
            segment(b, r, r + i, i, EAST);
        }
        for (int x : new int[]{-r, r}) for (int z : new int[]{0, end}) {
            for (int y = 0; y < 2 * h; y++) {
                if (y == h) {
                    // Unrotated bend opens towards local EAST and SOUTH.
                    var direction = z == 0 ? (x < 0 ? WEST : SOUTH) : (x < 0 ? NORTH : EAST);
                    b.add(x, y, z, ModBlocks.BEND_MAGNET.get(), direction);
                } else b.add(x, y, z, frame);
            }
            b.add(x, 2 * h, z, ModBlocks.BEAM_MONITOR.get(), z == 0 ? SOUTH : NORTH);
        }
        // A low service cross brings the four pickups back to the central chamber.
        for (int i = -r + 1; i < r; i++) {
            if (b.free(i, 0, r)) b.add(i, 0, r, frame);
            if (b.free(0, 0, r + i)) b.add(0, 0, r + i, frame);
        }
        for (int side : new int[]{-1, 1}) for (int y = 1; y <= h; y++)
            b.extra(side, y, r, ModBlocks.COOLING_FIN.get());
        for (int y = 1; y < h; y++) b.add(0, y, r, ModBlocks.OPTICAL_CRADLE.get(), SOUTH);
        b.add(0, h, r, ModBlocks.PULSE_CHAMBER.get(), SOUTH);
        return b.build();
    }
    @Override protected boolean option(ServerPlayer user, int code) {
        if (code == settings()) enhanced = !enhanced;
        else if (code < settings()) mode = code;
        else return false;
        return true;
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(carriers);
        carriers = ItemStack.EMPTY;
        gap = false;
        progress = 0;
        return true;
    }
    @Override protected void sample() {
        super.sample();
        var target = trapPosition();
        boolean paired = level instanceof ServerLevel server && server.hasChunkAt(target)
                && server.getBlockEntity(target) instanceof PositronTrap trap && trap.source(server) == this;
        if (paired != docked) {
            docked = paired;
            changed();
        }
        var feed = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        int n = feed == null ? 0 : feed.stock().getCount();
        int o = output == null ? 0 : output.product().getCount();
        if (n != stock || o != stored) {
            stock = n;
            stored = o;
            changed();
        }
        if (carriers.isEmpty() || survey.ready()) return;
        if (survey.fault() == Blueprint.Fault.UNLOADED) {
            pause();
        } else if (progress > 0) {
            progress = 0;
            gap = false;
            resets++;
            changed();
        }
    }
    private void pause() {
        if (!gap && !carriers.isEmpty()) {
            gap = true;
            interrupted++;
            changed();
        }
    }
    private Condition hold(Condition reason) {
        pause();
        return reason;
    }
    @Override protected Condition operate(ServerLevel server) {
        var feed = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        var input = feed.stock();
        if (carriers.isEmpty() && !input.is(ModItems.MINERAL_CARTRIDGE.get()))
            return cycles > 0 && input.isEmpty() ? Condition.COMPLETE : Condition.INPUT;
        int batch = carriers.isEmpty() ? Math.min(capacity(), input.getCount()) : samples();
        var result = new ItemStack(ModItems.PULSE_WITNESS.get(), batch);
        if (!output.fits(result)) return hold(Condition.OUTPUT);
        var reason = payment(workEnergy(), workGas());
        if (reason != null) return hold(reason);
        if (carriers.isEmpty()) {
            carriers = feed.pull(batch);
            if (carriers.isEmpty()) return Condition.INPUT;
            progress = 0;
        }
        gap = false;
        pay(workEnergy(), workGas());
        int target = (marks() + 1) * ARC;
        progress = Math.min(target, progress + efficiency());
        if (progress < target) return Condition.RUNNING;
        scans++;
        lastPass = server.getGameTime();
        if (progress < duration()) return Condition.RUNNING;
        if (!output.put(result)) throw new IllegalStateException("Reserved witness output changed");
        PositronTrap.inject(server, this, batch);
        made += batch;
        cycles++;
        carriers = ItemStack.EMPTY;
        return Condition.COMPLETE;
    }
    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        return switch (condition) {
            case RUNNING -> tr("ring.work", samples(), marks() + 1, workingFins(), maxFins());
            case INPUT -> tr("ring.input");
            case OUTPUT -> tr("ring.output");
            case POWER -> tr("ring.power", workEnergy(), marks());
            case COOLANT -> tr("ring.gas", workGas(), marks());
            case COMPLETE -> tr("ring.done", made, scans);
            default -> super.statusDetail();
        };
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("ring.stock", stock, samples(), capacity(), stored);
            case 1 -> tr("ring.marks", marks(), scans);
            case 2 -> tr("ring.resets", interrupted, resets);
            case 3 -> tr("ring.cost", workEnergy(), workGas());
            default -> tr("ring.tip");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!carriers.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, carriers);
            carriers = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!carriers.isEmpty()) out.store("carriers", ItemStack.CODEC, carriers);
        out.putBoolean("enhanced", enhanced);
        out.putBoolean("docked", docked);
        out.putBoolean("gap", gap);
        out.putLong("last_pass", lastPass);
        out.putInt("made", made);
        out.putInt("scans", scans);
        out.putInt("resets", resets);
        out.putInt("interruptions", interrupted);
        out.putInt("stock", stock);
        out.putInt("stored", stored);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        carriers = in.read("carriers", ItemStack.CODEC)
                .filter(s -> s.is(ModItems.MINERAL_CARTRIDGE.get()) && s.getCount() <= capacity()).orElse(ItemStack.EMPTY);
        enhanced = in.getBooleanOr("enhanced", true);
        docked = in.getBooleanOr("docked", false);
        gap = in.getBooleanOr("gap", false);
        lastPass = in.getLongOr("last_pass", 0);
        made = Math.max(0, in.getIntOr("made", 0));
        scans = Math.max(0, in.getIntOr("scans", 0));
        resets = Math.max(0, in.getIntOr("resets", 0));
        interrupted = Math.max(0, in.getIntOr("interruptions", 0));
        stock = Math.clamp(in.getIntOr("stock", 0), 0, 64);
        stored = Math.clamp(in.getIntOr("stored", 0), 0, 64);
        progress = carriers.isEmpty() ? (cycles == 0 ? 0 : duration()) : Math.clamp(progress, 0, duration() - 1);
    }
}
