package br.com.quantumindustries.engineering;

import br.com.quantumindustries.research.GuidebookCatalog;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

public final class TechnologyCatalog {
    public enum Family { MECHANICS, STORAGE, ELECTRICITY, HEAT, METALLURGY, MINERALS, LOGISTICS, HYDRAULICS, SCIENCE, PERSONAL, PRODUCTS }
    public enum Relation {
        MOTION(0xFFD78A4D), POWER(0xFFEBCD59), ITEM(0xFF56B987), FLUID(0xFF5CA9EA),
        GAS(0xFFA380D3), HEAT(0xFFE57769), CONVERSION(0xFF62C7C8), CRAFT(0xFFACB5BC),
        PROCESS(0xFF73C9A3), ALTERNATIVE(0xFFB0A2D1), CHARGE(0xFFEBCD59),
        DISCHARGE(0xFFE2AD69), ENVIRONMENT(0xFFE57769), DATA(0xFF77D9E0);
        private final int color;
        Relation(int color) { this.color = color; }
        public int color() { return color; }
    }

    public record Node(Identifier item, Family family, int era, String chapter) {
        public ItemStack stack() {
            return BuiltInRegistries.ITEM.getOptional(item).orElseThrow(() -> new IllegalArgumentException("Unknown technology item " + item)).getDefaultInstance();
        }

        public EngineeringSimulation.Support support() {
            return stack().getItem() instanceof BlockItem item
                    ? EngineeringSimulation.support(item.getBlock().defaultBlockState())
                    : EngineeringSimulation.Support.NONE;
        }

        public Identifier placeableBlock() {
            if (!(stack().getItem() instanceof BlockItem blockItem)
                    || !EngineeringCatalog.canPlace(blockItem.getBlock().defaultBlockState())) return null;
            return BuiltInRegistries.BLOCK.getKey(blockItem.getBlock());
        }
    }

    public record Edge(Identifier from, Identifier to, Relation relation) {}
    public enum ChainKind { FLOW, PRODUCTION }
    public record Chain(String id, ChainKind kind, List<Identifier> steps) {}

    public static final Map<Identifier, Node> NODES;
    public static final List<Edge> EDGES;
    public static final List<Chain> CHAINS;

