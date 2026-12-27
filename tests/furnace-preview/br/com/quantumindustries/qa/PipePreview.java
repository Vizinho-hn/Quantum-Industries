package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.FluidPipeBlock;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.entity.GasTransporterBlockEntity;
import br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity;
import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.gas.IndustrialGas;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Pictures of the six pipes, empty and with real contents moving through them. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PipePreview {
    private static final boolean ON = Boolean.getBoolean("quantumindustries.pipePreview");
    private static final BlockPos POS = FurnacePreview.POS;

    private enum View { OFF, ON, JOINTS, HAND }
    private static final int FRAMES = 20;
    private static final int CABLES = 6, LAST = CABLES * View.values().length + 2 + FRAMES;

    private static volatile boolean ready, captured;
    private static volatile int requested, applied = -1, age;
    private static int ticks, frames;
    private static boolean saving;

    /** Read on demand: this class loads before the blocks are registered. */
    private static Block cable(int index) {
        return List.of(ModBlocks.FLUID_PIPE, ModBlocks.GLASS_PIPE, ModBlocks.REFRACTORY_PIPE, ModBlocks.CLOSED_REFRACTORY_PIPE, ModBlocks.GAS_TRANSPORTER, ModBlocks.PNEUMATIC_TUBE).get(index).get();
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
            sources.clear();
            FurnacePreview.clear(level);
        }
        if (ticks < 30) return;
        if (applied != requested) {
            age = 0;
            apply(requested, level, player);
            applied = requested;
        }
        age++;
        // Only the upper end is supplied. Everything seen further on got there by itself.
        if (requested >= LAST - FRAMES - 2 || View.values()[requested % 4] != View.OFF)
            for (var pos : BlockPos.betweenClosed(1, 100, 1, 15, 104, 15)) if (sources.contains(pos)) supply(level, pos);
        for (var pos : BlockPos.betweenClosed(1, 100, 1, 15, 104, 15))
            if (level.getBlockEntity(pos) instanceof SteamBoilerBlockEntity boiler) {
                if (boiler.storedFluid() > 1000) drain(boiler.tank());
                // Something downstream uses the steam.
                if (level.getBlockEntity(pos.west()) instanceof GasTransporterBlockEntity last && last.amount() > 40) hold(level, last, 40);
            }
    }

    private static final Set<BlockPos> sources = new HashSet<>();

    private static void supply(ServerLevel level, BlockPos pos) {
        switch (level.getBlockEntity(pos)) {
            case FluidPipeBlockEntity pipe -> {
                try (var tx = Transaction.openRoot()) {
                    pipe.tank().insert(0, FluidResource.of(pipe.refractory() ? Fluids.LAVA : Fluids.WATER), 50, tx);
                    tx.commit();
                }
            }
            case GasTransporterBlockEntity pipe -> hold(level, pipe, GasTransporterBlockEntity.CAPACITY);
            case PneumaticTubeBlockEntity tube -> {
                if (age % 10 == 1 && tube.canAccept(Direction.UP)) tube.accept(new ItemStack(List.of(Items.IRON_INGOT, Items.REDSTONE, Items.DIAMOND, Items.COPPER_BLOCK).get(age / 10 % 4)), Direction.UP);
            }
            case null, default -> throw new AssertionError("No pipe at " + pos);
        }
    }

    private static void hold(ServerLevel level, GasTransporterBlockEntity pipe, int amount) {
        var tag = new CompoundTag();
        tag.putString("gas", IndustrialGas.STEAM.id.toString());
        tag.putInt("amount", amount);
        pipe.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
    }

    private static void drain(ResourceHandler<FluidResource> tank) {
        try (var tx = Transaction.openRoot()) {
            tank.extract(0, tank.getResource(0), tank.getAmountAsInt(0), tx);
            tx.commit();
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
                sources.clear();
                FurnacePreview.clear(level);
                int row = 0;
                for (int i : new int[] {5, 1, 2, 4}) route(level, cable(i), POS.offset(0, 0, 3 - 2 * row++));
                FurnacePreview.look(player, POS, 10.8, 103.4, 1.6);
            }
            return;
        }
        if (shot == LAST - FRAMES - 1) {
            command(level, "time set midnight");
            return;
        }
        if (shot == LAST - FRAMES - 2) {
            sources.clear();
            FurnacePreview.clear(level);
            for (int i = 0; i < CABLES; i++) route(level, cable(i), POS.offset(0, 0, 5 - 2 * i));
            FurnacePreview.look(player, POS, 14.5, 105.5, 0.5);
            return;
        }
        var cable = cable(shot / 4);
        switch (View.values()[shot % 4]) {
            case OFF -> {
                sources.clear();
                FurnacePreview.clear(level);
                route(level, cable, POS);
                FurnacePreview.look(player, POS, 8.9, 102.3, 5);
            }
            case ON -> FurnacePreview.look(player, POS, 8.9, 102.3, 5);
            case JOINTS -> {
                sources.clear();
                FurnacePreview.clear(level);
                // Alone, dead end, level bend, tee, cross, and one with all six sides.
                put(level, cable, POS.offset(3, 0, -2));
                for (int x = -3; x <= 2; x++) put(level, cable, POS.offset(x, 0, 1));
                for (int z = -1; z <= 2; z++) put(level, cable, POS.offset(-1, 0, z));
                put(level, cable, POS.offset(1, 0, 2));
                put(level, cable, POS.offset(2, 1, 1));
                put(level, cable, POS.offset(-1, 1, 1));
                put(level, cable, POS.offset(-3, 1, 1));
                put(level, cable, POS.offset(-3, 2, 1));
                sources.add(POS.offset(2, 1, 1));
                // The pump has a smaller mouth, so the pipe narrows to reach it.
                if (cable instanceof FluidPipeBlock) {
                    level.setBlock(POS.offset(3, 0, 1), ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), Block.UPDATE_ALL);
                    put(level, cable, POS.offset(2, 0, 1));
                    if (FluidPipeBlock.end(level.getBlockState(POS.offset(2, 0, 1)), Direction.EAST) != FluidPipeBlock.End.REDUCED)
                        throw new AssertionError("The pipe did not narrow at the pump");
                }
                FurnacePreview.look(player, POS, 9.6, 104.2, 3.8);
            }
            case HAND -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(cable));
        }
    }

    /** Leaves a machine, runs, turns, climbs and runs again. */
    private static void route(ServerLevel level, Block cable, BlockPos at) {
        boolean gas = cable == ModBlocks.GAS_TRANSPORTER.get();
        boolean items = cable == ModBlocks.PNEUMATIC_TUBE.get();
        if (items) level.setBlock(at.offset(-2, 4, 0), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(at.offset(3, 0, 0), items ? Blocks.CHEST.defaultBlockState() : ModBlocks.STEAM_BOILER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, gas ? Direction.WEST : Direction.NORTH), Block.UPDATE_ALL);
        sources.add(at.offset(-2, 3, 0));
        for (int x = 2; x >= -1; x--) put(level, cable, at.offset(x, 0, 0));
        put(level, cable, at.offset(-2, 0, 0));
        for (int y = 1; y <= 3; y++) put(level, cable, at.offset(-2, y, 0));
    }

    private static void put(ServerLevel level, Block cable, BlockPos pos) {
        level.setBlock(pos, Block.updateFromNeighbourShapes(cable.defaultBlockState(), level, pos), Block.UPDATE_ALL);
        for (var side : Direction.values()) {
            var next = pos.relative(side);
            if (level.getBlockState(next).is(cable))
                level.setBlock(next, Block.updateFromNeighbourShapes(level.getBlockState(next), level, next), Block.UPDATE_ALL);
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
        // Steam spreads by pressure, so the far end takes some seconds to fill.
        if (saving || age < (film ? 1 : requested >= LAST - FRAMES - 2 && !item || name(requested).equals("gas_pipe-on") ? 260 : 25) || frames < (requested == 0 ? 100 : film ? 1 : 30)) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, name(requested) + ".png", game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
