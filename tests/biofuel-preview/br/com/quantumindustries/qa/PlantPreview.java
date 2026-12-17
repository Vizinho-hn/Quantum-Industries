package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.PlantScreen;
import br.com.quantumindustries.client.production.PlantRecipes;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.PlantMenu;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.PlantRecipe;
import br.com.quantumindustries.production.Station;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.production.Station.*;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PlantPreview {
    private enum View {
        LATHE(40), CUT(20), PANEL(15), PAUSED(15), NEXT(16), RESUMED(16), FINISH(52),
        INTAKE(22), COLLECT(37), CLEAN(22), COMPRESS(40), HIGH(29), CHILLER(24), COLD(49), LIQUID(42),
        TOWER(22), FRACTION(49), COLUMN_PANEL(28), GASES(33), ETCH(49), WAFER(52), COOL(49), CYCLE(54), LINE(32);
        final int delay;
        View(int delay) { this.delay = delay; }
        boolean menu() { return ordinal() >= PANEL.ordinal() && ordinal() <= RESUMED.ordinal() || this == COLUMN_PANEL; }
    }
    private static final boolean RUN = "plant".equals(System.getProperty("quantumindustries.productionPreview"));
    private static final boolean CLIPS = Boolean.getBoolean("quantumindustries.captureFrames");
    private static volatile View requested = View.LATHE, applied;
    private static volatile boolean ready, captured;
    private static volatile int sceneAge;
    private static int ticks, age, frames, movieFrame, accepted, atPause;
    private static boolean saving, acted;

    private static PlantBlockEntity current(ServerLevel level) {
        return (PlantBlockEntity) level.getBlockEntity(ORIGIN);
    }
    private static PlantBlockEntity place(ServerLevel level, Station type, BlockPos pos) {
        level.setBlockAndUpdate(pos, type.block().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        return (PlantBlockEntity) level.getBlockEntity(pos);
    }
    private static PlantBlockEntity install(ServerLevel level, Station type) {
        level.setBlockAndUpdate(ORIGIN.above(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(ORIGIN.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        accepted = 0;
        return place(level, type, ORIGIN);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(requested + " " + message);
    }
    private static void put(ServerLevel level, ItemStack stock) {
        check(current(level).supply(stock) && stock.isEmpty(), "failed to insert " + stock);
    }
    private static void put(ServerLevel level, ItemLike item, int count) { put(level, new ItemStack(item, count)); }

    private static ItemStack take(ServerLevel level, ItemLike item, int amount, int cost) {
        var machine = current(level);
        var result = machine.takeProduct(64);
        check(result.is(item.asItem()) && result.getCount() == amount, "unexpected result " + result);
        check(accepted - machine.energy() == cost, "spent " + (accepted - machine.energy()) + " FE, expected " + cost);
        return result;
    }
    private static void feed(ServerLevel level, Station next, ItemLike item, int cost) {
        var result = take(level, item, 1, cost);
        install(level, next);
        put(level, result);
    }
    private static void menu(ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        player.connection.teleport(8.5, 148, 11.3, 180, 19);
    }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!RUN || !ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        if (++ticks == 1) {
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            SupplyLinePreview.shop(level);
            camera(player, ORIGIN, 1.8, 151, 25);
        }
        if (ticks < 35) return;
        View view = requested;
        if (view != applied) {
            age = 0;
            switch (view) {
                case LATHE -> {
                    check(PlantRecipe.all(level).size() >= 21, "server recipe sync " + PlantRecipe.all(level).size());
                    br.com.quantumindustries.engineering.TechnologyCatalog.validate();
                    install(level, PRECISION_LATHE);
                    camera(player, ORIGIN, 1.6, 146, 24);
                }
                case CUT -> {
                    put(level, Items.COPPER_INGOT, 2);
                    put(level, ModItems.PLANT_GREASE, 1);
                    camera(player, ORIGIN, 1.51, 194, 22);
                }
                case PANEL -> menu(player);
                case PAUSED -> {}
                case NEXT -> {
                    check(current(level).paused(), "pause button");
                    atPause = current(level).progress();
                    check(atPause > 0 && atPause < 60, "pause must hold a partial cut");
                }
                case RESUMED -> check(current(level).progress() == atPause, "paused job advanced");
                case FINISH -> {
                    player.closeContainer();
                    check(!current(level).paused(), "resume button");
                    player.setGameMode(GameType.SPECTATOR);
                    camera(player, ORIGIN, 1.52, 208, 26);
                }
                case INTAKE -> {
                    take(level, ModItems.COPPER_IMPELLER, 1, 240);
                    install(level, ATMOSPHERIC_COLLECTOR);
                    level.setBlockAndUpdate(ORIGIN.above(), Blocks.SMOOTH_STONE.defaultBlockState());
                    put(level, ModItems.FIBER_FILTER, 1);
                    put(level, ModItems.EMPTY_CYLINDER, 1);
                    camera(player, ORIGIN, 1.8, 214, 22);
                }
                case COLLECT -> {
                    check(current(level).reason() == PlantBlockEntity.Reason.VENT && current(level).energy() == accepted,
                            "blocked intake spent energy");
                    level.setBlockAndUpdate(ORIGIN.above(), Blocks.AIR.defaultBlockState());
                    camera(player, ORIGIN, 1.48, 149, 39);
                }
                case CLEAN -> camera(player, ORIGIN, 1.67, 202, 26);
                case COMPRESS -> {
                    feed(level, AIR_COMPRESSOR, ModItems.FILTERED_AIR, 150);
                    camera(player, ORIGIN, 1.62, 153, 21);
                }
                case HIGH -> camera(player, ORIGIN, 1.5, 193, 16);
                case CHILLER -> {
                    feed(level, HEAT_EXCHANGER, ModItems.COMPRESSED_AIR, 300);
                    camera(player, ORIGIN, 1.57, 219, 25);
                }
                case COLD -> {
                    check(current(level).reason() == PlantBlockEntity.Reason.COOLANT && current(level).progress() == 0, "coolant");
                    level.setBlockAndUpdate(ORIGIN.below(), Blocks.PACKED_ICE.defaultBlockState());
                    camera(player, ORIGIN, 1.6, 148, 28);
                }
                case LIQUID -> camera(player, ORIGIN, 1.59, 153, 15);
                case TOWER -> {
                    feed(level, CRYOGENIC_COLUMN, ModItems.LIQUID_AIR, 480);
                    put(level, ModItems.EMPTY_CYLINDER, 1);
                    camera(player, ORIGIN, 1.62, 148, 23);
                }
                case FRACTION -> {
                    check(current(level).reason() == PlantBlockEntity.Reason.HEAD && current(level).progress() == 0, "condenser");
                    level.setBlockAndUpdate(ORIGIN.above(), ModBlocks.REFLUX_HEAD.get().defaultBlockState());
                    camera(player, ORIGIN, 2.14, 150, 17, 1);
                }
                case COLUMN_PANEL -> menu(player);
                case GASES -> {
                    player.closeContainer();
                    player.setGameMode(GameType.SPECTATOR);
                    camera(player, ORIGIN, 2.05, 194, 9, 1);
                }
                case ETCH -> {
                    var oxygen = br.com.quantumindustries.logistics.ItemRouting.extractMatching(
                            level, ORIGIN, 1, s -> s.is(ModItems.OXYGEN_CYLINDER.get()));
                    check(oxygen.is(ModItems.OXYGEN_CYLINDER.get()) && oxygen.getCount() == 1,
                            "filter reaches oxygen through nitrogen");
                    ItemStack nitrogen = take(level, ModItems.NITROGEN_CYLINDER, 1, 800);
                    player.getInventory().setItem(8, nitrogen);
                    install(level, ELECTROLYTIC_CELL);
                    put(level, ModItems.QUARTZ_GRIT, 2);
                    put(level, ModItems.GALVANIC_ELECTROLYTE, 1);
                    camera(player, ORIGIN, 1.57, 149, 25);
                }
                case WAFER -> camera(player, ORIGIN, 1.65, 211, 21);
                case COOL -> {
                    var wafers = take(level, ModItems.SILICON_WAFER, 2, 540);
                    take(level, Items.GLASS_BOTTLE, 1, 540);
                    install(level, HEAT_EXCHANGER);
                    level.setBlockAndUpdate(ORIGIN.below(), Blocks.ICE.defaultBlockState());
                    put(level, wafers);
                    put(level, player.getInventory().removeItemNoUpdate(8));
                    camera(player, ORIGIN, 1.55, 200, 25);
                }
                case CYCLE -> camera(player, ORIGIN, 1.63, 150, 31);
                case LINE -> {
                    take(level, ModItems.COOLED_WAFER, 2, 630);
                    take(level, ModItems.EMPTY_CYLINDER, 1, 630);
                    place(level, PRECISION_LATHE, ORIGIN.west(3));
                    place(level, ATMOSPHERIC_COLLECTOR, ORIGIN.west(2));
                    place(level, AIR_COMPRESSOR, ORIGIN.west());
                    place(level, CRYOGENIC_COLUMN, ORIGIN.east());
                    level.setBlockAndUpdate(ORIGIN.east().above(), ModBlocks.REFLUX_HEAD.get().defaultBlockState());
                    place(level, ELECTROLYTIC_CELL, ORIGIN.east(2));
                    camera(player, ORIGIN, 3.68, 166, 19, .74);
                }
            }
            sceneAge = 0;
            applied = requested;
        }
        if ((view == View.PANEL || view == View.COLUMN_PANEL) && age == 7)
            level.getBlockState(ORIGIN).useWithoutItem(level, player,
                    new BlockHitResult(ORIGIN.getCenter(), Direction.SOUTH, ORIGIN, false));
        if (current(level) != null) accepted += current(level).receiveEnergy(64);
        sceneAge = ++age;
    }

    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) {
        if (!RUN || !CLIPS || !ready || requested != applied || captured || sceneAge < 5) return;
        switch (applied) {
            case CUT, COLLECT, COMPRESS, COLD, FRACTION, ETCH -> {}
            default -> { return; }
        }
        var game = Minecraft.getInstance();
        String name = String.format(Locale.ROOT, "clip-%s-%05d.png", applied.name().toLowerCase(Locale.ROOT), ++movieFrame);
        Screenshot.grab(game.gameDirectory, name, game.getMainRenderTarget(), 1, result -> {});
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!RUN) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (captured) {
            saving = captured = acted = false;
            frames = 0;
            if (view == View.LINE) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + View.values().length + " views. 240 FE lathe, 1730 FE air, 1170 FE wafers, one cylinder and one bottle returned.");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        game.options.hideGui = !view.menu();
        if (++frames > 250) throw new AssertionError("Timeout at " + view);
        if (view.menu()) {
            if (!(game.screen instanceof PlantScreen screen) || !(game.player.containerMenu instanceof PlantMenu menu)) return;
            check(!PlantRecipes.forStation(menu.station).isEmpty(), "client recipes");
            if (!acted && frames > 2) {
                if (view == View.PAUSED) press(game, "bio.pause");
                if (view == View.NEXT) press(game, "plant.next");
                if (view == View.RESUMED) press(game, "bio.run");
                acted = true;
            }
        }
        if (saving || frames < 6 || sceneAge < view.delay) return;
        saving = true;
        System.out.println("PLANT_VIEW " + view);
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, result -> captured = true);
    }
}
