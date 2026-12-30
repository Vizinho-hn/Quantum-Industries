package br.com.quantumindustries.production;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

public final class MillworkBlock extends BaseEntityBlock {
    public MillworkBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(MillworkBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MillworkBlockEntity(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.MILLWORK_ENTITY.get(),
                (world, pos, current, machine) -> machine.tick());
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof br.com.quantumindustries.item.WorkshopToolItem) return InteractionResult.PASS;
        boolean crank = stack.is(ModItems.HAND_CRANK.get());
        if (!crank && Millwork.find(state.is(ModBlocks.SCREW_PRESS.get()), stack) == null)
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof MillworkBlockEntity machine) {
            if (crank) machine.stroke();
            else machine.insert(stack, player.isShiftKeyDown() ? stack.getCount() : 1);
            user.sendOverlayMessage(machine.statusDetail());
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
            BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof MillworkBlockEntity machine) {
            ItemStack result = !machine.product().isEmpty() ? machine.takeProduct(64)
                    : user.isShiftKeyDown() ? machine.recover() : ItemStack.EMPTY;
            if (!result.isEmpty()) user.getInventory().placeItemBackInInventory(result);
            else {
                if (!user.isShiftKeyDown()) machine.stroke();
                user.sendOverlayMessage(machine.statusDetail());
            }
        }
        return InteractionResult.SUCCESS;
    }
}
