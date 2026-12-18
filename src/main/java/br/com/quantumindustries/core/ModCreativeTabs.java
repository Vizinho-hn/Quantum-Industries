package br.com.quantumindustries.core;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, QuantumIndustries.MODID);

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.quantumindustries.main"))
                .icon(() -> new ItemStack(ModItems.SCIENTIFIC_ANALYZER.get()))
                .displayItems((parameters, output) -> {
                    output.accept(ModItems.MINING_HAMMER.get());
                    output.accept(ModItems.MECHANICAL_EXCAVATOR.get());
                    output.accept(ModItems.IMPACT_PICKAXE.get());
                    output.accept(ModItems.PROSPECTING_COMPASS.get());
                    output.accept(ModItems.GEOLOGICAL_HAMMER.get());
                    output.accept(ModItems.ORE_POUCH.get());
                    output.accept(ModItems.MODULAR_BACKPACK.get());
                    output.accept(ModItems.BACKPACK_EXPANSION.get());
                    output.accept(ModItems.PORTABLE_WORKBENCH.get());
                    output.accept(ModItems.MINING_HELMET.get());
                    output.accept(ModItems.MECHANICAL_SCYTHE.get());
                    output.accept(ModItems.PORTABLE_SAW.get());
                    output.accept(ModItems.RETRACTABLE_GRAPPLING_HOOK.get());
                    output.accept(ModItems.SCIENTIFIC_ANALYZER_TIER_1.get());
                    output.accept(ModItems.SCIENTIFIC_ANALYZER.get());
                    output.accept(ModItems.QUANTUM_VAULT.get());
                    output.accept(ModItems.EMPIRICAL_ASSAY_BENCH.get());
                    output.accept(ModItems.COPPER_WIRE.get());
                    output.accept(ModItems.INSULATED_COPPER_WIRE.get());
                    output.accept(ModItems.TEST_PROBES.get());
                    output.accept(ModItems.QUANTUM_GUIDEBOOK.get());
                    output.accept(ModItems.EMPIRICAL_FIELD_NOTES.get());
                    output.accept(ModItems.COPPER_BUSBAR.get());
                    output.accept(ModItems.INSULATED_CONDUIT.get());
                    output.accept(ModItems.GOLD_SHEET.get());
                    output.accept(ModItems.GOLD_WIRE.get());
                    output.accept(ModItems.HEATED_IRON_INGOT.get());
                    output.accept(ModItems.HEATED_COPPER_INGOT.get());
                    output.accept(ModItems.MANUAL_HAMMER.get());
                    output.accept(ModItems.CONFIGURATION_WRENCH.get());
                    output.accept(ModItems.IRON_SHEET.get());
                    output.accept(ModItems.COPPER_SHEET.get());
                    output.accept(ModItems.IRON_GEAR.get());
                    output.accept(ModItems.MECHANICAL_SHAFT.get());
                    output.accept(ModItems.HAND_CRANK.get());
                    output.accept(ModItems.COPPER_COIL.get());
                    output.accept(ModItems.PERMANENT_MAGNET.get());
                    output.accept(ModItems.LAMINATED_IRON_CORE.get());
                    output.accept(ModItems.EXCITATION_COIL.get());
                    output.accept(ModItems.ELECTROMAGNETIC_ROTOR.get());
                    output.accept(ModItems.GENERATOR_STATOR.get());
                    output.accept(ModItems.PRIMITIVE_RECTIFIER.get());
                    output.accept(ModItems.VOLTAGE_REGULATOR.get());
                    output.accept(ModItems.ELECTROMECHANICAL_FRAME.get());
                    output.accept(ModItems.PRIMITIVE_MECHANICAL_CORE.get());
                    output.accept(ModItems.FORMING_BENCH.get());
                    output.accept(ModItems.MECHANICAL_SAWMILL.get());
                    output.accept(ModItems.ELECTRIC_SAWMILL.get());
                    output.accept(ModItems.MANUAL_GRAIN_MILL.get());
                    output.accept(ModItems.STONE_MILL.get());
                    output.accept(ModItems.SCREW_PRESS.get());
                    output.accept(ModItems.PLANT_GREASE.get());
                    output.accept(ModItems.OILSEED_MEAL.get());
                    output.accept(ModItems.FIBER_FILTER.get());
                    output.accept(ModItems.QUARTZ_GRIT.get());
                    output.accept(ModItems.PRECISION_LATHE.get());
                    output.accept(ModItems.ATMOSPHERIC_COLLECTOR.get());
                    output.accept(ModItems.AIR_COMPRESSOR.get());
                    output.accept(ModItems.HEAT_EXCHANGER.get());
                    output.accept(ModItems.CRYOGENIC_COLUMN.get());
                    output.accept(ModItems.ELECTROLYTIC_CELL.get());
                    output.accept(ModItems.REFLUX_HEAD.get());
                    output.accept(ModItems.COPPER_IMPELLER.get());
                    output.accept(ModItems.POLISHED_LENS.get());
                    output.accept(ModItems.SILICON_WAFER.get());
                    output.accept(ModItems.COPPER_SOLUTION.get());
                    output.accept(ModItems.EMPTY_CYLINDER.get());
                    output.accept(ModItems.OXYGEN_CYLINDER.get());
                    output.accept(ModItems.NITROGEN_CYLINDER.get());
                    output.accept(ModItems.CINDER_CRYSTAL.get());
                    output.accept(ModItems.ECHO_CONDENSATE.get());
                    output.accept(ModItems.COOLED_WAFER.get());
                    output.accept(ModItems.FILTERED_AIR.get());
                    output.accept(ModItems.COMPRESSED_AIR.get());
                    output.accept(ModItems.LIQUID_AIR.get());
                    output.accept(ModItems.FILTERED_CINDER.get());
                    output.accept(ModItems.COMPRESSED_CINDER.get());
                    output.accept(ModItems.LIQUID_CINDER.get());
                    output.accept(ModItems.FILTERED_ECHO.get());
                    output.accept(ModItems.COMPRESSED_ECHO.get());
                    output.accept(ModItems.LIQUID_ECHO.get());
                    output.accept(ModItems.MATERIAL_ANALYZER.get());
                    output.accept(ModItems.MATTER_DECOMPOSER.get());
                    output.accept(ModItems.ATOMIC_BANK.get());
                    output.accept(ModItems.MATTER_ASSEMBLER.get());
                    output.accept(ModItems.ANALYSIS_FILM.get());
                    output.accept(ModItems.FLOUR.get());
                    output.accept(ModItems.WOOD_PULP.get());
                    output.accept(ModItems.BREAD_DOUGH.get());
                    output.accept(ModItems.RUSTIC_BREAD.get());
                    output.accept(ModItems.MECHANICAL_SHAFT_BLOCK.get());
                    output.accept(ModItems.PRIMITIVE_WATER_WHEEL.get());
                    output.accept(ModItems.SMALL_COGWHEEL.get());
                    output.accept(ModItems.COMPACT_GEARBOX.get());
                    output.accept(ModItems.MECHANICAL_CONVEYOR.get());
                    output.accept(ModItems.LARGE_COGWHEEL.get());
                    output.accept(ModItems.IRON_FLYWHEEL.get());
                    output.accept(ModItems.GRAVITY_WINCH.get());
                    output.accept(ModItems.MAINSPRING_DRUM.get());
                    output.accept(ModItems.MECHANICAL_PULLEY.get());
                    output.accept(ModItems.MEDIUM_WATER_WHEEL.get());
                    output.accept(ModItems.LARGE_WATER_WHEEL.get());
                    output.accept(ModItems.DRIVE_BELT.get());
                    output.accept(ModItems.ENERGY_INSPECTION_GOGGLES.get());
                    output.accept(ModItems.MANUAL_DYNAMO.get());
                    output.accept(br.com.quantumindustries.item.VoltaicPileItem.withEnergy(
                            br.com.quantumindustries.energy.VoltaicCharge.CAPACITY));
                    output.accept(ModItems.DEPLETED_VOLTAIC_PILE.get());
                    output.accept(ModItems.CREATIVE_ENERGY_SOURCE.get());
                    output.accept(ModItems.LEAD_ACID_ACCUMULATOR.get());
                    output.accept(ModItems.ELECTROMECHANICAL_PRESS.get());
                    output.accept(ModItems.MAGNIFYING_GLASS.get());
                    output.accept(ModItems.FLAME_TEST_KIT.get());
                    output.accept(ModItems.BRASS_WEIGHTS.get());
                    output.accept(ModItems.MANUAL_BELLOWS.get());
                    output.accept(ModItems.ASSAY_FLASK.get());
                    output.accept(ModItems.WIRE_DRAWING_BENCH.get());
                    output.accept(ModItems.BELLOWS_BRAZIER.get());
                    output.accept(ModItems.PIEZO_SWITCH.get());
                    output.accept(ModItems.LOAD_RELAY.get());
                    output.accept(ModItems.INDUSTRIAL_CIRCUIT_SWITCH.get());
                    output.accept(ModItems.ELECTRICAL_NETWORK_ANALYZER.get());
                    output.accept(ModItems.RADIO_TOWER.get());
                    output.accept(ModItems.WIND_TURBINE.get());
                    output.accept(ModItems.SOLAR_PANEL.get());
                    output.accept(ModItems.ELECTROMAGNETIC_GENERATOR.get());
                    output.accept(ModItems.ELECTRIC_MOTOR.get());
                    output.accept(ModItems.GAS_TRANSPORTER.get());
                    output.accept(ModItems.STEAM_BOILER.get());
                    output.accept(ModItems.STEAM_ENGINE.get());
                    output.accept(ModItems.THERMOELECTRIC_GENERATOR.get());
                    output.accept(ModItems.THERMAL_GENERATOR.get());
                    output.accept(ModItems.COMBUSTION_GENERATOR.get());
                    output.accept(ModItems.BIOMASS_VAT.get());
                    output.accept(ModItems.BIOFUEL_GENERATOR.get());
                    output.accept(ModItems.ORGANIC_RESIDUE.get());
                    output.accept(ModItems.COPPER_HEATSINK.get());
                    output.accept(ModItems.ALUMINUM_HEATSINK.get());
                    output.accept(ModItems.THERMAL_FAN.get());
                    output.accept(ModItems.PNEUMATIC_TUBE.get());
                    output.accept(ModItems.BELLOWS_EJECTOR.get());
                    output.accept(ModItems.GRAVITATIONAL_SORTER.get());
                    output.accept(ModItems.FLUID_PIPE.get());
                    output.accept(ModItems.GLASS_PIPE.get());
                    output.accept(ModItems.CLOSED_REFRACTORY_PIPE.get());
                    output.accept(ModItems.REFRACTORY_PIPE.get());
                    output.accept(ModItems.PERISTALTIC_PUMP.get());
                    output.accept(ModItems.SETTLING_VAT.get());
                    output.accept(ModItems.GALVANIC_ELECTROLYTE.get());
                    output.accept(ModItems.PIGMENT_SEDIMENT.get());
                    output.accept(ModItems.SULFURIC_ACID.get());
                    output.accept(ModItems.EBONITE_ROD.get());

                    // --- RECURSOS E MINERAIS EXPANDIDOS ---
                    output.accept(ModItems.BELLOWS_ALLOY_KILN.get());
                    output.accept(ModItems.ELECTRIC_ALLOY_SMELTER.get());
                    output.accept(ModItems.ELECTRIC_FURNACE.get());
                    output.accept(ModItems.JAW_CRUSHER.get());
                    output.accept(ModItems.LEAD_SHEET.get());
                    output.accept(ModItems.LEAD_BLOCK.get());
                    output.accept(ModItems.TIN_SHEET.get());
                    output.accept(ModItems.ZINC_SHEET.get());
                    output.accept(ModItems.BRONZE_GEAR.get());
                    output.accept(ModItems.ELECTRUM_WIRE.get());
                    output.accept(ModItems.CONSTANTAN_WIRE.get());
                    output.accept(ModItems.CONSTANTAN_COIL.get());
                    output.accept(ModItems.HYDROCHLORIC_ACID.get());
                    output.accept(ModItems.REFRACTORY_BRICK.get());
                    output.accept(ModItems.PHOSPHATE_FERTILIZER.get());
                    output.accept(ModItems.HEATED_BRONZE_INGOT.get());
                    output.accept(ModItems.HEATED_BRASS_INGOT.get());
                    output.accept(ModItems.HEATED_STEEL_INGOT.get());
                    for (var dust : ModItems.METAL_DUSTS.values()) output.accept(dust.get());
                    for (var ingot : ModItems.ALLOY_INGOTS.values()) output.accept(ingot.get());
                    for (var nugget : ModItems.ALLOY_NUGGETS.values()) output.accept(nugget.get());
                    for (var sheet : ModItems.ALLOY_SHEETS.values()) output.accept(sheet.get());
                    for (var ore : ModItems.STONE_ORE_ITEMS.values()) output.accept(ore.get());
                    for (var ore : ModItems.DEEPSLATE_ORE_ITEMS.values()) output.accept(ore.get());
                    for (var raw : ModItems.RAW_MATERIALS.values()) output.accept(raw.get());
                    for (var ingot : ModItems.INGOTS.values()) output.accept(ingot.get());
                    for (var nugget : ModItems.NUGGETS.values()) output.accept(nugget.get());
                    for (var chem : ModItems.CHEMICAL_PRODUCTS.values()) output.accept(chem.get());
                })
                .build());
    }

    private ModCreativeTabs() {}

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
