package br.com.quantumindustries.production;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.WorkshopToolItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public final class WorkshopFeederBlock extends BaseEntityBlock {
    private static final VoxelShape TABLE = Shapes.or(Block.box(1, 0, 1, 15, 9, 15),
            Block.box(0, 9, 0, 16, MechanicalConveyorBlock.SURFACE_Y, 16));
    private static final VoxelShape SCALE = Shapes.or(Block.box(1, 0, 1, 15, 7, 15),
            Block.box(0, 7, 0, 16, 13, 16));
    private static final String KEY = "message.quantumindustries.workshop.";

    public WorkshopFeederBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(WorkshopFeederBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection());
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.is(ModBlocks.BATCH_SCALE.get()) ? SCALE : TABLE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WorkshopFeederBlockEntity(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.WORKSHOP_FEEDER_ENTITY.get(),
                (world, pos, current, machine) -> machine.tick());
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof WorkshopFeederBlockEntity machine ? machine.signal() : 0;
    }

    public static boolean allowed(Player player, Level level, BlockPos pos) {
        return player != null && player.isAlive() && !player.isSpectator() && player.mayBuild()
                && level.hasChunkAt(pos) && player.distanceToSqr(pos.getCenter()) <= 64 && level.mayInteract(player, pos);
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (stack.is(ModItems.CONFIGURATION_WRENCH.get()) || stack.getItem() instanceof WorkshopToolItem)
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer user && allowed(user, level, pos)
                && level.getBlockEntity(pos) instanceof WorkshopFeederBlockEntity machine) {
            if (machine.scale()) {
                if (!machine.supply(stack)) {
                    user.sendOverlayMessage(Component.translatable(KEY + "refused", machine.statusDetail()));
                    return InteractionResult.SUCCESS;
                }
            } else if (!machine.configure(machine.setting().marked(stack))) {
                user.sendOverlayMessage(Component.translatable(KEY + "busy"));
                return InteractionResult.SUCCESS;
            }
            user.sendOverlayMessage(machine.statusDetail());
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && allowed(user, level, pos)
                && level.getBlockEntity(pos) instanceof WorkshopFeederBlockEntity machine) {
            if (machine.occupied()) {
                if (user.isShiftKeyDown()) user.getInventory().placeItemBackInInventory(machine.recover());
            } else machine.configure(machine.setting().adjust(user.isShiftKeyDown()));
            user.sendOverlayMessage(machine.statusDetail());
        }
        return InteractionResult.SUCCESS;
    }
}
