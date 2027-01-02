package br.com.quantumindustries.facility;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Vacuum window. A side is true when it touches more glass, so only the rim of a whole window has a frame. */
public final class CryoGlassBlock extends HalfTransparentBlock {
    public CryoGlassBlock(Properties properties) {
        super(properties);
        var state = stateDefinition.any();
        for (var side : Direction.values()) state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), false);
        registerDefaultState(state);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (var side : Direction.values()) builder.add(PipeBlock.PROPERTY_BY_DIRECTION.get(side));
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = defaultBlockState();
        for (var side : Direction.values())
            state = join(state, side, context.getLevel().getBlockState(context.getClickedPos().relative(side)));
        return state;
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction side, BlockPos near, BlockState other, RandomSource random) {
        return join(state, side, other);
    }
    private BlockState join(BlockState state, Direction side, BlockState other) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), other.is(this));
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return turn(state, rotation::rotate); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return turn(state, mirror::mirror); }
    private static BlockState turn(BlockState state, java.util.function.UnaryOperator<Direction> way) {
        var turned = state;
        for (var side : Direction.values())
            turned = turned.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(way.apply(side)), state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)));
        return turned;
    }
}
