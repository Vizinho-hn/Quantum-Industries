package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What the goggles show on the other machines, with and without Shift. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GogglesTour {
    private enum Stop {
        SAWMILL(8, 8), SHAFT(7, 8), MOTOR(6, 8), CABLE(5, 8), FURNACE(3, 14), BOILER(6, 14), THERMOELECTRIC(9, 14), COMBUSTION(12, 14),
        TUBE(15, 14), FLUID_PIPE(17, 14), GAS_PIPE(19, 14),
        GEARBOX(4, 4), FLYWHEEL(5, 4), DRUM(6, 4), STEAM_ENGINE(9, 4), BIOFUEL(12, 4), THERMAL(15, 4), ACCUMULATOR(18, 4);

        private final BlockPos pos;
        Stop(int x, int z) { pos = new BlockPos(x, 100, z); }
    }

    private static volatile boolean ready, captured;
    private static volatile int requested, applied = -1;
    private static int ticks, frames;
    private static float aimed;
    private static boolean shift, saving;
    private static final StringBuilder report = new StringBuilder();

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) build(level, player);
        // Sneaking lowers the eyes, so the aim follows the pose.
        if (applied == requested && aimed == player.getEyeHeight()) return;
        look(player, Stop.values()[requested].pos);
        aimed = player.getEyeHeight();
        applied = requested;
    }

    private static void build(ServerLevel level, ServerPlayer player) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.getInventory().clearContent();
        player.setItemSlot(EquipmentSlot.HEAD, ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());
        for (var line : new String[] { "time set noon", "weather clear" })
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(), line);
        for (int x = 0; x <= 22; x++) for (int z = 0; z <= 18; z++) for (int y = 99; y <= 104; y++)
            level.setBlock(new BlockPos(x, y, z), (y == 99 ? Blocks.POLISHED_ANDESITE : z == 18 ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState(), 3);

        put(level, Stop.SAWMILL, ModBlocks.MECHANICAL_SAWMILL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        put(level, Stop.SHAFT, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        put(level, Stop.MOTOR, ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState());
        put(level, Stop.CABLE, ModBlocks.COPPER_BUSBAR.get().defaultBlockState());
        put(level, Stop.FURNACE, ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState());
        put(level, Stop.BOILER, ModBlocks.STEAM_BOILER.get().defaultBlockState());
        put(level, Stop.THERMOELECTRIC, ModBlocks.THERMOELECTRIC_GENERATOR.get().defaultBlockState());
        put(level, Stop.COMBUSTION, ModBlocks.COMBUSTION_GENERATOR.get().defaultBlockState());
        put(level, Stop.TUBE, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
        put(level, Stop.FLUID_PIPE, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        put(level, Stop.GAS_PIPE, ModBlocks.GAS_TRANSPORTER.get().defaultBlockState());
        put(level, Stop.GEARBOX, ModBlocks.COMPACT_GEARBOX.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        put(level, Stop.FLYWHEEL, ModBlocks.IRON_FLYWHEEL.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        put(level, Stop.DRUM, ModBlocks.MAINSPRING_DRUM.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        put(level, Stop.STEAM_ENGINE, ModBlocks.STEAM_ENGINE.get().defaultBlockState());
        put(level, Stop.BIOFUEL, ModBlocks.BIOFUEL_GENERATOR.get().defaultBlockState());
        put(level, Stop.THERMAL, ModBlocks.THERMAL_GENERATOR.get().defaultBlockState());
        put(level, Stop.ACCUMULATOR, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        var drive = Stop.GEARBOX.pos.west();
        level.setBlock(drive, ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(drive.west(), ModBlocks.CREATIVE_ENERGY_SOURCE.get().defaultBlockState(), Block.UPDATE_ALL);
        for (var stop : new Stop[] { Stop.CABLE, Stop.FURNACE })
            level.setBlock(stop.pos.west(), ModBlocks.CREATIVE_ENERGY_SOURCE.get().defaultBlockState(), Block.UPDATE_ALL);

        look(player, Stop.MOTOR.pos);
        ((RotaryConversionBlockEntity) level.getBlockEntity(Stop.MOTOR.pos)).bind(player);
        look(player, drive);
        ((RotaryConversionBlockEntity) level.getBlockEntity(drive)).bind(player);
        look(player, Stop.SAWMILL.pos);
        var saw = (MechanicalSawmillBlockEntity) level.getBlockEntity(Stop.SAWMILL.pos);
        saw.bindAutomation(player);
        var logs = new ItemStack(Items.OAK_LOG, 48);
        while (saw.insertAutomated(logs));
        look(player, Stop.FURNACE.pos);
        var furnace = (ElectricFurnaceBlockEntity) level.getBlockEntity(Stop.FURNACE.pos);
        furnace.bind(player);
        furnace.insert(new ItemStack(Items.RAW_IRON, 32));
        look(player, Stop.BOILER.pos);
        var boiler = (SteamBoilerBlockEntity) level.getBlockEntity(Stop.BOILER.pos);
        boiler.bind(player);
        boiler.addFuel(new ItemStack(Items.COAL, 8));
        look(player, Stop.COMBUSTION.pos);
        var combustion = (CombustionGeneratorBlockEntity) level.getBlockEntity(Stop.COMBUSTION.pos);
        combustion.bind(player);
        combustion.insertFuel(new ItemStack(Items.COAL, 8));
    }

    private static void put(ServerLevel level, Stop stop, BlockState state) { level.setBlock(stop.pos, state, Block.UPDATE_ALL); }

    private static void look(ServerPlayer player, BlockPos target) {
        double x = target.getX() + 1.1, y = 100.1, z = target.getZ() - 2.4;
        double dx = target.getX() + .5 - x, dy = target.getY() + .5 - y - player.getEyeHeight(), dz = target.getZ() + .5 - z;
        player.connection.teleport(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz))));
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.gogglesTour")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        var stop = Stop.values()[requested];
        if (captured) {
            saving = captured = false;
            frames = 0;
            shift = !shift;
            game.options.keyShift.setDown(shift);
            if (shift) return;
            if (requested + 1 == Stop.values().length) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), report);
                game.stop();
            } else requested++;
            return;
        }
        game.options.hideGui = false;
        // The first stop also waits for the shaft to reach its speed.
        if (++frames < (requested == 0 && !shift ? 140 : 24) || saving) return;
        if (!(game.player.pick(6, 0, false) instanceof BlockHitResult hit) || !hit.getBlockPos().equals(stop.pos)) {
            if (frames > 200) throw new AssertionError("Crosshair missed " + stop);
            return;
        }
        String name = String.format(Locale.ROOT, "tour-%02d-%s%s", requested, stop.name().toLowerCase(Locale.ROOT), shift ? "-shift" : "");
        report.append(name).append('\n');
        saving = true;
        Screenshot.grab(game.gameDirectory, name + ".png", game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
