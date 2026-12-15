package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.VoltaicPileBlock;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.block.entity.LoadRelayBlockEntity;
import br.com.quantumindustries.block.entity.PiezoSwitchBlockEntity;
import br.com.quantumindustries.block.entity.VoltaicPileBlockEntity;
import br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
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
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A renewable cistern, pump, vat, glass pipe, engine, copper cable and accumulator. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class SupplyLinePreview {
    private enum View {
        PLATE, IMPACT, SATURATED, RELAY, CUT, REJOIN, BELOW_ALARM, ALARM, BOTH, BANK,
        PUMP, INTAKE, SIDE, ACCUMULATOR, MIDDLE, FULL, TERMINAL,
        LINE, MANUAL, POWERED, BLOCKED, MIXING, TRANSFER, GENERATING, WORKSHOP, CHARGE, INSPECT
    }
    static final BlockPos ORIGIN = new BlockPos(8, 148, 8);
    private static final BlockPos PUMP = ORIGIN.west(2), VAT = ORIGIN.west(), ENGINE = ORIGIN.east(), CELL = ORIGIN.east(3);
    private static final boolean CLIPS = Boolean.getBoolean("quantumindustries.captureFrames");
    private static volatile View requested = View.values()[0], applied;
    private static volatile boolean ready, captured;
    private static boolean saving;
    private static int ticks, frames, age, movieFrame, completed;
    private static volatile int sceneAge;

    private static void put(ServerLevel level, int x, int y, int z, Block block) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.PERSISTENT)) state = state.setValue(BlockStateProperties.PERSISTENT, true);
        level.setBlock(ORIGIN.offset(x, y, z), state, 3);
    }

    static void shop(ServerLevel level) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set noon");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
        for (int x = -13; x <= 13; x++) {
            for (int z = -11; z <= 12; z++) {
                Block floor = Math.abs(z) <= 4 && Math.abs(x) <= 6
                        ? z == 0 ? Blocks.POLISHED_ANDESITE : z == 2 || z == -2 ? Blocks.SPRUCE_PLANKS : Blocks.STONE_BRICKS
                        : Blocks.GRASS_BLOCK;
                put(level, x, -1, z, floor);
            }
            for (int y = 0; y < 7; y++) {
                Block wall = Math.floorMod(x, 4) == 2 ? Blocks.STRIPPED_SPRUCE_LOG :
                        y == 0 ? Blocks.DEEPSLATE_BRICKS : y == 1 ? Blocks.BRICKS : y == 5 ? Blocks.SPRUCE_PLANKS :
                        y == 6 ? Blocks.DEEPSLATE_TILES : Blocks.GLASS_PANE;
                put(level, x, y, -4, wall);
                put(level, x, y, 8, wall);
            }
            if (x % 4 == 0) {
                put(level, x, 0, -3, Blocks.BARREL);
                put(level, x, 1, -3, Blocks.LANTERN);
                put(level, x, 0, 7, Blocks.BARREL);
                put(level, x, 1, 7, Blocks.LANTERN);
            }
            for (int y = 0; y < 2 + Math.floorMod(x * x, 5); y++) put(level, x, y, -7, Blocks.OAK_LEAVES);
        }
        for (int z = -3; z <= 5; z++) {
            put(level, -7, 0, z, Blocks.OAK_LEAVES);
            put(level, 7, 0, z, Blocks.OAK_LEAVES);
        }
        put(level, -3, 0, -3, Blocks.CRAFTING_TABLE);
        put(level, -2, 0, -3, Blocks.FURNACE);
        put(level, 2, 0, -3, Blocks.SMITHING_TABLE);
        put(level, 3, 0, -3, Blocks.BARREL);
    }

    static void camera(ServerPlayer player, BlockPos pos, double distance, float yaw, float pitch) {
        camera(player, pos, distance, yaw, pitch, .5);
    }

    private static void camera(ServerPlayer player, BlockPos pos, double distance, float yaw, float pitch, double centreY) {
        double angle = Math.toRadians(yaw);
        player.connection.teleport(pos.getX() + .5 + Math.sin(angle) * distance,
                pos.getY() + centreY - player.getEyeHeight() + distance * Math.tan(Math.toRadians(pitch)),
                pos.getZ() + .5 - Math.cos(angle) * distance, yaw, pitch);
    }

    private static void line(ServerLevel level) {
        level.setBlockAndUpdate(ORIGIN, Blocks.AIR.defaultBlockState());
        for (int x = -4; x <= -1; x++) for (int z = -2; z <= 1; z++) {
            put(level, x, -2, z, Blocks.STONE_BRICKS);
            if ((x == -3 || x == -2) && (z == -1 || z == 0)) put(level, x, -1, z, Blocks.WATER);
        }
        level.setBlockAndUpdate(PUMP, ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        level.setBlockAndUpdate(VAT, ModBlocks.BIOMASS_VAT.get().defaultBlockState());
        level.setBlockAndUpdate(ENGINE, ModBlocks.BIOFUEL_GENERATOR.get().defaultBlockState());
        level.setBlockAndUpdate(ORIGIN, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        level.setBlockAndUpdate(CELL, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        level.setBlockAndUpdate(CELL.west(), CopperCableBlock.computeState(level, CELL.west(),
                ModBlocks.COPPER_BUSBAR.get().defaultBlockState()));
        level.getEntitiesOfClass(ItemEntity.class, new AABB(ORIGIN).inflate(8)).forEach(ItemEntity::discard);
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (++ticks == 1) {
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            camera(player, ORIGIN, 2, 145, 21);
            shop(level);
            for (int x = -3; x <= 4; x++) put(level, x, 0, 0, Blocks.AIR);
        }
        if (ticks < 35) return;
        View view = requested;
        if (view != applied) {
            age = 0;
            switch (view) {
                case PLATE -> {
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.PIEZO_SWITCH.get().defaultBlockState());
                    camera(player, ORIGIN, 1.12, 151, 37, .10);
                }
                case IMPACT -> camera(player, ORIGIN, .97, 158, 19, .10);
                case SATURATED -> camera(player, ORIGIN, 1.06, 158, 24, .10);
                case RELAY -> {
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.LOAD_RELAY.get().defaultBlockState());
                    camera(player, ORIGIN, 1.48, 28, 19);
                }
                case CUT, REJOIN, BELOW_ALARM, ALARM -> {
                    if (view == View.CUT)
                        level.setBlockAndUpdate(ORIGIN.west(), ModBlocks.VOLTAIC_PILE.get().defaultBlockState());
                    var pile = (VoltaicPileBlockEntity) level.getBlockEntity(ORIGIN.west());
                    int threshold = pile.capacity() * (view == View.CUT || view == View.REJOIN ? 10 : 80) / 100;
                    pile.setStoredEnergy(threshold - (view == View.CUT || view == View.BELOW_ALARM ? 1 : 0));
                    camera(player, ORIGIN, 1.5, 18, 14);
                }
                case BOTH -> level.setBlockAndUpdate(ORIGIN.east(), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                case BANK -> camera(player, ORIGIN, 2.08, 11, 23);
                case PUMP -> {
                    level.setBlockAndUpdate(ORIGIN.west(), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(ORIGIN.east(), Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                    camera(player, ORIGIN, 1.57, 140, 23);
                }
                case INTAKE -> camera(player, ORIGIN, 1.68, -37, 19);
                case SIDE -> camera(player, ORIGIN, 1.6, -120, 17);
                case ACCUMULATOR -> {
                    level.setBlockAndUpdate(ORIGIN, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                    camera(player, ORIGIN, 1.6, 149, 21);
                }
                case MIDDLE, FULL -> {
                    var cell = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(ORIGIN);
                    cell.setStoredEnergy(view == View.FULL ? cell.capacity() : cell.capacity() / 2);
                }
                case TERMINAL -> camera(player, ORIGIN, 1.65, -38, 22);
                case LINE -> {
                    line(level);
                    camera(player, ORIGIN, 5.35, 157, 19);
                }
                case MANUAL -> {
                    camera(player, PUMP, 1.6, 198, 18);
                    var pump = (PeristalticPumpBlockEntity) level.getBlockEntity(PUMP);
                    if (!pump.pump(false) || pump.pump(false)) throw new AssertionError("Manual stroke or cooldown");
                }
                case POWERED -> {
                    var pump = (PeristalticPumpBlockEntity) level.getBlockEntity(PUMP);
                    if (Math.abs(pump.rollerTurns(0) + 1f / 16) > .001)
                        throw new AssertionError("Manual stroke did not settle");
                    if (pump.receiveEnergy(32) != 32) throw new AssertionError("Pump charge");
                }
                case BLOCKED -> camera(player, PUMP, 2.25, 148, 25);
                case MIXING -> {
                    var vat = (BiofuelMachineBlockEntity) level.getBlockEntity(VAT);
                    if (!vat.insertBiomass(new ItemStack(Items.WHEAT_SEEDS, 8))) throw new AssertionError("Feeding");
                    camera(player, VAT, 1.55, 162, 17);
                }
                case TRANSFER -> camera(player, ORIGIN, 1.98, 173, 13);
                case GENERATING -> camera(player, ENGINE, 1.6, 203, 17);
                case WORKSHOP -> camera(player, ORIGIN, 3.56, 174, 16);
                case CHARGE -> camera(player, CELL, 1.6, 153, 20);
                case INSPECT -> {
                    player.setGameMode(GameType.CREATIVE);
                    player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ENERGY_INSPECTION_GOGGLES.get()));
                    camera(player, VAT, 2.5, 180, 24);
                }
            }
            sceneAge = 0;
            applied = view;
        }
        if (view == View.IMPACT && age == 12) {
            var plate = (PiezoSwitchBlockEntity) level.getBlockEntity(ORIGIN);
            plate.pistonImpact();
            plate.pistonImpact();
            if (plate.energy() != PiezoSwitchBlockEntity.PULSE || plate.compression(.5f) <= 0)
                throw new AssertionError("One impact must produce exactly one pulse");
        }
        if (view == View.SATURATED && age % 21 == 0 && age > 0 && age <= 105) {
            var plate = (PiezoSwitchBlockEntity) level.getBlockEntity(ORIGIN);
            plate.pistonImpact();
            if (age == 105 && (plate.energy() != plate.capacity() || plate.compression(.5f) != 0))
                throw new AssertionError("A full plate must not report another stroke");
        }
        if (view.ordinal() >= View.CUT.ordinal() && view.ordinal() <= View.BANK.ordinal() && age == 17) {
            var relay = (LoadRelayBlockEntity) level.getBlockEntity(ORIGIN);
            boolean cutoff = view == View.CUT || view == View.BOTH || view == View.BANK;
            boolean alarm = view == View.ALARM || view == View.BOTH || view == View.BANK;
            int signal = level.getBlockState(ORIGIN).getSignal(level, ORIGIN, Direction.UP);
            if (relay.outputPaused() != cutoff || relay.contactLift(0) != (cutoff ? 1 : 0)
                    || signal != (alarm ? 15 : 0)) throw new AssertionError("Wrong relay state at " + view);
        }
        if (view == View.POWERED && age == 2) {
            var pump = (PeristalticPumpBlockEntity) level.getBlockEntity(PUMP);
            if (pump.receiveEnergy(32) != 32) throw new AssertionError("Pump top-up");
        }
        if (view == View.BLOCKED && age == 33) {
            var pump = (PeristalticPumpBlockEntity) level.getBlockEntity(PUMP);
            var vat = (BiofuelMachineBlockEntity) level.getBlockEntity(VAT);
            if (Math.abs(pump.rollerTurns(0) + .5f) > .001 || pump.rollerTurns(0) != pump.rollerTurns(1))
                throw new AssertionError("Blocked rollers should rest after 2.5 revolutions");
            if (vat.waterAmount() != 2000 || pump.energy() != 25 || pump.lastFlow() != 0)
                throw new AssertionError("Expected 2000 mB, 25 FE, blocked. Got " + vat.waterAmount() + ", " + pump.energy());
        }
        if (view == View.TRANSFER && age == 12) {
            var pipe = (FluidPipeBlockEntity) level.getBlockEntity(ORIGIN);
            pipe.connectionModes().set(Direction.WEST, ConnectionMode.PULL);
            pipe.connectionChanged();
        }
        if (view == View.INSPECT && age == 10) {
            var cell = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(CELL);
            var vat = (BiofuelMachineBlockEntity) level.getBlockEntity(VAT);
            var engine = (BiofuelMachineBlockEntity) level.getBlockEntity(ENGINE);
            var pipe = (FluidPipeBlockEntity) level.getBlockEntity(ORIGIN);
            int consumed = vat.residue().getCount() * BiofuelMachineBlockEntity.BATCH_MB
                    - vat.storedFluid() - pipe.storedFluid() - engine.storedFluid();
            if (cell.energy() <= 0 || consumed * BiofuelMachineBlockEntity.FE_PER_MB != cell.energy() + engine.energy())
                throw new AssertionError("Inconsistent liquid-to-energy balance");
        }
        sceneAge = ++age;
    }

    /** One PNG per rendered frame, even when more than one simulation tick runs between frames. */
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) {
        if (!CLIPS || !Boolean.getBoolean("quantumindustries.biofuelLine") || !ready || sceneAge < 5) return;
        View view = requested;
        if (view != applied || captured) return;
        if (view != View.IMPACT && view != View.REJOIN && view != View.BOTH
                && view != View.MIXING && view != View.GENERATING && view != View.TRANSFER && view != View.POWERED
                && view != View.WORKSHOP && view != View.MANUAL) return;
        var game = Minecraft.getInstance();
        String name = String.format(Locale.ROOT, "clip-%s-%05d.png", view.name().toLowerCase(Locale.ROOT), ++movieFrame);
        Screenshot.grab(game.gameDirectory, name, game.getMainRenderTarget(), 1, result -> {});
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.biofuelLine")) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        View view = requested;
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (completed++ != view.ordinal()) throw new AssertionError("Skipped a view before " + view);
            if (completed == View.values().length) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + completed + " views. 1 manual + 39 powered strokes. Full intake stops FE use. "
                        + "Renewable water, vat, glass pipe, generator, cable, battery. Verified liquid and energy balance. "
                        + "Piezo cooldown and saturation, relay cutoff, alarm and both states together.");
                game.stop();
            } else requested = View.values()[view.ordinal() + 1];
            return;
        }
        game.options.hideGui = view != View.INSPECT;
        if (++frames > 600) throw new AssertionError("Timeout at " + view);
        int delay = switch (view) {
            case PLATE -> 66;
            case IMPACT -> 14;
            case SATURATED -> 110;
            case LINE, ACCUMULATOR -> 36;
            case POWERED -> 21;
            case BLOCKED -> 38;
            case WORKSHOP -> 43;
            case MIXING -> 326;
            case GENERATING -> 96;
            case TRANSFER -> 17;
            default -> 26;
        };
        if (saving || frames < 8 || sceneAge < delay) return;
        if (view == View.IMPACT && (!(game.level.getBlockEntity(ORIGIN) instanceof PiezoSwitchBlockEntity plate)
                || plate.energy() != PiezoSwitchBlockEntity.PULSE || plate.compression(0) <= .15f)) return;
        if (view.ordinal() >= View.CUT.ordinal() && view.ordinal() <= View.BANK.ordinal()) {
            boolean cutoff = view == View.CUT || view == View.BOTH || view == View.BANK;
            boolean alarm = view == View.ALARM || view == View.BOTH || view == View.BANK;
            int stage = game.level.getBlockState(ORIGIN.west()).getValueOrElse(VoltaicPileBlock.CHARGE_STAGE, -1);
            if (!(game.level.getBlockEntity(ORIGIN) instanceof LoadRelayBlockEntity relay)
                    || relay.contactLift(1) != (cutoff ? 1 : 0)
                    || relay.getBlockState().getValue(BlockStateProperties.POWERED) != alarm
                    || stage != (view == View.CUT || view == View.REJOIN ? 1 : 2)) return;
        }
        if (view == View.POWERED && (!(game.level.getBlockEntity(PUMP) instanceof PeristalticPumpBlockEntity pump)
                || pump.lastFlow() == 0 || pump.rollerTurns(0) == pump.rollerTurns(1)))
            throw new AssertionError("Expected turning rollers on client");
        if (view == View.MIXING && (!(game.level.getBlockEntity(VAT) instanceof BiofuelMachineBlockEntity vat)
                || !vat.working() || vat.storedFluid() < 750)) return;
        if (view == View.TRANSFER && (!(game.level.getBlockEntity(ORIGIN) instanceof FluidPipeBlockEntity pipe)
                || pipe.visualFlow() == null)) return;
        if (view == View.GENERATING && (!(game.level.getBlockEntity(ENGINE) instanceof BiofuelMachineBlockEntity engine)
                || !engine.working())) return;
        if (view == View.CHARGE && (!(game.level.getBlockEntity(CELL) instanceof LeadAcidAccumulatorBlockEntity cell)
                || cell.energy() <= 0)) return;
        saving = true;
        System.out.println("LINE_VIEW " + view);
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, result -> captured = true);
    }
}
