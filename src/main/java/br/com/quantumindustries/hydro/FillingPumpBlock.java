package br.com.quantumindustries.hydro;

import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

/** The nozzle looks at the basin and the suction pipe arrives at the back. */
public final class FillingPumpBlock extends BaseEntityBlock {
    public FillingPumpBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(FillingPumpBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HORIZONTAL_FACING); }
    /** Fits the end of a penstock. Without one, the nozzle points where the player looks. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var front = context.getHorizontalDirection();
        for (var side : Direction.Plane.HORIZONTAL)
            if (context.getLevel().getBlockState(context.getClickedPos().relative(side)).getBlock() instanceof PenstockBlock)
                front = side.getOpposite();
        return defaultBlockState().setValue(HORIZONTAL_FACING, front);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof FillingPumpBlockEntity pump) pump.assign(player);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FillingPumpBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.FILLING_PUMP_ENTITY.get(),
                (world, pos, current, pump) -> pump.tick());
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof FillingPumpBlockEntity pump)
            user.sendOverlayMessage(pump.statusDetail());
        return InteractionResult.SUCCESS;
    }
}
