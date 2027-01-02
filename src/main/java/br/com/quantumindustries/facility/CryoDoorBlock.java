package br.com.quantumindustries.facility;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Hermetic door, two blocks high. It closes itself, and the doors of one vestibule do not open together unless forced. */
public final class CryoDoorBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN, POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty INTERLOCK_LOCKED = BooleanProperty.create("interlock_locked");
    public static final int CLOSE_DELAY = 90;
    private static final int RETRY = 10;
    private static final VoxelShape CLOSED_X = box(0, 0, 3, 16, 16, 13), CLOSED_Z = box(3, 0, 0, 13, 16, 16);
    private static final VoxelShape JAMBS_X = Shapes.or(box(0, 0, 3, 2, 16, 13), box(14, 0, 3, 16, 16, 13));
    private static final VoxelShape JAMBS_Z = Shapes.or(box(3, 0, 0, 13, 16, 2), box(3, 0, 14, 13, 16, 16));
    private static final VoxelShape LOWER_X = Shapes.or(JAMBS_X, box(0, 0, 3, 16, .5, 13));
    private static final VoxelShape LOWER_Z = Shapes.or(JAMBS_Z, box(3, 0, 0, 13, .5, 16));
    private static final VoxelShape UPPER_X = Shapes.or(JAMBS_X, box(0, 14, 3, 16, 16, 13));
    private static final VoxelShape UPPER_Z = Shapes.or(JAMBS_Z, box(3, 14, 0, 13, 16, 16));

    public CryoDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(OPEN, false).setValue(POWERED, false).setValue(INTERLOCK_LOCKED, false));
    }
    @Override protected MapCodec<? extends Block> codec() { return simpleCodec(CryoDoorBlock::new); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPEN, POWERED, INTERLOCK_LOCKED);
    }

    public static BlockPos base(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.immutable() : pos.below();
    }
    public static boolean isOpen(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof CryoDoorBlock && state.getValue(OPEN);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean acrossX = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        if (!state.getValue(OPEN)) return acrossX ? CLOSED_X : CLOSED_Z;
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) return acrossX ? LOWER_X : LOWER_Z;
        return acrossX ? UPPER_X : UPPER_Z;
    }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type != PathComputationType.WATER && state.getValue(OPEN);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var above = context.getClickedPos().above();
        var level = context.getLevel();
        if (!level.isInWorldBounds(above) || !level.getBlockState(above).canBeReplaced(context)) return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction side, BlockPos near, BlockState other, RandomSource random) {
        var half = state.getValue(HALF);
        if (side != (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)) return state;
        return other.is(this) && other.getValue(HALF) != half ? other.setValue(HALF, half) : Blocks.AIR.defaultBlockState();
    }
    /** The lower half owns the drop, so breaking the upper half in creative must not release it. */
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && player.preventsBlockDrops() && state.getValue(HALF) == DoubleBlockHalf.UPPER
                && server.getBlockState(pos.below()).is(this))
            server.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer user)) return InteractionResult.SUCCESS;
        if (user.isSpectator() || !server.mayInteract(user, pos)) return InteractionResult.SUCCESS;
        var base = base(pos, state);
        if (state.getValue(OPEN)) {
            if (!close(server, base)) user.sendOverlayMessage(Facility.tr("cryo_door.occupied"));
        } else if (!open(server, base, user.isShiftKeyDown())) user.sendOverlayMessage(Facility.tr("cryo_door.interlock"));
        return InteractionResult.SUCCESS;
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block source, Orientation orientation, boolean moved) {
        if (!(level instanceof ServerLevel server)) return;
        var base = base(pos, state);
        var lower = server.getBlockState(base);
        if (!lower.is(this)) return;
        boolean signal = server.hasNeighborSignal(base) || server.hasNeighborSignal(base.above());
        if (signal == lower.getValue(POWERED)) return;
        set(server, base, POWERED, signal);
        if (signal) open(server, base, false);
        else close(server, base);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        if (state.getValue(OPEN)) {
            if (!close(level, pos)) level.scheduleTick(pos, this, RETRY);
        } else refresh(level, pos);
    }

    /** Returns false when another door of the vestibule is open and the caller did not force this one. */
    public boolean open(ServerLevel level, BlockPos base, boolean force) {
        var state = level.getBlockState(base);
        if (!state.is(this) || state.getValue(OPEN)) return true;
        var partners = CryoRoomScanner.partners(level, base);
        if (!force && partners.stream().anyMatch(door -> isOpen(level, door))) {
            set(level, base, INTERLOCK_LOCKED, true);
            level.scheduleTick(base, this, CLOSE_DELAY);
            level.playSound(null, base, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, .5f, .7f);
            return false;
        }
        set(level, base, OPEN, true);
        set(level, base, INTERLOCK_LOCKED, false);
        for (var door : partners) if (!isOpen(level, door)) {
            set(level, door, INTERLOCK_LOCKED, true);
            // Recheck the lamp later, in case this door is broken instead of closed.
            level.scheduleTick(door, this, CLOSE_DELAY + RETRY);
        }
        // A lamp check or an earlier cycle may still be queued, and it would shut this opening too soon.
        level.getBlockTicks().clearArea(new BoundingBox(base));
        level.scheduleTick(base, this, CLOSE_DELAY);
        level.playSound(null, base, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, .8f, .8f);
        return true;
    }
    /** Returns false while something solid stands in the doorway. */
    public boolean close(ServerLevel level, BlockPos base) {
        var state = level.getBlockState(base);
        if (!state.is(this) || !state.getValue(OPEN)) return true;
        var doorway = new AABB(base).expandTowards(0, 1, 0);
        if (!level.getEntitiesOfClass(Entity.class, doorway, e -> e.blocksBuilding && e.isAlive() && !e.isSpectator()).isEmpty())
            return false;
        set(level, base, OPEN, false);
        refresh(level, base);
        for (var door : CryoRoomScanner.partners(level, base)) refresh(level, door);
        level.playSound(null, base, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, .8f, .8f);
        return true;
    }
    /** A closed door shows amber exactly while one of its partners is open. */
    private void refresh(ServerLevel level, BlockPos base) {
        boolean locked = !isOpen(level, base)
                && CryoRoomScanner.partners(level, base).stream().anyMatch(door -> isOpen(level, door));
        set(level, base, INTERLOCK_LOCKED, locked);
        if (locked) level.scheduleTick(base, this, CLOSE_DELAY);
    }
    private void set(ServerLevel level, BlockPos base, BooleanProperty property, boolean value) {
        for (var pos : new BlockPos[]{base, base.above()}) {
            var state = level.getBlockState(pos);
            if (state.is(this) && state.getValue(property) != value)
                level.setBlock(pos, state.setValue(property, value), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
