package br.com.quantumindustries.fluid;

import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.block.JawCrusherBlock;
import br.com.quantumindustries.block.entity.*;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.ServiceHatch;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Expose the modern 26.1 fluid capability to other mods and vanilla bucket interactions. */
public final class ModFluidCapabilities {
    private ModFluidCapabilities() {}
    private static <T extends net.minecraft.world.level.block.entity.BlockEntity> void registerEnergy(
            RegisterCapabilitiesEvent event, net.minecraft.world.level.block.entity.BlockEntityType<T> type,
            java.util.function.Function<T, net.neoforged.neoforge.transfer.energy.EnergyHandler> handler) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, type, (be, side) ->
                side == null || br.com.quantumindustries.energy.EnergyPorts.connects(be.getBlockState(), side)
                        ? br.com.quantumindustries.logistics.SidedMachinePort.energy(be,side,handler.apply(be)) : null);
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.HATCH_ENTITY.get(), ServiceHatch::fluid);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.HATCH_ENTITY.get(), (be, side) -> be.electric(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.HATCH_ENTITY.get(), (be, side) -> be.items(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.RETURN_STATION_ENTITY.get(), (be, side) -> be.terminal(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.ORIGIN_BEACON_ENTITY.get(), (be, side) -> be.terminal(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.COMPUTER_ENTITY.get(), (be, side) -> be.port(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.COMPUTER_ENTITY.get(), (be, side) -> be.terminal(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.ATOMIC_BANK_ENTITY.get(), (be, side) -> be.port(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.ATOMIC_BANK_ENTITY.get(), (be, side) -> be.terminal(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.TEMPORAL_ANCHOR_ENTITY.get(), (be, side) ->
                side == null || side != be.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                        ? be.energyPort() : null);
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.PLANT_ENTITY.get(), (be, side) -> be.port(side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.PLANT_ENTITY.get(), (be, side) -> be.terminal(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.MINING_WINCH_ENTITY.get(),
                (machine, side) -> machine.port(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.FREIGHT_LIFT_ENTITY.get(),
                (machine, side) -> machine.port(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.WORKSHOP_FEEDER_ENTITY.get(),
                (machine, side) -> machine.port(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.MILLWORK_ENTITY.get(),
                (machine, side) -> machine.port(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.HARVESTER_ENTITY.get(),
                (machine, side) -> machine.port(side));
        registerEnergy(event, ModBlocks.MANUAL_DYNAMO_ENTITY.get(), ManualDynamoBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.THERMOELECTRIC_GENERATOR_ENTITY.get(), ThermoelectricGeneratorBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.COMBUSTION_GENERATOR_ENTITY.get(), CombustionGeneratorBlockEntity::energyPort);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.BIOFUEL_MACHINE_ENTITY.get(),
                (be, side) -> be.generator() && (side == null || br.com.quantumindustries.energy.EnergyPorts.connects(be.getBlockState(), side))
                        ? be.energyPort() : null);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.BIOFUEL_MACHINE_ENTITY.get(),
                BiofuelMachineBlockEntity::fluidPort);
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.BIOFUEL_MACHINE_ENTITY.get(),
                BiofuelMachineBlockEntity::itemPort);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.FILLING_PUMP_ENTITY.get(),
                (pump, side) -> br.com.quantumindustries.energy.EnergyPorts.connects(pump.getBlockState(), side) ? pump.energyPort() : null);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.SUBMERSIBLE_PUMP_ENTITY.get(),
                (pump, side) -> br.com.quantumindustries.energy.EnergyPorts.connects(pump.getBlockState(), side) ? pump.energyPort() : null);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.HYDRO_GENERATOR_ENTITY.get(),
                (generator, side) -> br.com.quantumindustries.energy.EnergyPorts.connects(generator.getBlockState(), side) ? generator.energyPort() : null);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.MACHINE_PART_ENTITY.get(), (part, side) ->
                !br.com.quantumindustries.energy.EnergyPorts.connects(part.getBlockState(), side) ? null
                        : switch (part.machine()) {
                            case br.com.quantumindustries.hydro.HydroGeneratorBlockEntity generator -> generator.energyPort();
                            case br.com.quantumindustries.hydro.FillingPumpBlockEntity pump -> pump.energyPort();
                            case null, default -> null;
                        });
        registerEnergy(event, ModBlocks.THERMAL_GENERATOR_ENTITY.get(), ThermalGeneratorBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.ROTARY_CONVERSION_ENTITY.get(), RotaryConversionBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.PIEZO_SWITCH_ENTITY.get(), PiezoSwitchBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.LOAD_RELAY_ENTITY.get(), LoadRelayBlockEntity::energyPort);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.VOLTAIC_PILE_ENTITY.get(),
                (pile, side) -> side == net.minecraft.core.Direction.DOWN ? pile.energyPort() : null);
        registerEnergy(event, ModBlocks.LEAD_ACID_ACCUMULATOR_ENTITY.get(), LeadAcidAccumulatorBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.GRID_BATTERY_ENTITY.get(), br.com.quantumindustries.block.entity.GridBatteryBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.ELECTROMECHANICAL_PRESS_ENTITY.get(), ElectromechanicalPressBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.WIRE_DRAWING_BENCH_ENTITY.get(), WireDrawingBenchBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.ELECTRIC_ALLOY_SMELTER_ENTITY.get(), ElectricAlloySmelterBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.BELLOWS_EJECTOR_ENTITY.get(), BellowsEjectorBlockEntity::energyPort);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.PERISTALTIC_PUMP_ENTITY.get(),
                (pump, side) -> br.com.quantumindustries.energy.EnergyPorts.connects(pump.getBlockState(), side) ? pump.energyPort() : null);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.PUMP_MOTOR_ENTITY.get(),
                (motor, side) -> br.com.quantumindustries.energy.EnergyPorts.connects(motor.getBlockState(), side) ? motor.energyPort() : null);
        registerEnergy(event, ModBlocks.ELECTRIC_SAWMILL_ENTITY.get(), ElectricSawmillBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.ELECTRIC_FURNACE_ENTITY.get(), ElectricFurnaceBlockEntity::energyPort);
        registerEnergy(event, ModBlocks.DEEP_CORE_MINER_ENTITY.get(), be -> be.electric(null));
        registerEnergy(event, ModBlocks.HYDROPONIC_CHAMBER_ENTITY.get(), be -> be.electric(null));
        registerEnergy(event, ModBlocks.SLAG_REPROCESSOR_ENTITY.get(), be -> be.electric(null));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.DEEP_CORE_MINER_ENTITY.get(), DeepCoreMinerBlockEntity::items);
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.HYDROPONIC_CHAMBER_ENTITY.get(), HydroponicChamberBlockEntity::items);
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.SLAG_REPROCESSOR_ENTITY.get(), SlagReprocessorBlockEntity::items);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.DEEP_CORE_MINER_ENTITY.get(), DeepCoreMinerBlockEntity::fluid);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.HYDROPONIC_CHAMBER_ENTITY.get(), HydroponicChamberBlockEntity::fluid);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.COOLING_TOWER_ENTITY.get(), CoolingTowerBlockEntity::fluid);
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.GRAVITATIONAL_SORTER_ENTITY.get(),
                (be, side) -> be.itemPort());
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, be, side) -> {
            var crusher = JawCrusherBlock.machineAt(level, pos, state);
            return crusher == null ? null : crusher.itemPort(state, side);
        }, ModBlocks.JAW_CRUSHER.get());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.MANUAL_GRAIN_MILL_ENTITY.get(), (be, side) -> be.itemPort());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.WIRE_DRAWING_BENCH_ENTITY.get(), (be, side) -> br.com.quantumindustries.logistics.SidedMachinePort.items(be,side,be.itemPort()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.ELECTROMECHANICAL_PRESS_ENTITY.get(), (be, side) -> br.com.quantumindustries.logistics.SidedMachinePort.items(be,side,be.itemPort()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.BELLOWS_BRAZIER_ENTITY.get(), (be, side) -> be.itemPort());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.ELECTRIC_ALLOY_SMELTER_ENTITY.get(), (be, side) -> br.com.quantumindustries.logistics.SidedMachinePort.items(be,side,be.itemPort()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.MECHANICAL_SAWMILL_ENTITY.get(), (be, side) -> be.itemPort());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.ELECTRIC_SAWMILL_ENTITY.get(), (be, side) -> br.com.quantumindustries.logistics.SidedMachinePort.items(be,side,be.itemPort()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.ELECTRIC_FURNACE_ENTITY.get(), (be, side) -> br.com.quantumindustries.logistics.SidedMachinePort.items(be,side,be.itemPort()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.COMBUSTION_GENERATOR_ENTITY.get(), (be, side) -> br.com.quantumindustries.logistics.SidedMachinePort.items(be,side,be.itemPort()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.THERMAL_GENERATOR_ENTITY.get(), (be, side) -> br.com.quantumindustries.logistics.SidedMachinePort.items(be,side,be.itemPort()));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.SETTLING_VAT_ENTITY.get(), (be, side) -> be.itemPort());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.BELLOWS_ALLOY_KILN_ENTITY.get(), (be, side) -> be.itemPort());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.PERISTALTIC_PUMP_ENTITY.get(),
                PeristalticPumpBlockEntity::fluidInlet);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.FLUID_PIPE_ENTITY.get(),
                (be, side) -> be.sidedTank(side));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.SETTLING_VAT_ENTITY.get(),
                (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.FLUID_TANK_ENTITY.get(),
                (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.STEAM_BOILER_ENTITY.get(),
                (be, side) -> side == be.outlet() ? null : new BoilerWaterInlet(be, side));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.COMBUSTION_GENERATOR_ENTITY.get(),
                (be, side) -> side == null || MachineFaces.open(be, side) ? be.tank() : null);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlocks.THERMAL_GENERATOR_ENTITY.get(),
                (be, side) -> side == net.minecraft.core.Direction.UP && MachineFaces.open(be, side) ? be.tank : null);
    }
}
