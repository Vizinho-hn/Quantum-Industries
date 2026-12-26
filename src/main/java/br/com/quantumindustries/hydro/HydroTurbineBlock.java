package br.com.quantumindustries.hydro;

import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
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

/** The water enters at the back and leaves through the front. */
public final class HydroTurbineBlock extends BaseEntityBlock {
    public HydroTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(HydroTurbineBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HORIZONTAL_FACING); }
    /** Fits the end of a penstock. Without one, the outlet looks at the player. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var front = context.getHorizontalDirection().getOpposite();
        for (var side : Direction.Plane.HORIZONTAL)
            if (context.getLevel().getBlockState(context.getClickedPos().relative(side)).getBlock() instanceof PenstockBlock)
                front = side.getOpposite();
        return defaultBlockState().setValue(HORIZONTAL_FACING, front);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new HydroTurbineBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.HYDRO_TURBINE_ENTITY.get(), (world, pos, current, turbine) -> {
            if (world.isClientSide()) turbine.spin();
            else turbine.tick();
        });
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return open(level, pos, player);
    }
    static InteractionResult open(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof HydroTurbineBlockEntity turbine)
            user.openMenu(new SimpleMenuProvider((id, inventory, unused) -> new HydroMenu(id, inventory, pos), turbine.statusTitle()), pos);
        return InteractionResult.SUCCESS;
    }
}
