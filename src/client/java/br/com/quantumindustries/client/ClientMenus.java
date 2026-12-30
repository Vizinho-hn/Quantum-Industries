package br.com.quantumindustries.client;

import br.com.quantumindustries.core.ModMenuTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ClientMenus {
    private ClientMenus() {}
    @SubscribeEvent
    public static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(br.com.quantumindustries.core.ModBlocks.EMPIRICAL_ASSAY_ENTITY.get(), br.com.quantumindustries.client.renderer.EmpiricalAssayRenderer::new);
        event.registerBlockEntityRenderer(br.com.quantumindustries.core.ModBlocks.QUANTUM_VAULT_ENTITY.get(), br.com.quantumindustries.client.renderer.QuantumVaultRenderer::new);
    }

    @SubscribeEvent
    public static void registerPictures(net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent event) {
        event.register(br.com.quantumindustries.client.assay.AssayPictureState.class, br.com.quantumindustries.client.assay.AssayPictureRenderer::new);
    }
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.ELECTRICAL_NETWORK_ANALYZER_MENU.get(), br.com.quantumindustries.client.gui.ElectricalNetworkAnalyzerScreen::new);
        event.register(ModMenuTypes.RADIO_TOWER_MENU.get(), br.com.quantumindustries.client.gui.RadioTowerScreen::new);
        event.register(ModMenuTypes.FACTORY_MENU.get(), br.com.quantumindustries.client.gui.FactoryScreen::new);
        event.<br.com.quantumindustries.menu.FacilityMenu, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<br.com.quantumindustries.menu.FacilityMenu>>register(
                ModMenuTypes.FACILITY_MENU.get(), (menu, inventory, title) -> menu.machine() != null && menu.machine().reactor()
                        ? new br.com.quantumindustries.client.gui.ReactorScreen(menu, inventory, title)
                        : new br.com.quantumindustries.client.gui.FacilityScreen(menu, inventory, title));
        event.register(ModMenuTypes.RETURN_MENU.get(), br.com.quantumindustries.client.gui.StationScreen::new);
        br.com.quantumindustries.orders.QuantumComputer.setClientLoadListener(
                br.com.quantumindustries.client.gui.TerminalNames::request);
        event.register(ModMenuTypes.COMPUTER_MENU.get(), br.com.quantumindustries.client.gui.ComputerScreen::new);
        event.register(ModMenuTypes.BANK_MENU.get(), br.com.quantumindustries.client.gui.BankScreen::new);
        event.register(ModMenuTypes.PLANT_MENU.get(), br.com.quantumindustries.client.gui.PlantScreen::new);
        event.register(ModMenuTypes.BIOFUEL_MENU.get(), br.com.quantumindustries.client.gui.BiofuelScreen::new);
        event.register(ModMenuTypes.WIRE_DRAWING_MENU.get(), br.com.quantumindustries.client.gui.WireDrawingScreen::new);
        event.register(ModMenuTypes.PRESS_MENU.get(), br.com.quantumindustries.client.gui.PressScreen::new);
        event.register(ModMenuTypes.THERMAL_GENERATOR.get(), br.com.quantumindustries.client.gui.ThermalGeneratorScreen::new);
        event.register(ModMenuTypes.THERMOELECTRIC_MENU.get(), br.com.quantumindustries.client.gui.ThermoelectricScreen::new);
        event.register(ModMenuTypes.COMBUSTION_GENERATOR_MENU.get(), br.com.quantumindustries.client.gui.CombustionGeneratorScreen::new);
        event.register(ModMenuTypes.STEAM_BOILER_MENU.get(), br.com.quantumindustries.client.gui.SteamBoilerScreen::new);
        event.register(ModMenuTypes.STEAM_ENGINE_MENU.get(), br.com.quantumindustries.client.gui.SteamEngineScreen::new);
        event.register(ModMenuTypes.ROTARY_CONVERSION.get(), br.com.quantumindustries.client.gui.RotaryConversionScreen::new);
        event.register(ModMenuTypes.HYDRO.get(), br.com.quantumindustries.client.gui.HydroScreen::new);
        event.register(ModMenuTypes.ELECTRIC_SAWMILL_MENU.get(), br.com.quantumindustries.client.gui.ElectricSawmillScreen::new);
        event.register(ModMenuTypes.ELECTRIC_FURNACE_MENU.get(), br.com.quantumindustries.client.gui.ElectricFurnaceScreen::new);
        event.register(ModMenuTypes.ELECTRIC_ALLOY_SMELTER_MENU.get(), br.com.quantumindustries.client.gui.ElectricAlloySmelterScreen::new);
        event.register(ModMenuTypes.JAW_CRUSHER_MENU.get(), br.com.quantumindustries.client.gui.MachineProcessingScreen::new);
        br.com.quantumindustries.client.engineering.EngineeringProjectionRenderer.install();
        event.register(ModMenuTypes.ENGINEERING_MENU.get(), br.com.quantumindustries.client.engineering.EngineeringScreen::new);
        event.register(ModMenuTypes.RESEARCH_TABLE_MENU.get(), ResearchTableScreen::new);
        event.register(ModMenuTypes.EMPIRICAL_ASSAY_MENU.get(), br.com.quantumindustries.client.gui.EmpiricalAssayBenchScreen::new);
        event.register(ModMenuTypes.QUANTUM_GUIDEBOOK_MENU.get(), QuantumGuidebookScreen::new);
    }
}
