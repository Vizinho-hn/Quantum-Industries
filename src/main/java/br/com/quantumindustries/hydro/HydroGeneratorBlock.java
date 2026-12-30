package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.MultiCell;
import br.com.quantumindustries.block.entity.MachinePartBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Sits on the turbine, with the same size, and has a terminal in the middle of each side. A click opens the panel of the turbine. */
public final class HydroGeneratorBlock extends BaseEntityBlock implements Footprint {
    private static final VoxelShape[] SHAPES = new VoxelShape[9];
    static {
        for (int part = 0; part < 9; part++) {
            int x = part % 3, z = part / 3;
            boolean corner = x != 1 && z != 1;
            SHAPES[part] = box(corner && x == 0 ? 5 : 0, 0, corner && z == 0 ? 5 : 0, corner && x == 2 ? 11 : 16,
                    part == MIDDLE ? 15 : 12, corner && z == 2 ? 11 : 16);
        }
    }

    public HydroGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false).setValue(PART, MIDDLE));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FORMED, PART); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FORMED) ? SHAPES[state.getValue(PART)] : Shapes.block();
    }
    /** Covers the turbine below, whichever of its blocks was clicked. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var pos = context.getClickedPos();
        var below = context.getLevel().getBlockState(pos.below());
        var middle = pos.relative(context.getHorizontalDirection());
        if (below.getBlock() instanceof HydroTurbineBlock turbine) {
            if (!below.getValue(FORMED)) return defaultBlockState();
            middle = turbine.machinePos(pos.below(), below).above();
        }
        var state = defaultBlockState().setValue(FORMED, true);
        if (MultiCell.fits(context, state, Footprint.around(middle))) return cell(state, middle, pos);
        MultiCell.noRoom(context, "3x3");
        return null;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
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
    public static boolean terminal(BlockState state, Direction side) {
        if (side == null) return Footprint.machine(state);
        return side.getAxis().isHorizontal() && (!state.getValue(FORMED) || Footprint.edge(state, side));
    }
    /** The blocks that have a terminal. */
    static List<BlockPos> outlets(BlockPos machine, BlockState state) {
        if (!state.getValue(FORMED)) return List.of(machine);
        return Direction.Plane.HORIZONTAL.stream().map(machine::relative).toList();
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(HydroGeneratorBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return Footprint.machine(state) ? RenderShape.MODEL : RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return Footprint.machine(state) ? new HydroGeneratorBlockEntity(pos, state) : new MachinePartBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.HYDRO_GENERATOR_ENTITY.get(), (world, pos, current, generator) -> {
            if (world.isClientSide()) generator.spin();
            else generator.tick();
        });
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return HydroTurbineBlock.open(level, machinePos(pos, state).below(), player);
    }
}
