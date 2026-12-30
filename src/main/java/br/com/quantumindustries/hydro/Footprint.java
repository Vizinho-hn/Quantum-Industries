package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.MultiCell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Three by three blocks with the machine in the middle one. The parts count from the north west corner. */
interface Footprint extends MultiCell {
    BooleanProperty FORMED = BooleanProperty.create("formed");
    int MIDDLE = 4;
    IntegerProperty PART = IntegerProperty.create("part", 0, 8);

    @Override default BlockPos machinePos(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        return state.getValue(FORMED) ? pos.offset(1 - part % 3, 0, 1 - part / 3) : pos;
    }
    @Override default List<BlockPos> cells(BlockPos machine, BlockState state) {
        if (!state.getValue(FORMED)) return List.of(machine);
        return around(machine);
    }
    static List<BlockPos> around(BlockPos machine) {
        var all = new ArrayList<BlockPos>(9);
        for (int part = 0; part < 9; part++) all.add(machine.offset(part % 3 - 1, 0, part / 3 - 1));
        return all;
    }
    @Override default BlockState cell(BlockState state, BlockPos machine, BlockPos pos) {
        return state.setValue(FORMED, true).setValue(PART, pos.getX() - machine.getX() + 1 + 3 * (pos.getZ() - machine.getZ() + 1));
    }
    static boolean machine(BlockState state) { return !state.getValue(FORMED) || state.getValue(PART) == MIDDLE; }
    /** Whether this block is the middle one of a side, seen from outside. */
    static boolean edge(BlockState state, Direction side) {
        return side != null && side.getAxis().isHorizontal()
                && state.getValue(PART) == MIDDLE + side.getStepX() + 3 * side.getStepZ();
    }
}
