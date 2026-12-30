package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.fluid.FluidTransfer;
import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Floods a closed valley up to its own height, one source block at a time from the bottom. Once the water is there, it
 * raises the level measured by the intake and pays for the climb, so it never earns energy from its own water.
 */
public final class FillingPumpBlockEntity extends BlockEntity implements EnergyInspectable, MachineStatusInspectable {
    public static final int CAPACITY = 16_000, TRANSFER = 4096, FE_PER_BLOCK = 250, BLOCKS_PER_TICK = 2, RECHECK = 60;
    public enum Condition { MEASURING, FILLING, RAISING, FULL, PAUSED, NO_POWER, NO_SOURCE, BLOCKED, OPEN_BASIN, TOO_BIG, EVAPORATES, PROTECTED }

    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, TRANSFER, TRANSFER);
    private final MachineEnergyPort port = new MachineEnergyPort(this, battery, () -> true, () -> false,
            new TransferBudget(TRANSFER), this::setChanged);
    private Condition condition = Condition.MEASURING;
    private BlockPos source, intake;
    private long nextSearch, nextScan;
    private int placed, total;
    private double owed;

    private LongArrayFIFOQueue queue;
    private LongOpenHashSet basin = new LongOpenHashSet(), seen;
    private final List<BlockPos> found = new ArrayList<>();
    private final ArrayDeque<BlockPos> work = new ArrayDeque<>();
    private BlockPos foundIntake;
    private int cells;
    private Condition fault;
    private UUID owner;
    private String ownerName = "";

    public FillingPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FILLING_PUMP_ENTITY.get(), pos, state);
    }

    public Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    public MachineEnergyPort energyPort() { return port; }
    public Condition condition() { return condition; }
    public void assign(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().name();
        setChanged();
    }
    /** Blocks of the valley already under water. */
    public int placed() { return placed; }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        long now = server.getGameTime();
        if (queue == null && now >= nextScan) begin();
        if (queue != null) scan(server);
        if (now >= nextSearch) {
            source = findWater(server);
            nextSearch = now + 40;
        }
        var before = condition;
        condition = run(server);
        if (condition == Condition.FILLING || condition == Condition.RAISING) effects(server, now);
        if (before != condition || now % 20 == 0) {
            setChanged();
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private Condition run(ServerLevel server) {
        if (server.hasNeighborSignal(worldPosition) || getBlockState().getValue(br.com.quantumindustries.block.PeristalticPumpBlock.FORMED)
                && server.hasNeighborSignal(worldPosition.above())) return Condition.PAUSED;
        if (server.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, worldPosition)) return Condition.EVAPORATES;
        if (fault != null) return fault;
        if (work.isEmpty() && basin.isEmpty()) return Condition.MEASURING;
        if (source == null) return Condition.NO_SOURCE;
        return work.isEmpty() ? raise(server) : pour(server);
    }

    private Condition pour(ServerLevel server) {
        for (int n = 0; n < BLOCKS_PER_TICK && !work.isEmpty(); n++) {
            var pos = work.peek();
            if (!server.hasChunkAt(pos)) return Condition.MEASURING;
            var state = server.getBlockState(pos);
            if (water(server, pos) || !floods(state)) {
                // Still water between two sources renews by itself and costs nothing.
                work.remove();
                placed++;
                n--;
                continue;
            }
            if (energy() < FE_PER_BLOCK) return Condition.NO_POWER;
            if (!allowed(server, pos, state)) {
                work.clear();
                nextScan = server.getGameTime() + RECHECK;
                return fault = Condition.PROTECTED;
            }
            if (!spend(FE_PER_BLOCK)) return Condition.NO_POWER;
            // Plants fall as they do under flowing water. Air and loose water need no drop.
            if (plant(state)) Block.dropResources(state, server, pos);
            server.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            work.remove();
            placed++;
        }
        // Look again at once: a wall may have been opened meanwhile, and the intake now has a lake to measure.
        if (work.isEmpty()) nextScan = server.getGameTime() + 5;
        return Condition.FILLING;
    }

    private static boolean plant(BlockState state) { return !state.isAir() && !(state.getBlock() instanceof LiquidBlock); }
    /** Land claims and spawn protection see the player who placed the pump. */
    private boolean allowed(ServerLevel server, BlockPos pos, BlockState state) {
        if (owner == null) return true;
        var user = FakePlayerFactory.get(server, new GameProfile(owner, ownerName));
        return server.mayInteract(user, pos)
                && !EventHooks.onBlockPlace(user, BlockSnapshot.create(server.dimension(), server, pos), Direction.DOWN)
                && !(plant(state) && NeoForge.EVENT_BUS.post(new BreakBlockEvent(server, pos, state, user)).isCanceled());
    }

    private Condition raise(ServerLevel server) {
        if (intake == null || !server.hasChunkAt(intake) || !(server.getBlockEntity(intake) instanceof WaterIntakeBlockEntity rack))
            return Condition.FULL;
        var lake = rack.reservoir();
        if (lake.cells() == 0) return Condition.MEASURING;
        if (lake.room() < 1) return Condition.FULL;
        double climb = Math.max(1, lake.lift(source.getY()));
        double wanted = Math.min(Math.min(HydroModel.FULL_FLOW, lake.room()), (energy() - owed) / HydroModel.lift(1, climb));
        if (wanted < 1) return Condition.NO_POWER;
        double cost = HydroModel.lift(wanted, climb);
        int whole = (int) (owed + cost);
        if (!spend(whole)) return Condition.NO_POWER;
        owed += cost - whole;
        lake.raise(wanted, source.getY());
        return Condition.RAISING;
    }

    private boolean spend(int amount) {
        if (amount <= 0) return true;
        try (var tx = Transaction.openRoot()) {
            if (battery.extract(amount, tx) != amount) return false;
            tx.commit();
        }
        setChanged();
        return true;
    }

    private static boolean water(ServerLevel server, BlockPos pos) {
        var fluid = server.getFluidState(pos);
        return fluid.isSource() && fluid.is(FluidTags.WATER);
    }
    /** Lava and anything solid count as a wall. */
    private static boolean floods(BlockState state) {
        if (state.hasBlockEntity()) return false;
        if (!state.getFluidState().isEmpty() && !state.getFluidState().is(FluidTags.WATER)) return false;
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS);
    }

    private void begin() {
        queue = new LongArrayFIFOQueue();
        seen = new LongOpenHashSet();
        found.clear();
        foundIntake = null;
        cells = 0;
        long start = worldPosition.relative(front()).asLong();
        queue.enqueue(start);
        seen.add(start);
    }

    /** Never pours before the whole valley is known: one gap in the wall would flood the land outside. */
    private void scan(ServerLevel server) {
        Condition problem = null;
        for (int step = 0; step < WaterIntakeBlockEntity.STEP && !queue.isEmpty() && problem == null; step++) {
            var pos = BlockPos.of(queue.dequeueLong());
            boolean wet = water(server, pos);
            if (!wet && !floods(server.getBlockState(pos))) {
                if (cells == 0) problem = Condition.BLOCKED;
                continue;
            }
            cells++;
            if (!wet) found.add(pos);
            if (cells > WaterIntakeBlockEntity.MAX_CELLS) {
                // A lake larger than the measure is fine as long as there is nothing left to pour.
                if (found.isEmpty()) queue.clear();
                else problem = Condition.TOO_BIG;
                continue;
            }
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                if (next.getY() > worldPosition.getY() || seen.contains(next.asLong())) continue;
                boolean outside = Math.abs(next.getX() - worldPosition.getX()) > WaterIntakeBlockEntity.RADIUS
                        || Math.abs(next.getZ() - worldPosition.getZ()) > WaterIntakeBlockEntity.RADIUS
                        || next.getY() < server.getMinY() || !server.hasChunkAt(next);
                if (outside) {
                    if (!server.hasChunkAt(next) || next.getY() < server.getMinY()
                            || !water(server, next) && floods(server.getBlockState(next))) problem = Condition.OPEN_BASIN;
                    continue;
                }
                var state = server.getBlockState(next);
                if (state.getBlock() instanceof WaterIntakeBlock
                        && state.getValue(BlockStateProperties.HORIZONTAL_FACING) == side.getOpposite()) foundIntake = next;
                seen.add(next.asLong());
                queue.enqueue(next.asLong());
            }
        }
        if (problem == null && !queue.isEmpty()) return;
        queue = null;
        fault = problem;
        // A wall may be opened while the water is still being poured, so that measure is repeated sooner.
        nextScan = server.getGameTime() + (problem == null && found.isEmpty() ? WaterIntakeBlockEntity.RESCAN : RECHECK);
        basin = problem == null ? seen : new LongOpenHashSet();
        seen = null;
        work.clear();
        if (problem != null) return;
        intake = foundIntake;
        // Deep water first, and the far end before the nozzle, so the surface rises evenly.
        found.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).thenComparing(Comparator.comparingDouble(
                (BlockPos pos) -> pos.distSqr(worldPosition)).reversed()));
        work.addAll(found);
        placed = cells - found.size();
        total = cells;
        found.clear();
    }

    /** The end of the suction pipe, or the back of the pump itself, must touch still water that renews. */
    private BlockPos findWater(ServerLevel server) {
        var start = worldPosition.relative(front().getOpposite());
        if (suitable(server, start)) return start;
        var visited = new HashSet<BlockPos>();
        var pipes = new ArrayDeque<BlockPos>();
        visited.add(start);
        pipes.add(start);
        while (!pipes.isEmpty()) {
            var pos = pipes.remove();
            if (!server.hasChunkAt(pos) || !(server.getBlockState(pos).getBlock() instanceof PenstockBlock)) continue;
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                if (suitable(server, next)) return next;
                if (visited.size() < HydroTurbineBlockEntity.MAX_PIPE && visited.add(next)) pipes.add(next);
            }
        }
        return null;
    }
    private boolean suitable(ServerLevel server, BlockPos pos) {
        return server.hasChunkAt(pos) && !basin.contains(pos.asLong()) && FluidTransfer.renewableWater(server, pos);
    }

    private void effects(ServerLevel server, long now) {
        var out = worldPosition.relative(front());
        if (now % 2 == 0) server.sendParticles(ParticleTypes.SPLASH, out.getX() + .5 - .4 * front().getStepX(), out.getY() + .5,
                out.getZ() + .5 - .4 * front().getStepZ(), 5, .12, .12, .12, 0);
        if (now % 2 == 0) server.sendParticles(ParticleTypes.FALLING_WATER, out.getX() + .5 - .2 * front().getStepX(), out.getY() + .45,
                out.getZ() + .5 - .2 * front().getStepZ(), 4, .2, .1, .2, 0);
        if (now % 60 == 0) server.playSound(null, worldPosition, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, .6f, 1.1f);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.quantumindustries.filling_pump." + key, args);
    }
    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public int receiveEnergy(int amount) { return port.receiveNow(amount); }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() { return statusTitle(); }
    @Override public Component inspectDetail() { return statusDetail(); }
    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public State statusState() {
        return switch (condition) {
            case FILLING, RAISING -> State.WORKING;
            case FULL -> State.READY;
            case MEASURING, PAUSED -> State.IDLE;
            default -> State.BLOCKED;
        };
    }
    @Override public float statusProgress() {
        if (condition == Condition.FULL) return 1;
        return total == 0 ? 0 : Math.min(1, placed / (float) total);
    }
    @Override public Component statusDetail() {
        var key = condition.name().toLowerCase(Locale.ROOT);
        return switch (condition) {
            case FILLING -> text(key, placed, total);
            case NO_POWER -> text(key, Facility.grouped(energy()), Facility.grouped(CAPACITY));
            default -> text(key);
        };
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("energy", energy());
        out.putDouble("owed", owed);
        out.putInt("condition", condition.ordinal());
        out.putInt("placed", placed);
        out.putInt("total", total);
        if (owner != null) {
            out.store("owner", UUIDUtil.CODEC, owner);
            out.putString("owner_name", ownerName);
        }
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        battery.set(Math.clamp(in.getIntOr("energy", 0), 0, CAPACITY));
        owed = Math.clamp(in.getDoubleOr("owed", 0), 0, 1);
        condition = Condition.values()[Math.clamp(in.getIntOr("condition", 0), 0, Condition.values().length - 1)];
        placed = Math.max(0, in.getIntOr("placed", 0));
        total = Math.max(0, in.getIntOr("total", 0));
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        ownerName = in.getStringOr("owner_name", "");
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) { return saveWithoutMetadata(registry); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
