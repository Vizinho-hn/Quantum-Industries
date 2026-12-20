package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.world.InteractionHand;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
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

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public final class HatchBlock extends BaseEntityBlock {
    public enum Type {
        FE_INLET, CRYOGENIC_INLET, MATERIAL_INLET, MATERIAL_OUTLET, STOCK_READER, WATER_INLET, FE_OUTLET, DRY_CASK, ORBITAL_RECEIVER, COOLANT_RETURN;
        public boolean power() { return this == FE_INLET || this == FE_OUTLET; }
        public boolean input() { return this == MATERIAL_INLET || this == CRYOGENIC_INLET || this == DRY_CASK || this == ORBITAL_RECEIVER; }
        public boolean output() { return this == MATERIAL_OUTLET || this == CRYOGENIC_INLET || this == COOLANT_RETURN; }
    }
    private final Type type;
    public Type type() { return type; }
    public HatchBlock(Properties properties, Type type) {
        super(properties);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(p -> new HatchBlock(p, type)); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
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
        return new ServiceHatch(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.HATCH_ENTITY.get(),
                (world, pos, current, hatch) -> hatch.tick());
    }
    @Override public void setPlacedBy(Level world, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(world, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && world.getBlockEntity(pos) instanceof ServiceHatch hatch)
            hatch.assign(player.getUUID());
    }
    @Override protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (type == Type.WATER_INLET && held.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
            if (player instanceof ServerPlayer user && user.mayBuild() && !user.isSpectator()
                    && level.mayInteract(user, pos) && user.distanceToSqr(pos.getCenter()) <= 64
                    && level.getBlockEntity(pos) instanceof ServiceHatch hatch && hatch.accessible(user.getUUID())
                    && hit.getDirection() == hatch.face()) {
                hatch.assign(user.getUUID());
                net.neoforged.neoforge.transfer.fluid.FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection(), null);
                user.sendOverlayMessage(hatch.statusDetail());
            }
            return InteractionResult.SUCCESS;
        }
        if (!type.input() || held.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof ServiceHatch hatch)
            hatch.touch(user, held);
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof ServiceHatch hatch)
            hatch.touch(user, ItemStack.EMPTY);
        return InteractionResult.SUCCESS;
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof ServiceHatch hatch ? hatch.comparator() : 0;
    }
}
