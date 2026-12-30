package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.mechanical.MechanicalParticipant;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import java.util.EnumMap;
import java.util.Map;

/** Horizontal straight conveyor; facing is the nominal travel direction, axle is perpendicular. */
public final class MechanicalConveyorBlock extends BaseEntityBlock {
    private static final BooleanProperty FRONT_JOINED = BooleanProperty.create("front_joined");
    private static final BooleanProperty BACK_JOINED = BooleanProperty.create("back_joined");
    private static final BooleanProperty LEFT_DRIVE = BooleanProperty.create("left_drive");
    private static final BooleanProperty RIGHT_DRIVE = BooleanProperty.create("right_drive");
    public static final BooleanProperty RAMP = BooleanProperty.create("ramp");
    public static final BooleanProperty GROUNDED = BooleanProperty.create("grounded");
    public static final int SURFACE_Y = 12;
    private static final VoxelShape SHAPE = Block.box(0, 4, 0, 16, SURFACE_Y, 16);
    private static final VoxelShape GROUNDED_SHAPE = Block.box(0, 0, 0, 16, SURFACE_Y, 16);

    private static final Map<Direction, VoxelShape> RAMPS = new EnumMap<>(Direction.class);
    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (int i = 0; i < 16; i++) {
                int top = SURFACE_Y - 15 + i;
                int bottom = top - 8;
                int a = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? i : 15 - i;
                shape = Shapes.or(shape, facing.getAxis() == Direction.Axis.X
                        ? Block.box(a, bottom, 0, a + 1, top, 16)
                        : Block.box(0, bottom, a, 16, top, a + 1));
            }
            RAMPS.put(facing, shape.optimize());
        }
    }

    public MechanicalConveyorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(FRONT_JOINED, false).setValue(BACK_JOINED, false)
                .setValue(LEFT_DRIVE, false).setValue(RIGHT_DRIVE, false)
                .setValue(RAMP, false).setValue(GROUNDED, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(MechanicalConveyorBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, FRONT_JOINED, BACK_JOINED, LEFT_DRIVE, RIGHT_DRIVE, RAMP, GROUNDED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withJoins(context.getLevel(), context.getClickedPos(), defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection()));
    }

    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return level instanceof Level world ? withJoins(world, pos, state) : state;
    }

    public static BlockState withJoins(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos below = pos.below();
        boolean grounded = level.hasChunkAt(below) && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
        boolean ramp = isRamp(state);
        return state.setValue(FRONT_JOINED, connectedBelt(level, pos, state, facing) != null)
                .setValue(BACK_JOINED, connectedBelt(level, pos, state, facing.getOpposite()) != null)
                .setValue(LEFT_DRIVE, !ramp && hasDriveNeighbor(level, pos, facing.getCounterClockWise()))
                .setValue(RIGHT_DRIVE, !ramp && hasDriveNeighbor(level, pos, facing.getClockWise()))
                .setValue(GROUNDED, grounded);
    }

    private static boolean hasDriveNeighbor(Level level, BlockPos pos, Direction side) {
        BlockPos neighborPos = pos.relative(side);
        if (!level.hasChunkAt(neighborPos)) return false;
        return level.getBlockEntity(neighborPos) instanceof MechanicalParticipant participant
                && !(participant instanceof MechanicalConveyorBlockEntity)
                && participant.connectsMechanical(side.getOpposite());
    }

    public static boolean isRamp(BlockState state) {
        return state.hasProperty(RAMP) && state.getValue(RAMP);
    }

    private static int endOffset(BlockState state, Direction end) {
        return isRamp(state) && end != state.getValue(BlockStateProperties.HORIZONTAL_FACING) ? -1 : 0;
    }

    public static BlockPos connectedBelt(Level level, BlockPos pos, BlockState state, Direction end) {
        int height = pos.getY() + endOffset(state, end);
        BlockPos horizontal = pos.relative(end);
        if (!level.hasChunkAt(horizontal)) return null;
        for (int offset = 0; offset <= 1; offset++) {
            BlockPos candidate = horizontal.atY(height + offset);
            BlockState target = level.getBlockState(candidate);
            if (target.getBlock() instanceof MechanicalConveyorBlock
                    && target.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == end.getAxis()
                    && candidate.getY() + endOffset(target, end.getOpposite()) == height) return candidate;
        }
        return null;
    }

    public static BlockPos endInventory(BlockPos pos, BlockState state, Direction end) {
        return pos.relative(end).offset(0, endOffset(state, end), 0);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (isRamp(state)) return RAMPS.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        return state.hasProperty(GROUNDED) && state.getValue(GROUNDED) ? GROUNDED_SHAPE : SHAPE;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MechanicalConveyorBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.MECHANICAL_CONVEYOR_ENTITY.get(), (l,p,s,b) -> b.tick());
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof MechanicalConveyorBlockEntity conveyor) conveyor.bind(player);
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (stack.getItem() instanceof br.com.quantumindustries.item.WorkshopToolItem) return InteractionResult.PASS;
        if (stack.is(ModItems.CONFIGURATION_WRENCH.get())) return InteractionResult.PASS;
        if (player instanceof ServerPlayer operator && level.getBlockEntity(pos) instanceof MechanicalConveyorBlockEntity conveyor) {
            if (!conveyor.insertManual(operator, stack)) operator.sendOverlayMessage(conveyor.status());
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer operator && level.getBlockEntity(pos) instanceof MechanicalConveyorBlockEntity conveyor) {
            conveyor.bind(operator);
            ItemStack item = conveyor.take(operator);
            if (!item.isEmpty()) operator.getInventory().placeItemBackInInventory(item);
            operator.sendOverlayMessage(conveyor.status());
        }
        return InteractionResult.SUCCESS;
    }
}
