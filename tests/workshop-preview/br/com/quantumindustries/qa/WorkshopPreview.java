package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ManualGrainMillBlockEntity;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.client.QuantumGuidebookScreen;
import br.com.quantumindustries.client.gui.SteamBoilerScreen;
import br.com.quantumindustries.menu.SteamEngineMenu;
import br.com.quantumindustries.menu.RotaryConversionMenu;
import br.com.quantumindustries.client.gui.RotaryConversionScreen;
import br.com.quantumindustries.menu.WireDrawingMenu;
import br.com.quantumindustries.client.gui.WireDrawingScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import br.com.quantumindustries.client.gui.SteamEngineScreen;
import br.com.quantumindustries.core.ModBlocks;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** A disposable flat world. Each camera waits for the server change and an actual client frame. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class WorkshopPreview {
    private static final BlockPos CENTER = new BlockPos(8, 100, 8);
    private static final Direction[] FACINGS = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    private enum View {
        MILL, WHEAT, QUARTER, FLOUR, MILL_SIDES, CRANK, HAMMER,
        ENGINE, ENGINE_BACK, BOILER, HEAT, WATER_GLASS, STEAM_LINE, SHAFT,
        BOILER_SCREEN, BOILER_SUPPLY, BOILER_DIAGNOSTICS, BOILER_PORTS,
        ENGINE_SCREEN, GOVERNOR, FOLD, EXTEND, ENGINE_SUPPLY, ENGINE_DIAGNOSTICS, ENGINE_PORTS,
        ENGINE_CODEX, WIRE_SCREEN, WIRE_TURN, WIRE_COMPLETE, WIRE_PORTS,
        MOTOR_SCREEN, MOTOR_OFF, MOTOR_ON, MOTOR_SUPPLY, MOTOR_PORTS,
        ALTERNATOR_SCREEN, ALTERNATOR_SUPPLY, ALTERNATOR_DIAGNOSTICS, REDUCTION, ALTERNATOR_PORTS, WORKSHOP
    }

    private static volatile boolean ready, captured;
    private static volatile View requested = View.MILL, applied;
    private static int age, ticks, frames;
    private static boolean saving;

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            player.closeContainer();
            player.setGameMode(GameType.SPECTATOR);
            player.connection.teleport(9.45, 99.82, 7.26, 38, 31);
            var server = level.getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
            for (int x = -4; x <= 21; x++) for (int z = -4; z <= 21; z++) {
                var tile = ((x + z) & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE;
                level.setBlock(new BlockPos(x, 99, z), tile.defaultBlockState(), 3);
            }
            clear(level);
        }
        if (ticks < 30) return;
        View view = requested;
        if (applied != view) {
            age = 0;
            switch (view) {
                case MILL -> {
                    for (int i = 0; i < FACINGS.length; i++)
                        level.setBlock(CENTER.east(2 * i), ModBlocks.MANUAL_GRAIN_MILL.get().defaultBlockState()
                                .setValue(BlockStateProperties.HORIZONTAL_FACING, FACINGS[i]), 3);
                }
                case WHEAT -> {
                    var stack = new ItemStack(Items.WHEAT);
                    if (!mill(level).insert(stack) || !stack.isEmpty()) throw new AssertionError("Wheat was not inserted");
                }
                case QUARTER -> stroke(level);
                case MILL_SIDES -> player.connection.teleport(11.5, 100.9, 2.7, 0, 18);
                case CRANK, HAMMER -> {
                    player.setGameMode(GameType.CREATIVE);
                    var tools = new ItemStack[] {
                            ModItems.HAND_CRANK.get().getDefaultInstance(), ModItems.MANUAL_HAMMER.get().getDefaultInstance(),
                            new ItemStack(ModBlocks.MANUAL_GRAIN_MILL.get()), new ItemStack(ModItems.FLOUR.get()),
                            new ItemStack(ModItems.BREAD_DOUGH.get()), new ItemStack(ModItems.RUSTIC_BREAD.get()),
                            new ItemStack(ModBlocks.STEAM_ENGINE.get()), new ItemStack(ModBlocks.STEAM_BOILER.get()),
                            new ItemStack(ModBlocks.WIRE_DRAWING_BENCH.get()) };
                    if (view == View.HAMMER) {
                        var first = tools[0]; tools[0] = tools[1]; tools[1] = first;
                    }
                    player.getInventory().setSelectedSlot(0);
                    for (int i = 0; i < tools.length; i++) player.getInventory().setItem(i, tools[i]);
                    player.connection.teleport(11.5, 100, 4.3, 0, 12);
                }
                case ENGINE -> {
                    player.setGameMode(GameType.SPECTATOR);
                    clear(level);
                    level.setBlock(CENTER, ModBlocks.STEAM_ENGINE.get().defaultBlockState(), 3);
                    player.connection.teleport(9.94, 99.68, 7.56, 57, 25);
                }
                case ENGINE_BACK -> player.connection.teleport(7.2, 99.68, 9.78, -135, 24);
                case BOILER -> {
                    level.setBlock(CENTER, ModBlocks.STEAM_BOILER.get().defaultBlockState(), 3);
                    player.connection.teleport(9.55, 99.82, 7.05, 36, 26);
                }
                case HEAT -> fill(level, CENTER);
                case WATER_GLASS -> player.connection.teleport(7.65, 99.68, 6.96, -29, 23);
                case STEAM_LINE -> {
                    level.setBlock(CENTER.north(), ModBlocks.STEAM_ENGINE.get().defaultBlockState(), 3);
                    player.connection.teleport(10.86, 100.09, 6.12, 51.5f, 23);
                }
                case SHAFT -> {
                    level.setBlock(CENTER.north().east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                            .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
                    player.connection.teleport(11.2, 100.54, 4.95, 36, 24);
                }
                case BOILER_SCREEN, ENGINE_SCREEN -> {
                    player.closeContainer();
                    player.setGameMode(GameType.CREATIVE);
                    player.connection.teleport(10.5, 100, 6.5, 59, 25);
                    if (view == View.BOILER_SCREEN) {
                        for (var base : java.util.List.of(CENTER, CENTER.north()))
                            if (!br.com.quantumindustries.block.SteamHeadBlock.setExtended(level, base, player, true))
                                throw new AssertionError("Cannot raise steam assembly");
                    }
                }
                case WIRE_SCREEN -> {
                    player.closeContainer();
                    player.setGameMode(GameType.CREATIVE);
                    player.connection.teleport(10, 100, 6, 30, 22);
                    player.getInventory().setSelectedSlot(0);
                    player.getInventory().setItem(0, ItemStack.EMPTY);
                    player.getInventory().setItem(1, new ItemStack(ModItems.HAND_CRANK.get()));
                    clear(level);
                    level.setBlock(CENTER, ModBlocks.WIRE_DRAWING_BENCH.get().defaultBlockState(), 3);
                    var bench = (WireDrawingBenchBlockEntity) level.getBlockEntity(CENTER);
                    if (!bench.insert(new ItemStack(ModItems.COPPER_SHEET.get())) || bench.receiveEnergy(18) != 18)
                        throw new AssertionError("Drawbench setup failed");
                }
                case MOTOR_SCREEN -> {
                    player.closeContainer();
                    clear(level);
                    level.setBlock(CENTER, ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState(), 3);
                    level.setBlock(CENTER.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                            .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
                    level.setBlock(CENTER.east(2), ModBlocks.ELECTROMAGNETIC_GENERATOR.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
                }
                case ALTERNATOR_SCREEN -> player.closeContainer();
                case ALTERNATOR_SUPPLY -> {
                    var rotor = (RotaryConversionBlockEntity) level.getBlockEntity(CENTER.east(2));
                    if (rotor.receiveEnergy(24) != 24) throw new AssertionError("Missing field charge");
                }
                case REDUCTION -> {
                    // Recover from overspeed without replacing the alternator, closing the menu or adding new excitation.
                    level.setBlock(CENTER, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(CENTER.north(), ModBlocks.ELECTRIC_MOTOR.get().defaultBlockState(), 3);
                    level.setBlock(CENTER.east().north(), ModBlocks.SMALL_COGWHEEL.get().defaultBlockState()
                            .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
                    level.setBlock(CENTER.east(), ModBlocks.LARGE_COGWHEEL.get().defaultBlockState()
                            .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
                }
                case WORKSHOP -> {
                    player.closeContainer();
                    player.setGameMode(GameType.SPECTATOR);
                    clear(level);
                    level.setBlock(CENTER, ModBlocks.MANUAL_GRAIN_MILL.get().defaultBlockState(), 3);
                    mill(level).insert(new ItemStack(Items.WHEAT));
                    level.setBlock(CENTER.west(), ModBlocks.WIRE_DRAWING_BENCH.get().defaultBlockState(), 3);
                    level.setBlock(CENTER.west(2), ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState(), 3);
                    var furnace = (ElectricFurnaceBlockEntity) level.getBlockEntity(CENTER.west(2));
                    furnace.menuInventory().setItem(0, new ItemStack(Items.RAW_COPPER, 8));
                    level.setBlock(CENTER.west(3), ModBlocks.STEAM_ENGINE.get().defaultBlockState(), 3);
                    level.setBlock(CENTER.west(3).south(), ModBlocks.STEAM_BOILER.get().defaultBlockState(), 3);
                    fill(level, CENTER.west(3).south());
                    player.connection.teleport(8.4, 100.66, 5.18, 22, 25);
                }
                default -> {}
            }
            applied = view;
        }
        if (view == View.FLOUR && age < 21 && age % 10 == 0) stroke(level);
        if (age == 12 && (view == View.BOILER_SCREEN || view == View.ENGINE_SCREEN || view == View.WIRE_SCREEN
                || view == View.MOTOR_SCREEN || view == View.ALTERNATOR_SCREEN)) {
            BlockPos pos = view == View.ENGINE_SCREEN ? CENTER.north()
                    : view == View.ALTERNATOR_SCREEN ? CENTER.east(2) : CENTER;
            level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false));
        }
        if (view.compareTo(View.MOTOR_SCREEN) >= 0 && view.compareTo(View.ALTERNATOR_PORTS) <= 0) {
            var motor = (RotaryConversionBlockEntity) level.getBlockEntity(
                    view.compareTo(View.REDUCTION) >= 0 ? CENTER.north() : CENTER);
            if (motor.energy() < 800) motor.receiveEnergy(48);
            if (view.compareTo(View.ALTERNATOR_DIAGNOSTICS) >= 0) {
                // A full reserve must keep the field alive; only then a consumer starts to drain it.
                var rotor = (RotaryConversionBlockEntity) level.getBlockEntity(CENTER.east(2));
                if (rotor.energy() == rotor.capacity()) filled++;
                if (filled > 60) {
                    if (rotor.needsExcitation()) throw new AssertionError("A full reserve switched the field off");
                    rotor.extractEnergy(64);
                }
            }
        }
        if (view == View.WORKSHOP) {
            var bench = (WireDrawingBenchBlockEntity) level.getBlockEntity(CENTER.west());
            if (bench.input().isEmpty()) bench.insert(new ItemStack(ModItems.COPPER_SHEET.get()));
            bench.receiveEnergy(3);
            ((ElectricFurnaceBlockEntity) level.getBlockEntity(CENTER.west(2))).receiveEnergy(24);
        }
        age++;
    }

    private static volatile int filled;
    private static void clear(ServerLevel level) {
        for (int x = -4; x <= 7; x++)
            for (int z = -2; z <= 2; z++) level.setBlock(CENTER.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 3);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(CENTER).inflate(9)).forEach(ItemEntity::discard);
    }

    private static ManualGrainMillBlockEntity mill(ServerLevel level) {
        return (ManualGrainMillBlockEntity) level.getBlockEntity(CENTER);
    }

    private static void stroke(ServerLevel level) {
        if (!mill(level).stroke()) throw new AssertionError("Mill stroke rejected");
    }

    static void fill(ServerLevel level, BlockPos pos) {
        var boiler = (SteamBoilerBlockEntity) level.getBlockEntity(pos);
        try (var tx = Transaction.openRoot()) {
            if (boiler.tank().insert(FluidResource.of(Fluids.WATER), 4000, tx) != 4000)
                throw new AssertionError("Water insertion failed");
            tx.commit();
        }
        for (int n = 0; n < 5; n++)
            if (!boiler.addFuel(new ItemStack(Items.COAL))) throw new AssertionError("Fuel insertion failed");
    }

    private static void press(Minecraft game, String key) {
        Component label = Component.translatable("gui.quantumindustries.qui." + key);
        for (var child : game.screen.children()) {
            if (child instanceof Button button && button.active && button.visible && button.getMessage().equals(label)) {
                button.onPress(new KeyEvent(32, 0, 0));
                return;
            }
        }
        throw new AssertionError("No enabled button " + key + " on " + game.screen);
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.workshopPreview") || WorkshopGallery.enabled()) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (view == View.WORKSHOP) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + View.values().length + " scenes, four directions, real milling, steam, regulator, Codex, hybrid drawbench 18 FE + 2 turns = 4 wires, FE motor controls, shaft, field charge, overspeed + recovery with a 2:1 reduction.");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        boolean menu = view.compareTo(View.BOILER_SCREEN) >= 0 && view != View.WORKSHOP;
        if (frames == 0) {
            switch (view) {
                case BOILER_SUPPLY, ENGINE_SUPPLY, MOTOR_SUPPLY, ALTERNATOR_SUPPLY -> press(game, "steam.supply");
                case BOILER_DIAGNOSTICS, ENGINE_DIAGNOSTICS, ALTERNATOR_DIAGNOSTICS -> press(game, "diagnostics");
                case BOILER_PORTS, ENGINE_PORTS, WIRE_PORTS, MOTOR_PORTS, ALTERNATOR_PORTS -> press(game, "connections");
                case WIRE_TURN, WIRE_COMPLETE -> press(game, "wire.crank");
                case MOTOR_OFF -> press(game, "drive.off");
                case MOTOR_ON -> press(game, "drive.on");
                case REDUCTION -> press(game, "monitor");
                case GOVERNOR -> press(game, "thermal.rpm_down");
                case FOLD -> press(game, "steam.compact");
                case EXTEND -> press(game, "steam.extended");
                case ENGINE_CODEX -> press(game, "codex");
                default -> {}
            }
        }
        game.options.hideGui = !menu && view != View.CRANK && view != View.HAMMER;
        if (++frames > (view == View.REDUCTION ? 1500 : 180)) throw new AssertionError("Timed out at " + view + " with " + game.screen
                + (game.player.containerMenu instanceof RotaryConversionMenu d ? " tenths=" + d.rpmTenths() + " FE/t=" + d.power()
                + " field=" + d.field() + " excitation=" + d.excitation() + " load=" + d.mechanical() + " energy=" + d.energy()
                + " tripped=" + d.tripped() + " filled=" + filled : ""));
        if (saving || frames < (view == View.MILL || view == View.WORKSHOP ? 80 : view == View.FLOUR ? 40 : 32)) return;
        if ((view == View.CRANK || view == View.HAMMER) && game.player.isSpectator()) return;
        if (view == View.BOILER_SCREEN && !(game.screen instanceof SteamBoilerScreen)
                || view == View.ENGINE_SCREEN && !(game.screen instanceof SteamEngineScreen)) return;
        if (view == View.ENGINE_CODEX && !(game.screen instanceof QuantumGuidebookScreen)) return;
        if (view == View.GOVERNOR && (!(game.player.containerMenu instanceof SteamEngineMenu engine)
                || engine.governor() != RotaryConversionBlockEntity.RPM_CEILING - SteamEngineMenu.RPM_STEP)) return;
        if (view.compareTo(View.WIRE_SCREEN) >= 0 && view.compareTo(View.WIRE_PORTS) <= 0) {
            if (!(game.screen instanceof WireDrawingScreen) || !(game.player.containerMenu instanceof WireDrawingMenu wire)
                    || wire.energy() != 0 || !wire.equipped() || wire.cooldown() != 0) return;
            if (view == View.WIRE_SCREEN && wire.progress() != 6 || view == View.WIRE_TURN && wire.progress() != 13) return;
            if (view == View.WIRE_COMPLETE && (wire.progress() != 0 || wire.getSlot(0).hasItem()
                    || !wire.getSlot(1).getItem().is(ModItems.COPPER_WIRE.get())
                    || wire.getSlot(1).getItem().getCount() != 4)) return;
            if (view == View.WIRE_PORTS && !wire.showingFaces) return;
        }
        if (view.compareTo(View.MOTOR_SCREEN) >= 0 && view.compareTo(View.ALTERNATOR_PORTS) <= 0) {
            if (!(game.screen instanceof RotaryConversionScreen)
                    || !(game.player.containerMenu instanceof RotaryConversionMenu drive)) return;
            if (drive.generator != (view.compareTo(View.ALTERNATOR_SCREEN) >= 0)) return;
            if (drive.enabled() != (view != View.MOTOR_OFF)) return;
            if (!drive.generator && drive.power() != (drive.enabled() ? RotaryConversionBlockEntity.MOTOR_COST : 0)) return;
            if (view == View.ALTERNATOR_SCREEN && (drive.rpmTenths() == 0 || drive.excitation() != 0)) return;
            // Straight from the motor, without gears: the regulator holds the shaft by itself.
            if (view == View.ALTERNATOR_DIAGNOSTICS && (drive.tripped() || drive.power() < 6 || drive.rpmTenths() == 0
                    || Math.abs(drive.rpmTenths()) > 650)) return;
            if (view == View.REDUCTION && (filled <= 60 || drive.tripped() || drive.power() <= 0 || drive.field() <= 0
                    || Math.abs(drive.rpmTenths()) < 500 || Math.abs(drive.rpmTenths()) > 600)) return;
            if ((view == View.MOTOR_PORTS || view == View.ALTERNATOR_PORTS) != drive.showingFaces) return;
        }
        if (view == View.FOLD || view == View.EXTEND) {
            if (!(game.player.containerMenu instanceof SteamEngineMenu)
                    || br.com.quantumindustries.block.SteamHeadBlock.hasHead(game.level, CENTER.north()) != (view == View.EXTEND)) return;
            if (!br.com.quantumindustries.block.SteamHeadBlock.hasHead(game.level, CENTER))
                throw new AssertionError("The other machine must keep its head");
        }
        if (view == View.FLOUR && (!(game.level.getBlockEntity(CENTER) instanceof ManualGrainMillBlockEntity mill)
                || !mill.output().is(ModItems.FLOUR.get()))) return;
        if (view == View.MILL_SIDES) for (int i = 0; i < FACINGS.length; i++)
            if (game.level.getBlockState(CENTER.east(2 * i)).getValue(BlockStateProperties.HORIZONTAL_FACING) != FACINGS[i])
                throw new AssertionError("Wrong mill orientation");
        if (view == View.STEAM_LINE && (!(game.level.getBlockEntity(CENTER.north()) instanceof RotaryConversionBlockEntity engine)
                || Math.abs(engine.rpm()) < 0.01)) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(java.util.Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
