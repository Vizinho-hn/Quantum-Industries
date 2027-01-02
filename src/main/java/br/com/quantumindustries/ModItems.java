package br.com.quantumindustries;

import net.minecraft.network.chat.Component;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(QuantumIndustries.MODID);

    public static final DeferredItem<Item> MINING_HAMMER = ITEMS.registerItem("mining_hammer", p -> new br.com.quantumindustries.item.personal.AreaMiningItem(p, false));
    public static final DeferredItem<Item> MECHANICAL_EXCAVATOR = ITEMS.registerItem("mechanical_excavator", p -> new br.com.quantumindustries.item.personal.AreaMiningItem(p, true));
    public static final DeferredItem<Item> IMPACT_PICKAXE = ITEMS.registerItem("impact_pickaxe", br.com.quantumindustries.item.personal.ImpactPickaxeItem::new);
    public static final DeferredItem<Item> ENGINEERING_BLUEPRINT = ITEMS.registerItem("engineering_blueprint", br.com.quantumindustries.engineering.EngineeringBlueprintItem::new);
    public static final DeferredItem<Item> MATERIAL_BLUEPRINT = ITEMS.registerItem("material_blueprint", br.com.quantumindustries.research.MaterialBlueprintItem::new);
    public static final DeferredItem<Item> PROSPECTING_COMPASS = ITEMS.registerItem("prospecting_compass", br.com.quantumindustries.item.personal.ProspectingCompassItem::new);
    public static final DeferredItem<Item> GEOLOGICAL_HAMMER = ITEMS.registerItem("geological_hammer", br.com.quantumindustries.item.personal.GeologicalHammerItem::new);
    public static final DeferredItem<Item> ORE_POUCH = ITEMS.registerItem("ore_pouch", p -> new br.com.quantumindustries.item.personal.PersonalStorageItem(p, true), p -> p.stacksTo(1));
    public static final DeferredItem<Item> MODULAR_BACKPACK = ITEMS.registerItem("modular_backpack", p -> new br.com.quantumindustries.item.personal.PersonalStorageItem(p, false),
            p -> p.stacksTo(1).component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                    net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.CHEST)
                            .setAsset(net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,
                                    net.minecraft.resources.Identifier.fromNamespaceAndPath("quantumindustries", "modular_backpack"))).build()));
    public static final DeferredItem<Item> BACKPACK_EXPANSION = ITEMS.registerItem("backpack_expansion", Item::new);
    public static final DeferredItem<Item> PORTABLE_WORKBENCH = ITEMS.registerItem("portable_workbench", br.com.quantumindustries.item.personal.PortableWorkbenchItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<Item> MINING_HELMET = ITEMS.registerItem("mining_helmet", br.com.quantumindustries.item.personal.MiningHelmetItem::new, p -> p.humanoidArmor(net.minecraft.world.item.equipment.ArmorMaterials.IRON, net.minecraft.world.item.equipment.ArmorType.HELMET).component(net.minecraft.core.component.DataComponents.EQUIPPABLE, net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build()));
    public static final DeferredItem<Item> MECHANICAL_SCYTHE = ITEMS.registerItem("mechanical_scythe", br.com.quantumindustries.item.MechanicalScytheItem::new, p -> p.durability(384));
    public static final DeferredItem<Item> PORTABLE_SAW = ITEMS.registerItem("portable_saw", br.com.quantumindustries.item.PortableSawItem::new, p -> p.durability(512));
    public static final DeferredItem<Item> RETRACTABLE_GRAPPLING_HOOK = ITEMS.registerItem("retractable_grappling_hook", br.com.quantumindustries.item.RetractableGrapplingHookItem::new, p -> p.durability(256));

    public static final DeferredItem<BlockItem> ELECTROMAGNETIC_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTROMAGNETIC_GENERATOR);
    public static final DeferredItem<BlockItem> ELECTRIC_MOTOR = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRIC_MOTOR);
    public static final DeferredItem<BlockItem> GAS_TRANSPORTER = ITEMS.registerSimpleBlockItem(ModBlocks.GAS_TRANSPORTER);
    public static final DeferredItem<BlockItem> STEAM_BOILER = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_BOILER);
    public static final DeferredItem<BlockItem> STEAM_ENGINE = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_ENGINE);
    public static final DeferredItem<BlockItem> THERMOELECTRIC_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.THERMOELECTRIC_GENERATOR);
    public static final DeferredItem<BlockItem> BIOMASS_VAT = ITEMS.registerSimpleBlockItem(ModBlocks.BIOMASS_VAT);
    public static final DeferredItem<BlockItem> BIOFUEL_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.BIOFUEL_GENERATOR);
    public static final DeferredItem<Item> ORGANIC_RESIDUE = ITEMS.registerSimpleItem("organic_residue");
    public static final DeferredItem<BlockItem> THERMAL_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.THERMAL_GENERATOR);
    public static final DeferredItem<BlockItem> COMBUSTION_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.COMBUSTION_GENERATOR);
    public static final DeferredItem<BlockItem> MINING_WINCH = workshopItem(ModBlocks.MINING_WINCH);
    public static final DeferredItem<BlockItem> MINE_TRESTLE = workshopItem(ModBlocks.MINE_TRESTLE);
    public static final DeferredItem<BlockItem> MINE_RAIL = workshopItem(ModBlocks.MINE_RAIL);
    public static final DeferredItem<BlockItem> FREIGHT_LIFT = workshopItem(ModBlocks.FREIGHT_LIFT);
    public static final DeferredItem<BlockItem> LIFT_GUIDE = workshopItem(ModBlocks.LIFT_GUIDE);
    public static final DeferredItem<BlockItem> SORTING_TURNTABLE = workshopItem(ModBlocks.SORTING_TURNTABLE);
    public static final DeferredItem<BlockItem> BATCH_SCALE = workshopItem(ModBlocks.BATCH_SCALE);
    private static DeferredItem<BlockItem> workshopItem(net.neoforged.neoforge.registries.DeferredBlock<?> block) {
        String id = block.getId().getPath();
        return ITEMS.registerItem(id, properties -> new br.com.quantumindustries.item.WorkshopBlockItem(
                block.get(), id, properties.useBlockDescriptionPrefix()));
    }

    public static final DeferredItem<Item> WORKSHOP_TONGS = ITEMS.registerItem("workshop_tongs",
            p -> new br.com.quantumindustries.item.WorkshopToolItem(p, false));
    public static final DeferredItem<Item> SETTING_GAUGE = ITEMS.registerItem("setting_gauge",
            p -> new br.com.quantumindustries.item.WorkshopToolItem(p, true));
    public static final DeferredItem<BlockItem> MECHANICAL_CONVEYOR = ITEMS.registerSimpleBlockItem(ModBlocks.MECHANICAL_CONVEYOR);
    public static final DeferredItem<BlockItem> COMPACT_GEARBOX = ITEMS.registerSimpleBlockItem(ModBlocks.COMPACT_GEARBOX);
    public static final DeferredItem<BlockItem> ELECTRICAL_NETWORK_ANALYZER = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRICAL_NETWORK_ANALYZER);
    public static final DeferredItem<BlockItem> WIND_TURBINE = ITEMS.registerSimpleBlockItem(ModBlocks.WIND_TURBINE);
    public static final DeferredItem<BlockItem> SOLAR_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.SOLAR_PANEL);
    public static final DeferredItem<BlockItem> ADVANCED_SOLAR_PANEL = ITEMS.registerSimpleBlockItem(ModBlocks.ADVANCED_SOLAR_PANEL);
    public static final DeferredItem<BlockItem> RADIO_TOWER = ITEMS.registerSimpleBlockItem(ModBlocks.RADIO_TOWER);
    public static final DeferredItem<BlockItem> INDUSTRIAL_CIRCUIT_SWITCH = ITEMS.registerSimpleBlockItem(ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH);

    public static final DeferredBlock<br.com.quantumindustries.block.ResearchTableBlock> RESEARCH_TABLE = ModBlocks.RESEARCH_TABLE;

    public static final DeferredItem<BlockItem> SMALL_COGWHEEL = ITEMS.registerSimpleBlockItem(ModBlocks.SMALL_COGWHEEL);
    public static final DeferredItem<BlockItem> LARGE_COGWHEEL = ITEMS.registerSimpleBlockItem(ModBlocks.LARGE_COGWHEEL);
    public static final DeferredItem<BlockItem> IRON_FLYWHEEL = ITEMS.registerSimpleBlockItem(ModBlocks.IRON_FLYWHEEL);
    public static final DeferredItem<BlockItem> LEAD_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.LEAD_BLOCK);
    public static final DeferredItem<BlockItem> GRAVITY_WINCH = ITEMS.registerSimpleBlockItem(ModBlocks.GRAVITY_WINCH);
    public static final DeferredItem<BlockItem> MAINSPRING_DRUM = ITEMS.registerSimpleBlockItem(ModBlocks.MAINSPRING_DRUM);
    public static final DeferredItem<BlockItem> MECHANICAL_PULLEY = ITEMS.registerSimpleBlockItem(ModBlocks.MECHANICAL_PULLEY);
    public static final DeferredItem<BlockItem> MEDIUM_WATER_WHEEL = ITEMS.registerSimpleBlockItem(ModBlocks.MEDIUM_WATER_WHEEL);
    public static final DeferredItem<BlockItem> LARGE_WATER_WHEEL = ITEMS.registerSimpleBlockItem(ModBlocks.LARGE_WATER_WHEEL);
    public static final DeferredItem<br.com.quantumindustries.item.DriveBeltItem> DRIVE_BELT = ITEMS.registerItem("drive_belt", br.com.quantumindustries.item.DriveBeltItem::new);
    public static final DeferredItem<BlockItem> SCIENTIFIC_ANALYZER_TIER_1 =
            ITEMS.registerSimpleBlockItem(ModBlocks.RESEARCH_TABLE_TIER_1);
    public static final DeferredItem<BlockItem> SCIENTIFIC_ANALYZER = ITEMS.registerSimpleBlockItem(RESEARCH_TABLE);
    public static final DeferredItem<BlockItem> EMPIRICAL_ASSAY_BENCH = ITEMS.registerSimpleBlockItem(ModBlocks.EMPIRICAL_ASSAY_BENCH);
    public static final DeferredItem<BlockItem> QUANTUM_VAULT = ITEMS.registerSimpleBlockItem(ModBlocks.QUANTUM_VAULT);

    public static final DeferredItem<Item> QUANTUM_GUIDEBOOK = ITEMS.registerItem("quantum_guidebook",
            br.com.quantumindustries.item.QuantumGuidebookItem::new, properties -> properties.stacksTo(1));

    // Ferramenta de teste (Sonda)
    public static final DeferredItem<Item> TEST_PROBES = ITEMS.registerItem("test_probes",
            br.com.quantumindustries.item.TestProbesItem::new, properties -> properties.durability(100));
    public static final DeferredItem<Item> CONFIGURATION_WRENCH = ITEMS.registerItem("configuration_wrench",
            br.com.quantumindustries.item.ConfigurationWrenchItem::new, properties -> properties.stacksTo(1));

    // Dados de pesquisa (output da bancada)
    public static final DeferredItem<Item> RESEARCH_DATA = ITEMS.registerItem("research_data", br.com.quantumindustries.research.ResearchReportItem::new);
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerItem("copper_wire",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.copper_wire.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.copper_wire.spec_0"), Component.translatable("tooltip.quantumindustries.copper_wire.spec_1")),
                    properties,
                    () -> ModItems.COPPER_BUSBAR.get()));

    public static final DeferredItem<Item> MANUAL_HAMMER = ITEMS.registerItem("manual_hammer",
            br.com.quantumindustries.item.ManualHammerItem::new, properties -> properties.durability(128));

    public static final DeferredItem<Item> IRON_SHEET = ITEMS.registerItem("iron_sheet",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.iron_sheet.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.iron_sheet.spec_0"), Component.translatable("tooltip.quantumindustries.iron_sheet.spec_1")),
                    properties));

    public static final DeferredItem<Item> COPPER_SHEET = ITEMS.registerItem("copper_sheet",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.copper_sheet.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.copper_sheet.spec_0"), Component.translatable("tooltip.quantumindustries.copper_sheet.spec_1")),
                    properties));

    public static final DeferredItem<Item> IRON_GEAR = ITEMS.registerItem("iron_gear",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.iron_gear.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.iron_gear.spec_0"), Component.translatable("tooltip.quantumindustries.iron_gear.spec_1")),
                    properties));

    public static final DeferredItem<Item> MECHANICAL_SHAFT = ITEMS.registerItem("mechanical_shaft",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.mechanical_shaft.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.mechanical_shaft.spec_0"), Component.translatable("tooltip.quantumindustries.mechanical_shaft.spec_1")),
                    properties));

    public static final DeferredItem<Item> HAND_CRANK = ITEMS.registerItem("hand_crank",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.hand_crank.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.hand_crank.spec_0"), Component.translatable("tooltip.quantumindustries.hand_crank.spec_1")),
                    properties));

    public static final DeferredItem<Item> INSULATED_COPPER_WIRE = ITEMS.registerItem("insulated_copper_wire",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.insulated_copper_wire.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.insulated_copper_wire.spec_0"), Component.translatable("tooltip.quantumindustries.insulated_copper_wire.spec_1")),
                    properties,
                    () -> ModItems.INSULATED_CONDUIT.get()));

    public static final DeferredItem<Item> COPPER_COIL = ITEMS.registerItem("copper_coil",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.copper_coil.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.copper_coil.spec_0"), Component.translatable("tooltip.quantumindustries.copper_coil.spec_1")),
                    properties));

    // Era II - Lead-Acid Accumulator components
    public static final DeferredItem<Item> LEAD_SHEET = ITEMS.registerItem("lead_sheet",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.lead_sheet.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.lead_sheet.spec_0"), Component.translatable("tooltip.quantumindustries.lead_sheet.spec_1")),
                    properties));
    public static final DeferredItem<Item> SULFURIC_ACID = ITEMS.registerItem("sulfuric_acid",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.sulfuric_acid.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.sulfuric_acid.spec_0"), Component.translatable("tooltip.quantumindustries.sulfuric_acid.spec_1")),
                    properties.craftRemainder(Items.GLASS_BOTTLE)));
    public static final DeferredItem<Item> EBONITE_ROD = ITEMS.registerItem("ebonite_rod",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.ebonite_rod.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.ebonite_rod.spec_0"), Component.translatable("tooltip.quantumindustries.ebonite_rod.spec_1")),
                    properties));

    public static final DeferredItem<Item> ELECTROMECHANICAL_FRAME = ITEMS.registerItem("electromechanical_frame",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.electromechanical_frame.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.electromechanical_frame.spec_0"), Component.translatable("tooltip.quantumindustries.electromechanical_frame.spec_1")),
                    properties));
    public static final DeferredItem<BlockItem> FORMING_BENCH = ITEMS.registerSimpleBlockItem(ModBlocks.FORMING_BENCH);
    public static final DeferredItem<BlockItem> MANUAL_GRAIN_MILL = ITEMS.registerSimpleBlockItem(ModBlocks.MANUAL_GRAIN_MILL);
    public static final DeferredItem<Item> COPPER_HEATSINK = ITEMS.registerSimpleItem("copper_heatsink");
    public static final DeferredItem<Item> ALUMINUM_HEATSINK = ITEMS.registerSimpleItem("aluminum_heatsink");
    public static final DeferredItem<Item> THERMAL_FAN = ITEMS.registerSimpleItem("thermal_fan");
    public static final DeferredItem<Item> PERMANENT_MAGNET = ITEMS.registerSimpleItem("permanent_magnet");
    public static final DeferredItem<Item> LAMINATED_IRON_CORE = ITEMS.registerSimpleItem("laminated_iron_core");
    public static final DeferredItem<Item> EXCITATION_COIL = ITEMS.registerSimpleItem("excitation_coil");
    public static final DeferredItem<Item> ELECTROMAGNETIC_ROTOR = ITEMS.registerSimpleItem("electromagnetic_rotor");
    public static final DeferredItem<Item> GENERATOR_STATOR = ITEMS.registerSimpleItem("generator_stator");
    public static final DeferredItem<Item> PRIMITIVE_RECTIFIER = ITEMS.registerSimpleItem("primitive_rectifier");
    public static final DeferredItem<Item> VOLTAGE_REGULATOR = ITEMS.registerSimpleItem("voltage_regulator");
    public static final DeferredItem<BlockItem> STONE_MILL = ITEMS.registerSimpleBlockItem(ModBlocks.STONE_MILL);
    public static final DeferredItem<BlockItem> MECHANICAL_HARVESTER = ITEMS.registerSimpleBlockItem(ModBlocks.MECHANICAL_HARVESTER);
    public static final DeferredItem<BlockItem> WATER_INTAKE = ITEMS.registerSimpleBlockItem(ModBlocks.WATER_INTAKE);
    public static final DeferredItem<BlockItem> PENSTOCK = ITEMS.registerSimpleBlockItem(ModBlocks.PENSTOCK);
    public static final DeferredItem<BlockItem> HYDRO_TURBINE = ITEMS.registerSimpleBlockItem(ModBlocks.HYDRO_TURBINE);
    public static final DeferredItem<BlockItem> HYDRO_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.HYDRO_GENERATOR);
    public static final DeferredItem<BlockItem> FILLING_PUMP = ITEMS.registerSimpleBlockItem(ModBlocks.FILLING_PUMP);
    public static final DeferredItem<BlockItem> SCREW_PRESS = ITEMS.registerSimpleBlockItem(ModBlocks.SCREW_PRESS);
    public static final DeferredItem<Item> PLANT_GREASE = ITEMS.registerSimpleItem("plant_grease");
    public static final DeferredItem<Item> OILSEED_MEAL = ITEMS.registerSimpleItem("oilseed_meal");
    public static final DeferredItem<Item> FIBER_FILTER = ITEMS.registerSimpleItem("fiber_filter");
    public static final DeferredItem<Item> QUARTZ_GRIT = ITEMS.registerSimpleItem("quartz_grit");
    public static final DeferredItem<BlockItem> PRECISION_LATHE = ITEMS.registerSimpleBlockItem(ModBlocks.PRECISION_LATHE);
    public static final DeferredItem<BlockItem> ATMOSPHERIC_COLLECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.ATMOSPHERIC_COLLECTOR);
    public static final DeferredItem<BlockItem> AIR_COMPRESSOR = ITEMS.registerSimpleBlockItem(ModBlocks.AIR_COMPRESSOR);
    public static final DeferredItem<BlockItem> HEAT_EXCHANGER = ITEMS.registerSimpleBlockItem(ModBlocks.HEAT_EXCHANGER);
    public static final DeferredItem<BlockItem> CRYOGENIC_COLUMN = ITEMS.registerSimpleBlockItem(ModBlocks.CRYOGENIC_COLUMN);
    public static final DeferredItem<BlockItem> ELECTROLYTIC_CELL = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTROLYTIC_CELL);
    public static final DeferredItem<BlockItem> REFLUX_HEAD = ITEMS.registerSimpleBlockItem(ModBlocks.REFLUX_HEAD);
    public static final DeferredItem<Item> COPPER_IMPELLER = ITEMS.registerSimpleItem("copper_impeller");
    public static final DeferredItem<Item> POLISHED_LENS = ITEMS.registerSimpleItem("polished_lens");
    public static final DeferredItem<Item> SILICON_WAFER = ITEMS.registerSimpleItem("silicon_wafer");
    public static final DeferredItem<Item> COPPER_SOLUTION = ITEMS.registerSimpleItem("copper_solution");
    public static final DeferredItem<Item> EMPTY_CYLINDER = ITEMS.registerSimpleItem("empty_cylinder");
    public static final DeferredItem<Item> OXYGEN_CYLINDER = ITEMS.registerSimpleItem("oxygen_cylinder");
    public static final DeferredItem<Item> NITROGEN_CYLINDER = ITEMS.registerSimpleItem("nitrogen_cylinder");
    public static final DeferredItem<Item> HYDROGEN_CYLINDER = ITEMS.registerSimpleItem("hydrogen_cylinder");
    public static final DeferredItem<Item> HYDROGEN_JETPACK = ITEMS.registerItem("hydrogen_jetpack",
            br.com.quantumindustries.item.HydrogenJetpackItem::new,
            p -> p.stacksTo(1));
    public static final DeferredItem<Item> CERAMIC_INSULATOR = ITEMS.registerSimpleItem("ceramic_insulator");
    public static final DeferredItem<Item> STEEL_BEARING = ITEMS.registerSimpleItem("steel_bearing");
    public static final DeferredItem<Item> INDUSTRIAL_PISTON = ITEMS.registerSimpleItem("industrial_piston");
    public static final DeferredItem<Item> BASIC_CIRCUIT_BOARD = ITEMS.registerSimpleItem("basic_circuit_board");
    public static final DeferredItem<Item> MOLTEN_SALT_MIX = ITEMS.registerSimpleItem("molten_salt_mix");
    public static final DeferredItem<Item> LEAD_STEEL_SHIELDING = ITEMS.registerSimpleItem("lead_steel_shielding");
    public static final DeferredItem<Item> URANIUM_PELLET = ITEMS.registerSimpleItem("uranium_pellet");
    public static final DeferredItem<Item> QUANTUM_CONTROL_MODULE = ITEMS.registerSimpleItem("quantum_control_module");
    public static final DeferredItem<Item> VACUUM_TUBE = ITEMS.registerSimpleItem("vacuum_tube");
    public static final DeferredItem<Item> MAGNETIC_CONTAINMENT_CELL = ITEMS.registerSimpleItem("magnetic_containment_cell");
    public static final DeferredItem<BlockItem> PRESSURIZED_GAS_TANK = ITEMS.registerSimpleBlockItem(ModBlocks.PRESSURIZED_GAS_TANK);
    public static final DeferredItem<BlockItem> THERMAL_CONDUIT = ITEMS.registerSimpleBlockItem(ModBlocks.THERMAL_CONDUIT);
    public static final DeferredItem<BlockItem> EMERGENCY_SCRAM = ITEMS.registerSimpleBlockItem(ModBlocks.EMERGENCY_SCRAM);
    public static final DeferredItem<BlockItem> HYDROPONIC_CHAMBER = ITEMS.registerSimpleBlockItem(ModBlocks.HYDROPONIC_CHAMBER);
    public static final DeferredItem<BlockItem> DEEP_CORE_MINER = ITEMS.registerSimpleBlockItem(ModBlocks.DEEP_CORE_MINER);
    public static final DeferredItem<BlockItem> COOLING_TOWER = ITEMS.registerSimpleBlockItem(ModBlocks.COOLING_TOWER);
    public static final DeferredItem<BlockItem> INDUSTRIAL_SENSOR = ITEMS.registerSimpleBlockItem(ModBlocks.INDUSTRIAL_SENSOR);
    public static final DeferredItem<BlockItem> SLAG_REPROCESSOR = ITEMS.registerSimpleBlockItem(ModBlocks.SLAG_REPROCESSOR);
    public static final DeferredItem<Item> CINDER_CRYSTAL = ITEMS.registerSimpleItem("cinder_crystal");
    public static final DeferredItem<Item> ECHO_CONDENSATE = ITEMS.registerSimpleItem("echo_condensate");
    public static final DeferredItem<Item> COOLED_WAFER = ITEMS.registerSimpleItem("cooled_wafer");
    public static final DeferredItem<Item> FILTERED_AIR = ITEMS.registerSimpleItem("filtered_air");
    public static final DeferredItem<Item> COMPRESSED_AIR = ITEMS.registerSimpleItem("compressed_air");
    public static final DeferredItem<Item> LIQUID_AIR = ITEMS.registerSimpleItem("liquid_air");
    public static final DeferredItem<Item> FILTERED_CINDER = ITEMS.registerSimpleItem("filtered_cinder");
    public static final DeferredItem<Item> COMPRESSED_CINDER = ITEMS.registerSimpleItem("compressed_cinder");
    public static final DeferredItem<Item> LIQUID_CINDER = ITEMS.registerSimpleItem("liquid_cinder");
    public static final DeferredItem<Item> FILTERED_ECHO = ITEMS.registerSimpleItem("filtered_echo");
    public static final DeferredItem<Item> COMPRESSED_ECHO = ITEMS.registerSimpleItem("compressed_echo");
    public static final DeferredItem<Item> LIQUID_ECHO = ITEMS.registerSimpleItem("liquid_echo");
    public static final DeferredItem<BlockItem> MATERIAL_ANALYZER = ITEMS.registerSimpleBlockItem(ModBlocks.MATERIAL_ANALYZER);
    public static final DeferredItem<BlockItem> MATTER_DECOMPOSER = ITEMS.registerSimpleBlockItem(ModBlocks.MATTER_DECOMPOSER);
    public static final DeferredItem<BlockItem> ATOMIC_BANK = ITEMS.registerSimpleBlockItem(ModBlocks.ATOMIC_BANK);
    public static final DeferredItem<BlockItem> MATTER_ASSEMBLER = ITEMS.registerSimpleBlockItem(ModBlocks.MATTER_ASSEMBLER);
    public static final DeferredItem<br.com.quantumindustries.matter.ElementCellItem> ELEMENT_CELL =
            ITEMS.registerItem("element_cell", br.com.quantumindustries.matter.ElementCellItem::new);
    public static final DeferredItem<Item> ANALYSIS_FILM = ITEMS.registerSimpleItem("analysis_film");
    public static final DeferredItem<BlockItem> INDUCTION_CRUCIBLE = ITEMS.registerSimpleBlockItem(ModBlocks.INDUCTION_CRUCIBLE);
    public static final DeferredItem<BlockItem> CIRCUIT_ENGRAVER = ITEMS.registerSimpleBlockItem(ModBlocks.CIRCUIT_ENGRAVER);
    public static final DeferredItem<BlockItem> QUANTUM_COMPUTER = ITEMS.registerSimpleBlockItem(ModBlocks.QUANTUM_COMPUTER);
    public static final DeferredItem<br.com.quantumindustries.orders.MachineReceiver> WIRELESS_RECEIVER =
            ITEMS.registerItem("wireless_receiver", br.com.quantumindustries.orders.MachineReceiver::new);
    public static final DeferredItem<br.com.quantumindustries.orders.RotationGovernor> ROTATION_GOVERNOR =
            ITEMS.registerItem("rotation_governor", br.com.quantumindustries.orders.RotationGovernor::new);
    public static final DeferredItem<Item> WIRELESS_MODULE =
            ITEMS.registerItem("wireless_module", br.com.quantumindustries.orders.MachineReceiver.Module::new);
    public static final DeferredItem<Item> OVERCLOCK_CARTRIDGE =
            ITEMS.registerItem("overclock_cartridge", p -> new Item(p.stacksTo(1)));
    public static final DeferredItem<Item> AUTARCHY_CARTRIDGE =
            ITEMS.registerItem("autarchy_cartridge", p -> new Item(p.stacksTo(1)));
    public static final DeferredItem<Item> FACTORY_DISK =
            ITEMS.registerItem("factory_disk", p -> new Item(p.stacksTo(1)));
    public static final DeferredItem<BlockItem> TEMPORAL_ANCHOR = ITEMS.registerSimpleBlockItem(ModBlocks.TEMPORAL_ANCHOR);
    public static final DeferredItem<BlockItem> DATA_BUS = ITEMS.registerSimpleBlockItem(ModBlocks.DATA_BUS);
    public static final DeferredItem<Item> ETCHED_PROCESSOR = ITEMS.registerSimpleItem("etched_processor");
    public static final DeferredItem<Item> PHASE_CHIP = ITEMS.registerSimpleItem("phase_chip");
    public static final DeferredItem<Item> CINDER_PRISM = ITEMS.registerSimpleItem("cinder_prism");
    public static final DeferredItem<Item> PHASE_ROTOR = ITEMS.registerSimpleItem("phase_rotor");
    public static final DeferredItem<Item> STELLAR_COMPASS = ITEMS.registerItem("stellar_compass",
            br.com.quantumindustries.origin.StellarCompassItem::new);
    public static final DeferredItem<BlockItem> ORIGIN_BEACON = ITEMS.registerSimpleBlockItem(ModBlocks.ORIGIN_BEACON);
    public static final DeferredItem<BlockItem> RESONANCE_PYLON = ITEMS.registerSimpleBlockItem(ModBlocks.RESONANCE_PYLON);
    public static final DeferredItem<Item> ORIGIN_STAR = ITEMS.registerItem("origin_star",
            p -> new Item(p.stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()));
    public static final DeferredItem<BlockItem> RETURN_STATION = ITEMS.registerSimpleBlockItem(ModBlocks.RETURN_STATION);
    public static final DeferredItem<BlockItem> RETURN_ANTENNA = ITEMS.registerSimpleBlockItem(ModBlocks.RETURN_ANTENNA);
    public static final DeferredItem<Item> TRANSMISSION_DRIVE = ITEMS.registerSimpleItem("transmission_drive");
    public static final DeferredItem<Item> ORBITAL_PLAN = ITEMS.registerItem("orbital_plan",
            br.com.quantumindustries.relay.OrbitalPlanItem::new);
    public static final DeferredItem<BlockItem> INVAR_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.INVAR_FRAME);
    public static final DeferredItem<BlockItem> STORAGE_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.STORAGE_RACK);
    public static final DeferredItem<Item> STORAGE_SSD = ITEMS.registerItem("storage_ssd", p -> new Item(p.stacksTo(1)));
    public static final DeferredItem<BlockItem> CHAMBER_GLASS = ITEMS.registerSimpleBlockItem(ModBlocks.CHAMBER_GLASS);
    public static final DeferredItem<BlockItem> MEMORY_RACK = ITEMS.registerSimpleBlockItem(ModBlocks.MEMORY_RACK);
    public static final DeferredItem<BlockItem> COOLING_FIN = ITEMS.registerSimpleBlockItem(ModBlocks.COOLING_FIN);
    public static final DeferredItem<BlockItem> CRYO_WALL = ITEMS.registerSimpleBlockItem(ModBlocks.CRYO_WALL);
    public static final DeferredItem<BlockItem> CRYO_GLASS = ITEMS.registerSimpleBlockItem(ModBlocks.CRYO_GLASS);
    public static final DeferredItem<BlockItem> CRYO_DOOR = ITEMS.registerSimpleBlockItem(ModBlocks.CRYO_DOOR);
    public static final DeferredItem<BlockItem> CRYO_HEAT_EXCHANGER = ITEMS.registerSimpleBlockItem(ModBlocks.CRYO_HEAT_EXCHANGER);
    public static final DeferredItem<BlockItem> DATA_SOCKET = ITEMS.registerSimpleBlockItem(ModBlocks.DATA_SOCKET);
    public static final DeferredItem<BlockItem> OPTICAL_CRADLE = ITEMS.registerSimpleBlockItem(ModBlocks.OPTICAL_CRADLE);
    public static final DeferredItem<BlockItem> FE_INLET = ITEMS.registerSimpleBlockItem(ModBlocks.FE_INLET);
    public static final DeferredItem<BlockItem> CRYOGENIC_INLET = ITEMS.registerSimpleBlockItem(ModBlocks.CRYOGENIC_INLET);
    public static final DeferredItem<BlockItem> MATERIAL_INLET = ITEMS.registerSimpleBlockItem(ModBlocks.MATERIAL_INLET);
    public static final DeferredItem<BlockItem> MATERIAL_OUTLET = ITEMS.registerSimpleBlockItem(ModBlocks.MATERIAL_OUTLET);
    public static final DeferredItem<BlockItem> CONSTRUCTION_DOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CONSTRUCTION_DOCK);
    public static final DeferredItem<BlockItem> CALIBRATION_CHAMBER = ITEMS.registerSimpleBlockItem(ModBlocks.CALIBRATION_CHAMBER);
    public static final DeferredItem<BlockItem> CABINET_CONSOLE = ITEMS.registerSimpleBlockItem(ModBlocks.CABINET_CONSOLE);
    public static final DeferredItem<Item> OPTICAL_CAPSULE = ITEMS.registerSimpleItem("optical_capsule");
    public static final DeferredItem<Item> RAW_CORE = ITEMS.registerSimpleItem("raw_core");
    public static final DeferredItem<Item> CALIBRATED_CORE = ITEMS.registerSimpleItem("calibrated_core");
    public static final DeferredItem<Item> CONTROL_CASE = ITEMS.registerSimpleItem("control_case");
    public static final DeferredItem<BlockItem> STOCK_READER = ITEMS.registerSimpleBlockItem(ModBlocks.STOCK_READER);
    public static final DeferredItem<BlockItem> GANTRY_RAIL = ITEMS.registerSimpleBlockItem(ModBlocks.GANTRY_RAIL);
    public static final DeferredItem<BlockItem> GANTRY_TROLLEY = ITEMS.registerSimpleBlockItem(ModBlocks.GANTRY_TROLLEY);
    public static final DeferredItem<BlockItem> DISPATCH_YARD = ITEMS.registerSimpleBlockItem(ModBlocks.DISPATCH_YARD);
    public static final DeferredItem<BlockItem> DISPATCH_TRACK = ITEMS.registerSimpleBlockItem(ModBlocks.DISPATCH_TRACK);
    public static final DeferredItem<BlockItem> KILN_CASING = ITEMS.registerSimpleBlockItem(ModBlocks.KILN_CASING);
    public static final DeferredItem<BlockItem> CONTAINMENT_BAND = ITEMS.registerSimpleBlockItem(ModBlocks.CONTAINMENT_BAND);
    public static final DeferredItem<BlockItem> PULSE_WINDOW = ITEMS.registerSimpleBlockItem(ModBlocks.PULSE_WINDOW);
    public static final DeferredItem<BlockItem> CONVERTER_CORE = ITEMS.registerSimpleBlockItem(ModBlocks.CONVERTER_CORE);
    public static final DeferredItem<BlockItem> WATER_INLET = ITEMS.registerSimpleBlockItem(ModBlocks.WATER_INLET);
    public static final DeferredItem<BlockItem> FE_OUTLET = ITEMS.registerSimpleBlockItem(ModBlocks.FE_OUTLET);
    public static final DeferredItem<BlockItem> CORE_REACTOR = ITEMS.registerSimpleBlockItem(ModBlocks.CORE_REACTOR);
    public static final DeferredItem<Item> CORE_CHARGE = ITEMS.registerSimpleItem("core_charge");
    public static final DeferredItem<Item> SPENT_MATRIX = ITEMS.registerSimpleItem("spent_matrix");
    public static final DeferredItem<BlockItem> RESONANT_STRUT = ITEMS.registerSimpleBlockItem(ModBlocks.RESONANT_STRUT);
    public static final DeferredItem<BlockItem> PRISM_HEAD = ITEMS.registerSimpleBlockItem(ModBlocks.PRISM_HEAD);
    public static final DeferredItem<BlockItem> CRYSTAL_REACTOR = ITEMS.registerSimpleBlockItem(ModBlocks.CRYSTAL_REACTOR);
    public static final DeferredItem<BlockItem> GEOTHERMAL_PLANT = ITEMS.registerSimpleBlockItem(ModBlocks.GEOTHERMAL_PLANT);
    public static final DeferredItem<BlockItem> SORPTION_BED = ITEMS.registerSimpleBlockItem(ModBlocks.SORPTION_BED);
    public static final DeferredItem<BlockItem> FRACTION_HEAD = ITEMS.registerSimpleBlockItem(ModBlocks.FRACTION_HEAD);
    public static final DeferredItem<BlockItem> SORPTION_COLUMN = ITEMS.registerSimpleBlockItem(ModBlocks.SORPTION_COLUMN);
    public static final DeferredItem<Item> CHORUS_SAMPLE = ITEMS.registerSimpleItem("chorus_sample");
    public static final DeferredItem<br.com.quantumindustries.facility.EnderinVial> ENDERIN_VIAL =
            ITEMS.registerItem("enderin_vial", br.com.quantumindustries.facility.EnderinVial::new);
    public static final DeferredItem<BlockItem> PULSE_GUIDE = ITEMS.registerSimpleBlockItem(ModBlocks.PULSE_GUIDE);
    public static final DeferredItem<BlockItem> BEND_MAGNET = ITEMS.registerSimpleBlockItem(ModBlocks.BEND_MAGNET);
    public static final DeferredItem<BlockItem> RF_CAVITY = ITEMS.registerSimpleBlockItem(ModBlocks.RF_CAVITY);
    public static final DeferredItem<BlockItem> PULSE_CHAMBER = ITEMS.registerSimpleBlockItem(ModBlocks.PULSE_CHAMBER);
    public static final DeferredItem<BlockItem> BEAM_MONITOR = ITEMS.registerSimpleBlockItem(ModBlocks.BEAM_MONITOR);
    public static final DeferredItem<BlockItem> SYNCHROTRON = ITEMS.registerSimpleBlockItem(ModBlocks.SYNCHROTRON);
    public static final DeferredItem<Item> MINERAL_CARTRIDGE = ITEMS.registerSimpleItem("mineral_cartridge");
    public static final DeferredItem<Item> PULSE_WITNESS = ITEMS.registerSimpleItem("pulse_witness");
    public static final DeferredItem<BlockItem> VACUUM_CELL = ITEMS.registerSimpleBlockItem(ModBlocks.VACUUM_CELL);
    public static final DeferredItem<BlockItem> TRAP_SOLENOID = ITEMS.registerSimpleBlockItem(ModBlocks.TRAP_SOLENOID);
    public static final DeferredItem<BlockItem> TRAP_ELECTRODE = ITEMS.registerSimpleBlockItem(ModBlocks.TRAP_ELECTRODE);
    public static final DeferredItem<BlockItem> PAIR_TARGET = ITEMS.registerSimpleBlockItem(ModBlocks.PAIR_TARGET);
    public static final DeferredItem<BlockItem> GAMMA_DETECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.GAMMA_DETECTOR);
    public static final DeferredItem<BlockItem> POSITRON_TRAP = ITEMS.registerSimpleBlockItem(ModBlocks.POSITRON_TRAP);
    public static final DeferredItem<Item> CHARACTERIZED_CHIP = ITEMS.registerSimpleItem("characterized_chip");
    public static final DeferredItem<br.com.quantumindustries.facility.SetupRecorder> SETUP_RECORDER =
            ITEMS.registerItem("setup_recorder", br.com.quantumindustries.facility.SetupRecorder::new);
    public static final DeferredItem<BlockItem> GRADUATED_LINER = ITEMS.registerSimpleBlockItem(ModBlocks.GRADUATED_LINER);
    public static final DeferredItem<BlockItem> STEAM_DRUM = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_DRUM);
    public static final DeferredItem<BlockItem> STEAM_RETURN = ITEMS.registerSimpleBlockItem(ModBlocks.STEAM_RETURN);
    public static final DeferredItem<BlockItem> FISSION_PLANT = ITEMS.registerSimpleBlockItem(ModBlocks.FISSION_PLANT);
    public static final DeferredItem<Item> FUEL_BUNDLE = ITEMS.registerSimpleItem("fuel_bundle");
    public static final DeferredItem<Item> SPENT_BUNDLE = ITEMS.registerSimpleItem("spent_bundle");
    public static final DeferredItem<BlockItem> TURBINE_STAGE = ITEMS.registerSimpleBlockItem(ModBlocks.TURBINE_STAGE);
    public static final DeferredItem<BlockItem> DRY_CASK = ITEMS.registerSimpleBlockItem(ModBlocks.DRY_CASK);
    public static final DeferredItem<BlockItem> FUEL_CHANNEL = ITEMS.registerSimpleBlockItem(ModBlocks.FUEL_CHANNEL);
    public static final DeferredItem<Item> PANEL_BLANK = ITEMS.registerSimpleItem("panel_blank");
    public static final DeferredItem<Item> PANEL_PACK = ITEMS.registerSimpleItem("panel_pack");
    public static final DeferredItem<br.com.quantumindustries.facility.OrbitalPanel> CALIBRATED_PANEL =
            ITEMS.registerItem("calibrated_panel", br.com.quantumindustries.facility.OrbitalPanel::new);
    public static final DeferredItem<BlockItem> ORBITAL_TRUSS = ITEMS.registerSimpleBlockItem(ModBlocks.ORBITAL_TRUSS);
    public static final DeferredItem<BlockItem> LIGHT_BUS = ITEMS.registerSimpleBlockItem(ModBlocks.LIGHT_BUS);
    public static final DeferredItem<BlockItem> HEAT_LOOP = ITEMS.registerSimpleBlockItem(ModBlocks.HEAT_LOOP);
    public static final DeferredItem<BlockItem> ORBITAL_RADIATOR = ITEMS.registerSimpleBlockItem(ModBlocks.ORBITAL_RADIATOR);
    public static final DeferredItem<BlockItem> ORBITAL_PROCESSOR = ITEMS.registerSimpleBlockItem(ModBlocks.ORBITAL_PROCESSOR);
    public static final DeferredItem<BlockItem> COLLECTOR_WING = ITEMS.registerSimpleBlockItem(ModBlocks.COLLECTOR_WING);
    public static final DeferredItem<BlockItem> COORDINATOR_CORE = ITEMS.registerSimpleBlockItem(ModBlocks.COORDINATOR_CORE);
    public static final DeferredItem<BlockItem> MATRIOSHKA_BRAIN = ITEMS.registerSimpleBlockItem(ModBlocks.MATRIOSHKA_BRAIN);
    public static final DeferredItem<Item> ORBITAL_BOARD = ITEMS.registerSimpleItem("orbital_board");
    public static final DeferredItem<BlockItem> ORBITAL_RECEIVER = ITEMS.registerSimpleBlockItem(ModBlocks.ORBITAL_RECEIVER);
    public static final DeferredItem<BlockItem> COOLANT_RETURN = ITEMS.registerSimpleBlockItem(ModBlocks.COOLANT_RETURN);
    public static final DeferredItem<BlockItem> RADIATOR_VANE = ITEMS.registerSimpleBlockItem(ModBlocks.RADIATOR_VANE);
    public static final DeferredItem<BlockItem> RETURN_PAD = ITEMS.registerSimpleBlockItem(ModBlocks.RETURN_PAD);
    public static final DeferredItem<BlockItem> PHASE_COIL = ITEMS.registerSimpleBlockItem(ModBlocks.PHASE_COIL);
    public static final DeferredItem<BlockItem> ECHO_EMITTER = ITEMS.registerSimpleBlockItem(ModBlocks.ECHO_EMITTER);
    public static final DeferredItem<BlockItem> RECONSTRUCTION_CHAMBER = ITEMS.registerSimpleBlockItem(ModBlocks.RECONSTRUCTION_CHAMBER);
    public static final DeferredItem<br.com.quantumindustries.item.personal.PhaseBracer> PHASE_BRACER =
            ITEMS.registerItem("phase_bracer", br.com.quantumindustries.item.personal.PhaseBracer::new);
    public static final DeferredItem<Item> ECHO_MATRIX = ITEMS.registerSimpleItem("echo_matrix");
    public static final DeferredItem<Item> QUANTUM_WEAVE = ITEMS.registerSimpleItem("quantum_weave");
    public static final DeferredItem<br.com.quantumindustries.item.personal.QuantumArmor> QUANTUM_HELMET =
            ITEMS.registerItem("quantum_helmet", p -> new br.com.quantumindustries.item.personal.QuantumArmor(p,
                    net.minecraft.world.item.equipment.ArmorType.HELMET));
    public static final DeferredItem<br.com.quantumindustries.item.personal.QuantumArmor> QUANTUM_CHESTPLATE =
            ITEMS.registerItem("quantum_chestplate", p -> new br.com.quantumindustries.item.personal.QuantumArmor(p,
                    net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
    public static final DeferredItem<br.com.quantumindustries.item.personal.QuantumArmor> QUANTUM_LEGGINGS =
            ITEMS.registerItem("quantum_leggings", p -> new br.com.quantumindustries.item.personal.QuantumArmor(p,
                    net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
    public static final DeferredItem<br.com.quantumindustries.item.personal.QuantumArmor> QUANTUM_BOOTS =
            ITEMS.registerItem("quantum_boots", p -> new br.com.quantumindustries.item.personal.QuantumArmor(p,
                    net.minecraft.world.item.equipment.ArmorType.BOOTS));
    public static final DeferredItem<BlockItem> INDEXING_BED = ITEMS.registerSimpleBlockItem(ModBlocks.INDEXING_BED);
    public static final DeferredItem<BlockItem> BONDING_HEAD = ITEMS.registerSimpleBlockItem(ModBlocks.BONDING_HEAD);
    public static final DeferredItem<BlockItem> ACOUSTIC_PROBE = ITEMS.registerSimpleBlockItem(ModBlocks.ACOUSTIC_PROBE);
    public static final DeferredItem<BlockItem> PRECISION_LINE = ITEMS.registerSimpleBlockItem(ModBlocks.PRECISION_LINE);
    public static final DeferredItem<Item> ALLOY_SLEEVE = ITEMS.registerSimpleItem("alloy_sleeve");
    public static final DeferredItem<Item> CERAMIC_SLUG = ITEMS.registerSimpleItem("ceramic_slug");
    public static final DeferredItem<Item> GRAPHENE_FOIL = ITEMS.registerSimpleItem("graphene_foil");
    public static final DeferredItem<Item> NANITE_SEED = ITEMS.registerSimpleItem("nanite_seed");
    public static final DeferredItem<br.com.quantumindustries.item.personal.NaniteCapsule> NANITE_CELL =
            ITEMS.registerItem("nanite_cell", br.com.quantumindustries.item.personal.NaniteCapsule::new);
    public static final DeferredItem<BlockItem> MASS_STAGE = ITEMS.registerSimpleBlockItem(ModBlocks.MASS_STAGE);
    public static final DeferredItem<BlockItem> WIND_COLLECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.WIND_COLLECTOR);
    public static final DeferredItem<BlockItem> ISOTOPE_CASCADE = ITEMS.registerSimpleBlockItem(ModBlocks.ISOTOPE_CASCADE);
    public static final DeferredItem<Item> DEUTERIUM_CYLINDER = ITEMS.registerSimpleItem("deuterium_cylinder");
    public static final DeferredItem<Item> HELIUM3_CYLINDER = ITEMS.registerSimpleItem("helium3_cylinder");
    public static final DeferredItem<BlockItem> TOROIDAL_COIL = ITEMS.registerSimpleBlockItem(ModBlocks.TOROIDAL_COIL);
    public static final DeferredItem<BlockItem> PLASMA_WALL = ITEMS.registerSimpleBlockItem(ModBlocks.PLASMA_WALL);
    public static final DeferredItem<BlockItem> TOKAMAK_SOLENOID = ITEMS.registerSimpleBlockItem(ModBlocks.TOKAMAK_SOLENOID);
    public static final DeferredItem<BlockItem> PARTICLE_CONVERTER = ITEMS.registerSimpleBlockItem(ModBlocks.PARTICLE_CONVERTER);
    public static final DeferredItem<BlockItem> FUSION_PLANT = ITEMS.registerSimpleBlockItem(ModBlocks.FUSION_PLANT);
    public static final DeferredItem<Item> HELIUM4_CYLINDER = ITEMS.registerSimpleItem("helium4_cylinder");
    public static final DeferredItem<Item> FLOUR = ITEMS.registerSimpleItem("flour");
    public static final DeferredItem<Item> WOOD_PULP = ITEMS.registerSimpleItem("wood_pulp");
    public static final DeferredItem<Item> BREAD_DOUGH = ITEMS.registerSimpleItem("bread_dough");
    public static final DeferredItem<Item> RUSTIC_BREAD = ITEMS.registerItem("rustic_bread", Item::new,
            properties -> properties.food(new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(5).saturationModifier(0.6F).build()));

    public static final DeferredItem<BlockItem> MECHANICAL_SAWMILL = ITEMS.registerSimpleBlockItem(ModBlocks.MECHANICAL_SAWMILL);
    public static final DeferredItem<BlockItem> MECHANICAL_SHAFT_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.MECHANICAL_SHAFT_BLOCK);
    public static final DeferredItem<BlockItem> PRIMITIVE_WATER_WHEEL = ITEMS.registerSimpleBlockItem(ModBlocks.PRIMITIVE_WATER_WHEEL);
    public static final DeferredItem<BlockItem> MANUAL_DYNAMO = ITEMS.registerSimpleBlockItem(ModBlocks.MANUAL_DYNAMO);
    public static final DeferredItem<BlockItem> COPPER_BUSBAR = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_BUSBAR);
    public static final DeferredItem<BlockItem> INSULATED_CONDUIT = ITEMS.registerSimpleBlockItem(ModBlocks.INSULATED_CONDUIT);
    public static final DeferredItem<BlockItem> HIGH_VOLTAGE_CABLE = ITEMS.registerSimpleBlockItem(ModBlocks.HIGH_VOLTAGE_CABLE);
    public static final DeferredItem<br.com.quantumindustries.item.VoltaicPileItem> VOLTAIC_PILE = ITEMS.registerItem("voltaic_pile",
            properties -> new br.com.quantumindustries.item.VoltaicPileItem(ModBlocks.VOLTAIC_PILE.get(),
                    properties.useBlockDescriptionPrefix()));
    public static final DeferredItem<Item> DEPLETED_VOLTAIC_PILE = ITEMS.registerSimpleItem("depleted_voltaic_pile");
    public static final DeferredItem<BlockItem> CREATIVE_ENERGY_SOURCE = ITEMS.registerSimpleBlockItem(ModBlocks.CREATIVE_ENERGY_SOURCE);
    public static final DeferredItem<BlockItem> LEAD_ACID_ACCUMULATOR = ITEMS.registerSimpleBlockItem(ModBlocks.LEAD_ACID_ACCUMULATOR);
    public static final DeferredItem<BlockItem> GRID_BATTERY = ITEMS.registerSimpleBlockItem(ModBlocks.GRID_BATTERY);
    public static final DeferredItem<BlockItem> ELECTROMECHANICAL_PRESS = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTROMECHANICAL_PRESS);

    public static final DeferredItem<Item> MAGNIFYING_GLASS = ITEMS.registerItem("magnifying_glass",
            properties -> new br.com.quantumindustries.item.ScientificInstrumentItem(Component.translatable("tooltip.quantumindustries.magnifying_glass.title"),
                    Component.translatable("tooltip.quantumindustries.magnifying_glass.description"),
                    properties),
            properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> FLAME_TEST_KIT = ITEMS.registerItem("flame_test_kit",
            properties -> new br.com.quantumindustries.item.ScientificInstrumentItem(Component.translatable("tooltip.quantumindustries.flame_test_kit.title"),
                    Component.translatable("tooltip.quantumindustries.flame_test_kit.description"),
                    properties),
            properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> MANUAL_BELLOWS = ITEMS.registerItem("manual_bellows",
            properties -> new br.com.quantumindustries.item.ScientificInstrumentItem(Component.translatable("tooltip.quantumindustries.manual_bellows.title"),
                    Component.translatable("tooltip.quantumindustries.manual_bellows.description"),
                    properties),
            properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> ASSAY_FLASK = ITEMS.registerItem("assay_flask",
            properties -> new br.com.quantumindustries.item.ScientificInstrumentItem(Component.translatable("tooltip.quantumindustries.assay_flask.title"),
                    Component.translatable("tooltip.quantumindustries.assay_flask.description"),
                    properties),
            properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> BRASS_WEIGHTS = ITEMS.registerItem("brass_weights",
            properties -> new br.com.quantumindustries.item.ScientificInstrumentItem(Component.translatable("tooltip.quantumindustries.brass_weights.title"),
                    Component.translatable("tooltip.quantumindustries.brass_weights.description"),
                    properties),
            properties -> properties.stacksTo(1));

    public static final DeferredItem<Item> ENERGY_INSPECTION_GOGGLES = ITEMS.registerItem(
            "energy_inspection_goggles", br.com.quantumindustries.item.EnergyInspectionGogglesItem::new,
            properties -> properties.stacksTo(1).component(
                    net.minecraft.core.component.DataComponents.EQUIPPABLE,
                    net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build()));

    public static final DeferredItem<Item> HEATED_IRON_INGOT = ITEMS.registerItem("heated_iron_ingot",
            properties -> new br.com.quantumindustries.item.HeatedIngotItem(Component.translatable("tooltip.quantumindustries.heated_iron_ingot.title"),
                    980,
                    properties),
            properties -> properties.stacksTo(16));
    public static final DeferredItem<Item> HEATED_COPPER_INGOT = ITEMS.registerItem("heated_copper_ingot",
            properties -> new br.com.quantumindustries.item.HeatedIngotItem(Component.translatable("tooltip.quantumindustries.heated_copper_ingot.title"),
                    850,
                    properties),
            properties -> properties.stacksTo(16));
    public static final DeferredItem<BlockItem> PNEUMATIC_TUBE = ITEMS.registerSimpleBlockItem(ModBlocks.PNEUMATIC_TUBE);
    public static final DeferredItem<BlockItem> BELLOWS_EJECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.BELLOWS_EJECTOR);
    public static final DeferredItem<BlockItem> GRAVITATIONAL_SORTER = ITEMS.registerSimpleBlockItem(ModBlocks.GRAVITATIONAL_SORTER);
    public static final DeferredItem<BlockItem> FLUID_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.FLUID_PIPE);
    public static final DeferredItem<BlockItem> GLASS_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.GLASS_PIPE);
    public static final DeferredItem<BlockItem> REFRACTORY_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.REFRACTORY_PIPE);
    public static final DeferredItem<BlockItem> CLOSED_REFRACTORY_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.CLOSED_REFRACTORY_PIPE);
    public static final DeferredItem<BlockItem> PERISTALTIC_PUMP = ITEMS.registerSimpleBlockItem(ModBlocks.PERISTALTIC_PUMP);
    public static final DeferredItem<BlockItem> SUBMERSIBLE_PUMP = ITEMS.registerSimpleBlockItem(ModBlocks.SUBMERSIBLE_PUMP);
    public static final DeferredItem<BlockItem> SETTLING_VAT = ITEMS.registerSimpleBlockItem(ModBlocks.SETTLING_VAT);
    public static final DeferredItem<BlockItem> FLUID_TANK = ITEMS.registerSimpleBlockItem(ModBlocks.FLUID_TANK);
    public static final DeferredItem<BlockItem> GAS_TANK = ITEMS.registerSimpleBlockItem(ModBlocks.GAS_TANK);
    public static final DeferredItem<BlockItem> GAS_BOTTLER = ITEMS.registerSimpleBlockItem(ModBlocks.GAS_BOTTLER);
    public static final DeferredItem<BlockItem> PRESSURE_RELIEF_VALVE = ITEMS.registerSimpleBlockItem(ModBlocks.PRESSURE_RELIEF_VALVE);
    public static final DeferredItem<BlockItem> GAS_COMPRESSOR = ITEMS.registerSimpleBlockItem(ModBlocks.GAS_COMPRESSOR);
    public static final DeferredItem<BlockItem> PRESSURE_REGULATOR = ITEMS.registerSimpleBlockItem(ModBlocks.PRESSURE_REGULATOR);
    public static final DeferredItem<Item> GEIGER_COUNTER = ITEMS.registerItem("geiger_counter",
            br.com.quantumindustries.item.personal.GeigerCounterItem::new);

    // Industrial suits: Scuba (F), Hazmat/Reactor (G), Exoskeleton (B)
    public static final DeferredItem<Item> SCUBA_HELMET = ITEMS.registerItem("scuba_helmet",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.SCUBA, net.minecraft.world.item.equipment.ArmorType.HELMET));
    public static final DeferredItem<Item> SCUBA_CHESTPLATE = ITEMS.registerItem("scuba_chestplate",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.SCUBA, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
    public static final DeferredItem<Item> SCUBA_LEGGINGS = ITEMS.registerItem("scuba_leggings",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.SCUBA, net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
    public static final DeferredItem<Item> SCUBA_BOOTS = ITEMS.registerItem("scuba_boots",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.SCUBA, net.minecraft.world.item.equipment.ArmorType.BOOTS));

    public static final DeferredItem<Item> HAZMAT_HELMET = ITEMS.registerItem("hazmat_helmet",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.HAZMAT, net.minecraft.world.item.equipment.ArmorType.HELMET));
    public static final DeferredItem<Item> HAZMAT_CHESTPLATE = ITEMS.registerItem("hazmat_chestplate",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.HAZMAT, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
    public static final DeferredItem<Item> HAZMAT_LEGGINGS = ITEMS.registerItem("hazmat_leggings",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.HAZMAT, net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
    public static final DeferredItem<Item> HAZMAT_BOOTS = ITEMS.registerItem("hazmat_boots",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.HAZMAT, net.minecraft.world.item.equipment.ArmorType.BOOTS));

    public static final DeferredItem<Item> EXOSKELETON_HELMET = ITEMS.registerItem("exoskeleton_helmet",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.EXOSKELETON, net.minecraft.world.item.equipment.ArmorType.HELMET));
    public static final DeferredItem<Item> EXOSKELETON_CHESTPLATE = ITEMS.registerItem("exoskeleton_chestplate",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.EXOSKELETON, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
    public static final DeferredItem<Item> EXOSKELETON_LEGGINGS = ITEMS.registerItem("exoskeleton_leggings",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.EXOSKELETON, net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
    public static final DeferredItem<Item> EXOSKELETON_BOOTS = ITEMS.registerItem("exoskeleton_boots",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.EXOSKELETON, net.minecraft.world.item.equipment.ArmorType.BOOTS));
    public static final DeferredItem<Item> CRYO_HELMET = ITEMS.registerItem("cryo_helmet",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.CRYO, net.minecraft.world.item.equipment.ArmorType.HELMET));
    public static final DeferredItem<Item> CRYO_CHESTPLATE = ITEMS.registerItem("cryo_chestplate",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.CRYO, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
    public static final DeferredItem<Item> CRYO_LEGGINGS = ITEMS.registerItem("cryo_leggings",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.CRYO, net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
    public static final DeferredItem<Item> CRYO_BOOTS = ITEMS.registerItem("cryo_boots",
            p -> new br.com.quantumindustries.item.personal.IndustrialSuitArmor(p, br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.CRYO, net.minecraft.world.item.equipment.ArmorType.BOOTS));

    // Refrigerator of the quantum computer, hung by hand inside the chamber
    public static final DeferredItem<Item> CRYOSTAT_MOUNT =
            ITEMS.registerItem("cryostat_mount", br.com.quantumindustries.facility.CabinetPartItem::new);
    public static final DeferredItem<Item> CRYOSTAT_STAGES =
            ITEMS.registerItem("cryostat_stages", br.com.quantumindustries.facility.CabinetPartItem::new);
    public static final DeferredItem<Item> NITROGEN_RISERS =
            ITEMS.registerItem("nitrogen_risers", br.com.quantumindustries.facility.CabinetPartItem::new);
    public static final DeferredItem<Item> CRYOSTAT_COIL =
            ITEMS.registerItem("cryostat_coil", br.com.quantumindustries.facility.CabinetPartItem::new);
    public static final DeferredItem<Item> QUANTUM_CHIP =
            ITEMS.registerItem("quantum_chip", br.com.quantumindustries.facility.CabinetPartItem::new);
    public static final DeferredItem<Item> SUPERCONDUCTING_COIL =
            ITEMS.registerItem("superconducting_coil", br.com.quantumindustries.facility.CabinetPartItem::new);

    public static final DeferredItem<Item> GALVANIC_ELECTROLYTE = ITEMS.registerItem("galvanic_electrolyte",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.galvanic_electrolyte.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.galvanic_electrolyte.spec_0"), Component.translatable("tooltip.quantumindustries.galvanic_electrolyte.spec_1")),
                    properties.craftRemainder(Items.GLASS_BOTTLE)));

    public static final DeferredItem<Item> PIGMENT_SEDIMENT = ITEMS.registerItem("pigment_sediment",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.pigment_sediment.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.pigment_sediment.spec_0"), Component.translatable("tooltip.quantumindustries.pigment_sediment.spec_1")),
                    properties));

    public static final DeferredItem<BlockItem> PIEZO_SWITCH = ITEMS.registerSimpleBlockItem(ModBlocks.PIEZO_SWITCH);
    public static final DeferredItem<BlockItem> LOAD_RELAY = ITEMS.registerSimpleBlockItem(ModBlocks.LOAD_RELAY);

    public static final DeferredItem<BlockItem> BELLOWS_BRAZIER = ITEMS.registerSimpleBlockItem(ModBlocks.BELLOWS_BRAZIER);

    public static final DeferredItem<Item> GOLD_SHEET = ITEMS.registerItem("gold_sheet",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.gold_sheet.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.gold_sheet.spec_0"), Component.translatable("tooltip.quantumindustries.gold_sheet.spec_1")),
                    properties));

    public static final DeferredItem<Item> GOLD_WIRE = ITEMS.registerItem("gold_wire",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.gold_wire.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.gold_wire.spec_0"), Component.translatable("tooltip.quantumindustries.gold_wire.spec_1")),
                    properties));
    public static final DeferredItem<BlockItem> WIRE_DRAWING_BENCH = ITEMS.registerSimpleBlockItem(ModBlocks.WIRE_DRAWING_BENCH);

    public static final DeferredItem<Item> EMPIRICAL_FIELD_NOTES =
            ITEMS.registerItem("empirical_field_notes", br.com.quantumindustries.assay.EmpiricalFieldNotesItem::new,
                    properties -> properties.stacksTo(1));

    public static final DeferredItem<Item> PRIMITIVE_MECHANICAL_CORE = ITEMS.registerItem("primitive_mechanical_core",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.primitive_mechanical_core.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.primitive_mechanical_core.spec_0"), Component.translatable("tooltip.quantumindustries.primitive_mechanical_core.spec_1")),
                    properties));

    public static final DeferredItem<BlockItem> BELLOWS_ALLOY_KILN = ITEMS.registerSimpleBlockItem(ModBlocks.BELLOWS_ALLOY_KILN);
    public static final DeferredItem<BlockItem> ELECTRIC_SAWMILL = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRIC_SAWMILL);
    public static final DeferredItem<BlockItem> ELECTRIC_ALLOY_SMELTER = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRIC_ALLOY_SMELTER);
    public static final DeferredItem<BlockItem> ELECTRIC_FURNACE = ITEMS.registerSimpleBlockItem(ModBlocks.ELECTRIC_FURNACE);
    public static final DeferredItem<BlockItem> JAW_CRUSHER = ITEMS.registerSimpleBlockItem(ModBlocks.JAW_CRUSHER);

    public static final DeferredItem<Item> HEATED_BRONZE_INGOT = ITEMS.registerItem("heated_bronze_ingot",
            properties -> new br.com.quantumindustries.item.HeatedIngotItem(Component.translatable("tooltip.quantumindustries.heated_bronze_ingot.title"),
                    760,
                    properties),
            properties -> properties.stacksTo(16));
    public static final DeferredItem<Item> HEATED_BRASS_INGOT = ITEMS.registerItem("heated_brass_ingot",
            properties -> new br.com.quantumindustries.item.HeatedIngotItem(Component.translatable("tooltip.quantumindustries.heated_brass_ingot.title"),
                    740,
                    properties),
            properties -> properties.stacksTo(16));
    public static final DeferredItem<Item> HEATED_STEEL_INGOT = ITEMS.registerItem("heated_steel_ingot",
            properties -> new br.com.quantumindustries.item.HeatedIngotItem(Component.translatable("tooltip.quantumindustries.heated_steel_ingot.title"),
                    1050,
                    properties),
            properties -> properties.stacksTo(16));

    public static final DeferredItem<Item> ELECTRUM_WIRE = ITEMS.registerItem("electrum_wire",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.electrum_wire.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.electrum_wire.spec_0"), Component.translatable("tooltip.quantumindustries.electrum_wire.spec_1")),
                    properties));

    public static final DeferredItem<Item> CONSTANTAN_WIRE = ITEMS.registerItem("constantan_wire",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.constantan_wire.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.constantan_wire.spec_0"), Component.translatable("tooltip.quantumindustries.constantan_wire.spec_1")),
                    properties));

    public static final DeferredItem<Item> CONSTANTAN_COIL = ITEMS.registerItem("constantan_coil",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.constantan_coil.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.constantan_coil.spec_0"), Component.translatable("tooltip.quantumindustries.constantan_coil.spec_1")),
                    properties));

    public static final DeferredItem<Item> HYDROCHLORIC_ACID = ITEMS.registerItem("hydrochloric_acid",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.hydrochloric_acid.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.hydrochloric_acid.spec_0"), Component.translatable("tooltip.quantumindustries.hydrochloric_acid.spec_1")),
                    properties.craftRemainder(Items.GLASS_BOTTLE)));

    public static final DeferredItem<Item> REFRACTORY_BRICK = ITEMS.registerItem("refractory_brick",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.refractory_brick.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.refractory_brick.spec_0"), Component.translatable("tooltip.quantumindustries.refractory_brick.spec_1")),
                    properties));

    public static final DeferredItem<Item> PHOSPHATE_FERTILIZER = ITEMS.registerItem("phosphate_fertilizer",
            br.com.quantumindustries.item.PhosphateFertilizerItem::new);

    public static final DeferredItem<Item> TIN_SHEET = ITEMS.registerItem("tin_sheet",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.tin_sheet.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.tin_sheet.spec_0"), Component.translatable("tooltip.quantumindustries.tin_sheet.spec_1")),
                    properties));

    public static final DeferredItem<Item> ZINC_SHEET = ITEMS.registerItem("zinc_sheet",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.zinc_sheet.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.zinc_sheet.spec_0"), Component.translatable("tooltip.quantumindustries.zinc_sheet.spec_1")),
                    properties));

    public static final DeferredItem<Item> BRONZE_GEAR = ITEMS.registerItem("bronze_gear",
            properties -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.bronze_gear.title"),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.bronze_gear.spec_0"), Component.translatable("tooltip.quantumindustries.bronze_gear.spec_1")),
                    properties));

    public static final java.util.Map<String, DeferredItem<Item>> METAL_DUSTS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<Item>> ALLOY_INGOTS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<Item>> ALLOY_NUGGETS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<Item>> ALLOY_SHEETS = new java.util.LinkedHashMap<>();

    public static final java.util.Map<String, DeferredItem<BlockItem>> STONE_ORE_ITEMS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<BlockItem>> DEEPSLATE_ORE_ITEMS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<Item>> RAW_MATERIALS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<Item>> INGOTS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<Item>> NUGGETS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String, DeferredItem<Item>> CHEMICAL_PRODUCTS = new java.util.LinkedHashMap<>();

    static {
        for (var dust : br.com.quantumindustries.material.CrushingCatalog.METAL_DUSTS) {
            METAL_DUSTS.put(dust.id(), ITEMS.registerItem(dust.dustId(),
                    props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.mineral_dust.title", Component.translatable("material.quantumindustries.metal." + dust.id() + ".name")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.mineral_dust.spec_0", dust.formula()), Component.translatable("tooltip.quantumindustries.mineral_dust.spec_1")),
                    props)));
        }

        for (var alloy : br.com.quantumindustries.material.AlloyCatalog.ALLOYS) {
            ALLOY_INGOTS.put(alloy.id(), ITEMS.registerItem(alloy.ingotId(),
                    props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.alloy_ingot.title", Component.translatable("material.quantumindustries.alloy." + alloy.id() + ".name")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.alloy_ingot.spec_0", alloy.formula()), Component.translatable("tooltip.quantumindustries.alloy_ingot.spec_1", Component.translatable("material.quantumindustries.alloy." + alloy.id() + ".description"))),
                    props)));
            ALLOY_NUGGETS.put(alloy.id(), ITEMS.registerItem(alloy.nuggetId(),
                    props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.alloy_nugget.title", Component.translatable("material.quantumindustries.alloy." + alloy.id() + ".name")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.alloy_nugget.spec_0", alloy.formula()), Component.translatable("tooltip.quantumindustries.alloy_nugget.spec_1")),
                    props)));
            ALLOY_SHEETS.put(alloy.id(), ITEMS.registerItem(alloy.sheetId(),
                    props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.alloy_sheet.title", Component.translatable("material.quantumindustries.alloy." + alloy.id() + ".name")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.alloy_sheet.spec_0", alloy.formula()), Component.translatable("tooltip.quantumindustries.alloy_sheet.spec_1")),
                    props)));
        }

        for (var mineral : br.com.quantumindustries.material.MineralCatalog.MINERALS) {
            STONE_ORE_ITEMS.put(mineral.id(), ITEMS.registerSimpleBlockItem(ModBlocks.STONE_ORES.get(mineral.id())));
            DEEPSLATE_ORE_ITEMS.put(mineral.id(), ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_ORES.get(mineral.id())));

            if (mineral.category() == br.com.quantumindustries.material.MineralCatalog.Category.METAL) {
                RAW_MATERIALS.put(mineral.productName(), ITEMS.registerItem(mineral.rawItemId(),
                        props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.mineral_raw.title", Component.translatable("material.quantumindustries.mineral." + mineral.id() + ".name")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.mineral_raw.spec_0", mineral.formula()), Component.translatable("tooltip.quantumindustries.mineral_raw.spec_1")),
                    props)));

                INGOTS.put(mineral.productName(), ITEMS.registerItem(mineral.ingotItemId(),
                        props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.mineral_ingot.title", Component.translatable("material.quantumindustries.mineral." + mineral.id() + ".product")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.mineral_ingot.spec_0"), Component.translatable("tooltip.quantumindustries.mineral_ingot.spec_1")),
                    props)));

                NUGGETS.put(mineral.productName(), ITEMS.registerItem(mineral.nuggetItemId(),
                        props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.mineral_nugget.title", Component.translatable("material.quantumindustries.mineral." + mineral.id() + ".product")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.mineral_nugget.spec_0"), Component.translatable("tooltip.quantumindustries.mineral_nugget.spec_1")),
                    props)));
            } else {
                CHEMICAL_PRODUCTS.put(mineral.id(), ITEMS.registerItem(mineral.productItemId(),
                        props -> new br.com.quantumindustries.item.ComponentMaterialItem(Component.translatable("tooltip.quantumindustries.mineral_chemical.title", Component.translatable("material.quantumindustries.mineral." + mineral.id() + ".product")),
                    java.util.List.of(Component.translatable("tooltip.quantumindustries.mineral_chemical.spec_0", mineral.formula()), Component.translatable("tooltip.quantumindustries.mineral_chemical.spec_1")),
                    props)));
            }
        }
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
        ModBlocks.register(eventBus);
    }
}
