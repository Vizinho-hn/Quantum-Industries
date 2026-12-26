package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity;
import br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.MechanicalScytheItem;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.production.HarvesterBlockEntity;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Wind turns the harvester, the harvest feeds the vat, the residue returns to the field and the engine pays for its own pump. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FarmPreview extends FactoryScene<FarmPreview.View> {
    enum View { BUILD, FIELD, MACHINE, CORNER, LINE, LOOP, FULL, RESUME, STOPPED, ITEM }
    private static final FarmPreview RUN = "farm".equals(System.getProperty("quantumindustries.productionPreview")) ? new FarmPreview() : null;
    private static final BlockPos HUB = SupplyLinePreview.ORIGIN.above(40), VAT = HUB.south(7);
    private static final int SPAN = 2400, GROWTH = 10, PRIMING = 240;
    private Direction flow, inlet;
    private int cutBefore, plants, pumped, stored, reaped, returned, lastResidue;
    private float lastHeading;
    private final java.util.List<BlockPos> home = new java.util.ArrayList<>();

    private FarmPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int timeoutTicks() { return 4000; }
    @Override protected int duration(View view) { return switch (view) {
        case BUILD -> 60;
        case FIELD -> 200;
        case LOOP -> SPAN + 5;
        case FULL, RESUME -> 160;
        case STOPPED -> 400;
        default -> 60;
    }; }
    @Override protected boolean screen(View view) { return view == View.ITEM; }
    @Override protected String result() {
        return SPAN + " ticks at " + GROWTH + "x growth: " + reaped + " plants, " + stored + " FE stored with the pump paid, "
                + returned + " residue returned.";
    }

    private static HarvesterBlockEntity farm(ServerLevel level) { return (HarvesterBlockEntity) level.getBlockEntity(HUB); }
    private static BiofuelMachineBlockEntity vat(ServerLevel level) { return (BiofuelMachineBlockEntity) level.getBlockEntity(VAT); }
    private BiofuelMachineBlockEntity engine(ServerLevel level) { return (BiofuelMachineBlockEntity) level.getBlockEntity(VAT.relative(flow, 2)); }
    private PeristalticPumpBlockEntity pump(ServerLevel level) { return (PeristalticPumpBlockEntity) level.getBlockEntity(VAT.relative(inlet)); }
    private LeadAcidAccumulatorBlockEntity cell(ServerLevel level) { return (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(VAT.relative(flow, 4)); }

    private static void put(ServerLevel level, BlockPos pos, Block block, Direction front) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, front);
        if (state.hasProperty(BlockStateProperties.AXIS)) state = state.setValue(BlockStateProperties.AXIS, front.getAxis());
        level.setBlockAndUpdate(pos, state);
    }
    private static void film(ServerPlayer player, BlockPos site, double distance, float yaw, float pitch, double height) {
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        SupplyLinePreview.camera(player, site, distance, yaw, pitch, height);
    }
    private static Direction side(ServerLevel level, BlockPos pos, BiofuelMachineBlock.Port port) {
        for (var face : Direction.values()) if (BiofuelMachineBlock.port(level.getBlockState(pos), face) == port) return face;
        throw new AssertionError("no " + port);
    }
    /** Lays tubes in order. The first pulls from the machine behind it, the last pushes into the machine ahead. */
    private static void tubes(ServerLevel level, Direction from, Direction to, BlockPos... line) {
        for (var pos : line) level.setBlockAndUpdate(pos, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
        for (int i = 0; i < line.length; i++) {
            var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(line[i]);
            for (var face : Direction.values()) {
                var next = line[i].relative(face);
                boolean joined = i > 0 && next.equals(line[i - 1]) || i + 1 < line.length && next.equals(line[i + 1]);
                if (i == 0 && face == from) tube.connectionModes().set(face, ConnectionMode.PULL);
                else if (i == line.length - 1 && face == to) tube.connectionModes().set(face, ConnectionMode.PUSH);
                else if (!joined) tube.connectionModes().set(face, ConnectionMode.NONE);
            }
            tube.connectionChanged();
        }
    }
    private static int crops(ServerLevel level, Predicate<net.minecraft.world.level.block.state.BlockState> test) {
        int count = 0;
        for (var pos : BlockPos.betweenClosed(HUB.offset(-4, 0, -4), HUB.offset(4, 0, 4))) if (test.test(level.getBlockState(pos))) count++;
        return count;
    }

    private void build(ServerPlayer player, ServerLevel level) {
        for (var pos : BlockPos.betweenClosed(HUB.offset(-10, -3, -9), HUB.offset(10, -1, 11))) {
            boolean field = Math.abs(pos.getX() - HUB.getX()) <= 4 && Math.abs(pos.getZ() - HUB.getZ()) <= 4;
            level.setBlock(pos, (pos.getY() < HUB.getY() - 1 ? Blocks.DIRT : field ? Blocks.FARMLAND : Blocks.GRASS_BLOCK).defaultBlockState(), 2);
        }
        level.setBlockAndUpdate(HUB.offset(0, -1, -2), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(HUB.offset(0, -1, 2), Blocks.WATER.defaultBlockState());
        put(level, HUB, ModBlocks.MECHANICAL_HARVESTER.get(), Direction.SOUTH);
        for (int z = 1; z <= 5; z++) put(level, HUB.north(z), ModBlocks.MECHANICAL_SHAFT_BLOCK.get(), Direction.NORTH);
        put(level, HUB.north(6), ModBlocks.WIND_TURBINE.get(), Direction.EAST);
        put(level, VAT, ModBlocks.BIOMASS_VAT.get(), Direction.NORTH);
        flow = side(level, VAT, BiofuelMachineBlock.Port.FUEL_OUT);
        inlet = side(level, VAT, BiofuelMachineBlock.Port.WATER_IN);
        var well = VAT.relative(inlet).below();
        for (var pos : new BlockPos[] { well, well.relative(inlet), well.north(), well.relative(inlet).north() })
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        put(level, VAT.relative(inlet), ModBlocks.PERISTALTIC_PUMP.get(), inlet.getOpposite());
        put(level, VAT.relative(flow), ModBlocks.GLASS_PIPE.get(), Direction.NORTH);
        put(level, VAT.relative(flow, 2), ModBlocks.BIOFUEL_GENERATOR.get(), Direction.NORTH);
        put(level, VAT.relative(flow, 4), ModBlocks.LEAD_ACID_ACCUMULATOR.get(), Direction.NORTH);
        var cable = ModBlocks.COPPER_BUSBAR.get();
        for (int i = 3; i >= -1; i--) level.setBlockAndUpdate(VAT.relative(flow, i).south(), cable.defaultBlockState());
        level.setBlockAndUpdate(VAT.relative(flow, 3), cable.defaultBlockState());
        for (int i = 3; i >= -1; i--) {
            var pos = VAT.relative(flow, i).south();
            level.setBlock(pos, CopperCableBlock.computeState(level, pos, level.getBlockState(pos)), Block.UPDATE_ALL);
        }
        var node = VAT.relative(flow, 3);
        level.setBlock(node, CopperCableBlock.computeState(level, node, level.getBlockState(node)), Block.UPDATE_ALL);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(VAT.relative(flow));
        pipe.connectionModes().set(flow.getOpposite(), ConnectionMode.PULL);
        pipe.connectionChanged();
        // The harvest leaves over the ground. The residue goes home below it.
        tubes(level, Direction.NORTH, Direction.DOWN, HUB.south(1), HUB.south(2), HUB.south(3), HUB.south(4), HUB.south(5),
                HUB.south(5).above(), HUB.south(6).above(), VAT.above());
        home.add(HUB.south(6)); home.add(HUB.offset(0, -1, 6));
        for (int z = 6; z >= 0; z--) home.add(HUB.offset(0, -2, z));
        home.add(HUB.below());
        tubes(level, Direction.SOUTH, Direction.UP, home.toArray(BlockPos[]::new));
        Block[] kinds = { Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS };
        for (var pos : BlockPos.betweenClosed(HUB.offset(-4, 0, -4), HUB.offset(4, 0, 4))) {
            if (!level.getBlockState(pos).isAir()) continue;
            level.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7), 2);
            int x = pos.getX() - HUB.getX(), z = pos.getZ() - HUB.getZ();
            var crop = (CropBlock) kinds[(x > 0 ? 1 : 0) + (z > 0 ? 2 : 0)];
            level.setBlock(pos, crop.getStateForAge(Math.floorMod(x * 5 + z * 3, crop.getMaxAge() + 1)), 2);
        }
        farm(level).assign(player);
        // The first litre of water needs a charge. The balance below repays it.
        pump(level).receiveEnergy(32);
        plants = crops(level, state -> state.is(MechanicalScytheItem.CROPS));
        check(plants == 72, "planted " + plants);
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case BUILD -> {
                build(player, level);
                // The irrigation water touches the tubes below it. No block of the workshop may be washed away.
                for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                    if (!"quantumindustries".equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getNamespace())) continue;
                    for (var state : block.getStateDefinition().getPossibleStates()) check(state.blocksMotion(), "water removes " + state);
                }
                level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 3 * GROWTH, level.getServer());
                film(player, HUB, 11, 205, 30, 1);
            }
            case FIELD -> film(player, HUB, 9.5, 215, 34, .4);
            case MACHINE -> film(player, HUB, 2.6, 150, 24, .7);
            case CORNER -> film(player, HUB.offset(3, 0, 3), 4.2, 320, 22, .8);
            case LINE -> film(player, VAT.relative(flow), 5.2, 12, 26, .5);
            case LOOP -> film(player, HUB.south(2), 13, 25, 33, .5);
            case FULL -> {
                // A closed outlet fills the store. Nothing may be lost once it is full.
                var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(HUB.south(1));
                tube.connectionModes().set(Direction.NORTH, ConnectionMode.NONE);
                tube.connectionChanged();
                for (int i = 0; i < HarvesterBlockEntity.SLOTS + 1; i++) {
                    var port = farm(level).port(Direction.EAST);
                    check(port.getAmountAsLong(i) >= 0, "port");
                }
                for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
                    var pos = HUB.offset(x, 0, z);
                    if (level.getBlockState(pos).getBlock() instanceof CropBlock crop) level.setBlock(pos, crop.getStateForAge(crop.getMaxAge()), 2);
                }
                film(player, HUB, 5, 150, 30, .7);
            }
            case RESUME -> {
                player.setGameMode(GameType.SURVIVAL);
                CabinetPreview.stand(player, HUB);
                click(player, HUB);
                check(farm(level).product().isEmpty() || farm(level).turning(), "one click empties the store");
                film(player, HUB, 5, 150, 30, .7);
            }
            case STOPPED -> {
                level.setBlockAndUpdate(HUB.north(3), Blocks.AIR.defaultBlockState());
                film(player, HUB, 6, 25, 28, .6);
            }
            case ITEM -> {
                level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 3, level.getServer());
                player.getInventory().clearContent();
                player.setGameMode(GameType.SURVIVAL);
                int slot = 0;
                for (var item : new net.minecraft.world.level.ItemLike[] { ModItems.MECHANICAL_HARVESTER, ModItems.STONE_MILL,
                        ModItems.WIND_TURBINE, ModItems.BIOMASS_VAT, ModItems.ORGANIC_RESIDUE, ModItems.ROTATION_GOVERNOR })
                    player.getInventory().setItem(slot++, new ItemStack(item));
            }
        }
    }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        player.setHealth(player.getMaxHealth());
        var farm = farm(level);
        if (view == View.FIELD && age == 190) check(farm.turning() && farm.statusState() == MachineStatusInspectable.State.WORKING,
                "wind does not turn the arm: " + farm.rpm() + " rpm");
        if (view == View.LOOP) {
            if (age == 0) {
                cutBefore = pump(level).energy();
                stored = cell(level).energy();
                reaped = returned = 0;
                lastResidue = farm.residue();
            }
            if (farm.residue() > lastResidue) returned += farm.residue() - lastResidue;
            lastResidue = farm.residue();
            if (age % 400 == 399) {
                System.out.printf("FARM t=%d arm=%.0f rpm=%.1f seen=%d cut=%d store=%s vat=%d/%d mB residue=%d engine=%d FE cell=%d FE pump=%d FE%n",
                        age + 1, farm.heading(), farm.rpm(), farm.lastPlants(), farm.lastCut(), farm.product(), vat(level).biomassCount(),
                        vat(level).storedFluid(), farm.residue(), engine(level).energy(), cell(level).energy(), pump(level).energy());
            }
            if (farm.heading() < lastHeading) reaped += farm.lastCut();
            lastHeading = farm.heading();
            if (age == SPAN) {
                for (var pos : home) check(level.getBlockState(pos).is(ModBlocks.PNEUMATIC_TUBE.get()), "tube lost at " + pos);
                pumped = pump(level).energy() - cutBefore;
                stored = cell(level).energy() - stored;
                System.out.printf("FARM balance cell=%d pump=%d plants=%d residue=%d%n", stored, pumped, reaped, returned);
                check(crops(level, state -> state.is(MechanicalScytheItem.CROPS)) == plants, "a plant was lost");
                check(farm.lastPlants() == plants, "the arm sees " + farm.lastPlants() + " of " + plants);
                check(reaped > 0 && returned > 0, "no harvest or no residue");
                check(stored > PRIMING && pump(level).energy() > 0, "the loop does not pay for itself: " + stored);
            }
        }
        if (view == View.FULL && age == 150) fillAndCheck(level, farm);
        if (view == View.RESUME && age == 150) check(farm.turning(), "still stopped after emptying");
        if (view == View.STOPPED && age == 390) check(!farm.turning() && Math.abs(farm.rpm()) < 1, "turning without a shaft " + farm.rpm());
    }

    /** Fills the store by hand and checks that a full machine leaves the ripe crop standing. */
    private void fillAndCheck(ServerLevel level, HarvesterBlockEntity farm) {
        var tag = farm.saveWithFullMetadata(level.registryAccess());
        var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (int i = 0; i < HarvesterBlockEntity.SLOTS; i++)
            tag.put("slot_" + i, ItemStack.CODEC.encodeStart(ops, new ItemStack(Items.WHEAT, 64)).getOrThrow());
        farm.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag));
        int ripe = crops(level, MechanicalScytheItem::canHarvest);
        for (int i = 0; i < 40; i++) farm.tick();
        check(ripe > 0 && crops(level, MechanicalScytheItem::canHarvest) >= ripe, "a full store destroyed crops");
        check(farm.port(Direction.EAST).getAmountAsLong(1) == 64, "store changed");
    }

    @Override protected boolean interact(View view, Minecraft game) {
        if (view != View.ITEM) return true;
        if (!(game.screen instanceof InventoryScreen)) game.setScreen(new InventoryScreen(game.player));
        return true;
    }
}
