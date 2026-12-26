package br.com.quantumindustries.logistics;

import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A block that draws a port only on the sides the player opened. */
public interface PortedMachine {
    Map<Direction, BooleanProperty> PORTS = PipeBlock.PROPERTY_BY_DIRECTION;

    /** A side taken up by the work of the machine never opens, neither for items nor for power. */
    default boolean sealed(BlockState state, Direction side) { return false; }
}
