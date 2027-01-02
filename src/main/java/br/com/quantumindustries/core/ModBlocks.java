package br.com.quantumindustries.core;

import br.com.quantumindustries.production.FreightLiftBlock;
import br.com.quantumindustries.production.FreightLiftBlockEntity;
import br.com.quantumindustries.production.MiningFrame;
import br.com.quantumindustries.production.MiningWinchBlock;
import br.com.quantumindustries.production.MiningWinchBlockEntity;
import br.com.quantumindustries.production.LiftGuideBlock;
import br.com.quantumindustries.production.WorkshopFeederBlock;
import br.com.quantumindustries.production.WorkshopFeederBlockEntity;
import br.com.quantumindustries.block.ElectromechanicalPressBlock;
import br.com.quantumindustries.block.VoltaicPileBlock;
import br.com.quantumindustries.block.CreativeEnergySourceBlock;
import br.com.quantumindustries.block.ThermalGeneratorBlock;
import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
import br.com.quantumindustries.block.LeadAcidAccumulatorBlock;
import br.com.quantumindustries.block.ResearchTableBlock;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.block.entity.VoltaicPileBlockEntity;
import br.com.quantumindustries.block.entity.CreativeEnergySourceBlockEntity;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.block.entity.ResearchTableBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;

import br.com.quantumindustries.production.HarvesterBlock;
import br.com.quantumindustries.production.HarvesterBlockEntity;
import br.com.quantumindustries.production.MillworkBlock;
import br.com.quantumindustries.production.MillworkBlockEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import br.com.quantumindustries.production.PlantBlock;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.matter.BankBlock;
import br.com.quantumindustries.matter.BankArm;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.ComputerBlock;
import br.com.quantumindustries.orders.StorageRack;
import br.com.quantumindustries.orders.StorageRackBlock;
import br.com.quantumindustries.orders.DataBusBlock;
import br.com.quantumindustries.origin.ObservatoryBlock;
import br.com.quantumindustries.origin.OriginBeacon;
import br.com.quantumindustries.origin.ResonancePylon;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import br.com.quantumindustries.relay.ReturnStation;
import br.com.quantumindustries.relay.ReturnStationBlock;
import br.com.quantumindustries.relay.AntennaBlock;
import br.com.quantumindustries.relay.ReturnAntenna;
import br.com.quantumindustries.facility.ConstructionDock;
import br.com.quantumindustries.facility.ConstructionDockBlock;
import br.com.quantumindustries.facility.ModuleBlock;
import br.com.quantumindustries.facility.HatchBlock;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.facility.ConsoleBlock;
import br.com.quantumindustries.facility.Facility;
import java.util.Set;

