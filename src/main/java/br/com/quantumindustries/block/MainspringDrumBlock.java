package br.com.quantumindustries.block;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.MainspringDrumBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tambor de Mola Helicoidal (Era I — Ep,e = 0.5 * k * x^2).
 */
public final class MainspringDrumBlock extends AxialTransmissionBlock {
    public static final MapCodec<MainspringDrumBlock> CODEC = simpleCodec(MainspringDrumBlock::new);

    private static final VoxelShape Z_SHAPE = Shapes.or(
            box(1, 0, 2, 15, 2.8, 14),
            box(1.5, 2.6, 2.8, 14.5, 14.5, 13.2),
            box(6, 6, 0, 10, 10, 16));
    private static final VoxelShape X_SHAPE = Shapes.or(
            box(2, 0, 1, 14, 2.8, 15),
            box(2.8, 2.6, 1.5, 13.2, 14.5, 14.5),
            box(0, 6, 6, 16, 10, 10));
    private static final VoxelShape Y_SHAPE = Shapes.or(
            box(1.5, 2.8, 1.5, 14.5, 13.2, 14.5),
            box(6, 0, 6, 10, 16, 10));

    public MainspringDrumBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.AXIS)) {
            case X -> X_SHAPE;
            case Z -> Z_SHAPE;
            case Y -> Y_SHAPE;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MainspringDrumBlockEntity(pos, state);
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
        if (stack.is(ModItems.IMPACT_PICKAXE.get())) {
            if (player instanceof ServerPlayer operator
                    && level.getBlockEntity(pos) instanceof MainspringDrumBlockEntity drum) {
                int steps = drum.chargePortableSpring(stack);
                operator.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                        "message.quantumindustries.personal.spring_transfer", steps));
            }
            return InteractionResult.SUCCESS;
        }
        if (!stack.is(ModItems.HAND_CRANK.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (player instanceof ServerPlayer operator
                && level.getBlockEntity(pos) instanceof MainspringDrumBlockEntity drum) {
            drum.installCrank(operator, stack);
            operator.sendOverlayMessage(drum.statusLine());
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
                && level.getBlockEntity(pos) instanceof MainspringDrumBlockEntity drum) {
            if (player.isShiftKeyDown() && drum.installed()) {
                ItemStack removed = drum.detachCrank(operator);
                if (!removed.isEmpty()) {
                    operator.getInventory().placeItemBackInInventory(removed);
                }
            } else if (!player.isShiftKeyDown() && drum.installed() && drum.effectiveMode() == MainspringDrumBlockEntity.Mode.WINDING) {
                drum.turn(operator);
            } else {
                drum.cycleMode();
            }
            operator.sendOverlayMessage(drum.statusLine());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block block,
            Orientation orientation,
            boolean isMoving) {
        super.neighborChanged(state, level, pos, block, orientation, isMoving);
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof MainspringDrumBlockEntity drum) {
            drum.refreshRedstoneSignal();
        }
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide()
                ? null
                : createTickerHelper(
                        type,
                        ModBlocks.MAINSPRING_DRUM_ENTITY.get(),
                        (l, p, s, be) -> be.tickServer());
    }
}
