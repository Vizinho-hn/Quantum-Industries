package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.logistics.ConnectionMode;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The Electric Alloy Smelter in the world, with real metals, a real batch and sides opened by the wrench. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class SmelterPreview {
    private static final BlockPos POS = FurnacePreview.POS;

    private enum View { EMPTY, METALS, MELTING, MOLTEN, READY, OPENED, BACK, BELOW, CABLES, ITEM }

    private static volatile boolean ready, captured, settled;
    private static volatile View requested = View.EMPTY, applied;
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
        // Power stops at the point of the batch that the picture needs.
        int until = switch (view) { case EMPTY, METALS -> 0; case MELTING -> 24; case READY -> 80; default -> 70; };
        if (view == View.READY ? smelter.output().isEmpty() : smelter.progress() < until) smelter.receiveEnergy(4);
        settled = switch (view) {
            case EMPTY, METALS -> age > 10 && smelter.progress() == 0;
            case READY -> !smelter.output().isEmpty();
            case MELTING -> smelter.progress() >= 20;
            default -> smelter.progress() >= 52;
        };
        // The batch is held in the middle, so that the machine is still running when the picture is taken.
        if (view != View.READY && smelter.progress() >= until && until > 0) feed(smelter);
        if (view == View.READY && settled && smelter.output().getCount() != 4) throw new AssertionError("The batch gave " + smelter.output());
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
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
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
            default -> {}
        }
    }

    private static void front(ServerPlayer player) { FurnacePreview.look(player, POS, 9.35, 101.45, 6.5); }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws IOException {
        if (!Boolean.getBoolean("quantumindustries.smelterPreview")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (view != View.ITEM) FurnacePreview.aim(game.player, POS);
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (view == View.ITEM) {
                game.setScreen(null);
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + View.values().length + " views");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        if (view == View.ITEM && frames == 0)
            game.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
        game.options.hideGui = view != View.ITEM;
        if (++frames > 900) throw new AssertionError("Timed out at " + view);
        if (saving || !settled || frames < (view == View.EMPTY ? 100 : 40)) return;
        // The drawing must follow the server: the front only glows while the batch runs.
        if (game.level.getBlockEntity(POS) instanceof ElectricAlloySmelterBlockEntity seen) {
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
