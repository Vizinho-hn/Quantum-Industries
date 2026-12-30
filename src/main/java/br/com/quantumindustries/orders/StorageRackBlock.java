package br.com.quantumindustries.orders;

import br.com.quantumindustries.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public final class StorageRackBlock extends BaseEntityBlock {
    static final IntegerProperty DRIVES = IntegerProperty.create("drives", 0, StorageRack.BAYS);

    public StorageRackBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(DRIVES, 0));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(StorageRackBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING, DRIVES);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageRack(pos, state);
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof StorageRack rack)
            rack.bind(user);
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.STORAGE_SSD.get())) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof StorageRack rack && rack.bind(user)) {
            if (rack.mount(stack)) {
                updateBays(level, pos, state, rack);
                status(user, rack);
            }
            else user.sendOverlayMessage(Component.translatable("qi.rack.rejected"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof StorageRack rack && rack.bind(user)) {
            if (user.isShiftKeyDown()) {
                var disk = rack.eject();
                if (!disk.isEmpty()) {
                    updateBays(level, pos, state, rack);
                    user.getInventory().placeItemBackInInventory(disk);
                }
            }
            status(user, rack);
        }
        return InteractionResult.SUCCESS;
    }

    private static void updateBays(Level level, BlockPos pos, BlockState state, StorageRack rack) {
        level.setBlock(pos, state.setValue(DRIVES, rack.drives().size()), Block.UPDATE_CLIENTS);
    }

    private static void status(ServerPlayer user, StorageRack rack) {
        int bays = rack.drives().size();
        user.sendOverlayMessage(Component.translatable("qi.rack.status",
                bays, StorageRack.BAYS, rack.used(), bays * StorageRack.CAPACITY));
    }
}
