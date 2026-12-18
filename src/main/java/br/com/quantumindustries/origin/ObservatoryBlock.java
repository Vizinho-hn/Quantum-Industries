package br.com.quantumindustries.origin;

import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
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
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

/** The frame has no proxy blocks. Every part is a real, independently recoverable installation. */
public final class ObservatoryBlock extends BaseEntityBlock {
    private static final VoxelShape STAND = Shapes.or(box(2, 0, 2, 14, 4, 14), box(4, 4, 4, 12, 11, 12),
            box(2, 11, 2, 14, 15, 14));
    private static final VoxelShape DIAL = Shapes.or(box(0, 0, 0, 16, 6, 16), box(1, 6, 1, 15, 15, 15));
    private final boolean center;

    public ObservatoryBlock(Properties props, boolean center) {
        super(props);
        this.center = center;
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(LIT, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(props -> new ObservatoryBlock(props, center));
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return center ? DIAL : STAND;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING, LIT);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(HORIZONTAL_FACING, rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return center ? new OriginBeacon(pos, state) : new ResonancePylon(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || !center ? null : createTickerHelper(type, ModBlocks.ORIGIN_BEACON_ENTITY.get(),
                (world, pos, current, beacon) -> beacon.tick());
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        return touch(level, pos, player, stack);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
            BlockPos pos, Player player, BlockHitResult hit) {
        return touch(level, pos, player, ItemStack.EMPTY);
    }
    private InteractionResult touch(Level level, BlockPos pos, Player player, ItemStack held) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user && mayUse(server, pos, user)) {
            var target = server.getBlockEntity(pos);
            if (target instanceof ResonancePylon stand) stand.touch(user, held);
            else if (target instanceof OriginBeacon hub) hub.touch(user, held);
        }
        return InteractionResult.SUCCESS;
    }
    static boolean mayUse(ServerLevel level, BlockPos pos, ServerPlayer player) {
        return player.level() == level && player.mayBuild() && player.isAlive() && !player.isSpectator()
                && level.hasChunkAt(pos) && level.mayInteract(player, pos) && player.distanceToSqr(pos.getCenter()) <= 64;
    }
    static net.minecraft.network.chat.MutableComponent tr(String key, Object... args) {
        return Component.translatable("gui.quantumindustries.origin." + key, args);
    }
    static void lamp(ServerLevel server, BlockPos pos, boolean light, boolean notify) {
        var state = server.getBlockState(pos);
        if (!(state.getBlock() instanceof ObservatoryBlock)) return;
        if (state.getValue(LIT) != light) server.setBlock(pos, state.setValue(LIT, light), Block.UPDATE_ALL);
        else if (notify) server.updateNeighbourForOutputSignal(pos, state.getBlock());
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        var entity = level.getBlockEntity(pos);
        if (entity instanceof OriginBeacon hub) return hub.signal();
        return entity instanceof ResonancePylon stand && stand.tone() != null ? stand.tone().strength() : 0;
    }
}