public class ModBlocks {
    /** Water washes away every block that is not solid, and the game does not count thin ones such as tubes and cables. */
    public static final DeferredRegister.Blocks BLOCKS = new DeferredRegister.Blocks("quantumindustries") {
        @Override public <B extends Block> DeferredBlock<B> registerBlock(String name,
                java.util.function.Function<BlockBehaviour.Properties, ? extends B> block,
                java.util.function.Supplier<BlockBehaviour.Properties> properties) {
            return super.registerBlock(name, block, () -> properties.get().forceSolidOn());
        }
    };
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE, "quantumindustries");
    public static final DeferredBlock<MillworkBlock> STONE_MILL = BLOCKS.registerBlock("stone_mill",
            MillworkBlock::new, p -> p.strength(3).noOcclusion().sound(SoundType.STONE));
    public static final DeferredBlock<MillworkBlock> SCREW_PRESS = BLOCKS.registerBlock("screw_press",
            MillworkBlock::new, p -> p.strength(2.5f).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MillworkBlockEntity>> MILLWORK_ENTITY =
            BLOCK_ENTITIES.register("millwork", () -> new BlockEntityType<>(MillworkBlockEntity::new,
                    Set.of(STONE_MILL.get(), SCREW_PRESS.get()), false));
    public static final DeferredBlock<MiningWinchBlock> MINING_WINCH = BLOCKS.registerBlock("mining_winch",
            MiningWinchBlock::new, p -> p.strength(3).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredBlock<MiningFrame.Trestle> MINE_TRESTLE = BLOCKS.registerBlock("mine_trestle",
            MiningFrame.Trestle::new, p -> p.strength(2).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredBlock<MiningFrame.Rail> MINE_RAIL = BLOCKS.registerBlock("mine_rail",
            MiningFrame.Rail::new, p -> p.strength(2.5f).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MiningWinchBlockEntity>> MINING_WINCH_ENTITY =
            BLOCK_ENTITIES.register("mining_winch", () -> new BlockEntityType<>(MiningWinchBlockEntity::new,
                    Set.of(MINING_WINCH.get()), false));
    public static final DeferredBlock<FreightLiftBlock> FREIGHT_LIFT = BLOCKS.registerBlock("freight_lift",
            FreightLiftBlock::new, p -> p.strength(3).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredBlock<LiftGuideBlock> LIFT_GUIDE = BLOCKS.registerBlock("lift_guide",
            LiftGuideBlock::new, p -> p.strength(2).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FreightLiftBlockEntity>> FREIGHT_LIFT_ENTITY =
            BLOCK_ENTITIES.register("freight_lift", () -> new BlockEntityType<>(FreightLiftBlockEntity::new,
                    Set.of(FREIGHT_LIFT.get()), false));
    public static final DeferredBlock<WorkshopFeederBlock> SORTING_TURNTABLE = BLOCKS.registerBlock("sorting_turntable",
            WorkshopFeederBlock::new, p -> p.strength(2.5f).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredBlock<WorkshopFeederBlock> BATCH_SCALE = BLOCKS.registerBlock("batch_scale",
            WorkshopFeederBlock::new, p -> p.strength(2.5f).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkshopFeederBlockEntity>> WORKSHOP_FEEDER_ENTITY =
            BLOCK_ENTITIES.register("workshop_feeder", () -> new BlockEntityType<>(WorkshopFeederBlockEntity::new,
                    Set.of(SORTING_TURNTABLE.get(), BATCH_SCALE.get()), false));
    public static final DeferredBlock<HarvesterBlock> MECHANICAL_HARVESTER = BLOCKS.registerBlock("mechanical_harvester",
            HarvesterBlock::new, p -> p.strength(2.5f).noOcclusion().sound(SoundType.WOOD));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HarvesterBlockEntity>> HARVESTER_ENTITY =
            BLOCK_ENTITIES.register("mechanical_harvester", () -> new BlockEntityType<>(HarvesterBlockEntity::new,
                    Set.of(MECHANICAL_HARVESTER.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.hydro.WaterIntakeBlock> WATER_INTAKE = BLOCKS.registerBlock("water_intake",
            br.com.quantumindustries.hydro.WaterIntakeBlock::new, p -> p.strength(3f).noOcclusion().sound(SoundType.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.hydro.WaterIntakeBlockEntity>> WATER_INTAKE_ENTITY =
            BLOCK_ENTITIES.register("water_intake", () -> new BlockEntityType<>(br.com.quantumindustries.hydro.WaterIntakeBlockEntity::new,
                    Set.of(WATER_INTAKE.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.hydro.PenstockBlock> PENSTOCK = BLOCKS.registerBlock("penstock",
            br.com.quantumindustries.hydro.PenstockBlock::new, p -> p.strength(2f).noOcclusion().sound(SoundType.METAL));
    public static final DeferredBlock<br.com.quantumindustries.hydro.FillingPumpBlock> FILLING_PUMP = BLOCKS.registerBlock("filling_pump",
            br.com.quantumindustries.hydro.FillingPumpBlock::new, p -> p.strength(3.5f).noOcclusion().sound(SoundType.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.hydro.FillingPumpBlockEntity>> FILLING_PUMP_ENTITY =
            BLOCK_ENTITIES.register("filling_pump", () -> new BlockEntityType<>(br.com.quantumindustries.hydro.FillingPumpBlockEntity::new,
                    Set.of(FILLING_PUMP.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.hydro.HydroTurbineBlock> HYDRO_TURBINE = BLOCKS.registerBlock("hydro_turbine",
            br.com.quantumindustries.hydro.HydroTurbineBlock::new, p -> p.strength(3.5f).noOcclusion().sound(SoundType.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.hydro.HydroTurbineBlockEntity>> HYDRO_TURBINE_ENTITY =
            BLOCK_ENTITIES.register("hydro_turbine", () -> new BlockEntityType<>(br.com.quantumindustries.hydro.HydroTurbineBlockEntity::new,
                    Set.of(HYDRO_TURBINE.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.hydro.HydroGeneratorBlock> HYDRO_GENERATOR = BLOCKS.registerBlock("hydro_generator",
            br.com.quantumindustries.hydro.HydroGeneratorBlock::new, p -> p.strength(3.5f).noOcclusion().sound(SoundType.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.hydro.HydroGeneratorBlockEntity>> HYDRO_GENERATOR_ENTITY =
            BLOCK_ENTITIES.register("hydro_generator", () -> new BlockEntityType<>(br.com.quantumindustries.hydro.HydroGeneratorBlockEntity::new,
                    Set.of(HYDRO_GENERATOR.get()), false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.MachinePartBlockEntity>> MACHINE_PART_ENTITY =
            BLOCK_ENTITIES.register("machine_part", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.MachinePartBlockEntity::new,
                    Set.of(HYDRO_TURBINE.get(), HYDRO_GENERATOR.get(), FILLING_PUMP.get()), false));

    private static DeferredBlock<PlantBlock> plant(String name) {
        return BLOCKS.registerBlock(name, PlantBlock::new, p -> p.strength(3.5f).sound(SoundType.METAL).noOcclusion());
    }
    public static final DeferredBlock<PlantBlock> PRECISION_LATHE = plant("precision_lathe");
    public static final DeferredBlock<PlantBlock> ATMOSPHERIC_COLLECTOR = plant("atmospheric_collector");
    public static final DeferredBlock<PlantBlock> AIR_COMPRESSOR = plant("air_compressor");
    public static final DeferredBlock<PlantBlock> HEAT_EXCHANGER = plant("heat_exchanger");
    public static final DeferredBlock<PlantBlock> CRYOGENIC_COLUMN = plant("cryogenic_column");
    public static final DeferredBlock<PlantBlock> INDUCTION_CRUCIBLE = plant("induction_crucible");
    public static final DeferredBlock<PlantBlock> CIRCUIT_ENGRAVER = plant("circuit_engraver");
    public static final DeferredBlock<PlantBlock> MATERIAL_ANALYZER = plant("material_analyzer");
    public static final DeferredBlock<PlantBlock> ELECTROLYTIC_CELL = plant("electrolytic_cell");
    public static final DeferredBlock<Block> REFLUX_HEAD = BLOCKS.registerSimpleBlock("reflux_head",
            p -> p.strength(3f).noOcclusion().sound(SoundType.COPPER));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlantBlockEntity>> PLANT_ENTITY =
            BLOCK_ENTITIES.register("plant", () -> new BlockEntityType<>(PlantBlockEntity::new,
                    Set.of(PRECISION_LATHE.get(),
                            ATMOSPHERIC_COLLECTOR.get(),
                            AIR_COMPRESSOR.get(),
                            HEAT_EXCHANGER.get(),
                            CRYOGENIC_COLUMN.get(),
                            ELECTROLYTIC_CELL.get(),
                            MATERIAL_ANALYZER.get(), INDUCTION_CRUCIBLE.get(), CIRCUIT_ENGRAVER.get()), false));

    private static DeferredBlock<BankBlock> bankModule(String name) {
        return BLOCKS.registerBlock(name, BankBlock::new, p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    }
    public static final DeferredBlock<BankBlock> ATOMIC_BANK = bankModule("atomic_bank");
    public static final DeferredBlock<BankBlock> MATTER_DECOMPOSER = bankModule("matter_decomposer");
    public static final DeferredBlock<BankBlock> MATTER_ASSEMBLER = bankModule("matter_assembler");
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AtomicBank>> ATOMIC_BANK_ENTITY =
            BLOCK_ENTITIES.register("atomic_bank", () -> new BlockEntityType<>(AtomicBank::new,
                    Set.of(ATOMIC_BANK.get()), false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BankArm>> BANK_ARM_ENTITY =
            BLOCK_ENTITIES.register("bank_arm", () -> new BlockEntityType<>(BankArm::new,
                    Set.of(MATTER_DECOMPOSER.get(), MATTER_ASSEMBLER.get()), false));
    public static final DeferredBlock<StorageRackBlock> STORAGE_RACK =
            BLOCKS.registerBlock("storage_rack", StorageRackBlock::new, p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StorageRack>> STORAGE_RACK_ENTITY =
            BLOCK_ENTITIES.register("storage_rack", () -> new BlockEntityType<>(StorageRack::new, Set.of(STORAGE_RACK.get()), false));
    public static final DeferredBlock<ComputerBlock> QUANTUM_COMPUTER =
            BLOCKS.registerBlock("quantum_computer", ComputerBlock::new, p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<DataBusBlock> DATA_BUS =
            BLOCKS.registerBlock("data_bus", DataBusBlock::new, p -> p.strength(1.25f).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuantumComputer>> COMPUTER_ENTITY =
            BLOCK_ENTITIES.register("quantum_computer", () -> new BlockEntityType<>(QuantumComputer::new,
                    Set.of(QUANTUM_COMPUTER.get()), false));
    public static final DeferredBlock<ObservatoryBlock> ORIGIN_BEACON =
            BLOCKS.registerBlock("origin_beacon", p -> new ObservatoryBlock(p, true),
                    p -> p.strength(4f).sound(SoundType.COPPER).noOcclusion()
                            .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 14 : 3));
    public static final DeferredBlock<ObservatoryBlock> RESONANCE_PYLON =
            BLOCKS.registerBlock("resonance_pylon", p -> new ObservatoryBlock(p, false),
                    p -> p.strength(3f).sound(SoundType.COPPER).noOcclusion()
                            .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 10 : 0));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OriginBeacon>> ORIGIN_BEACON_ENTITY =
            BLOCK_ENTITIES.register("origin_beacon", () -> new BlockEntityType<>(OriginBeacon::new,
                    Set.of(ORIGIN_BEACON.get()), false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResonancePylon>> RESONANCE_PYLON_ENTITY =
            BLOCK_ENTITIES.register("resonance_pylon", () -> new BlockEntityType<>(ResonancePylon::new,
                    Set.of(RESONANCE_PYLON.get()), false));
    public static final DeferredBlock<ReturnStationBlock> RETURN_STATION =
            BLOCKS.registerBlock("return_station", ReturnStationBlock::new, p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<AntennaBlock> RETURN_ANTENNA =
            BLOCKS.registerBlock("return_antenna", AntennaBlock::new, p -> p.strength(2f).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReturnStation>> RETURN_STATION_ENTITY =
            BLOCK_ENTITIES.register("return_station", () -> new BlockEntityType<>(ReturnStation::new,
                    Set.of(RETURN_STATION.get()), false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReturnAntenna>> RETURN_ANTENNA_ENTITY =
            BLOCK_ENTITIES.register("return_antenna", () -> new BlockEntityType<>(ReturnAntenna::new,
                    Set.of(RETURN_ANTENNA.get()), false));
    public static final DeferredBlock<HatchBlock> STOCK_READER =
            BLOCKS.registerBlock("stock_reader", props -> new HatchBlock(props, HatchBlock.Type.STOCK_READER),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> GANTRY_RAIL =
            BLOCKS.registerBlock("gantry_rail", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> GANTRY_TROLLEY =
            BLOCKS.registerBlock("gantry_trolley", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> DISPATCH_YARD =
            BLOCKS.registerBlock("dispatch_yard", props -> new ConsoleBlock(props, ConsoleBlock.Type.DISPATCH_YARD),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> DISPATCH_TRACK =
            BLOCKS.registerBlock("dispatch_track", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> KILN_CASING =
            BLOCKS.registerBlock("kiln_casing", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> CONTAINMENT_BAND =
            BLOCKS.registerBlock("containment_band", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PULSE_WINDOW =
            BLOCKS.registerBlock("pulse_window", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> CONVERTER_CORE =
            BLOCKS.registerBlock("converter_core", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 10).noOcclusion());
    public static final DeferredBlock<HatchBlock> WATER_INLET =
            BLOCKS.registerBlock("water_inlet", props -> new HatchBlock(props, HatchBlock.Type.WATER_INLET),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<HatchBlock> FE_OUTLET =
            BLOCKS.registerBlock("fe_outlet", props -> new HatchBlock(props, HatchBlock.Type.FE_OUTLET),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> CORE_REACTOR =
            BLOCKS.registerBlock("core_reactor", props -> new ConsoleBlock(props, ConsoleBlock.Type.CORE_REACTOR),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> RESONANT_STRUT =
            BLOCKS.registerBlock("resonant_strut", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PRISM_HEAD =
            BLOCKS.registerBlock("prism_head", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 11).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> CRYSTAL_REACTOR =
            BLOCKS.registerBlock("crystal_reactor", props -> new ConsoleBlock(props, ConsoleBlock.Type.CRYSTAL_REACTOR),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> GEOTHERMAL_PLANT =
            BLOCKS.registerBlock("geothermal_plant", props -> new ConsoleBlock(props, ConsoleBlock.Type.GEOTHERMAL_PLANT),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> SORPTION_BED =
            BLOCKS.registerBlock("sorption_bed", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> FRACTION_HEAD =
            BLOCKS.registerBlock("fraction_head", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> SORPTION_COLUMN =
            BLOCKS.registerBlock("sorption_column", props -> new ConsoleBlock(props, ConsoleBlock.Type.SORPTION_COLUMN),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PULSE_GUIDE =
            BLOCKS.registerBlock("pulse_guide", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> BEND_MAGNET =
            BLOCKS.registerBlock("bend_magnet", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> RF_CAVITY =
            BLOCKS.registerBlock("rf_cavity", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PULSE_CHAMBER =
            BLOCKS.registerBlock("pulse_chamber", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> BEAM_MONITOR =
            BLOCKS.registerBlock("beam_monitor", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> SYNCHROTRON =
            BLOCKS.registerBlock("synchrotron", props -> new ConsoleBlock(props, ConsoleBlock.Type.SYNCHROTRON),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> VACUUM_CELL =
            BLOCKS.registerBlock("vacuum_cell", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> TRAP_SOLENOID =
            BLOCKS.registerBlock("trap_solenoid", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> TRAP_ELECTRODE =
            BLOCKS.registerBlock("trap_electrode", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PAIR_TARGET =
            BLOCKS.registerBlock("pair_target", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> GAMMA_DETECTOR =
            BLOCKS.registerBlock("gamma_detector", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> POSITRON_TRAP =
            BLOCKS.registerBlock("positron_trap", props -> new ConsoleBlock(props, ConsoleBlock.Type.POSITRON_TRAP),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> GRADUATED_LINER =
            BLOCKS.registerBlock("graduated_liner", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> STEAM_DRUM =
            BLOCKS.registerBlock("steam_drum", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> STEAM_RETURN =
            BLOCKS.registerBlock("steam_return", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> FISSION_PLANT =
            BLOCKS.registerBlock("fission_plant", props -> new ConsoleBlock(props, ConsoleBlock.Type.FISSION_PLANT),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> TURBINE_STAGE =
            BLOCKS.registerBlock("turbine_stage", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<HatchBlock> DRY_CASK =
            BLOCKS.registerBlock("dry_cask", props -> new HatchBlock(props, HatchBlock.Type.DRY_CASK),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> FUEL_CHANNEL =
            BLOCKS.registerBlock("fuel_channel", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> ORBITAL_TRUSS =
            BLOCKS.registerBlock("orbital_truss", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 8).noOcclusion());
    public static final DeferredBlock<ModuleBlock> LIGHT_BUS =
            BLOCKS.registerBlock("light_bus", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 11).noOcclusion());
    public static final DeferredBlock<ModuleBlock> HEAT_LOOP =
            BLOCKS.registerBlock("heat_loop", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 8).noOcclusion());
    public static final DeferredBlock<ModuleBlock> ORBITAL_RADIATOR =
            BLOCKS.registerBlock("orbital_radiator", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 10).noOcclusion());
    public static final DeferredBlock<ModuleBlock> ORBITAL_PROCESSOR =
            BLOCKS.registerBlock("orbital_processor", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 11).noOcclusion());
    public static final DeferredBlock<ModuleBlock> COLLECTOR_WING =
            BLOCKS.registerBlock("collector_wing", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 12).noOcclusion());
    public static final DeferredBlock<ModuleBlock> COORDINATOR_CORE =
            BLOCKS.registerBlock("coordinator_core", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 13).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> MATRIOSHKA_BRAIN =
            BLOCKS.registerBlock("matrioshka_brain", props -> new ConsoleBlock(props, ConsoleBlock.Type.MATRIOSHKA_BRAIN),
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 6).noOcclusion());
    public static final DeferredBlock<HatchBlock> ORBITAL_RECEIVER =
            BLOCKS.registerBlock("orbital_receiver", props -> new HatchBlock(props, HatchBlock.Type.ORBITAL_RECEIVER),
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 11).noOcclusion());
    public static final DeferredBlock<HatchBlock> COOLANT_RETURN =
            BLOCKS.registerBlock("coolant_return", props -> new HatchBlock(props, HatchBlock.Type.COOLANT_RETURN),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> RADIATOR_VANE =
            BLOCKS.registerBlock("radiator_vane", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).lightLevel(state -> 9).noOcclusion());
    public static final DeferredBlock<ModuleBlock> RETURN_PAD =
            BLOCKS.registerBlock("return_pad", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PHASE_COIL =
            BLOCKS.registerBlock("phase_coil", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> ECHO_EMITTER =
            BLOCKS.registerBlock("echo_emitter", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> RECONSTRUCTION_CHAMBER =
            BLOCKS.registerBlock("reconstruction_chamber", props -> new ConsoleBlock(props, ConsoleBlock.Type.RECONSTRUCTION_CHAMBER),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> INDEXING_BED =
            BLOCKS.registerBlock("indexing_bed", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> BONDING_HEAD =
            BLOCKS.registerBlock("bonding_head", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> ACOUSTIC_PROBE =
            BLOCKS.registerBlock("acoustic_probe", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> PRECISION_LINE =
            BLOCKS.registerBlock("precision_line", props -> new ConsoleBlock(props, ConsoleBlock.Type.PRECISION_LINE),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> MASS_STAGE =
            BLOCKS.registerBlock("mass_stage", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> WIND_COLLECTOR =
            BLOCKS.registerBlock("wind_collector", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> ISOTOPE_CASCADE =
            BLOCKS.registerBlock("isotope_cascade", props -> new ConsoleBlock(props, ConsoleBlock.Type.ISOTOPE_CASCADE),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> TOROIDAL_COIL =
            BLOCKS.registerBlock("toroidal_coil", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PLASMA_WALL =
            BLOCKS.registerBlock("plasma_wall", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> TOKAMAK_SOLENOID =
            BLOCKS.registerBlock("tokamak_solenoid", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> PARTICLE_CONVERTER =
            BLOCKS.registerBlock("particle_converter", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> FUSION_PLANT =
            BLOCKS.registerBlock("fusion_plant", props -> new ConsoleBlock(props, ConsoleBlock.Type.FUSION_PLANT),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> INVAR_FRAME =
            BLOCKS.registerBlock("invar_frame", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> CHAMBER_GLASS =
            BLOCKS.registerBlock("chamber_glass", net.minecraft.world.level.block.TransparentBlock::new,
                    p -> p.strength(1.5f).sound(SoundType.GLASS).noOcclusion().isViewBlocking((s, l, q) -> false)
                            .isSuffocating((s, l, q) -> false).isRedstoneConductor((s, l, q) -> false));
    public static final DeferredBlock<ModuleBlock> MEMORY_RACK =
            BLOCKS.registerBlock("memory_rack", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> COOLING_FIN =
            BLOCKS.registerBlock("cooling_fin", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.facility.CryoWallBlock> CRYO_WALL =
            BLOCKS.registerBlock("cryo_wall", br.com.quantumindustries.facility.CryoWallBlock::new, p -> p.strength(5f).sound(SoundType.METAL));
    public static final DeferredBlock<br.com.quantumindustries.facility.CryoGlassBlock> CRYO_GLASS =
            BLOCKS.registerBlock("cryo_glass", br.com.quantumindustries.facility.CryoGlassBlock::new,
                    p -> p.strength(3.5f).sound(SoundType.GLASS).noOcclusion()
                            .isValidSpawn((state, level, pos, type) -> false)
                            .isSuffocating((state, level, pos) -> false)
                            .isViewBlocking((state, level, pos) -> false));
    public static final DeferredBlock<br.com.quantumindustries.facility.CryoDoorBlock> CRYO_DOOR =
            BLOCKS.registerBlock("cryo_door", br.com.quantumindustries.facility.CryoDoorBlock::new,
                    p -> p.strength(5f).sound(SoundType.METAL).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    public static final DeferredBlock<br.com.quantumindustries.facility.CryoHeatExchangerBlock> CRYO_HEAT_EXCHANGER =
            BLOCKS.registerBlock("cryo_heat_exchanger", br.com.quantumindustries.facility.CryoHeatExchangerBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> DATA_SOCKET =
            BLOCKS.registerBlock("data_socket", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ModuleBlock> OPTICAL_CRADLE =
            BLOCKS.registerBlock("optical_cradle", ModuleBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<HatchBlock> FE_INLET =
            BLOCKS.registerBlock("fe_inlet", props -> new HatchBlock(props, HatchBlock.Type.FE_INLET),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<HatchBlock> CRYOGENIC_INLET =
            BLOCKS.registerBlock("cryogenic_inlet", props -> new HatchBlock(props, HatchBlock.Type.CRYOGENIC_INLET),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<HatchBlock> MATERIAL_INLET =
            BLOCKS.registerBlock("material_inlet", props -> new HatchBlock(props, HatchBlock.Type.MATERIAL_INLET),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<HatchBlock> MATERIAL_OUTLET =
            BLOCKS.registerBlock("material_outlet", props -> new HatchBlock(props, HatchBlock.Type.MATERIAL_OUTLET),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConstructionDockBlock> CONSTRUCTION_DOCK =
            BLOCKS.registerBlock("construction_dock", ConstructionDockBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConstructionDock>> CONSTRUCTION_DOCK_ENTITY =
            BLOCK_ENTITIES.register("construction_dock", () -> new BlockEntityType<>(ConstructionDock::new,
                    Set.of(CONSTRUCTION_DOCK.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.facility.stellar.TemporalAnchorBlock> TEMPORAL_ANCHOR =
            BLOCKS.registerBlock("temporal_anchor", br.com.quantumindustries.facility.stellar.TemporalAnchorBlock::new,
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<br.com.quantumindustries.facility.stellar.TemporalAnchorEntity>> TEMPORAL_ANCHOR_ENTITY =
            BLOCK_ENTITIES.register("temporal_anchor", () -> new BlockEntityType<>(
                    br.com.quantumindustries.facility.stellar.TemporalAnchorEntity::new, Set.of(TEMPORAL_ANCHOR.get()), false));
    public static final DeferredBlock<ConsoleBlock> CALIBRATION_CHAMBER =
            BLOCKS.registerBlock("calibration_chamber", props -> new ConsoleBlock(props, ConsoleBlock.Type.CALIBRATION_CHAMBER),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<ConsoleBlock> CABINET_CONSOLE =
            BLOCKS.registerBlock("cabinet_console", props -> new ConsoleBlock(props, ConsoleBlock.Type.CABINET_CONSOLE),
                    p -> p.strength(4f).sound(SoundType.METAL).noOcclusion());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ServiceHatch>> HATCH_ENTITY =
            BLOCK_ENTITIES.register("service_hatch", () -> new BlockEntityType<>(ServiceHatch::new,
                    Set.of(FE_INLET.get(),
                            ORBITAL_RECEIVER.get(), COOLANT_RETURN.get(),
                            DRY_CASK.get(),
                            WATER_INLET.get(), FE_OUTLET.get(),
                            STOCK_READER.get(), CRYOGENIC_INLET.get(), MATERIAL_INLET.get(), MATERIAL_OUTLET.get()), false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.facility.CryoHeatExchanger>>
            CRYO_HEAT_EXCHANGER_ENTITY = BLOCK_ENTITIES.register("cryo_heat_exchanger", () -> new BlockEntityType<>(
                    br.com.quantumindustries.facility.CryoHeatExchanger::new, Set.of(CRYO_HEAT_EXCHANGER.get()), false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Facility>> FACILITY_ENTITY =
            BLOCK_ENTITIES.register("facility", () -> new BlockEntityType<>(Facility::create,
                    Set.of(CALIBRATION_CHAMBER.get(),
                            FUSION_PLANT.get(),
                            ISOTOPE_CASCADE.get(),
                            PRECISION_LINE.get(),
                            RECONSTRUCTION_CHAMBER.get(),
                            MATRIOSHKA_BRAIN.get(),
                            FISSION_PLANT.get(),
                            POSITRON_TRAP.get(),
                            SYNCHROTRON.get(),
                            SORPTION_COLUMN.get(),
                            CRYSTAL_REACTOR.get(),
                            GEOTHERMAL_PLANT.get(),
                            CORE_REACTOR.get(),
                            DISPATCH_YARD.get(), CABINET_CONSOLE.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.ElectricalNetworkAnalyzerBlock> ELECTRICAL_NETWORK_ANALYZER =
            BLOCKS.registerBlock("electrical_network_analyzer",br.com.quantumindustries.block.ElectricalNetworkAnalyzerBlock::new,props->props.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>,BlockEntityType<br.com.quantumindustries.block.entity.ElectricalNetworkAnalyzerBlockEntity>> ELECTRICAL_NETWORK_ANALYZER_ENTITY =
            BLOCK_ENTITIES.register("electrical_network_analyzer",()->new BlockEntityType<>(br.com.quantumindustries.block.entity.ElectricalNetworkAnalyzerBlockEntity::new,Set.of(ELECTRICAL_NETWORK_ANALYZER.get()),false));
    public static final DeferredBlock<br.com.quantumindustries.block.WindTurbineBlock> WIND_TURBINE =
            BLOCKS.registerBlock("wind_turbine", br.com.quantumindustries.block.WindTurbineBlock::new,
                    props -> props.strength(3).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.WindTurbineBlockEntity>> WIND_TURBINE_ENTITY =
            BLOCK_ENTITIES.register("wind_turbine", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.WindTurbineBlockEntity::new, Set.of(WIND_TURBINE.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.SolarPanelBlock> SOLAR_PANEL =
            BLOCKS.registerBlock("solar_panel", br.com.quantumindustries.block.SolarPanelBlock::new,
                    props -> props.strength(2.5f).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.SolarPanelBlockEntity>> SOLAR_PANEL_ENTITY =
            BLOCK_ENTITIES.register("solar_panel", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.SolarPanelBlockEntity::new, Set.of(SOLAR_PANEL.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.AdvancedSolarPanelBlock> ADVANCED_SOLAR_PANEL =
            BLOCKS.registerBlock("advanced_solar_panel", br.com.quantumindustries.block.AdvancedSolarPanelBlock::new,
                    props -> props.strength(3.0f).sound(SoundType.METAL).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.AdvancedSolarPanelBlockEntity>> ADVANCED_SOLAR_PANEL_ENTITY =
            BLOCK_ENTITIES.register("advanced_solar_panel", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.AdvancedSolarPanelBlockEntity::new, Set.of(ADVANCED_SOLAR_PANEL.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.RadioTowerBlock> RADIO_TOWER =
            BLOCKS.registerBlock("radio_tower",br.com.quantumindustries.block.RadioTowerBlock::new,props->props.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>,BlockEntityType<br.com.quantumindustries.block.entity.RadioTowerBlockEntity>> RADIO_TOWER_ENTITY =
            BLOCK_ENTITIES.register("radio_tower",()->new BlockEntityType<>(br.com.quantumindustries.block.entity.RadioTowerBlockEntity::new,Set.of(RADIO_TOWER.get()),false));
    public static final DeferredBlock<br.com.quantumindustries.block.IndustrialConversionBlock> ELECTROMAGNETIC_GENERATOR =
            BLOCKS.registerBlock("electromagnetic_generator", props -> new br.com.quantumindustries.block.IndustrialConversionBlock(props, br.com.quantumindustries.block.IndustrialConversionBlock.Kind.GENERATOR), props -> props.strength(3.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.IndustrialConversionBlock> ELECTRIC_MOTOR =
            BLOCKS.registerBlock("electric_motor", props -> new br.com.quantumindustries.block.IndustrialConversionBlock(props, br.com.quantumindustries.block.IndustrialConversionBlock.Kind.MOTOR), props -> props.strength(3.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.GasTransporterBlock> GAS_TRANSPORTER =
            BLOCKS.registerBlock("gas_pipe", br.com.quantumindustries.block.GasTransporterBlock::new,
                    properties -> properties.strength(1.6F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.GasTransporterBlockEntity>> GAS_TRANSPORTER_ENTITY =
            BLOCK_ENTITIES.register("gas_pipe", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.GasTransporterBlockEntity::new, Set.of(GAS_TRANSPORTER.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.PressurizedGasTankBlock> PRESSURIZED_GAS_TANK =
            BLOCKS.registerBlock("pressurized_gas_tank", br.com.quantumindustries.block.PressurizedGasTankBlock::new,
                    props -> props.strength(3.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PressurizedGasTankBlockEntity>> PRESSURIZED_GAS_TANK_ENTITY =
            BLOCK_ENTITIES.register("pressurized_gas_tank", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.PressurizedGasTankBlockEntity::new, Set.of(PRESSURIZED_GAS_TANK.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.ThermalConduitBlock> THERMAL_CONDUIT =
            BLOCKS.registerBlock("thermal_conduit",
                    br.com.quantumindustries.block.ThermalConduitBlock::new,
                    props -> props.strength(2.5F));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.ThermalConduitBlockEntity>> THERMAL_CONDUIT_ENTITY =
            BLOCK_ENTITIES.register("thermal_conduit", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.ThermalConduitBlockEntity::new, Set.of(THERMAL_CONDUIT.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.EmergencyScramBlock> EMERGENCY_SCRAM =
            BLOCKS.registerBlock("emergency_scram",
                    br.com.quantumindustries.block.EmergencyScramBlock::new,
                    props -> props.strength(2.5F));
    public static final DeferredBlock<br.com.quantumindustries.block.HydroponicChamberBlock> HYDROPONIC_CHAMBER =
            BLOCKS.registerBlock("hydroponic_chamber",
                    br.com.quantumindustries.block.HydroponicChamberBlock::new,
                    props -> props.strength(3.0F));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.HydroponicChamberBlockEntity>> HYDROPONIC_CHAMBER_ENTITY =
            BLOCK_ENTITIES.register("hydroponic_chamber", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.HydroponicChamberBlockEntity::new, Set.of(HYDROPONIC_CHAMBER.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.DeepCoreMinerBlock> DEEP_CORE_MINER =
            BLOCKS.registerBlock("deep_core_miner",
                    br.com.quantumindustries.block.DeepCoreMinerBlock::new,
                    props -> props.strength(4.0F));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.DeepCoreMinerBlockEntity>> DEEP_CORE_MINER_ENTITY =
            BLOCK_ENTITIES.register("deep_core_miner", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.DeepCoreMinerBlockEntity::new, Set.of(DEEP_CORE_MINER.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.CoolingTowerBlock> COOLING_TOWER =
            BLOCKS.registerBlock("cooling_tower",
                    br.com.quantumindustries.block.CoolingTowerBlock::new,
                    props -> props.strength(3.0F));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.CoolingTowerBlockEntity>> COOLING_TOWER_ENTITY =
            BLOCK_ENTITIES.register("cooling_tower", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.CoolingTowerBlockEntity::new, Set.of(COOLING_TOWER.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.IndustrialSensorBlock> INDUSTRIAL_SENSOR =
            BLOCKS.registerBlock("industrial_sensor",
                    br.com.quantumindustries.block.IndustrialSensorBlock::new,
                    props -> props.strength(2.5F));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.IndustrialSensorBlockEntity>> INDUSTRIAL_SENSOR_ENTITY =
            BLOCK_ENTITIES.register("industrial_sensor", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.IndustrialSensorBlockEntity::new, Set.of(INDUSTRIAL_SENSOR.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.SlagReprocessorBlock> SLAG_REPROCESSOR =
            BLOCKS.registerBlock("slag_reprocessor",
                    br.com.quantumindustries.block.SlagReprocessorBlock::new,
                    props -> props.strength(3.5F));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.SlagReprocessorBlockEntity>> SLAG_REPROCESSOR_ENTITY =
            BLOCK_ENTITIES.register("slag_reprocessor", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.SlagReprocessorBlockEntity::new, Set.of(SLAG_REPROCESSOR.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.SteamHeadBlock> STEAM_HEAD =
            BLOCKS.registerBlock("steam_head", br.com.quantumindustries.block.SteamHeadBlock::new,
                    props -> props.strength(3).noOcclusion().noLootTable()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    public static final DeferredBlock<br.com.quantumindustries.block.IndustrialConversionBlock> STEAM_BOILER =
            BLOCKS.registerBlock("steam_boiler", props -> new br.com.quantumindustries.block.IndustrialConversionBlock(props, br.com.quantumindustries.block.IndustrialConversionBlock.Kind.BOILER), props -> props.strength(3.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.IndustrialConversionBlock> STEAM_ENGINE =
            BLOCKS.registerBlock("steam_engine", props -> new br.com.quantumindustries.block.IndustrialConversionBlock(props, br.com.quantumindustries.block.IndustrialConversionBlock.Kind.STEAM_ENGINE), props -> props.strength(3.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.IndustrialConversionBlock> THERMOELECTRIC_GENERATOR =
            BLOCKS.registerBlock("thermoelectric_generator", props -> new br.com.quantumindustries.block.IndustrialConversionBlock(props, br.com.quantumindustries.block.IndustrialConversionBlock.Kind.THERMOELECTRIC), props -> props.strength(3.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.BiofuelMachineBlock> BIOMASS_VAT =
            BLOCKS.registerBlock("biomass_vat", br.com.quantumindustries.block.BiofuelMachineBlock::new,
                    props -> props.strength(3.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.BiofuelMachineBlock> BIOFUEL_GENERATOR =
            BLOCKS.registerBlock("biofuel_generator", br.com.quantumindustries.block.BiofuelMachineBlock::new,
                    props -> props.strength(3.0F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity>> BIOFUEL_MACHINE_ENTITY =
            BLOCK_ENTITIES.register("biofuel_machine", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity::new,
                    Set.of(BIOMASS_VAT.get(), BIOFUEL_GENERATOR.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.CombustionGeneratorBlock> COMBUSTION_GENERATOR =
            BLOCKS.registerBlock("combustion_generator", br.com.quantumindustries.block.CombustionGeneratorBlock::new,
                    props -> props.strength(3.0F).noOcclusion().lightLevel(state -> state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false) ? 12 : 0));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.RotaryConversionBlockEntity>> ROTARY_CONVERSION_ENTITY =
            BLOCK_ENTITIES.register("rotary_conversion", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.RotaryConversionBlockEntity::new, Set.of(ELECTROMAGNETIC_GENERATOR.get(), ELECTRIC_MOTOR.get(), STEAM_ENGINE.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.SteamBoilerBlockEntity>> STEAM_BOILER_ENTITY =
            BLOCK_ENTITIES.register("steam_boiler", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.SteamBoilerBlockEntity::new, Set.of(STEAM_BOILER.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity>> THERMOELECTRIC_GENERATOR_ENTITY =
            BLOCK_ENTITIES.register("thermoelectric_generator", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity::new, Set.of(THERMOELECTRIC_GENERATOR.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity>> COMBUSTION_GENERATOR_ENTITY =
            BLOCK_ENTITIES.register("combustion_generator", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity::new, Set.of(COMBUSTION_GENERATOR.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.MechanicalConveyorBlock> MECHANICAL_CONVEYOR =
            BLOCKS.registerBlock("mechanical_conveyor", br.com.quantumindustries.block.MechanicalConveyorBlock::new,
                    props -> props.strength(1.8F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity>> MECHANICAL_CONVEYOR_ENTITY =
            BLOCK_ENTITIES.register("mechanical_conveyor", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity::new, Set.of(MECHANICAL_CONVEYOR.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.CompactGearboxBlock> COMPACT_GEARBOX =
            BLOCKS.registerBlock("compact_gearbox", br.com.quantumindustries.block.CompactGearboxBlock::new,
                    props -> props.strength(2.2F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.CompactGearboxBlockEntity>> COMPACT_GEARBOX_ENTITY =
            BLOCK_ENTITIES.register("compact_gearbox", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.CompactGearboxBlockEntity::new, Set.of(COMPACT_GEARBOX.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.SmallCogwheelBlock> SMALL_COGWHEEL =
            BLOCKS.registerBlock("small_cogwheel", br.com.quantumindustries.block.SmallCogwheelBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.CogwheelBlockEntity>> SMALL_COGWHEEL_ENTITY =
            BLOCK_ENTITIES.register("small_cogwheel", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.CogwheelBlockEntity::new, Set.of(SMALL_COGWHEEL.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.LargeCogwheelBlock> LARGE_COGWHEEL =
            BLOCKS.registerBlock("large_cogwheel", br.com.quantumindustries.block.LargeCogwheelBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.CogwheelBlockEntity>> LARGE_COGWHEEL_ENTITY =
            BLOCK_ENTITIES.register("large_cogwheel", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.CogwheelBlockEntity::new, Set.of(LARGE_COGWHEEL.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.IronFlywheelBlock> IRON_FLYWHEEL =
            BLOCKS.registerBlock("iron_flywheel", br.com.quantumindustries.block.IronFlywheelBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.IronFlywheelBlockEntity>> IRON_FLYWHEEL_ENTITY =
            BLOCK_ENTITIES.register("iron_flywheel", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.IronFlywheelBlockEntity::new, Set.of(IRON_FLYWHEEL.get()), false));
    public static final DeferredBlock<Block> LEAD_BLOCK = BLOCKS.registerSimpleBlock("lead_block",
            properties -> properties.strength(5.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final DeferredBlock<br.com.quantumindustries.block.GravityWinchBlock> GRAVITY_WINCH =
            BLOCKS.registerBlock("gravity_winch", br.com.quantumindustries.block.GravityWinchBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.GravityWinchBlockEntity>> GRAVITY_WINCH_ENTITY =
            BLOCK_ENTITIES.register("gravity_winch", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.GravityWinchBlockEntity::new, Set.of(GRAVITY_WINCH.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.MainspringDrumBlock> MAINSPRING_DRUM =
            BLOCKS.registerBlock("mainspring_drum", br.com.quantumindustries.block.MainspringDrumBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.MainspringDrumBlockEntity>> MAINSPRING_DRUM_ENTITY =
            BLOCK_ENTITIES.register("mainspring_drum", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.MainspringDrumBlockEntity::new, Set.of(MAINSPRING_DRUM.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.MechanicalPulleyBlock> MECHANICAL_PULLEY =
            BLOCKS.registerBlock("mechanical_pulley", br.com.quantumindustries.block.MechanicalPulleyBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.MechanicalPulleyBlockEntity>> MECHANICAL_PULLEY_ENTITY =
            BLOCK_ENTITIES.register("mechanical_pulley", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.MechanicalPulleyBlockEntity::new, Set.of(MECHANICAL_PULLEY.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.MediumWaterWheelBlock> MEDIUM_WATER_WHEEL =
            BLOCKS.registerBlock("medium_water_wheel", br.com.quantumindustries.block.MediumWaterWheelBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.MediumWaterWheelBlockEntity>> MEDIUM_WATER_WHEEL_ENTITY =
            BLOCK_ENTITIES.register("medium_water_wheel", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.MediumWaterWheelBlockEntity::new, Set.of(MEDIUM_WATER_WHEEL.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.LargeWaterWheelBlock> LARGE_WATER_WHEEL =
            BLOCKS.registerBlock("large_water_wheel", br.com.quantumindustries.block.LargeWaterWheelBlock::new, p -> p.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.LargeWaterWheelBlockEntity>> LARGE_WATER_WHEEL_ENTITY =
            BLOCK_ENTITIES.register("large_water_wheel", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.LargeWaterWheelBlockEntity::new, Set.of(LARGE_WATER_WHEEL.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.EmpiricalAssayBenchBlock> EMPIRICAL_ASSAY_BENCH = BLOCKS.registerBlock("empirical_assay_bench", br.com.quantumindustries.block.EmpiricalAssayBenchBlock::new, p -> p.strength(2.5F).noOcclusion());

    public static final DeferredBlock<br.com.quantumindustries.block.QuantumVaultBlock> QUANTUM_VAULT =
            BLOCKS.registerBlock("quantum_vault", br.com.quantumindustries.block.QuantumVaultBlock::new,
                    properties -> properties.mapColor(MapColor.COLOR_CYAN).strength(4.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 5).noOcclusion());

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.QuantumVaultBlockEntity>> QUANTUM_VAULT_ENTITY =
            BLOCK_ENTITIES.register("quantum_vault",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.QuantumVaultBlockEntity::new, Set.of(QUANTUM_VAULT.get()), false));

    public static final DeferredBlock<ResearchTableBlock> RESEARCH_TABLE = BLOCKS.registerBlock("scientific_analyzer",
            ResearchTableBlock::new, properties -> properties.strength(2.5F).requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredBlock<ResearchTableBlock> RESEARCH_TABLE_TIER_1 =
            BLOCKS.registerBlock("scientific_analyzer_tier_1", ResearchTableBlock::new,
                    properties -> properties.strength(2.0F).noOcclusion());

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<ResearchTableBlockEntity>> RESEARCH_TABLE_ENTITY =
            BLOCK_ENTITIES.register("research_table",
                    () -> new BlockEntityType<>(ResearchTableBlockEntity::new, Set.of(RESEARCH_TABLE.get(), RESEARCH_TABLE_TIER_1.get()), false));

    public static final DeferredBlock<Block> FORMING_BENCH = BLOCKS.registerBlock("forming_bench",
            br.com.quantumindustries.block.FormingBenchBlock::new, properties -> properties.strength(2.5F).noOcclusion());
    public static final DeferredBlock<Block> MANUAL_DYNAMO = BLOCKS.registerBlock("manual_dynamo",
            br.com.quantumindustries.block.ManualDynamoBlock::new, properties -> properties.strength(2.5F).noOcclusion());

    public static final DeferredBlock<br.com.quantumindustries.block.ManualGrainMillBlock> MANUAL_GRAIN_MILL =
            BLOCKS.registerBlock("manual_grain_mill", br.com.quantumindustries.block.ManualGrainMillBlock::new,
                    properties -> properties.strength(2.5F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.ManualGrainMillBlockEntity>> MANUAL_GRAIN_MILL_ENTITY =
            BLOCK_ENTITIES.register("manual_grain_mill", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.ManualGrainMillBlockEntity::new,
                    Set.of(MANUAL_GRAIN_MILL.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.MechanicalSawmillBlock> MECHANICAL_SAWMILL =
            BLOCKS.registerBlock("mechanical_sawmill", br.com.quantumindustries.block.MechanicalSawmillBlock::new,
                    properties -> properties.strength(2.5F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.MechanicalShaftBlock> MECHANICAL_SHAFT_BLOCK =
            BLOCKS.registerBlock("mechanical_shaft_block", br.com.quantumindustries.block.MechanicalShaftBlock::new,
                    properties -> properties.strength(2.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.PrimitiveWaterWheelBlock> PRIMITIVE_WATER_WHEEL =
            BLOCKS.registerBlock("primitive_water_wheel", br.com.quantumindustries.block.PrimitiveWaterWheelBlock::new,
                    properties -> properties.strength(2.0F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PrimitiveWaterWheelBlockEntity>> PRIMITIVE_WATER_WHEEL_ENTITY =
            BLOCK_ENTITIES.register("primitive_water_wheel", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.PrimitiveWaterWheelBlockEntity::new, Set.of(PRIMITIVE_WATER_WHEEL.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.MechanicalShaftBlockEntity>> MECHANICAL_SHAFT_ENTITY =
            BLOCK_ENTITIES.register("mechanical_shaft_block", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.MechanicalShaftBlockEntity::new, Set.of(MECHANICAL_SHAFT_BLOCK.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity>> MECHANICAL_SAWMILL_ENTITY =
            BLOCK_ENTITIES.register("mechanical_sawmill", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity::new, Set.of(MECHANICAL_SAWMILL.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.CopperCableBlock> COPPER_BUSBAR =
            BLOCKS.registerBlock("copper_busbar",
                    props -> new br.com.quantumindustries.block.CopperCableBlock(props, br.com.quantumindustries.block.CopperCableBlock.Grade.BARE),
                    props -> props.strength(0.8F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.CopperCableBlock> INSULATED_CONDUIT =
            BLOCKS.registerBlock("insulated_conduit",
                    props -> new br.com.quantumindustries.block.CopperCableBlock(props, br.com.quantumindustries.block.CopperCableBlock.Grade.INSULATED),
                    props -> props.strength(0.8F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.CopperCableBlock> HIGH_VOLTAGE_CABLE =
            BLOCKS.registerBlock("high_voltage_cable",
                    props -> new br.com.quantumindustries.block.CopperCableBlock(props, br.com.quantumindustries.block.CopperCableBlock.Grade.HIGH_VOLTAGE),
                    props -> props.strength(1.2F).noOcclusion());

    public static final DeferredBlock<br.com.quantumindustries.block.IndustrialCircuitSwitchBlock> INDUSTRIAL_CIRCUIT_SWITCH =
            BLOCKS.registerBlock("industrial_circuit_switch", br.com.quantumindustries.block.IndustrialCircuitSwitchBlock::new,
                    props -> props.strength(2.0F).noOcclusion());

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.CopperCableBlockEntity>> COPPER_CABLE_ENTITY =
            BLOCK_ENTITIES.register("copper_cable",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.CopperCableBlockEntity::new,
                            Set.of(COPPER_BUSBAR.get(), INSULATED_CONDUIT.get(), HIGH_VOLTAGE_CABLE.get(), INDUSTRIAL_CIRCUIT_SWITCH.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.PneumaticTubeBlock> PNEUMATIC_TUBE =
            BLOCKS.registerBlock("pneumatic_tube",br.com.quantumindustries.block.PneumaticTubeBlock::new,
                    p->p.strength(1.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.BellowsEjectorBlock> BELLOWS_EJECTOR =
            BLOCKS.registerBlock("bellows_ejector",br.com.quantumindustries.block.BellowsEjectorBlock::new,
                    p->p.strength(2.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.GravitationalSorterBlock> GRAVITATIONAL_SORTER =
            BLOCKS.registerBlock("gravitational_sorter",br.com.quantumindustries.block.GravitationalSorterBlock::new,
                    p->p.strength(2.0F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity>> PNEUMATIC_TUBE_ENTITY =
            BLOCK_ENTITIES.register("pneumatic_tube",()->new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity::new,Set.of(PNEUMATIC_TUBE.get()),false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.BellowsEjectorBlockEntity>> BELLOWS_EJECTOR_ENTITY =
            BLOCK_ENTITIES.register("bellows_ejector",()->new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.BellowsEjectorBlockEntity::new,Set.of(BELLOWS_EJECTOR.get()),false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.GravitationalSorterBlockEntity>> GRAVITATIONAL_SORTER_ENTITY =
            BLOCK_ENTITIES.register("gravitational_sorter",()->new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.GravitationalSorterBlockEntity::new,Set.of(GRAVITATIONAL_SORTER.get()),false));

    public static final DeferredBlock<br.com.quantumindustries.block.FluidPipeBlock> FLUID_PIPE =
            BLOCKS.registerBlock("fluid_pipe",p->new br.com.quantumindustries.block.FluidPipeBlock(p,false),
                    p->p.strength(1.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.FluidPipeBlock> GLASS_PIPE =
            BLOCKS.registerBlock("glass_pipe",p->new br.com.quantumindustries.block.FluidPipeBlock(p,true),
                    p->p.strength(1.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.FluidPipeBlock> REFRACTORY_PIPE =
            BLOCKS.registerBlock("refractory_pipe", p -> new br.com.quantumindustries.block.FluidPipeBlock(p, true, true),
                    p -> p.strength(1.8F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.FluidPipeBlock> CLOSED_REFRACTORY_PIPE =
            BLOCKS.registerBlock("closed_refractory_pipe", p -> new br.com.quantumindustries.block.FluidPipeBlock(p, false, true),
                    p -> p.strength(1.8F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.PeristalticPumpBlock> PERISTALTIC_PUMP =
            BLOCKS.registerBlock("peristaltic_pump",br.com.quantumindustries.block.PeristalticPumpBlock::new,
                    p->p.strength(2.5F).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PumpMotorBlockEntity>> PUMP_MOTOR_ENTITY =
            BLOCK_ENTITIES.register("pump_motor", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.PumpMotorBlockEntity::new, Set.of(PERISTALTIC_PUMP.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.SubmersiblePumpBlock> SUBMERSIBLE_PUMP =
            BLOCKS.registerBlock("submersible_pump", br.com.quantumindustries.block.SubmersiblePumpBlock::new,
                    p -> p.strength(2.5F).noOcclusion().sound(SoundType.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.SubmersiblePumpBlockEntity>> SUBMERSIBLE_PUMP_ENTITY =
            BLOCK_ENTITIES.register("submersible_pump", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.SubmersiblePumpBlockEntity::new, Set.of(SUBMERSIBLE_PUMP.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.SettlingVatBlock> SETTLING_VAT =
            BLOCKS.registerBlock("settling_vat",br.com.quantumindustries.block.SettlingVatBlock::new,
                    p->p.strength(3.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.FluidTankBlock> FLUID_TANK =
            BLOCKS.registerBlock("fluid_tank", br.com.quantumindustries.block.FluidTankBlock::new,
                    p -> p.strength(3.5F).noOcclusion().sound(SoundType.METAL));
    public static final DeferredBlock<br.com.quantumindustries.block.GasTankBlock> GAS_TANK =
            BLOCKS.registerBlock("gas_tank", br.com.quantumindustries.block.GasTankBlock::new,
                    p -> p.strength(3.5F).noOcclusion().sound(SoundType.METAL));
    public static final DeferredBlock<br.com.quantumindustries.block.GasBottlerBlock> GAS_BOTTLER =
            BLOCKS.registerBlock("gas_bottler", br.com.quantumindustries.block.GasBottlerBlock::new,
                    p -> p.strength(3.5F).noOcclusion().sound(SoundType.METAL));
    public static final DeferredBlock<br.com.quantumindustries.block.PressureReliefValveBlock> PRESSURE_RELIEF_VALVE =
            BLOCKS.registerBlock("pressure_relief_valve", br.com.quantumindustries.block.PressureReliefValveBlock::new,
                    p -> p.strength(3.0F).noOcclusion().sound(SoundType.METAL));
    public static final DeferredBlock<br.com.quantumindustries.block.GasCompressorBlock> GAS_COMPRESSOR =
            BLOCKS.registerBlock("gas_compressor", br.com.quantumindustries.block.GasCompressorBlock::new,
                    p -> p.strength(3.5F).noOcclusion().sound(SoundType.METAL));
    public static final DeferredBlock<br.com.quantumindustries.block.PressureRegulatorBlock> PRESSURE_REGULATOR =
            BLOCKS.registerBlock("pressure_regulator", br.com.quantumindustries.block.PressureRegulatorBlock::new,
                    p -> p.strength(3.5F).noOcclusion().sound(SoundType.METAL));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.FluidTankBlockEntity>> FLUID_TANK_ENTITY =
            BLOCK_ENTITIES.register("fluid_tank", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.FluidTankBlockEntity::new, Set.of(FLUID_TANK.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.GasTankBlockEntity>> GAS_TANK_ENTITY =
            BLOCK_ENTITIES.register("gas_tank", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.GasTankBlockEntity::new, Set.of(GAS_TANK.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.GasBottlerBlockEntity>> GAS_BOTTLER_ENTITY =
            BLOCK_ENTITIES.register("gas_bottler", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.GasBottlerBlockEntity::new, Set.of(GAS_BOTTLER.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PressureReliefValveBlockEntity>> PRESSURE_RELIEF_VALVE_ENTITY =
            BLOCK_ENTITIES.register("pressure_relief_valve", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.PressureReliefValveBlockEntity::new, Set.of(PRESSURE_RELIEF_VALVE.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.GasCompressorBlockEntity>> GAS_COMPRESSOR_ENTITY =
            BLOCK_ENTITIES.register("gas_compressor", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.GasCompressorBlockEntity::new, Set.of(GAS_COMPRESSOR.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PressureRegulatorBlockEntity>> PRESSURE_REGULATOR_ENTITY =
            BLOCK_ENTITIES.register("pressure_regulator", () -> new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.PressureRegulatorBlockEntity::new, Set.of(PRESSURE_REGULATOR.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.FluidPipeBlockEntity>> FLUID_PIPE_ENTITY =
            BLOCK_ENTITIES.register("fluid_pipe",()->new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.FluidPipeBlockEntity::new,
                    Set.of(FLUID_PIPE.get(), GLASS_PIPE.get(), REFRACTORY_PIPE.get(), CLOSED_REFRACTORY_PIPE.get()),false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity>> PERISTALTIC_PUMP_ENTITY =
            BLOCK_ENTITIES.register("peristaltic_pump",()->new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity::new,Set.of(PERISTALTIC_PUMP.get()),false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.SettlingVatBlockEntity>> SETTLING_VAT_ENTITY =
            BLOCK_ENTITIES.register("settling_vat",()->new BlockEntityType<>(
                    br.com.quantumindustries.block.entity.SettlingVatBlockEntity::new,Set.of(SETTLING_VAT.get()),false));

    public static final DeferredBlock<br.com.quantumindustries.block.PiezoSwitchBlock> PIEZO_SWITCH =
            BLOCKS.registerBlock("piezo_switch", br.com.quantumindustries.block.PiezoSwitchBlock::new,
                    props -> props.strength(2.0F).noOcclusion());
    public static final DeferredBlock<br.com.quantumindustries.block.LoadRelayBlock> LOAD_RELAY =
            BLOCKS.registerBlock("load_relay", br.com.quantumindustries.block.LoadRelayBlock::new,
                    props -> props.strength(2.0F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.PiezoSwitchBlockEntity>> PIEZO_SWITCH_ENTITY =
            BLOCK_ENTITIES.register("piezo_switch",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.PiezoSwitchBlockEntity::new,
                            Set.of(PIEZO_SWITCH.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.LoadRelayBlockEntity>> LOAD_RELAY_ENTITY =
            BLOCK_ENTITIES.register("load_relay",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.LoadRelayBlockEntity::new,
                            Set.of(LOAD_RELAY.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.BellowsBrazierBlock> BELLOWS_BRAZIER =
            BLOCKS.registerBlock("bellows_brazier", br.com.quantumindustries.block.BellowsBrazierBlock::new,
                    props -> props.strength(2.4F).noOcclusion().lightLevel(state -> state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false) ? 10 : 0));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.BellowsBrazierBlockEntity>> BELLOWS_BRAZIER_ENTITY =
            BLOCK_ENTITIES.register("bellows_brazier",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.BellowsBrazierBlockEntity::new,
                            Set.of(BELLOWS_BRAZIER.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.WireDrawingBenchBlock> WIRE_DRAWING_BENCH =
            BLOCKS.registerBlock("wire_drawing_bench",
                    br.com.quantumindustries.block.WireDrawingBenchBlock::new,
                    props -> props.strength(2.4F).noOcclusion().lightLevel(state -> state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false) ? 5 : 0));

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity>> WIRE_DRAWING_BENCH_ENTITY =
            BLOCK_ENTITIES.register("wire_drawing_bench",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity::new,
                            Set.of(WIRE_DRAWING_BENCH.get()), false));

    public static final DeferredBlock<VoltaicPileBlock> VOLTAIC_PILE = BLOCKS.registerBlock("voltaic_pile",
            VoltaicPileBlock::new, properties -> properties.strength(2.5F).noOcclusion());
    public static final DeferredBlock<ThermalGeneratorBlock> THERMAL_GENERATOR = BLOCKS.registerBlock("thermal_generator", ThermalGeneratorBlock::new, p -> p.strength(3f).noOcclusion().lightLevel(state -> state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false) ? 8 : 0));
    public static final DeferredBlock<CreativeEnergySourceBlock> CREATIVE_ENERGY_SOURCE = BLOCKS.registerBlock("creative_energy_source",
            CreativeEnergySourceBlock::new, properties -> properties.strength(2.5F).noOcclusion().lightLevel(state -> 8));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<ThermalGeneratorBlockEntity>> THERMAL_GENERATOR_ENTITY = BLOCK_ENTITIES.register("thermal_generator", () -> new BlockEntityType<>(ThermalGeneratorBlockEntity::new, Set.of(THERMAL_GENERATOR.get()), false));
    public static final DeferredBlock<br.com.quantumindustries.block.GridBatteryBlock> GRID_BATTERY = BLOCKS.registerBlock("grid_battery",
            br.com.quantumindustries.block.GridBatteryBlock::new, p -> p.strength(4f, 12f).noOcclusion().sound(SoundType.METAL)
                    .lightLevel(state -> 2 * state.getValue(br.com.quantumindustries.block.GridBatteryBlock.CHARGE)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.GridBatteryBlockEntity>> GRID_BATTERY_ENTITY =
            BLOCK_ENTITIES.register("grid_battery", () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.GridBatteryBlockEntity::new,
                    Set.of(GRID_BATTERY.get()), false));
    public static final DeferredBlock<LeadAcidAccumulatorBlock> LEAD_ACID_ACCUMULATOR = BLOCKS.registerBlock("lead_acid_accumulator",
            LeadAcidAccumulatorBlock::new, properties -> properties.strength(3.0F).noOcclusion());

    public static final DeferredBlock<ElectromechanicalPressBlock> ELECTROMECHANICAL_PRESS = BLOCKS.registerBlock("electromechanical_press",
            ElectromechanicalPressBlock::new, properties -> properties.strength(3.0F).noOcclusion());

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.EmpiricalAssayBenchBlockEntity>> EMPIRICAL_ASSAY_ENTITY =
            BLOCK_ENTITIES.register("empirical_assay_bench",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.EmpiricalAssayBenchBlockEntity::new, Set.of(EMPIRICAL_ASSAY_BENCH.get()), false));

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.ManualDynamoBlockEntity>> MANUAL_DYNAMO_ENTITY =
            BLOCK_ENTITIES.register("manual_dynamo",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.ManualDynamoBlockEntity::new, Set.of(MANUAL_DYNAMO.get()), false));

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<CreativeEnergySourceBlockEntity>> CREATIVE_ENERGY_SOURCE_ENTITY =
            BLOCK_ENTITIES.register("creative_energy_source",
                    () -> new BlockEntityType<>(CreativeEnergySourceBlockEntity::new, Set.of(CREATIVE_ENERGY_SOURCE.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<VoltaicPileBlockEntity>> VOLTAIC_PILE_ENTITY =
            BLOCK_ENTITIES.register("voltaic_pile",
                    () -> new BlockEntityType<>(VoltaicPileBlockEntity::new, Set.of(VOLTAIC_PILE.get()), false));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<LeadAcidAccumulatorBlockEntity>> LEAD_ACID_ACCUMULATOR_ENTITY =
            BLOCK_ENTITIES.register("lead_acid_accumulator",
                    () -> new BlockEntityType<>(LeadAcidAccumulatorBlockEntity::new, Set.of(LEAD_ACID_ACCUMULATOR.get()), false));

    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectromechanicalPressBlockEntity>> ELECTROMECHANICAL_PRESS_ENTITY =
            BLOCK_ENTITIES.register("electromechanical_press",
                    () -> new BlockEntityType<>(ElectromechanicalPressBlockEntity::new, Set.of(ELECTROMECHANICAL_PRESS.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.BellowsAlloyKilnBlock> BELLOWS_ALLOY_KILN =
            BLOCKS.registerBlock("bellows_alloy_kiln", br.com.quantumindustries.block.BellowsAlloyKilnBlock::new,
                    props -> props.strength(2.6F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.BellowsAlloyKilnBlockEntity>> BELLOWS_ALLOY_KILN_ENTITY =
            BLOCK_ENTITIES.register("bellows_alloy_kiln",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.BellowsAlloyKilnBlockEntity::new,
                            Set.of(BELLOWS_ALLOY_KILN.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.ElectricSawmillBlock> ELECTRIC_SAWMILL =
            BLOCKS.registerBlock("electric_sawmill", br.com.quantumindustries.block.ElectricSawmillBlock::new,
                    props -> props.strength(3.0F).noOcclusion().lightLevel(state -> state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false) ? 2 : 0));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity>> ELECTRIC_SAWMILL_ENTITY =
            BLOCK_ENTITIES.register("electric_sawmill",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity::new,
                            Set.of(ELECTRIC_SAWMILL.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.ElectricAlloySmelterBlock> ELECTRIC_ALLOY_SMELTER =
            BLOCKS.registerBlock("electric_alloy_smelter", br.com.quantumindustries.block.ElectricAlloySmelterBlock::new,
                    props -> props.strength(3.0F).noOcclusion().lightLevel(state -> state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false) ? 12 : 0));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity>> ELECTRIC_ALLOY_SMELTER_ENTITY =
            BLOCK_ENTITIES.register("electric_alloy_smelter",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity::new,
                            Set.of(ELECTRIC_ALLOY_SMELTER.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.ElectricFurnaceBlock> ELECTRIC_FURNACE =
            BLOCKS.registerBlock("electric_furnace", br.com.quantumindustries.block.ElectricFurnaceBlock::new,
                    props -> props.strength(3.0F).noOcclusion().lightLevel(state -> state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false) ? 12 : 0));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity>> ELECTRIC_FURNACE_ENTITY =
            BLOCK_ENTITIES.register("electric_furnace",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity::new,
                            Set.of(ELECTRIC_FURNACE.get()), false));

    public static final DeferredBlock<br.com.quantumindustries.block.JawCrusherBlock> JAW_CRUSHER =
            BLOCKS.registerBlock("jaw_crusher", br.com.quantumindustries.block.JawCrusherBlock::new,
                    props -> props.strength(2.8F).noOcclusion());
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<br.com.quantumindustries.block.entity.JawCrusherBlockEntity>> JAW_CRUSHER_ENTITY =
            BLOCK_ENTITIES.register("jaw_crusher",
                    () -> new BlockEntityType<>(br.com.quantumindustries.block.entity.JawCrusherBlockEntity::new,
                            Set.of(JAW_CRUSHER.get()), false));

    public static final java.util.Map<String, DeferredBlock<br.com.quantumindustries.block.QuantumOreBlock>> STONE_ORES = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredBlock<br.com.quantumindustries.block.QuantumOreBlock>> DEEPSLATE_ORES = new java.util.LinkedHashMap<>();

    static {
        for (var mineral : br.com.quantumindustries.material.MineralCatalog.MINERALS) {
            STONE_ORES.put(mineral.id(), BLOCKS.registerBlock(mineral.stoneOreId(),
                    props -> br.com.quantumindustries.block.QuantumOreBlock.createStone(mineral, props)));
            DEEPSLATE_ORES.put(mineral.id(), BLOCKS.registerBlock(mineral.deepslateOreId(),
                    props -> br.com.quantumindustries.block.QuantumOreBlock.createDeepslate(mineral, props)));
        }
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
        BLOCK_ENTITIES.register(eventBus);
    }
}
