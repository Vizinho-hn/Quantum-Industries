package br.com.quantumindustries.block;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity;
import br.com.quantumindustries.block.entity.PumpMotorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.MachineFaces;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Two blocks long: the casing holds the machine and the motor lies in front of it. Pumps of older worlds have the casing only. */
public final class PeristalticPumpBlock extends BaseEntityBlock {
    /** On the casing: the motor has its own block. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    /** This block is the motor. */
    public static final BooleanProperty MOTOR = BooleanProperty.create("motor");

    public PeristalticPumpBlock(Properties properties) {
        super(properties);registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH)
                .setValue(FORMED, false).setValue(MOTOR, false));
    }

    public static PeristalticPumpBlockEntity pumpAt(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(MOTOR)) pos = pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        if (level instanceof Level world && !world.hasChunkAt(pos)) return null;
        return level.getBlockEntity(pos) instanceof PeristalticPumpBlockEntity pump ? pump : null;
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec(){return simpleCodec(PeristalticPumpBlock::new);}
    @Override protected RenderShape getRenderShape(BlockState s){return s.getValue(MOTOR)?RenderShape.INVISIBLE:RenderShape.MODEL;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.HORIZONTAL_FACING,FORMED,MOTOR);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var facing = c.getHorizontalDirection().getOpposite();
        var motor = c.getClickedPos().relative(facing);
        if (!c.getLevel().getWorldBorder().isWithinBounds(motor) || !c.getLevel().getBlockState(motor).canBeReplaced(c)) return null;
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(FORMED, true);
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && state.getValue(FORMED))
            level.setBlock(pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING)),
                    state.setValue(FORMED, false).setValue(MOTOR, true), Block.UPDATE_ALL);
    }
    /** Turns the pump around its casing, to the next side with room for the motor. Null when there is none. */
    public static BlockState turn(ServerLevel level, BlockPos pos, BlockState state, boolean reverse) {
        var old = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var casing = state.getValue(MOTOR) ? pos.relative(old.getOpposite()) : pos;
        for (var facing = reverse ? old.getCounterClockWise() : old.getClockWise(); facing != old;
                facing = reverse ? facing.getCounterClockWise() : facing.getClockWise()) {
            var motor = casing.relative(facing);
            if (!level.hasChunkAt(motor) || !level.getWorldBorder().isWithinBounds(motor) || !level.getBlockState(motor).canBeReplaced()) continue;
            var turned = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(MOTOR, false).setValue(FORMED, true);
            var air = Blocks.AIR.defaultBlockState();
            // Both halves move before the neighbours look at them.
            level.setBlock(casing.relative(old), air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.setBlock(casing, turned, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.setBlock(motor, turned.setValue(MOTOR, true).setValue(FORMED, false), Block.UPDATE_ALL);
            air.updateNeighbourShapes(level, casing.relative(old), Block.UPDATE_ALL);
            turned.updateNeighbourShapes(level, casing, Block.UPDATE_ALL);
            level.updateNeighborsAt(casing.relative(old), turned.getBlock());
            level.updateNeighborsAt(casing, turned.getBlock());
            MachineFaces.turned(level, casing);
            return turned;
        }
        return null;
    }
    /** One half goes with the other. */
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        var facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        boolean motor = state.getValue(MOTOR);
        if ((motor || state.getValue(FORMED)) && direction == (motor ? facing.getOpposite() : facing)
                && neighbor != state.setValue(MOTOR, !motor).setValue(FORMED, motor)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }
    /** In creative, taking the motor away leaves no pump on the floor. */
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(MOTOR)) {
            var casing = pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
            if (level.getBlockState(casing) == state.setValue(MOTOR, false).setValue(FORMED, true))
                level.setBlock(casing, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){
        return s.getValue(MOTOR) ? new PumpMotorBlockEntity(pos, s) : new PeristalticPumpBlockEntity(pos,s);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState s,BlockEntityType<T> type){
        return level.isClientSide()?null:createTickerHelper(type,ModBlocks.PERISTALTIC_PUMP_ENTITY.get(),(l,p,st,be)->be.tick());
    }
    @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit){
        if(!stack.is(ModItems.HAND_CRANK.get()))return InteractionResult.TRY_WITH_EMPTY_HAND;
        if(level instanceof ServerLevel server&&player instanceof ServerPlayer op
                &&pumpAt(server, pos, state) instanceof PeristalticPumpBlockEntity be){
            if(!be.pump(false))op.sendOverlayMessage(be.inspectDetail());
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if (player instanceof ServerPlayer op && pumpAt(level, pos, s) instanceof PeristalticPumpBlockEntity be) {
            String face = s.getValue(MOTOR) ? null : hit.getDirection() == Direction.UP ? "outlet"
                    : hit.getDirection() == s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite() ? "intake" : null;
            op.sendOverlayMessage(face == null ? be.inspectDetail()
                    : Component.translatable("message.quantumindustries.pump." + face)
                            .append(" | ").append(be.inspectDetail()));
        }
        return InteractionResult.SUCCESS;
    }
}
