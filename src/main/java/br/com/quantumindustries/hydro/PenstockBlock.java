package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.PeristalticPumpBlock;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** Riveted steel pressure pipe between a water intake and its turbines. It carries no fluid of its own. */
public final class PenstockBlock extends Block {
    static final Map<Direction, BooleanProperty> SIDES = Map.of(
            Direction.DOWN, DOWN, Direction.UP, UP, Direction.WEST, WEST,
            Direction.NORTH, NORTH, Direction.SOUTH, SOUTH, Direction.EAST, EAST);
    private static final VoxelShape[] SHAPES = new VoxelShape[64];
    static {
        VoxelShape[] ends = {
                box(1, 0, 1, 15, 2, 15), box(1, 14, 1, 15, 16, 15),
                box(1, 1, 0, 15, 15, 2), box(1, 1, 14, 15, 15, 16),
                box(0, 1, 1, 2, 15, 15), box(14, 1, 1, 16, 15, 15)};
        for (int mask = 0; mask < SHAPES.length; mask++) {
            var shape = box(2, 2, 2, 14, 14, 14);
            for (int i = 0; i < ends.length; i++) if ((mask & 1 << i) != 0) shape = Shapes.or(shape, ends[i]);
            SHAPES[mask] = shape;
        }
    }

    public PenstockBlock(Properties properties) {
        super(properties);
        var state = stateDefinition.any();
        for (var side : SIDES.values()) state = state.setValue(side, false);
        registerDefaultState(state);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }
    /** Does the neighbour accept a pipe on the face that looks back at us? */
    private static boolean joins(BlockState neighbor, Direction from) {
        return neighbor.getBlock() instanceof PenstockBlock
                || (neighbor.getBlock() instanceof WaterIntakeBlock
                        || neighbor.getBlock() instanceof HydroTurbineBlock
                        && (!neighbor.getValue(Footprint.FORMED) || Footprint.edge(neighbor, from))
                        || neighbor.getBlock() instanceof FillingPumpBlock && !neighbor.getValue(PeristalticPumpBlock.MOTOR))
                && neighbor.getValue(HORIZONTAL_FACING) == from.getOpposite();
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = defaultBlockState();
        for (var d : Direction.values()) {
            var next = context.getClickedPos().relative(d);
            state = state.setValue(SIDES.get(d), context.getLevel().hasChunkAt(next)
                    && joins(context.getLevel().getBlockState(next), d.getOpposite()));
        }
        return state;
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos other, BlockState neighbor, RandomSource random) {
        return state.setValue(SIDES.get(direction), joins(neighbor, direction.getOpposite()));
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (var d : Direction.values()) if (state.getValue(SIDES.get(d))) mask |= 1 << d.get3DDataValue();
        // A loose end goes straight to the edge of the block. A single pipe lies from north to south.
        if (mask == 0) mask = 1 << Direction.NORTH.get3DDataValue();
        if (Integer.bitCount(mask) == 1) mask |= 1 << Direction.from3DDataValue(Integer.numberOfTrailingZeros(mask)).getOpposite().get3DDataValue();
        return SHAPES[mask];
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        var result = state;
        for (var d : Direction.Plane.HORIZONTAL) result = result.setValue(SIDES.get(rotation.rotate(d)), state.getValue(SIDES.get(d)));
        return result;
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        var result = state;
        for (var d : Direction.Plane.HORIZONTAL) result = result.setValue(SIDES.get(mirror.mirror(d)), state.getValue(SIDES.get(d)));
        return result;
    }
}
