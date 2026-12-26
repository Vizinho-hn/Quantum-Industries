package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.util.ProblemReporter;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The alternator dial with a real geared motor. Only the hot rotor is written by the test. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GogglesPreview {
    private static final BlockPos CENTER = new BlockPos(8, 100, 8), ROTOR = CENTER.east(2);
    private enum View { UNLIT, RUNNING, OUTPUT_SIDE, CLOSE, FAR, SMALL_GUI, CHARTS, TRIPPED, TRIPPED_CHARTS, SHAFT_SIDE }

    private static volatile boolean ready, captured;
    private static volatile View requested = View.UNLIT, applied;
    private static int ticks, frames;
    private static boolean saving;
    private static final StringBuilder report = new StringBuilder();

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.setItemSlot(EquipmentSlot.HEAD, ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());
            var commands = level.getServer().getCommands();
            for (var line : new String[] { "time set noon", "weather clear" })
                commands.performPrefixedCommand(level.getServer().createCommandSourceStack(), line);
            for (int x = 0; x <= 18; x++) for (int z = 0; z <= 18; z++) for (int y = 99; y <= 104; y++)
                level.setBlock(new BlockPos(x, y, z), (y == 99 ? Blocks.POLISHED_ANDESITE : z == 18 ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState(), 3);
            level.setBlock(CENTER.north(), ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState(), 3);
            level.setBlock(CENTER.east().north(), ModBlocks.SMALL_COGWHEEL.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
            level.setBlock(CENTER.east(), ModBlocks.LARGE_COGWHEEL.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
            level.setBlock(ROTOR, ModBlocks.ELECTROMAGNETIC_GENERATOR.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
            level.setBlock(ROTOR.east(), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(), 3);
            // Only a player within reach may claim a machine.
            look(player, 11.9, 100.1, 5.4);
            for (var pos : new BlockPos[] { CENTER.north(), ROTOR })
                if (!rotor(level, pos).bind(player)) throw new AssertionError("No owner at " + pos);
        }
        var motor = rotor(level, applied == View.SHAFT_SIDE ? CENTER : CENTER.north());
        if (motor.energy() < 800) motor.receiveEnergy(48);
        var alternator = rotor(level, ROTOR);
        if (alternator.energy() > alternator.capacity() * 7 / 10) alternator.extractEnergy(64);
        if (applied == requested) return;
        switch (requested) {
            case UNLIT -> look(player, 11.9, 100.1, 5.4);
            case RUNNING -> {
                if (alternator.receiveEnergy(24) != 24) throw new AssertionError("Missing field charge");
            }
            case OUTPUT_SIDE -> look(player, 9.2, 100.6, 11.8);
            case CLOSE -> look(player, 10.5, 99.95, 6.9);
            case FAR -> look(player, 12.4, 100.4, 3.6);
            case SMALL_GUI, CHARTS -> look(player, 11.9, 100.1, 5.4);
            case TRIPPED -> heat(level, alternator, 100, true);
            case TRIPPED_CHARTS -> {}
            case SHAFT_SIDE -> {
                // A plain shaft leaves the driven face in sight.
                heat(level, alternator, 0, false);
                alternator.receiveEnergy(24);
                level.setBlock(CENTER.north(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(CENTER.east().north(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(CENTER.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
                level.setBlock(CENTER, ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState(), 3);
                look(player, 8.4, 100.5, 5.9);
                if (!rotor(level, CENTER).bind(player)) throw new AssertionError("No owner for the direct motor");
            }
        }
        applied = requested;
    }

    private static RotaryConversionBlockEntity rotor(ServerLevel level, BlockPos pos) { return (RotaryConversionBlockEntity) level.getBlockEntity(pos); }

    private static void look(ServerPlayer player, double x, double y, double z) {
        double dx = ROTOR.getX() + .5 - x, dy = ROTOR.getY() + .5 - y - player.getEyeHeight(), dz = ROTOR.getZ() + .5 - z;
        player.connection.teleport(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private static void heat(ServerLevel level, RotaryConversionBlockEntity alternator, int value, boolean trip) {
        var tag = alternator.saveWithoutMetadata(level.registryAccess());
        tag.putInt("rotor_heat", value);
        tag.putBoolean("thermal_trip", trip);
        alternator.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        level.sendBlockUpdated(ROTOR, alternator.getBlockState(), alternator.getBlockState(), Block.UPDATE_CLIENTS);
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.gogglesPreview")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (captured) {
            saving = captured = false;
            frames = 0;
            game.options.keyShift.setDown(false);
            if (view.ordinal() + 1 == View.values().length) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), report);
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        if (frames == 0) {
            game.options.hideGui = false;
            int scale = view == View.SMALL_GUI || view == View.TRIPPED_CHARTS ? 3 : 2;
            if (game.options.guiScale().get() != scale) {
                game.options.guiScale().set(scale);
                game.resizeGui();
            }
        }
        if (view == View.CHARTS || view == View.TRIPPED_CHARTS) game.options.keyShift.setDown(true);
        if (!(game.level.getBlockEntity(ROTOR) instanceof RotaryConversionBlockEntity alternator)) return;
        String state = String.format(Locale.ROOT, "%s rpm=%.1f fe=%d energy=%d field=%d excitation=%d heat=%d trip=%s gui=%dx%d%n", view,
                alternator.rpm(), alternator.lastGenerated(), alternator.energy(), alternator.field(), alternator.excitation(), alternator.rotorHeat(),
                alternator.isThermalTrip(), game.getWindow().getGuiScaledWidth(), game.getWindow().getGuiScaledHeight());
        if (++frames > 700) throw new AssertionError("Timed out: " + state);
        if (saving || frames < (view == View.TRIPPED || view == View.TRIPPED_CHARTS ? 14 : 30)) return;
        double rpm = Math.abs(alternator.rpm());
        if (view == View.UNLIT && (rpm < 12 || alternator.field() != 0)) return;
        if (view != View.UNLIT && view != View.TRIPPED && view != View.TRIPPED_CHARTS && (alternator.lastGenerated() <= 0 || rpm < (view == View.SHAFT_SIDE ? 30 : 50) || rpm > 65)) return;
        if ((view == View.TRIPPED || view == View.TRIPPED_CHARTS) && !alternator.isThermalTrip()) return;
        report.append(state);
        saving = true;
        Screenshot.grab(game.gameDirectory, view.ordinal() + "-" + view.name().toLowerCase(Locale.ROOT) + ".png", game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
