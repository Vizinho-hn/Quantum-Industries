package br.com.quantumindustries;

import br.com.quantumindustries.command.ResearchCommands;
import br.com.quantumindustries.core.ModCreativeTabs;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.core.ModSounds;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.recipe.ModRecipes;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import br.com.quantumindustries.item.PersonalProductionConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

@Mod(QuantumIndustries.MODID)
public class QuantumIndustries {
    public static final String MODID = "quantumindustries";
    public static final Logger LOGGER = LogUtils.getLogger();

    public QuantumIndustries(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, br.com.quantumindustries.world.prospecting.ProspectingConfig.SPEC, "quantumindustries-prospecting-server.toml");
        container.registerConfig(ModConfig.Type.SERVER, PersonalProductionConfig.SPEC, "quantumindustries-personal-server.toml");
        modEventBus.addListener(br.com.quantumindustries.item.personal.PersonalEquipmentAction::register);
        modEventBus.addListener(br.com.quantumindustries.item.personal.PhaseAction::register);
        modEventBus.addListener(br.com.quantumindustries.item.personal.SwarmAction::register);
        modEventBus.addListener(br.com.quantumindustries.item.personal.CamouflageAction::register);
        modEventBus.addListener(br.com.quantumindustries.item.personal.TerminalAction::register);
        modEventBus.addListener(br.com.quantumindustries.facility.ChunkKeeper::register);
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(br.com.quantumindustries.engineering.EngineeringProtocol::register);
        br.com.quantumindustries.world.prospecting.ReserveFeature.FEATURES.register(modEventBus);
        br.com.quantumindustries.world.prospecting.ReserveFeature.ATTACHMENTS.register(modEventBus);
        br.com.quantumindustries.facility.StellarProgress.ATTACHMENTS.register(modEventBus);
        br.com.quantumindustries.orders.MachineReceiver.ATTACHMENTS.register(modEventBus);
        br.com.quantumindustries.facility.OrbitalLinks.TICKETS.register(modEventBus);
        ModItems.register(modEventBus);
        br.com.quantumindustries.fluid.Biofuel.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModMenuTypes.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModSounds.register(modEventBus);
        modEventBus.addListener(br.com.quantumindustries.fluid.ModFluidCapabilities::register);
        modEventBus.addListener(br.com.quantumindustries.inspection.InspectionNetworking::register);
        modEventBus.addListener(br.com.quantumindustries.orders.FactoryReport::register);
        modEventBus.addListener(br.com.quantumindustries.orders.TerminalLink::register);
        modEventBus.addListener(br.com.quantumindustries.orders.CatalogReport::register);
        modEventBus.addListener(br.com.quantumindustries.orders.CascadeReport::register);
        modEventBus.addListener(br.com.quantumindustries.orders.InsightReport::register);
        NeoForge.EVENT_BUS.addListener(ResearchCommands::register);
        NeoForge.EVENT_BUS.addListener(br.com.quantumindustries.engineering.EngineeringCommands::register);
        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.register(br.com.quantumindustries.mechanical.KineticNetworkManager.class);
        modEventBus.addListener(br.com.quantumindustries.mechanical.KineticNetworking::register);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Quantum Industries - Common setup complete");
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        br.com.quantumindustries.orders.CatalogReport.prepare(event.getServer().overworld());
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("Quantum Industries - Server starting");
    }
}
