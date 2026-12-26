package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.client.gui.ElectricAlloySmelterScreen;
import br.com.quantumindustries.client.gui.PanelScreen;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.logistics.PortedMachine;
import br.com.quantumindustries.menu.MachineProcessingMenu;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The Electric Alloy Smelter in the world, in its panel and through the goggles, with real metals and a real batch. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class SmelterPreview {
    private static final BlockPos POS = FurnacePreview.POS;

    private enum View { EMPTY, METALS, MELTING, MOLTEN, READY, POWDER, OPENED, BACK, BELOW, CABLES, ITEM,
        IDLE, SEALED, SHORT, WORKING, FULL, PORTS, TURNED, DETAILS, GOGGLES, GOGGLES_SHIFT;

        boolean screen() { return compareTo(IDLE) >= 0 && compareTo(DETAILS) <= 0; }
        boolean goggles() { return compareTo(GOGGLES) >= 0; }
        boolean block() { return compareTo(ITEM) <= 0; }

        PanelScreen.Page page() {
            return this == PORTS || this == TURNED ? PanelScreen.Page.PORTS : this == DETAILS ? PanelScreen.Page.DETAILS : PanelScreen.Page.MAIN;
        }
    }

    /** Only the panel and the goggles, for the runs that change the language or the window. */
    private static final boolean PANEL_ONLY = Boolean.getBoolean("quantumindustries.furnacePanelOnly");
    private static final View FIRST = PANEL_ONLY ? View.IDLE : View.EMPTY;
    private static final View LAST = Boolean.getBoolean("quantumindustries.furnaceBlockOnly") ? View.ITEM : View.GOGGLES_SHIFT;

    private static volatile boolean ready, captured, settled;
    private static volatile View requested = FIRST, applied;
    private static float eyes;
    private static int steady;
    private static int age, ticks, frames;
    private static boolean saving;

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            var server = level.getServer();
            for (var line : new String[] { "time set noon", "weather clear" })
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            FurnacePreview.clear(level);
        }
        if (ticks < 30) return;
        View view = requested;
        if (applied != view) {
            settled = false;
            age = 0;
            apply(view, level, player);
            applied = view;
        }
        age++;
        var smelter = level.getBlockEntity(POS) instanceof ElectricAlloySmelterBlockEntity machine ? machine : null;
        if (smelter == null) { settled = age > 20; return; }
        if (!view.block()) { panel(view, level, player, smelter); return; }
        // Power stops at the point of the batch that the picture needs.
        int until = switch (view) { case EMPTY, METALS, POWDER -> 0; case MELTING -> 24; case READY -> 80; default -> 70; };
        if (view == View.READY ? smelter.output().isEmpty() : smelter.progress() < until) smelter.receiveEnergy(4);
        settled = switch (view) {
            case EMPTY, METALS -> age > 10 && smelter.progress() == 0;
            case READY -> !smelter.output().isEmpty();
            case POWDER -> age > 10;
            case MELTING -> smelter.progress() >= 20;
            default -> smelter.progress() >= 52;
        };
        // The batch is held in the middle, so that the machine is still running when the picture is taken.
        if (view != View.READY && smelter.progress() >= until && until > 0) feed(smelter);
        if (view == View.READY && settled && smelter.output().getCount() != 4) throw new AssertionError("The batch gave " + smelter.output());
    }

    /** Keeps the panel open, or the eyes on the machine, while the batch goes on by itself. */
    private static void panel(View view, ServerLevel level, ServerPlayer player, ElectricAlloySmelterBlockEntity smelter) {
        if (view.screen() && age % 60 == 12 && !(player.containerMenu instanceof MachineProcessingMenu))
            level.getBlockState(POS).useWithoutItem(level, player, new BlockHitResult(POS.getCenter(), Direction.NORTH, POS, false));
        if (view.goggles() && (eyes != player.getEyeHeight() || Math.hypot(player.getX() - 9.1, player.getZ() - 5.6) > .05)) {
            eyes = player.getEyeHeight();
            FurnacePreview.look(player, POS, 9.1, 101.72, 5.6);
        }
        if (view.compareTo(View.WORKING) >= 0) {
            if (smelter.energy() < 800) smelter.receiveEnergy(64);
            if (view != View.FULL && smelter.inputA().getCount() < 6) feed(smelter);
            if (view != View.FULL && smelter.output().getCount() > 40) smelter.menuInventory().setItem(2, ItemStack.EMPTY);
        }
        settled = age > 20;
    }

    private static void feed(ElectricAlloySmelterBlockEntity smelter) {
        smelter.menuInventory().setItem(0, ItemStack.EMPTY);
        smelter.menuInventory().setItem(0, new ItemStack(Items.COPPER_INGOT, 12));
        smelter.menuInventory().setItem(1, new ItemStack(ModItems.INGOTS.get("tin").get(), 4));
    }

    private static void apply(View view, ServerLevel level, ServerPlayer player) {
        var smelter = level.getBlockEntity(POS) instanceof ElectricAlloySmelterBlockEntity machine ? machine : null;
        switch (view) {
            case EMPTY -> {
                front(player);
                FurnacePreview.use(level, player, new ItemStack(ModBlocks.ELECTRIC_ALLOY_SMELTER.get()), POS.below(), Direction.UP);
                FurnacePreview.expect(level);
            }
            case METALS -> feed(smelter);
            case READY -> {
                smelter.menuInventory().setItem(0, new ItemStack(Items.COPPER_INGOT, 3));
                smelter.menuInventory().setItem(1, new ItemStack(ModItems.INGOTS.get("tin").get(), 1));
            }
            case POWDER -> {
                smelter.menuInventory().setItem(0, new ItemStack(ModItems.METAL_DUSTS.get("copper").get(), 12));
                smelter.menuInventory().setItem(1, new ItemStack(ModItems.METAL_DUSTS.get("tin").get(), 4));
                smelter.menuInventory().setItem(2, new ItemStack(ModItems.ALLOY_INGOTS.get("bronze").get(), 64));
            }
            case OPENED -> {
                smelter.menuInventory().setItem(2, ItemStack.EMPTY);
                feed(smelter);
                for (var side : Direction.values()) FurnacePreview.wrench(level, player, side, ConnectionMode.AUTO);
                FurnacePreview.expect(level, Direction.values());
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
                FurnacePreview.wrench(level, player, Direction.NORTH, ConnectionMode.PULL);
                FurnacePreview.wrench(level, player, Direction.NORTH, ConnectionMode.PUSH);
                FurnacePreview.wrench(level, player, Direction.NORTH, ConnectionMode.NONE);
                // Sneaking, as a player does to place a cable against a machine that has a panel.
                player.setShiftKeyDown(true);
                for (var side : new Direction[] { Direction.EAST, Direction.UP, Direction.WEST })
                    FurnacePreview.use(level, player, new ItemStack(ModBlocks.COPPER_BUSBAR.get()), POS, side);
                player.setShiftKeyDown(false);
                FurnacePreview.expect(level, Direction.EAST, Direction.UP, Direction.WEST, Direction.SOUTH, Direction.DOWN);
            }
            case ITEM -> {
                FurnacePreview.clear(level);
                var hotbar = new ItemStack[] { new ItemStack(ModBlocks.ELECTRIC_ALLOY_SMELTER.get()), new ItemStack(ModBlocks.ELECTRIC_FURNACE.get()),
                        new ItemStack(Items.BLAST_FURNACE) };
                player.getInventory().setSelectedSlot(0);
                for (int i = 0; i < hotbar.length; i++) player.getInventory().setItem(i, hotbar[i]);
            }
            case IDLE, SEALED -> {
                player.closeContainer();
                FurnacePreview.clear(level);
                player.getInventory().clearContent();
                FurnacePreview.stand(player);
                FurnacePreview.use(level, player, new ItemStack(ModBlocks.ELECTRIC_ALLOY_SMELTER.get()), POS.below(), Direction.UP);
                if (view == View.SEALED) feed((ElectricAlloySmelterBlockEntity) level.getBlockEntity(POS));
            }
            case SHORT -> smelter.menuInventory().setItem(0, new ItemStack(Items.COPPER_INGOT, 2));
            case WORKING -> feed(smelter);
            case FULL -> smelter.menuInventory().setItem(2, new ItemStack(ModItems.ALLOY_INGOTS.get("bronze").get(), 62));
            case PORTS -> {
                smelter.menuInventory().setItem(2, ItemStack.EMPTY);
                level.setBlock(POS.east(), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.west(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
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

    /** Landing before the first picture ends the flight, and the camera is low enough to fall through the floor. */
    private static void front(ServerPlayer player) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        FurnacePreview.look(player, POS, 9.35, 101.45, 6.5);
    }

    /** True once the picture may be taken. */
    private static boolean panelReady(Minecraft game, View view) throws ReflectiveOperationException {
        var smelter = (ElectricAlloySmelterBlockEntity) game.level.getBlockEntity(POS);
        if (view.goggles()) {
            if (!(game.player.pick(6, 0, false) instanceof BlockHitResult hit) || !hit.getBlockPos().equals(POS)
                    || game.player.isShiftKeyDown() != (view == View.GOGGLES_SHIFT) || FurnacePreview.snapshot() == null
                    || smelter == null || smelter.progress() < 30 || smelter.progress() > 60) return false;
            FurnacePreview.readings(smelter, hit, view == View.GOGGLES_SHIFT);
            return true;
        }
        if (!(game.screen instanceof ElectricAlloySmelterScreen panel) || !(game.player.containerMenu instanceof MachineProcessingMenu menu)) return false;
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
            case SEALED -> menu.recipe() != null && !menu.working() && menu.energy() == 0;
            case SHORT -> menu.recipe() == null && menu.getSlot(0).getItem().getCount() == 2;
            case WORKING -> menu.working() && menu.energy() > 600 && menu.progress() > 30 && menu.progress() < 55;
            case FULL -> !menu.working() && menu.getSlot(2).getItem().getCount() == 62 && menu.progress() == 0;
            case TURNED -> {
                var server = game.getSingleplayerServer();
                var saved = server.submit(() -> MachineFaces.effective(server.overworld().getBlockEntity(POS), MachineFaces.Medium.ITEMS, Direction.EAST)).join();
                if (saved != FurnacePreview.faced) throw new AssertionError("The server kept " + saved + " instead of " + FurnacePreview.faced);
                yield game.level.getBlockState(POS).getValue(PortedMachine.PORTS.get(Direction.EAST));
            }
            default -> true;
        };
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.smelterPreview")) return;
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
        // The drawing must follow the server: the front only glows while the batch runs.
        if (view.block() && game.level.getBlockEntity(POS) instanceof ElectricAlloySmelterBlockEntity seen) {
            boolean lit = seen.getBlockState().getValue(BlockStateProperties.LIT);
            if (view == View.MELTING || view.compareTo(View.OPENED) >= 0 ? !lit : view != View.MOLTEN && lit) return;
            if (view == View.MELTING && (seen.progress() < 8 || seen.progress() > 24)) return;
            if (view != View.MELTING && lit && seen.progress() < 52) return;
        }
        saving = true;
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
