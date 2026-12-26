package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.client.gui.BiofuelScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.Biofuel;
import br.com.quantumindustries.menu.BiofuelMenu;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity.*;

/** Real integrated-server menus. Switch tabs through the widgets, and wait for server acknowledgement. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class BiofuelPanelPreview {
    private static final BlockPos VAT = new BlockPos(5, 156, 5), ENGINE = VAT.east(2);
    private static final boolean NO_JEI = Boolean.getBoolean("quantumindustries.withoutJei");
    private enum View {
        LINE, VAT_MONITOR, VAT_PAUSE, VAT_RESUME, VAT_SUPPLY, VAT_DIAGNOSTICS, VAT_PORTS, VAT_COLLECT, VAT_RECIPES,
        ENGINE_MONITOR, ENGINE_PAUSE, ENGINE_RESUME, ENGINE_SUPPLY, ENGINE_DIAGNOSTICS, ENGINE_PORTS, ENGINE_RECIPES
    }
    private static volatile View requested = View.LINE, applied;
    private static volatile boolean ready, captured;
    private static boolean saving;
    private static int age, ticks, frames, pausedProgress, pausedFuel, scenes;

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        if (++ticks == 1) {
            player.closeContainer();
            player.setGameMode(GameType.SPECTATOR);
            player.connection.teleport(7.55, 156.33, 8.23, 159, 25);
            var server = level.getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
            BiofuelPreview.workshop(level, VAT.getY());
        }
        if (ticks < 30) return;
        View view = requested;
        if (applied != view) {
            age = 0;
            if (view == View.LINE) setup(level, player);
            if (view == View.VAT_DIAGNOSTICS && (!(player.containerMenu instanceof BiofuelMenu menu)
                    || menu.getSlot(0).isActive() || menu.getSlot(1).isActive()
                    || player.getInventory().getItem(9).getCount() != 12))
                throw new AssertionError("Hidden slot was targeted by shift-click");
            if (view == View.VAT_MONITOR || view == View.ENGINE_MONITOR) {
                player.closeContainer();
                player.setGameMode(GameType.SURVIVAL);
                player.connection.teleport(6.5, 156, 8, 180, 22);
            }
            applied = view;
        }
        if (++age == 10 && (view == View.VAT_MONITOR || view == View.ENGINE_MONITOR)) {
            BlockPos pos = view == View.VAT_MONITOR ? VAT : ENGINE;
            level.getBlockState(pos).useWithoutItem(level, player,
                    new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
        }
    }

    private static void setup(ServerLevel level, ServerPlayer player) {
        var inventory = player.getInventory();
        inventory.clearContent();
        inventory.setSelectedSlot(0);
        inventory.setItem(1, new ItemStack(ModItems.WOOD_PULP.get(), 8));
        inventory.setItem(8, new ItemStack(Items.WHEAT_SEEDS, 12));
        inventory.setItem(2, new ItemStack(Items.WATER_BUCKET));
        inventory.setItem(3, new ItemStack(ModItems.BIOMASS_VAT.get()));
        inventory.setItem(4, new ItemStack(ModItems.GLASS_PIPE.get(), 4));
        inventory.setItem(5, new ItemStack(ModItems.BIOFUEL_GENERATOR.get()));
        inventory.setItem(6, new ItemStack(ModItems.COPPER_BUSBAR.get(), 8));
        inventory.setItem(7, new ItemStack(ModItems.LEAD_ACID_ACCUMULATOR.get()));
        for (int i = 0; i < 5; i++) level.setBlockAndUpdate(VAT.east(i), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(VAT, ModBlocks.BIOMASS_VAT.get().defaultBlockState());
        level.setBlockAndUpdate(ENGINE, ModBlocks.BIOFUEL_GENERATOR.get().defaultBlockState());
        level.setBlockAndUpdate(VAT.east(), ModBlocks.GLASS_PIPE.get().defaultBlockState());
        level.setBlockAndUpdate(ENGINE.east(2), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        level.setBlockAndUpdate(ENGINE.east(), CopperCableBlock.computeState(level, ENGINE.east(),
                ModBlocks.COPPER_BUSBAR.get().defaultBlockState()));
        var vat = (BiofuelMachineBlockEntity) level.getBlockEntity(VAT);
        var engine = (BiofuelMachineBlockEntity) level.getBlockEntity(ENGINE);
        if (!vat.insertBiomass(new ItemStack(Items.WHEAT_SEEDS, 8))) throw new AssertionError("Seeds");
        try (var tx = Transaction.openRoot()) {
            if (vat.fluidPort(Direction.WEST).insert(FluidResource.of(Fluids.WATER), TANK_CAPACITY, tx) != TANK_CAPACITY
                    || engine.fluidPort(Direction.WEST).insert(FluidResource.of(Biofuel.SOURCE.get()), 1600, tx) != 1600)
                throw new AssertionError("Fluid setup");
            tx.commit();
        }
        for (int i = 0; i < 3 * BATCH_TICKS; i++) vat.tick();
    }

    static Button find(Minecraft game, String key) {
        var label = Component.translatable("gui.quantumindustries.qui." + key);
        if (game.screen != null) for (var child : game.screen.children())
            if (child instanceof Button button && button.active && button.visible && button.getMessage().equals(label)) return button;
        return null;
    }

    static void press(Minecraft game, String key) {
        Button button = find(game, key);
        if (button == null) throw new AssertionError("Missing " + key + " on " + game.screen);
        click(game, button.getX() + button.getWidth() * .5, button.getY() + button.getHeight() * .5, false);
    }

    /** Undoes the conversion that the panel applies to the pointer. A window without one uses the canvas directly. */
    static double canvas(net.minecraft.client.gui.screens.Screen screen, String axis, double target) {
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) try {
            var method = type.getDeclaredMethod(axis, double.class);
            method.setAccessible(true);
            double zero = (double) method.invoke(screen, 0d), slope = ((double) method.invoke(screen, 1000d) - zero) / 1000;
            return (target - zero) / slope;
        } catch (NoSuchMethodException missing) { // Declared by a parent.
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        return target;
    }

    static void click(Minecraft game, double x, double y, boolean shift) {
        var screen = game.screen;
        var event = new MouseButtonEvent(canvas(screen, "logicalX", x), canvas(screen, "logicalY", y),
                new MouseButtonInfo(0, shift ? 1 : 0));
        if (!screen.mouseClicked(event, false)) throw new AssertionError("Missed widget at " + x + ", " + y);
        if (game.screen == screen) screen.mouseReleased(event);
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.biofuelPanels")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (captured) {
            saving = captured = false;
            scenes++;
            frames = 0;
            if (view == View.VAT_RECIPES || view == View.ENGINE_RECIPES) game.screen.onClose();
            if (view == View.ENGINE_RECIPES || NO_JEI && view == View.ENGINE_PORTS) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + scenes + " scenes, vat and generator controls, real slots, JEI " + !NO_JEI);
                game.stop();
            } else {
                requested = NO_JEI && view == View.VAT_COLLECT ? View.ENGINE_MONITOR : View.values()[view.ordinal() + 1];
            }
            return;
        }
        game.options.hideGui = view == View.LINE;
        if (frames == 0) switch (view) {
            case VAT_PAUSE, ENGINE_PAUSE -> press(game, "bio.pause");
            case VAT_RESUME, ENGINE_RESUME -> press(game, "bio.run");
            case ENGINE_SUPPLY -> press(game, "steam.supply");
            case VAT_SUPPLY -> {
                press(game, "steam.supply");
                var slot = game.player.containerMenu.getSlot(37);
                click(game, (game.screen.width - 416) / 2 + slot.x + 8, (game.screen.height - 282) / 2 + slot.y + 8, true);
            }
            case VAT_DIAGNOSTICS, ENGINE_DIAGNOSTICS -> press(game, "diagnostics");
            case VAT_PORTS, ENGINE_PORTS -> press(game, "connections");
            case VAT_COLLECT -> {
                press(game, "monitor");
                var slot = game.player.containerMenu.getSlot(1);
                click(game, (game.screen.width - 416) / 2 + slot.x + 8, (game.screen.height - 282) / 2 + slot.y + 8, true);
            }
            case VAT_RECIPES, ENGINE_RECIPES -> press(game, "process_recipes");
            default -> {}
        }
        if (++frames > 240) throw new AssertionError("Timeout at " + view + " with " + game.screen);
        if (saving || frames < (view == View.LINE ? 55 : view == View.VAT_MONITOR || view == View.ENGINE_MONITOR ? 34 : 14)) return;
        if (view == View.VAT_RECIPES || view == View.ENGINE_RECIPES) {
            if (game.screen == null || !game.screen.getClass().getName().startsWith("mezz.jei.")) return;
        } else if (view != View.LINE) {
            if (!(game.screen instanceof BiofuelScreen) || !(game.player.containerMenu instanceof BiofuelMenu menu)) return;
            boolean generator = view.compareTo(View.ENGINE_MONITOR) >= 0;
            if (menu.generator != generator || menu.slots.size() != (generator ? 36 : 38)) return;
            if ((find(game, "process_recipes") == null) != NO_JEI) throw new AssertionError("JEI optionality");
            boolean paused = view == View.VAT_PAUSE || view == View.ENGINE_PAUSE;
            if (menu.paused() != paused || menu.working() == paused) return;
            if (!generator) {
                boolean show = view.compareTo(View.VAT_SUPPLY) < 0 || view == View.VAT_COLLECT;
                if (menu.getSlot(0).isActive() != show || menu.getSlot(1).isActive() != show
                        || menu.fuel() + menu.water() != TANK_CAPACITY) return;
                if (view == View.VAT_SUPPLY && (!menu.getSlot(2).getItem().is(Items.WHEAT_SEEDS)
                        || menu.getSlot(2).getItem().getCount() != 12 || menu.getSlot(37).hasItem())) return;
                if (view != View.VAT_COLLECT && !menu.getSlot(1).hasItem()) return;
                if (view == View.VAT_COLLECT && (!menu.getCarried().isEmpty()
                        || menu.slots.stream().skip(2).noneMatch(s -> s.getItem().is(ModItems.ORGANIC_RESIDUE.get())))) return;
                if (view == View.VAT_PAUSE) pausedProgress = menu.progress();
                if (view == View.VAT_RESUME && menu.progress() == pausedProgress) return;
            } else {
                if (view == View.ENGINE_PAUSE) pausedFuel = menu.fuel();
                if (view == View.ENGINE_RESUME && menu.fuel() >= pausedFuel) return;
                if (!paused && menu.sentToNetwork() <= 0) return;
            }
        }
        saving = true;
        System.out.println("BIOFUEL_PANEL " + view + " scale " + game.getWindow().getGuiScale());
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, result -> captured = true);
    }
}