    static {
        var nodes = new LinkedHashMap<Identifier, Node>();
        group(nodes, Family.MECHANICS, 1, "primitive_water_wheel:hydraulic_power", "medium_water_wheel", "large_water_wheel",
                "mechanical_shaft_block:mechanical_transmission", "compact_gearbox", "small_cogwheel", "large_cogwheel",
                "mechanical_pulley", "drive_belt", "mechanical_sawmill:rotational_science", "manual_grain_mill",
                "stone_mill", "screw_press", "mechanical_harvester", "wind_turbine",
                "mining_winch", "mine_trestle:mining_winch", "mine_rail:mining_winch");
        group(nodes, Family.STORAGE, 1, "gravity_winch", "mainspring_drum", "iron_flywheel");
        group(nodes, Family.STORAGE, 2, "lead_acid_accumulator:electrical_power", "grid_battery:electrical_power");
        group(nodes, Family.ELECTRICITY, 1, "manual_dynamo:manual_dynamo_design");
        group(nodes, Family.ELECTRICITY, 2, "copper_busbar:energy_transport", "insulated_conduit:energy_transport", "high_voltage_cable:energy_transport",
                "electromagnetic_generator", "electric_motor", "electric_sawmill", "industrial_circuit_switch", "load_relay:load_protection",
                "voltaic_pile", "piezo_switch");
        group(nodes, Family.HEAT, 2, "thermal_generator", "thermoelectric_generator", "combustion_generator", "biomass_vat", "biofuel_generator", "steam_boiler", "steam_engine", "electric_furnace", "bellows_brazier:thermal_annealing", "refractory_pipe:-", "closed_refractory_pipe:-");
        group(nodes, Family.METALLURGY, 1, "forming_bench:manual_forming", "bellows_alloy_kiln:alloy_metallurgy");
        group(nodes, Family.METALLURGY, 2, "electromechanical_press:electromechanical_forming",
                "electric_alloy_smelter:electric_alloy_smelting", "wire_drawing_bench:wire_drawing");
        group(nodes, Family.MINERALS, 1, "jaw_crusher:mineral_beneficiation", "prospecting_compass");
        group(nodes, Family.MINERALS, 2, "settling_vat:chemical_leaching");
        group(nodes, Family.LOGISTICS, 1, "mechanical_conveyor");
        group(nodes, Family.LOGISTICS, 2, "pneumatic_tube:pneumatic_transport", "bellows_ejector", "gravitational_sorter", "gas_pipe:gas_transport");
        group(nodes, Family.HYDRAULICS, 2, "peristaltic_pump", "submersible_pump", "fluid_pipe", "glass_pipe",
                "water_intake:hydro_turbine", "penstock:hydro_turbine", "hydro_turbine", "hydro_generator:hydro_turbine", "filling_pump:hydro_turbine");
        group(nodes, Family.SCIENCE, 1, "empirical_assay_bench:material_observation", "energy_inspection_goggles", "scientific_analyzer_tier_1:engineering_bench");
        group(nodes, Family.SCIENCE, 2, "scientific_analyzer:scientific_analyzer_tier_2", "electrical_network_analyzer");
        group(nodes, Family.PERSONAL, 1, "mining_hammer", "mechanical_excavator", "mechanical_scythe", "portable_saw", "mining_helmet", "modular_backpack", "portable_workbench");
        group(nodes, Family.PRODUCTS, 1, "copper_wire:copper_wire", "copper_coil:-", "copper_sheet:-", "bronze_ingot:-", "tin_ingot:-", "flour:-",
                "minecraft/oak_log:-", "minecraft/oak_planks:-", "minecraft/wheat:-", "minecraft/copper_ingot:-",
                "minecraft/ice:-", "minecraft/magma_block:-");
        group(nodes, Family.PRODUCTS, 1, "minecraft/sunflower:-", "oilseed_meal:-", "plant_grease:-",
                "quartz_grit:-", "fiber_filter:-", "minecraft/quartz:-", "minecraft/paper:-");
        group(nodes, Family.METALLURGY, 2, "precision_lathe", "electrolytic_cell");
        group(nodes, Family.SCIENCE, 2, "atmospheric_collector", "air_compressor", "heat_exchanger", "cryogenic_column",
                "reflux_head:cryogenic_column");
        group(nodes, Family.PRODUCTS, 2, "copper_impeller:-", "polished_lens:-", "silicon_wafer:-", "copper_solution:-",
                "empty_cylinder:-", "oxygen_cylinder:-", "nitrogen_cylinder:-",
                "cinder_crystal:-", "echo_condensate:-", "cooled_wafer:-",
                "filtered_air:-", "compressed_air:-", "liquid_air:-",
                "filtered_cinder:-", "compressed_cinder:-", "liquid_cinder:-",
                "filtered_echo:-", "compressed_echo:-", "liquid_echo:-");
        group(nodes, Family.SCIENCE, 3, "material_analyzer", "matter_decomposer", "atomic_bank", "matter_assembler");
        group(nodes, Family.PRODUCTS, 3, "material_blueprint:-", "analysis_film:-", "element_cell:-", "minecraft/diamond:-",
                "graphite_dust:-", "minecraft/iron_ingot:-");
        group(nodes, Family.METALLURGY, 3, "induction_crucible");
        group(nodes, Family.SCIENCE, 3, "circuit_engraver");
        group(nodes, Family.SCIENCE, 4, "quantum_computer");
        group(nodes, Family.LOGISTICS, 4, "data_bus");
        group(nodes, Family.PRODUCTS, 2, "bronze_gear:-");
        group(nodes, Family.PRODUCTS, 3, "etched_processor:-", "phase_chip:-", "cinder_prism:-");
        group(nodes, Family.PRODUCTS, 4, "phase_rotor:-", "stellar_compass:-");
        group(nodes, Family.SCIENCE, 4, "origin_beacon", "resonance_pylon");
        group(nodes, Family.PRODUCTS, 4, "origin_star:-");
        group(nodes, Family.SCIENCE, 4, "return_station", "return_antenna");
        group(nodes, Family.PRODUCTS, 4, "transmission_drive:-", "orbital_plan:-");
        group(nodes, Family.SCIENCE, 4, "calibration_chamber", "cabinet_console");
        group(nodes, Family.LOGISTICS, 4, "construction_dock", "fe_inlet:cabinet_console", "cryogenic_inlet:cabinet_console",
                "material_inlet:cabinet_console", "material_outlet:cabinet_console",
                "invar_frame:cabinet_console", "chamber_glass:cabinet_console", "memory_rack:cabinet_console",
                "cooling_fin:cabinet_console", "data_socket:cabinet_console",
                "optical_cradle:cabinet_console");
        group(nodes, Family.PRODUCTS, 4, "optical_capsule:-", "raw_core:-", "calibrated_core:-", "control_case:-");
        group(nodes, Family.LOGISTICS, 4, "stock_reader");
        group(nodes, Family.LOGISTICS, 4, "dispatch_yard", "gantry_rail:dispatch_yard", "gantry_trolley:dispatch_yard", "dispatch_track:dispatch_yard");
        group(nodes, Family.ELECTRICITY, 4, "core_reactor", "fe_outlet:core_reactor");
        group(nodes, Family.HEAT, 4, "kiln_casing:core_reactor", "containment_band:core_reactor",
                "pulse_window:core_reactor", "converter_core:core_reactor",
                "water_inlet:core_reactor", "core_charge:core_reactor",
                "spent_matrix:core_reactor");
        group(nodes, Family.ELECTRICITY, 4, "crystal_reactor", "resonant_strut:crystal_reactor", "prism_head:crystal_reactor");
        group(nodes, Family.ELECTRICITY, 4, "geothermal_plant");
        group(nodes, Family.SCIENCE, 4, "sorption_column", "sorption_bed:sorption_column", "fraction_head:sorption_column",
                "chorus_sample:sorption_column", "enderin_vial:sorption_column");
        group(nodes, Family.SCIENCE, 4, "synchrotron", "beam_monitor:synchrotron", "pulse_guide:synchrotron",
                "bend_magnet:synchrotron", "rf_cavity:synchrotron",
                "pulse_chamber:synchrotron", "mineral_cartridge:synchrotron",
                "pulse_witness:synchrotron");
        group(nodes, Family.SCIENCE, 4, "positron_trap", "vacuum_cell:positron_trap", "trap_solenoid:positron_trap",
                "trap_electrode:positron_trap", "pair_target:positron_trap",
                "gamma_detector:positron_trap", "characterized_chip:positron_trap");
        group(nodes, Family.PERSONAL, 4, "setup_recorder:positron_trap");
        group(nodes, Family.SCIENCE, 4, "graduated_liner:positron_trap");
        group(nodes, Family.METALLURGY, 4, "precision_line");
        group(nodes, Family.PRODUCTS, 4, "ceramic_slug:precision_line");
        group(nodes, Family.ELECTRICITY, 4, "fission_plant");
        group(nodes, Family.HEAT, 4, "steam_drum:fission_plant", "turbine_stage:fission_plant",
                "steam_return:fission_plant", "fuel_channel:fission_plant",
                "dry_cask:fission_plant", "fuel_bundle:fission_plant",
                "spent_bundle:fission_plant", "uranium_ingot:fission_plant");
        group(nodes, Family.SCIENCE, 4, "panel_blank:calibrated_panel", "panel_pack:calibrated_panel",
                "calibrated_panel");
        group(nodes, Family.SCIENCE, 4, "matrioshka_brain", "orbital_receiver:matrioshka_brain",
                "orbital_truss:matrioshka_brain", "light_bus:matrioshka_brain",
                "heat_loop:matrioshka_brain", "orbital_radiator:matrioshka_brain",
                "radiator_vane:matrioshka_brain",
                "orbital_processor:matrioshka_brain",
                "collector_wing:matrioshka_brain",
                "coordinator_core:matrioshka_brain",
                "coolant_return:matrioshka_brain", "orbital_board:matrioshka_brain");
        group(nodes, Family.SCIENCE, 4, "reconstruction_chamber", "phase_coil:reconstruction_chamber",
                "echo_emitter:reconstruction_chamber",
                "return_pad:reconstruction_chamber",
                "echo_matrix:reconstruction_chamber");
        group(nodes, Family.PERSONAL, 4, "phase_bracer", "quantum_chestplate", "quantum_weave:quantum_chestplate",
                "quantum_helmet:quantum_chestplate",
                "quantum_leggings:quantum_chestplate",
                "quantum_boots:quantum_chestplate");
        group(nodes, Family.METALLURGY, 4, "indexing_bed:precision_line", "bonding_head:precision_line",
                "acoustic_probe:precision_line", "alloy_sleeve:precision_line",
                "invar_ingot:precision_line", "refractory_brick:precision_line");
        group(nodes, Family.PERSONAL, 4, "nanite_cell", "graphene_foil:nanite_cell", "nanite_seed:nanite_cell");
        group(nodes, Family.SCIENCE, 4, "isotope_cascade", "mass_stage:isotope_cascade", "wind_collector:isotope_cascade",
                "deuterium_cylinder:isotope_cascade", "helium3_cylinder");
        group(nodes, Family.ELECTRICITY, 4, "fusion_plant", "plasma_wall:fusion_plant", "toroidal_coil:fusion_plant",
                "tokamak_solenoid:fusion_plant", "particle_converter:fusion_plant");
        group(nodes, Family.PRODUCTS, 4, "helium4_cylinder:fusion_plant");
        NODES = java.util.Collections.unmodifiableMap(nodes);

        var edges = new ArrayList<Edge>();
        link(edges, Relation.CRAFT, "orbital_board>fusion_plant", "coordinator_core>fusion_plant",
                "characterized_chip>fusion_plant", "mass_stage>particle_converter",
                "bend_magnet>tokamak_solenoid", "rf_cavity>particle_converter");
        link(edges, Relation.ENVIRONMENT, "toroidal_coil>fusion_plant", "tokamak_solenoid>fusion_plant",
                "plasma_wall>fusion_plant", "particle_converter>fusion_plant",
                "cooling_fin>fusion_plant");
        link(edges, Relation.POWER, "fe_inlet>fusion_plant", "fusion_plant>fe_outlet");
        link(edges, Relation.GAS, "cryogenic_inlet>fusion_plant", "deuterium_cylinder>fusion_plant",
                "helium3_cylinder>fusion_plant");
        link(edges, Relation.PROCESS, "fusion_plant>helium4_cylinder", "fusion_plant>empty_cylinder");
        link(edges, Relation.CRAFT, "calibrated_panel>wind_collector", "mass_stage>isotope_cascade",
                "phase_chip>isotope_cascade");
        link(edges, Relation.ENVIRONMENT, "wind_collector>isotope_cascade", "cooling_fin>isotope_cascade");
        link(edges, Relation.FLUID, "water_inlet>isotope_cascade");
        link(edges, Relation.GAS, "cryogenic_inlet>isotope_cascade");
        link(edges, Relation.POWER, "fe_inlet>isotope_cascade");
        link(edges, Relation.ITEM, "empty_cylinder>isotope_cascade");
        link(edges, Relation.PROCESS, "isotope_cascade>deuterium_cylinder", "isotope_cascade>helium3_cylinder");
        link(edges, Relation.PROCESS, "uranium_ingot>induction_crucible", "refractory_brick>induction_crucible",
                "induction_crucible>ceramic_slug", "ceramic_slug>precision_line",
                "invar_ingot>precision_lathe", "precision_lathe>alloy_sleeve",
                "alloy_sleeve>precision_line", "graphite_dust>electrolytic_cell",
                "electrolytic_cell>graphene_foil", "orbital_board>circuit_engraver",
                "circuit_engraver>nanite_seed", "graphene_foil>precision_line",
                "nanite_seed>precision_line", "precision_line>nanite_cell");
        link(edges, Relation.ITEM, "nanite_cell>quantum_chestplate");
        link(edges, Relation.POWER, "fe_inlet>precision_line");
        link(edges, Relation.GAS, "cryogenic_inlet>precision_line");
        link(edges, Relation.ENVIRONMENT, "indexing_bed>precision_line", "bonding_head>precision_line",
                "acoustic_probe>precision_line", "cooling_fin>precision_line");
        link(edges, Relation.CRAFT, "phase_chip>phase_bracer", "enderin_vial>phase_bracer", "enderin_vial>echo_matrix",
                "orbital_board>quantum_weave", "phase_bracer>quantum_chestplate",
                "quantum_weave>quantum_chestplate", "quantum_weave>quantum_helmet",
                "quantum_weave>quantum_leggings", "quantum_weave>quantum_boots",
                "orbital_board>reconstruction_chamber");
        link(edges, Relation.PROCESS, "echo_matrix>reconstruction_chamber");
        link(edges, Relation.GAS, "cryogenic_inlet>reconstruction_chamber");
        link(edges, Relation.POWER, "fe_inlet>reconstruction_chamber");
        link(edges, Relation.ENVIRONMENT, "return_pad>reconstruction_chamber", "phase_coil>reconstruction_chamber",
                "echo_emitter>reconstruction_chamber",
                "cooling_fin>reconstruction_chamber",
                "quantum_chestplate>reconstruction_chamber");
        link(edges, Relation.PROCESS, "phase_chip>matrioshka_brain", "characterized_chip>matrioshka_brain",
                "matrioshka_brain>orbital_board");
        link(edges, Relation.POWER, "fe_inlet>orbital_receiver", "orbital_receiver>matrioshka_brain");
        link(edges, Relation.HEAT, "heat_loop>orbital_radiator", "radiator_vane>orbital_radiator",
                "orbital_radiator>matrioshka_brain");
        link(edges, Relation.GAS, "cryogenic_inlet>orbital_radiator", "orbital_radiator>coolant_return");
        link(edges, Relation.CRAFT, "calibrated_core>orbital_processor", "calibrated_core>coordinator_core",
                "orbital_truss>light_bus", "orbital_truss>heat_loop");
        link(edges, Relation.ENVIRONMENT, "calibrated_panel>orbital_receiver", "orbital_plan>matrioshka_brain",
                "collector_wing>orbital_receiver", "light_bus>orbital_processor",
                "coordinator_core>matrioshka_brain",
                "orbital_processor>matrioshka_brain");
        link(edges, Relation.CRAFT, "etched_processor>panel_blank", "pulse_witness>panel_pack", "panel_blank>panel_pack");
        link(edges, Relation.CRAFT, "electric_motor>construction_dock", "etched_processor>construction_dock");
        link(edges, Relation.PROCESS, "panel_blank>calibration_chamber", "panel_pack>calibration_chamber",
                "calibration_chamber>calibrated_panel");
        link(edges, Relation.POWER, "fission_plant>fe_outlet");
        link(edges, Relation.FLUID, "water_inlet>fission_plant", "steam_drum>turbine_stage", "turbine_stage>steam_return",
                "steam_return>steam_drum");
        link(edges, Relation.HEAT, "fuel_channel>steam_drum", "cooling_fin>fission_plant");
        link(edges, Relation.PROCESS, "core_reactor>fission_plant", "precision_line>fuel_bundle",
                "fuel_bundle>fission_plant", "fission_plant>spent_bundle");
        link(edges, Relation.ITEM, "spent_bundle>dry_cask");
        link(edges, Relation.ENVIRONMENT, "fuel_channel>fission_plant", "steam_drum>fission_plant",
                "turbine_stage>fission_plant", "steam_return>fission_plant");
        link(edges, Relation.ENVIRONMENT, "graduated_liner>positron_trap");
        link(edges, Relation.POWER, "fe_inlet>positron_trap");
        link(edges, Relation.GAS, "cryogenic_inlet>positron_trap");
        link(edges, Relation.HEAT, "cooling_fin>positron_trap");
        link(edges, Relation.PROCESS, "phase_chip>positron_trap", "positron_trap>characterized_chip",
                "characterized_chip>setup_recorder", "pulse_witness>positron_trap",
                "enderin_vial>gamma_detector");
        link(edges, Relation.ENVIRONMENT, "synchrotron>positron_trap", "vacuum_cell>positron_trap",
                "trap_solenoid>positron_trap", "trap_electrode>positron_trap",
                "pair_target>positron_trap", "gamma_detector>positron_trap");
        link(edges, Relation.POWER, "fe_inlet>synchrotron");
        link(edges, Relation.GAS, "cryogenic_inlet>synchrotron");
        link(edges, Relation.HEAT, "cooling_fin>synchrotron");
        link(edges, Relation.PROCESS, "mineral_cartridge>synchrotron", "synchrotron>pulse_witness",
                "phase_chip>synchrotron", "pulse_guide>rf_cavity",
                "pulse_guide>bend_magnet", "beam_monitor>pulse_chamber");
        link(edges, Relation.ENVIRONMENT, "pulse_chamber>synchrotron", "pulse_guide>synchrotron", "bend_magnet>synchrotron",
                "rf_cavity>synchrotron", "beam_monitor>synchrotron");
        link(edges, Relation.POWER, "fe_inlet>sorption_column");
        link(edges, Relation.HEAT, "cooling_fin>sorption_column");
        link(edges, Relation.GAS, "cryogenic_inlet>sorption_column");
        link(edges, Relation.PROCESS, "echo_condensate>chorus_sample", "chorus_sample>sorption_column",
                "sorption_column>enderin_vial", "sorption_bed>sorption_column",
                "fraction_head>sorption_column");
        link(edges, Relation.POWER, "geothermal_plant>fe_outlet");
        link(edges, Relation.FLUID, "water_inlet>geothermal_plant");
        link(edges, Relation.HEAT, "cooling_fin>geothermal_plant");
        link(edges, Relation.ENVIRONMENT, "steam_drum>geothermal_plant", "turbine_stage>geothermal_plant",
                "steam_return>geothermal_plant");
        link(edges, Relation.POWER, "crystal_reactor>fe_outlet");
        link(edges, Relation.GAS, "cryogenic_inlet>crystal_reactor");
        link(edges, Relation.PROCESS, "polished_lens>prism_head", "echo_condensate>crystal_reactor");
        link(edges, Relation.HEAT, "cooling_fin>crystal_reactor");
        link(edges, Relation.ENVIRONMENT, "resonant_strut>crystal_reactor", "prism_head>crystal_reactor");
        link(edges, Relation.POWER, "core_reactor>fe_outlet", "fe_outlet>copper_busbar");
        link(edges, Relation.FLUID, "fluid_pipe>water_inlet", "water_inlet>core_reactor");
        link(edges, Relation.ITEM, "core_charge>material_inlet", "material_inlet>core_reactor",
                "core_reactor>material_outlet", "material_outlet>spent_matrix",
                "spent_matrix>induction_crucible");
        link(edges, Relation.PROCESS, "core_charge>core_reactor", "core_reactor>spent_matrix");
        link(edges, Relation.HEAT, "cooling_fin>core_reactor");
        link(edges, Relation.ENVIRONMENT, "kiln_casing>core_reactor", "containment_band>core_reactor",
                "pulse_window>core_reactor", "converter_core>core_reactor");
        link(edges, Relation.POWER, "fe_inlet>dispatch_yard");
        link(edges, Relation.DATA, "data_socket>dispatch_yard", "dispatch_yard>quantum_computer");
        link(edges, Relation.ITEM, "material_inlet>dispatch_yard", "dispatch_yard>material_outlet");
        link(edges, Relation.PROCESS, "bronze_gear>gantry_trolley", "gantry_trolley>dispatch_yard");
        link(edges, Relation.ENVIRONMENT, "gantry_rail>dispatch_yard", "dispatch_track>dispatch_yard");
        link(edges, Relation.DATA, "data_bus>stock_reader", "stock_reader>quantum_computer");
        link(edges, Relation.DATA, "data_bus>data_socket", "data_socket>quantum_computer");
        link(edges, Relation.POWER, "copper_busbar>fe_inlet");
        link(edges, Relation.ITEM, "nitrogen_cylinder>cryogenic_inlet", "raw_core>material_inlet",
                "material_outlet>calibrated_core");
        link(edges, Relation.PROCESS, "optical_capsule>circuit_engraver", "circuit_engraver>raw_core",
                "raw_core>calibration_chamber", "calibration_chamber>calibrated_core",
                "control_case>circuit_engraver", "calibrated_core>circuit_engraver",
                "circuit_engraver>cabinet_console");
        link(edges, Relation.ENVIRONMENT, "optical_cradle>calibration_chamber", "invar_frame>calibration_chamber",
                "memory_rack>cabinet_console", "chamber_glass>cabinet_console", "quantum_computer>cabinet_console",
                "cooling_fin>cabinet_console", "cryogenic_inlet>cabinet_console",
                "fe_inlet>cabinet_console");
        link(edges, Relation.POWER, "copper_busbar>return_station");
        link(edges, Relation.PROCESS, "precision_lathe>transmission_drive", "return_station>orbital_plan");
        link(edges, Relation.ENVIRONMENT, "return_antenna>return_station");
        link(edges, Relation.CRAFT, "transmission_drive>return_station", "etched_processor>return_station",
                "polished_lens>return_antenna");
        link(edges, Relation.POWER, "copper_busbar>origin_beacon");
        link(edges, Relation.PROCESS, "stellar_compass>origin_beacon", "origin_beacon>origin_star",
                "bronze_gear>resonance_pylon", "polished_lens>resonance_pylon",
                "cinder_crystal>resonance_pylon", "echo_condensate>resonance_pylon");
        link(edges, Relation.ENVIRONMENT, "resonance_pylon>origin_beacon");
        link(edges, Relation.CRAFT, "cooled_wafer>origin_beacon", "phase_chip>origin_beacon",
                "polished_lens>origin_beacon");
        link(edges, Relation.POWER, "copper_busbar>induction_crucible", "copper_busbar>circuit_engraver",
                "copper_busbar>quantum_computer");
        link(edges, Relation.ITEM, "pneumatic_tube>induction_crucible", "induction_crucible>pneumatic_tube",
                "pneumatic_tube>circuit_engraver", "circuit_engraver>pneumatic_tube",
                "pneumatic_tube>quantum_computer", "quantum_computer>pneumatic_tube");
        link(edges, Relation.DATA, "quantum_computer>data_bus", "data_bus>induction_crucible",
                "data_bus>precision_lathe", "data_bus>circuit_engraver",
                "data_bus>atomic_bank", "data_bus>heat_exchanger",
                "data_bus>atmospheric_collector", "data_bus>electrolytic_cell",
                "data_bus>air_compressor", "data_bus>cryogenic_column");
        link(edges, Relation.PROCESS, "minecraft/copper_ingot>induction_crucible", "tin_ingot>induction_crucible",
                "induction_crucible>bronze_ingot", "bronze_ingot>precision_lathe",
                "precision_lathe>bronze_gear", "cooled_wafer>circuit_engraver",
                "copper_wire>circuit_engraver", "circuit_engraver>etched_processor",
                "etched_processor>circuit_engraver",
                "echo_condensate>circuit_engraver", "circuit_engraver>phase_chip",
                "phase_chip>precision_lathe", "bronze_gear>precision_lathe",
                "precision_lathe>phase_rotor", "polished_lens>circuit_engraver",
                "cinder_crystal>circuit_engraver", "circuit_engraver>cinder_prism",
                "phase_rotor>circuit_engraver", "cinder_prism>circuit_engraver",
                "circuit_engraver>stellar_compass");
        link(edges, Relation.CRAFT, "etched_processor>quantum_computer", "cooled_wafer>quantum_computer",
                "polished_lens>quantum_computer", "copper_wire>data_bus",
                "copper_coil>induction_crucible", "cooled_wafer>circuit_engraver");
        link(edges, Relation.POWER, "copper_busbar>material_analyzer", "copper_busbar>atomic_bank");
        link(edges, Relation.ITEM, "pneumatic_tube>material_analyzer", "material_analyzer>pneumatic_tube",
                "pneumatic_tube>atomic_bank", "atomic_bank>pneumatic_tube");
        link(edges, Relation.PROCESS, "analysis_film>material_analyzer", "material_analyzer>material_blueprint",
                "material_blueprint>atomic_bank", "oxygen_cylinder>matter_decomposer",
                "silicon_wafer>matter_decomposer", "matter_decomposer>atomic_bank",
                "atomic_bank>matter_assembler", "atomic_bank>element_cell",
                "element_cell>atomic_bank", "echo_condensate>matter_assembler",
                "minecraft/copper_ingot>matter_decomposer",
                "matter_assembler>minecraft/copper_ingot",
                "minecraft/iron_ingot>matter_decomposer",
                "matter_assembler>minecraft/iron_ingot",
                "tin_ingot>matter_decomposer", "matter_assembler>tin_ingot",
                "minecraft/diamond>matter_decomposer",
                "matter_assembler>minecraft/diamond",
                "graphite_dust>matter_decomposer", "matter_assembler>graphite_dust",
                "minecraft/quartz>matter_decomposer",
                "matter_assembler>minecraft/quartz");
        link(edges, Relation.CRAFT, "cooled_wafer>material_analyzer", "cooled_wafer>atomic_bank",
                "polished_lens>material_analyzer", "cinder_crystal>matter_decomposer");
        link(edges, Relation.POWER, "copper_busbar>precision_lathe", "copper_busbar>atmospheric_collector",
                "copper_busbar>air_compressor", "copper_busbar>heat_exchanger",
                "copper_busbar>cryogenic_column", "copper_busbar>electrolytic_cell");
        link(edges, Relation.ITEM, "pneumatic_tube>precision_lathe", "precision_lathe>pneumatic_tube",
                "pneumatic_tube>atmospheric_collector",
                "atmospheric_collector>pneumatic_tube",
                "pneumatic_tube>air_compressor", "air_compressor>pneumatic_tube",
                "pneumatic_tube>heat_exchanger", "heat_exchanger>pneumatic_tube",
                "pneumatic_tube>cryogenic_column", "cryogenic_column>pneumatic_tube",
                "pneumatic_tube>electrolytic_cell",
                "electrolytic_cell>pneumatic_tube");
        link(edges, Relation.ENVIRONMENT, "minecraft/ice>heat_exchanger", "reflux_head>cryogenic_column");
        link(edges, Relation.PROCESS, "plant_grease>precision_lathe", "minecraft/copper_ingot>precision_lathe",
                "precision_lathe>copper_impeller", "quartz_grit>precision_lathe",
                "precision_lathe>polished_lens", "fiber_filter>atmospheric_collector",
                "empty_cylinder>atmospheric_collector",
                "atmospheric_collector>filtered_air", "filtered_air>air_compressor",
                "air_compressor>compressed_air", "compressed_air>heat_exchanger",
                "heat_exchanger>liquid_air", "liquid_air>cryogenic_column",
                "atmospheric_collector>filtered_cinder",
                "filtered_cinder>air_compressor", "air_compressor>compressed_cinder",
                "compressed_cinder>heat_exchanger", "heat_exchanger>liquid_cinder",
                "liquid_cinder>cryogenic_column",
                "atmospheric_collector>filtered_echo", "filtered_echo>air_compressor",
                "air_compressor>compressed_echo", "compressed_echo>heat_exchanger",
                "heat_exchanger>liquid_echo", "liquid_echo>cryogenic_column",
                "cryogenic_column>oxygen_cylinder",
                "cryogenic_column>nitrogen_cylinder",
                "cryogenic_column>cinder_crystal", "cryogenic_column>echo_condensate",
                "nitrogen_cylinder>heat_exchanger",
                "oxygen_cylinder>electrolytic_cell", "quartz_grit>electrolytic_cell",
                "electrolytic_cell>silicon_wafer", "silicon_wafer>heat_exchanger",
                "heat_exchanger>cooled_wafer", "electrolytic_cell>copper_solution",
                "copper_solution>electrolytic_cell",
                "electrolytic_cell>minecraft/copper_ingot");
        link(edges, Relation.CRAFT, "copper_impeller>atmospheric_collector", "copper_impeller>air_compressor",
                "copper_impeller>heat_exchanger", "copper_impeller>cryogenic_column");
        link(edges, Relation.ENVIRONMENT, "mine_trestle>mining_winch", "mine_rail>mining_winch");
        link(edges, Relation.MOTION, "mechanical_shaft_block>mining_winch", "compact_gearbox>mining_winch");
        link(edges, Relation.ITEM, "mining_winch>mechanical_conveyor", "mining_winch>pneumatic_tube");
        link(edges, Relation.MOTION, "mechanical_shaft_block>stone_mill", "mechanical_shaft_block>screw_press",
                "wind_turbine>mechanical_shaft_block", "mechanical_shaft_block>mechanical_harvester");
        link(edges, Relation.PROCESS, "minecraft/sunflower>stone_mill", "stone_mill>oilseed_meal",
                "oilseed_meal>screw_press", "screw_press>plant_grease", "minecraft/quartz>stone_mill",
                "stone_mill>quartz_grit", "minecraft/paper>screw_press", "screw_press>fiber_filter",
                "minecraft/wheat>stone_mill", "stone_mill>flour");
        link(edges, Relation.ITEM, "pneumatic_tube>stone_mill", "stone_mill>pneumatic_tube",
                "pneumatic_tube>screw_press", "screw_press>pneumatic_tube",
                "mechanical_harvester>pneumatic_tube", "biomass_vat>pneumatic_tube", "pneumatic_tube>mechanical_harvester");
        link(edges, Relation.MOTION, "primitive_water_wheel>mechanical_shaft_block", "medium_water_wheel>mechanical_shaft_block",
                "large_water_wheel>mechanical_shaft_block", "steam_engine>mechanical_shaft_block",
                "electric_motor>mechanical_shaft_block", "mechanical_shaft_block>small_cogwheel",
                "small_cogwheel>large_cogwheel",
                "mechanical_shaft_block>mechanical_sawmill", "mechanical_shaft_block>mechanical_conveyor",
                "mechanical_shaft_block>compact_gearbox", "mechanical_shaft_block>mechanical_pulley");
        link(edges, Relation.CONVERSION, "mechanical_shaft_block>manual_dynamo", "mechanical_shaft_block>electromagnetic_generator");
        link(edges, Relation.POWER, "manual_dynamo>copper_busbar", "electromagnetic_generator>copper_busbar",
                "thermal_generator>copper_busbar", "thermoelectric_generator>copper_busbar", "combustion_generator>copper_busbar", "biofuel_generator>copper_busbar", "hydro_generator>copper_busbar", "hydro_generator>high_voltage_cable", "high_voltage_cable>insulated_conduit", "high_voltage_cable>filling_pump", "voltaic_pile>copper_busbar", "piezo_switch>copper_busbar",
                "copper_busbar>electric_sawmill", "copper_busbar>electric_motor", "copper_busbar>electric_furnace",
                "copper_busbar>electromechanical_press", "copper_busbar>electric_alloy_smelter",
                "copper_busbar>industrial_circuit_switch", "insulated_conduit>electric_sawmill", "copper_busbar>peristaltic_pump", "copper_busbar>submersible_pump");
        link(edges, Relation.CHARGE, "mechanical_shaft_block>iron_flywheel", "mechanical_shaft_block>gravity_winch",
                "mechanical_shaft_block>mainspring_drum", "copper_busbar>lead_acid_accumulator", "high_voltage_cable>grid_battery");
        link(edges, Relation.DISCHARGE, "iron_flywheel>mechanical_shaft_block", "gravity_winch>mechanical_shaft_block",
                "mainspring_drum>mechanical_shaft_block", "lead_acid_accumulator>insulated_conduit", "grid_battery>high_voltage_cable");
        link(edges, Relation.MOTION, "hydro_turbine>hydro_generator");
        link(edges, Relation.FLUID, "water_intake>penstock", "penstock>hydro_turbine", "penstock>filling_pump", "peristaltic_pump>fluid_pipe", "peristaltic_pump>glass_pipe", "submersible_pump>fluid_pipe", "submersible_pump>glass_pipe", "fluid_pipe>steam_boiler", "refractory_pipe>combustion_generator", "refractory_pipe>thermal_generator");
        link(edges, Relation.FLUID, "glass_pipe>biomass_vat", "biomass_vat>glass_pipe", "glass_pipe>biofuel_generator");
        link(edges, Relation.GAS, "steam_boiler>gas_pipe", "gas_pipe>steam_engine");
        link(edges, Relation.ENVIRONMENT, "minecraft/magma_block>thermoelectric_generator", "minecraft/ice>thermoelectric_generator");
        link(edges, Relation.ITEM, "bellows_ejector>pneumatic_tube", "pneumatic_tube>electric_alloy_smelter",
                "pneumatic_tube>electric_sawmill", "electric_sawmill>pneumatic_tube", "pneumatic_tube>biomass_vat", "pneumatic_tube>gravitational_sorter", "pneumatic_tube>combustion_generator", "pneumatic_tube>thermal_generator");
        link(edges, Relation.PROCESS, "minecraft/oak_log>mechanical_sawmill", "mechanical_sawmill>minecraft/oak_planks",
                "minecraft/oak_log>electric_sawmill", "electric_sawmill>minecraft/oak_planks",
                "minecraft/wheat>manual_grain_mill", "manual_grain_mill>flour",
                "minecraft/copper_ingot>bellows_alloy_kiln", "tin_ingot>bellows_alloy_kiln",
                "minecraft/copper_ingot>electric_alloy_smelter", "tin_ingot>electric_alloy_smelter",
                "bellows_alloy_kiln>bronze_ingot", "electric_alloy_smelter>bronze_ingot");
        link(edges, Relation.CRAFT, "minecraft/copper_ingot>copper_wire", "copper_wire>copper_coil");
        link(edges, Relation.PROCESS, "minecraft/copper_ingot>forming_bench", "forming_bench>copper_sheet",
                "minecraft/copper_ingot>electromechanical_press", "electromechanical_press>copper_sheet",
                "copper_sheet>wire_drawing_bench", "wire_drawing_bench>copper_wire");
        link(edges, Relation.ALTERNATIVE, "mechanical_sawmill>electric_sawmill", "bellows_alloy_kiln>electric_alloy_smelter",
                "copper_busbar>insulated_conduit", "insulated_conduit>high_voltage_cable", "lead_acid_accumulator>grid_battery", "peristaltic_pump>submersible_pump", "peristaltic_pump>filling_pump", "primitive_water_wheel>medium_water_wheel", "medium_water_wheel>large_water_wheel");
        EDGES = List.copyOf(edges);
        CHAINS = List.of(
                chain("fusion", ChainKind.FLOW, "isotope_cascade", "helium3_cylinder", "fusion_plant", "helium4_cylinder"),
                chain("isotope", ChainKind.FLOW, "calibrated_panel", "wind_collector", "isotope_cascade", "helium3_cylinder"),
                chain("nanites", ChainKind.FLOW, "orbital_board", "circuit_engraver", "nanite_seed", "precision_line", "nanite_cell",
                        "quantum_chestplate"),
                chain("echo", ChainKind.FLOW, "orbital_board", "quantum_weave", "quantum_chestplate", "reconstruction_chamber"),
                chain("orbit", ChainKind.FLOW, "characterized_chip", "matrioshka_brain", "orbital_board"),
                chain("panel_blank", ChainKind.PRODUCTION, "panel_blank", "calibration_chamber", "calibrated_panel"),
                chain("panel_pack", ChainKind.PRODUCTION, "pulse_witness", "panel_pack", "calibration_chamber", "calibrated_panel"),
                chain("fission_plant", ChainKind.FLOW, "uranium_ingot", "induction_crucible", "ceramic_slug",
                        "precision_line", "fuel_bundle", "fission_plant", "spent_bundle", "dry_cask"),
                chain("positron_trap", ChainKind.FLOW, "phase_chip", "positron_trap", "characterized_chip", "setup_recorder"),
                chain("synchrotron", ChainKind.FLOW, "mineral_cartridge", "synchrotron", "pulse_witness"),
                chain("sorption_column", ChainKind.FLOW, "echo_condensate", "chorus_sample", "sorption_column", "enderin_vial"),
                chain("crystal_reactor", ChainKind.FLOW, "polished_lens", "prism_head", "crystal_reactor", "fe_outlet"),
                chain("geothermal_plant", ChainKind.FLOW, "water_inlet", "geothermal_plant", "fe_outlet"),
                chain("core_reactor", ChainKind.FLOW, "core_charge", "core_reactor", "fe_outlet", "copper_busbar"),
                chain("dispatch", ChainKind.PRODUCTION, "bronze_gear", "gantry_trolley", "dispatch_yard", "material_outlet"),
                chain("survey", ChainKind.PRODUCTION, "data_bus", "stock_reader", "quantum_computer"),
                chain("calibrate", ChainKind.PRODUCTION, "optical_capsule", "circuit_engraver", "raw_core", "calibration_chamber",
                        "calibrated_core"),
                chain("parallel", ChainKind.PRODUCTION, "calibrated_core", "circuit_engraver", "cabinet_console"),
                chain("return", ChainKind.PRODUCTION, "bronze_gear", "precision_lathe", "transmission_drive", "return_station",
                        "orbital_plan"),
                chain("origin", ChainKind.PRODUCTION, "circuit_engraver", "stellar_compass", "origin_beacon", "origin_star"),
                chain("circuit", ChainKind.PRODUCTION, "cooled_wafer", "circuit_engraver", "etched_processor", "quantum_computer"),
                chain("compass", ChainKind.PRODUCTION, "phase_chip", "precision_lathe", "phase_rotor", "circuit_engraver", "stellar_compass"),
                chain("orders", ChainKind.FLOW, "quantum_computer", "data_bus", "induction_crucible"),
                chain("lattice", ChainKind.PRODUCTION, "analysis_film", "material_analyzer", "material_blueprint", "atomic_bank",
                        "matter_assembler"),
                chain("crystal", ChainKind.PRODUCTION, "graphite_dust", "matter_decomposer", "atomic_bank", "matter_assembler",
                        "minecraft/diamond"),
                chain("air", ChainKind.PRODUCTION, "fiber_filter", "atmospheric_collector", "filtered_air", "air_compressor",
                        "compressed_air", "heat_exchanger", "liquid_air", "cryogenic_column",
                        "nitrogen_cylinder"),
                chain("wafer", ChainKind.PRODUCTION, "minecraft/quartz", "stone_mill", "quartz_grit", "electrolytic_cell", "silicon_wafer",
                        "heat_exchanger", "cooled_wafer"),
                chain("generation", ChainKind.FLOW, "primitive_water_wheel", "mechanical_shaft_block", "manual_dynamo", "copper_busbar",
                        "lead_acid_accumulator", "insulated_conduit", "electric_sawmill"),
                chain("steam", ChainKind.FLOW, "peristaltic_pump", "fluid_pipe", "steam_boiler", "gas_pipe", "steam_engine", "mechanical_shaft_block"),
                chain("reduction", ChainKind.FLOW, "primitive_water_wheel", "mechanical_shaft_block", "small_cogwheel", "large_cogwheel"),
                chain("planks", ChainKind.PRODUCTION, "minecraft/oak_log", "mechanical_sawmill", "electric_sawmill", "minecraft/oak_planks"),
                chain("lubrication", ChainKind.PRODUCTION, "minecraft/sunflower", "stone_mill", "oilseed_meal",
                        "screw_press", "plant_grease"),
                chain("flour", ChainKind.PRODUCTION, "minecraft/wheat", "manual_grain_mill", "flour"),
                chain("bronze", ChainKind.PRODUCTION, "minecraft/copper_ingot", "tin_ingot", "bellows_alloy_kiln", "electric_alloy_smelter", "bronze_ingot"),
                chain("coil", ChainKind.PRODUCTION, "minecraft/copper_ingot", "forming_bench", "copper_sheet", "wire_drawing_bench", "copper_wire", "copper_coil"),
                chain("sheets", ChainKind.PRODUCTION, "minecraft/copper_ingot", "forming_bench", "electromechanical_press", "copper_sheet"));
    }

