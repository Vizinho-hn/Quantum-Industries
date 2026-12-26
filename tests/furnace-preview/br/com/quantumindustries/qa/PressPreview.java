package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The Electromechanical Press in the world, with a real ingot held at each point of the stroke. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PressPreview {
    private static final BlockPos POS = FurnacePreview.POS;

    private enum View { EMPTY, INGOT, FALLING, PRESSED, RAISED, READY, PAPER, FRONT, OPENED, BACK, BELOW, CABLES, FAMILY, ITEM }

    private static volatile boolean ready, captured, settled;
    private static volatile View requested = View.EMPTY, applied;
    private static int age, ticks, frames;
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
            player.setGameMode(GameType.CREATIVE);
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
        // A click on the window of the desktop may open the panel.
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        if (!(level.getBlockEntity(POS) instanceof ElectromechanicalPressBlockEntity press)) { settled = age > 20; return; }
        // One operation takes 60 FE, and the ram stays where it is when the power ends.
        if (view == View.READY && press.output().isEmpty() || press.progress() < stop(view) && press.energy() < ElectromechanicalPressBlockEntity.ENERGY_PER_TICK)
            press.receiveEnergy(ElectromechanicalPressBlockEntity.ENERGY_PER_TICK);
        settled = age > 15 && (view == View.READY ? press.output().is(ModItems.COPPER_SHEET.get()) : press.progress() == stop(view));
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
            default -> {}
        }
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
        if (view != View.ITEM) FurnacePreview.aim(game.player, POS);
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (view == View.ITEM) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + View.values().length + " views");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        if (view == View.ITEM && frames == 0)
            game.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
        game.options.hideGui = view != View.ITEM;
        if (++frames > 600) throw new AssertionError("Timed out at " + view);
        if (saving || !settled || frames < (view == View.EMPTY ? 100 : 40)) return;
        if (view != View.ITEM && game.screen != null) return;
        if (game.level.getBlockEntity(POS) instanceof ElectromechanicalPressBlockEntity seen && seen.progress() != stop(view)) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
