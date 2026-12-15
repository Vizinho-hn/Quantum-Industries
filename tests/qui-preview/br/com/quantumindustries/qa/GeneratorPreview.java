package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.client.gui.CombustionGeneratorScreen;
import br.com.quantumindustries.client.gui.ThermoelectricScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CombustionGeneratorModel;
import br.com.quantumindustries.menu.CombustionGeneratorMenu;
import br.com.quantumindustries.menu.ThermoelectricMenu;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.QuiCapture.press;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GeneratorPreview {
    private enum View {
        CONTACT, HORIZONTAL, CHANNEL, SOURCES, CURVES, HALF, CHECKS, OVERHEAT, ELECTRICAL,
        EMPTY, SOLID, DUAL, FUELS, HISTORY, LOG, AUTOMATION, SPECS, FULL, PORTS, ITEMS, RETURN
    }
    private static final BlockPos POS = new BlockPos(5, 130, 5);
    private static volatile boolean ready, captured;
    private static volatile View applied, requested = View.CONTACT;
    private static int ticks, age, frames, priorLava, priorBurn;
    private static boolean saving;

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        if (++ticks == 1) {
            player.closeContainer();
            player.setGameMode(GameType.SURVIVAL);
            player.connection.teleport(5.5, 130, 8.5, 180, 22);
            for (int x = -4; x < 5; x++) for (int z = -3; z <= 5; z++) {
                level.setBlockAndUpdate(POS.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(POS.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            player.getInventory().setItem(1, new ItemStack(Items.LAVA_BUCKET));
            player.getInventory().setItem(2, new ItemStack(Items.COAL, 8));
            player.getInventory().setItem(3, new ItemStack(Items.PACKED_ICE, 4));
            player.getInventory().setItem(4, new ItemStack(ModItems.COPPER_HEATSINK.get()));
        }
        if (ticks < 36) return;
        View view = requested;
        if (applied != view) {
            age = 0;
            switch (view) {
                case CONTACT -> {
                    level.setBlockAndUpdate(POS.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
                    level.setBlockAndUpdate(POS.above(), Blocks.PACKED_ICE.defaultBlockState());
                    level.setBlockAndUpdate(POS, ModBlocks.THERMOELECTRIC_GENERATOR.get().defaultBlockState());
                    var unit = (ThermoelectricGeneratorBlockEntity) level.getBlockEntity(POS);
                    unit.modules().setItem(0, new ItemStack(ModItems.THERMAL_FAN.get()));
                    unit.modules().setItem(1, new ItemStack(ModItems.COPPER_HEATSINK.get()));
                    unit.modules().setItem(3, new ItemStack(ModItems.ALUMINUM_HEATSINK.get()));
                }
                case HORIZONTAL -> {
                    level.setBlockAndUpdate(POS.below(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(POS.above(), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(POS.west(), Blocks.MAGMA_BLOCK.defaultBlockState());
                    level.setBlockAndUpdate(POS.east(), Blocks.BLUE_ICE.defaultBlockState());
                }
                case OVERHEAT -> level.setBlockAndUpdate(POS.west(), Blocks.LAVA.defaultBlockState());
                case EMPTY -> {
                    player.closeContainer();
                    for (var side : Direction.values()) {
                        var neighbor = POS.relative(side);
                        level.setBlockAndUpdate(neighbor, side == Direction.DOWN ? Blocks.SMOOTH_STONE.defaultBlockState()
                                : Blocks.AIR.defaultBlockState());
                    }
                    level.setBlockAndUpdate(POS, ModBlocks.COMBUSTION_GENERATOR.get().defaultBlockState());
                }
                case SOLID -> player.containerMenu.getSlot(0).set(new ItemStack(Items.COAL_BLOCK, 64));
                case DUAL -> player.containerMenu.getSlot(1).set(new ItemStack(Items.LAVA_BUCKET));
                case FULL -> {
                    var engine = (CombustionGeneratorBlockEntity) level.getBlockEntity(POS);
                    for (int i = 0; i < 300 && engine.generating(); i++) engine.tick();
                    priorLava = engine.storedFluid();
                    priorBurn = engine.burnTicks();
                }
                case RETURN -> {
                    var engine = (CombustionGeneratorBlockEntity) level.getBlockEntity(POS);
                    if (priorLava != engine.storedFluid() || priorBurn != engine.burnTicks()) throw new AssertionError("Idle fuel loss");
                    if (engine.extractEnergy(32) != 32) throw new AssertionError("Missing charge");
                }
                default -> {}
            }
            applied = view;
        }
        if (++age == 10 && (view == View.CONTACT || view == View.EMPTY))
            level.getBlockState(POS).useWithoutItem(level, player, new BlockHitResult(POS.getCenter(), Direction.SOUTH, POS, false));
        if (view == View.RETURN && age < 90)
            ((CombustionGeneratorBlockEntity) level.getBlockEntity(POS)).extractEnergy(12);
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.generatorPreview")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        var view = requested;
        if (captured) {
            captured = saving = false;
            frames = 0;
            if (view == View.RETURN) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + View.values().length + " scenes, contact direction, modules, overheat, "
                        + "64 coal blocks, dual fuel, empty bucket, automatic pause, port settings and restart.");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        if (frames == 0) switch (view) {
            case CHANNEL -> press("next_metric");
            case SOURCES -> press("recipes");
            case CURVES, HISTORY -> press("charts");
            case HALF -> press("window");
            case CHECKS -> press("diagnostics");
            case OVERHEAT -> press("monitor");
            case ELECTRICAL, PORTS -> press("connections");
            case FUELS -> press("fuels");
            case LOG -> press("ledger");
            case AUTOMATION -> press("automate");
            case SPECS -> press("spec");
            case FULL -> press("overview");
            case ITEMS -> press("items");
            case RETURN -> press("connections");
            default -> {}
        }
        if (++frames > 220) throw new AssertionError("Timeout at " + view + " with " + game.screen);
        if (saving || frames < (view == View.CONTACT || view == View.EMPTY ? 45 : 16)) return;
        if (view.compareTo(View.EMPTY) < 0) {
            if (!(game.screen instanceof ThermoelectricScreen) || !(game.player.containerMenu instanceof ThermoelectricMenu menu)
                    || menu.count() == 0 || !menu.getSlot(0).hasItem() || menu.showingFaces != (view == View.ELECTRICAL)) return;
            var unit = (ThermoelectricGeneratorBlockEntity) game.level.getBlockEntity(POS);
            if (unit.coolantFace() != (view == View.CONTACT ? Direction.UP : Direction.EAST)) return;
            if (view == View.OVERHEAT && menu.value(7) != 2) return;
        } else {
            if (!(game.screen instanceof CombustionGeneratorScreen)
                    || !(game.player.containerMenu instanceof CombustionGeneratorMenu menu)) return;
            if (menu.showingFaces != (view == View.PORTS || view == View.ITEMS)) return;
            if (view == View.EMPTY && menu.conditionCode() != 0) return;
            if (view == View.SOLID && (menu.generation() != CombustionGeneratorModel.SOLID_FE_PER_TICK
                    || menu.solidRemainingSeconds() < 51190 || menu.lavaMb() > 0)) return;
            if (view == View.DUAL || view == View.RETURN) {
                if (menu.generation() != CombustionGeneratorModel.DUAL_FE_PER_TICK || menu.lavaMb() <= 0
                        || !menu.getSlot(2).getItem().is(Items.BUCKET) || menu.getSlot(1).hasItem()) return;
            }
            if (view == View.FULL && (menu.conditionCode() != 1 || menu.generation() != 0 || menu.lavaMb() <= 0)) return;
        }
        System.out.println("GENERATOR_PANEL " + view + " scale " + game.getWindow().getGuiScale());
        saving = true;
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, result -> captured = true);
    }
}
