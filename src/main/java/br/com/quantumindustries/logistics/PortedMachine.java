package br.com.quantumindustries.logistics;

import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A block that draws a port only on the sides the player opened. */
public interface PortedMachine {
    Map<Direction, BooleanProperty> PORTS = PipeBlock.PROPERTY_BY_DIRECTION;

    /** The machine works behind its front, so nothing connects there, neither items nor power. */
    static boolean sealed(BlockState state, Direction side) {
        return state.getBlock() instanceof PortedMachine && side == state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }
}
