package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.WindTurbineBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WindTurbineBlock extends BaseEntityBlock {
    private static final VoxelShape BASE = box(0, 0, 0, 16, 13.3, 16);

    public WindTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<WindTurbineBlock> codec() { return simpleCodec(WindTurbineBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return WindTurbineBlockEntity.hasClearance(context.getLevel(), context.getClickedPos())
                ? defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing) : null;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext collision) {
        return BASE;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WindTurbineBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.WIND_TURBINE_ENTITY.get(),
                (world, pos, block, turbine) -> turbine.tickWind());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof WindTurbineBlockEntity turbine) {
            int drive = turbine.sourceCapacity();
            var wind = turbine.wind();
            server.sendOverlayMessage(Component.translatable("message.quantumindustries.wind_turbine.status",
                    String.format(java.util.Locale.ROOT, "%.1f", wind.speed()),
                    Math.floorMod(Math.round(wind.fromDegrees()), 360),
                    String.format(java.util.Locale.ROOT, "%.1f", wind.gust()), drive));
        }
        return InteractionResult.SUCCESS;
    }
}
