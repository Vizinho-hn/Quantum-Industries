package br.com.quantumindustries.production;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.MechanicalParticipant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Local timberwork and its clearance envelope. Only the winch owns state. */
public record MiningFrame(BlockPos origin, Direction front, MiningRig rig) {
    public enum Fault { NONE, UNLOADED, FOOTING, GEAR, ALIGN, POST, TRACK, TURN, SHAFT, AXIS, CLEAR, SHARED }
    public record Check(Fault fault, BlockPos pos) {
        public boolean ready() { return fault == Fault.NONE; }
    }

    public static final class Trestle extends Block {
        private static final VoxelShape POST = box(2, 0, 2, 14, 16, 14);
        public Trestle(Properties properties) { super(properties); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return POST;
        }
    }

    public static final class Rail extends Block {
        private static final VoxelShape Z = box(3, 0, 0, 13, 9, 16);
        private static final VoxelShape X = box(0, 0, 3, 16, 9, 13);
        public Rail(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(HORIZONTAL_FACING);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection());
        }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(HORIZONTAL_FACING).getAxis() == Direction.Axis.Z ? Z : X;
        }
    }

    public BlockPos at(int x, int y, int z) {
        return origin.relative(front.getClockWise(), x).relative(front.getOpposite(), z).above(y);
    }

    public BlockPos target(MiningRig.Cell cell) { return at(cell.x(), -cell.depth(), cell.z()); }

    public boolean loaded(ServerLevel world) {
        int r = rig.radius();
        // A seven-block square crosses at most four chunks, each containing a corner.
        return world.hasChunkAt(at(-r, 0, 0)) && world.hasChunkAt(at(r, 0, 0))
                && world.hasChunkAt(at(-r, 0, 2 * r)) && world.hasChunkAt(at(r, 0, 2 * r));
    }

    public Check inspect(ServerLevel world) {
        if (!loaded(world)) return new Check(Fault.UNLOADED, origin);
        int r = rig.radius();
        // Accept either front corner as the drive foot.
        boolean mirror = world.getBlockState(at(r, 0, 0)).is(ModBlocks.COMPACT_GEARBOX.get())
                || world.getBlockState(at(-r, 0, 0)).is(ModBlocks.MINE_TRESTLE.get());
        for (var mount : rig.frame()) {
            var pos = at(mirror ? -mount.x() : mount.x(), mount.y(), mount.z());
            if (!world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos))
                return new Check(Fault.CLEAR, pos);
            if (mount.y() == 0 && mount.part() != MiningRig.Part.SHAFT
                    && !world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP))
                return new Check(Fault.FOOTING, pos.below());
            var state = world.getBlockState(pos);
            if (mount.part() == MiningRig.Part.GEARBOX) {
                if (!state.is(ModBlocks.COMPACT_GEARBOX.get()))
                    return new Check(state.isAir() ? Fault.GEAR : Fault.CLEAR, pos);
                if (state.getValue(BlockStateProperties.AXIS) == front.getClockWise().getAxis())
                    return new Check(Fault.ALIGN, pos);
            } else if (mount.part() == MiningRig.Part.TRESTLE) {
                if (!state.is(ModBlocks.MINE_TRESTLE.get()))
                    return new Check(state.isAir() ? Fault.POST : Fault.CLEAR, pos);
            } else if (mount.part() == MiningRig.Part.SHAFT) {
                if (state.isAir()) return new Check(Fault.SHAFT, pos);
                if (!(world.getBlockEntity(pos) instanceof MechanicalParticipant shaft))
                    return new Check(Fault.CLEAR, pos);
                if (!shaft.connectsMechanical(front.getClockWise()) || !shaft.connectsMechanical(front.getCounterClockWise()))
                    return new Check(Fault.AXIS, pos);
            } else {
                if (!state.is(ModBlocks.MINE_RAIL.get()))
                    return new Check(state.isAir() ? Fault.TRACK : Fault.CLEAR, pos);
                if (state.getValue(HORIZONTAL_FACING).getAxis() != front.getAxis()) return new Check(Fault.TURN, pos);
            }
        }
        var opposite = at(0, 0, 2 * r);
        if (world.getBlockState(opposite).is(ModBlocks.MINING_WINCH.get()))
            return new Check(Fault.SHARED, opposite);
        for (int x = 1 - r; x < r; x++) {
            for (int z = 0; z < 2 * r; z++) {
                int bottom = z > 0 ? 0 : x == 0 ? 1 : 3;
                for (int y = bottom; y <= 3; y++) {
                    var pos = at(x, y, z);
                    if (!world.getBlockState(pos).isAir()) return new Check(Fault.CLEAR, pos);
                }
            }
        }
        return new Check(Fault.NONE, origin);
    }

    /** Fit the drive, one upright, one rail run or the shafts. Each piece pays its own cost. */
    public void assemble(ServerPlayer user, InteractionHand hand, MiningWinchBlockEntity winch) {
        var world = user.level();
        var held = user.getItemInHand(hand);
        Block block;
        Fault expected;
        BlockState state;
        if (held.is(ModBlocks.COMPACT_GEARBOX.get().asItem())) {
            block = ModBlocks.COMPACT_GEARBOX.get();
            expected = Fault.GEAR;
            state = block.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        } else if (held.is(ModBlocks.MINE_TRESTLE.get().asItem())) {
            block = ModBlocks.MINE_TRESTLE.get();
            expected = Fault.POST;
            state = block.defaultBlockState();
        } else if (held.is(ModBlocks.MINE_RAIL.get().asItem())) {
            block = ModBlocks.MINE_RAIL.get();
            expected = Fault.TRACK;
            state = block.defaultBlockState().setValue(HORIZONTAL_FACING, front);
        } else if (held.is(ModBlocks.MECHANICAL_SHAFT_BLOCK.get().asItem())) {
            block = ModBlocks.MECHANICAL_SHAFT_BLOCK.get();
            expected = Fault.SHAFT;
            state = block.defaultBlockState().setValue(BlockStateProperties.AXIS, front.getClockWise().getAxis());
        } else return;
        var cost = new ItemStack(block);
        boolean creative = user.isCreative();
        int r = rig.radius();
        for (int i = 0; i < rig.span(); i++) {
            if (!winch.controls(user) || !equals(winch.frame()) || held.isEmpty()
                    || !ItemStack.isSameItemSameComponents(cost, held)) break;
            var next = inspect(world);
            if (next.fault() != expected) break;
            var pos = next.pos();
            if (!world.mayInteract(user, pos) || !user.mayUseItemAt(pos, Direction.UP, cost)
                    || !world.isUnobstructed(state, pos, CollisionContext.empty()) || !state.canSurvive(world, pos)) break;
            var old = BlockSnapshot.create(world.dimension(), world, pos);
            if (!world.setBlock(pos, state, Block.UPDATE_CLIENTS)) break;
            if (EventHooks.onBlockPlace(user, old, Direction.UP) || !winch.controls(user) || !equals(winch.frame())
                    || world.getBlockState(pos) != state || user.getItemInHand(hand) != held || held.isEmpty()
                    || !ItemStack.isSameItemSameComponents(held, cost) || creative != user.isCreative()) {
                old.restore();
                break;
            }
            if (!creative) held.shrink(1);
            world.updateNeighborsAt(pos, block);
            if (i == 0) world.playSound(null, pos, state.getSoundType(world, pos, user).getPlaceSound(),
                    SoundSource.BLOCKS, .75f, .95f);
            // Stop at the end of the current upright or rail, even when repairing a partial frame.
            if (expected == Fault.GEAR || pos.getY() == origin.getY() + 2
                    || pos.equals(at(-r, 3, 2 * r)) || pos.equals(at(r, 3, 2 * r))) break;
        }
    }
}
