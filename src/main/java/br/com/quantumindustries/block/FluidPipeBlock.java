package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.FluidInspectable;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionMode;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

public final class FluidPipeBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public enum End implements StringRepresentable {
        CLOSED("false"), FULL("true"), REDUCED("reduced");

        private final String value;
        End(String value) { this.value = value; }
        @Override public String getSerializedName() { return value; }
    }

    private static final Map<Direction, EnumProperty<End>> END_BY_DIRECTION = Map.of(
            Direction.NORTH, EnumProperty.create("north", End.class),
            Direction.SOUTH, EnumProperty.create("south", End.class),
            Direction.EAST, EnumProperty.create("east", End.class),
            Direction.WEST, EnumProperty.create("west", End.class),
            Direction.UP, EnumProperty.create("up", End.class, End.CLOSED, End.FULL),
            Direction.DOWN, EnumProperty.create("down", End.class, End.CLOSED, End.FULL));

    public static End end(BlockState state, Direction direction) {
        return state.getValue(END_BY_DIRECTION.get(direction));
    }

    private static final VoxelShape CORE_SHAPE = Block.box(4.6, 4.6, 4.6, 11.4, 11.4, 11.4);
    private static final Map<Direction, VoxelShape> ARM_SHAPES = Map.of(
            Direction.NORTH, Block.box(4.6, 4.6, 0, 11.4, 11.4, 4.6),
            Direction.SOUTH, Block.box(4.6, 4.6, 11.4, 11.4, 11.4, 16),
            Direction.WEST, Block.box(0, 4.6, 4.6, 4.6, 11.4, 11.4),
            Direction.EAST, Block.box(11.4, 4.6, 4.6, 16, 11.4, 11.4),
            Direction.UP, Block.box(4.6, 11.4, 4.6, 11.4, 16, 11.4),
            Direction.DOWN, Block.box(4.6, 0, 4.6, 11.4, 4.6, 11.4));

    private static final Map<Direction, VoxelShape> REDUCERS = Map.of(
            Direction.NORTH, Shapes.or(Block.box(4.6, 4.6, 2.3, 11.4, 11.4, 5.2),
                    Block.box(5.6, 5.6, 1.2, 10.4, 10.4, 2.3), Block.box(6.6, 6.6, 0, 9.4, 9.4, 1.2)),
            Direction.SOUTH, Shapes.or(Block.box(4.6, 4.6, 10.8, 11.4, 11.4, 13.7),
                    Block.box(5.6, 5.6, 13.7, 10.4, 10.4, 14.8), Block.box(6.6, 6.6, 14.8, 9.4, 9.4, 16)),
            Direction.WEST, Shapes.or(Block.box(2.3, 4.6, 4.6, 5.2, 11.4, 11.4),
                    Block.box(1.2, 5.6, 5.6, 2.3, 10.4, 10.4), Block.box(0, 6.6, 6.6, 1.2, 9.4, 9.4)),
            Direction.EAST, Shapes.or(Block.box(10.8, 4.6, 4.6, 13.7, 11.4, 11.4),
                    Block.box(13.7, 5.6, 5.6, 14.8, 10.4, 10.4), Block.box(14.8, 6.6, 6.6, 16, 9.4, 9.4)));

    private final boolean glass;
    private final boolean refractory;

    public FluidPipeBlock(Properties properties, boolean glass) {
        this(properties, glass, false);
    }

    public FluidPipeBlock(Properties properties, boolean glass, boolean refractory) {
        super(properties);
        this.glass = glass;
        this.refractory = refractory;
        BlockState state = this.stateDefinition.any();
        for (var property : END_BY_DIRECTION.values()) {
            state = state.setValue(property, End.CLOSED);
        }
        registerDefaultState(state.setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        END_BY_DIRECTION.values().forEach(builder::add);
        builder.add(BlockStateProperties.WATERLOGGED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean waterlogged = context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER);
        return computeState(context.getLevel(), context.getClickedPos(),
                defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, waterlogged));
    }

    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) {
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return computeState(level, pos, state);
    }

    public static BlockState computeState(BlockGetter level, BlockPos pos, BlockState base) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            boolean loaded = !(level instanceof Level world) || world.hasChunkAt(neighbor);
            var ownMode = ConfigurableConduit.modeAt(level, pos, direction);
            BlockState neighborState = loaded ? level.getBlockState(neighbor) : null;
            boolean openMouth = ownMode == ConnectionMode.PULL && loaded && neighborState.isAir();
            boolean connected = loaded && canConnect(level, neighbor, direction.getOpposite());
            End end = End.CLOSED;
            if (connected && neighborState.getBlock() instanceof PeristalticPumpBlock) {
                Direction discharge = neighborState.getValue(BlockStateProperties.HORIZONTAL_FACING);
                boolean receivesFromPump = direction == Direction.DOWN || direction.getOpposite() == discharge;
                if (receivesFromPump ? ownMode.allowsInput() : ownMode.allowsOutput()) {
                    end = direction.getAxis().isHorizontal() ? End.REDUCED : End.FULL;
                }
            } else if (connected) {
                if (!(neighborState.getBlock() instanceof FluidPipeBlock)
                        && neighborState.getFluidState().isSource()
                        && (neighborState.getFluidState().is(net.minecraft.tags.FluidTags.WATER)
                        || neighborState.getFluidState().is(net.minecraft.tags.FluidTags.LAVA))) {
                    // Only show an arm into open liquid if explicitly set to PULL, or when a dry pipe dips into a pool.
                    // Submerged pipes in AUTO must not sprout 6 phantom arms into the surrounding lake.
                    if (ownMode == ConnectionMode.PULL
                            || (!base.getValue(BlockStateProperties.WATERLOGGED) && ownMode == ConnectionMode.AUTO)) {
                        end = End.FULL;
                    }
                } else {
                    var otherMode = neighborState.getBlock() instanceof BiofuelMachineBlock
                            ? BiofuelMachineBlock.port(neighborState, direction.getOpposite()).fluidMode()
                            : ConfigurableConduit.modeAt(level, neighbor, direction.getOpposite());
                    if (ownMode.allowsInput() && otherMode.allowsOutput()
                            || ownMode.allowsOutput() && otherMode.allowsInput()) end = End.FULL;
                }
            } else if (openMouth) {
                end = End.FULL;
            }
            base = base.setValue(END_BY_DIRECTION.get(direction), end);
        }
        return base;
    }

    private static boolean canConnect(BlockGetter level, BlockPos neighbor, Direction fromSide) {
        BlockState state = level.getBlockState(neighbor);
        if (state.getBlock() instanceof FluidPipeBlock) return true;
        if (state.getFluidState().isSource()
                && (state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)
                || state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA))) return true;
        if (state.getBlock() instanceof PeristalticPumpBlock) {
            if (state.getValue(PeristalticPumpBlock.MOTOR)) return false;
            return fromSide.getAxis().isVertical()
                    || fromSide.getAxis() == state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
        }
        if (state.getBlock() instanceof SubmersiblePumpBlock) return fromSide == Direction.UP;
        if (state.getBlock() instanceof IndustrialConversionBlock conversion && conversion.kind() == IndustrialConversionBlock.Kind.BOILER)
            return fromSide != IndustrialConversionBlock.facing(state);
        if (state.getBlock() instanceof BiofuelMachineBlock) {
            return BiofuelMachineBlock.port(state, fromSide).fluidMode() != ConnectionMode.NONE;
        }
        if (level.getBlockEntity(neighbor) instanceof FluidInspectable) return true;
        return level instanceof Level world && world.getCapability(Capabilities.Fluid.BLOCK, neighbor, fromSide) != null;
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec(){
        return MapCodec.unit(()->new FluidPipeBlock(Properties.of().strength(1.0f).noOcclusion(),glass,refractory));
    }
    public boolean refractory() { return refractory; }
    public boolean hasWindow() { return glass; }

    @Override protected FluidState getFluidState(BlockState state) {
        return state.getValue(BlockStateProperties.WATERLOGGED)
                ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override protected RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){
        VoxelShape shape = CORE_SHAPE;
        for (Direction direction : Direction.values()) {
            End end = end(state, direction);
            if (end != End.CLOSED) {
                shape = Shapes.or(shape, end == End.REDUCED ? REDUCERS.get(direction) : ARM_SHAPES.get(direction));
            }
        }
        return shape;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new FluidPipeBlockEntity(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        return level.isClientSide()?null:createTickerHelper(type,ModBlocks.FLUID_PIPE_ENTITY.get(),(l,p,s,be)->be.tick());
    }
}
