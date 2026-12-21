package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/**
 * 15x15x5 closed-ring Particle Accelerator facility with RF frequency tuning,
 * thermal drift, four-quadrant pulse tracing, and pulse witness emission.
 */
public final class ParticleAccelerator extends Facility {
    private static final int[][] PIERS = {
            {-7, 0}, {7, 0}, {7, 14}, {-7, 14},
            {-4, 0}, {4, 0}, {-4, 14}, {0, 14}, {4, 14},
            {-7, 3}, {-7, 7}, {-7, 11}, {7, 3}, {7, 7}, {7, 11}
    };
    private static final int[][] YOKES = {
            {-7, 0}, {7, 0}, {7, 14}, {-7, 14},
            {-1, 0}, {1, 0}, {0, 14}, {-7, 7}, {7, 7}
    };
    private static final int[][] FIN_SOCKETS = {
            {-4, 0}, {4, 0}, {7, 3}, {7, 11},
            {-4, 14}, {4, 14}, {-7, 3}, {-7, 11}
    };
    private static final int[][] CROWN_CAPS = {
            {-7, 0}, {7, 0}, {7, 14}, {-7, 14},
            {0, 0}, {0, 14}, {-7, 7}, {7, 7}
    };

    private ItemStack cartridge = ItemStack.EMPTY;
    private int tuningStep = AcceleratorPhysics.DEFAULT_STEP;
    private int completedQuadrants;
    private int quadrantProgress;
    private int runFe;
    private int runN2;
    private int failedQuadrant;
    private int pauses;
    private final int[] marks = new int[4];
    private boolean tripped;
    private boolean hasCartridgeClient;

