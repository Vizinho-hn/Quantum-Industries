package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.client.gui.HydroScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.hydro.FillingPumpBlockEntity;
import br.com.quantumindustries.hydro.HydroGeneratorBlockEntity;
import br.com.quantumindustries.hydro.HydroModel;
import br.com.quantumindustries.hydro.HydroTurbineBlockEntity;
import br.com.quantumindustries.hydro.HydroTurbineBlockEntity.Condition;
import br.com.quantumindustries.hydro.WaterIntakeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A lake of 16 by 13 blocks behind a wall, with the turbine nine blocks below the intake. The one-block machines of older worlds are in the deep plant. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class HydroPreview extends FactoryScene<HydroPreview.View> {
    enum View { BUILD, VALLEY, TURBINE, INTAKE, PIPE, PIPE_TOP, PANEL, DIAGNOSTICS, PORTS, MANUAL, BALANCE, DRAIN, PUMP, PUMP_PANEL, RAIN, SHARED, BLOCKED, FULL, RELOAD, OPEN_VALLEY, GUARDED, BREACH, FILLING, FLOODED, RESERVE, HEIGHTS, DEEPER, ITEM }
    private static final HydroPreview RUN = "hydro".equals(System.getProperty("quantumindustries.productionPreview")) ? new HydroPreview() : null;
    private static final BlockPos INTAKE = SupplyLinePreview.ORIGIN.above(80), WHEEL = INTAKE.offset(3, -9, 0);
    private static final BlockPos SECOND = INTAKE.offset(0, 0, -4), SECOND_WHEEL = WHEEL.offset(0, 0, -4);
    private static final int LENGTH = 16, HALF = 6, DEPTH = 8, AREA = LENGTH * (2 * HALF + 1);
    private static final BlockPos PUMP = INTAKE.offset(-6, 0, 34), RIVER = PUMP.offset(1, -5, 0), GATE = PUMP.offset(-10, 0, 0), RACK = PUMP.offset(-10, -3, 0);
    private static final int BASIN = 9 * 9 * 5;
    private double water, received, drawn, made, firstHead, firstPower;
    private long delivered;
    private int energy, clicks;
    private String summary = "";
    private View shown;

    private HydroPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    /** Stands in for a land claim mod. */
    @SubscribeEvent public static void claim(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (RUN != null && RUN.guarded) event.setCanceled(true);
    }
    private boolean guarded;
    private int split;
    private static final BlockPos HIGH = PUMP.offset(-10, -1, 0), DEEP = PUMP.offset(-12, -13, 0);
    @Override protected int timeoutTicks() { return 1500; }
    @Override protected int duration(View view) { return switch (view) {
        case VALLEY -> 140;
        case BALANCE -> 402;
        case DRAIN, PUMP -> 402;
        case PUMP_PANEL -> 140;
        case SHARED, RELOAD, RAIN -> 120;
        case FULL -> 330;
        case FILLING -> 420;
        case BREACH -> 200;
        case HEIGHTS -> 480;
        case FLOODED, RESERVE -> 130;
        default -> 60;
    }; }
    @Override protected boolean screen(View view) { return switch (view) {
        case PANEL, DIAGNOSTICS, PORTS, MANUAL, PUMP_PANEL, ITEM -> true;
        default -> false;
    }; }
    @Override protected String result() { return summary; }

    private static WaterIntakeBlockEntity lake(ServerLevel level) { return (WaterIntakeBlockEntity) level.getBlockEntity(INTAKE); }
    private static HydroTurbineBlockEntity wheel(ServerLevel level) { return (HydroTurbineBlockEntity) level.getBlockEntity(WHEEL); }
    private static HydroGeneratorBlockEntity generator(ServerLevel level) { return (HydroGeneratorBlockEntity) level.getBlockEntity(WHEEL.above()); }
    private static void film(ServerPlayer player, BlockPos site, double distance, float yaw, float pitch, double height) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        SupplyLinePreview.camera(player, site, distance, yaw, pitch, height);
    }
    private static void put(ServerLevel level, BlockPos pos, Block block, Direction front) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, front);
        level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(state, level, pos));
    }
    private static void fill(ServerLevel level, int x, int y, int z, int X, int Y, int Z, Block block) {
        for (var pos : BlockPos.betweenClosed(INTAKE.offset(x, y, z), INTAKE.offset(X, Y, Z))) level.setBlock(pos, block.defaultBlockState(), 2);
    }
    /** Pipes join their neighbours by themselves, exactly as when a player places them. */
    private void plant(ServerPlayer player, ServerLevel level, BlockPos intake) {
        put(level, intake, ModBlocks.WATER_INTAKE.get(), Direction.WEST);
        for (int y = 0; y >= -9; y--) put(level, intake.offset(1, y, 0), ModBlocks.PENSTOCK.get(), Direction.EAST);
        var turbine = intake.offset(3, -9, 0);
        use(player, ModItems.HYDRO_TURBINE.get(), intake.offset(1, -9, 0), Direction.EAST);
        check(level.getBlockEntity(turbine) instanceof HydroTurbineBlockEntity machine && machine.front() == Direction.EAST && blocks(level, turbine) == 9,
                "the turbine did not take its nine blocks: " + blocks(level, turbine));
        // Any corner of the turbine will do.
        use(player, ModItems.HYDRO_GENERATOR.get(), turbine.offset(1, 0, -1), Direction.UP);
        check(level.getBlockEntity(turbine.above()) instanceof HydroGeneratorBlockEntity && blocks(level, turbine.above()) == 9, "the generator missed the turbine");
    }
    /** What a player does with the item in the hand. */
    private void use(ServerPlayer player, net.minecraft.world.item.BlockItem item, BlockPos against, Direction face) {
        player.setGameMode(GameType.CREATIVE);
        player.teleportTo(against.getX() + .5, against.getY() + 4, against.getZ() + .5);
        var hit = new net.minecraft.world.phys.BlockHitResult(against.getCenter().relative(face, .5), face, against, false);
        var result = item.place(new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(item), hit));
        check(result.consumesAction(), "could not place " + item);
    }
    private static int blocks(ServerLevel level, BlockPos middle) {
        int found = 0;
        for (var pos : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1)))
            if (level.getBlockState(pos).is(level.getBlockState(middle).getBlock()) && !level.getBlockState(pos).isAir()) found++;
        return found;
    }
    /** Broken anywhere, a large machine leaves one item and no block behind. */
    private void dismantle(ServerLevel level, BlockPos middle, BlockPos broken, net.minecraft.world.item.Item item) {
        level.destroyBlock(broken, true);
        int dropped = 0;
        var around = new net.minecraft.world.phys.AABB(middle).inflate(3);
        for (var drop : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around, entity -> entity.getItem().is(item))) {
            dropped += drop.getItem().getCount();
            drop.discard();
        }
        int left = 0;
        for (var pos : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))) if (!level.getBlockState(pos).isAir()) left++;
        check(dropped == 1 && left == 0, item + " left " + left + " blocks and dropped " + dropped);
    }
    private static void cables(ServerLevel level, boolean present) {
        var line = new java.util.ArrayList<BlockPos>();
        for (int z = 2; z <= 6; z++) {
            level.setBlock(WHEEL.offset(0, 0, z), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            line.add(WHEEL.offset(0, 1, z));
        }
        if (present) wire(level, line.toArray(BlockPos[]::new));
        else for (var pos : line) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }
    private static void wire(ServerLevel level, BlockPos... line) {
        for (var pos : line) level.setBlockAndUpdate(pos, ModBlocks.HIGH_VOLTAGE_CABLE.get().defaultBlockState());
        for (var pos : line) level.setBlock(pos, CopperCableBlock.computeState(level, pos, level.getBlockState(pos)), 3);
    }
    /** Eight batteries of 256 FE/t each take the full 2,048 FE/t of one turbine. */
    private static java.util.List<BlockPos> cells() {
        var all = new java.util.ArrayList<BlockPos>();
        for (int z = 2; z <= 6; z++) all.add(WHEEL.offset(-1, 1, z));
        all.add(WHEEL.offset(0, 1, 7));
        all.add(WHEEL.offset(1, 1, 5));
        all.add(WHEEL.offset(1, 1, 6));
        return all;
    }
    private static final BlockPos[] SUPPLY = { PUMP.offset(0, 1, 3), PUMP.offset(0, 2, 1), PUMP.offset(0, 2, 2) };
    private static FillingPumpBlockEntity pump(ServerLevel level) { return (FillingPumpBlockEntity) level.getBlockEntity(PUMP); }
    private static int flooded(ServerLevel level) {
        int sources = 0;
        for (var pos : BlockPos.betweenClosed(PUMP.offset(-9, -4, -4), PUMP.offset(-1, 0, 4)))
            if (level.getFluidState(pos).isSource()) sources++;
        return sources;
    }
    private static void box(ServerLevel level, BlockPos from, BlockPos to, Block block) {
        for (var pos : BlockPos.betweenClosed(from, to)) level.setBlock(pos, block.defaultBlockState(), 2);
    }
    private static void level(ServerLevel level, double fill) {
        var intake = lake(level);
        var tag = intake.saveWithFullMetadata(level.registryAccess());
        tag.putDouble("stored", fill * intake.capacity());
        intake.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
    }
    private static void reload(ServerLevel level, BlockPos pos) {
        var tag = level.getBlockEntity(pos).saveWithFullMetadata(level.registryAccess());
        level.removeBlockEntity(pos);
        level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), tag, level.registryAccess()));
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case BUILD -> {
                level.getServer().setWeatherParameters(24000, 0, false, false);
                fill(level, 1, -11, -11, 18, -10, 11, Blocks.GRASS_BLOCK);
                fill(level, -18, -11, -11, 0, -1, 11, Blocks.STONE);
                fill(level, -18, 0, -9, -1, DEPTH, 9, Blocks.STONE);
                fill(level, -LENGTH, 0, -HALF, -1, DEPTH - 1, HALF, Blocks.WATER);
                fill(level, -LENGTH, DEPTH, -HALF, -1, DEPTH, HALF, Blocks.AIR);
                fill(level, 0, -9, -11, 0, DEPTH, 11, Blocks.STONE_BRICKS);
                fill(level, 0, DEPTH + 1, -11, 0, DEPTH + 1, 11, Blocks.STONE_BRICK_WALL);
                fill(level, 3, -10, -5, 18, -10, 1, Blocks.WATER);
                plant(player, level, INTAKE);
                cables(level, true);
                for (var pos : cells()) {
                    level.setBlockAndUpdate(pos.below(), Blocks.STONE_BRICKS.defaultBlockState());
                    put(level, pos, ModBlocks.LEAD_ACID_ACCUMULATOR.get(), Direction.EAST);
                }
                cables(level, true);
                film(player, INTAKE.offset(-8, 4, 0), 20, 205, 32, 0);
            }
            case VALLEY -> film(player, INTAKE.offset(-2, -1, 0), 23, 52, 34, 0);
            case TURBINE -> film(player, WHEEL, 5.2, 62, 24, .7);
            case INTAKE -> film(player, INTAKE.west(), 3.2, 240, 12, .4);
            case PIPE -> film(player, INTAKE.offset(1, -5, 0), 5, 40, 8, .5);
            case PIPE_TOP -> film(player, INTAKE.offset(1, 0, 0), 3.4, 40, 30, .5);
            case PANEL -> {
                player.setGameMode(GameType.SURVIVAL);
                CabinetPreview.stand(player, WHEEL);
                click(player, WHEEL.offset(1, 1, 1));
                check(player.containerMenu instanceof br.com.quantumindustries.hydro.HydroMenu, "a click on the generator opens the panel");
            }
            case BALANCE -> {
                player.closeContainer();
                wheel(level).setAutomatic();
                level(level, .8);
                film(player, INTAKE.offset(1, -4, 0), 14, 65, 18, 0);
            }
            case DRAIN -> {
                level(level, .02);
                wheel(level).setGate(HydroModel.GATE_STEPS);
            }
            case PUMP -> {
                // A redstone signal is enough. The FE arrives through the same cables.
                level.setBlockAndUpdate(WHEEL.offset(-1, -1, 1), Blocks.REDSTONE_BLOCK.defaultBlockState());
                level(level, .3);
                film(player, WHEEL, 5.2, 62, 24, .7);
            }
            case PUMP_PANEL -> {
                level.setBlockAndUpdate(WHEEL.offset(-1, -1, 1), Blocks.GRASS_BLOCK.defaultBlockState());
                player.setGameMode(GameType.SURVIVAL);
                CabinetPreview.stand(player, WHEEL);
                click(player, WHEEL);
            }
            case RAIN -> {
                player.closeContainer();
                if (wheel(level).pumping()) wheel(level).togglePump();
                level(level, .5);
                wheel(level).setAutomatic();
                level.getServer().setWeatherParameters(0, 24000, true, false);
            }
            case SHARED -> {
                level.getServer().setWeatherParameters(24000, 0, false, false);
                water = lake(level).stored();
                plant(player, level, SECOND);
                // The worst moment for the old intake to measure again is together with the new one.
                reload(level, INTAKE);
                film(player, INTAKE.offset(1, -5, -2), 12, 65, 16, 0);
            }
            case BLOCKED -> {
                level.setBlockAndUpdate(SECOND, Blocks.STONE_BRICKS.defaultBlockState());
                dismantle(level, SECOND_WHEEL.above(), SECOND_WHEEL.offset(1, 1, 1), ModItems.HYDRO_GENERATOR.get());
                dismantle(level, SECOND_WHEEL, SECOND_WHEEL.offset(-1, 0, 0), ModItems.HYDRO_TURBINE.get());
                level.setBlockAndUpdate(WHEEL.east(2), Blocks.STONE.defaultBlockState());
            }
            case FULL -> {
                level.setBlockAndUpdate(WHEEL.east(2), Blocks.AIR.defaultBlockState());
                cables(level, false);
            }
            case RELOAD -> {
                cables(level, true);
                water = lake(level).stored();
                energy = generator(level).energy();
                for (var pos : new BlockPos[] { INTAKE, WHEEL, WHEEL.above() }) reload(level, pos);
                check(lake(level).stored() == water && lake(level).area() == AREA && generator(level).energy() == energy, "save");
            }
            case OPEN_VALLEY -> {
                box(level, PUMP.offset(-13, -7, -8), PUMP.offset(8, -5, 8), Blocks.STONE);
                box(level, PUMP.offset(-11, -5, -6), PUMP.offset(0, 0, 6), Blocks.STONE_BRICKS);
                box(level, PUMP.offset(-9, -4, -4), PUMP.offset(-1, 0, 4), Blocks.AIR);
                box(level, PUMP.offset(-8, -4, -3), PUMP.offset(-6, -4, 2), Blocks.SHORT_GRASS);
                box(level, PUMP.offset(-11, 0, 0), GATE, Blocks.AIR);
                box(level, PUMP.offset(1, -5, -3), PUMP.offset(6, -5, 3), Blocks.WATER);
                for (int y = 0; y >= -4; y--) put(level, PUMP.offset(1, y, 0), ModBlocks.PENSTOCK.get(), Direction.EAST);
                level.setBlockAndUpdate(PUMP, Blocks.AIR.defaultBlockState());
                use(player, ModItems.FILLING_PUMP.get(), PUMP.offset(1, 0, 0), Direction.WEST);
                check(level.getBlockState(PUMP.above()).is(ModBlocks.FILLING_PUMP.get()) && pump(level).front() == Direction.WEST, "the pump has no motor");
                for (var pos : SUPPLY) put(level, pos, ModBlocks.LEAD_ACID_ACCUMULATOR.get(), Direction.EAST);
                wire(level, PUMP.offset(0, 1, 1), PUMP.offset(0, 1, 2));
                film(player, PUMP.offset(-3, -1, 0), 15, 118, 36, 0);
            }
            case GUARDED -> {
                guarded = true;
                pump(level).assign(player);
                box(level, PUMP.offset(-11, 0, 0), GATE, Blocks.STONE_BRICKS);
            }
            case BREACH -> guarded = false;
            case FILLING -> box(level, PUMP.offset(-11, 0, 0), GATE, Blocks.STONE_BRICKS);
            case HEIGHTS -> put(level, HIGH, ModBlocks.WATER_INTAKE.get(), Direction.EAST);
            case DEEPER -> {
                level.setBlockAndUpdate(HIGH, Blocks.STONE_BRICKS.defaultBlockState());
                var rack = (WaterIntakeBlockEntity) level.getBlockEntity(RACK);
                rack.draw(rack.stored());
                // Pumped from water at the level of the lake, before any turbine exists.
                water = rack.raise(100_000, RACK.getY());
                for (int y = -3; y >= -13; y--) put(level, PUMP.offset(-11, y, 0), ModBlocks.PENSTOCK.get(), Direction.EAST);
                put(level, DEEP, ModBlocks.HYDRO_TURBINE.get(), Direction.WEST);
            }
            case FLOODED -> {
                level.setBlockAndUpdate(PUMP.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                film(player, PUMP, 3.4, 215, 18, .6);
            }
            case RESERVE -> {
                level.setBlockAndUpdate(PUMP.below(), Blocks.STONE_BRICKS.defaultBlockState());
                put(level, RACK, ModBlocks.WATER_INTAKE.get(), Direction.EAST);
                film(player, PUMP.offset(-3, -1, 0), 15, 118, 36, 0);
            }
            case ITEM -> {
                player.getInventory().clearContent();
                player.setGameMode(GameType.SURVIVAL);
                int slot = 0;
                for (var item : new net.minecraft.world.level.ItemLike[] { ModItems.WATER_INTAKE, ModItems.PENSTOCK, ModItems.HYDRO_TURBINE,
                        ModItems.HYDRO_GENERATOR, ModItems.FILLING_PUMP, ModItems.HIGH_VOLTAGE_CABLE })
                    player.getInventory().setItem(slot++, new ItemStack(item));
            }
            default -> {}
        }
    }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        player.setHealth(player.getMaxHealth());
        var lake = lake(level);
        var wheel = wheel(level);
        var generator = generator(level);
        for (var pos : cells()) if (level.getBlockEntity(pos) instanceof LeadAcidAccumulatorBlockEntity cell)
            cell.setStoredEnergy(view == View.PUMP || view == View.PUMP_PANEL ? LeadAcidAccumulatorBlockEntity.CAPACITY : 0);
        for (var pos : SUPPLY) if (level.getBlockEntity(pos) instanceof LeadAcidAccumulatorBlockEntity cell)
            cell.setStoredEnergy(view == View.RESERVE ? 0 : LeadAcidAccumulatorBlockEntity.CAPACITY);
        filling(view, level);
        if (view == View.BUILD && age == 40) {
            check(lake.area() == AREA && lake.cells() == AREA * DEPTH && lake.depth() == DEPTH,
                    "lake " + lake.area() + "/" + lake.cells() + "/" + lake.depth());
            check(wheel.pipes() == 10, "pipes " + wheel.pipes());
            level(level, .75);
        }
        if (view == View.VALLEY && age == 130) {
            print("valley", level);
            check(wheel.condition() == Condition.RUNNING && wheel.power() > 0, "not generating: " + wheel.condition());
            check(Math.abs(wheel.head() - (9 + DEPTH * lake.fill())) < .05, "head " + wheel.head());
        }
        if (view == View.MANUAL && age == 50) check(!wheel.automatic() && wheel.gate() > 0, "gate " + wheel.gate());
        if (view == View.BALANCE || view == View.DRAIN) {
            if (age == 0) {
                water = lake.stored();
                received = drawn = made = 0;
                delivered = 0;
                energy = generator.energy();
            } else if (age <= 400) {
                received += lake.inflow();
                drawn += wheel.flow();
                made += wheel.power();
                delivered += generator.sent();
            }
            if (age == 20) { firstHead = wheel.head(); firstPower = wheel.power(); }
            if (age == 400) {
                print(view.name(), level);
                double left = lake.stored() - water;
                System.out.printf("HYDRO %s in=%.1f out=%.1f kept=%.1f FE=%.1f delivered=%d buffer=%d%n",
                        view, received, drawn, left, made, delivered, generator.energy() - energy);
                check(Math.abs(received - drawn - left) <= 2 * HydroModel.FULL_FLOW, "water is not conserved");
                check(Math.abs(made - delivered - (generator.energy() - energy)) <= 2 * HydroModel.RATED_POWER, "energy is not conserved");
                if (view == View.BALANCE) {
                    check(wheel.flow() <= lake.inflow() + .01 && left >= -1, "automatic mode drains the lake");
                    summary = String.format(java.util.Locale.ROOT, "Lake of %d blocks: %.1f FE/t at %.1f m with %.0f mB/t. ", AREA, wheel.power(), wheel.head(), wheel.flow());
                } else check(wheel.head() < firstHead && wheel.power() < firstPower && lake.fill() < .01
                        && Math.abs(wheel.flow() - lake.inflow()) < 1, "an open gate must empty the lake and then follow the stream");
            }
        }
        if (view == View.PUMP) {
            if (age == 40) {
                water = lake.stored();
                received = drawn = made = firstPower = 0;
                energy = generator.energy();
            } else if (age > 40 && age <= 400) {
                received += lake.inflow();
                drawn += wheel.flow();
                made += wheel.spent();
                firstPower += wheel.flow() * wheel.head() / HydroModel.METRE_MB_PER_FE;
            }
            if (age == 400) {
                print("pump", level);
                double kept = lake.stored() - water;
                System.out.printf("HYDRO pump raised=%.1f inflow=%.1f kept=%.1f paid=%.1f returns=%.1f%n", drawn, received, kept, made, firstPower);
                check(wheel.condition() == Condition.PUMPING && drawn > 0, "not pumping: " + wheel.condition());
                check(Math.abs(kept - drawn - received) <= 2 * HydroModel.FULL_FLOW, "pumped water is not conserved");
                check(made > 1.2 * firstPower && made < 1.3 * firstPower, "pumping paid " + made + " for " + firstPower);
                check(generator.sent() == 0, "the generator sold the FE of the pump");
                summary += String.format(java.util.Locale.ROOT, "Pumping paid %.0f FE for water worth %.0f FE. ", made, firstPower);
            }
        }
        if (view == View.PUMP_PANEL) {
            if (age == 70) check(wheel.pumping() && wheel.condition() == Condition.PUMPING, "button " + wheel.condition());
            if (age == 75) level(level, 1);
            if (age == 80) check(wheel.condition() == Condition.LAKE_FULL, "full lake " + wheel.condition());
            if (age == 85) level(level, .6);
        }
        if (view == View.RAIN && age == 110) {
            print("rain", level);
            check(lake.inflow() == 2 * AREA, "rain " + lake.inflow());
            check(generator.sent() > 1000, "the high voltage line carried only " + generator.sent());
            summary += String.format(java.util.Locale.ROOT, "Rain: %d FE/t through the high voltage line. ", generator.sent());
        }
        if (view == View.SHARED && age == 30) {
            var kept = lake.reservoir();
            check(kept == level.getBlockEntity(SECOND) && kept.turbines() == 2, "the new intake did not join, turbines " + kept.turbines());
            check(Math.abs(kept.stored() - water) < 30 * 2 * HydroModel.FULL_FLOW, "level changed from " + water + " to " + kept.stored());
        }
        if (view == View.SHARED && age == 110) {
            var other = (WaterIntakeBlockEntity) level.getBlockEntity(SECOND);
            var second = (HydroTurbineBlockEntity) level.getBlockEntity(SECOND_WHEEL);
            print("shared", level);
            var kept = lake.reservoir();
            check(other.reservoir() == kept && kept.turbines() == 2, "two intakes, turbines " + kept.turbines());
            check(second.condition() == Condition.RUNNING && wheel.condition() == Condition.RUNNING, second.condition() + "/" + wheel.condition());
            check(second.flow() + wheel.flow() <= kept.inflow() + .01, "the lake was spent twice");
            water = kept.stored();
        }
        if (view == View.BLOCKED && age == 50) {
            check(wheel.condition() == Condition.TAILRACE && wheel.flow() == 0, "outlet " + wheel.condition());
        }
        if (view == View.FULL && age == 325) {
            print("full", level);
            check(lake.reservoir() == lake && lake.stored() > water / 2, "the level was lost with the other intake: " + lake.stored() + " of " + water);
            check(wheel.condition() == Condition.FULL && generator.energy() <= HydroGeneratorBlockEntity.CAPACITY && wheel.flow() == 0, "full");
        }
        if (view == View.RELOAD && age == 110) {
            check(wheel.condition() == Condition.RUNNING, "after loading " + wheel.condition());
            summary += "Water and energy balances closed.";
        }
    }
    private void filling(View view, ServerLevel level) {
        if (!(level.getBlockEntity(PUMP) instanceof FillingPumpBlockEntity pump)) return;
        if (view == View.OPEN_VALLEY && age == 55) {
            System.out.println("FILL open " + pump.condition() + " water=" + flooded(level));
            check(flooded(level) == 0 && pump.placed() == 0, "poured into an open valley");
            check(pump.condition() == FillingPumpBlockEntity.Condition.OPEN_BASIN || pump.condition() == FillingPumpBlockEntity.Condition.TOO_BIG,
                    "open valley " + pump.condition());
        }
        if (view == View.GUARDED && age == 55) {
            System.out.println("FILL guarded " + pump.condition() + " water=" + flooded(level));
            check(pump.condition() == FillingPumpBlockEntity.Condition.PROTECTED && flooded(level) == 0, "claimed land " + pump.condition() + " " + flooded(level));
        }
        if (view == View.BREACH) {
            if (age == 95) box(level, PUMP.offset(-11, 0, 0), GATE, Blocks.AIR);
            if (age == 185) {
                drawn = flooded(level);
                System.out.println("FILL breach " + pump.condition() + " water=" + flooded(level));
                check(pump.condition() == FillingPumpBlockEntity.Condition.OPEN_BASIN && drawn > 80 && drawn < BASIN, "breach " + pump.condition() + " " + drawn);
            }
            if (age == 198) check(flooded(level) == drawn, "still pouring through the breach");
        }
        if (view == View.HEIGHTS) {
            var low = (WaterIntakeBlockEntity) level.getBlockEntity(RACK);
            var high = (WaterIntakeBlockEntity) level.getBlockEntity(HIGH);
            // The lower intake finds the new one in its next measure, at most 200 ticks later.
            if (age == 0) split = 0;
            if (age > 220 && (high.reservoir() != low || low.reservoir() != low)) split++;
            if (age == 470) {
                System.out.println("HYDRO heights split=" + split + " cells=" + low.cells() + "/" + high.cells());
                check(split == 0 && high.cells() > 0, "two intakes at different heights kept two levels for " + split + " ticks");
            }
        }
        if (view == View.DEEPER) {
            var rack = (WaterIntakeBlockEntity) level.getBlockEntity(RACK);
            if (age == 0) received = 0;
            received += rack.inflow();
            if (age == 50) {
                double left = rack.stored() - received;
                System.out.printf("HYDRO deeper pumped=%.0f left=%.0f surface=%.2f%n", water, left, rack.surface());
                check(water > 50_000 && left * (rack.surface() - DEEP.getY()) < 1.3 * water * Math.max(1, rack.depth()), "cheap water kept " + left + " of " + water);
                check(left < water / 2, "cheap water kept " + left + " of " + water);
            }
        }
        if (view == View.FILLING && age % 60 == 0)
            System.out.println("FILL " + pump.condition() + " placed=" + pump.placed() + " water=" + flooded(level) + " FE=" + pump.energy());
        if (view == View.FILLING && age == 415) {
            check(flooded(level) == BASIN, "filled " + flooded(level) + " of " + BASIN);
            check(pump.placed() == BASIN && pump.condition() == FillingPumpBlockEntity.Condition.FULL, "end " + pump.condition() + " " + pump.placed());
            check(level.getBlockState(GATE).is(Blocks.STONE_BRICKS) && level.getBlockState(PUMP.offset(-3, 1, 0)).isAir(), "water left the basin");
        }
        if (view == View.FLOODED && age == 20) check(pump.condition() == FillingPumpBlockEntity.Condition.PAUSED, "redstone " + pump.condition());
        if (view == View.RESERVE) {
            var rack = (WaterIntakeBlockEntity) level.getBlockEntity(RACK);
            if (age == 5) {
                int kept = pump.energy();
                reload(level, PUMP);
                check(pump(level).energy() == kept && pump(level).placed() == BASIN, "pump save");
                level.setBlockAndUpdate(PUMP.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            if (age == 40) {
                // The line is empty from here on, so the buffer pays for everything that is raised.
                energy = pump.energy();
                made = drawn = 0;
                level.setBlockAndUpdate(PUMP.below(), Blocks.STONE_BRICKS.defaultBlockState());
            }
            if (age > 40 && age <= 120) {
                drawn += rack.raised();
                made += rack.raised() * (rack.surface() - RIVER.getY()) / HydroModel.METRE_MB_PER_FE;
            }
            if (age == 120) {
                int paid = energy - pump.energy();
                System.out.printf("FILL reserve %s raised=%.0f paid=%d returns=%.0f lake=%.3f%n", pump.condition(), drawn, paid, made, rack.fill());
                check(drawn > 1000 && paid > 1.15 * made && paid < 1.4 * made, "reserve paid " + paid + " for " + made);
                check(flooded(level) == BASIN, "the lake lost blocks");
                summary += "Filling pump: " + BASIN + " blocks poured, open valley refused.";
            }
        }
    }
    private static void print(String stage, ServerLevel level) {
        var lake = lake(level).reservoir();
        var wheel = wheel(level);
        System.out.printf("HYDRO %s %s fill=%.3f in=%.0f out=%.1f head=%.2f flow=%.1f power=%.2f sent=%d stored=%d%n", stage, wheel.condition(),
                lake.fill(), lake.inflow(), lake.outflow(), wheel.head(), wheel.flow(), wheel.power(), generator(level).sent(), generator(level).energy());
    }

    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (view == View.ITEM) {
            if (!(game.screen instanceof InventoryScreen)) game.setScreen(new InventoryScreen(game.player));
            return true;
        }
        if (!(game.screen instanceof HydroScreen)) return false;
        if (shown != view) { shown = view; clicks = 0; }
        String[] path = switch (view) {
            case DIAGNOSTICS -> new String[] { "hydro.command" };
            case PORTS -> new String[] { "connections" };
            case MANUAL -> new String[] { "hydro.command", "hydro.manual", "hydro.close", "hydro.close" };
            case PUMP_PANEL -> new String[] { "hydro.command", "hydro.pump", "monitor" };
            default -> new String[0];
        };
        if (clicks == path.length) return true;
        var button = BiofuelPanelPreview.find(game, path[clicks++]);
        var event = new net.minecraft.client.input.MouseButtonEvent(button.getX() + button.getWidth() * .5, button.getY() + button.getHeight() * .5,
                new net.minecraft.client.input.MouseButtonInfo(0, 0));
        check(game.screen.mouseClicked(event, false), "missed " + path[clicks - 1]);
        if (game.screen instanceof HydroScreen) game.screen.mouseReleased(event);
        return false;
    }
}
