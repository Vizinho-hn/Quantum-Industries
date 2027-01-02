package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.GridBatteryBlock;
import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.block.entity.LoadRelayBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Pictures of the battery, relay, switch, filling pump and hydroelectric turbine with their pipes and cables. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class EnergyPreview {
    private static final boolean ON = Boolean.getBoolean("quantumindustries.energyPreview");
    private static final BlockPos POS = FurnacePreview.POS;

    private enum Machine { BATTERY, BANK, RELAY, RELAY_OPEN, SWITCH_OFF, SWITCH_ON, PUMP, PIPE, TURBINE, OLD, ANCHOR, CARTRIDGES }
    private record Shot(String name, Machine machine, double x, double y, double z) {}
    /** -PenergyOnly=anchor keeps only the shots whose name starts with it. */
    private static final Shot[] SHOTS = java.util.Arrays.stream(new Shot[] {
        new Shot("battery", Machine.BATTERY, -.9, 1.6, -1.5), new Shot("battery-front", Machine.BATTERY, .5, .7, -1.6),
        new Shot("battery-side", Machine.BATTERY, -1.6, 1.1, .2), new Shot("battery-back", Machine.BATTERY, -.9, 1.7, 2.4), new Shot("bank", Machine.BANK, -1.8, 2, -3),
        new Shot("relay", Machine.RELAY, -1, 1.7, -1.3), new Shot("relay-side", Machine.RELAY, -1.5, .8, .5),
        new Shot("relay-open", Machine.RELAY_OPEN, -1, 1.7, -1.3), new Shot("relay-open-side", Machine.RELAY_OPEN, -1.5, .8, .5),
        new Shot("switch-off", Machine.SWITCH_OFF, -1.5, 1.5, -.9), new Shot("switch-off-side", Machine.SWITCH_OFF, -1.6, .7, .5),
        new Shot("switch-on", Machine.SWITCH_ON, -1.5, 1.5, -.9), new Shot("switch-on-side", Machine.SWITCH_ON, -1.6, .7, .5),
        new Shot("pump", Machine.PUMP, -2, 2.4, -2.3), new Shot("pump-side", Machine.PUMP, .5, 1.4, -2.9),
        new Shot("pump-back", Machine.PUMP, 2.4, 2.4, -2.3),
        new Shot("pipe", Machine.PIPE, -2.6, 2.6, -3), new Shot("pipe-back", Machine.PIPE, 3.6, 2.8, -2.6),
        new Shot("turbine", Machine.TURBINE, -4, 3.6, -3.6), new Shot("turbine-front", Machine.TURBINE, -5.2, 1.8, .5),
        new Shot("turbine-back", Machine.TURBINE, 4.6, 3.4, -4), new Shot("turbine-side", Machine.TURBINE, .5, 1.6, -5),
        new Shot("old", Machine.OLD, -1.6, 2.2, -2.2),
        new Shot("item", Machine.OLD, -1.6, 2.2, -2.2),
        new Shot("anchor", Machine.ANCHOR, -.9, 1.9, -1.4), new Shot("anchor-front", Machine.ANCHOR, .5, .6, -1.5),
        new Shot("anchor-back", Machine.ANCHOR, 1.9, 1.9, 2.4), new Shot("anchor-top", Machine.ANCHOR, .5, 2.9, -.3),
        new Shot("anchor-cartridges", Machine.CARTRIDGES, .5, 1.2, -1.4),
    }).filter(s -> s.name().startsWith(System.getProperty("quantumindustries.energyOnly", ""))).toArray(Shot[]::new);

    private static volatile boolean ready, captured;
    private static volatile int requested, applied = -1, age;
    private static int ticks, frames;
    private static boolean saving;

    private static String name(int shot) { return SHOTS[shot].name(); }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (++ticks == 1) {
            var server = player.level().getServer();
            for (String line : new String[] {"time set noon", "weather clear"})
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
            FurnacePreview.stand(player);
            player.getInventory().clearContent();
            int slot = 0;
            for (ItemLike item : new ItemLike[] {ModItems.GRID_BATTERY, ModBlocks.LOAD_RELAY, ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH, ModItems.FILLING_PUMP,
                    ModItems.HYDRO_TURBINE, ModItems.HYDRO_GENERATOR}) player.getInventory().setItem(slot++, new ItemStack(item));
        }
        if (ticks < 30) return;
        var shot = SHOTS[requested];
        if (applied != requested) {
            age = 0;
            if (applied < 0 || SHOTS[applied].machine() != shot.machine()) build(shot.machine(), player);
            else age = 60;
            FurnacePreview.look(player, target(shot.machine()), POS.getX() + shot.x(), POS.getY() + shot.y(), POS.getZ() + shot.z());
            applied = requested;
        }
        if (++age == 60) check(shot.machine(), player.level());
    }

    private static BlockPos target(Machine machine) {
        return machine == Machine.TURBINE || machine == Machine.PUMP || machine == Machine.OLD ? POS.above() : POS;
    }

    private static void build(Machine machine, ServerPlayer player) {
        var level = player.level();
        FurnacePreview.clear(level);
        var cable = ModBlocks.COPPER_BUSBAR.get().defaultBlockState();
        switch (machine) {
            case BATTERY, BANK -> {
                var battery = ModBlocks.GRID_BATTERY.get().defaultBlockState();
                level.setBlock(POS, battery.setValue(GridBatteryBlock.CHARGE, 3), Block.UPDATE_ALL);
                ((GridBatteryBlockEntity) level.getBlockEntity(POS)).restore(GridBatteryBlockEntity.CAPACITY / 4 * 3);
                if (machine == Machine.BANK) for (int x = 0; x <= 2; x++) for (int y = 0; y <= 1; y++) {
                    level.setBlock(POS.offset(x, y, 0), battery.setValue(GridBatteryBlock.CHARGE, 4), Block.UPDATE_ALL);
                    ((GridBatteryBlockEntity) level.getBlockEntity(POS.offset(x, y, 0))).restore(GridBatteryBlockEntity.CAPACITY);
                }
                else for (int x = 1; x <= 2; x++) put(level, cable, POS.offset(x, 0, 0));
            }
            case RELAY, RELAY_OPEN -> {
                level.setBlock(POS, ModBlocks.LOAD_RELAY.get().defaultBlockState(), Block.UPDATE_ALL);
                // The relay reads the batteries that touch it.
                level.setBlock(POS.south(), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(), Block.UPDATE_ALL);
                for (int z : new int[] {-1, -2}) put(level, cable, POS.offset(0, 0, z));
                charge(level, POS.south(), machine == Machine.RELAY ? 1 : 0);
            }
            case SWITCH_OFF, SWITCH_ON -> {
                level.setBlock(POS, ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), Block.UPDATE_ALL);
                for (int z : new int[] {1, 2, -1, -2}) put(level, cable, POS.offset(0, 0, z));
                if (machine == Machine.SWITCH_ON) {
                    var state = level.getBlockState(POS);
                    state.useWithoutItem(level, player, new BlockHitResult(POS.getCenter(), Direction.WEST, POS, false));
                }
            }
            case PUMP -> {
                for (int x = 1; x <= 3; x++) put(level, ModBlocks.PENSTOCK.get().defaultBlockState(), POS.offset(x, 0, 0));
                use(player, ModItems.FILLING_PUMP.get(), POS.east(), Direction.WEST);
                for (int z = 1; z <= 3; z++) put(level, cable, POS.offset(0, 1, z));
                put(level, level.getBlockState(POS.east()), POS.east());
            }
            case PIPE -> {
                // Bends, a branch and two loose ends.
                for (var pos : new BlockPos[] { POS.west(), POS, POS.above(), POS.above(2), POS.offset(1, 2, 0), POS.offset(1, 2, 1), POS.offset(1, 2, 2), POS.offset(2, 2, 0) })
                    put(level, ModBlocks.PENSTOCK.get().defaultBlockState(), pos);
            }
            case TURBINE -> {
                for (int x = 2; x <= 4; x++) put(level, ModBlocks.PENSTOCK.get().defaultBlockState(), POS.offset(x, 0, 0));
                use(player, ModItems.HYDRO_TURBINE.get(), POS.east(2), Direction.WEST);
                use(player, ModItems.HYDRO_GENERATOR.get(), POS.offset(1, 0, 1), Direction.UP);
                for (int z = 2; z <= 4; z++) put(level, ModBlocks.HIGH_VOLTAGE_CABLE.get().defaultBlockState(), POS.offset(0, 1, z));
            }
            case ANCHOR -> {
                level.setBlock(POS, ModBlocks.TEMPORAL_ANCHOR.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.east(2), ModBlocks.GRID_BATTERY.get().defaultBlockState(), Block.UPDATE_ALL);
                for (int x = 1; x <= 1; x++) put(level, cable, POS.offset(x, 0, 0));
            }
            case CARTRIDGES -> {
                int x = 1;
                for (ItemLike item : new ItemLike[] {ModItems.OVERCLOCK_CARTRIDGE, ModItems.AUTARCHY_CARTRIDGE, ModItems.FACTORY_DISK}) {
                    var at = POS.offset(x--, 0, 0);
                    level.setBlock(at.south(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_ALL);
                    var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, at, Direction.NORTH);
                    frame.setItem(new ItemStack(item), false);
                    level.addFreshEntity(frame);
                }
            }
            case OLD -> {
                // Placed before the machines grew.
                level.setBlock(POS, ModBlocks.HYDRO_TURBINE.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.above(), ModBlocks.HYDRO_GENERATOR.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(POS.east(2), ModBlocks.FILLING_PUMP.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** What a player does with the item in the hand. */
    private static void use(ServerPlayer player, BlockItem item, BlockPos against, Direction face) {
        var hit = new BlockHitResult(against.getCenter().relative(face, .5), face, against, false);
        var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(item), hit);
        if (!item.place(context).consumesAction()) throw new AssertionError("Could not place " + item);
    }

    private static void charge(ServerLevel level, BlockPos pos, int full) {
        if (level.getBlockEntity(pos) instanceof LeadAcidAccumulatorBlockEntity cell) cell.setStoredEnergy(full * LeadAcidAccumulatorBlockEntity.CAPACITY);
    }

    private static void check(Machine machine, ServerLevel level) {
        if (level.getBlockEntity(POS) instanceof LoadRelayBlockEntity relay && relay.outputPaused() != (machine == Machine.RELAY_OPEN))
            throw new AssertionError(machine + " paused=" + relay.outputPaused());
        var state = level.getBlockState(POS);
        if (machine == Machine.SWITCH_ON && !state.toString().contains("closed=true")) throw new AssertionError("The switch did not close: " + state);
        if (machine == Machine.TURBINE && !level.getBlockState(POS.offset(1, 1, 1)).is(ModBlocks.HYDRO_GENERATOR.get())) throw new AssertionError("No generator");
        if (machine == Machine.PUMP && !level.getBlockState(POS.above()).is(ModBlocks.FILLING_PUMP.get())) throw new AssertionError("No motor");
    }

    private static void put(ServerLevel level, BlockState state, BlockPos pos) {
        level.setBlock(pos, Block.updateFromNeighbourShapes(state, level, pos), Block.UPDATE_ALL);
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!ON) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        FurnacePreview.aim(game.player, target(SHOTS[requested].machine()));
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (requested == SHOTS.length - 1) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + SHOTS.length + " views");
                game.stop();
            } else requested++;
            return;
        }
        boolean item = name(requested).equals("item");
        if (item && frames == 0)
            game.setScreen(new CreativeModeInventoryScreen(game.player, game.player.connection.enabledFeatures(), false));
        game.options.hideGui = !item;
        if (++frames > 900) throw new AssertionError("Timed out at " + name(requested));
        if (saving || age < 70 || frames < (requested == 0 ? 100 : 20)) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, name(requested) + ".png", game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
