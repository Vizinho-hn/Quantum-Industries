package br.com.quantumindustries.qks;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.*;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.gas.IndustrialGas;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.inspection.*;
import br.com.quantumindustries.mechanical.*;
import br.com.quantumindustries.research.WorldResearchData;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import br.com.quantumindustries.recipe.FoundationRecipe;
import br.com.quantumindustries.research.ResearchCatalog;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import br.com.quantumindustries.research.ResearchIds;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real dedicated-server blocks and ticks; supplies/research are staged, progression is not under test. */
@EventBusSubscriber(modid = "quantumindustries")
public final class QksRuntimeVerification {
    private static final String ENABLED = "quantumindustries.verifyQks", PHASE = "quantumindustries.qksPhase";
    private static final String OPERATOR = "d18294eb-aef7-4dc8-81cf-32f12cfc3412";
    private static final Path ROOT = Path.of("..");
    private static final double EPS = 1e-6, MAX_STEP = 1.0;
    private static final int SETTLE = 80, REVERSE_AT = 100, EARLIEST_REMOVAL = 200;
    private static final int CHARGE_DEADLINE = 650, SAVE_DELAY = 180, MAX_TICKS = CHARGE_DEADLINE + SAVE_DELAY;
    private static final int[] SIZES = {1, 32, 128, 256};
    private static final List<Feed> FEEDS = new ArrayList<>();
    private static final List<BlockPos> FLOWS = new ArrayList<>(), LOADS = new ArrayList<>();
    private static final List<BlockPos> GEARS = new ArrayList<>(), BELTS = new ArrayList<>();
    private static final BlockPos REVERSE = pos(0, 32), BARE = pos(0, 48), FLY = pos(0, 64);
    private static final BlockPos COAST = pos(0, 80), DYNAMO_WHEEL = pos(0, 96), DYNAMO = DYNAMO_WHEEL.east(2);
    private static final BlockPos VERTICAL_GEARBOX = pos(80, 128);
    private static final BlockPos GEARBOX = pos(96, 128), CONVEYOR = pos(112, 128);
    private static final BlockPos[] WINCHES = {pos(208, 24), pos(208, 40), pos(208, 56), pos(208, 72)};
    private static final double[] WINCH_CHARGE = new double[3];
    private static final boolean[] WINCH_DROVE = new boolean[3];
    private static final double[] WINCH_WOUND = new double[3];
    private static double stoppedBeltFraction;
    private static final BlockPos MOTOR=pos(160,80), CONVERSION_GENERATOR=MOTOR.east(2),
            HYDRO_GENERATOR=pos(160,96), BOILER=pos(176,96), STEAM_ENGINE=BOILER.north(),
            THERMAL=pos(192,96);
    private static int motorInput, stoppedGeneratorEnergy, stoppedThermalEnergy;
    private static final BlockPos FURNACE = pos(208,96);
    private static long previousFurnaceHeat;
    private static int previousFurnaceFe;
    private static boolean furnaceUsedResidualHeat;
    private static final BlockPos MULTI = pos(144,144);
    private static final BlockPos[] MULTI_MOTORS = {MULTI.west(), MULTI.east()};
    private static final BlockPos[] MULTI_GENERATORS = {MULTI.north(2), MULTI.south()};
    private static int multiInput, multiProducedPeak;
    private static boolean flywheelMovedAfterInputCut;
    private static final BlockPos SPLIT = pos(0, 112), JAM = pos(0, 128);
    private static ServerLevel level;
    private static FakePlayer player;
    private static boolean awaitingChunks, active, reading, reversed, crossedZero;
    private static int ticks, checks, chunkWaitTicks, removalTick, coastProgress, coastOutput, coastEnergy;
    private static double firstSpeed, bareStartup, flyStartup, previousReverse, coastSpeed, savedReadAngle;
    private static final Properties SAVED = new Properties();
    private record Feed(BlockPos wheel, Direction facing, int mode) {}
    private static BlockPos pos(int x, int z) { return new BlockPos(x + 8, 100, z + 8); }
    private static void check(boolean ok, String label) {
        checks++;
        if (!ok) throw new AssertionError("tick=" + ticks + ": " + label);
    }
    private static void near(double actual, double expected, String label) {
        check(Double.isFinite(actual) && Math.abs(actual - expected) <= EPS, label + ": " + actual + " != " + expected);
    }
    @SubscribeEvent public static void start(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean(ENABLED)) return;
        level = event.getServer().overworld();
        try {
            String phase = System.getProperty(PHASE);
            check("write".equals(phase) || "read".equals(phase), "explicit write/read phase required");
            reading = "read".equals(phase);
            for (int z = 0; z <= 10; z++) for (int x = 0; x <= 17; x++) level.setChunkForced(x, z, true);
            if (reading) {
                readSaved();
                active = true;
            } else {
                awaitingChunks = true;
            }
        } catch (Throwable error) { finish(error); }
    }
    private static void verifyMining() {
        var wooden = new ItemStack(Items.WOODEN_PICKAXE);
        var stone = new ItemStack(Items.STONE_PICKAXE);
        var iron = new ItemStack(Items.IRON_PICKAXE);
        var diamond = new ItemStack(Items.DIAMOND_PICKAXE);
        var silk = diamond.copy();
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        for (var registered : ModBlocks.BLOCKS.getEntries()) {
            var state = registered.get().defaultBlockState();
            check(state.is(BlockTags.MINEABLE_WITH_PICKAXE) != state.is(BlockTags.MINEABLE_WITH_AXE),
                    registered.getId() + " has exactly one mining tool");
            if (!state.requiresCorrectToolForDrops()) continue;

            var tool = diamond;
            if (!state.is(BlockTags.NEEDS_DIAMOND_TOOL)) {
                tool = state.is(BlockTags.NEEDS_IRON_TOOL) ? iron
                        : state.is(BlockTags.NEEDS_STONE_TOOL) ? stone : wooden;
            }
            check(tool.isCorrectToolForDrops(state) && tool.getDestroySpeed(state) > 1.0F,
                    registered.getId() + " accepts its minimum pickaxe tier");
            check(!ItemStack.EMPTY.isCorrectToolForDrops(state),
                    registered.getId() + " rejects mining by hand");
            check(!Block.getDrops(state, level, REVERSE, null, null, tool).isEmpty(),
                    registered.getId() + " has loot with its minimum pickaxe tier");
            if (state.getBlock() instanceof br.com.quantumindustries.block.QuantumOreBlock) {
                var drops = Block.getDrops(state, level, REVERSE, null, null, silk);
                check(drops.size() == 1 && drops.getFirst().is(state.getBlock().asItem()),
                        registered.getId() + " drops its own block with Silk Touch");
            }
        }
    }
    private static void put(BlockPos pos, BlockState state) { level.setBlock(pos, state, Block.UPDATE_CLIENTS); }
    private static void axial(BlockPos pos, Block block) {
        put(pos, block.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
    }
    private static void wheel(BlockPos pos, Block block, Direction facing) {
        put(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
    }
    private static void feed(BlockPos pos, Direction facing, int mode) { FEEDS.add(new Feed(pos, facing, mode)); }
    private static void changeFeed(BlockPos pos, int mode) {
        FEEDS.removeIf(f -> f.wheel().equals(pos));
        feed(pos, Direction.EAST, mode);
        refreshWater();
        MechanicalNetwork.invalidate(level);
    }
    /** Four isolated rim contacts: left/right falling, top/bottom horizontal graded channels. */
    private static void water(Feed feed) {
        var p = feed.wheel();
        Direction tangent = feed.facing().getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        // Clear the four contacts first, so reversal/removal cannot leave another source behind.
        for (Direction side : List.of(Direction.UP, Direction.DOWN, tangent, tangent.getOpposite())) {
            var cell = p.relative(side);
            put(cell, Blocks.STONE.defaultBlockState());
            for (int distance = 1; distance <= 2; distance++) {
                var sideCell = cell.relative(tangent, distance);
                if (!sideCell.equals(p)) put(sideCell, Blocks.STONE.defaultBlockState());
                sideCell = cell.relative(tangent, -distance);
                if (!sideCell.equals(p)) put(sideCell, Blocks.STONE.defaultBlockState());
            }
        }
        if (feed.mode() == 0) return;
        if (Math.abs(feed.mode()) == 1) {
            // Lateral falling water gives exactly r x F = +/-1 about X (opposite about Z).
            var contact = p.relative(feed.mode() > 0 ? tangent : tangent.getOpposite());
            // A real source above sustains the falling cell through scheduled fluid ticks.
            // It lies diagonally from the wheel, outside the four sampled contacts.
            put(contact.above(), Blocks.WATER.defaultBlockState());
            put(contact, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
            return;
        }
        boolean top = Math.abs(feed.mode()) == 2;
        var cell = top ? p.above() : p.below();
        int direction = feed.mode() > 0 ? 1 : -1;
        // Non-falling flow remains horizontal: source -> graded cell -> lower level.
        if (!cell.below().equals(p)) put(cell.below(), Blocks.STONE.defaultBlockState());
        put(cell.relative(tangent, -direction), Blocks.WATER.defaultBlockState());
        put(cell, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));
        put(cell.relative(tangent, direction), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 2));
    }
    private static void refreshWater() { for (var feed : FEEDS) water(feed); }
    @SubscribeEvent public static void beforeTick(ServerTickEvent.Pre event) throws Exception {
        if (!active) return;
        try { refreshWater(); MechanicalNetwork.invalidate(level); }
        catch (Throwable error) { finish(error); }
    }
    private static void verifyAuditRegressions() {
        var pos = pos(240, 112);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        var brass = ModItems.BRASS_WEIGHTS.get();
        player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        put(pos, ModBlocks.GRAVITY_WINCH.get().defaultBlockState());
        var winch = (GravityWinchBlockEntity) level.getBlockEntity(pos);
        var weight = new ItemStack(brass);
        winch.installMass(GravityWinchBlockEntity.MassTier.LEAD, player, weight);
        check(!winch.hasRope() && weight.getCount() == 1, "bare winch cannot attach a weight");
        var rope = new ItemStack(Items.LEAD, 2);
        winch.installRope(player, rope);
        winch.installRope(player, rope);
        check(winch.hasRope() && rope.getCount() == 1, "winch consumes exactly one lead");
        near(winch.woundRopeFraction(1), 1, "rope starts wound without a load");
        winch.installMass(GravityWinchBlockEntity.MassTier.LEAD, player, weight);
        check(weight.isEmpty(), "survival winch charges the real brass weight");
        var saved = winch.saveWithoutMetadata(level.registryAccess());
        var reloaded = new GravityWinchBlockEntity(pos, winch.getBlockState());
        reloaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        check(reloaded.hasRope(), "reloaded winch retains its rope");
        reloaded.removeMass(player);
        reloaded.removeRope(player);
        check(player.getInventory().countItem(Items.LEAD) == 1, "removed rope returns exactly one lead");
        check(player.getInventory().countItem(brass) == 1
                && player.getInventory().countItem(ModItems.LEAD_SHEET.get()) == 0,
                "reloaded winch refunds brass without transmutation");
        player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
        var creativeWeight = new ItemStack(brass);
        winch.installMass(GravityWinchBlockEntity.MassTier.LEAD, player, creativeWeight);
        winch.installMass(GravityWinchBlockEntity.MassTier.LEAD, player, new ItemStack(ModItems.LEAD_SHEET.get()));
        int paidBrass = player.getInventory().countItem(brass);
        player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        winch.removeMass(player);
        check(creativeWeight.getCount() == 1 && player.getInventory().countItem(brass) == paidBrass
                && player.getInventory().countItem(ModItems.LEAD_SHEET.get()) == 0,
                "survival cannot claim a free creative counterweight");
        winch.installMass(GravityWinchBlockEntity.MassTier.LEAD, player, new ItemStack(brass));
        level.destroyBlock(pos, true);
        check(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                entity -> entity.getItem().is(brass)).size() == 1, "breaking winch drops the paid counterweight");

        put(pos, ModBlocks.ELECTRIC_SAWMILL.get().defaultBlockState());
        var saw = (ElectricSawmillBlockEntity) level.getBlockEntity(pos);
        var items = level.getCapability(Capabilities.Item.BLOCK, pos, Direction.UP);
        var energy = level.getCapability(Capabilities.Energy.BLOCK, pos, Direction.UP);
        check(items != null && energy != null, "sawmill exposes NeoForge item and energy capabilities");
        var log = ItemResource.of(new ItemStack(Items.SPRUCE_LOG));
        try (var tx = Transaction.openRoot()) {
            check(items.insert(log, 1, tx) == 1, "capability accepts logs before player interaction");
        }
        check(saw.bind(player), "authorized operator binds capability sawmill");
        try (var tx = Transaction.openRoot()) {
            check(items.insert(log, 1, tx) == 1, "authorized capability accepts spruce logs");
            check(energy.insert(64, tx) == 64 && energy.insert(1, tx) == 0,
                    "external energy shares the sawmill rate ceiling");
        }
        check(saw.energy() == 0 && saw.inventory().getItem(0).isEmpty(), "aborted transfer rolls back FE and items");
        try (var tx = Transaction.openRoot()) {
            check(items.insert(log, 1, tx) == 1 && energy.insert(64, tx) == 64,
                    "rollback restores the full transfer budget");
            tx.commit();
        }
        check(saw.energy() == 64 && saw.inventory().getItem(0).is(Items.SPRUCE_LOG)
                && saw.receiveEnergy(1) == 0, "committed transfer reaches real slots and shares the internal budget");
        try (var tx = Transaction.openRoot()) {
            check(items.extract(log, 1, tx) == 0, "capability never extracts unprocessed inputs");
        }

        var recipeManager = level.getServer().getRecipeManager();
        var key = ResourceKey.create(Registries.RECIPE, ResearchIds.of("small_cogwheel"));
        var cogwheel = (CraftingRecipe) recipeManager.byKey(key).orElseThrow().value();
        var plank = new ItemStack(Items.BIRCH_PLANKS);
        var iron = new ItemStack(Items.IRON_INGOT);
        var empty = ItemStack.EMPTY;
        var grid = CraftingInput.of(3, 3, List.of(empty, plank, empty,
                iron, new ItemStack(ModItems.MECHANICAL_SHAFT_BLOCK.get()), iron, empty, plank, empty));
        var guest = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "QksGuest"));
        check(cogwheel.matches(grid, level),
                "cogwheel can be crafted without player context");
        check(!WorldResearchData.get(level).knows(guest, "mechanical_transmission"),
                "crafting does not grant guest research");
        verifyBottleCraft(pos.east(), guest, "galvanic_storage", ModItems.SULFURIC_ACID.get(), 1);
        verifyBottleCraft(pos.east(), guest, "galvanic_storage", ModItems.LEAD_ACID_ACCUMULATOR.get(), 1);
        verifyBottleCraft(pos.east(), guest, "chemical_leaching", ModItems.PHOSPHATE_FERTILIZER.get(), 4);
    }

    private static void verifyBottleCraft(BlockPos pos, FakePlayer guest, String study,
            net.minecraft.world.item.Item result, int expectedBottles) {
        var preview = FoundationRecipe.previews(ResearchCatalog.indexOf(study)).stream()
                .filter(candidate -> candidate.output().is(result)).findFirst().orElseThrow();
        put(pos, Blocks.CRAFTING_TABLE.defaultBlockState());
        guest.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 1.5);
        var guestMenu = bottleCraftingMenu(pos, guest, preview);
        check(guestMenu.getResultSlot().getItem().is(result), "guest can craft " + result);
        guestMenu.removed(guest);
        guest.containerMenu = guest.inventoryMenu;

        int bottlesBefore = player.getInventory().countItem(Items.GLASS_BOTTLE);
        var menu = bottleCraftingMenu(pos, player, preview);
        check(menu.getResultSlot().getItem().is(result), "researched player can craft " + result);
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        check(menu.getCarried().is(result), "player takes real crafting result " + result);
        int returned = player.getInventory().countItem(Items.GLASS_BOTTLE) - bottlesBefore;
        for (var slot : menu.getInputGridSlots()) {
            if (slot.getItem().is(Items.GLASS_BOTTLE)) returned += slot.getItem().getCount();
            else check(slot.getItem().isEmpty(), "all ingredients consumed for " + result);
        }
        check(returned == expectedBottles, result + " returns " + expectedBottles + " empty bottles, got " + returned);
        menu.removed(player);
        player.containerMenu = player.inventoryMenu;
        put(pos, Blocks.AIR.defaultBlockState());
    }

    private static CraftingMenu bottleCraftingMenu(BlockPos pos, FakePlayer crafter, FoundationRecipe.Preview preview) {
        var menu = new CraftingMenu(1, crafter.getInventory(), ContainerLevelAccess.create(level, pos));
        crafter.containerMenu = menu;
        var slots = menu.getInputGridSlots();
        for (int i = 0; i < preview.ingredients().size(); i++) {
            slots.get(i / preview.width() * 3 + i % preview.width()).set(preview.ingredients().get(i).copy());
        }
        menu.slotsChanged(slots.getFirst().container);
        return menu;
    }

    private static void stageSaw(BlockPos pos) {
        put(pos, ModBlocks.MECHANICAL_SAWMILL.get().defaultBlockState());
        var saw = saw(pos);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        for (int i = 0; i < 16; i++)
            check(saw.insert(player, new ItemStack(Items.OAK_LOG)), "authorized sawmill accepts staged log " + i);
        check(saw.requestedLoad() == 6, "staged sawmill is an authorized real load");
    }
    private static void stageDynamo(BlockPos pos) {
        put(pos, ModBlocks.MANUAL_DYNAMO.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var dynamo = dynamo(pos);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        check(dynamo.configureMechanicalDrive(player), "authorized dynamo accepts mechanical drive");
        check(dynamo.requestedLoad() == ManualDynamoBlockEntity.MECHANICAL_LOAD, "authorized dynamo load");
    }
    private static GravityWinchBlockEntity winch(int index) {
        return (GravityWinchBlockEntity) level.getBlockEntity(WINCHES[index]);
    }

    private static void buildWinches() {
        var tiers = GravityWinchBlockEntity.MassTier.values();
        var weights = new ItemStack[]{ItemStack.EMPTY, new ItemStack(Items.STONE),
                new ItemStack(Items.IRON_BLOCK), new ItemStack(ModItems.LEAD_SHEET.get())};
        for (int i = 0; i < WINCHES.length; i++) {
            var pos = WINCHES[i];
            axial(pos, ModBlocks.GRAVITY_WINCH.get());
            axial(pos.west(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
            axial(pos.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
            wheel(pos.west(2), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST);
            feed(pos.west(2), Direction.EAST, 1);
            if (i > 0) {
                winch(i).installRope(player, new ItemStack(Items.LEAD));
                winch(i).installMass(tiers[i], player, weights[i]);
                check(weights[i].isEmpty(), "winch consumes one installed " + tiers[i]);
                near(winch(i).woundRopeFraction(1), 0, "rope fully pays out in an open 32-block shaft");
            }
            check(winch(i).massTier() == tiers[i], "winch accepts " + tiers[i]);
            check(winch(i).mechanicalNeighbors(level, pos).containsAll(List.of(pos.east(), pos.west()))
                    && !winch(i).connectsMechanical(Direction.NORTH)
                    && !winch(i).connectsMechanical(Direction.UP), "winch connects only to its axle");
        }
    }

    private static void verifyWinches() {
        if (ticks == 60) {
            near(winch(0).potentialEnergyJoules(), 0, "empty winch cannot charge");
            check(winch(0).sourceCapacity() == 0 && winch(0).requestedLoad() == 0, "empty winch has no work");
            check(winch(1).potentialEnergyJoules() > 0 && winch(2).potentialEnergyJoules() > 0,
                    "sufficient torque charges stone and iron");
            check(winch(1).woundRopeFraction(1) > 0 && winch(2).woundRopeFraction(1) > 0,
                    "raising weights winds rope back onto the reel");
            near(winch(3).potentialEnergyJoules(), 0, "single wheel cannot lift lead");
            var additional = WINCHES[3].east(2);
            wheel(additional, ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST);
            feed(additional, Direction.EAST, 1);
            refreshWater();
        }
        if (ticks == 120) {
            check(winch(3).potentialEnergyJoules() > 0, "second wheel lifts lead");
            for (int i = 1; i < WINCHES.length; i++) {
                var pos = WINCHES[i];
                WINCH_CHARGE[i - 1] = winch(i).potentialEnergyJoules();
                WINCH_WOUND[i - 1] = winch(i).woundRopeFraction(1);
                winch(i).cycleMode();
                check(winch(i).effectiveMode() == GravityWinchBlockEntity.Mode.LOCKED
                        && !winch(i).connectsMechanical(Direction.EAST), "lock disengages the output");
                put(pos.west(2), Blocks.AIR.defaultBlockState());
                put(pos.west(), Blocks.AIR.defaultBlockState());
                put(pos.east(), Blocks.AIR.defaultBlockState());
            }
            put(WINCHES[3].east(2), Blocks.AIR.defaultBlockState());
        }
        if (ticks == 150) {
            for (int i = 1; i < WINCHES.length; i++) {
                near(winch(i).potentialEnergyJoules(), WINCH_CHARGE[i - 1], "lock holds stored work");
                var pos = WINCHES[i];
                axial(pos.west(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
                axial(pos.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
                winch(i).cycleMode();
            }
        }
        if (ticks > 150 && ticks <= 200) {
            for (int i = 1; i < WINCHES.length; i++) {
                var shaft = snap(WINCHES[i].east());
                double spent = (WINCH_CHARGE[i - 1] - winch(i).potentialEnergyJoules())
                        * 2.4 / GravityWinchBlockEntity.GRAVITY;
                double kinetic = .5 * shaft.equivalentInertia() * Math.pow(
                        shaft.angularVelocity() / shaft.gearRatio(), 2);
                check(kinetic <= spent + EPS, "winch shaft kinetic energy fits the debited work: " + kinetic + " > " + spent);
                WINCH_DROVE[i - 1] |= shaft.angularVelocity() < -EPS;
            }
        }
        if (ticks == 200) {
            for (int i = 1; i < WINCHES.length; i++) {
                check(winch(i).woundRopeFraction(1) < WINCH_WOUND[i - 1], "lowering a weight unwinds the reel");
                check(WINCH_DROVE[i - 1], "released " + winch(i).massTier() + " drives the shaft in reverse");
                check(winch(i).potentialEnergyJoules() < WINCH_CHARGE[i - 1]
                        && winch(i).potentialEnergyJoules() >= 0, "release debits the weight");
            }
        }
    }

    private static void build() {
        player = new FakePlayer(level, new GameProfile(UUID.fromString(OPERATOR), "QksVerifier"));
        WorldResearchData.get(level).unlockAll(player);
        verifyAuditRegressions();
        buildWinches();
        for (Direction facing : List.of(Direction.EAST, Direction.NORTH)) {
            for (int mode : new int[]{-1, 1, 2, -3}) {
                var p = pos(32 + FLOWS.size() * 10, 0);
                wheel(p, ModBlocks.PRIMITIVE_WATER_WHEEL.get(), facing); feed(p, facing, mode); FLOWS.add(p);
            }
        }
        for (var p : List.of(REVERSE, BARE, FLY, COAST, DYNAMO_WHEEL, SPLIT)) {
            wheel(p, ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST); feed(p, Direction.EAST, 1);
        }
        axial(BARE.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
        axial(FLY.east(), ModBlocks.IRON_FLYWHEEL.get());
        axial(COAST.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get()); stageSaw(COAST.east(2));
        axial(DYNAMO_WHEEL.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get()); stageDynamo(DYNAMO);
        for (int count : new int[]{1, 3, 4}) {
            var p = pos(32, 16 + count * 16); LOADS.add(p);
            wheel(p, ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST); feed(p, Direction.EAST, 1);
            for (int i = 1; i <= count; i++) stageSaw(p.east(i));
        }
        for (boolean largeFirst : new boolean[]{false, true}) {
            var p = pos(64, largeFirst ? 112 : 96); GEARS.add(p);
            wheel(p.west(), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST);
            feed(p.west(), Direction.EAST, 1);
            axial(p, largeFirst ? ModBlocks.LARGE_COGWHEEL.get() : ModBlocks.SMALL_COGWHEEL.get());
            axial(p.south(), largeFirst ? ModBlocks.SMALL_COGWHEEL.get() : ModBlocks.LARGE_COGWHEEL.get());
        }
        for (boolean crossed : new boolean[]{false, true}) {
            var p = pos(96, crossed ? 64 : 48); BELTS.add(p);
            wheel(p.west(), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST); feed(p.west(), Direction.EAST, 1);
            belt(p, p.south(4), crossed);
        }
        // Three gears have two meshes. A crossed return belt supplies the contradictory odd inversion.
        wheel(JAM.west(), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST); feed(JAM.west(), Direction.EAST, 1);
        for (int z = 0; z < 3; z++) axial(JAM.south(z), ModBlocks.SMALL_COGWHEEL.get());
        belt(JAM.east(), JAM.east().south(2), true);
        axial(SPLIT.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
        axial(SPLIT.east(2), ModBlocks.IRON_FLYWHEEL.get());
        // Equal opposite sources preserve installed capacity while their signed drive sums to zero.
        var opposed = pos(32, 112);
        wheel(opposed, ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST); feed(opposed, Direction.EAST, 1);
        axial(opposed.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
        wheel(opposed.east(2), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST); feed(opposed.east(2), Direction.EAST, -1);
        var dry = pos(32, 128); wheel(dry, ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST); feed(dry, Direction.EAST, 0);
        wheel(GEARBOX.west(), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST);
        feed(GEARBOX.west(), Direction.EAST, 1);
        put(GEARBOX, ModBlocks.COMPACT_GEARBOX.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        axial(GEARBOX.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
        put(GEARBOX.north(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        put(GEARBOX.above(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        wheel(VERTICAL_GEARBOX.west(), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST);
        feed(VERTICAL_GEARBOX.west(), Direction.EAST, -1);
        var gearboxState = ModBlocks.COMPACT_GEARBOX.get().defaultBlockState();
        put(VERTICAL_GEARBOX, gearboxState.setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        put(VERTICAL_GEARBOX.above(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        put(VERTICAL_GEARBOX.above(2), gearboxState.setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        put(VERTICAL_GEARBOX.above(2).north(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        wheel(CONVEYOR.west(), ModBlocks.PRIMITIVE_WATER_WHEEL.get(), Direction.EAST);
        feed(CONVEYOR.west(), Direction.EAST, 1);
        for (var p : List.of(CONVEYOR, CONVEYOR.north())) {
            wheel(p, ModBlocks.MECHANICAL_CONVEYOR.get(), Direction.NORTH);
            player.setPos(p.getX() + .5, p.getY(), p.getZ() + .5);
            check(conveyor(p).bind(player), "authorized conveyor operator");
        }
        put(CONVEYOR.south(), Blocks.CHEST.defaultBlockState());
        put(CONVEYOR.north(2), Blocks.CHEST.defaultBlockState());
        chest(CONVEYOR.south()).setItem(0, new ItemStack(Items.OAK_LOG, 3));
        buildConversion();
        refreshWater();
        verifyRims();
        MechanicalNetwork.invalidate(level);
    }
    private static RotaryConversionBlockEntity conversion(BlockPos pos) {
        return (RotaryConversionBlockEntity)level.getBlockEntity(pos);
    }
    private static void bindConversion(BlockPos pos) {
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        check(conversion(pos).bind(player),"authorized rotary conversion "+pos);
    }
    private static void buildConversion() {
        put(FURNACE, ModBlocks.ELECTRIC_FURNACE.get().defaultBlockState());
        var furnace = furnace();
        furnace.thermalBody().addHeat(4800);
        check(furnace.insert(new ItemStack(Items.RAW_IRON)), "furnace accepts smeltable input");
        check(furnace.receiveEnergy(32) == 32, "furnace accepts initial FE");
        previousFurnaceHeat = furnace.thermalBody().thermalEnergyTu();
        previousFurnaceFe = furnace.energy();
        wheel(MOTOR,ModBlocks.ELECTRIC_MOTOR.get(),Direction.NORTH);
        axial(MOTOR.east(),ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
        wheel(CONVERSION_GENERATOR,ModBlocks.ELECTROMAGNETIC_GENERATOR.get(),Direction.SOUTH);
        bindConversion(MOTOR);bindConversion(CONVERSION_GENERATOR);
        check(conversion(MOTOR).sourceCapacity()==0,"unpaid motor adds no torque");
        check(conversion(CONVERSION_GENERATOR).receiveEnergy(100)==24,"alternator accepts only its initial 24 FE excitation");
        wheel(HYDRO_GENERATOR,ModBlocks.ELECTROMAGNETIC_GENERATOR.get(),Direction.NORTH);
        wheel(HYDRO_GENERATOR.east(),ModBlocks.PRIMITIVE_WATER_WHEEL.get(),Direction.EAST);
        feed(HYDRO_GENERATOR.east(),Direction.EAST,1);
        bindConversion(HYDRO_GENERATOR);
        check(conversion(HYDRO_GENERATOR).receiveEnergy(100)==24,"hydraulic alternator receives excitation");
        wheel(BOILER,ModBlocks.STEAM_BOILER.get(),Direction.NORTH);
        wheel(STEAM_ENGINE,ModBlocks.STEAM_ENGINE.get(),Direction.NORTH);
        bindConversion(STEAM_ENGINE);
        var boiler=(SteamBoilerBlockEntity)level.getBlockEntity(BOILER);
        player.setPos(BOILER.getX()+.5,BOILER.getY(),BOILER.getZ()+.5);
        check(boiler.bind(player),"authorized boiler");
        var coal=new ItemStack(Items.COAL);
        check(boiler.addFuel(coal)&&coal.isEmpty(),"boiler reserves one actual fuel");
        try(var tx=net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()){
            check(boiler.tank().insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(
                net.minecraft.world.level.material.Fluids.WATER),1000,tx)==1000,"boiler receives one bucket");
            tx.commit();
        }
        check(boiler.takeSteam(10,Direction.NORTH)==0,"empty steam cannot be extracted");
        buildBoilerAutomation();
        buildSteamTransport();
        wheel(THERMAL,ModBlocks.THERMOELECTRIC_GENERATOR.get(),Direction.NORTH);
        put(THERMAL.west(),Blocks.MAGMA_BLOCK.defaultBlockState());
        put(THERMAL.east(),Blocks.PACKED_ICE.defaultBlockState());
        player.setPos(THERMAL.getX()+.5,THERMAL.getY(),THERMAL.getZ()+.5);
        check(((ThermoelectricGeneratorBlockEntity)level.getBlockEntity(THERMAL)).bind(player),"authorized thermoelectric generator");
        verifyThermalOrientations();
        buildMultiConversion();
    }
    private static void buildMultiConversion() {
        put(MULTI, ModBlocks.COMPACT_GEARBOX.get().defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        wheel(MULTI_MOTORS[0],ModBlocks.ELECTRIC_MOTOR.get(),Direction.NORTH);
        wheel(MULTI_MOTORS[1],ModBlocks.ELECTRIC_MOTOR.get(),Direction.SOUTH);
        put(MULTI.north(),ModBlocks.IRON_FLYWHEEL.get().defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.Z));
        wheel(MULTI_GENERATORS[0],ModBlocks.ELECTROMAGNETIC_GENERATOR.get(),Direction.EAST);
        wheel(MULTI_GENERATORS[1],ModBlocks.ELECTROMAGNETIC_GENERATOR.get(),Direction.WEST);
        for(var pos:MULTI_MOTORS) bindConversion(pos);
        for(var pos:MULTI_GENERATORS) {
            bindConversion(pos);
            multiInput += conversion(pos).receiveEnergy(24);
        }
    }
    private static void verifyMultiConversion() {
        if(ticks<=60) for(var pos:MULTI_MOTORS) multiInput+=conversion(pos).receiveEnergy(32);
        int stored=0, generated=0;
        long generationRemainder = 0;
        for(var pos:MULTI_MOTORS) stored+=conversion(pos).energy();
        for(var pos:MULTI_GENERATORS) {
            var generator=conversion(pos);
            generated+=generator.energy();
            stored+=generator.energy()+generator.excitation();
            generationRemainder += generator.saveWithoutMetadata(level.registryAccess())
                    .getIntOr("generation_remainder", 0);
            check(KineticNetworkManager.claimLoadWork(level,pos)==0,"generator cannot claim solver work twice");
        }
        int scale = br.com.quantumindustries.energy.GeneratorModel.SCALE;
        check((long) stored * scale + generationRemainder <= (long) multiInput * scale,
                "motor-generator reserves and fractional production stay below injected FE");
        flywheelMovedAfterInputCut |= ticks > 60 && Math.abs(speed(MULTI.north())) > 0.01;
        multiProducedPeak=Math.max(multiProducedPeak,generated);
        if(ticks==160) {
            check(multiProducedPeak>0,"multi-source fixture actually generates, not a vacuous zero-output test");
            check(flywheelMovedAfterInputCut, "flywheel rotates after external FE injection ends");
        }
    }
    private static void verifyThermalOrientations() {
        // Isolated, freshly placed modules test both the actual block-state scan
        // and FE production without waiting for unrelated kinetic fixtures.
        BlockPos pos=THERMAL.south(4);
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        for(Direction face:Direction.values()){
            for(Direction side:Direction.values()) put(pos.relative(side),Blocks.AIR.defaultBlockState());
            put(pos,Blocks.AIR.defaultBlockState());
            wheel(pos,ModBlocks.THERMOELECTRIC_GENERATOR.get(),Direction.NORTH);
            var be=(ThermoelectricGeneratorBlockEntity)level.getBlockEntity(pos);
            check(be.bind(player),"thermal operator authorized");
            put(pos.relative(face),Blocks.PACKED_ICE.defaultBlockState());
            put(pos.relative(face.getOpposite()),Blocks.MAGMA_BLOCK.defaultBlockState());
            for(int i=0;i<4;i++)be.tick();
            check(be.energy()>0&&be.energy()<=4*br.com.quantumindustries.energy.ThermoelectricModel.MAX_FE,
                    "thermal production on "+face);
            put(pos.relative(face.getOpposite()),Blocks.AIR.defaultBlockState());
            int before=be.energy();
            for(int i=0;i<4;i++)be.tick();
            check(be.energy()==before,"no heat means no generation");
        }
        for(Direction side:Direction.values()) put(pos.relative(side),Blocks.AIR.defaultBlockState());
        put(pos,Blocks.AIR.defaultBlockState());
        wheel(pos,ModBlocks.THERMOELECTRIC_GENERATOR.get(),Direction.NORTH);
        var be=(ThermoelectricGeneratorBlockEntity)level.getBlockEntity(pos);
        check(be.bind(player),"thermal diagnostics operator authorized");
        put(pos.west(),Blocks.MAGMA_BLOCK.defaultBlockState());
        put(pos.above(),Blocks.PACKED_ICE.defaultBlockState());
        for(int i=0;i<4;i++)be.tick();
        check(be.energy()==0,"perpendicular sources do not generate");
        put(pos.east(),Blocks.PACKED_ICE.defaultBlockState());
        put(pos.below(),Blocks.MAGMA_BLOCK.defaultBlockState());
        for(int i=0;i<4;i++)be.tick();
        check(be.energy()>0&&be.energy()<=4*br.com.quantumindustries.energy.ThermoelectricModel.MAX_FE,
                "multiple opposing pairs cannot exceed model cap");
        for(Direction side:Direction.values()) put(pos.relative(side),Blocks.AIR.defaultBlockState());
        put(pos,Blocks.AIR.defaultBlockState());
    }
    private static final BlockPos AUTO_BOILER=BOILER.south(5);
    private static void buildBoilerAutomation(){
        wheel(AUTO_BOILER,ModBlocks.STEAM_BOILER.get(),Direction.NORTH);
        var boiler=(SteamBoilerBlockEntity)level.getBlockEntity(AUTO_BOILER);
        player.setPos(AUTO_BOILER.getX()+.5,AUTO_BOILER.getY(),AUTO_BOILER.getZ()+.5);
        check(boiler.bind(player),"automated boiler authorized");
        var invalid=new ItemStack(Items.DIRT,3);
        check(!br.com.quantumindustries.logistics.ItemRouting.insert(level,AUTO_BOILER,invalid,Direction.WEST)&&invalid.getCount()==3,"invalid fuel preserved");
        var blocked=new ItemStack(Items.COAL);
        check(!br.com.quantumindustries.logistics.ItemRouting.insert(level,AUTO_BOILER,blocked,Direction.NORTH)&&blocked.getCount()==1,"steam outlet refuses coal");
        var fuel=new ItemStack(Items.CHARCOAL,64);
        check(br.com.quantumindustries.logistics.ItemRouting.insert(level,AUTO_BOILER,fuel,Direction.WEST)&&fuel.isEmpty()&&boiler.fuelCount()==64,"fuel insertion is conserved");
        check(!boiler.canInsertFuel(blocked,Direction.WEST),"full fuel slot refuses items");
        BlockPos tubePos=AUTO_BOILER.west();
        put(tubePos,ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
        put(tubePos.west(),Blocks.CHEST.defaultBlockState());
        var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(tubePos.west());
        chest.setItem(0,new ItemStack(Items.DIRT,3));
        chest.setItem(1,new ItemStack(Items.CHARCOAL,8));
        var tube=(PneumaticTubeBlockEntity)level.getBlockEntity(tubePos);
        tube.connectionModes().set(Direction.WEST,br.com.quantumindustries.logistics.ConnectionMode.PULL);
        tube.connectionModes().set(Direction.EAST,br.com.quantumindustries.logistics.ConnectionMode.PUSH);
        tube.connectionChanged();
        BlockPos waterPipe=AUTO_BOILER.east();
        put(waterPipe,ModBlocks.GLASS_PIPE.get().defaultBlockState());
        var pipe=(FluidPipeBlockEntity)level.getBlockEntity(waterPipe);
        pipe.connectionModes().set(Direction.WEST,br.com.quantumindustries.logistics.ConnectionMode.PUSH);
        try(var tx=net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()){
            check(pipe.tank().insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER),250,tx)==250,"fill pipe");
            tx.commit();
        }
        pipe.connectionChanged();
        check(br.com.quantumindustries.fluid.FluidTransfer.handler(level,AUTO_BOILER,Direction.NORTH)==null,"steam outlet not a water port");
        var inlet=br.com.quantumindustries.fluid.FluidTransfer.handler(level,AUTO_BOILER,Direction.EAST);
        try(var tx=net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()){
            check(inlet.insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA),50,tx)==0,"water port rejects lava");
        }
    }
    private static final BlockPos STEAM_MAIN = AUTO_BOILER.north(), GAS_JUNCTION = STEAM_MAIN.above();
    private static final BlockPos GAS_ENGINE_NORTH = GAS_JUNCTION.north(), GAS_ENGINE_EAST = GAS_JUNCTION.east();
    private static final BlockPos GAS_SOLO_BOILER = AUTO_BOILER.south(8);
    private static final BlockPos GAS_SOLO_PIPE = GAS_SOLO_BOILER.north();
    private static final BlockPos GAS_DRIVER = GAS_ENGINE_EAST.south(2);
    private static final BlockPos GAS_ALTERNATOR = GAS_DRIVER.east().south();
    private static final BlockPos GAS_BATTERY = GAS_ALTERNATOR.south(2);
    private static final BlockPos GAS_PUMP = AUTO_BOILER.east(3);
    private static int paidNorth, paidEast, paidBeforeRefill;

    private static GasTransporterBlockEntity gasPipe(BlockPos pos) {
        return (GasTransporterBlockEntity) level.getBlockEntity(pos);
    }

    private static void buildSteamTransport() {
        put(STEAM_MAIN, ModBlocks.GAS_TRANSPORTER.get().defaultBlockState());
        put(GAS_JUNCTION, ModBlocks.GAS_TRANSPORTER.get().defaultBlockState());
        wheel(GAS_ENGINE_NORTH, ModBlocks.STEAM_ENGINE.get(), Direction.NORTH);
        wheel(GAS_ENGINE_EAST, ModBlocks.STEAM_ENGINE.get(), Direction.EAST);
        bindConversion(GAS_ENGINE_NORTH);
        bindConversion(GAS_ENGINE_EAST);
        put(GAS_ENGINE_EAST.south(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        put(GAS_DRIVER, ModBlocks.SMALL_COGWHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        put(GAS_DRIVER.east(), ModBlocks.LARGE_COGWHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        wheel(GAS_ALTERNATOR, ModBlocks.ELECTROMAGNETIC_GENERATOR.get(), Direction.WEST);
        bindConversion(GAS_ALTERNATOR);
        put(GAS_ALTERNATOR.south(), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
        put(GAS_BATTERY, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());

        put(AUTO_BOILER.east(2), ModBlocks.GLASS_PIPE.get().defaultBlockState());
        var feedPipe = (FluidPipeBlockEntity) level.getBlockEntity(AUTO_BOILER.east(2));
        feedPipe.connectionModes().set(Direction.WEST, ConnectionMode.PUSH);
        feedPipe.connectionModes().set(Direction.EAST, ConnectionMode.PULL);
        feedPipe.connectionChanged();
        wheel(GAS_PUMP, ModBlocks.PERISTALTIC_PUMP.get(), Direction.WEST);
        BlockPos intake = GAS_PUMP.east();
        for (BlockPos water : List.of(intake, intake.north(), intake.south())) {
            put(water.below(), Blocks.STONE.defaultBlockState());
            put(water, Blocks.WATER.defaultBlockState());
        }
        var north = conversion(GAS_ENGINE_NORTH);
        check(north.receiveGas(null, 10, Direction.SOUTH, 20) == 0, "invalid gas rejected");
        check(north.receiveGas(IndustrialGas.STEAM, 10, Direction.SOUTH, 0) == 0, "no pressure rejected");
        check(north.receiveGas(IndustrialGas.STEAM, 10, Direction.WEST, 20) == 0, "wrong steam face rejected");

        wheel(GAS_SOLO_BOILER, ModBlocks.STEAM_BOILER.get(), Direction.NORTH);
        var boiler = (SteamBoilerBlockEntity) level.getBlockEntity(GAS_SOLO_BOILER);
        player.setPos(GAS_SOLO_BOILER.getX()+.5, GAS_SOLO_BOILER.getY(), GAS_SOLO_BOILER.getZ()+.5);
        check(boiler.bind(player), "second gas boiler authorized");
        var fuel = new ItemStack(Items.COAL, 2);
        check(br.com.quantumindustries.logistics.ItemRouting.insert(level, GAS_SOLO_BOILER, fuel, Direction.WEST),
                "coal reaches second boiler");
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            check(boiler.tank().insert(net.neoforged.neoforge.transfer.fluid.FluidResource.of(
                    net.minecraft.world.level.material.Fluids.WATER), 4000, tx) == 4000, "second boiler receives water");
            tx.commit();
        }
        put(GAS_SOLO_PIPE, ModBlocks.GAS_TRANSPORTER.get().defaultBlockState());
        // Each medium has an actual incompatible neighboring block adjacent to the sealed segment.
        put(GAS_SOLO_PIPE.west(), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
        put(GAS_SOLO_PIPE.east(), ModBlocks.GLASS_PIPE.get().defaultBlockState());
        put(GAS_SOLO_PIPE.north(), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
        var state = level.getBlockState(GAS_SOLO_PIPE);
        check(!state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST)
                && !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST)
                && !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH),
                "item, liquid and energy do not connect to sealed gas segment");
        check(br.com.quantumindustries.fluid.FluidTransfer.handler(level,GAS_SOLO_PIPE,Direction.EAST) == null,
                "gas exposes no liquid capability");
    }

    private static void verifySteamTransport() {
        var main = gasPipe(STEAM_MAIN);
        var junction = gasPipe(GAS_JUNCTION);
        var north = conversion(GAS_ENGINE_NORTH);
        var east = conversion(GAS_ENGINE_EAST);
        var boiler = (SteamBoilerBlockEntity) level.getBlockEntity(AUTO_BOILER);
        if (north.sourceCapacity() > 0) paidNorth++;
        if (east.sourceCapacity() > 0) paidEast++;
        int accountedSteam = 10 * (paidNorth + paidEast) + main.amount() + junction.amount()
                + north.steamReserve() + east.steamReserve() + boiler.steam();
        int availableWater = 250 + Math.max(0, ticks - 70) * 50;
        check(accountedSteam <= Math.min(ticks * 10, availableWater),
                "one boiler cannot duplicate water or exceed production: " + accountedSteam);
        check(main.pressureKpa() <= GasTransporterBlockEntity.MAX_KPA
                && junction.pressureKpa() <= GasTransporterBlockEntity.MAX_KPA, "gas pressure is bounded");
        if (ticks == 20) {
            check(paidNorth > 0 && paidEast > 0, "both engines receive branched vapor: " + paidNorth + "/" + paidEast);
            junction.connectionModes().set(Direction.NORTH, ConnectionMode.NONE);
            junction.connectionChanged();
            player.setPos(GAS_ENGINE_NORTH.getX()+.5, GAS_ENGINE_NORTH.getY(), GAS_ENGINE_NORTH.getZ()+.5);
            north.toggle(player);
        }
        if (ticks == 70) {
            check(north.sourceCapacity() == 0 && !north.isEnabled(), "disabled engine adds no capacity");
            check(paidEast > 5, "remaining motor continues after the other is closed");
            check(boiler.storedFluid() == 0 && east.sourceCapacity() == 0, "water starvation stops the branch");
            paidBeforeRefill = paidEast;
        }
        if (ticks >= 70 && ticks < 220) {
            var pump = (PeristalticPumpBlockEntity) level.getBlockEntity(GAS_PUMP);
            pump.receiveEnergy(2);
        }
        if (ticks == 100) {
            check(conversion(GAS_ALTERNATOR).receiveEnergy(24) == 24, "gas alternator receives startup excitation after refill");
        }
        if (ticks == 190) {
            var battery = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(GAS_BATTERY);
            check(paidEast > paidBeforeRefill && boiler.storedFluid() > 0, "pump refills boiler and restarts steam branch");
            check(battery.energy() > 0, "steam branch charges battery through alternator and cable: RPM "
                    + conversion(GAS_ALTERNATOR).rpm() + ", field " + conversion(GAS_ALTERNATOR).field() + ", FE " + battery.energy());
        }
        if (ticks == 350) {
            var closed = gasPipe(GAS_SOLO_PIPE);
            check(closed.gas() == IndustrialGas.STEAM
                    && closed.pressureKpa() >= 390 && closed.flow() == 0,
                    "closed gas segment equilibrates near its pressure limit: " + closed.pressureKpa());
        }
    }

    private static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity furnace() {
        return (br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity) level.getBlockEntity(FURNACE);
    }

    private static void verifyFurnaceBalance() {
        var furnace = furnace();
        var body = furnace.thermalBody();
        int spentFe = previousFurnaceFe - furnace.energy();
        check(spentFe >= 0 && spentFe == body.lastHeatingRateTu(), "furnace credits exactly the FE debited");
        long processHeat = furnace.isProcessing()
                ? br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.PROCESS_TU_PER_TICK : 0;
        long ambientLoss = br.com.quantumindustries.thermal.ThermalMath.ambientFlow(
                previousFurnaceHeat + spentFe - processHeat, body.heatCapacityTuPerC(),
                furnace.thermalSnapshot().ambientC(), body.passiveConductanceMilli(), body.insulationPermil(), 0);
        check(previousFurnaceHeat + spentFe == body.thermalEnergyTu() + processHeat + ambientLoss,
                "furnace debits expected process heat and separately accounts for ambient exchange");
        furnaceUsedResidualHeat |= previousFurnaceFe == 0 && furnace.isProcessing();
        if (ticks == 8) {
            check(furnaceUsedResidualHeat, "unbound furnace works after FE is exhausted");
            furnace.menuInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 64));
        }
        if (ticks >= 9 && ticks <= 12) {
            check(!furnace.isProcessing() && furnace.output().getCount() == 64
                    && furnace.input().getCount() == 1, "full furnace output pauses processing");
        }
        if (ticks == 12) furnace.extractOutput(64);
        if (ticks == 13) {
            check(furnace.isProcessing(), "furnace resumes after clearing the output");
            furnace.menuInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 64));
        }
        previousFurnaceFe = furnace.energy();
        previousFurnaceHeat = body.thermalEnergyTu();
    }

    private static void verifyConversion() {
        verifyFurnaceBalance();
        var motor=conversion(MOTOR);var generator=conversion(CONVERSION_GENERATOR);
        var thermal=(ThermoelectricGeneratorBlockEntity)level.getBlockEntity(THERMAL);
        var boiler=(SteamBoilerBlockEntity)level.getBlockEntity(BOILER);
        if(ticks<=20) motorInput+=motor.receiveEnergy(64);
        check(motor.energy()+generator.energy()<=motorInput+24,"motor-generator cycle never manufactures FE");
        if(ticks==20){
            var automated=(SteamBoilerBlockEntity)level.getBlockEntity(AUTO_BOILER);
            check(automated.steam()>0,"water from actual glass pipe produces steam");
            var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(AUTO_BOILER.west(2));
            check(chest.getItem(0).getCount()==3,"tube does not extract invalid fuel");
            check(chest.getItem(1).getCount()<8,"tube replenishes boiler fuel");
            check(generator.energy()>0&&speed(MOTOR)>0,"electric motor drives an actual loaded generator");
            var hydraulicGenerator=conversion(HYDRO_GENERATOR);
            check(Math.abs(hydraulicGenerator.rpm())>0,"hydraulic drive spins the alternator during startup");
            check(conversion(STEAM_ENGINE).sourceCapacity()>0&&speed(STEAM_ENGINE)>0,"paid steam drives rotor");
            check(boiler.storedFluid()<1000,"boiler consumes water for steam");
            check(thermal.energy()>0,"horizontal thermal gradient generates FE");
            stoppedThermalEnergy=thermal.energy();
            put(THERMAL.east(),Blocks.AIR.defaultBlockState());
        }
        if(ticks==100){
            // During startup the alternator spends its gross output sustaining the field.
            var hydraulicGenerator=conversion(HYDRO_GENERATOR);
            check(hydraulicGenerator.energy()>0,"hydraulic drive converts to FE after startup (RPM="+hydraulicGenerator.rpm()+")");
            stoppedGeneratorEnergy=generator.energy();
        }
        if(ticks==120){
            check(motor.sourceCapacity()==0&&generator.energy()==stoppedGeneratorEnergy,"empty motor stops generation even while coasting");
            check(boiler.storedFluid()==0&&conversion(STEAM_ENGINE).sourceCapacity()==0,"steam chain stops without water");
            check(thermal.energy()==stoppedThermalEnergy,"no gradient produces no new FE");
        }
    }

    private static void belt(BlockPos a, BlockPos b, boolean crossed) {
        axial(a, ModBlocks.MECHANICAL_PULLEY.get()); axial(b, ModBlocks.MECHANICAL_PULLEY.get());
        check(MechanicalPulleyBlockEntity.validAlignment(a, b, Direction.Axis.X), "belt alignment");
        pulley(a).setPartner(b, crossed); pulley(b).setPartner(a, crossed);
    }
    private static void verifyRims() {
        double mediumTorque = 0, mediumInertia = 0;
        int mediumCapacity = 0;
        for (int radius : new int[]{1, 2}) {
            var p = pos(144, radius * 24);
            wheel(p, radius == 1 ? ModBlocks.MEDIUM_WATER_WHEEL.get() : ModBlocks.LARGE_WATER_WHEEL.get(), Direction.EAST);
            var rim = (RimWaterWheelBlockEntity) level.getBlockEntity(p);
            // Falling contacts along the positive-Z edge all exert the same axial torque.
            for (int y = -radius; y <= radius; y++) put(p.south(radius).above(y), Blocks.STONE.defaultBlockState());
            put(p.south(radius), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
            MechanicalNetwork.invalidate(level);
            int one = rim.sourceCapacity(); double torque = Math.abs(rim.kineticDriveTorque());
            int max = radius == 1 ? MediumWaterWheelBlockEntity.CAPACITY : LargeWaterWheelBlockEntity.CAPACITY;
            check(one > 0 && one < max && torque > 0, "one real water cell gives partial " + radius + " rim output");
            for (int y = -radius; y <= radius; y++)
                put(p.south(radius).above(y), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
            MechanicalNetwork.invalidate(level);
            check(rim.sourceCapacity() > one && Math.abs(rim.kineticDriveTorque()) > torque, "multi-cell rim increases UM and torque");
            if (radius == 1) {
                mediumTorque = Math.abs(rim.kineticDriveTorque()); mediumInertia = rim.kineticInertia(); mediumCapacity = rim.sourceCapacity();
            } else {
                check(rim.kineticInertia() > mediumInertia && max == 54, "5x5 inertia and 54 UM ceiling");
                // Compare maxima, not unequal wetted fractions of two different rims.
                check(LargeWaterWheelBlockEntity.CAPACITY > MediumWaterWheelBlockEntity.CAPACITY,
                        "larger wheel has higher maximum torque/UM");
                check(mediumTorque > 0 && mediumCapacity > 0, "3x3 comparison used measured output");
            }
        }
    }
    private static KineticSnapshot snap(BlockPos p) { return KineticNetworkManager.snapshot(level, p); }
    private static RotationalBlockEntity rotor(BlockPos p) { return (RotationalBlockEntity) level.getBlockEntity(p); }
    private static MechanicalSawmillBlockEntity saw(BlockPos p) { return (MechanicalSawmillBlockEntity) level.getBlockEntity(p); }
    private static ManualDynamoBlockEntity dynamo(BlockPos p) { return (ManualDynamoBlockEntity) level.getBlockEntity(p); }
    private static MechanicalPulleyBlockEntity pulley(BlockPos p) { return (MechanicalPulleyBlockEntity) level.getBlockEntity(p); }
    private static MechanicalConveyorBlockEntity conveyor(BlockPos p) { return (MechanicalConveyorBlockEntity) level.getBlockEntity(p); }
    private static net.minecraft.world.level.block.entity.ChestBlockEntity chest(BlockPos p) {
        return (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(p);
    }
    private static int chestItems(BlockPos p) {
        int total = 0;
        var chest = chest(p);
        for (int i = 0; i < chest.getContainerSize(); i++) total += chest.getItem(i).getCount();
        return total;
    }
    private static void verifyConveyorConservation() {
        check(chestItems(CONVEYOR.south()) + chestItems(CONVEYOR.north(2))
                + conveyor(CONVEYOR).packet().getCount() + conveyor(CONVEYOR.north()).packet().getCount() == 3,
                "conveyor preserves item count across inventories and belt cells");
    }
    private static double speed(BlockPos p) { return Math.abs(snap(p).angularVelocity()); }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) throws Exception {
        if (awaitingChunks) {
            for (int z = 0; z <= 10; z++) {
                for (int x = 0; x <= 17; x++) {
                    if (!level.isPositionTickingWithEntitiesLoaded(
                            net.minecraft.world.level.ChunkPos.pack(new BlockPos((x << 4) + 8, 100, (z << 4) + 8)))) {
                        if (++chunkWaitTicks > 600) {
                            finish(new AssertionError("QKS fixture chunks did not become ready for entity ticks"));
                        }
                        return;
                    }
                }
            }
            awaitingChunks = false;
            try {
                verifyMining();
                build();
                active = true;
            } catch (Throwable error) { finish(error); }
            return;
        }
        if (!active) return;
        try {
            check(++ticks <= MAX_TICKS, "runtime deadline");
            if (reading) { tickRead(); return; }
            verifyWinches();
            if (ticks == 1) {
                firstSpeed = speed(REVERSE); bareStartup = speed(BARE); flyStartup = speed(FLY);
                check(firstSpeed > 0 && bareStartup > flyStartup && flyStartup > 0, "flywheel reduces startup acceleration");
                check(((MechanicalParticipant) level.getBlockEntity(FLY.east())).sourceCapacity() == 0, "flywheel is never a source");
                telemetry(COAST.east(2));
            }
            if (ticks == 20) {
                check(speed(REVERSE) > firstSpeed, "progressive startup: omega_t20 > omega_t1 > 0");
                verifyFlows(); verifyTransmissions(); verifyCompactGearbox();
            }
            if (ticks == SETTLE) {
                check(speed(LOADS.get(0)) > speed(LOADS.get(1)) && speed(LOADS.get(1)) > 0,
                        "three sawmills settle slower than one");
                for (int i = 1; i <= 4; i++) {
                    var s = saw(LOADS.get(2).east(i));
                    check(s.stopReason() == StopReason.OVERLOADED && !s.rotating() && s.output().isEmpty() && s.progress() == 0,
                            "four sawmills stall and craft zero planks");
                }
                check(dynamo(DYNAMO).energy() > 0, "real dynamo generates FE");
                previousReverse = snap(REVERSE).angularVelocity(); check(previousReverse > 0, "reversal starts positive");
            }
            if (ticks == REVERSE_AT) {
                previousReverse = snap(REVERSE).angularVelocity(); changeFeed(REVERSE, -1);
            }
            if (ticks > REVERSE_AT && !reversed) {
                double now = snap(REVERSE).angularVelocity();
                check(now < previousReverse && Math.abs(now - previousReverse) < MAX_STEP, "flow reversal decelerates continuously");
                if (previousReverse >= 0 && now <= 0) crossedZero = true;
                if (now < -EPS) { check(crossedZero, "reversal crosses zero"); reversed = true; }
                previousReverse = now;
            }
            verifyConveyorConservation();
            verifyConversion();
            verifySteamTransport();
            verifyMultiConversion();
            var dynamo = dynamo(DYNAMO);
            if (ticks == CHARGE_DEADLINE && removalTick == 0) {
                check(dynamo.energy() == ManualDynamoBlockEntity.CAPACITY,
                        "work-limited water wheel charges dynamo by deadline (FE=" + dynamo.energy() + ")");
            }
            // Wait for real work-limited generation before testing open circuit and unpowered coasting.
            if (removalTick == 0 && ticks >= EARLIEST_REMOVAL && dynamo.energy() == ManualDynamoBlockEntity.CAPACITY) {
                removalTick = ticks;
                check(chestItems(CONVEYOR.north(2)) > 0, "powered conveyor delivers to destination");
                stoppedBeltFraction = conveyor(CONVEYOR).fraction();
                changeFeed(CONVEYOR.west(), 0);
                check(reversed, "reversed feed spins negative");
                check(dynamo.requestedLoad() == 0 && dynamo.isTurning(), "240 FE open circuit freewheels without electrical load");
                // Drain through the production API so a full buffer cannot mask illicit coast generation.
                while (dynamo(DYNAMO).energy() > 0) dynamo(DYNAMO).extractEnergy(ManualDynamoBlockEntity.MAX_EXTRACT);
                coastEnergy = dynamo(DYNAMO).energy(); coastProgress = saw(COAST.east(2)).progress();
                coastOutput = saw(COAST.east(2)).output().getCount(); coastSpeed = speed(COAST);
                changeFeed(COAST, 0); changeFeed(BARE, 0); changeFeed(FLY, 0); changeFeed(DYNAMO_WHEEL, 0);
            }
            if (removalTick == 0) return;
            int ticksSinceRemoval = ticks - removalTick;
            if (ticksSinceRemoval > 0 && ticksSinceRemoval <= 20) {
                near(conveyor(CONVEYOR).fraction(), stoppedBeltFraction, "unpowered conveyor holds its cargo position");
                check(!rotor(COAST).rotating() && speed(COAST) <= coastSpeed, "water removal separates coasting from power");
                if (ticksSinceRemoval == 1) check(speed(COAST) > 0 && speed(COAST) < coastSpeed, "water removed: smooth residual positive omega");
                check(saw(COAST.east(2)).progress() == coastProgress && saw(COAST.east(2)).output().getCount() == coastOutput,
                        "unpowered coast produces no planks");
                check(dynamo(DYNAMO).energy() == coastEnergy, "unpowered coast produces zero FE");
                coastSpeed = speed(COAST);

            }
            if (ticksSinceRemoval >= 80 && ticksSinceRemoval <= 100)
                check(speed(FLY) > speed(BARE), "flywheel retains higher speed longer after water removal");
            if (ticksSinceRemoval == 25) split();
            if (ticksSinceRemoval == 26) merge();
            if (ticksSinceRemoval == 27) check(speed(SPLIT.east(2)) > 0, "bridged shafts resume continuous motion");
            if (ticksSinceRemoval == SAVE_DELAY - 20) {
                changeFeed(DYNAMO_WHEEL, 1);
                verifyBreak();
            }
            if (ticksSinceRemoval == SAVE_DELAY) { benchmark(); saveForRestart(); finish(null); }
        } catch (Throwable error) { finish(error); }
    }
    private static void verifyCompactGearbox() {
        var gearbox = (CompactGearboxBlockEntity) level.getBlockEntity(GEARBOX);
        check(gearbox.sourceCapacity() == 0 && gearbox.requestedLoad() == 0, "gearbox is not a source or consumer");
        check(gearbox.connectsMechanical(Direction.EAST) && gearbox.connectsMechanical(Direction.NORTH)
                && !gearbox.connectsMechanical(Direction.UP), "configured axes only");
        var east = snap(GEARBOX.east());
        var north = snap(GEARBOX.north());
        check(Math.abs(east.angularVelocity()) > EPS, "gearbox transmits actual motion");
        near(east.angularVelocity(), -north.angularVelocity(), "right angle 1:1 reverses axial sign");
        check(east.capacity() == north.capacity() && east.capacity() == snap(GEARBOX.west()).capacity(),
                "four ports share one capacity");
        check(!snap(GEARBOX.above()).powered(), "excluded vertical shaft stays unpowered");
        var back = ((MechanicalParticipant) level.getBlockEntity(GEARBOX.east())).kineticLinks(level, GEARBOX.east());
        var out = gearbox.kineticLinks(level, GEARBOX);
        var link = out.stream().filter(l -> l.target().equals(GEARBOX.east())).findFirst().orElseThrow();
        var reverse = back.stream().filter(l -> l.target().equals(GEARBOX)).findFirst().orElseThrow();
        near(link.ratio() * reverse.ratio(), 1, "reciprocal link ratio");
        near(link.efficiency(), reverse.efficiency(), "symmetric port loss");
        var input = snap(VERTICAL_GEARBOX.west());
        var vertical = snap(VERTICAL_GEARBOX.above());
        var output = snap(VERTICAL_GEARBOX.above(2).north());
        check(input.powered() && vertical.powered() && output.powered(), "two gearboxes transmit X to Y to Z");
        near(input.angularVelocity(), -vertical.angularVelocity(), "vertical leg reverses motion at 1:1");
        near(vertical.angularVelocity(), -output.angularVelocity(), "vertical input drives horizontal output at 1:1");
        check(input.angularVelocity() * east.angularVelocity() < 0, "opposite hydraulic feeds exercise both signs");
        check(input.capacity() == output.capacity(), "gearboxes do not create network capacity");
        var wrench = ModItems.CONFIGURATION_WRENCH.get();
        var previousPosition = player.position();
        player.setPos(GEARBOX.getX() + .5, GEARBOX.getY(), GEARBOX.getZ() + .5);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(GEARBOX), Direction.UP, GEARBOX, false);
        var use = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        check(wrench.useOn(use).consumesAction() && gearbox.excludedAxis() != Direction.Axis.Y,
                "configuration wrench changes the excluded axis");
        check(gearbox.connectsMechanical(Direction.UP), "wrench enables the new vertical ports");
        put(GEARBOX, level.getBlockState(GEARBOX).setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        player.setPos(previousPosition.x, previousPosition.y, previousPosition.z);


    }

    private static void verifyFlows() {
        for (int i = 0; i < FLOWS.size(); i++) {
            var p = FLOWS.get(i); var wheel = (PrimitiveWaterWheelBlockEntity) level.getBlockEntity(p);
            // X: left=-1, right=+1, top=+1, bottom=+1; Z reverses axial sign.
            double expected = (i % 4 == 0 ? -1 : 1) * (i < 4 ? 1 : -1);
            check(Math.signum(wheel.hydraulicTorque()) == expected && Math.abs(wheel.hydraulicTorque()) > 0.25,
                    "live rim torque has expected sign and sufficient magnitude case " + i);
            check(wheel.sourceCapacity() == PrimitiveWaterWheelBlockEntity.CAPACITY, "moving rim grants 18 UM case " + i);
            check(Math.signum(wheel.angularVelocity()) == expected, "opposite lateral flow inverts spin case " + i);
        }
        var opposed = snap(pos(32, 112));
        check(opposed.stopReason() == StopReason.OPPOSING_SOURCES && !opposed.powered() && Math.abs(opposed.angularVelocity()) <= EPS,
                "balanced opposing sources stall cleanly");
        var dry = snap(pos(32, 128));
        check(dry.stopReason() == StopReason.NO_SOURCE && !dry.powered() && dry.angularVelocity() == 0, "blocked dry wheel stays stopped");
    }
    private static void verifyTransmissions() {
        for (int i = 0; i < GEARS.size(); i++) {
            var a = GEARS.get(i); var b = a.south(); double ratio = i == 0 ? -.5 : -2;
            check(speed(a) > 0, "cogwheel drive is live");
            near(snap(b).angularVelocity() / snap(a).angularVelocity(), ratio, "8:16 / 16:8 signed speed ratio");
            var gear = (CogwheelBlockEntity) level.getBlockEntity(a);
            var link = gear.kineticLinks(level, a).stream().filter(l -> l.target().equals(b)).findFirst().orElseThrow();
            near(link.efficiency(), .96, "mesh loss");
            double sourcePower = Math.abs(snap(a).driveTorque() * snap(a).angularVelocity());
            double transmittedTorque = Math.abs(snap(a).driveTorque()) * link.efficiency() / Math.abs(link.ratio());
            check(sourcePower > 0 && transmittedTorque * speed(b) <= sourcePower + EPS, "mesh cannot amplify transmitted power");
        }
        for (int i = 0; i < BELTS.size(); i++) {
            var a = BELTS.get(i); var b = a.south(4);
            check(pulley(a).validPartner(pulley(b)) && speed(a) > 0, "reciprocal powered belt");
            near(snap(b).angularVelocity() / snap(a).angularVelocity(), i == 0 ? 1 : -1, "open/crossed speed ratio");
            var link = pulley(a).kineticLinks(level, a).stream().filter(l -> l.target().equals(b)).findFirst().orElseThrow();
            near(link.efficiency(), .94, "belt efficiency");
        }
        check(snap(JAM).stopReason() == StopReason.JAMMED && snap(JAM).angularVelocity() == 0, "contradictory three-gear return loop jams");
    }
    private static void telemetry(BlockPos p) {
        var s = InspectionRegistry.inspect(level, p, true); var real = snap(p);
        check(s.kind() == InspectionSnapshot.Kind.MECHANICAL, "server inspection provider dispatch");
        near(s.angularVelocity(), real.angularVelocity(), "measured omega");
        near(s.angularAcceleration(), real.angularAcceleration(), "measured alpha");
        near(s.rpm(), real.rpm(), "measured RPM"); near(s.driveTorque(), real.driveTorque(), "measured drive");
        near(s.loadTorque(), real.loadTorque(), "measured load"); near(s.netTorque(), real.netTorque(), "measured net torque");
        near(s.equivalentInertia(), real.equivalentInertia(), "measured equivalent inertia");
        near(s.localInertia(), ((MechanicalParticipant) level.getBlockEntity(p)).kineticInertia(), "measured local inertia");
        near(s.effectiveRatio(), real.gearRatio(), "measured ratio");
        check(Math.abs(s.angularVelocity()) > 0 && Math.abs(s.angularAcceleration()) > 0 && Math.abs(s.rpm()) > 0
                && Math.abs(s.driveTorque()) > 0 && s.loadTorque() > 0 && Math.abs(s.netTorque()) > 0
                && s.equivalentInertia() > 0 && s.localInertia() > 0 && Math.abs(s.mechanicalPower()) > 0
                && s.effectiveRatio() != 0 && s.stopReason() == StopReason.NONE, "all eleven QKS telemetry components carry real values");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            InspectionSnapshot.STREAM_CODEC.encode(buf, s);
            check(s.equals(InspectionSnapshot.STREAM_CODEC.decode(buf)) && !buf.isReadable(), "registry-aware telemetry codec roundtrip");
        } finally { buf.release(); }
        var empty = InspectionRegistry.inspect(level, pos(240, 160), true);
        check(empty.kind() == InspectionSnapshot.Kind.NONE, "non-machine inspection returns empty");
    }
    private static void split() {
        double before = speed(SPLIT.east(2));
        put(SPLIT.east(), Blocks.AIR.defaultBlockState()); MechanicalNetwork.invalidate(level);
        check(speed(SPLIT.east(2)) > 0 && Math.abs(speed(SPLIT.east(2)) - before) < MAX_STEP, "split retains flywheel momentum");
    }
    private static void merge() {
        double before = speed(SPLIT.east(2));
        axial(SPLIT.east(), ModBlocks.MECHANICAL_SHAFT_BLOCK.get()); MechanicalNetwork.invalidate(level);
        check(speed(SPLIT.east(2)) > 0 && Math.abs(speed(SPLIT.east(2)) - before) < MAX_STEP, "merge preserves continuous momentum");
    }
    private static void verifyBreak() {
        var a = BELTS.get(0); var b = a.south(4);
        int before = beltDrops(a);
        level.destroyBlock(a, true);
        check(pulley(b).partnerPos() == null && beltDrops(a) == before + 1, "breaking endpoint refunds one belt and clears partner");
        check(!pulley(b).unlink(true) && beltDrops(a) == before + 1, "repeated unlink cannot duplicate belt");
        // Rebuild so both open and crossed links are covered by the full restart.
        belt(a, b, false);
    }
    private static int beltDrops(BlockPos p) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(3)).stream()
                .filter(e -> e.getItem().is(ModItems.DRIVE_BELT.get())).mapToInt(e -> e.getItem().getCount()).sum();
    }
    private static void benchmark() {
        // Each size is a physically connected straight shaft; no precomputed or synthetic node graph.
        for (int count : SIZES) {
            var origin = pos(0, 152);
            for (int i = 0; i < KineticNetworkManager.MAX_NODES; i++)
                put(origin.east(i), Blocks.AIR.defaultBlockState());
            for (int i = 0; i < count; i++) axial(origin.east(i), ModBlocks.MECHANICAL_SHAFT_BLOCK.get());
            long total = 0;
            final int warmup = 3, samples = 10;
            for (int sample = -warmup; sample < samples; sample++) {
                KineticNetworkManager.invalidate(level);
                long start = System.nanoTime(); var snapshot = snap(origin); long elapsed = System.nanoTime() - start;
                check(snapshot.nodeCount() == count && !snapshot.limited(), "benchmark covers exactly " + count + " live connected nodes");
                if (sample >= 0) total += elapsed;
            }
            LogUtils.getLogger().info("QKS runtime benchmark: {} nodes, {} µs (mean rebuild/solve, {} samples)", count, total / (samples * 1000.0), samples);
        }
    }
    private static List<BlockPos> persistentRotors() {
        return List.of(SPLIT, SPLIT.east(2), pos(96, 48), pos(96, 48).south(4), pos(96, 64), pos(96, 64).south(4));
    }
    private static String key(BlockPos p) { return Long.toString(p.asLong()); }
    private static void saveForRestart() throws Exception {
        var furnace = furnace();
        check(furnace.progress() > 0, "restart fixture has a partially processed item");
        check(furnace.receiveEnergy(32) == 32, "restart fixture has a charged furnace buffer");
        SAVED.setProperty("furnace.fe", Integer.toString(furnace.energy()));
        SAVED.setProperty("furnace.progress", Integer.toString(furnace.progress()));
        SAVED.setProperty("furnace.heat", Long.toString(furnace.thermalBody().thermalEnergyTu()));
        SAVED.setProperty("furnace.input", Integer.toString(furnace.input().getCount()));
        SAVED.setProperty("furnace.output", Integer.toString(furnace.output().getCount()));
        for (var p : persistentRotors()) {
            var r = rotor(p); check(speed(p) > 0, "saved rotor is moving " + p);
            r.setChanged(); var nbt = r.saveWithoutMetadata(level.registryAccess());
            near(nbt.getDouble("qks_angle").orElseThrow(), r.angleRadians(), "saved qks_angle");
            near(nbt.getDouble("qks_omega").orElseThrow(), r.angularVelocity(), "saved qks_omega");
            SAVED.setProperty(key(p) + ".angle", Double.toString(r.angleRadians()));
            SAVED.setProperty(key(p) + ".omega", Double.toString(r.angularVelocity()));
        }
        SAVED.setProperty("gas.amount", Integer.toString(gasPipe(GAS_SOLO_PIPE).amount()));
        SAVED.setProperty("gas.pressure", Integer.toString(gasPipe(GAS_SOLO_PIPE).pressureKpa()));
        SAVED.setProperty("fe", Integer.toString(dynamo(DYNAMO).energy()));
        check(dynamo(DYNAMO).energy() > 0, "save has real generated FE"); dynamo(DYNAMO).setChanged();
        try (var out = Files.newBufferedWriter(ROOT.resolve("restart-ready.txt"))) { SAVED.store(out, "QKS write phase evidence"); }
    }
    private static void readSaved() throws Exception {
        try (var in = Files.newBufferedReader(ROOT.resolve("restart-ready.txt"))) { SAVED.load(in); }
        level.getChunkAt(FURNACE);
        var furnace = furnace();
        check(furnace.energy() == Integer.parseInt(SAVED.getProperty("furnace.fe"))
                && furnace.progress() == Integer.parseInt(SAVED.getProperty("furnace.progress"))
                && furnace.thermalBody().thermalEnergyTu() == Long.parseLong(SAVED.getProperty("furnace.heat"))
                && furnace.input().getCount() == Integer.parseInt(SAVED.getProperty("furnace.input"))
                && furnace.output().getCount() == Integer.parseInt(SAVED.getProperty("furnace.output")),
                "restart preserves the partial furnace recipe and thermal reserve");
        for (var p : persistentRotors()) {
            level.getChunkAt(p);
            near(rotor(p).angleRadians(), Double.parseDouble(SAVED.getProperty(key(p) + ".angle")), "restart qks_angle " + p);
            near(rotor(p).angularVelocity(), Double.parseDouble(SAVED.getProperty(key(p) + ".omega")), "restart qks_omega " + p);
        }
        near(dynamo(DYNAMO).energy(), Integer.parseInt(SAVED.getProperty("fe")), "restart dynamo buffer");
        level.getChunkAt(GAS_SOLO_PIPE);
        level.getChunkAt(GAS_JUNCTION);
        var gas = gasPipe(GAS_SOLO_PIPE);
        check(gas.gas() == IndustrialGas.STEAM && gas.gas().temperatureC == 100, "restart preserves steam identity and temperature");
        near(gas.amount(), Integer.parseInt(SAVED.getProperty("gas.amount")), "restart gas reserve");
        near(gas.pressureKpa(), Integer.parseInt(SAVED.getProperty("gas.pressure")), "restart gas pressure");
        check(gasPipe(GAS_JUNCTION).connectionMode(Direction.NORTH) == ConnectionMode.NONE,
                "restart preserves disabled gas face");
        for (int i = 0; i < 2; i++) {
            var a = pos(96, i == 0 ? 48 : 64); var b = a.south(4);
            check(pulley(a).validPartner(pulley(b)) && pulley(a).crossed() == (i == 1)
                    && pulley(b).crossed() == (i == 1), "restart preserves reciprocal link and crossing");
        }
        savedReadAngle = rotor(SPLIT).angleRadians();
        // Re-establish deterministic channels only after persisted values were checked, before any ticks.
        check(level.getBlockState(VERTICAL_GEARBOX).getValue(BlockStateProperties.AXIS) == Direction.Axis.Z
                && level.getBlockState(VERTICAL_GEARBOX.above(2)).getValue(BlockStateProperties.AXIS) == Direction.Axis.X,
                "configured gearbox axes survive a full restart");
        for (var p : List.of(SPLIT, DYNAMO_WHEEL, pos(96, 48).west(), pos(96, 64).west())) feed(p, Direction.EAST, 1);
        refreshWater(); MechanicalNetwork.invalidate(level);
    }
    private static void tickRead() throws Exception {
        if (ticks < 10) return;
        check(speed(SPLIT) > 0 && rotor(SPLIT).angleRadians() != savedReadAngle, "fresh server resumes saved motion");
        check(dynamo(DYNAMO).energy() > Integer.parseInt(SAVED.getProperty("fe")), "fresh server resumes FE generation");
        for (var p : List.of(pos(96, 48), pos(96, 64))) check(speed(p) > 0 && speed(p.south(4)) > 0, "reloaded belt resumes transmission");
        Files.writeString(ROOT.resolve("complete.txt"), "PASS: full server restart, rotor phase/omega, belts, FE and resumed motion; assertions=" + checks + "\n");
        finish(null);
    }
    private static void finish(Throwable error) throws Exception {
        awaitingChunks = false;
        active = false;
        try {
            Files.writeString(ROOT.resolve("result.txt"), error == null
                    ? "PASS: " + System.getProperty(PHASE) + " assertions=" + checks + "\n"
                    : "FAIL: " + System.getProperty(PHASE) + " tick=" + ticks + " " + error + "\n");
            if (error != null) LogUtils.getLogger().error("QKS runtime verification failed", error);
        } finally { level.getServer().halt(false); }
    }
}