    ParticleAccelerator(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    protected Blueprint layout() {
        var b = new Blueprint.Builder(worldPosition, front(), 15, 15, 5, 0);
        var frame = ModBlocks.INVAR_FRAME.get();
        var guide = ModBlocks.ACCELERATOR_GUIDE.get();
        var corner = ModBlocks.ACCELERATOR_CORNER.get();
        var cradle = ModBlocks.OPTICAL_CRADLE.get();
        var fin = ModBlocks.COOLING_FIN.get();

        // Layer 0: service hatches beside console (0,0,0) + 15 pier bases
        b.add(-2, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(-1, 0, 0, ModBlocks.FE_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.CRYOGENIC_INLET.get(), SOUTH);
        b.add(2, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        for (int[] p : PIERS) b.add(p[0], 0, p[1], frame);

        // Layer 1: 15 pier columns + optical cradle above console
        b.add(0, 1, 0, cradle);
        for (int[] p : PIERS) b.add(p[0], 1, p[1], frame);

        // Layer 2: closed 15x15 synchrotron ring
        b.add(-7, 2, 14, corner, NORTH);
        b.add(7, 2, 14, corner, EAST);
        b.add(7, 2, 0, corner, SOUTH);
        b.add(-7, 2, 0, corner, WEST);
        for (int x = -6; x <= 6; x++) {
            if (x != 0) b.add(x, 2, 0, guide, SOUTH);
            b.add(x, 2, 14, guide, NORTH);
        }
        for (int z = 1; z <= 13; z++) {
            b.add(7, 2, z, guide, EAST);
            b.add(-7, 2, z, guide, WEST);
        }
        b.air(0, 2, 0);

        // Layer 3: top optical cradle + 9 structural yokes + 8 optional cooling fin sockets
        b.add(0, 3, 0, cradle);
        for (int[] y : YOKES) b.add(y[0], 3, y[1], frame);
        for (int[] s : FIN_SOCKETS) b.extra(s[0], 3, s[1], fin);

        // Layer 4: 8 crown caps
        for (int[] c : CROWN_CAPS) b.add(c[0], 4, c[1], frame);

        return b.build();
    }

    public int tuningStep() { return tuningStep; }
    public int frequencyMHz() { return AcceleratorPhysics.frequencyMHz(tuningStep); }
    public double efficiency() { return AcceleratorPhysics.efficiency(frequencyMHz(), fins(), heat); }
    public int efficiencyPercent() { return AcceleratorPhysics.efficiencyPercent(frequencyMHz(), fins(), heat); }
    public AcceleratorPhysics.Regime regime() { return AcceleratorPhysics.regime(frequencyMHz(), fins(), heat); }
    public int completedQuadrants() { return completedQuadrants; }
    public int quadrantProgress() { return quadrantProgress; }
    public int quadrantDuration() { return AcceleratorPhysics.quadrantTicks(efficiency()); }
    public int failedQuadrant() { return failedQuadrant; }
    public int pauses() { return pauses; }
    public boolean tripped() { return tripped; }
    public boolean hasCartridge() { return level != null && level.isClientSide() ? hasCartridgeClient : !cartridge.isEmpty(); }

    @Override public List<ItemStack> workInProgress() { return List.of(cartridge.copy()); }
    @Override public boolean hasTuning() { return true; }
    @Override public boolean hasClear() { return !cartridge.isEmpty() && !enabled; }
    @Override public int duration() { return 100; }

    @Override
    protected boolean tune(int delta) {
        int next = Math.clamp(tuningStep + delta, 0, AcceleratorPhysics.STEP_COUNT - 1);
        if (next == tuningStep) return false;
        tuningStep = next;
        changed();
        return true;
    }

    @Override
    protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(cartridge);
        cartridge = ItemStack.EMPTY;
        completedQuadrants = 0;
        quadrantProgress = 0;
        progress = 0;
        failedQuadrant = 0;
        runFe = 0;
        runN2 = 0;
        Arrays.fill(marks, 0);
        return true;
    }

    @Override
    protected Condition operate(ServerLevel server) {
        if (tripped && heat > AcceleratorPhysics.HEAT_RECOVER) {
            return Condition.TEMP;
        }
        tripped = false;
        if (heat >= AcceleratorPhysics.HEAT_TRIP) {
            tripped = true;
            failedQuadrant = completedQuadrants + 1;
            pauses++;
            changed();
            return Condition.TEMP;
        }

        var input = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        if (cartridge.isEmpty() && !input.stock().is(ModItems.MINERAL_CARTRIDGE.get())) {
            return cycles > 0 && input.stock().isEmpty() ? Condition.COMPLETE : Condition.INPUT;
        }
        var witnessPreview = new ItemStack(ModItems.PULSE_WITNESS.get());
        if (!output.fits(witnessPreview)) {
            if (!cartridge.isEmpty()) failedQuadrant = completedQuadrants + 1;
            return Condition.OUTPUT;
        }

        double eff = efficiency();
        int feCost = AcceleratorPhysics.quadrantFe(eff);
        int n2Cost = AcceleratorPhysics.quadrantN2(eff);
        int qTicks = AcceleratorPhysics.quadrantTicks(eff);

        var blocked = payment(feCost, n2Cost);
        if (blocked != null) {
            if (!cartridge.isEmpty()) failedQuadrant = completedQuadrants + 1;
            return blocked;
        }

        if (cartridge.isEmpty()) {
            cartridge = input.pull(1);
            completedQuadrants = 0;
            quadrantProgress = 0;
            runFe = 0;
            runN2 = 0;
            Arrays.fill(marks, 0);
            progress = 0;
        }

        failedQuadrant = 0;
        load = 1;
        cooling = fins();
        heat = Math.clamp(heat + AcceleratorPhysics.heatDelta(frequencyMHz(), fins(), heat), 0, 1000);
        quadrantProgress += 5;
        progress = completedQuadrants * 25 + Math.min(25, 25 * quadrantProgress / qTicks);
        changed();

        if (quadrantProgress >= qTicks) {
            pay(feCost, n2Cost);
            runFe += feCost;
            runN2 += n2Cost;
            marks[completedQuadrants] = (int) Math.min(Integer.MAX_VALUE, server.getGameTime());
            completedQuadrants++;
            quadrantProgress = 0;
            progress = completedQuadrants * 25;
            server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(),
                    SoundSource.BLOCKS, 0.30f, 0.70f + completedQuadrants * 0.14f);

            if (completedQuadrants >= 4) {
                output.put(PulseWitnessItem.stamp(
                        efficiencyPercent(), frequencyMHz(), runFe, runN2, marks, server.getGameTime()));
                cartridge = ItemStack.EMPTY;
                completedQuadrants = 0;
                quadrantProgress = 0;
                progress = duration();
                cycles++;
                server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(),
                        SoundSource.BLOCKS, 0.35f, 1.2f);
                return Condition.COMPLETE;
            }
        }
        return Condition.RUNNING;
    }

    @Override
    protected void stopped() {
        if (!cartridge.isEmpty() && quadrantProgress > 0) {
            quadrantProgress = 0;
            progress = completedQuadrants * 25;
            pauses++;
            changed();
        }
    }

