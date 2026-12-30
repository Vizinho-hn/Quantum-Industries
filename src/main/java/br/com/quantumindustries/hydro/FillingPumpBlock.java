package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.MultiCell;
import br.com.quantumindustries.block.entity.MachinePartBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static br.com.quantumindustries.block.PeristalticPumpBlock.FORMED;
import static br.com.quantumindustries.block.PeristalticPumpBlock.MOTOR;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** The nozzle looks at the basin, the suction pipe arrives at the back and the motor stands on top. Older worlds have no motor block. */
public final class FillingPumpBlock extends BaseEntityBlock implements MultiCell {
    private static final VoxelShape MOTOR_SHAPE = box(1, 0, 1, 15, 15, 15);

    public FillingPumpBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(FORMED, false).setValue(MOTOR, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(FillingPumpBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return state.getValue(MOTOR) ? RenderShape.INVISIBLE : RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HORIZONTAL_FACING, FORMED, MOTOR); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(MOTOR) ? MOTOR_SHAPE : Shapes.block();
    }
    @Override public BlockPos machinePos(BlockPos pos, BlockState state) { return state.getValue(MOTOR) ? pos.below() : pos; }
    @Override public List<BlockPos> cells(BlockPos machine, BlockState state) {
        return state.getValue(FORMED) || state.getValue(MOTOR) ? List.of(machine, machine.above()) : List.of(machine);
    }
    @Override public BlockState cell(BlockState state, BlockPos machine, BlockPos pos) {
        boolean motor = !pos.equals(machine);
        return state.setValue(MOTOR, motor).setValue(FORMED, !motor);
    }
    /** The motor covers the top of the casing. Water uses the front and the back. */
    public static boolean terminal(BlockState state, Direction side) {
        if (side == null) return true;
        if (side.getAxis() == state.getValue(HORIZONTAL_FACING).getAxis()) return false;
        return side.getAxis().isHorizontal() || !state.getValue(MOTOR) && (side == Direction.DOWN || !state.getValue(FORMED));
    }
    /** Fits the end of a penstock. Without one, the nozzle points where the player looks. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var front = context.getHorizontalDirection();
        for (var side : Direction.Plane.HORIZONTAL)
            if (context.getLevel().getBlockState(context.getClickedPos().relative(side)).getBlock() instanceof PenstockBlock)
                front = side.getOpposite();
        var state = defaultBlockState().setValue(HORIZONTAL_FACING, front).setValue(FORMED, true);
        if (MultiCell.fits(context, state, cells(context.getClickedPos(), state))) return state;
        MultiCell.noRoom(context, "1x2");
        return null;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof FillingPumpBlockEntity pump) pump.assign(player);
        if (!level.isClientSide()) build(level, pos, state);
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos other, BlockState neighbor, RandomSource random) {
        return broken(pos, state, other, neighbor) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, other, neighbor, random);
    }
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        destroy(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(MOTOR) ? new MachinePartBlockEntity(pos, state) : new FillingPumpBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.FILLING_PUMP_ENTITY.get(),
                (world, pos, current, pump) -> pump.tick());
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(machinePos(pos, state)) instanceof FillingPumpBlockEntity pump)
            user.sendOverlayMessage(pump.statusDetail());
        return InteractionResult.SUCCESS;
    }
}
