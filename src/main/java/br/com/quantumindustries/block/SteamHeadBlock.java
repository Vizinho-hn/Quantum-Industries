package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Optional upper assembly. Only the lower machine owns resources, ports, drops and a ticker. */
public final class SteamHeadBlock extends Block {
    public static final BooleanProperty BOILER = BooleanProperty.create("boiler");
    private static final Map<Direction, VoxelShape> CYLINDER = Shapes.rotateHorizontal(Shapes.or(
            box(.5, 0, 2.5, 14.5, 6.5, 13.5), box(1.5, 6.5, 6.5, 13.5, 13, 9.5), box(6, 13, 6.5, 9, 16, 9.5)).optimize());
    private static final Map<Direction, VoxelShape> DRUM = Shapes.rotateHorizontal(Shapes.or(
            box(1, 0, 1, 15, 9, 15),
            box(9, 0, 9, 16, 16, 16), box(6, 9, 1, 10, 13, 9)).optimize());

    public SteamHeadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(BOILER, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING, BOILER);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        return state.getValue(BOILER) ? DRUM.get(facing.getOpposite()) : CYLINDER.get(facing);
    }

    private static boolean matches(BlockState part, BlockState base) {
        return part.is(ModBlocks.STEAM_HEAD.get()) && base.is(part.getValue(BOILER)
                ? ModBlocks.STEAM_BOILER.get() : ModBlocks.STEAM_ENGINE.get());
    }

    public static boolean hasHead(BlockGetter level, BlockPos base) {
        return matches(level.getBlockState(base.above()), level.getBlockState(base));
    }

    /** Never displace a block, fluid or entity. Old saves remain compact until explicitly extended. */
    public static boolean setExtended(ServerLevel level, BlockPos pos, Player player, boolean extend) {
        BlockPos top = pos.above();
        if (player.level() != level || !player.mayBuild() || player.isSpectator()
                || player.distanceToSqr(pos.getCenter()) > 64 || level.isOutsideBuildHeight(top)
                || !level.isInWorldBounds(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(top)
                || !level.mayInteract(player, pos) || !level.mayInteract(player, top)) return false;
        BlockState base = level.getBlockState(pos);
        if (!(base.getBlock() instanceof IndustrialConversionBlock machine) || !machine.kind().steam()) return false;
        if (!extend) return matches(level.getBlockState(top), base) && level.removeBlock(top, false);
        if (!level.getBlockState(top).isAir()) return false;
        BlockState head = ModBlocks.STEAM_HEAD.get().defaultBlockState()
                .setValue(BOILER, base.is(ModBlocks.STEAM_BOILER.get()))
                .setValue(HORIZONTAL_FACING, IndustrialConversionBlock.facing(base));
        return level.isUnobstructed(head, top, CollisionContext.empty()) && level.setBlockAndUpdate(top, head);
    }

    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction side, BlockPos neighbor, BlockState other, RandomSource random) {
        if (side != Direction.DOWN) return state;
        return matches(state, other) ? state.setValue(HORIZONTAL_FACING, IndustrialConversionBlock.facing(other))
                : Blocks.AIR.defaultBlockState();
    }

    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean copyData) {
        return new ItemStack(state.getValue(BOILER) ? ModBlocks.STEAM_BOILER.get() : ModBlocks.STEAM_ENGINE.get());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        BlockState base = level.getBlockState(pos.below());
        return matches(state, base) ? ((IndustrialConversionBlock) base.getBlock())
                .useWithoutItem(base, level, pos.below(), player, hit) : InteractionResult.PASS;
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        BlockState base = level.getBlockState(pos.below());
        return matches(state, base) ? ((IndustrialConversionBlock) base.getBlock())
                .useItemOn(stack, base, level, pos.below(), player, hand, hit.withDirection(Direction.UP))
                : InteractionResult.PASS;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(BOILER) || !random.nextBoolean()
                || !(level.getBlockEntity(pos.below()) instanceof SteamBoilerBlockEntity boiler)
                || boiler.statusState() != MachineStatusInspectable.State.WORKING) return;
        // The chimney stands in one of the corners at the back.
        var back = state.getValue(HORIZONTAL_FACING);
        var side = back.getCounterClockWise();
        level.addParticle(ParticleTypes.SMOKE, pos.getX() + .5 + (back.getStepX() + side.getStepX()) * .28,
                pos.getY() + 1.03, pos.getZ() + .5 + (back.getStepZ() + side.getStepZ()) * .28, 0, .045, 0);
    }
}
