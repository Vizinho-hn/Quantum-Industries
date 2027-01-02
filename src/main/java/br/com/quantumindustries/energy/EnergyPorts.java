package br.com.quantumindustries.energy;

import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.block.ManualDynamoBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Electrical faces in world coordinates, shared by rendering and server transfer. */
public final class EnergyPorts {
    private EnergyPorts() {}

    public static boolean connects(BlockState state, Direction face) {
        if (state.getBlock() instanceof br.com.quantumindustries.facility.HatchBlock hatch)
            return hatch.type().power() && (face == null || face == state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        if (state.getBlock() instanceof br.com.quantumindustries.block.VoltaicPileBlock) {
            return face == Direction.DOWN;
        }
        if (state.getBlock() instanceof br.com.quantumindustries.production.PlantBlock
                || state.is(br.com.quantumindustries.core.ModBlocks.RETURN_STATION.get())
                || state.is(br.com.quantumindustries.core.ModBlocks.ORIGIN_BEACON.get())
                || state.is(br.com.quantumindustries.core.ModBlocks.QUANTUM_COMPUTER.get())
                || state.is(br.com.quantumindustries.core.ModBlocks.ATOMIC_BANK.get()))
            return face == null || face == state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
        if (state.getBlock() instanceof BiofuelMachineBlock)
            return BiofuelMachineBlock.port(state, face) == BiofuelMachineBlock.Port.POWER_OUT;
        if (state.getBlock() instanceof br.com.quantumindustries.hydro.HydroGeneratorBlock)
            return br.com.quantumindustries.hydro.HydroGeneratorBlock.terminal(state, face);
        if (state.getBlock() instanceof br.com.quantumindustries.hydro.HydroTurbineBlock) return false;
        if (state.getBlock() instanceof br.com.quantumindustries.block.GridBatteryBlock
                || state.is(br.com.quantumindustries.core.ModBlocks.TEMPORAL_ANCHOR.get())) return face != state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (state.getBlock() instanceof br.com.quantumindustries.hydro.FillingPumpBlock)
            return br.com.quantumindustries.hydro.FillingPumpBlock.terminal(state, face);
        if (state.getBlock() instanceof br.com.quantumindustries.block.SubmersiblePumpBlock) return face != Direction.UP;
        if (state.getBlock() instanceof br.com.quantumindustries.block.PeristalticPumpBlock)
            return state.getValue(br.com.quantumindustries.block.PeristalticPumpBlock.MOTOR)
                    ? face != state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite()
                    : !state.getValue(br.com.quantumindustries.block.PeristalticPumpBlock.FORMED);
        if (state.getBlock() instanceof ManualDynamoBlock) {
            return face == state.getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise();
        }
        if (state.getBlock() instanceof br.com.quantumindustries.block.IndustrialConversionBlock conversion) {
            return switch (conversion.kind()) {
                case GENERATOR, MOTOR -> face == state.getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise();
                case THERMOELECTRIC -> face == state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                default -> false;
            };
        }
        return true;
    }
}
