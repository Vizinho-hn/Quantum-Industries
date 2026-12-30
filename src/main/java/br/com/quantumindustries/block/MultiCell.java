package br.com.quantumindustries.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** One machine over several blocks of the same kind. One of them holds it and the others take up the room and lend their faces. */
public interface MultiCell {
    int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** The block that holds the machine. */
    BlockPos machinePos(BlockPos pos, BlockState state);
    /** Every block of the machine at this place. Machines of older worlds have a single one. */
    List<BlockPos> cells(BlockPos machine, BlockState state);
    BlockState cell(BlockState state, BlockPos machine, BlockPos pos);

    static boolean fits(BlockPlaceContext context, BlockState state, List<BlockPos> cells) {
        var level = context.getLevel();
        var body = context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.of(context.getPlayer());
        for (var pos : cells)
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos).canBeReplaced(context) || !level.isUnobstructed(state, pos, body)) return false;
        return true;
    }
    static void noRoom(BlockPlaceContext context, String size) {
        if (context.getPlayer() instanceof ServerPlayer player)
            player.sendOverlayMessage(Component.translatable("message.quantumindustries.no_room", size));
    }

    default void build(Level level, BlockPos pos, BlockState state) {
        var machine = machinePos(pos, state);
        set(level, state, machine, cells(machine, state));
    }
    private void set(Level level, BlockState state, BlockPos machine, List<BlockPos> cells) {
        if (cells.size() == 1) return;
        // Every block is in place before the neighbours look at them.
        for (var pos : cells) level.setBlock(pos, cell(state, machine, pos), QUIET);
        for (var pos : cells) {
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, state.getBlock());
        }
    }
    /** Null when the machine has a single block or no front. */
    default BlockState turn(ServerLevel level, BlockPos pos, BlockState state, boolean reverse) {
        if (!state.hasProperty(HORIZONTAL_FACING)) return null;
        var machine = machinePos(pos, state);
        var cells = cells(machine, state);
        if (cells.size() == 1) return null;
        for (var cell : cells) if (!level.hasChunkAt(cell)) return null;
        var old = state.getValue(HORIZONTAL_FACING);
        var turned = state.setValue(HORIZONTAL_FACING, reverse ? old.getCounterClockWise() : old.getClockWise());
        set(level, turned, machine, cells);
        return turned;
    }
    /** One block goes with the others. */
    default boolean broken(BlockPos pos, BlockState state, BlockPos other, BlockState neighbor) {
        var machine = machinePos(pos, state);
        return cells(machine, state).contains(other)
                && !(neighbor.is(state.getBlock()) && machinePos(other, neighbor).equals(machine) && cells(machine, neighbor).contains(pos));
    }
    /** In creative, taking any block away leaves nothing on the floor. */
    default void destroy(Level level, BlockPos pos, BlockState state, Player player) {
        var machine = machinePos(pos, state);
        if (!level.isClientSide() && player.preventsBlockDrops() && !machine.equals(pos) && level.getBlockState(machine).is(state.getBlock()))
            level.setBlock(machine, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
    }
}
