package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.GravityWinchBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Guincho de Contrapeso Gravitacional (Era I — Ep,g = m * g * h).
 */
public final class GravityWinchBlock extends AxialTransmissionBlock {
    public static final MapCodec<GravityWinchBlock> CODEC = simpleCodec(GravityWinchBlock::new);

    private static final VoxelShape Z_SHAPE = Shapes.or(box(3, 0, 1, 13, 12, 4),
            box(3, 0, 12, 13, 12, 15), box(2, 3, 4, 14, 13, 12), box(6, 6, 0, 10, 10, 16));
    private static final VoxelShape X_SHAPE = Shapes.or(box(1, 0, 3, 4, 12, 13),
            box(12, 0, 3, 15, 12, 13), box(4, 3, 2, 12, 13, 14), box(0, 6, 6, 16, 10, 10));

    public GravityWinchBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var axis = context.getClickedFace().getAxis();
        if (!axis.isHorizontal()) axis = context.getHorizontalDirection().getAxis();
        return defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.AXIS)) {
            case X -> X_SHAPE;
            case Z -> Z_SHAPE;
            case Y -> Shapes.block(); // Legacy vertical placements retain their ports.
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GravityWinchBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (stack.is(Items.LEAD)) {
            if (player instanceof ServerPlayer operator
                    && level.getBlockEntity(pos) instanceof GravityWinchBlockEntity winch) {
                winch.installRope(operator, stack);
                operator.sendOverlayMessage(winch.statusLine());
            }
            return InteractionResult.SUCCESS;
        }
        GravityWinchBlockEntity.MassTier candidate = GravityWinchBlockEntity.MassTier.fromItem(stack);
        if (candidate == GravityWinchBlockEntity.MassTier.NONE) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (player instanceof ServerPlayer operator
                && level.getBlockEntity(pos) instanceof GravityWinchBlockEntity winch) {
            winch.installMass(candidate, operator, stack);
            operator.sendOverlayMessage(winch.statusLine());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit) {
        if (player instanceof ServerPlayer operator
                && level.getBlockEntity(pos) instanceof GravityWinchBlockEntity winch) {
            if (player.isShiftKeyDown()) {
                if (winch.massTier() == GravityWinchBlockEntity.MassTier.NONE) {
                    winch.removeRope(operator);
                } else {
                    winch.removeMass(operator);
                }
            } else {
                winch.cycleMode();
            }
            operator.sendOverlayMessage(winch.statusLine());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide()
                ? null
                : createTickerHelper(
                        type,
                        ModBlocks.GRAVITY_WINCH_ENTITY.get(),
                        (l, p, s, be) -> be.tickServer());
    }
}
