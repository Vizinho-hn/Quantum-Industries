package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Measures the lake it touches and keeps its level. The blocks of water stay where they are: only the stored volume
 * moves, so a power plant never floods or drains the landscape.
 */
public final class WaterIntakeBlockEntity extends BlockEntity implements MachineStatusInspectable {
    public static final int RADIUS = 32, MAX_CELLS = 8192, STEP = 512, RESCAN = 200;
    private int cells, area, top;
    private double stored, inflow, drawn, drawnLast;
    private double raised, raisedLast;
    /** Part of the level that was pumped, and the height its climb was paid from. */
    private double pumped;
    private int base;
    private int turbines, turbinesLast;
    private int lowest = Integer.MAX_VALUE, lowestLast = Integer.MAX_VALUE;
    private long tick = Long.MIN_VALUE, nextScan;
    private BlockPos lead;

    private LongArrayFIFOQueue queue;
    private LongOpenHashSet seen;
    private int foundCells, foundArea, foundTop;
    private BlockPos foundLead;
    private final Set<BlockPos> neighbours = new HashSet<>();
    /** Intakes seen by the last measure. Null until the first one after loading. */
    private Set<BlockPos> members;
    private boolean partial;

    public WaterIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WATER_INTAKE_ENTITY.get(), pos, state);
    }

    public Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        open(server);
        long now = server.getGameTime();
        if (queue == null && now >= nextScan) begin();
        if (queue != null) scan(server);
        if (now % 20 == 0) {
            setChanged();
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whoever asks first in a tick receives the inflow, so the order of turbines and intakes does not matter. */
    private void open(ServerLevel server) {
        long now = server.getGameTime();
        if (tick == now) return;
        tick = now;
        drawnLast = drawn;
        turbinesLast = turbines;
        raisedLast = raised;
        lowestLast = lowest;
        drawn = raised = turbines = 0;
        lowest = Integer.MAX_VALUE;
        inflow = HydroModel.inflow(area, server.isThundering() ? 2 : server.isRaining() ? 1 : 0);
        var lake = reservoir();
        if (away(server)) return;
        if (lead != null && lake == this) {
            // The intake that kept the level is gone. Measure again at once to agree on another one.
            lead = null;
            nextScan = now;
        }
        // The level survives when the block that keeps it is removed.
        stored = lake == this ? Math.min(capacity(), stored + inflow) : Math.min(capacity(), lake.stored);
        pumped = Math.min(lake.pumped, stored);
        base = lake.base;
    }

    /** The level is in an unloaded chunk. Spending the local copy would create water, so this intake waits. */
    private boolean away(ServerLevel server) { return lead != null && !server.hasChunkAt(lead); }
    /** A lower intake sees this one, but this one never looks for water below itself. */
    private boolean kept(ServerLevel server, BlockPos keeper) {
        return keeper != null && keeper.getY() < worldPosition.getY() && (!server.hasChunkAt(keeper)
                || server.getBlockEntity(keeper) instanceof WaterIntakeBlockEntity other && other.cells > 0
                && (other.members == null || other.members.contains(worldPosition)));
    }

    private void begin() {
        partial = false;
        queue = new LongArrayFIFOQueue();
        seen = new LongOpenHashSet();
        foundCells = foundArea = 0;
        foundTop = worldPosition.getY();
        foundLead = worldPosition;
        neighbours.clear();
        long start = worldPosition.relative(front()).asLong();
        queue.enqueue(start);
        seen.add(start);
    }

    private static boolean water(ServerLevel server, BlockPos pos) {
        var fluid = server.getFluidState(pos);
        return fluid.isSource() && fluid.is(FluidTags.WATER);
    }

    private void scan(ServerLevel server) {
        var next = new BlockPos.MutableBlockPos();
        for (int step = 0; step < STEP && !queue.isEmpty() && foundCells < MAX_CELLS; step++) {
            var pos = BlockPos.of(queue.dequeueLong());
            if (!water(server, pos)) continue;
            foundCells++;
            foundTop = Math.max(foundTop, pos.getY());
            if (!water(server, pos.above())) foundArea++;
            for (var side : Direction.values()) {
                next.setWithOffset(pos, side);
                // Water below the intake cannot reach the pipe, so it is not part of the useful volume.
                if (next.getY() < worldPosition.getY() || Math.abs(next.getX() - worldPosition.getX()) > RADIUS
                        || Math.abs(next.getZ() - worldPosition.getZ()) > RADIUS) continue;
                if (!server.hasChunkAt(next)) {
                    partial = true;
                    continue;
                }
                var state = server.getBlockState(next);
                if (state.getBlock() instanceof WaterIntakeBlock
                        && state.getValue(BlockStateProperties.HORIZONTAL_FACING) == side.getOpposite()) {
                    neighbours.add(next.immutable());
                    if (next.compareTo(foundLead) < 0) foundLead = next.immutable();
                }
                if (seen.add(next.asLong())) queue.enqueue(next.asLong());
            }
        }
        if (!queue.isEmpty() && foundCells < MAX_CELLS) return;
        queue = null;
        seen = null;
        nextScan = server.getGameTime() + (foundCells == 0 ? 40 : RESCAN);
        // A lake that crosses an unloaded chunk keeps its last measure instead of spilling the difference.
        if (partial && foundCells < cells) return;
        cells = foundCells;
        area = Math.min(HydroModel.MAX_AREA, foundArea);
        top = foundTop;
        var previous = lead;
        lead = !foundLead.equals(worldPosition) ? foundLead : kept(server, previous) ? previous : null;
        members = Set.copyOf(neighbours);
        stored = Math.min(stored, capacity());
        pumped = Math.min(pumped, stored);
        // A new intake joins the lake in the same tick. It never adds water nor loses the level measured by the others.
        if (lead == null) {
            for (var pos : neighbours) if (server.getBlockEntity(pos) instanceof WaterIntakeBlockEntity other
                    && other != this && other.cells > 0 && !worldPosition.equals(other.lead)) follow(other);
        } else if (!lead.equals(previous) && server.getBlockEntity(lead) instanceof WaterIntakeBlockEntity keeper) {
            // Until the other intake has measured the lake, this one keeps the level and is found by its scan.
            if (keeper.cells > 0) keeper.reservoir().follow(this);
            else lead = null;
        }
        neighbours.clear();
        setChanged();
    }

    /** Both levels describe the same water, so the higher one is kept instead of the sum. */
    private void follow(WaterIntakeBlockEntity other) {
        if (other.stored > stored) {
            pumped = other.pumped;
            base = other.base;
        }
        stored = Math.min(capacity(), Math.max(stored, other.stored));
        pumped = Math.min(pumped, stored);
        other.lead = worldPosition;
        setChanged();
        other.setChanged();
    }

    /** Several intakes may share a lake. They all spend the volume kept by one of them. */
    public WaterIntakeBlockEntity reservoir() {
        var lake = this;
        // Each lead is lower than the one before, so the walk always ends.
        while (lake.lead != null && lake.lead.compareTo(lake.worldPosition) < 0 && level instanceof ServerLevel server && server.hasChunkAt(lake.lead)
                && server.getBlockEntity(lake.lead) instanceof WaterIntakeBlockEntity next && !next.isRemoved() && next.cells > 0) lake = next;
        return lake;
    }
    public void join() {
        if (level instanceof ServerLevel server) {
            open(server);
            turbines++;
        }
    }
    public double draw(double wanted) {
        if (!(level instanceof ServerLevel server) || !(wanted > 0)) return 0;
        open(server);
        if (away(server)) return 0;
        double taken = Math.min(wanted, stored);
        stored -= taken;
        pumped = Math.max(0, pumped - taken);
        drawn += taken;
        return taken;
    }

    /** Every turbine on the penstock reports its height, even while it is stopped. */
    void connect(int height) {
        if (!(level instanceof ServerLevel server)) return;
        open(server);
        lowest = Math.min(lowest, height);
        if (pumped <= 0 || height >= base || away(server)) return;
        // The new turbine is lower than the climb that was paid. The same energy now holds less water.
        double worth = pumped * Math.min(1, Math.max(1, surface() - base) / (surface() - height));
        stored -= pumped - worth;
        pumped = worth;
        base = height;
        setChanged();
    }
    /** Pumped water pays for the longest fall it can take later, whichever turbine lifts it. */
    double lift(int height) { return surface() - floor(height); }
    private int floor(int height) { return Math.min(height, Math.min(lowest, lowestLast)); }
    public double raise(double amount, int height) {
        if (!(level instanceof ServerLevel server) || !(amount > 0)) return 0;
        open(server);
        if (away(server)) return 0;
        double added = Math.min(amount, room());
        int from = floor(height);
        base = pumped < 1 ? from : Math.max(base, from);
        pumped += added;
        stored += added;
        raised += added;
        return added;
    }
    public double room() { return Math.max(0, capacity() - stored); }
    public double raised() { return raisedLast; }

    public double capacity() { return cells * 1000d; }
    public double stored() { return stored; }
    public double fill() { return cells == 0 ? 0 : stored / capacity(); }
    /** Height of the water in the world. It drops to the intake as the useful volume runs out. */
    public double surface() { return worldPosition.getY() + fill() * depth(); }
    public int depth() { return cells == 0 ? 0 : top + 1 - worldPosition.getY(); }
    public double inflow() { return inflow; }
    public double outflow() { return drawnLast; }
    public int turbines() { return Math.max(turbines, turbinesLast); }
    public int area() { return area; }
    public int cells() { return cells; }
    public boolean measuring() { return queue != null && cells == 0; }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.quantumindustries.hydro." + key, args);
    }
    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public State statusState() { return cells == 0 ? State.IDLE : drawnLast > 0 ? State.WORKING : State.READY; }
    @Override public float statusProgress() { return (float) reservoir().fill(); }
    @Override public Component statusDetail() {
        var lake = reservoir();
        return lake.cells == 0 ? text(measuring() ? "measuring" : "no_lake")
                : text("lake", Math.round(100 * lake.fill()), lake.area, lake.cells, Math.round(lake.inflow));
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("cells", cells);
        out.putInt("area", area);
        out.putInt("top", top);
        out.putDouble("stored", stored);
        out.putDouble("pumped", pumped);
        out.putInt("base", base);
        out.putDouble("inflow", inflow);
        out.putDouble("outflow", drawnLast);
        if (lead != null) out.store("lead", BlockPos.CODEC, lead);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        cells = Math.clamp(in.getIntOr("cells", 0), 0, MAX_CELLS);
        area = Math.clamp(in.getIntOr("area", 0), 0, HydroModel.MAX_AREA);
        top = Math.max(worldPosition.getY(), in.getIntOr("top", worldPosition.getY()));
        double saved = in.getDoubleOr("stored", 0);
        stored = Double.isFinite(saved) ? Math.clamp(saved, 0, capacity()) : 0;
        double lifted = in.getDoubleOr("pumped", 0);
        pumped = Double.isFinite(lifted) ? Math.clamp(lifted, 0, stored) : 0;
        base = in.getIntOr("base", worldPosition.getY());
        inflow = in.getDoubleOr("inflow", 0);
        drawnLast = drawn = in.getDoubleOr("outflow", 0);
        lead = in.read("lead", BlockPos.CODEC).orElse(null);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) { return saveWithoutMetadata(registry); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
