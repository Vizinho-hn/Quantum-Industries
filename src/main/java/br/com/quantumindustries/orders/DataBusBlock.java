package br.com.quantumindustries.orders;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.production.PlantBlock;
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

/** A passive six-way cable. Terminals stop the search and never act as repeaters. */
public final class DataBusBlock extends Block {
    private static final Map<Direction, BooleanProperty> SIDES = Map.of(
            Direction.DOWN, DOWN, Direction.UP, UP, Direction.WEST, WEST,
            Direction.NORTH, NORTH, Direction.SOUTH, SOUTH, Direction.EAST, EAST);
    private static final VoxelShape[] SHAPES = new VoxelShape[64];
    static {
        VoxelShape[] ends = {
                box(6, 0, 6, 10, 5, 10), box(6, 11, 6, 10, 16, 10),
                box(6, 6, 0, 10, 10, 5), box(6, 6, 11, 10, 10, 16),
                box(0, 6, 6, 5, 10, 10), box(11, 6, 6, 16, 10, 10)};
        for (int mask = 0; mask < SHAPES.length; mask++) {
            var shape = box(5, 5, 5, 11, 11, 11);
            for (int i = 0; i < ends.length; i++) if ((mask & 1 << i) != 0) shape = Shapes.or(shape, ends[i]);
            SHAPES[mask] = shape;
        }
    }
    public DataBusBlock(Properties properties) {
        super(properties);
        var state = stateDefinition.any();
        for (var side : SIDES.values()) state = state.setValue(side, false);
        registerDefaultState(state);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }
    static boolean terminal(BlockState state) {
        return state.getBlock() instanceof PlantBlock || state.is(ModBlocks.ATOMIC_BANK.get())
                || MachineBoosts.supported(state) || LineRecipe.Kind.device(state) != null
                || state.is(net.minecraft.world.level.block.Blocks.BARREL)
                || state.getBlock() instanceof br.com.quantumindustries.facility.ConsoleBlock
                || state.is(ModBlocks.STORAGE_RACK.get())
                || state.is(ModBlocks.STOCK_READER.get()) || state.is(ModBlocks.QUANTUM_COMPUTER.get());
    }
    private static boolean link(BlockState state) { return state.getBlock() instanceof DataBusBlock || state.is(ModBlocks.DATA_SOCKET.get()) || terminal(state); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        var level = context.getLevel();
        for (var d : Direction.values()) {
            var neighbor = context.getClickedPos().relative(d);
            state = state.setValue(SIDES.get(d), level.hasChunkAt(neighbor) && link(level.getBlockState(neighbor)));
        }
        return state;
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos other, BlockState neighbor, RandomSource random) {
        return state.setValue(SIDES.get(direction), link(neighbor));
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (var d : Direction.values()) if (state.getValue(SIDES.get(d))) mask |= 1 << d.get3DDataValue();
        return SHAPES[mask];
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState result = state;
        for (var d : Direction.Plane.HORIZONTAL)
            result = result.setValue(SIDES.get(rotation.rotate(d)), state.getValue(SIDES.get(d)));
        return result;
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState result = state;
        for (var d : Direction.Plane.HORIZONTAL)
            result = result.setValue(SIDES.get(mirror.mirror(d)), state.getValue(SIDES.get(d)));
        return result;
    }
}
