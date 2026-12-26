package br.com.quantumindustries.hydro;

import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** The rack faces the lake and the pipe leaves from the back. */
public final class WaterIntakeBlock extends BaseEntityBlock {
    public WaterIntakeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(WaterIntakeBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HORIZONTAL_FACING); }
    /** Turns to the water by itself. Without any, the rack looks away from the player. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var look = context.getHorizontalDirection();
        var front = look;
        for (var side : new Direction[] { look.getCounterClockWise(), look.getClockWise(), look.getOpposite(), look })
            if (context.getLevel().getFluidState(context.getClickedPos().relative(side)).is(FluidTags.WATER)) front = side;
        return defaultBlockState().setValue(HORIZONTAL_FACING, front);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new WaterIntakeBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.WATER_INTAKE_ENTITY.get(),
                (world, pos, current, intake) -> intake.tick());
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof WaterIntakeBlockEntity intake)
            user.sendOverlayMessage(intake.statusDetail());
        return InteractionResult.SUCCESS;
    }
}
