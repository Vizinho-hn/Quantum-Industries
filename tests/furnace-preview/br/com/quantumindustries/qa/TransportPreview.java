package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.block.PeristalticPumpBlock;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.BellowsAlloyKilnBlockEntity;
import br.com.quantumindustries.block.entity.BellowsEjectorBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.block.entity.GravitationalSorterBlockEntity;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity;
import br.com.quantumindustries.block.entity.QuantumVaultBlockEntity;
import br.com.quantumindustries.block.entity.SubmersiblePumpBlockEntity;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Pictures of the transport machines between their pipes, from three quarters and from the side. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class TransportPreview {
    private static final boolean ON = Boolean.getBoolean("quantumindustries.transportPreview");
    private static final BlockPos POS = FurnacePreview.POS;

    private enum Machine { PUMP, TOAD, POOL, IDLE, EJECTOR, OUT, SORTER, CONVEYOR, RAMP, WORKSHOP, SCALE, TABLE, PRESS, MILL, LIFT, SHOP_A, SHOP_B, SHOP_C, CATALOG_A, CATALOG_B, ECO_A, ECO_B, BENCH, KILN, FIRED, SAW,
        LATHE, COLUMN, CRUCIBLE, CELL, HARVESTER, BRAZIER, VAULT, DESK, DRAFTING, VAT }
    /** Name of the picture, scene, and place of the camera next to the block. Same scenes stay together. */
    private record Shot(String name, Machine machine, double x, double y, double z) {}
    private static final Shot[] ALL = {
        new Shot("eco-a", Machine.ECO_A, .5, 2.6, -4.6), new Shot("eco-b", Machine.ECO_B, .5, 2.6, -4.6),
        new Shot("bench", Machine.BENCH, -.8, 1.9, -1.5), new Shot("bench-back", Machine.BENCH, 1.9, 1.9, 2.4),
        new Shot("kiln", Machine.KILN, -.8, 1.9, -1.5), new Shot("kiln-back", Machine.KILN, 1.9, 1.9, 2.4),
        new Shot("kiln-on", Machine.FIRED, -.8, 1.9, -1.5), new Shot("kiln-front", Machine.FIRED, .5, .8, -1.7), new Shot("kiln-top", Machine.FIRED, .6, 2.6, -.6),
        new Shot("saw", Machine.SAW, -.8, 1.9, -1.5), new Shot("saw-front", Machine.SAW, .5, 1.3, -1.7),
        new Shot("saw-back", Machine.SAW, -1.2, 1.9, 2.4), new Shot("saw-shaft", Machine.SAW, 2.6, 1.7, -1.8),
        new Shot("pump", Machine.PUMP, -1.7, 1.7, -2.1), new Shot("pump-side", Machine.PUMP, .2, .9, -2.6),
        new Shot("pump-front", Machine.PUMP, -2.8, 1.1, -.3), new Shot("pump-back", Machine.PUMP, 1.6, 1.8, 1.9),
        new Shot("toad", Machine.TOAD, -1, 1.9, -1.3), new Shot("toad-side", Machine.TOAD, .5, .7, -1.5),
        new Shot("pool", Machine.POOL, 2.9, 2.6, -3.4), new Shot("pool-side", Machine.POOL, .5, 1.1, -3.9),
        new Shot("ejector-idle", Machine.IDLE, -1.1, 1.9, -1.6), new Shot("ejector-idle-side", Machine.IDLE, .5, .7, -1.6),
        new Shot("ejector", Machine.EJECTOR, -1.1, 1.9, -1.6), new Shot("ejector-side", Machine.EJECTOR, .5, .7, -1.6),
        new Shot("ejector-out", Machine.OUT, .5, .7, -1.6),
        new Shot("sorter", Machine.SORTER, -1.2, 2.3, -1.3), new Shot("sorter-side", Machine.SORTER, -1.6, .9, .5),
        new Shot("sorter-back", Machine.SORTER, 2.2, 1.9, 2.1),
        new Shot("conveyor", Machine.CONVEYOR, 2.3, 2.1, -1.6), new Shot("conveyor-side", Machine.CONVEYOR, .5, .6, -2),
        new Shot("conveyor-end", Machine.CONVEYOR, -2.7, 1.6, -1.2),
        new Shot("ramp", Machine.RAMP, 1.5, 2.2, -2.4), new Shot("ramp-side", Machine.RAMP, .1, 1, -2.9),
        new Shot("ramp-close", Machine.RAMP, 1.3, 1.6, -1.3), new Shot("shaft-close", Machine.CONVEYOR, 3, 1.5, 2.6),
        new Shot("workshop", Machine.WORKSHOP, .5, 2.6, -4.6),
        new Shot("scale", Machine.SCALE, -.8, 1.9, -1.5), new Shot("scale-back", Machine.SCALE, 1.9, 1.9, 2.4),
        new Shot("table", Machine.TABLE, -.8, 1.9, -1.5), new Shot("table-back", Machine.TABLE, 1.9, 1.9, 2.4),
        new Shot("press", Machine.PRESS, -.8, 1.5, -1.5), new Shot("press-back", Machine.PRESS, 1.9, 1.5, 2.4),
        new Shot("mill", Machine.MILL, -.8, 1.9, -1.5), new Shot("mill-back", Machine.MILL, 1.9, 1.9, 2.4),
        new Shot("lift", Machine.LIFT, -1.9, 2.2, -2.9), new Shot("lift-back", Machine.LIFT, 2.6, 2.2, 3.4),
        new Shot("shop-a", Machine.SHOP_A, .5, 2.4, -3.9), new Shot("shop-b", Machine.SHOP_B, .5, 2.4, -3.9), new Shot("shop-c", Machine.SHOP_C, .5, 2.4, -3.9),
        new Shot("catalog-lathe", Machine.LATHE, -.8, 1.9, -1.5), new Shot("catalog-lathe-back", Machine.LATHE, 1.9, 1.9, 2.4),
        new Shot("catalog-column", Machine.COLUMN, -.8, 1.9, -1.5), new Shot("catalog-column-back", Machine.COLUMN, 1.9, 1.9, 2.4),
        new Shot("catalog-crucible", Machine.CRUCIBLE, -.8, 1.9, -1.5), new Shot("catalog-crucible-back", Machine.CRUCIBLE, 1.9, 1.9, 2.4),
        new Shot("catalog-cell", Machine.CELL, -.8, 1.9, -1.5), new Shot("catalog-cell-back", Machine.CELL, 1.9, 1.9, 2.4),
        new Shot("catalog-harvester", Machine.HARVESTER, -.8, 1.9, -1.5), new Shot("catalog-harvester-back", Machine.HARVESTER, 1.9, 1.9, 2.4),
        new Shot("catalog-brazier", Machine.BRAZIER, -.8, 1.9, -1.5), new Shot("catalog-brazier-back", Machine.BRAZIER, 1.9, 1.9, 2.4),
        new Shot("catalog-vault", Machine.VAULT, -.8, 1.9, -1.5), new Shot("catalog-vault-back", Machine.VAULT, 1.9, 1.9, 2.4),
        new Shot("catalog-desk", Machine.DESK, -.8, 1.9, -1.5), new Shot("catalog-desk-back", Machine.DESK, 1.9, 1.9, 2.4),
        new Shot("catalog-drafting", Machine.DRAFTING, -.8, 1.9, -1.5), new Shot("catalog-drafting-back", Machine.DRAFTING, 1.9, 1.9, 2.4),
        new Shot("catalog-vat", Machine.VAT, -.8, 1.9, -1.5), new Shot("catalog-vat-back", Machine.VAT, 1.9, 1.9, 2.4),
        new Shot("catalog-lathe-on", Machine.LATHE, -.8, 1.9, -1.5), new Shot("catalog-lathe-front-on", Machine.LATHE, .5, 1.1, -1.7),
        new Shot("catalog-column-on", Machine.COLUMN, -.8, 1.9, -1.5), new Shot("catalog-column-front-on", Machine.COLUMN, .5, 1.1, -1.7),
        new Shot("catalog-crucible-on", Machine.CRUCIBLE, -.8, 1.9, -1.5), new Shot("catalog-crucible-front-on", Machine.CRUCIBLE, .5, 1.1, -1.7),
        new Shot("catalog-cell-on", Machine.CELL, -.8, 1.9, -1.5), new Shot("catalog-cell-front-on", Machine.CELL, .5, 1.1, -1.7),
        new Shot("catalog-brazier-on", Machine.BRAZIER, -.8, 1.9, -1.5), new Shot("catalog-brazier-front-on", Machine.BRAZIER, .5, 1.1, -1.7),
        new Shot("catalog-vault-on", Machine.VAULT, -.8, 1.9, -1.5), new Shot("catalog-vault-front-on", Machine.VAULT, .5, 1.1, -1.7), new Shot("catalog-vault-block-on", Machine.VAULT, -.8, 1.9, -1.5),
        new Shot("catalog-a", Machine.CATALOG_A, .5, 2.4, -3.9), new Shot("catalog-b", Machine.CATALOG_B, .5, 2.4, -3.9),
        new Shot("item", Machine.RAMP, .1, 1, -2.9),
    };

    /** QI_SHOTS keeps only the views whose name matches, for a quick look at one lot. */
    private static final Shot[] SHOTS = java.util.Arrays.stream(ALL).filter(shot -> shot.name().matches(java.util.Objects.requireNonNullElse(System.getenv("QI_SHOTS"), ".*"))).toArray(Shot[]::new);

    private static volatile boolean ready, captured;
    private static volatile int requested, applied = -1, age;
    private static int ticks, frames;
    private static boolean saving;

    private static String name(int shot) {
        return SHOTS[shot].name();
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (++ticks == 1) {
            var server = player.level().getServer();
            for (String line : new String[] {"time set noon", "weather clear"})
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
            FurnacePreview.stand(player);
            player.getInventory().clearContent();
            int slot = 0;
            for (var block : List.of(ModBlocks.PERISTALTIC_PUMP, ModBlocks.SUBMERSIBLE_PUMP, ModBlocks.BELLOWS_EJECTOR, ModBlocks.GRAVITATIONAL_SORTER,
                    ModBlocks.MECHANICAL_CONVEYOR, ModBlocks.QUANTUM_VAULT)) player.getInventory().setItem(slot++, new ItemStack(block.get()));
        }
        if (ticks < 30) return;
        var shot = SHOTS[requested];
        if (applied != requested) {
            age = 0;
            if (applied < 0 || SHOTS[applied].machine() != shot.machine()) {
                run(player, "tick unfreeze");
                build(shot.machine(), player.level());
            } else age = 60;
            if (shot.machine() != SHOTS[Math.max(0, applied)].machine())
                age = shot.machine() == Machine.FIRED ? -20 : shot.machine() == Machine.SAW ? -60 : age;
            FurnacePreview.look(player, POS, POS.getX() + shot.x(), POS.getY() + shot.y(), POS.getZ() + shot.z());
            if (shot.name().endsWith("-on")) {
                if (player.level().getBlockEntity(POS) instanceof QuantumVaultBlockEntity vault) vault.setInitialItem(new ItemStack(shot.name().contains("block") ? Items.DIAMOND_BLOCK : Items.DIAMOND, 64));
                if (shot.machine() == Machine.BRAZIER) player.level().setBlock(POS, player.level().getBlockState(POS).setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL);
            }
            applied = requested;
        }
        age++;
        // The world stops while the item is on its way, so that every picture shows the same moment.
        if (shot.machine() == Machine.FIRED && age < 40 && Math.floorMod(age, 12) == 0) kiln(player.level(), player);
        if (shot.machine() == Machine.SAW && age == 0) saw(player.level(), player);
        if (age == 40) act(shot.machine(), player.level());
        if (age == (shot.machine() == Machine.SORTER ? 45 : shot.machine() == Machine.OUT ? 43 : 41)) run(player, "tick freeze");
    }

    private static void run(ServerPlayer player, String line) {
        var server = player.level().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), line);
    }

    /** Everything runs from east to west. */
    private static void build(Machine machine, ServerLevel level) {
        FurnacePreview.clear(level);
        for (int x = -4; x <= 4; x++) for (int y = 0; y <= 2; y++) for (int z = -3; z <= 5; z++)
            level.setBlock(POS.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (machine.ordinal() >= Machine.BENCH.ordinal()) {
            var block = machine == Machine.BENCH ? ModBlocks.FORMING_BENCH.get() : machine == Machine.SAW ? ModBlocks.MECHANICAL_SAWMILL.get() : switch (machine) {
                case LATHE -> ModBlocks.PRECISION_LATHE.get();
                case COLUMN -> ModBlocks.CRYOGENIC_COLUMN.get();
                case CRUCIBLE -> ModBlocks.INDUCTION_CRUCIBLE.get();
                case CELL -> ModBlocks.ELECTROLYTIC_CELL.get();
                case HARVESTER -> ModBlocks.MECHANICAL_HARVESTER.get();
                case BRAZIER -> ModBlocks.BELLOWS_BRAZIER.get();
                case VAULT -> ModBlocks.QUANTUM_VAULT.get();
                case DESK -> ModBlocks.RESEARCH_TABLE.get();
                case DRAFTING -> ModBlocks.RESEARCH_TABLE_TIER_1.get();
                case VAT -> ModBlocks.SETTLING_VAT.get();
                default -> ModBlocks.BELLOWS_ALLOY_KILN.get();
            };
            put(level, block.defaultBlockState().trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), POS);
            if (machine != Machine.SAW) return;
            for (int x : new int[] {1, 2}) put(level, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.X), POS.offset(x, 0, 0));
            var wheel = POS.offset(3, 0, 0);
            level.setBlock(wheel, ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), Block.UPDATE_ALL);
            level.setBlock(wheel.below(), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8), Block.UPDATE_ALL);
            level.setBlock(wheel.below().south(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        if (machine.ordinal() >= Machine.SHOP_A.ordinal()) {
            // Every machine that shares the wood and the iron of the workshop, two blocks apart.
            var row = switch (machine) {
                case SHOP_A -> List.of(ModBlocks.MECHANICAL_SAWMILL, ModBlocks.SMALL_COGWHEEL, ModBlocks.LARGE_COGWHEEL, ModBlocks.MECHANICAL_PULLEY, ModBlocks.IRON_FLYWHEEL);
                case SHOP_B -> List.of(ModBlocks.MAINSPRING_DRUM, ModBlocks.MANUAL_GRAIN_MILL, ModBlocks.FORMING_BENCH, ModBlocks.BELLOWS_ALLOY_KILN, ModBlocks.MANUAL_DYNAMO);
                case CATALOG_A -> List.of(ModBlocks.PRECISION_LATHE, ModBlocks.CRYOGENIC_COLUMN, ModBlocks.INDUCTION_CRUCIBLE, ModBlocks.ELECTROLYTIC_CELL, ModBlocks.MECHANICAL_HARVESTER);
                case CATALOG_B -> List.of(ModBlocks.BELLOWS_BRAZIER, ModBlocks.QUANTUM_VAULT, ModBlocks.RESEARCH_TABLE, ModBlocks.RESEARCH_TABLE_TIER_1, ModBlocks.SETTLING_VAT);
                case ECO_A -> List.of(ModBlocks.COOLING_TOWER, ModBlocks.DEEP_CORE_MINER, ModBlocks.HYDROPONIC_CHAMBER, ModBlocks.SLAG_REPROCESSOR, ModBlocks.GAS_TANK);
                case ECO_B -> List.of(ModBlocks.INDUSTRIAL_SENSOR, ModBlocks.EMERGENCY_SCRAM, ModBlocks.PRESSURIZED_GAS_TANK, ModBlocks.THERMAL_CONDUIT, ModBlocks.GAS_TANK);
                default -> List.of(ModBlocks.GRAVITY_WINCH, ModBlocks.MECHANICAL_HARVESTER, ModBlocks.SCREW_PRESS, ModBlocks.BELLOWS_EJECTOR, ModBlocks.GRAVITATIONAL_SORTER);
            };
            for (int i = 0; i < row.size(); i++) put(level, row.get(i).get().defaultBlockState()
                    .trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).trySetValue(BlockStateProperties.AXIS, Direction.Axis.Z), POS.offset(4 - 2 * i, 0, 0));
            return;
        }
        if (machine.ordinal() >= Machine.WORKSHOP.ordinal()) {
            var row = List.of(ModBlocks.BATCH_SCALE, ModBlocks.SORTING_TURNTABLE, ModBlocks.SCREW_PRESS, ModBlocks.STONE_MILL, ModBlocks.FREIGHT_LIFT);
            for (int i = 0; i < row.size(); i++) {
                if (machine != Machine.WORKSHOP && i != machine.ordinal() - Machine.SCALE.ordinal()) continue;
                var at = machine == Machine.WORKSHOP ? POS.offset(4 - 2 * i, 0, 0) : POS;
                put(level, row.get(i).get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), at);
                if (i == 4) for (int y = 1; y <= 2; y++) put(level, ModBlocks.LIFT_GUIDE.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), at.above(y));
            }
            return;
        }
        BlockState body = switch (machine) {
            case PUMP -> ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState();
            case TOAD, POOL -> ModBlocks.SUBMERSIBLE_PUMP.get().defaultBlockState();
            case IDLE, EJECTOR, OUT -> ModBlocks.BELLOWS_EJECTOR.get().defaultBlockState();
            case SORTER -> ModBlocks.GRAVITATIONAL_SORTER.get().defaultBlockState();
            case CONVEYOR, RAMP -> ModBlocks.MECHANICAL_CONVEYOR.get().defaultBlockState();
            default -> throw new AssertionError(machine);
        };
        if (machine == Machine.TOAD || machine == Machine.POOL) {
            toad(level, body, machine == Machine.POOL);
            return;
        }
        body = body.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
        if (machine == Machine.PUMP) body = body.setValue(PeristalticPumpBlock.FORMED, true);
        level.setBlock(POS, body, Block.UPDATE_ALL);
        body.getBlock().setPlacedBy(level, POS, body, null, ItemStack.EMPTY);
        var tube = ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState();
        if (machine == Machine.CONVEYOR || machine == Machine.RAMP) {
            boolean ramp = machine == Machine.RAMP;
            for (int x : new int[] {2, 1}) put(level, body, POS.offset(x, 0, 0));
            if (ramp) level.setBlock(POS, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            put(level, ramp ? body.setValue(MechanicalConveyorBlock.RAMP, true) : body, ramp ? POS.above() : POS);
            for (int x : new int[] {-1, -2}) put(level, body, POS.offset(x, ramp ? 1 : 0, 0));
            for (int z : new int[] {1, 2}) put(level, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.Z), POS.offset(1, 0, z));
            var wheel = POS.offset(1, 0, 3);
            level.setBlock(wheel, ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
            level.setBlock(wheel.below(), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8), Block.UPDATE_ALL);
            level.setBlock(wheel.below().west(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        for (int x : machine == Machine.PUMP ? new int[] {1, 2} : new int[] {-2, -1, 1, 2}) put(level, machine == Machine.PUMP ? ModBlocks.GLASS_PIPE.get().defaultBlockState()
                : (machine == Machine.EJECTOR || machine == Machine.IDLE || machine == Machine.OUT) && x > 0 ? (x == 1 ? Blocks.CHEST : Blocks.AIR).defaultBlockState() : tube, POS.offset(x, 0, 0));
        if (machine == Machine.SORTER) put(level, tube, POS.north());
        if (level.getBlockEntity(POS.east()) instanceof ChestBlockEntity chest) chest.setItem(0, new ItemStack(Items.IRON_INGOT, 64));
        put(level, level.getBlockState(POS), POS);
        if (machine == Machine.PUMP) {
            // A walled tank with three sources.
            for (int x = 2; x <= 4; x++) for (int z = -2; z <= 2; z++)
                if (x != 3 && z != 0 || x == 4 || Math.abs(z) == 2) level.setBlock(POS.offset(x, 0, z), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
            for (int z = -1; z <= 1; z++) level.setBlock(POS.offset(3, 0, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            pull(level, POS.east(2), Direction.EAST);
            put(level, ModBlocks.GLASS_PIPE.get().defaultBlockState(), POS.offset(0, 1, 0));
            for (int x : new int[] {0, -1, -2}) put(level, ModBlocks.GLASS_PIPE.get().defaultBlockState(), POS.offset(x, 2, 0));
            level.setBlock(POS.offset(-3, 2, 0), ModBlocks.SETTLING_VAT.get().defaultBlockState(), Block.UPDATE_ALL);
            put(level, level.getBlockState(POS.offset(-2, 2, 0)), POS.offset(-2, 2, 0));
            put(level, ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), POS.offset(-1, 0, 1));
            put(level, ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), POS.offset(-1, 0, 2));
            level.setBlock(POS.offset(-1, 0, 3), ModBlocks.CREATIVE_ENERGY_SOURCE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void pull(ServerLevel level, BlockPos at, Direction side) {
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(at);
        pipe.connectionModes().set(side, ConnectionMode.PULL);
        pipe.connectionChanged();
    }

    /** Alone on the floor, or at the bottom of a pool with a pipe that climbs over the wall. */
    private static void toad(ServerLevel level, BlockState body, boolean pool) {
        if (pool) for (int x = -2; x <= 2; x++) for (int y = 0; y <= 1; y++) for (int z = -2; z <= 2; z++)
            level.setBlock(POS.offset(x, y, z), (Math.abs(x) == 2 || Math.abs(z) == 2 ? Blocks.GLASS : Blocks.WATER).defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(POS, body.setValue(BlockStateProperties.WATERLOGGED, pool), Block.UPDATE_ALL);
        if (!pool) return;
        var pipe = ModBlocks.GLASS_PIPE.get().defaultBlockState();
        put(level, pipe.setValue(BlockStateProperties.WATERLOGGED, true), POS.above());
        for (int x : new int[] {0, -1, -2}) put(level, pipe, POS.offset(x, 2, 0));
        level.setBlock(POS.offset(-3, 2, 0), ModBlocks.SETTLING_VAT.get().defaultBlockState(), Block.UPDATE_ALL);
        put(level, level.getBlockState(POS.offset(-2, 2, 0)), POS.offset(-2, 2, 0));
        put(level, ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), POS.east());
        put(level, ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), POS.east(2));
        level.setBlock(POS.east(3), ModBlocks.CREATIVE_ENERGY_SOURCE.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Bronze, with one stroke of the bellows every twelve ticks. */
    private static void kiln(ServerLevel level, ServerPlayer player) {
        var kiln = (BellowsAlloyKilnBlockEntity) level.getBlockEntity(POS);
        if (age == -12) {
            kiln.bindAutomation(player);
            for (var item : List.of(Items.CHARCOAL, Items.CHARCOAL, Items.COPPER_INGOT, Items.COPPER_INGOT, Items.COPPER_INGOT))
                if (!kiln.insert(new ItemStack(item))) throw new AssertionError("The kiln refused " + item);
            if (!kiln.insert(new ItemStack(ModItems.INGOTS.get("tin").get()))) throw new AssertionError("The kiln refused tin.");
        }
        kiln.puff();
    }

    private static void saw(ServerLevel level, ServerPlayer player) {
        var saw = (MechanicalSawmillBlockEntity) level.getBlockEntity(POS);
        saw.bindAutomation(player);
        if (!saw.insertAutomated(new ItemStack(Items.OAK_LOG, 2))) throw new AssertionError("The sawmill refused the log.");
    }

    private static void act(Machine machine, ServerLevel level) {
        var entity = level.getBlockEntity(POS);
        if (machine == Machine.FIRED && entity instanceof BellowsAlloyKilnBlockEntity kiln && kiln.statusProgress() <= .25f)
            throw new AssertionError("The kiln stopped at " + kiln.status().getString());
        if (entity instanceof MechanicalSawmillBlockEntity saw && saw.progress() == 0) throw new AssertionError("The sawmill is " + saw.status().getString());
        if (entity instanceof PeristalticPumpBlockEntity pump && pump.status() != PeristalticPumpBlockEntity.Status.RUNNING)
            throw new AssertionError("The pump is " + pump.status());
        if (machine == Machine.POOL && entity instanceof SubmersiblePumpBlockEntity pump && pump.status() != SubmersiblePumpBlockEntity.Status.RUNNING)
            throw new AssertionError("The submersible pump is " + pump.status());
        if (machine != Machine.IDLE && entity instanceof BellowsEjectorBlockEntity ejector && !ejector.pulse(1, false)) throw new AssertionError("The ejector did not blow.");
        if (entity instanceof GravitationalSorterBlockEntity sorter) sorter.accept(new ItemStack(Items.IRON_INGOT), Direction.EAST);
        var belt = POS.offset(1, 0, 0);
        if (level.getBlockEntity(belt) instanceof MechanicalConveyorBlockEntity conveyor) {
            conveyor.accept(new ItemStack(Items.IRON_INGOT), Direction.EAST);
            org.slf4j.LoggerFactory.getLogger("TRANSPORT").info("TRANSPORT {} speed={}", machine, conveyor.angularVelocity());
        }
        if (level.getBlockEntity(POS.above()) instanceof MechanicalConveyorBlockEntity ramp) ramp.accept(new ItemStack(Items.IRON_INGOT), Direction.EAST);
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
        FurnacePreview.aim(game.player, POS);
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (requested == SHOTS.length - 1) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + SHOTS.length + " views");
                game.stop();
            } else requested++;
            return;
        }
        // A look at the moving parts only. The production tests cover the real work.
        if (name(requested).endsWith("-on") && game.level.getBlockEntity(POS) instanceof PlantBlockEntity plant) {
            for (var value : java.util.Map.of("progress", 50, "duration", 100, "cycleTick", 7, "reason", PlantBlockEntity.Reason.RUNNING).entrySet()) {
                var field = PlantBlockEntity.class.getDeclaredField(value.getKey());
                field.setAccessible(true);
                field.set(plant, value.getValue());
            }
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
