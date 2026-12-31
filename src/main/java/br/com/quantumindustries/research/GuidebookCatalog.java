package br.com.quantumindustries.research;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.research.ResearchCatalog.Study;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class GuidebookCatalog {

    public record Chapter(String id, String studyKey, int era, String title, String subtitle,
                          Supplier<ItemStack> icon, List<String> paragraphs, String operationSummary, List<String> additionalStudies) {
        public Chapter(String id, String studyKey, int era, String title, String subtitle,
                       Supplier<ItemStack> icon, List<String> paragraphs, String operationSummary) {
            this(id, studyKey, era, title, subtitle, icon, paragraphs, operationSummary, List.of());
        }
        public List<String> requiredStudies() {
            if (studyKey == null) return List.of();
            return java.util.stream.Stream.concat(java.util.stream.Stream.of(studyKey), additionalStudies.stream()).toList();
        }
        public Identifier identifier() { return ResearchIds.of(id); }
    }

    public static final Chapter INTRO_VAULT = new Chapter(
        "intro_vault",
        null,
        0,
        "guidebook.quantumindustries.intro_vault.title",
        "guidebook.quantumindustries.intro_vault.subtitle",
        () -> new ItemStack(ModItems.SCIENTIFIC_ANALYZER_TIER_1.get()),
        List.of(
            "guidebook.quantumindustries.intro_vault.paragraph_0",
            "guidebook.quantumindustries.intro_vault.paragraph_1",
            "guidebook.quantumindustries.intro_vault.paragraph_2"
        ),
        "guidebook.quantumindustries.intro_vault.operation"
    );

    public static final List<Chapter> CHAPTERS = List.of(
        chapter("mining_hammer", null, 0, () -> new ItemStack(ModItems.MINING_HAMMER.get())),
        chapter("mechanical_excavator", null, 0, () -> new ItemStack(ModItems.MECHANICAL_EXCAVATOR.get())),
        chapter("impact_pickaxe", null, 0, () -> new ItemStack(ModItems.IMPACT_PICKAXE.get())),
        chapter("prospecting_compass", null, 0, () -> new ItemStack(ModItems.PROSPECTING_COMPASS.get())),
        chapter("engineering_bench", null, 0,
                () -> new ItemStack(ModItems.SCIENTIFIC_ANALYZER_TIER_1.get())),
        chapter("geological_hammer", null, 0, () -> new ItemStack(ModItems.GEOLOGICAL_HAMMER.get())),
        chapter("ore_pouch", null, 0, () -> new ItemStack(ModItems.ORE_POUCH.get())),
        chapter("modular_backpack", null, 0, () -> new ItemStack(ModItems.MODULAR_BACKPACK.get())),
        chapter("portable_workbench", null, 0, () -> new ItemStack(ModItems.PORTABLE_WORKBENCH.get())),
        chapter("mining_helmet", null, 0, () -> new ItemStack(ModItems.MINING_HELMET.get())),
        chapter("mechanical_scythe", null, 0, () -> new ItemStack(ModItems.MECHANICAL_SCYTHE.get())),
        chapter("portable_saw", null, 0, () -> new ItemStack(ModItems.PORTABLE_SAW.get())),
        chapter("retractable_grappling_hook", null, 0, () -> new ItemStack(ModItems.RETRACTABLE_GRAPPLING_HOOK.get())),
        INTRO_VAULT,
        new Chapter("material_observation", "material_observation", 1,
            "guidebook.quantumindustries.material_observation.title",
            "guidebook.quantumindustries.material_observation.subtitle",
            () -> new ItemStack(ModItems.EMPIRICAL_ASSAY_BENCH.get()),
            List.of(
                "guidebook.quantumindustries.material_observation.paragraph_0",
                "guidebook.quantumindustries.material_observation.paragraph_1",
                "guidebook.quantumindustries.material_observation.paragraph_2"
            ),
            "guidebook.quantumindustries.material_observation.operation"
        ),
        new Chapter("manual_forming", "manual_forming", 1,
            "guidebook.quantumindustries.manual_forming.title",
            "guidebook.quantumindustries.manual_forming.subtitle",
            () -> new ItemStack(ModItems.FORMING_BENCH.get()),
            List.of(
                "guidebook.quantumindustries.manual_forming.paragraph_0",
                "guidebook.quantumindustries.manual_forming.paragraph_1"
            ),
            "guidebook.quantumindustries.manual_forming.operation"
        ),
        new Chapter("alloy_metallurgy", "alloy_metallurgy", 1,
            "guidebook.quantumindustries.alloy_metallurgy.title",
            "guidebook.quantumindustries.alloy_metallurgy.subtitle",
            () -> new ItemStack(ModItems.BELLOWS_ALLOY_KILN.get()),
            List.of(
                "guidebook.quantumindustries.alloy_metallurgy.paragraph_0",
                "guidebook.quantumindustries.alloy_metallurgy.paragraph_1"
            ),
            "guidebook.quantumindustries.alloy_metallurgy.operation"
        ),
        new Chapter("mechanical_transmission", "mechanical_transmission", 1,
            "guidebook.quantumindustries.mechanical_transmission.title",
            "guidebook.quantumindustries.mechanical_transmission.subtitle",
            () -> new ItemStack(ModItems.MECHANICAL_SAWMILL.get()),
            List.of(
                "guidebook.quantumindustries.mechanical_transmission.paragraph_0",
                "guidebook.quantumindustries.mechanical_transmission.paragraph_1",
                "guidebook.quantumindustries.mechanical_transmission.paragraph_2",
                "guidebook.quantumindustries.mechanical_transmission.paragraph_3",
                "guidebook.quantumindustries.mechanical_transmission.paragraph_4"
            ),
            "guidebook.quantumindustries.mechanical_transmission.operation"
        ),
        // Optional physics lesson: unlocks with existing Mechanical Transmission research.
        // No new research node, crafting gate, or progression prerequisite.
        new Chapter("rotation_principles", "mechanical_transmission", 1,
            "guidebook.quantumindustries.rotation_principles.title",
            "guidebook.quantumindustries.rotation_principles.subtitle",
            () -> new ItemStack(ModItems.MECHANICAL_SHAFT_BLOCK.get()),
            List.of(
                "guidebook.quantumindustries.rotation_principles.paragraph_0",
                "guidebook.quantumindustries.rotation_principles.paragraph_1",
                "guidebook.quantumindustries.rotation_principles.paragraph_2"
            ),
            "guidebook.quantumindustries.rotation_principles.operation"
        ),
        new Chapter("rotational_science", "mechanical_transmission", 1,
            "guidebook.quantumindustries.rotational_science.title",
            "guidebook.quantumindustries.rotational_science.subtitle",
            () -> new ItemStack(ModItems.IRON_FLYWHEEL.get()),
            List.of(
                "guidebook.quantumindustries.rotational_science.paragraph_0",
                "guidebook.quantumindustries.rotational_science.paragraph_1",
                "guidebook.quantumindustries.rotational_science.paragraph_2",
                "guidebook.quantumindustries.rotational_science.paragraph_3",
                "guidebook.quantumindustries.rotational_science.paragraph_4",
                "guidebook.quantumindustries.rotational_science.paragraph_5",
                "guidebook.quantumindustries.rotational_science.paragraph_6"
            ),
            "guidebook.quantumindustries.rotational_science.operation"
        ),
        new Chapter("water_moves_wheels", "hydraulic_power", 1,
            "guidebook.quantumindustries.water_moves_wheels.title",
            "guidebook.quantumindustries.water_moves_wheels.subtitle",
            () -> new ItemStack(ModItems.PRIMITIVE_WATER_WHEEL.get()),
            List.of("guidebook.quantumindustries.water_moves_wheels.paragraph_0",
                    "guidebook.quantumindustries.water_moves_wheels.paragraph_1",
                    "guidebook.quantumindustries.water_moves_wheels.paragraph_2",
                    "guidebook.quantumindustries.water_moves_wheels.paragraph_3"),
            "guidebook.quantumindustries.water_moves_wheels.operation"
        ),
        new Chapter("hydraulic_power", "hydraulic_power", 1,
            "guidebook.quantumindustries.hydraulic_power.title",
            "guidebook.quantumindustries.hydraulic_power.subtitle",
            () -> new ItemStack(ModItems.PRIMITIVE_WATER_WHEEL.get()),
            List.of(
                "guidebook.quantumindustries.hydraulic_power.paragraph_0",
                "guidebook.quantumindustries.hydraulic_power.paragraph_1",
                "guidebook.quantumindustries.hydraulic_power.paragraph_2"
            ),
            "guidebook.quantumindustries.hydraulic_power.operation"
        ),
        new Chapter("mineral_beneficiation", "mineral_beneficiation", 1,
            "guidebook.quantumindustries.mineral_beneficiation.title",
            "guidebook.quantumindustries.mineral_beneficiation.subtitle",
            () -> new ItemStack(ModItems.JAW_CRUSHER.get()),
            List.of(
                "guidebook.quantumindustries.mineral_beneficiation.paragraph_0",
                "guidebook.quantumindustries.mineral_beneficiation.paragraph_1"
            ),
            "guidebook.quantumindustries.mineral_beneficiation.operation"
        ),
        new Chapter("copper_wire", "copper_wire", 1,
            "guidebook.quantumindustries.copper_wire.title",
            "guidebook.quantumindustries.copper_wire.subtitle",
            () -> new ItemStack(ModItems.COPPER_WIRE.get()),
            List.of(
                "guidebook.quantumindustries.copper_wire.paragraph_0",
                "guidebook.quantumindustries.copper_wire.paragraph_1"
            ),
            "guidebook.quantumindustries.copper_wire.operation"
        ),
        new Chapter("manual_dynamo_design", "manual_dynamo_design", 1,
            "guidebook.quantumindustries.manual_dynamo_design.title",
            "guidebook.quantumindustries.manual_dynamo_design.subtitle",
            () -> new ItemStack(ModItems.MANUAL_DYNAMO.get()),
            List.of(
                "guidebook.quantumindustries.manual_dynamo_design.paragraph_0",
                "guidebook.quantumindustries.manual_dynamo_design.paragraph_1"
            ),
            "guidebook.quantumindustries.manual_dynamo_design.operation"
        ),
        new Chapter("scientific_analyzer_tier_2", "scientific_analyzer_tier_2", 1,
            "guidebook.quantumindustries.scientific_analyzer_tier_2.title",
            "guidebook.quantumindustries.scientific_analyzer_tier_2.subtitle",
            () -> new ItemStack(ModItems.SCIENTIFIC_ANALYZER.get()),
            List.of(
                "guidebook.quantumindustries.scientific_analyzer_tier_2.paragraph_0",
                "guidebook.quantumindustries.scientific_analyzer_tier_2.paragraph_1",
                "guidebook.quantumindustries.scientific_analyzer_tier_2.paragraph_2"
            ),
            "guidebook.quantumindustries.scientific_analyzer_tier_2.operation"
        ),
        new Chapter("atomic_characterization", "atomic_characterization", 4,
            "guidebook.quantumindustries.atomic_characterization.title",
            "guidebook.quantumindustries.atomic_characterization.subtitle",
            () -> new ItemStack(ModItems.MATERIAL_BLUEPRINT.get()),
            List.of(
                "guidebook.quantumindustries.atomic_characterization.paragraph_0",
                "guidebook.quantumindustries.atomic_characterization.paragraph_1",
                "guidebook.quantumindustries.atomic_characterization.paragraph_2"
            ),
            "guidebook.quantumindustries.atomic_characterization.operation"
        ),
        machine("compact_gearbox", "mechanical_transmission", 1, () -> new ItemStack(ModItems.COMPACT_GEARBOX.get()), "metal_sheets"),
        machine("mechanical_conveyor", "mechanical_transmission", 1, () -> new ItemStack(ModItems.MECHANICAL_CONVEYOR.get()), "metal_sheets"),
        machine("gravity_winch", "mechanical_energy_storage", 1, () -> new ItemStack(ModItems.GRAVITY_WINCH.get())),
        machine("mainspring_drum", "mechanical_energy_storage", 1, () -> new ItemStack(ModItems.MAINSPRING_DRUM.get())),
        machine("permanent_magnet", "basic_magnetism", 1, () -> new ItemStack(ModItems.PERMANENT_MAGNET.get())),
        machine("stone_mill", null, 1, () -> new ItemStack(ModItems.STONE_MILL.get())),
        machine("wind_turbine", null, 1, () -> new ItemStack(ModItems.WIND_TURBINE.get())),
        machine("mechanical_harvester", null, 1, () -> new ItemStack(ModItems.MECHANICAL_HARVESTER.get())),
        machine("sorting_turntable", null, 1, () -> new ItemStack(ModItems.SORTING_TURNTABLE.get())),
        new Chapter("mining_winch", null, 1,
            "guidebook.quantumindustries.mining_winch.title",
            "guidebook.quantumindustries.mining_winch.subtitle",
            () -> new ItemStack(ModItems.MINING_WINCH.get()),
            List.of(
                "guidebook.quantumindustries.mining_winch.paragraph_0",
                "guidebook.quantumindustries.mining_winch.paragraph_1",
                "guidebook.quantumindustries.mining_winch.paragraph_2"
            ),
            "guidebook.quantumindustries.mining_winch.operation"
        ),
        machine("freight_lift", null, 1, () -> new ItemStack(ModItems.FREIGHT_LIFT.get())),
        machine("batch_scale", null, 1, () -> new ItemStack(ModItems.BATCH_SCALE.get())),
        machine("screw_press", null, 1, () -> new ItemStack(ModItems.SCREW_PRESS.get())),
        machine("manual_grain_mill", "material_observation", 1, () -> new ItemStack(ModItems.MANUAL_GRAIN_MILL.get())),
        machine("small_cogwheel", "mechanical_transmission", 1, () -> new ItemStack(ModItems.SMALL_COGWHEEL.get())),
        machine("large_cogwheel", "mechanical_transmission", 1, () -> new ItemStack(ModItems.LARGE_COGWHEEL.get())),
        machine("iron_flywheel", "mechanical_transmission", 1, () -> new ItemStack(ModItems.IRON_FLYWHEEL.get())),
        machine("mechanical_pulley", "mechanical_transmission", 1, () -> new ItemStack(ModItems.MECHANICAL_PULLEY.get())),
        machine("drive_belt", "mechanical_transmission", 1, () -> new ItemStack(ModItems.DRIVE_BELT.get())),
        machine("medium_water_wheel", "hydraulic_power", 1, () -> new ItemStack(ModItems.MEDIUM_WATER_WHEEL.get())),
        machine("large_water_wheel", "hydraulic_power", 1, () -> new ItemStack(ModItems.LARGE_WATER_WHEEL.get())),
        machine("energy_inspection_goggles", "conductivity", 1, () -> new ItemStack(ModItems.ENERGY_INSPECTION_GOGGLES.get())),
        new Chapter("galvanic_storage", "galvanic_storage", 2,
            "guidebook.quantumindustries.galvanic_storage.title",
            "guidebook.quantumindustries.galvanic_storage.subtitle",
            () -> new ItemStack(ModItems.LEAD_ACID_ACCUMULATOR.get()),
            List.of(
                "guidebook.quantumindustries.galvanic_storage.paragraph_0",
                "guidebook.quantumindustries.galvanic_storage.paragraph_1"
            ),
            "guidebook.quantumindustries.galvanic_storage.operation"
        ),
        new Chapter("load_protection", "load_protection", 2,
            "guidebook.quantumindustries.load_protection.title",
            "guidebook.quantumindustries.load_protection.subtitle",
            () -> new ItemStack(ModItems.LOAD_RELAY.get()),
            List.of(
                "guidebook.quantumindustries.load_protection.paragraph_0",
                "guidebook.quantumindustries.load_protection.paragraph_1"
            ),
            "guidebook.quantumindustries.load_protection.operation"
        ),
        new Chapter("thermal_annealing", "thermal_annealing", 2,
            "guidebook.quantumindustries.thermal_annealing.title",
            "guidebook.quantumindustries.thermal_annealing.subtitle",
            () -> new ItemStack(ModItems.BELLOWS_BRAZIER.get()),
            List.of(
                "guidebook.quantumindustries.thermal_annealing.paragraph_0",
                "guidebook.quantumindustries.thermal_annealing.paragraph_1"
            ),
            "guidebook.quantumindustries.thermal_annealing.operation"
        ),
        new Chapter("wire_drawing", "wire_drawing", 2,
            "guidebook.quantumindustries.wire_drawing.title",
            "guidebook.quantumindustries.wire_drawing.subtitle",
            () -> new ItemStack(ModItems.WIRE_DRAWING_BENCH.get()),
            List.of(
                "guidebook.quantumindustries.wire_drawing.paragraph_0",
                "guidebook.quantumindustries.wire_drawing.paragraph_1"
            ),
            "guidebook.quantumindustries.wire_drawing.operation"
        ),
        new Chapter("electromechanical_forming", "electromechanical_forming", 2,
            "guidebook.quantumindustries.electromechanical_forming.title",
            "guidebook.quantumindustries.electromechanical_forming.subtitle",
            () -> new ItemStack(ModItems.ELECTROMECHANICAL_PRESS.get()),
            List.of(
                "guidebook.quantumindustries.electromechanical_forming.paragraph_0",
                "guidebook.quantumindustries.electromechanical_forming.paragraph_1"
            ),
            "guidebook.quantumindustries.electromechanical_forming.operation"
        ),
        new Chapter("electric_sawmill", "electric_wood_processing", 2,
            "guidebook.quantumindustries.electric_sawmill.title", "guidebook.quantumindustries.electric_sawmill.subtitle",
            () -> new ItemStack(ModItems.ELECTRIC_SAWMILL.get()), List.of("guidebook.quantumindustries.electric_sawmill.paragraph_0", "guidebook.quantumindustries.electric_sawmill.paragraph_1"), "guidebook.quantumindustries.electric_sawmill.operation"),
        new Chapter("electric_alloy_smelting", "electric_alloy_smelting", 2,
            "guidebook.quantumindustries.electric_alloy_smelting.title",
            "guidebook.quantumindustries.electric_alloy_smelting.subtitle",
            () -> new ItemStack(ModItems.ELECTRIC_ALLOY_SMELTER.get()),
            List.of(
                "guidebook.quantumindustries.electric_alloy_smelting.paragraph_0",
                "guidebook.quantumindustries.electric_alloy_smelting.paragraph_1"
            ),
            "guidebook.quantumindustries.electric_alloy_smelting.operation"
        ),
        new Chapter("fluid_hydrostatics", "fluid_hydrostatics", 2,
            "guidebook.quantumindustries.fluid_hydrostatics.title",
            "guidebook.quantumindustries.fluid_hydrostatics.subtitle",
            () -> new ItemStack(ModItems.SETTLING_VAT.get()),
            List.of(
                "guidebook.quantumindustries.fluid_hydrostatics.paragraph_0",
                "guidebook.quantumindustries.fluid_hydrostatics.paragraph_1"
            ),
            "guidebook.quantumindustries.fluid_hydrostatics.operation"
        ),
        new Chapter("pneumatic_transport", "pneumatic_transport", 2,
            "guidebook.quantumindustries.pneumatic_transport.title",
            "guidebook.quantumindustries.pneumatic_transport.subtitle",
            () -> new ItemStack(ModItems.PNEUMATIC_TUBE.get()),
            List.of(
                "guidebook.quantumindustries.pneumatic_transport.paragraph_0",
                "guidebook.quantumindustries.pneumatic_transport.paragraph_1"
            ),
            "guidebook.quantumindustries.pneumatic_transport.operation"
        ),
        // Optional readings follow study completion; the recipe gates use research alone.
        chapter("electric_charges", "conductivity", 1, () -> new ItemStack(Items.REDSTONE)),
        chapter("current_and_resistance", "copper_wire", 1, () -> new ItemStack(Items.COPPER_INGOT)),
        chapter("temperature_thermal_equilibrium", "thermal_annealing", 2, () -> new ItemStack(Items.COAL)),
        chapter("heat_thermal_capacity", "heat_transfer", 2, () -> new ItemStack(ModItems.REFRACTORY_BRICK.get())),
        chapter("first_law_thermodynamics", "heat_transfer", 2, () -> new ItemStack(Items.BOOK)),
        chapter("ohms_law", "electromagnetic_induction", 2, () -> new ItemStack(Items.REDSTONE)),
        chapter("electrical_power", "electromagnetic_induction", 2, () -> new ItemStack(Items.COMPARATOR)),
        chapter("joule_effect", "joule_heating", 2, () -> new ItemStack(Items.FURNACE)),
        chapter("energy_conversions", "electromagnetic_induction", 2, () -> new ItemStack(Items.COMPASS)),
        machine("electric_furnace", "joule_heating", 2, () -> new ItemStack(ModItems.ELECTRIC_FURNACE.get())),
        machine("electrical_network_analyzer", "load_protection", 2, () -> new ItemStack(ModItems.ELECTRICAL_NETWORK_ANALYZER.get())),
        machine("industrial_circuit_switch", "load_protection", 2, () -> new ItemStack(ModItems.INDUSTRIAL_CIRCUIT_SWITCH.get())),
        machine("laminated_iron_core", "electromagnetic_excitation", 2, () -> new ItemStack(ModItems.LAMINATED_IRON_CORE.get())),
        machine("excitation_coil", "electromagnetic_excitation", 2, () -> new ItemStack(ModItems.EXCITATION_COIL.get())),
        machine("electromagnetic_rotor", "electromagnetic_excitation", 2, () -> new ItemStack(ModItems.ELECTROMAGNETIC_ROTOR.get())),
        machine("generator_stator", "electromagnetic_excitation", 2, () -> new ItemStack(ModItems.GENERATOR_STATOR.get())),
        machine("primitive_rectifier", "alternating_current", 2, () -> new ItemStack(ModItems.PRIMITIVE_RECTIFIER.get())),
        machine("voltage_regulator", "alternating_current", 2, () -> new ItemStack(ModItems.VOLTAGE_REGULATOR.get())),
        machine("electromagnetic_generator", "industrial_generation", 2, () -> new ItemStack(ModItems.ELECTROMAGNETIC_GENERATOR.get())),
        machine("electric_motor", "electromechanical_forming", 2, () -> new ItemStack(ModItems.ELECTRIC_MOTOR.get())),
        chapter("industrial_transport_systems", "fluid_hydrostatics", 2, () -> new ItemStack(ModItems.FLUID_PIPE.get())),
        chapter("item_transport", "pneumatic_transport", 2, () -> new ItemStack(ModItems.PNEUMATIC_TUBE.get())),
        chapter("liquid_transport", "fluid_hydrostatics", 2, () -> new ItemStack(ModItems.FLUID_PIPE.get())),
        chapter("gas_transport", "industrial_gas_transport", 2, () -> new ItemStack(ModItems.GAS_TRANSPORTER.get())),
        chapter("energy_transport", "electromagnetic_induction", 2, () -> new ItemStack(ModItems.COPPER_BUSBAR.get())),
        machine("steam_boiler", "fluid_hydrostatics", 2, () -> new ItemStack(ModItems.STEAM_BOILER.get()), "thermal_annealing"),
        machine("steam_engine", "fluid_hydrostatics", 2, () -> new ItemStack(ModItems.STEAM_ENGINE.get()), "thermal_annealing"),
        chapter("steam_distribution", "industrial_gas_transport", 2, () -> new ItemStack(ModItems.STEAM_ENGINE.get())),
        machine("thermal_generator", "electric_alloy_smelting", 2, () -> new ItemStack(ModItems.THERMAL_GENERATOR.get())),
        machine("thermoelectric_generator", "electric_alloy_smelting", 2, () -> new ItemStack(ModItems.THERMOELECTRIC_GENERATOR.get())),
        machine("precision_lathe", null, 2, () -> new ItemStack(ModItems.PRECISION_LATHE.get())),
        machine("atmospheric_collector", null, 2, () -> new ItemStack(ModItems.ATMOSPHERIC_COLLECTOR.get())),
        machine("air_compressor", null, 2, () -> new ItemStack(ModItems.AIR_COMPRESSOR.get())),
        machine("heat_exchanger", null, 2, () -> new ItemStack(ModItems.HEAT_EXCHANGER.get())),
        machine("cryogenic_column", null, 2, () -> new ItemStack(ModItems.CRYOGENIC_COLUMN.get())),
        machine("electrolytic_cell", null, 2, () -> new ItemStack(ModItems.ELECTROLYTIC_CELL.get())),
        machine("material_analyzer", null, 3, () -> new ItemStack(ModItems.MATERIAL_ANALYZER.get())),
        machine("matter_decomposer", null, 3, () -> new ItemStack(ModItems.MATTER_DECOMPOSER.get())),
        machine("atomic_bank", null, 3, () -> new ItemStack(ModItems.ATOMIC_BANK.get())),
        machine("matter_assembler", null, 3, () -> new ItemStack(ModItems.MATTER_ASSEMBLER.get())),
        machine("induction_crucible", null, 3, () -> new ItemStack(ModItems.INDUCTION_CRUCIBLE.get())),
        machine("circuit_engraver", null, 3, () -> new ItemStack(ModItems.CIRCUIT_ENGRAVER.get())),
        machine("data_bus", null, 4, () -> new ItemStack(ModItems.DATA_BUS.get())),
        machine("quantum_computer", null, 4, () -> new ItemStack(ModItems.QUANTUM_COMPUTER.get())),
        machine("resonance_pylon", null, 4, () -> new ItemStack(ModItems.RESONANCE_PYLON.get())),
        machine("origin_beacon", null, 4, () -> new ItemStack(ModItems.ORIGIN_BEACON.get())),
        machine("return_station", null, 4, () -> new ItemStack(ModItems.RETURN_STATION.get())),
        machine("return_antenna", null, 4, () -> new ItemStack(ModItems.RETURN_ANTENNA.get())),
        machine("calibration_chamber", null, 4, () -> new ItemStack(ModItems.CALIBRATION_CHAMBER.get())),
        machine("cabinet_console", null, 4, () -> new ItemStack(ModItems.CABINET_CONSOLE.get())),
        machine("construction_dock", null, 4, () -> new ItemStack(ModItems.CONSTRUCTION_DOCK.get())),
        machine("stock_reader", null, 4, () -> new ItemStack(ModItems.STOCK_READER.get())),
        machine("dispatch_yard", null, 4, () -> new ItemStack(ModItems.DISPATCH_YARD.get())),
        machine("core_reactor", null, 4, () -> new ItemStack(ModItems.CORE_REACTOR.get())),
        machine("crystal_reactor", null, 4, () -> new ItemStack(ModItems.CRYSTAL_REACTOR.get())),
        machine("geothermal_plant", null, 4, () -> new ItemStack(ModItems.GEOTHERMAL_PLANT.get())),
        machine("sorption_column", null, 4, () -> new ItemStack(ModItems.SORPTION_COLUMN.get())),
        machine("synchrotron", null, 4, () -> new ItemStack(ModItems.SYNCHROTRON.get())),
        machine("positron_trap", null, 4, () -> new ItemStack(ModItems.POSITRON_TRAP.get())),
        machine("fission_plant", null, 4, () -> new ItemStack(ModItems.FISSION_PLANT.get())),
        machine("calibrated_panel", null, 4, () -> new ItemStack(ModItems.CALIBRATED_PANEL.get())),
        machine("matrioshka_brain", null, 4, () -> new ItemStack(ModItems.MATRIOSHKA_BRAIN.get())),
        machine("phase_bracer", null, 4, () -> new ItemStack(ModItems.PHASE_BRACER.get())),
        machine("reconstruction_chamber", null, 4, () -> new ItemStack(ModItems.RECONSTRUCTION_CHAMBER.get())),
        machine("quantum_chestplate", null, 4, () -> new ItemStack(ModItems.QUANTUM_CHESTPLATE.get())),
        machine("precision_line", null, 4, () -> new ItemStack(ModItems.PRECISION_LINE.get())),
        machine("nanite_cell", null, 4, () -> new ItemStack(ModItems.NANITE_CELL.get())),
        machine("isotope_cascade", null, 4, () -> new ItemStack(ModItems.ISOTOPE_CASCADE.get())),
        machine("helium3_cylinder", null, 4, () -> new ItemStack(ModItems.HELIUM3_CYLINDER.get())),
        machine("fusion_plant", null, 4, () -> new ItemStack(ModItems.FUSION_PLANT.get())),
        machine("biomass_vat", "fluid_hydrostatics", 2, () -> new ItemStack(ModItems.BIOMASS_VAT.get())),
        machine("biofuel_generator", "electromagnetic_induction", 2, () -> new ItemStack(ModItems.BIOFUEL_GENERATOR.get())),
        machine("hydro_turbine", null, 2, () -> new ItemStack(ModItems.HYDRO_TURBINE.get())),
        machine("thermal_generator", "electric_alloy_smelting", 2, () -> new ItemStack(ModItems.THERMAL_GENERATOR.get())),
        machine("combustion_generator", "electromagnetic_induction", 2, () -> new ItemStack(ModItems.COMBUSTION_GENERATOR.get())),
        machine("voltaic_pile", "galvanic_storage", 2, () -> br.com.quantumindustries.item.VoltaicPileItem.withEnergy(
                br.com.quantumindustries.energy.VoltaicCharge.CAPACITY)),
        machine("peristaltic_pump", "peristaltic_mechanics", 2, () -> new ItemStack(ModItems.PERISTALTIC_PUMP.get())),
        machine("submersible_pump", "peristaltic_mechanics", 2, () -> new ItemStack(ModItems.SUBMERSIBLE_PUMP.get())),
        machine("piezo_switch", "piezoelectricity", 2, () -> new ItemStack(ModItems.PIEZO_SWITCH.get())),
        machine("bellows_ejector", "pneumatic_transport", 2, () -> new ItemStack(ModItems.BELLOWS_EJECTOR.get())),
        machine("gravitational_sorter", "pneumatic_transport", 2, () -> new ItemStack(ModItems.GRAVITATIONAL_SORTER.get())),
        machine("fluid_pipe", "fluid_hydrostatics", 2, () -> new ItemStack(ModItems.FLUID_PIPE.get())),
        machine("glass_pipe", "fluid_hydrostatics", 2, () -> new ItemStack(ModItems.GLASS_PIPE.get())),
        new Chapter("chemical_leaching", "chemical_leaching", 2,
            "guidebook.quantumindustries.chemical_leaching.title",
            "guidebook.quantumindustries.chemical_leaching.subtitle",
            () -> new ItemStack(ModItems.PHOSPHATE_FERTILIZER.get()),
            List.of(
                "guidebook.quantumindustries.chemical_leaching.paragraph_0",
                "guidebook.quantumindustries.chemical_leaching.paragraph_1"
            ),
            "guidebook.quantumindustries.chemical_leaching.operation"
        )
    );

    static {
        for (Chapter chapter : CHAPTERS) {
            for (String required : chapter.requiredStudies()) {
                Study study = ResearchCatalog.find(ResearchCatalog.identifier(required));
                if (study == null) {
                    throw new IllegalStateException("Study key '" + required + "' not found in ResearchCatalog");
                }
            }
        }
    }

    private static Chapter machine(String id, String study, int era, Supplier<ItemStack> icon, String... additional) {
        return chapter(id, study, era, icon, additional);
    }

    private static Chapter chapter(String id, String study, int era, Supplier<ItemStack> icon, String... additional) {
        String prefix = "guidebook.quantumindustries." + id + ".";
        return new Chapter(id, study, era, prefix + "title", prefix + "subtitle", icon,
                List.of(prefix + "paragraph_0", prefix + "paragraph_1"), prefix + "operation", List.of(additional));
    }

    private GuidebookCatalog() {}

    public static Chapter introVault() { return INTRO_VAULT; }
    public static List<Chapter> chapters() { return CHAPTERS; }
}
