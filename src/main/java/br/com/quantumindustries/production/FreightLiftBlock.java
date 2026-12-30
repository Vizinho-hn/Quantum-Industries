package br.com.quantumindustries.production;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.WorkshopToolItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public final class FreightLiftBlock extends BaseEntityBlock {
    private static final VoxelShape BASE = box(0, 0, 0, 16, MechanicalConveyorBlock.SURFACE_Y, 16);

    public FreightLiftBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(FreightLiftBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection());
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BASE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FreightLiftBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.FREIGHT_LIFT_ENTITY.get(),
                (world, pos, current, machine) -> machine.tick());
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (stack.is(ModItems.LIFT_GUIDE.get()) || stack.is(ModItems.CONFIGURATION_WRENCH.get())
                || stack.getItem() instanceof WorkshopToolItem) return InteractionResult.PASS;
        if (player instanceof ServerPlayer user && WorkshopFeederBlock.allowed(player, level, pos)
                && level.getBlockEntity(pos) instanceof FreightLiftBlockEntity lift) {
            lift.supply(stack);
            user.sendOverlayMessage(lift.statusDetail());
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && WorkshopFeederBlock.allowed(player, level, pos)
                && level.getBlockEntity(pos) instanceof FreightLiftBlockEntity lift) {
            if (player.isShiftKeyDown() && !lift.recall()) user.getInventory().placeItemBackInInventory(lift.recover());
            user.sendOverlayMessage(lift.statusDetail());
        }
        return InteractionResult.SUCCESS;
    }
}
