package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.assay.InstrumentalAnalysis;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import br.com.quantumindustries.block.entity.ResearchTableBlockEntity;
import br.com.quantumindustries.client.ResearchTableScreen;
import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Capture the actual client renderer with the server's synchronized research flags. */
@EventBusSubscriber(modid = "quantumindustries")
public final class MaterialSciencePreview {
    private static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity activeFurnace;

    @SubscribeEvent
    public static void energize(net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event) {
        if (activeFurnace != null) activeFurnace.receiveEnergy(32);
    }

    private static void furnace(ServerPlayer player, boolean copper) {
        var pos = player.blockPosition().west();
        var level = player.level();
        level.setBlock(pos, ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
        activeFurnace = (br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity) level.getBlockEntity(pos);
        activeFurnace.bind(player);
        var inv = activeFurnace.menuInventory();
        inv.setItem(0, new ItemStack(Items.RAW_IRON, 32));
        inv.setItem(2, new ItemStack(copper ? ModItems.COPPER_COIL.get() : ModItems.CONSTANTAN_COIL.get()));
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (id, inventory, owner) -> new br.com.quantumindustries.menu.ElectricFurnaceMenu(id, inventory, pos),
                net.minecraft.network.chat.Component.translatable(activeFurnace.TITLE_KEY)), pos);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (System.getProperty("quantumindustries.sciencePreview") == null
                || !(event.getEntity() instanceof ServerPlayer player)) return;
        var pos = player.blockPosition().east();
        var level = player.level();
        level.setBlock(pos, ModBlocks.RESEARCH_TABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        player.setGameMode(GameType.SURVIVAL);
        player.setInvulnerable(true);
        player.getPersistentData().remove(InstrumentalAnalysis.KEY);
        player.getInventory().add(new ItemStack(Items.COPPER_INGOT));
        player.getInventory().add(new ItemStack(ModItems.ALLOY_INGOTS.get("constantan").get()));
        player.getPersistentData().remove(br.com.quantumindustries.research.MaterialCharacterization.KEY);
        br.com.quantumindustries.research.WorldResearchData.get(level).unlockAll(player);
        player.getInventory().add(new ItemStack(Items.PAPER, 5));
        player.getInventory().add(new ItemStack(Items.QUARTZ, 2));
        player.getInventory().add(new ItemStack(Items.DIAMOND));
        player.getInventory().add(new ItemStack(Items.AMETHYST_SHARD));
        player.openMenu((ResearchTableBlockEntity) level.getBlockEntity(pos), pos);
    }

    @EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
    public static final class Client {
        private static int ticks;
        private static int furnaceTicks;
        private static int elapsedTicks;
        private static void openFurnace(Minecraft game, boolean copper) {
            var server = game.getSingleplayerServer();
            var id = game.player.getUUID();
            server.execute(() -> furnace(server.getPlayerList().getPlayer(id), copper));
        }

        private static void click(ResearchTableScreen screen, int x, int y) {
            float scale = Math.min((screen.width - 8f) / 576, (screen.height - 8f) / 432);
            double left = (screen.width - 576 * scale) / 2;
            double top = (screen.height - 432 * scale) / 2;
            screen.mouseClicked(new MouseButtonEvent(left + x * scale, top + y * scale,
                    new MouseButtonInfo(0, 0)), false);
        }

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            String language = System.getProperty("quantumindustries.sciencePreview");
            if (language == null) return;
            var game = Minecraft.getInstance();
            game.getToastManager().clear();
            if (game.player != null && ++elapsedTicks > 450)
                throw new IllegalStateException("Material science preview did not finish");

            if (game.screen instanceof br.com.quantumindustries.client.gui.ElectricFurnaceScreen heater) {
                furnaceTicks++;
                if (furnaceTicks == 18 || furnaceTicks == 48) {
                    if (heater.getMenu().terminalMilliVolts() <= 0 || heater.getMenu().currentMilliAmps() <= 0)
                        throw new IllegalStateException("Missing operating telemetry");
                    String coil = furnaceTicks < 30 ? "copper" : "constantan";
                    Screenshot.grab(game.gameDirectory, coil + "-" + language + ".png", game.getMainRenderTarget(), 1,
                            c -> System.out.println("SCIENCE_PREVIEW " + c.getString()));
                }
                if (furnaceTicks == 26) openFurnace(game, false);
                if (furnaceTicks == 65) game.stop();
                return;
            }
            if (!(game.screen instanceof ResearchTableScreen screen)) return;
            int constantan = InstrumentalAnalysis.profiles().stream().map(InstrumentalAnalysis.Profile::id)
                    .toList().indexOf("constantan");
            ticks++;
            if (ticks == 5) click(screen, 165, 48);
            if (ticks == 10) click(screen, 305, 80);
            if (ticks == 15) click(screen, 230, 113);
            if (ticks == 25) click(screen, 230, 113 + 13 * constantan);
            if (ticks == 60) {
                if (!screen.getMenu().instrumentalKnown(0) || !screen.getMenu().instrumentalKnown(constantan))
                    throw new IllegalStateException("MK2 analysis did not synchronize both player records");
                if (!game.getLanguageManager().getSelected().equals(language))
                    throw new IllegalStateException("Wrong preview language: " + game.getLanguageManager().getSelected());
                Screenshot.grab(game.gameDirectory, "mk2-" + language + ".png", game.getMainRenderTarget(), 1,
                        c -> System.out.println("SCIENCE_PREVIEW " + c.getString()));
            }
            if (ticks == 70) click(screen, 478, 48);
            if (ticks == 75) click(screen, 326, 80);
            if (ticks == 82 || ticks == 92 || ticks == 102) click(screen, 230, 277);
            if (ticks == 118) click(screen, 417, 277);
            if (ticks == 140) {
                if (screen.getMenu().characterizationLevel() != 3 || !screen.getMenu().materialBlueprintIssued())
                    throw new IllegalStateException("Quartz characterization did not reach export");
                Screenshot.grab(game.gameDirectory, "quartz-" + language + ".png", game.getMainRenderTarget(), 1,
                        c -> System.out.println("SCIENCE_PREVIEW " + c.getString()));
            }
            if (ticks == 150) openFurnace(game, true);
        }
    }
}