    private static void group(Map<Identifier, Node> nodes, Family family, int era, String... entries) {
        for (String entry : entries) {
            String[] fields = entry.split(":");
            var item = id(fields[0]);
            String chapter = fields.length == 1 ? fields[0] : fields[1];
            if (nodes.putIfAbsent(item, new Node(item, family, era, "-".equals(chapter) ? "" : chapter)) != null) throw new IllegalArgumentException("Duplicate technology " + item);
        }
    }

    private static void link(List<Edge> edges, Relation relation, String... links) {
        for (String link : links) {
            String[] endpoints = link.split(">");
            edges.add(new Edge(id(endpoints[0]), id(endpoints[1]), relation));
        }
    }

    private static Chain chain(String name, ChainKind kind, String... items) {
        return new Chain(name, kind, java.util.Arrays.stream(items).map(TechnologyCatalog::id).toList());
    }

    private static Identifier id(String value) {
        return value.contains("/") ? Identifier.parse(value.replace('/', ':')) : Identifier.fromNamespaceAndPath("quantumindustries", value);
    }

    /** Candidates from the manual; narrative chapters and vanilla examples do not define equipment. */
    public static List<Identifier> uncataloguedGuidebookEquipment() {
        return GuidebookCatalog.chapters().stream()
                .filter(chapter -> chapter != GuidebookCatalog.INTRO_VAULT)
                .map(chapter -> chapter.icon().get().getItem())
                .filter(BlockItem.class::isInstance)
                .map(BuiltInRegistries.ITEM::getKey)
                .filter(id -> id.getNamespace().equals("quantumindustries") && !NODES.containsKey(id))
                .distinct().sorted().toList();
    }

