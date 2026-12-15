package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.client.render.MachinePose;
import net.minecraft.core.Direction;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.ModItems;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.core.ModBlocks.*;

/** Optional fixed cameras in a vanilla workshop. -PworkshopGallery=all or a comma-separated list. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class WorkshopGallery {
    private static final BlockPos ORIGIN = new BlockPos(8, 100, 8);
    private enum Scene {
        VANILLA, COLD, HOT, REAR, VANILLA_LINE, PRESS_OPEN, PRESS_DOWN, PRESS_DONE, MACHINING, FOUNDRY, STEAM, POWER, PIPING, STORAGE, CONTROLS, MIXED,
        TOOLS_RUNNING, HOT_LINE, BRONZE, GENERATION, RACK_EMPTY, RACK_LOADED, RACK_SWAPPED,
        DRIVE, STEAM_DETAIL, STEAM_HIGH, ENGINE_HIGH, BOILER_HIGH, ENGINE_LOW, BOILER_LOW
    }
    private static final String REQUEST = System.getProperty("quantumindustries.workshopGallery", "");
    private static final Scene[] SCENES = REQUEST.isEmpty() ? new Scene[0] :
            "all".equals(REQUEST) ? Scene.values() : Arrays.stream(REQUEST.split(","))
                .map(name -> Scene.valueOf(name.toUpperCase(Locale.ROOT))).toArray(Scene[]::new);
    static boolean enabled() { return SCENES.length > 0; }
    private static volatile int requested = -1, staged = -1;
    private static volatile boolean captured;
    private static boolean saving;
    private static int frames, ticks, settled;
    private static void place(ServerLevel level, int x, int y, int z, Block block) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.PERSISTENT)) state = state.setValue(BlockStateProperties.PERSISTENT, true);
        level.setBlock(ORIGIN.offset(x,y,z), state, 3);
    }

    private static void studio(ServerLevel level) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
        for (int x = -13; x <= 13; x++) for (int z = -11; z <= 12; z++) {
            boolean pathway = Math.abs(x) < 6 && Math.abs(z) <= 3;
            Block floor = pathway ? (z == 0 || Math.abs(x) == 5 ? Blocks.POLISHED_ANDESITE
                    : (x + z) % 5 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS) : Blocks.GRASS_BLOCK;
            place(level, x, -1, z, floor);
        }
        for (int x = -9; x <= 9; x++) {
            for (int y = 0; y < 6; y++) {
                Block panel = Math.floorMod(x, 4) == 2 ? Blocks.STRIPPED_SPRUCE_LOG :
                        y == 0 ? Blocks.STONE_BRICKS : y == 4 ? Blocks.SPRUCE_PLANKS :
                        y == 5 ? Blocks.DEEPSLATE_TILES : Blocks.GLASS_PANE;
                place(level, x, y, 4, panel);
            }
            if (x % 4 == 0) {
                place(level, x, 0, 3, Blocks.BARREL);
                place(level, x, 1, 3, Blocks.LANTERN);
            }
            for (int y = 0; y < 2 + Math.floorMod(x*x, 5); y++) place(level, x, y, 8, Blocks.OAK_LEAVES);
        }
        for (int z = -6; z <= 3; z++) {
            place(level, -6, 0, z, Blocks.OAK_LEAVES);
            place(level, 6, 0, z, Blocks.OAK_LEAVES);
        }
        place(level, 3, 0, 2, Blocks.CRAFTING_TABLE);
        place(level, 4, 0, 2, Blocks.FURNACE);
        place(level, -4, 0, 2, Blocks.SMITHING_TABLE);
        place(level, -3, 0, 2, Blocks.BARREL);
    }

    private static void lineup(ServerPlayer player, Block... machines) {
        for (int i = 0; i < machines.length; i++) place(player.level(), machines.length / 2 - i, 0, 0, machines[i]);
        player.connection.teleport(9.72, 100.15, 5.55, 22, 20);
    }

    private static void closeUp(ServerPlayer player, double distance, float yaw, float pitch) {
        double azimuth = Math.toRadians(yaw);
        player.connection.teleport(8.5 + Math.sin(azimuth) * distance,
                100.5 - 1.62 + distance * Math.tan(Math.toRadians(pitch)), 8.5 - Math.cos(azimuth) * distance,
                yaw, pitch);
    }

    private static boolean loadedBlock(Scene scene) {
        return scene == Scene.PRESS_DOWN || scene == Scene.PRESS_DONE || scene == Scene.RACK_LOADED || scene == Scene.RACK_SWAPPED;
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (requested < 0 || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            player.closeContainer();
            player.setGameMode(GameType.SPECTATOR);
            player.connection.teleport(9.47, 99.82, 7.19, 36, 27);
            studio(level);
        }
        if (ticks < 26) return;
        int index = requested;
        if (index >= SCENES.length) return;
        Scene scene = SCENES[index];
        if (staged != index) {
            if (!loadedBlock(scene)) {
                for (int x = -5; x <= 7; x++) for (int z = -2; z <= 1; z++)
                    place(level, x, 0, z, Blocks.AIR);
            }
            level.getEntitiesOfClass(ItemEntity.class, new AABB(ORIGIN).inflate(9)).forEach(ItemEntity::discard);
            switch (scene) {
                case VANILLA, COLD, HOT, REAR -> {
                    place(level,0,0,0, scene == Scene.VANILLA ? Blocks.BLAST_FURNACE : ELECTRIC_FURNACE.get());
                    if (scene == Scene.REAR) player.connection.teleport(7.52,99.86,9.84,-144,27);
                    else player.connection.teleport(9.47,99.82,7.19,36,27);
                    if (scene == Scene.HOT) ((ElectricFurnaceBlockEntity)level.getBlockEntity(ORIGIN))
                        .menuInventory().setItem(0, new ItemStack(Items.RAW_COPPER, 32));
                }
                case PRESS_OPEN -> {
                    place(level,0,0,0,ELECTROMECHANICAL_PRESS.get());
                    var press = (ElectromechanicalPressBlockEntity)level.getBlockEntity(ORIGIN);
                    if (!press.insertIngot(new ItemStack(Items.COPPER_INGOT))) throw new AssertionError("Press input");
                    player.connection.teleport(9.22,99.26,6.92,24,14);
                }
                case PRESS_DOWN, PRESS_DONE -> {
                    // Spend exactly half a cycle. The die must hold its position with no power.
                    if (!(level.getBlockEntity(ORIGIN) instanceof ElectromechanicalPressBlockEntity press)
                            || press.receiveEnergy(ElectromechanicalPressBlockEntity.ENERGY_PER_OPERATION / 2) != 30)
                        throw new AssertionError("Use press_open,press_down,press_done in order");
                }
                case TOOLS_RUNNING -> {
                    lineup(player, WIRE_DRAWING_BENCH.get(), ELECTROMECHANICAL_PRESS.get(), ELECTRIC_SAWMILL.get());
                    closeUp(player, 2.34, 11, 24);
                    var saw = (ElectricSawmillBlockEntity)level.getBlockEntity(ORIGIN.west());
                    saw.inventory().setItem(0, new ItemStack(Items.OAK_LOG, 16));
                }
                case HOT_LINE, BRONZE -> {
                    if (scene == Scene.HOT_LINE) {
                        lineup(player, ELECTRIC_FURNACE.get(), ELECTRIC_ALLOY_SMELTER.get(), THERMAL_GENERATOR.get());
                        closeUp(player, 2.38, 10, 26);
                        ((ElectricFurnaceBlockEntity)level.getBlockEntity(ORIGIN.east()))
                                .menuInventory().setItem(0, new ItemStack(Items.RAW_COPPER, 32));
                        ((ThermalGeneratorBlockEntity)level.getBlockEntity(ORIGIN.west())).insertCoal(new ItemStack(Items.COAL));
                    } else {
                        place(level,0,0,0,ELECTRIC_ALLOY_SMELTER.get());
                        closeUp(player, 1.53, 32, 21);
                    }
                    var smelter = (ElectricAlloySmelterBlockEntity)level.getBlockEntity(ORIGIN);
                    int batches = scene == Scene.BRONZE ? 1 : 5;
                    smelter.menuInventory().setItem(0, new ItemStack(Items.COPPER_INGOT, 3 * batches));
                    smelter.menuInventory().setItem(1, new ItemStack(ModItems.INGOTS.get("tin").get(), batches));
                }
                case GENERATION -> {
                    lineup(player, THERMAL_GENERATOR.get(), COMBUSTION_GENERATOR.get(), THERMOELECTRIC_GENERATOR.get());
                    closeUp(player, 2.0, 15, 26);
                    if (!((ThermalGeneratorBlockEntity)level.getBlockEntity(ORIGIN.east())).insertCoal(new ItemStack(Items.COAL))
                            || !((CombustionGeneratorBlockEntity)level.getBlockEntity(ORIGIN)).insertFuel(new ItemStack(Items.COAL)))
                        throw new AssertionError("Unable to light the generating set");
                }
                case RACK_EMPTY -> {
                    place(level,0,0,0,THERMOELECTRIC_GENERATOR.get());
                    place(level,-1,0,0,Blocks.PACKED_ICE);
                    place(level,1,0,0,Blocks.MAGMA_BLOCK);
                    closeUp(player, 1.60, 13, 34);
                }
                case RACK_LOADED, RACK_SWAPPED -> {
                    if (!(level.getBlockEntity(ORIGIN) instanceof ThermoelectricGeneratorBlockEntity unit))
                        throw new AssertionError("Run rack_empty first");
                    var rack = unit.modules();
                    rack.setItem(0, new ItemStack(ModItems.COPPER_HEATSINK.get()));
                    rack.setItem(1, new ItemStack(ModItems.ALUMINUM_HEATSINK.get()));
                    rack.setItem(2, new ItemStack(ModItems.THERMAL_FAN.get()));
                    if (scene == Scene.RACK_SWAPPED) {
                        rack.removeItem(0, 1);
                        rack.setItem(2, new ItemStack(ModItems.COPPER_HEATSINK.get()));
                        rack.setItem(3, new ItemStack(ModItems.THERMAL_FAN.get()));
                    }
                }
                case DRIVE -> {
                    place(level,-1,0,0,ELECTRIC_MOTOR.get());
                    level.setBlock(ORIGIN, MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                            .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
                    level.setBlock(ORIGIN.east(), ELECTROMAGNETIC_GENERATOR.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
                    closeUp(player, 2.08, 17, 17);
                }
                case STEAM_HIGH, ENGINE_HIGH, BOILER_HIGH, ENGINE_LOW, BOILER_LOW -> {
                    boolean pair = scene == Scene.STEAM_HIGH;
                    boolean boiler = scene == Scene.BOILER_HIGH || scene == Scene.BOILER_LOW;
                    boolean tall = scene != Scene.ENGINE_LOW && scene != Scene.BOILER_LOW;
                    player.setGameMode(GameType.CREATIVE);
                    player.connection.teleport(8.5, 100, 5.0, 0, 0);
                    for (int i = 0; i <= (pair || !boiler ? 1 : 0); i++) {
                        boolean tank = i == 1 || boiler;
                        var machine = tank ? STEAM_BOILER.get() : STEAM_ENGINE.get();
                        place(level, 0, 0, i, machine);
                        BlockPos pos = ORIGIN.south(i);
                        if (tall && (i == 0 || pair)) {
                            machine.setPlacedBy(level, pos, level.getBlockState(pos), player, new ItemStack(machine));
                            if (!br.com.quantumindustries.block.SteamHeadBlock.hasHead(level, pos))
                                throw new AssertionError("Missing steam head at " + pos);
                        }
                        if (tank) WorkshopPreview.fill(level, pos);
                    }
                    player.setGameMode(GameType.SPECTATOR);
                    double d = pair ? 3.35 : 2.15;
                    float yaw = pair ? 64 : boiler ? 28 : 43;
                    double a = Math.toRadians(yaw);
                    player.connection.teleport(8.5 + Math.sin(a) * d, (tall ? 101 : 100.5) - 1.62 + d * .28,
                            (pair ? 9 : 8.5) - Math.cos(a) * d, yaw, 15.6f);
                }
                case STEAM_DETAIL -> {
                    place(level,0,0,0,STEAM_ENGINE.get());
                    place(level,0,0,1,STEAM_BOILER.get());
                    WorkshopPreview.fill(level, ORIGIN.south());
                    level.setBlock(ORIGIN.east(), MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                            .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
                    closeUp(player, 2.18, 49, 20);
                }
                case VANILLA_LINE -> lineup(player, Blocks.CRAFTING_TABLE, Blocks.BLAST_FURNACE,
                        ELECTRIC_FURNACE.get(), Blocks.SMOKER, Blocks.BARREL);
                case MACHINING -> lineup(player, WIRE_DRAWING_BENCH.get(), ELECTROMECHANICAL_PRESS.get(),
                        ELECTRIC_SAWMILL.get());
                case FOUNDRY -> lineup(player, BELLOWS_BRAZIER.get(), ELECTRIC_FURNACE.get(), ELECTRIC_ALLOY_SMELTER.get());
                case STEAM -> lineup(player, THERMAL_GENERATOR.get(), STEAM_BOILER.get(), STEAM_ENGINE.get());
                case POWER -> lineup(player, ELECTRIC_MOTOR.get(), ELECTROMAGNETIC_GENERATOR.get(), THERMOELECTRIC_GENERATOR.get());
                case PIPING -> lineup(player, PERISTALTIC_PUMP.get(), BELLOWS_EJECTOR.get(), GRAVITATIONAL_SORTER.get());
                case STORAGE -> lineup(player, VOLTAIC_PILE.get(), LEAD_ACID_ACCUMULATOR.get(), SETTLING_VAT.get());
                case CONTROLS -> lineup(player, INDUSTRIAL_CIRCUIT_SWITCH.get(), LOAD_RELAY.get(), PIEZO_SWITCH.get());
                case MIXED -> lineup(player, ELECTROMECHANICAL_PRESS.get(), WIRE_DRAWING_BENCH.get(),
                        ELECTRIC_FURNACE.get(), STEAM_ENGINE.get(), COMBUSTION_GENERATOR.get());
            }
            staged = index;
        }
        if (scene == Scene.TOOLS_RUNNING) {
            var press = (ElectromechanicalPressBlockEntity)level.getBlockEntity(ORIGIN);
            if (press.input().isEmpty()) press.insertIngot(new ItemStack(Items.COPPER_INGOT));
            press.receiveEnergy(3);
            ((ElectricSawmillBlockEntity)level.getBlockEntity(ORIGIN.west())).receiveEnergy(4);
        }
        if (scene == Scene.BRONZE || scene == Scene.HOT_LINE)
            ((ElectricAlloySmelterBlockEntity)level.getBlockEntity(ORIGIN)).receiveEnergy(4);
        if (scene == Scene.HOT_LINE)
            ((ElectricFurnaceBlockEntity)level.getBlockEntity(ORIGIN.east())).receiveEnergy(24);
        if (scene == Scene.DRIVE)
            ((RotaryConversionBlockEntity)level.getBlockEntity(ORIGIN.west())).receiveEnergy(24);
        if (scene == Scene.HOT || scene == Scene.MIXED || scene == Scene.FOUNDRY)
            ((ElectricFurnaceBlockEntity)level.getBlockEntity(ORIGIN)).receiveEnergy(24);
        if ((scene == Scene.MIXED || scene == Scene.TOOLS_RUNNING) && level.getBlockEntity(ORIGIN.east()) instanceof WireDrawingBenchBlockEntity bench) {
            if (bench.input().isEmpty()) bench.insert(new ItemStack(ModItems.COPPER_SHEET.get()));
            bench.receiveEnergy(3);
        }
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!enabled() || !Boolean.getBoolean("quantumindustries.workshopPreview")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (requested < 0 && game.screen == null && game.getOverlay() == null) requested = 0;
        if (requested < 0 || requested != staged) return;
        if (captured) {
            saving = captured = false;
            frames = settled = 0;
            if (++requested == SCENES.length) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + SCENES.length + " gallery views " + Arrays.toString(SCENES));
                game.stop();
            }
            return;
        }
        game.options.hideGui = true;
        if (++frames > 180) throw new AssertionError("Gallery timed out at " + SCENES[requested]);
        if (saving || frames < (requested == 0 ? 68 : 28)) return;
        if (SCENES[requested] == Scene.HOT && !game.level.getBlockState(ORIGIN).getValueOrElse(BlockStateProperties.LIT,false)) return;
        if (SCENES[requested] == Scene.PRESS_DOWN
                && (!(game.level.getBlockEntity(ORIGIN) instanceof ElectromechanicalPressBlockEntity press)
                || press.running() || press.strokePhase(0) != .5f || press.energy() != 0)) return;
        if (SCENES[requested] == Scene.PRESS_DONE
                && (!(game.level.getBlockEntity(ORIGIN) instanceof ElectromechanicalPressBlockEntity press)
                || !press.output().is(ModItems.COPPER_SHEET.get()) || !press.input().isEmpty()
                || press.running() || press.strokePhase(0) != 0 || press.energy() != 0)) return;
        switch (SCENES[requested]) {
            case RACK_EMPTY, RACK_LOADED, RACK_SWAPPED -> {
                if (!(game.level.getBlockEntity(ORIGIN) instanceof ThermoelectricGeneratorBlockEntity unit)) return;
                var rack = unit.modules();
                if (SCENES[requested] == Scene.RACK_EMPTY && !rack.isEmpty()) return;
                if (SCENES[requested] == Scene.RACK_LOADED && (!rack.getItem(0).is(ModItems.COPPER_HEATSINK.get())
                        || !rack.getItem(1).is(ModItems.ALUMINUM_HEATSINK.get())
                        || !rack.getItem(2).is(ModItems.THERMAL_FAN.get()) || !rack.getItem(3).isEmpty()
                        || !MachinePose.capture(unit, 0).active())) return;
                if (SCENES[requested] == Scene.RACK_SWAPPED && (!rack.getItem(0).isEmpty()
                        || !rack.getItem(2).is(ModItems.COPPER_HEATSINK.get())
                        || !rack.getItem(3).is(ModItems.THERMAL_FAN.get()))) return;
            }
            case ENGINE_HIGH, ENGINE_LOW, STEAM_HIGH, DRIVE, STEAM_DETAIL -> {
                if (!(game.level.getBlockEntity(SCENES[requested] == Scene.DRIVE ? ORIGIN.east() : ORIGIN)
                        instanceof RotaryConversionBlockEntity rotor) || Math.abs(rotor.rpm()) < 1) return;
            }
            case BRONZE -> {
                if (!(game.level.getBlockEntity(ORIGIN) instanceof ElectricAlloySmelterBlockEntity smelter)
                        || !smelter.output().is(ModItems.ALLOY_INGOTS.get("bronze").get())
                        || smelter.output().getCount() != 4 || smelter.progress() != 0) return;
            }
            case HOT_LINE, GENERATION -> {
                if (!game.level.getBlockState(ORIGIN).getValueOrElse(BlockStateProperties.LIT, false)
                        || !game.level.getBlockState(ORIGIN.east()).getValueOrElse(BlockStateProperties.LIT, false)) return;
            }
            case TOOLS_RUNNING -> {
                if (!game.level.getBlockState(ORIGIN.west()).getValueOrElse(BlockStateProperties.LIT, false)
                        || !game.level.getBlockState(ORIGIN.east()).getValueOrElse(BlockStateProperties.LIT, false)) return;
            }
            default -> {}
        }
        // The client tick can already see a new inventory while the render target still
        // contains the previous frame. Let the scene reach the screen before capturing it.
        if (++settled < 6) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, "era2-" + SCENES[requested].name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