    @Override
    protected void onStructureBroken() {
        if (!cartridge.isEmpty() && (completedQuadrants > 0 || quadrantProgress > 0)) {
            completedQuadrants = 0;
            quadrantProgress = 0;
            progress = 0;
            runFe = 0;
            runN2 = 0;
            Arrays.fill(marks, 0);
            pauses++;
            changed();
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!cartridge.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, cartridge);
            cartridge = ItemStack.EMPTY;
        }
    }

    private int quadrantOf(BlockPos target) {
        Direction f = front();
        Direction right = f.getCounterClockWise();
        Direction back = f.getOpposite();
        int dx = (target.getX() - worldPosition.getX()) * right.getStepX()
                + (target.getZ() - worldPosition.getZ()) * right.getStepZ();
        int dz = (target.getX() - worldPosition.getX()) * back.getStepX()
                + (target.getZ() - worldPosition.getZ()) * back.getStepZ();
        if (dz <= 0 || (dx > 0 && dz < 7)) return 1;
        if (dx >= 7 || (dz <= 7 && dx >= 0)) return 2;
        if (dz >= 14 || (dx < 0 && dz >= 7)) return 3;
        return 4;
    }

    @Override
    public Component statusDetail() {
        var error = problem();
        if (error != null) {
            return tr("accel.ring_fault", quadrantOf(error.pos()), super.statusDetail());
        }
        if (failedQuadrant > 0 && !running() && condition != Condition.COMPLETE && condition != Condition.HALTED) {
            return tr("accel.quadrant_fault", failedQuadrant, condition.text());
        }
        if (running() && regime() == AcceleratorPhysics.Regime.HEATING) {
            return tr("accel.warn.heating");
        }
        return super.statusDetail();
    }

    @Override
    public Component line(int index) {
        double eff = efficiency();
        return switch (index) {
            case 0 -> tr("accel.quadrants", completedQuadrants, frequencyMHz(), efficiencyPercent());
            case 1 -> tr("accel.cost", AcceleratorPhysics.quadrantFe(eff), AcceleratorPhysics.quadrantN2(eff));
            case 2 -> tr("accel.regime." + regime().name().toLowerCase(Locale.ROOT));
            case 3 -> tr("accel.output", cycles, pauses);
            default -> tr("accel.help");
        };
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!cartridge.isEmpty()) out.store("cartridge", ItemStack.CODEC, cartridge);
        out.putInt("tuningStep", tuningStep);
        out.putInt("completedQuadrants", completedQuadrants);
        out.putInt("quadrantProgress", quadrantProgress);
        out.putInt("runFe", runFe);
        out.putInt("runN2", runN2);
        out.putInt("failedQuadrant", failedQuadrant);
        out.putInt("pauses", pauses);
        out.putIntArray("marks", marks);
        out.putBoolean("tripped", tripped);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        cartridge = in.read("cartridge", ItemStack.CODEC)
                .filter(s -> s.is(ModItems.MINERAL_CARTRIDGE.get()) && s.getCount() == 1)
                .orElse(ItemStack.EMPTY);
        tuningStep = Math.clamp(in.getIntOr("tuningStep", AcceleratorPhysics.DEFAULT_STEP), 0, AcceleratorPhysics.STEP_COUNT - 1);
        completedQuadrants = Math.clamp(in.getIntOr("completedQuadrants", 0), 0, 3);
        quadrantProgress = Math.max(0, in.getIntOr("quadrantProgress", 0));
        runFe = Math.max(0, in.getIntOr("runFe", 0));
        runN2 = Math.max(0, in.getIntOr("runN2", 0));
        failedQuadrant = Math.clamp(in.getIntOr("failedQuadrant", 0), 0, 4);
        pauses = Math.max(0, in.getIntOr("pauses", 0));
        int[] loadedMarks = in.getIntArray("marks").orElse(new int[0]);
        Arrays.fill(marks, 0);
        System.arraycopy(loadedMarks, 0, marks, 0, Math.min(4, loadedMarks.length));
        tripped = in.getBooleanOr("tripped", false);
        hasCartridgeClient = in.getBooleanOr("hasCartridge", !cartridge.isEmpty());
        if (!in.getBooleanOr("display", false)) {
            if (cartridge.isEmpty()) {
                completedQuadrants = 0;
                quadrantProgress = 0;
                progress = cycles == 0 ? 0 : duration();
            } else {
                progress = completedQuadrants * 25 + Math.min(25, 25 * quadrantProgress / Math.max(1, quadrantDuration()));
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.putBoolean("hasCartridge", !cartridge.isEmpty());
        tag.putInt("tuningStep", tuningStep);
        tag.putInt("completedQuadrants", completedQuadrants);
        tag.putInt("quadrantProgress", quadrantProgress);
        tag.putInt("failedQuadrant", failedQuadrant);
        tag.putInt("pauses", pauses);
        tag.putBoolean("tripped", tripped);
        return tag;
    }
}
