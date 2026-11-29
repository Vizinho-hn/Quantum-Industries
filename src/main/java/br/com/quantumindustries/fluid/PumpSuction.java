package br.com.quantumindustries.fluid;

import br.com.quantumindustries.block.FluidPipeBlock;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.logistics.ConnectionMode;
import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** Server-side walk against the permitted direction of flow on the inlet line. */
public final class PumpSuction {
    private static final int MAX_SEGMENTS = 128;

    public enum Fault { NONE, AIR, BYPASS, INCOMPLETE, MIXED }

    public record Source(BlockPos position, FluidResource fluid) {
        public boolean renewable(ServerLevel level) {
            return fluid.is(Fluids.WATER) && FluidTransfer.renewableWater(level, position);
        }
    }

    public record Line(Source source, boolean refractory, Fault fault, BlockPos faultPosition) {}

    private PumpSuction() {}

    public static Source sourceAt(ServerLevel level, BlockPos position) {
        var state = level.getBlockState(position);
        if (!state.getFluidState().isSource()) return null;
        if (state.is(Blocks.WATER)) return new Source(position, FluidResource.of(Fluids.WATER));
        if (state.is(Blocks.LAVA)) return new Source(position, FluidResource.of(Fluids.LAVA));
        return null;
    }

    public static Line inspect(ServerLevel level, BlockPos inlet, Direction towardsPump,
                               BlockPos outlet, BlockPos drainedSource) {
        if (!level.hasChunkAt(inlet)) return new Line(null, false, Fault.INCOMPLETE, inlet);
        if (!(level.getBlockEntity(inlet) instanceof FluidPipeBlockEntity first)) {
            return new Line(sourceAt(level, inlet), false, Fault.NONE, null);
        }
        if (!first.connectionMode(towardsPump).allowsOutput()) return new Line(null, false, Fault.INCOMPLETE, inlet);

        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        visited.add(inlet);
        queue.add(inlet);
        BlockPos pump = inlet.relative(towardsPump);
        Source source = null;
        boolean refractory = true;
        while (!queue.isEmpty()) {
            BlockPos position = queue.remove();
            if (position.equals(outlet)) return new Line(null, false, Fault.BYPASS, position);
            var pipe = (FluidPipeBlockEntity) level.getBlockEntity(position);
            refractory &= pipe.refractory();
            for (Direction face : Direction.values()) {
                ConnectionMode mode = pipe.connectionMode(face);
                BlockPos next = position.relative(face);
                if (next.equals(pump) || mode == ConnectionMode.NONE) continue;
                if (!level.hasChunkAt(next)) {
                    if (mode == ConnectionMode.AUTO) continue;
                    return new Line(null, false, Fault.INCOMPLETE, next);
                }
                if (level.getBlockState(next).getBlock() instanceof FluidPipeBlock) {
                    if (level.getBlockEntity(next) instanceof FluidPipeBlockEntity neighbor
                            && mode.allowsInput() && neighbor.connectionMode(face.getOpposite()).allowsOutput()
                            && visited.add(next)) {
                        if (visited.size() > MAX_SEGMENTS) return new Line(null, false, Fault.INCOMPLETE, next);
                        queue.add(next);
                    }
                    continue;
                }
                if (mode != ConnectionMode.PULL && mode != ConnectionMode.PUSH) continue;
                if (level.getBlockState(next).isAir() && !next.equals(drainedSource)) {
                    return new Line(null, false, Fault.AIR, next);
                }
                Source candidate = mode == ConnectionMode.PULL ? sourceAt(level, next) : null;
                if (candidate != null) {
                    if (source != null && !source.fluid.equals(candidate.fluid))
                        return new Line(null, false, Fault.MIXED, next);
                    if (source == null) source = candidate;
                }
            }
        }
        return new Line(source, refractory, Fault.NONE, null);
    }
}
