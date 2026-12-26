package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.client.gui.PanelScreen;
import br.com.quantumindustries.client.gui.PressScreen;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.menu.PressMenu;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The Electromechanical Press in the world, with a real ingot held at each point of the stroke. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PressPreview {
    private static final BlockPos POS = FurnacePreview.POS;

    private enum View { EMPTY, INGOT, FALLING, PRESSED, RAISED, READY, PAPER, FRONT, OPENED, BACK, BELOW, CABLES, FAMILY, ITEM,
        IDLE, SEALED, NO_ENERGY, WORKING, FULL, PORTS, TURNED, DETAILS, GOGGLES, GOGGLES_SHIFT;

        boolean block() { return compareTo(ITEM) <= 0; }
        boolean goggles() { return compareTo(GOGGLES) >= 0; }

        PanelScreen.Page page() {
            return this == PORTS || this == TURNED ? PanelScreen.Page.PORTS : this == DETAILS ? PanelScreen.Page.DETAILS : PanelScreen.Page.MAIN;
        }
    }

    /** Only the panel and the goggles, for the runs that change the language or the window. */
    private static final View FIRST = Boolean.getBoolean("quantumindustries.furnacePanelOnly") ? View.IDLE : View.EMPTY;
    private static final View LAST = Boolean.getBoolean("quantumindustries.furnaceBlockOnly") ? View.ITEM : View.GOGGLES_SHIFT;

    private static volatile boolean ready, captured, settled;
    private static volatile View requested = FIRST, applied;
    private static int age, ticks, frames;
    private static int steady;
    private static float eyes;
    private static boolean saving;

    /** Tick of the stroke, out of 20, at which the picture is taken. */
    private static int stop(View view) {
        return switch (view) { case FALLING -> 5; case PRESSED -> 10; case RAISED -> 17; default -> 0; };
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            var server = level.getServer();
            for (var line : new String[] { "time set noon", "weather clear" })
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
            FurnacePreview.stand(player);
            FurnacePreview.clear(level);
        }
        if (ticks < 30) return;
        View view = requested;
        if (applied != view) {
            settled = false;
            age = 0;
            apply(view, level, player);
            // Direct changes in the inventory reach the client only this way.
            if (level.getBlockEntity(POS) instanceof ElectromechanicalPressBlockEntity changed) changed.menuChanged();
            applied = view;
        }
        age++;
        if (!view.block()) { panel(view, level, player); return; }
        // A click on the window of the desktop may open the panel.
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        if (!(level.getBlockEntity(POS) instanceof ElectromechanicalPressBlockEntity press)) { settled = age > 20; return; }
        // One operation takes 60 FE, and the ram stays where it is when the power ends.
        if (view == View.READY && press.output().isEmpty() || press.progress() < stop(view) && press.energy() < ElectromechanicalPressBlockEntity.ENERGY_PER_TICK)
            press.receiveEnergy(ElectromechanicalPressBlockEntity.ENERGY_PER_TICK);
        settled = age > 15 && (view == View.READY ? press.output().is(ModItems.COPPER_SHEET.get()) : press.progress() == stop(view));
    }

    /** Keeps the panel open, or the eyes on the machine, while the press goes on by itself. */
    private static void panel(View view, ServerLevel level, ServerPlayer player) {
        var press = (ElectromechanicalPressBlockEntity) level.getBlockEntity(POS);
        if (!view.goggles() && age % 60 == 12 && !(player.containerMenu instanceof PressMenu))
            level.getBlockState(POS).useWithoutItem(level, player, new BlockHitResult(POS.getCenter(), Direction.NORTH, POS, false));
        if (view.goggles() && (eyes != player.getEyeHeight() || Math.hypot(player.getX() - 9.1, player.getZ() - 5.6) > .05)) {
            eyes = player.getEyeHeight();
            FurnacePreview.look(player, POS, 9.1, 101.72, 5.6);
        }
        if (view.compareTo(View.WORKING) >= 0) {
            press.receiveEnergy(ElectromechanicalPressBlockEntity.MAX_RECEIVE);
            if (view != View.FULL && press.input().getCount() < 6) press.menuInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 12));
            if (view != View.FULL && press.output().getCount() > 40) press.menuInventory().setItem(1, ItemStack.EMPTY);
        }
        settled = age > 20;
    }

    private static void apply(View view, ServerLevel level, ServerPlayer player) {
        var press = level.getBlockEntity(POS) instanceof ElectromechanicalPressBlockEntity machine ? machine : null;
        switch (view) {
            case EMPTY -> {
                front(player);
                FurnacePreview.use(level, player, new ItemStack(ModBlocks.ELECTROMECHANICAL_PRESS.get()), POS.below(), Direction.UP);
                FurnacePreview.expect(level);
            }
            case INGOT -> press.menuInventory().setItem(0, new ItemStack(Items.COPPER_INGOT));
            case PAPER -> press.menuInventory().setItem(1, new ItemStack(Items.PAPER, 16));
            case OPENED -> {
                front(player);
                for (var side : Direction.values())
                    FurnacePreview.wrench(level, player, side, side == Direction.NORTH ? ConnectionMode.NONE : ConnectionMode.AUTO);
                FurnacePreview.expect(level, OPEN);
                // Once the machine turns, its new front closes and the old one can open.
                turn(level, player);
                FurnacePreview.expect(level, without(front(level)));
                while (front(level) != Direction.NORTH) turn(level, player);
                FurnacePreview.expect(level, OPEN);
            }
            case FRONT -> {
                press.menuInventory().setItem(1, ItemStack.EMPTY);
                press.menuInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 12));
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                FurnacePreview.look(player, POS, 8.5, 100.55, 6.2);
            }
            case BACK -> FurnacePreview.look(player, POS, 7.1, 101.5, 10.4);
            case BELOW -> {
                for (int x = 5; x <= 11; x++) for (int z = 3; z <= 11; z++) level.setBlock(new BlockPos(x, 99, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                player.setGameMode(GameType.SPECTATOR);
                FurnacePreview.look(player, POS, 9.5, 99.3, 6.6);
            }
            case CABLES -> {
                player.setGameMode(GameType.CREATIVE);
                front(player);
                // Sneaking, as a player does to place a cable against a machine that has a panel.
                player.setShiftKeyDown(true);
                for (var side : new Direction[] { Direction.EAST, Direction.UP, Direction.WEST })
                    FurnacePreview.use(level, player, new ItemStack(ModBlocks.COPPER_BUSBAR.get()), POS, side);
                player.setShiftKeyDown(false);
                FurnacePreview.expect(level, Direction.EAST, Direction.UP, Direction.WEST, Direction.SOUTH, Direction.DOWN);
            }
            case FAMILY -> {
                FurnacePreview.clear(level);
                var row = new Block[] { ModBlocks.ELECTRIC_ALLOY_SMELTER.get(), ModBlocks.ELECTROMECHANICAL_PRESS.get(), ModBlocks.ELECTRIC_FURNACE.get() };
                // Placed by hand, so every side starts closed.
                for (int i = 0; i < 3; i++) FurnacePreview.use(level, player, new ItemStack(row[i]), POS.offset(1 - i, -1, 0), Direction.UP);
                ((ElectromechanicalPressBlockEntity) level.getBlockEntity(POS)).menuInventory().setItem(0, new ItemStack(Items.IRON_INGOT));
                FurnacePreview.look(player, POS, 9.6, 101.9, 5.2);
            }
            case ITEM -> {
                FurnacePreview.clear(level);
                var hotbar = new ItemStack[] { new ItemStack(ModBlocks.ELECTROMECHANICAL_PRESS.get()), new ItemStack(ModBlocks.ELECTRIC_ALLOY_SMELTER.get()),
                        new ItemStack(ModBlocks.ELECTRIC_FURNACE.get()), new ItemStack(Items.PISTON) };
                player.getInventory().setSelectedSlot(0);
                for (int i = 0; i < hotbar.length; i++) player.getInventory().setItem(i, hotbar[i]);
            }
            case IDLE, SEALED -> {
                player.closeContainer();
                FurnacePreview.clear(level);
                player.getInventory().clearContent();
                FurnacePreview.stand(player);
                FurnacePreview.use(level, player, new ItemStack(ModBlocks.ELECTROMECHANICAL_PRESS.get()), POS.below(), Direction.UP);
                if (view == View.SEALED) ((ElectromechanicalPressBlockEntity) level.getBlockEntity(POS)).menuInventory().setItem(0, new ItemStack(ModItems.WOOD_PULP.get(), 5));
            }
            case NO_ENERGY -> {
                player.closeContainer();
                FurnacePreview.wrench(level, player, Direction.EAST, ConnectionMode.AUTO);
            }
            case WORKING -> press.menuInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 12));
            case FULL -> press.menuInventory().setItem(1, new ItemStack(ModItems.IRON_SHEET.get(), 64));
            case PORTS -> {
                press.menuInventory().setItem(1, ItemStack.EMPTY);
                level.setBlock(POS.east(), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.west(), net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
            }
            case GOGGLES -> {
                player.closeContainer();
                for (var side : new Direction[] { Direction.EAST, Direction.WEST }) level.removeBlock(POS.relative(side), false);
                FurnacePreview.stand(player);
                player.setItemSlot(EquipmentSlot.HEAD, ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());
                eyes = 0;
            }
            default -> {}
        }
    }

    /** True once the picture may be taken. */
    private static boolean panelReady(Minecraft game, View view) throws ReflectiveOperationException {
        var press = (ElectromechanicalPressBlockEntity) game.level.getBlockEntity(POS);
        if (view.goggles()) {
            if (!(game.player.pick(6, 0, false) instanceof BlockHitResult hit) || !hit.getBlockPos().equals(POS)
                    || game.player.isShiftKeyDown() != (view == View.GOGGLES_SHIFT) || FurnacePreview.snapshot() == null
                    || press == null || press.progress() < 5 || press.progress() > 15) return false;
            FurnacePreview.readings(press, hit, view == View.GOGGLES_SHIFT);
            return true;
        }
        if (!(game.screen instanceof PressScreen panel) || !(game.player.containerMenu instanceof PressMenu menu)) return false;
        // A stray click on the window may leave the page, so it is asked for again until it stays.
        if (panel.page() != view.page()) {
            var other = view.page() == PanelScreen.Page.MAIN ? panel.page() : view.page();
            if (frames % 20 == 0) FurnacePreview.press(game, other == PanelScreen.Page.PORTS ? "connections" : "information");
            steady = 0;
            return false;
        }
        if (view == View.TURNED && steady == 5) FurnacePreview.changeSide(game, panel);
        var side = view == View.TURNED && steady > 5 ? panel.sideOnScreen(Direction.EAST) : null;
        FurnacePreview.point(game, "xpos", side == null ? 0 : side.x + 11);
        if (side != null) FurnacePreview.point(game, "ypos", side.y);
        if (menu.showingFaces != (view.page() != PanelScreen.Page.MAIN) || ++steady < 25) return false;
        return switch (view) {
            case SEALED, NO_ENERGY -> !menu.result().isEmpty() && menu.energy() == 0;
            case WORKING -> menu.progress() > 7 && menu.progress() < 14 && menu.energy() > 300;
            case FULL -> menu.outputBlocked() && menu.progress() == 0;
            case TURNED -> {
                var server = game.getSingleplayerServer();
                var saved = server.submit(() -> MachineFaces.effective(server.overworld().getBlockEntity(POS), MachineFaces.Medium.ITEMS, Direction.EAST)).join();
                if (saved != FurnacePreview.faced) throw new AssertionError("The server kept " + saved + " instead of " + FurnacePreview.faced);
                yield true;
            }
            default -> true;
        };
    }

    private static final Direction[] OPEN = without(Direction.NORTH);

    private static Direction[] without(Direction closed) {
        return java.util.Arrays.stream(Direction.values()).filter(side -> side != closed && side != Direction.NORTH).toArray(Direction[]::new);
    }

    private static Direction front(ServerLevel level) {
        return level.getBlockState(POS).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
    }

    private static void turn(ServerLevel level, ServerPlayer player) {
        player.setShiftKeyDown(true);
        FurnacePreview.use(level, player, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()), POS, Direction.UP);
        player.setShiftKeyDown(false);
    }

    /** Landing before the first picture ends the flight, and the camera is low enough to fall through the floor. */
    private static void front(ServerPlayer player) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        FurnacePreview.look(player, POS, 9.35, 101.45, 6.5);
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.pressPreview")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (view.block() && view != View.ITEM || view.goggles()) FurnacePreview.aim(game.player, POS);
        if (captured) {
            saving = captured = false;
            frames = steady = 0;
            if (view == View.ITEM) game.setScreen(null);
            if (view == LAST) {
                game.options.keyShift.setDown(false);
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + (LAST.ordinal() + 1 - FIRST.ordinal()) + " views");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        if (view == View.ITEM && frames == 0)
            game.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
        if (view == View.GOGGLES_SHIFT && frames == 0) game.options.keyShift.setDown(true);
        game.options.hideGui = view.compareTo(View.ITEM) < 0;
        if (++frames > 900) throw new AssertionError("Timed out at " + view + " with " + game.screen);
        if (saving || !settled || frames < (view == FIRST ? 100 : 40)) return;
        if (!view.block() && !panelReady(game, view)) return;
        if (view.compareTo(View.ITEM) < 0 && game.screen != null) return;
        if (view.block() && game.level.getBlockEntity(POS) instanceof ElectromechanicalPressBlockEntity seen && seen.progress() != stop(view)) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
