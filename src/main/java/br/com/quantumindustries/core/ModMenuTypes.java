package br.com.quantumindustries.core;

import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import br.com.quantumindustries.menu.ResearchTableMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;

public class ModMenuTypes {
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.MachineProcessingMenu>> ELECTRIC_ALLOY_SMELTER_MENU;
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.MachineProcessingMenu>> JAW_CRUSHER_MENU;
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(net.minecraft.core.registries.Registries.MENU, "quantumindustries");
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.engineering.EngineeringMenu>> ENGINEERING_MENU =
            MENU_TYPES.register("engineering", () -> IMenuTypeExtension.create((id, inventory, buffer) ->
                    new br.com.quantumindustries.engineering.EngineeringMenu(id, inventory, buffer.readBlockPos(), buffer.readBoolean())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.ElectricSawmillMenu>> ELECTRIC_SAWMILL_MENU = MENU_TYPES.register("electric_sawmill", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.ElectricSawmillMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.ElectricFurnaceMenu>> ELECTRIC_FURNACE_MENU = MENU_TYPES.register("electric_furnace", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.ElectricFurnaceMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>,MenuType<br.com.quantumindustries.menu.ElectricalNetworkAnalyzerMenu>> ELECTRICAL_NETWORK_ANALYZER_MENU =
            MENU_TYPES.register("electrical_network_analyzer",()->IMenuTypeExtension.create((id,inv,buf)->new br.com.quantumindustries.menu.ElectricalNetworkAnalyzerMenu(id,inv,buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>,MenuType<br.com.quantumindustries.menu.RadioTowerMenu>> RADIO_TOWER_MENU =
            MENU_TYPES.register("radio_tower",()->IMenuTypeExtension.create((id,inv,buf)->new br.com.quantumindustries.menu.RadioTowerMenu(id,inv,buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.ThermalGeneratorMenu>> THERMAL_GENERATOR = MENU_TYPES.register("thermal_generator", () -> IMenuTypeExtension.create((id,inv,buf)->new br.com.quantumindustries.menu.ThermalGeneratorMenu(id,inv,buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.ThermoelectricMenu>> THERMOELECTRIC_MENU = MENU_TYPES.register("thermoelectric_generator", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.ThermoelectricMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.CombustionGeneratorMenu>> COMBUSTION_GENERATOR_MENU = MENU_TYPES.register("combustion_generator", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.CombustionGeneratorMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.SteamBoilerMenu>> STEAM_BOILER_MENU = MENU_TYPES.register("steam_boiler", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.SteamBoilerMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.SteamEngineMenu>> STEAM_ENGINE_MENU = MENU_TYPES.register("steam_engine", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.SteamEngineMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.RotaryConversionMenu>> ROTARY_CONVERSION = MENU_TYPES.register("rotary_conversion", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.RotaryConversionMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.hydro.HydroMenu>> HYDRO = MENU_TYPES.register("hydro", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.hydro.HydroMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.PressMenu>> PRESS_MENU =
            MENU_TYPES.register("electromechanical_press", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.PressMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.WireDrawingMenu>> WIRE_DRAWING_MENU =
            MENU_TYPES.register("wire_drawing_bench", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.WireDrawingMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.FactoryMenu>> FACTORY_MENU =
            MENU_TYPES.register("factory", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.FactoryMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.FacilityMenu>> FACILITY_MENU =
            MENU_TYPES.register("facility", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.FacilityMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.StationMenu>> RETURN_MENU =
            MENU_TYPES.register("return_station", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.StationMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.ComputerMenu>> COMPUTER_MENU =
            MENU_TYPES.register("quantum_computer", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.ComputerMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.BankMenu>> BANK_MENU =
            MENU_TYPES.register("atomic_bank", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.BankMenu(id, inv, buf.readBlockPos())));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.PlantMenu>> PLANT_MENU =
            MENU_TYPES.register("plant", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.PlantMenu(id, inv, buf.readBlockPos(),
                            buf.readEnum(br.com.quantumindustries.production.Station.class))));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.BiofuelMenu>> BIOFUEL_MENU =
            MENU_TYPES.register("biofuel", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new br.com.quantumindustries.menu.BiofuelMenu(id, inv, buf.readBlockPos(), buf.readBoolean())));
    static {
        JAW_CRUSHER_MENU = MENU_TYPES.register("jaw_crusher", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.MachineProcessingMenu(id, inv, buf.readBlockPos(), true)));
        ELECTRIC_ALLOY_SMELTER_MENU = MENU_TYPES.register("electric_alloy_smelter", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.MachineProcessingMenu(id, inv, buf.readBlockPos(), false)));
    }
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<br.com.quantumindustries.menu.EmpiricalAssayBenchMenu>> EMPIRICAL_ASSAY_MENU = MENU_TYPES.register("empirical_assay_bench", () -> IMenuTypeExtension.create((id, inv, buf) -> new br.com.quantumindustries.menu.EmpiricalAssayBenchMenu(id, inv, buf.readBlockPos())));

    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<ResearchTableMenu>> RESEARCH_TABLE_MENU =
            MENU_TYPES.register("research_table_menu", () -> IMenuTypeExtension.create(ResearchTableMenu::createMenu));


    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<QuantumGuidebookMenu>> QUANTUM_GUIDEBOOK_MENU =
            MENU_TYPES.register("quantum_guidebook_menu", () -> IMenuTypeExtension.create(QuantumGuidebookMenu::read));

    public static void register(IEventBus eventBus) {
        MENU_TYPES.register(eventBus);
    }
}
