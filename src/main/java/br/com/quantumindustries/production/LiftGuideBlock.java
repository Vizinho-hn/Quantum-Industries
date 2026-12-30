package br.com.quantumindustries.production;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** The rails are passive. The base owns the carriage and all of its cargo. */
public final class LiftGuideBlock extends Block {
    private static final VoxelShape Z = Shapes.or(box(0, 0, 2, 3, 16, 14), box(13, 0, 2, 16, 16, 14));
    private static final VoxelShape X = Shapes.or(box(2, 0, 0, 14, 16, 3), box(2, 0, 13, 14, 16, 16));

    public LiftGuideBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        var here = context.getClickedPos();
        var below = level.getBlockState(here.below());
        if (!below.is(this) && !below.is(ModBlocks.FREIGHT_LIFT.get())) return null;
        Direction facing = below.getValue(HORIZONTAL_FACING);
        for (int i = 1; i <= FreightLiftBlockEntity.MAX_RISE; i++) {
            var state = level.getBlockState(here.below(i));
            if (!state.hasProperty(HORIZONTAL_FACING) || state.getValue(HORIZONTAL_FACING) != facing) break;
            if (state.is(ModBlocks.FREIGHT_LIFT.get())) return defaultBlockState().setValue(HORIZONTAL_FACING, facing);
            if (!state.is(this)) break;
        }
        return null;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HORIZONTAL_FACING).getAxis() == Direction.Axis.Z ? Z : X;
    }
}
