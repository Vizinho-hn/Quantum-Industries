package br.com.quantumindustries.facility;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** FACING points at the fan, out of the room. The coil on the opposite side touches the cold air. */
public final class CryoHeatExchangerBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** Set by the cabinet while the fan moves heat. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int OPEN_AIR = 12, MINIMUM = 6;
    private static final int CLIMATE = 3, WET = 4, BLUE_ICE = 6;
    private static final float COLD_BIOME = .15f, HOT_BIOME = 1.5f;

    public CryoHeatExchangerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public static boolean coldBiome(Level level, BlockPos pos) { return level.getBiome(pos).value().getBaseTemperature() <= COLD_BIOME; }
    public static boolean hotBiome(Level level, BlockPos pos) { return level.getBiome(pos).value().getBaseTemperature() >= HOT_BIOME; }

    /** Cooling units allowed by the block in front of the fan. Zero means that the exhaust is obstructed. */
    public static int output(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CryoHeatExchangerBlock)) return 0;
        var outside = pos.relative(state.getValue(FACING));
        if (!level.hasChunkAt(outside)) return 0;
        var sink = level.getBlockState(outside);
        int bonus = sink.is(Blocks.BLUE_ICE) ? BLUE_ICE
                : sink.is(Blocks.ICE) || sink.is(Blocks.PACKED_ICE) || sink.getFluidState().is(FluidTags.WATER) ? WET : 0;
        if (bonus == 0 && sink.isCollisionShapeFullBlock(level, outside)) return 0;
        int climate = coldBiome(level, outside) ? CLIMATE : hotBiome(level, outside) ? -CLIMATE : 0;
        return Math.max(MINIMUM, OPEN_AIR + climate + bonus);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(CryoHeatExchangerBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }
    /** The fan faces a builder standing outside. Sneaking turns it away, for a builder inside the room. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var look = context.getNearestLookingDirection();
        return defaultBlockState().setValue(FACING, context.isSecondaryUseActive() ? look : look.getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CryoHeatExchanger(pos, state); }
}