    public static void validate() {
        var chapters = GuidebookCatalog.chapters().stream().map(GuidebookCatalog.Chapter::id)
                .collect(java.util.stream.Collectors.toSet());
        for (var node : NODES.values()) {
            node.stack();
            if (!node.chapter().isEmpty() && !chapters.contains(node.chapter())) {
                throw new IllegalArgumentException("Unknown chapter " + node.chapter() + " for " + node.item());
            }
            if (node.support().isSimulated() && node.placeableBlock() == null)
                throw new IllegalArgumentException("Simulated equipment cannot be placed " + node.item());
        }
        var seen = new java.util.HashSet<Edge>();
        for (var edge : EDGES) {
            if (!seen.add(edge) || edge.from().equals(edge.to())
                    || !NODES.containsKey(edge.from()) || !NODES.containsKey(edge.to())) {
                throw new IllegalArgumentException("Invalid technology relation " + edge);
            }
        }
        var chainIds = new java.util.HashSet<String>();
        for (var chain : CHAINS) {
            if (!chainIds.add(chain.id()) || chain.steps().size() < 2 || !NODES.keySet().containsAll(chain.steps())
                    || new java.util.HashSet<>(chain.steps()).size() != chain.steps().size()) {
                throw new IllegalArgumentException("Invalid technology chain " + chain.id());
            }
        }
    }

    private TechnologyCatalog() {}
}
