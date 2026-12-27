package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Pictures of the three energy cables in runs, bends, junctions and on a machine. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CablePreview {
    private static final boolean ON = Boolean.getBoolean("quantumindustries.cablePreview");
    private static final BlockPos POS = FurnacePreview.POS;

    private enum View { OFF, ON, JOINTS, HAND }
    private static final int FRAMES = 16;
    private static final int CABLES = 3, LAST = CABLES * View.values().length + 2 + FRAMES;

    private static volatile boolean ready, captured;
    private static volatile int requested, applied = -1, age;
    private static int ticks, frames;
    private static boolean saving;

    /** Read on demand: this class loads before the blocks are registered. */
    private static Block cable(int index) {
        return List.of(ModBlocks.COPPER_BUSBAR, ModBlocks.INSULATED_CONDUIT, ModBlocks.HIGH_VOLTAGE_CABLE).get(index).get();
    }

    private static String name(int shot) {
        if (shot >= LAST - FRAMES && shot < LAST) return "frame-" + (shot - LAST + FRAMES);
        if (shot == LAST - FRAMES - 2) return "together";
        if (shot == LAST - FRAMES - 1) return "night";
        if (shot == LAST) return "item";
        return cable(shot / 4).getDescriptionId().replaceAll(".*\\.", "") + "-" + View.values()[shot % 4].name().toLowerCase(Locale.ROOT);
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        if (++ticks == 1) {
            command(level, "time set noon");
            command(level, "weather clear");
            FurnacePreview.stand(player);
            FurnacePreview.clear(level);
        }
        if (ticks < 30) return;
        if (applied != requested) {
            age = 0;
            apply(requested, level, player);
            applied = requested;
        }
        age++;
        // A real battery feeds a real furnace. The cables light only while that energy flows.
        if (requested >= LAST - FRAMES - 2 || View.values()[requested % 4] != View.OFF)
            for (var pos : BlockPos.betweenClosed(2, 100, 2, 14, 104, 14)) {
                if (level.getBlockEntity(pos) instanceof LeadAcidAccumulatorBlockEntity battery) battery.setStoredEnergy(1000);
                if (level.getBlockEntity(pos) instanceof ElectricFurnaceBlockEntity furnace && furnace.input().getCount() < 8) {
                    furnace.menuInventory().setItem(ElectricFurnaceBlockEntity.INPUT_SLOT, new ItemStack(Items.RAW_IRON, 24));
                    furnace.menuInventory().setItem(ElectricFurnaceBlockEntity.HEATER_SLOT, new ItemStack(ModItems.COPPER_COIL.get()));
                }
            }
    }

    private static void command(ServerLevel level, String line) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
    }

    private static void apply(int shot, ServerLevel level, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (shot == LAST) {
            player.getInventory().clearContent();
            for (int i = 0; i < CABLES; i++) player.getInventory().setItem(i, new ItemStack(cable(i)));
            return;
        }
        if (shot >= LAST - FRAMES) {
            if (shot == LAST - FRAMES) {
                command(level, "time set noon");
                FurnacePreview.look(player, POS, 10.6, 102.7, 3.4);
            }
            return;
        }
        if (shot == LAST - FRAMES - 1) {
            command(level, "time set midnight");
            return;
        }
        if (shot == LAST - FRAMES - 2) {
            FurnacePreview.clear(level);
            for (int i = 0; i < CABLES; i++) route(level, cable(i), POS.offset(0, 0, 2 - 2 * i));
            FurnacePreview.look(player, POS, 12.5, 104.6, 1.5);
            return;
        }
        var cable = cable(shot / 4);
        switch (View.values()[shot % 4]) {
            case OFF -> {
                FurnacePreview.clear(level);
                route(level, cable, POS);
                FurnacePreview.look(player, POS, 8.9, 101.5, 6);
            }
            case ON -> {}
            case JOINTS -> {
                FurnacePreview.clear(level);
                // Alone, dead end, level bend, tee, cross, and one with all six sides.
                put(level, cable, POS.offset(3, 0, -1));
                for (int x = -3; x <= 2; x++) put(level, cable, POS.offset(x, 0, 1));
                for (int z = -1; z <= 2; z++) put(level, cable, POS.offset(-1, 0, z));
                put(level, cable, POS.offset(1, 0, 2));
                put(level, cable, POS.offset(2, 1, 1));
                put(level, cable, POS.offset(-1, 1, 1));
                put(level, cable, POS.offset(-3, 1, 1));
                put(level, cable, POS.offset(-3, 2, 1));
                FurnacePreview.look(player, POS, 9.6, 104.2, 3.8);
            }
            case HAND -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(cable));
        }
    }

    /** Leaves a machine, runs, turns, climbs and runs again. */
    private static void route(ServerLevel level, Block cable, BlockPos at) {
        level.setBlock(at.offset(3, 0, 0), ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState()
                .setValue(br.com.quantumindustries.logistics.PortedMachine.PORTS.get(Direction.WEST), true), Block.UPDATE_ALL);
        for (int x = 2; x >= -1; x--) put(level, cable, at.offset(x, 0, 0));
        put(level, cable, at.offset(-2, 0, 0));
        for (int y = 1; y <= 3; y++) put(level, cable, at.offset(-2, y, 0));
        level.setBlock(at.offset(-2, 4, 0), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!level.getBlockState(at.offset(2, 0, 0)).getValue(CopperCableBlock.EAST)) throw new AssertionError(cable + " missed the machine");
        for (int x = 0; x <= 1; x++) if (!level.getBlockState(at.offset(x, 0, 0)).getValue(CopperCableBlock.WEST)) throw new AssertionError(cable + " broke at " + x);
    }

    private static void put(ServerLevel level, Block cable, BlockPos pos) {
        level.setBlock(pos, CopperCableBlock.computeState(level, pos, cable.defaultBlockState()), Block.UPDATE_ALL);
        for (var side : Direction.values()) {
            var next = pos.relative(side);
            if (level.getBlockState(next).getBlock() instanceof CopperCableBlock)
                level.setBlock(next, CopperCableBlock.computeState(level, next, level.getBlockState(next)), Block.UPDATE_ALL);
        }
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!ON) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        boolean item = requested == LAST;
        if (!item) FurnacePreview.aim(game.player, POS);
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (item) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + (LAST + 1) + " views");
                game.stop();
            } else requested++;
            return;
        }
        if (item && frames == 0)
            game.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
        boolean hand = !item && requested < LAST - FRAMES - 2 && View.values()[requested % 4] == View.HAND;
        game.options.hideGui = !item && !hand;
        if (++frames > 900) throw new AssertionError("Timed out at " + name(requested));
        boolean film = requested > LAST - FRAMES && !item;
        if (saving || age < (film ? 1 : 25) || frames < (requested == 0 ? 100 : film ? 1 : 30)) return;
        boolean route = requested >= LAST - FRAMES - 2 && !item || !item && View.values()[requested % 4] == View.ON;
        boolean off = !item && requested < LAST - FRAMES - 2 && View.values()[requested % 4] == View.OFF;
        if (route || off) for (int z = -2; z <= 2; z++) for (int x = -2; x <= 2; x++) {
            var state = game.level.getBlockState(POS.offset(x, 0, z));
            if (state.hasProperty(CopperCableBlock.LIT) && state.getValue(CopperCableBlock.LIT) != route)
                throw new AssertionError(name(requested) + " shows the wrong light at " + x + " " + z);
        }
        saving = true;
        Screenshot.grab(game.gameDirectory, name(requested) + ".png", game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
