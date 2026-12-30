package br.com.quantumindustries.logistics;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.PeristalticPumpBlock;
import br.com.quantumindustries.block.entity.*;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.FluidTransfer;
import br.com.quantumindustries.research.WorldResearchData;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

@EventBusSubscriber(modid = "quantumindustries")
public final class ConnectionVerification {
    private static final BlockPos ITEMS = new BlockPos(4, 100, 4);
    private static final BlockPos FLUID = new BlockPos(4, 100, 8);
    private static final BlockPos ENERGY = new BlockPos(4, 100, 12);
    private static ServerLevel level;
    private static FakePlayer player;
    private static int checks, ticks;
    private static boolean active, restart;

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) throw new AssertionError(label);
    }

    @SubscribeEvent public static void start(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.verifyConnections")) return;
        level = event.getServer().overworld();
        level.setChunkForced(0, 0, true);
        player = new FakePlayer(level, new GameProfile(UUID.fromString("fe21d04c-127c-4dab-a6d9-c9df7f67e5e8"), "ConnectionsQA"));
        player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CONFIGURATION_WRENCH.get()));
        WorldResearchData.get(level).unlockAll(player);
        restart = Files.exists(Path.of("../restart-ready.txt"));
        try {
            if (restart) {
                VoltaicPileVerification.verifyRestart(level);
                checks += BiofuelVerification.verifyRestart(level);
                check(smartSmelter().automationAuthorized(), "smelter authorization survives full server restart");
                check(conduit(ITEMS.east(2)).connectionMode(Direction.EAST) == ConnectionMode.NONE, "item exit mode survives full server restart");
                check(tube(2).packet().getCount() == 1, "item packet survives full server restart");
                check(pipe(2).storedFluid() == 200, "fluid survives full server restart");
                check(conduit(FLUID.east(2)).connectionMode(Direction.EAST) == ConnectionMode.NONE, "fluid exit mode survives full server restart");
                check(conduit(ENERGY.east(2)).connectionMode(Direction.EAST) == ConnectionMode.NONE, "energy exit mode survives full server restart");
            } else {
                verifyItemBranches();
                verifyEjector();
                verifyInputLimits(false);
                setup();
                verifyGravityAndPressure();
                verifyPumpBottomIntake();
                verifyLargeMachines();
                verifyBatteryFront();
                verifyLongPressurizedLines();
                verifySubmersiblePump();
                verifyPumpWithMotor();
                setupPiezo();
                verifyWrenchAndCapabilities();
                verifyInstrumentalAnalysis();
                verifyProcessingAuthorization();
                verifyLossBudget();
                VoltaicPileVerification.verify(level, player);
                checks += BiofuelVerification.verify(level);
                VoltaicPileVerification.prepareChunkReload(level);
                verifySharedEnergyLimits();
                verifyTubeRouting();
                setupSmartSmelter();
            }
            active = true;
        } catch (Throwable error) { finish(error); }
    }

    private static ConfigurableConduit conduit(BlockPos pos) { return (ConfigurableConduit) level.getBlockEntity(pos); }
    private static PneumaticTubeBlockEntity tube(int offset) { return (PneumaticTubeBlockEntity) level.getBlockEntity(ITEMS.east(offset)); }
    private static FluidPipeBlockEntity pipe(int offset) { return (FluidPipeBlockEntity) level.getBlockEntity(FLUID.east(offset)); }
    private static ChestBlockEntity chest(int offset) { return (ChestBlockEntity) level.getBlockEntity(ITEMS.east(offset)); }
    private static SettlingVatBlockEntity vat(int offset) { return (SettlingVatBlockEntity) level.getBlockEntity(FLUID.east(offset)); }
    private static EnergyInspectable energy(int offset) { return (EnergyInspectable) level.getBlockEntity(ENERGY.east(offset)); }

    private static void mode(BlockPos pos, Direction side, ConnectionMode mode) {
        var conduit = conduit(pos);
        conduit.connectionModes().set(side, mode);
        conduit.connectionChanged();
    }

    private static void configureLine(BlockPos origin) {
        for (int offset = 1; offset <= 2; offset++) {
            for (Direction side : Direction.values()) mode(origin.east(offset), side, ConnectionMode.NONE);
            mode(origin.east(offset), Direction.WEST, ConnectionMode.PULL);
            mode(origin.east(offset), Direction.EAST, ConnectionMode.PUSH);
        }
    }

    private static void fillVat(int offset, int amount) {
        try (var transaction = Transaction.openRoot()) {
            check(vat(offset).tank().insert(FluidResource.of(Fluids.WATER), amount, transaction) == amount, "stage real water");
            transaction.commit();
        }
    }

    private static PneumaticTubeBlockEntity placeTube(BlockPos pos) {
        level.setBlock(pos, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), 3);
        return (PneumaticTubeBlockEntity) level.getBlockEntity(pos);
    }

    private static final BlockPos BRANCH = new BlockPos(5, 127, 5);
    private static final BlockPos RING = new BlockPos(10, 127, 5);
    private static boolean sawFirstHop;

    private static void verifyItemBranches() {
        BlockPos origin = BRANCH;
        var root = placeTube(origin);
        placeTube(origin.below());
        placeTube(origin.above());
        placeTube(origin.east());
        level.setBlock(origin.above(2), Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(origin.east(2), Blocks.CHEST.defaultBlockState(), 3);
        var full = (ChestBlockEntity) level.getBlockEntity(origin.above(2));
        for (int i = 0; i < full.getContainerSize(); i++) full.setItem(i, new ItemStack(Items.STONE, 64));
        var packet = new ItemStack(Items.IRON_INGOT, 3);
        check(!ItemRouting.hasAcceptingRoute(level, origin.above(), Direction.DOWN, packet),
                "full chest is not an accepting endpoint");
        check(root.accept(packet, Direction.WEST) && packet.isEmpty(), "one packet enters the fork");

        // A cycle through the inlet must not become its own destination.
        BlockPos ring = RING;
        var first = placeTube(ring);
        placeTube(ring.east());
        placeTube(ring.east().south());
        placeTube(ring.south());
        var test = new ItemStack(Items.GOLD_INGOT);
        check(!ItemRouting.hasAcceptingRoute(level, ring, Direction.WEST, test), "closed tube ring rejects new packets");
        check(first.accept(test, Direction.WEST), "stage existing packet before a route appears");
    }

    // Transfers use game time to prevent a packet crossing two tubes in the same tick.
    private static void checkItemBranches() {
        int hop = PneumaticTubeBlockEntity.HOP_TICKS;
        if (!sawFirstHop && ticks <= 4 * hop) {
            var root = (PneumaticTubeBlockEntity) level.getBlockEntity(BRANCH);
            var blind = (PneumaticTubeBlockEntity) level.getBlockEntity(BRANCH.below());
            var fullPath = (PneumaticTubeBlockEntity) level.getBlockEntity(BRANCH.above());
            var freePath = (PneumaticTubeBlockEntity) level.getBlockEntity(BRANCH.east());
            check(blind.packet().isEmpty() && fullPath.packet().isEmpty(),
                    "a real inventory outranks a blind branch and a full inventory");
            check(root.packet().getCount() + freePath.packet().getCount() == 3, "first hop conserves all three ingots");
            check(((ChestBlockEntity) level.getBlockEntity(BRANCH.east(2))).isEmpty(), "routing does not skip a physical tube");
            sawFirstHop = freePath.packet().getCount() == 3;
        }
        if (ticks == 4 * hop) {
            check(sawFirstHop, "a packet must be observed in the free tube before delivery");
            var dest = (ChestBlockEntity) level.getBlockEntity(BRANCH.east(2));
            var freePath = (PneumaticTubeBlockEntity) level.getBlockEntity(BRANCH.east());
            check(dest.getItem(0).getCount() == 3 && freePath.packet().isEmpty(), "branch delivers exactly once");
            var first = (PneumaticTubeBlockEntity) level.getBlockEntity(RING);
            check(first.destinationBlocked() && first.packet().getCount() == 1, "ring holds in-flight material without cycling");
            level.setBlock(RING.east(2), Blocks.CHEST.defaultBlockState(), 3);
        }
        if (ticks == 9 * hop) {
            check(((ChestBlockEntity) level.getBlockEntity(RING.east(2))).getItem(0).getCount() == 1,
                    "ring resumes after a destination appears");
        }
    }

    private static void verifyEjector() {
        BlockPos pos = new BlockPos(5, 127, 10);
        level.setBlock(pos, ModBlocks.BELLOWS_EJECTOR.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), 3);
        level.setBlock(pos.west(), ModBlocks.ELECTRIC_SAWMILL.get().defaultBlockState(), 3);
        var machine = (ElectricSawmillBlockEntity) level.getBlockEntity(pos.west());
        var ejector = (BellowsEjectorBlockEntity) level.getBlockEntity(pos);
        var tube = placeTube(pos.east());
        level.setBlock(pos.east(2), Blocks.CHEST.defaultBlockState(), 3);
        machine.inventory().setItem(4, new ItemStack(Items.OAK_PLANKS, 8));
        mode(pos.east(), Direction.WEST, ConnectionMode.NONE);
        check(ejector.receiveEnergy(10) == 10 && !ejector.pulse(2, true), "closed entry rejects powered pulse");
        check(machine.inventory().getItem(4).getCount() == 8 && tube.packet().isEmpty() && ejector.energy() == 10,
                "refused ejection preserves machine output and power");
        mode(pos.east(), Direction.WEST, ConnectionMode.PULL);
        check(ejector.pulse(2, true) && machine.inventory().getItem(4).getCount() == 6
                && tube.packet().getCount() == 2 && ejector.energy() == 0, "reopened ejector pays for exactly one pulse");
    }

    private static void verifyInputLimits(boolean nextTick) {
        var machines = new net.minecraft.world.level.block.Block[]{
                ModBlocks.ELECTROMECHANICAL_PRESS.get(), ModBlocks.WIRE_DRAWING_BENCH.get(),
                ModBlocks.ELECTRIC_ALLOY_SMELTER.get(), ModBlocks.PERISTALTIC_PUMP.get(), ModBlocks.BELLOWS_EJECTOR.get()};
        int[] limits = {48, 32, 64, 32, 32};
        for (int i = 0; i < machines.length; i++) {
            var pos = new BlockPos(2 + 2 * i, 131, 6);
            if (!nextTick) level.setBlock(pos, machines[i].defaultBlockState(), 3);
            var entity = level.getBlockEntity(pos);
            var machine = (EnergyInspectable) entity;
            int limit = limits[i];
            if (nextTick) {
                check(machine.receiveEnergy(limit + 1) == limit, "budget resets on next tick " + machines[i]);
                continue;
            }
            var port = switch (entity) {
                case ElectromechanicalPressBlockEntity press -> press.energyPort();
                case WireDrawingBenchBlockEntity bench -> bench.energyPort();
                case ElectricAlloySmelterBlockEntity smelter -> smelter.energyPort();
                case PeristalticPumpBlockEntity pump -> pump.energyPort();
                case BellowsEjectorBlockEntity ejector -> ejector.energyPort();
                default -> throw new AssertionError("missing energy port " + entity);
            };
            check(machine.receiveEnergy(7) == 7, "first direct offer " + machines[i]);
            try (var tx = Transaction.openRoot()) {
                check(port.insert(128, tx) == limit - 7, "simulation shares input budget " + machines[i]);
            }
            check(machine.energy() == 7, "aborted simulation did not insert " + machines[i]);
            try (var tx = Transaction.openRoot()) {
                check(port.insert(128, tx) == limit - 7, "rollback restores input budget " + machines[i]);
                tx.commit();
            }
            check(machine.receiveEnergy(1) == 0 && machine.energy() == limit, "one allowance per device and tick " + machines[i]);
        }
    }

    private static void setup() {
        for (BlockPos origin : new BlockPos[]{ITEMS, FLUID, ENERGY}) {
            for (int x = 0; x <= 3; x++) level.setBlock(origin.east(x), Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(ITEMS, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(ITEMS.east(3), Blocks.CHEST.defaultBlockState(), 3);
        for (int x = 1; x <= 2; x++) level.setBlock(ITEMS.east(x), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), 3);
        chest(0).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        level.setBlock(FLUID, ModBlocks.SETTLING_VAT.get().defaultBlockState(), 3);
        level.setBlock(FLUID.east(3), ModBlocks.SETTLING_VAT.get().defaultBlockState(), 3);
        level.setBlock(FLUID.east(), ModBlocks.FLUID_PIPE.get().defaultBlockState(), 3);
        level.setBlock(FLUID.east(2), ModBlocks.GLASS_PIPE.get().defaultBlockState(), 3);
        fillVat(0, 1000);
        level.setBlock(ENERGY, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(), 3);
        for (int x = 1; x <= 2; x++) level.setBlock(ENERGY.east(x), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState(), 3);
        level.setBlock(ENERGY.east(3), ModBlocks.ELECTROMECHANICAL_PRESS.get().defaultBlockState(), 3);
        check(energy(0).receiveEnergy(128) == 128, "stage real FE");
        configureLine(ITEMS);
        configureLine(FLUID);
        configureLine(ENERGY);
        for (BlockPos origin : new BlockPos[]{ITEMS, FLUID, ENERGY}) mode(origin.east(2), Direction.EAST, ConnectionMode.NONE);
    }

    private static void click(BlockPos pos, Direction side, boolean reset) {
        player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
        player.setShiftKeyDown(reset);
        Vec3 hit = Vec3.atCenterOf(pos).add(side.getStepX() * .49, side.getStepY() * .49, side.getStepZ() * .49);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, side, pos, false));
        ModItems.CONFIGURATION_WRENCH.get().useOn(context);
        player.setShiftKeyDown(false);
    }

    private static void verifyWrenchAndCapabilities() {
        BlockPos pos = FLUID.east();
        click(pos, Direction.UP, true);
        check(conduit(pos).connectionMode(Direction.UP) == ConnectionMode.AUTO, "Shift wrench restores automatic");
        click(pos, Direction.UP, false);
        check(conduit(pos).connectionMode(Direction.UP) == ConnectionMode.PULL, "wrench selects the upper endpoint");
        click(pos, Direction.UP, false);
        check(conduit(pos).connectionMode(Direction.UP) == ConnectionMode.PUSH, "wrench cycles pull to push");
        click(pos, Direction.UP, false);
        check(conduit(pos).connectionMode(Direction.UP) == ConnectionMode.NONE, "wrench cycles push to none");
        check(conduit(pos).connectionMode(Direction.WEST) == ConnectionMode.PULL, "configuring one face preserves another");
        var cached = FluidTransfer.handler(level, pos, Direction.UP);
        try (var transaction = Transaction.openRoot()) {
            check(cached.insert(FluidResource.of(Fluids.WATER), 50, transaction) == 0, "disabled fluid side rejects insertion");
        }
        mode(pos, Direction.UP, ConnectionMode.PULL);
        try (var transaction = Transaction.openRoot()) {
            check(cached.insert(FluidResource.of(Fluids.WATER), 50, transaction) == 50, "cached capability observes mode changes");
            check(cached.extract(FluidResource.of(Fluids.WATER), 50, transaction) == 0, "pull side rejects extraction");
        }
        check(pipe(1).storedFluid() == 0, "rolled-back probe creates no fluid");
        mode(pos, Direction.UP, ConnectionMode.NONE);
        var saved = pipe(1).saveWithoutMetadata(level.registryAccess());
        saved.remove("connection_modes");
        var legacy = new FluidPipeBlockEntity(pos, pipe(1).getBlockState());
        legacy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        for (Direction side : Direction.values()) check(legacy.connectionMode(side) == ConnectionMode.AUTO, "legacy ports default to automatic");
        check(ConnectionTarget.face(pos, Vec3.atCenterOf(pos).add(.48, 0, .15), Direction.NORTH) == Direction.EAST,
                "side-wall hits and goggles identify the same arm");
        var rejected = new ItemStack(Items.IRON_INGOT);
        check(!tube(1).accept(rejected, Direction.EAST) && rejected.getCount() == 1, "push-only item side rejects insertion without consuming the packet");
    }

    private static void verifyGravityAndPressure() {
        var pos = new BlockPos(11, 100, 4);
        level.setBlock(pos, ModBlocks.FLUID_PIPE.get().defaultBlockState(), 3);
        level.setBlock(pos.above(), ModBlocks.GLASS_PIPE.get().defaultBlockState(), 3);
        for (Direction side : Direction.values()) {
            mode(pos, side, ConnectionMode.NONE);
            mode(pos.above(), side, ConnectionMode.NONE);
        }
        mode(pos, Direction.UP, ConnectionMode.PUSH);
        mode(pos.above(), Direction.DOWN, ConnectionMode.PULL);
        var lower = (FluidPipeBlockEntity) level.getBlockEntity(pos);
        var upper = (FluidPipeBlockEntity) level.getBlockEntity(pos.above());
        try (var transaction = Transaction.openRoot()) {
            check(lower.tank().insert(FluidResource.of(Fluids.WATER), 50, transaction) == 50, "stage pressure fixture");
            transaction.commit();
        }
        lower.tick();
        upper.tick();
        check(upper.storedFluid() == 0, "push mode still requires pressure for uphill flow");
        lower.pressurize(20, FluidPipeBlockEntity.MAX_RATE, Direction.DOWN);
        lower.tick();
        check(upper.storedFluid() == 50, "pressurized pipe can push uphill through an input port");
        check(lower.storedFluid() + upper.storedFluid() == 50, "pressure creates no fluid");
    }

    private static void verifySubmersiblePump() {
        var pos = new BlockPos(11, 100, 10);
        var block = ModBlocks.SUBMERSIBLE_PUMP.get().defaultBlockState();
        var wet = net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;
        for (int y : new int[] {1, 2}) level.setBlock(pos.above(y), ModBlocks.GLASS_PIPE.get().defaultBlockState(), 3);
        level.setBlock(pos.above(3), ModBlocks.SETTLING_VAT.get().defaultBlockState(), 3);
        level.setBlock(pos, block, 3);
        var pump = (SubmersiblePumpBlockEntity) level.getBlockEntity(pos);
        check(pump.receiveEnergy(65) == 64, "submersible pump accepts 64 FE per tick");
        pump.tick();
        check(pump.status() == SubmersiblePumpBlockEntity.Status.DRY && pump.energy() == 64, "out of the water it stops without cost");
        level.setBlock(pos, block.setValue(wet, true), 3);
        pump.tick();
        check(pump.status() == SubmersiblePumpBlockEntity.Status.SHALLOW && pump.energy() == 64, "a lone source is not drained");
        for (var side : new Direction[] {Direction.WEST, Direction.NORTH}) level.setBlock(pos.relative(side), Blocks.WATER.defaultBlockState(), 3);
        check(level.getCapability(Capabilities.Energy.BLOCK, pos, Direction.UP) == null
                && level.getCapability(Capabilities.Energy.BLOCK, pos, Direction.DOWN) != null, "the outlet face takes no cable");
        check(br.com.quantumindustries.block.FluidPipeBlock.end(level.getBlockState(pos.above()), Direction.DOWN)
                != br.com.quantumindustries.block.FluidPipeBlock.End.CLOSED, "pipe visibly connects to the outlet");
        var vat = (SettlingVatBlockEntity) level.getBlockEntity(pos.above(3));
        for (int i = 0; i < 16; i++) {
            pump.tick();
            pipeAt(pos.above(1)).tick();
            pipeAt(pos.above(2)).tick();
        }
        int inPipes = pipeAt(pos.above(1)).storedFluid() + pipeAt(pos.above(2)).storedFluid();
        check(pump.energy() == 0 && vat.storedFluid() + inPipes == 3200, "200 mB for 4 FE in each tick: " + vat.storedFluid() + " + " + inPipes);
        check(vat.storedFluid() >= 3000, "the line carries the whole flow: " + vat.storedFluid());
        check(level.getFluidState(pos.west()).isSource() && level.getFluidState(pos).isSource(), "the water stays in place");
        pump.tick();
        check(pump.status() == SubmersiblePumpBlockEntity.Status.IDLE && vat.storedFluid() + inPipes == 3200, "no power, no flow");
        for (var cell : new BlockPos[] {pos.above(3), pos.above(2), pos.above(1), pos, pos.west(), pos.north()})
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
    }

    private static void verifyPumpWithMotor() {
        var pos = new BlockPos(11, 100, 10);
        var motorAt = pos.east();
        var block = ModBlocks.PERISTALTIC_PUMP.get();
        var state = block.defaultBlockState().setValue(PeristalticPumpBlock.FORMED, true)
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        level.setBlock(pos, state, 3);
        block.setPlacedBy(level, pos, state, player, net.minecraft.world.item.ItemStack.EMPTY);
        check(level.getBlockEntity(motorAt) instanceof PumpMotorBlockEntity, "the motor takes the block in front");
        var pump = (PeristalticPumpBlockEntity) level.getBlockEntity(pos);
        for (var side : Direction.values()) {
            check(level.getCapability(Capabilities.Energy.BLOCK, pos, side) == null, "no cable on the casing " + side);
            check((level.getCapability(Capabilities.Energy.BLOCK, motorAt, side) != null) == (side != Direction.WEST), "cable on the motor " + side);
        }
        try (var tx = Transaction.openRoot()) {
            check(level.getCapability(Capabilities.Energy.BLOCK, motorAt, Direction.UP).insert(100, tx) == 32, "the motor feeds the pump");
            tx.commit();
        }
        check(pump.energy() == 32, "one battery for the two blocks");
        for (var side : new Direction[] {Direction.WEST, Direction.NORTH}) level.setBlock(pos.below().relative(side), Blocks.WATER.defaultBlockState(), 3);
        level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(), 3);
        check(!pump.pump(true) && pump.energy() == 32, "it waits for a pipe on top");
        level.setBlock(pos.above(), ModBlocks.SETTLING_VAT.get().defaultBlockState(), 3);
        check(pump.pump(true) && ((SettlingVatBlockEntity) level.getBlockEntity(pos.above())).storedFluid() == 50 && pump.energy() == 31, "it pushes up");
        var front = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        level.setBlock(pos.south(), Blocks.STONE.defaultBlockState(), 3);
        var turned = PeristalticPumpBlock.turn(level, motorAt, level.getBlockState(motorAt), false);
        check(turned != null && turned.getValue(front) == Direction.WEST && level.getBlockState(pos) == turned
                && level.getBlockEntity(pos) == pump && pump.energy() == 31 && level.getBlockState(motorAt).isAir()
                && level.getBlockEntity(pos.west()) instanceof PumpMotorBlockEntity half && half.pump() == pump,
                "the wrench turns both halves and skips the blocked side");
        for (var side : new Direction[] {Direction.EAST, Direction.NORTH}) level.setBlock(pos.relative(side), Blocks.STONE.defaultBlockState(), 3);
        check(PeristalticPumpBlock.turn(level, pos, turned, false) == null && level.getBlockState(pos) == turned, "no room, no turn");
        level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 3);
        for (var side : new Direction[] {Direction.EAST, Direction.NORTH, Direction.SOUTH}) level.setBlock(pos.relative(side), Blocks.AIR.defaultBlockState(), 3);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4))
                .forEach(net.minecraft.world.entity.Entity::discard);
        for (boolean motorFirst : new boolean[] {true, false}) {
            level.setBlock(pos, state, 3);
            block.setPlacedBy(level, pos, state, player, net.minecraft.world.item.ItemStack.EMPTY);
            level.destroyBlock(motorFirst ? motorAt : pos, true);
            var area = new net.minecraft.world.phys.AABB(pos).inflate(4);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area,
                    drop -> drop.getItem().is(block.asItem()));
            check(level.getBlockState(pos).isAir() && level.getBlockState(motorAt).isAir(), "both halves go together, motor first " + motorFirst);
            check(drops.stream().mapToInt(drop -> drop.getItem().getCount()).sum() == 1, "one pump drops, motor first " + motorFirst + ": " + drops.size());
            drops.forEach(net.minecraft.world.entity.Entity::discard);
        }
        for (var cell : new BlockPos[] {pos.above(), pos.below(), pos.below().west(), pos.below().north()})
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
    }

    /** The drawers of the battery take no cable. The wrench moves the closed side. */
    private static void verifyBatteryFront() {
        var pos = new BlockPos(8, 110, 8);
        var front = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        level.setBlock(pos, ModBlocks.GRID_BATTERY.get().defaultBlockState().setValue(front, Direction.NORTH), 3);
        var battery = (br.com.quantumindustries.block.entity.GridBatteryBlockEntity) level.getBlockEntity(pos);
        battery.restore(1_000_000);
        for (var closed : new Direction[] {Direction.NORTH, Direction.EAST}) {
            check(level.getBlockState(pos).getValue(front) == closed, "battery looks " + level.getBlockState(pos).getValue(front));
            for (var side : Direction.values()) {
                boolean open = side != closed;
                check((level.getCapability(Capabilities.Energy.BLOCK, pos, side) != null) == open, "battery port " + side + " closed " + closed);
                var cable = pos.relative(side);
                level.setBlock(cable, br.com.quantumindustries.block.CopperCableBlock.computeState(level, cable, ModBlocks.COPPER_BUSBAR.get().defaultBlockState()), 3);
                var end = cable.relative(side);
                level.setBlock(end, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(), 3);
                level.setBlock(cable, br.com.quantumindustries.block.CopperCableBlock.computeState(level, cable, level.getBlockState(cable)), 3);
                check((br.com.quantumindustries.energy.CableNetwork.transfer(level, pos, battery::energy, battery::extractEnergy, 16, target -> true) > 0) == open,
                        "battery sends through " + side + " closed " + closed);
                level.setBlock(end, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(cable, Blocks.AIR.defaultBlockState(), 3);
            }
            if (closed == Direction.NORTH) {
                click(pos, Direction.UP, false);
                check(level.getBlockEntity(pos) == battery && battery.energy() > 0, "the charge stays in the turn");
            }
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    /** The wrench turns a large machine from any of its blocks, and a player in creative takes it away without drops. */
    private static void verifyLargeMachines() {
        var pos = new BlockPos(8, 110, 8);
        var front = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        for (var block : new net.minecraft.world.level.block.Block[] {ModBlocks.FILLING_PUMP.get(), ModBlocks.HYDRO_TURBINE.get(), ModBlocks.HYDRO_GENERATOR.get()}) {
            var machine = (br.com.quantumindustries.block.MultiCell) block;
            var state = block.defaultBlockState().setValue(
                    (net.minecraft.world.level.block.state.properties.BooleanProperty) block.getStateDefinition().getProperty("formed"), true);
            level.setBlock(pos, state, 3);
            block.setPlacedBy(level, pos, state, player, ItemStack.EMPTY);
            var entity = level.getBlockEntity(pos);
            var cells = machine.cells(pos, state);
            var corner = cells.getLast();
            check(cells.size() == (block == ModBlocks.FILLING_PUMP.get() ? 2 : 9), block + " cells " + cells.size());
            for (var cell : cells) check(level.getBlockState(cell).is(block)
                    && br.com.quantumindustries.block.entity.MachinePartBlockEntity.target(level, cell).equals(pos), block + " has no part at " + cell);
            if (state.hasProperty(front)) {
                click(corner, Direction.UP, false);
                for (var cell : cells) check(level.getBlockState(cell).is(block) && level.getBlockState(cell).getValue(front) == Direction.EAST, block + " did not turn at " + cell);
                check(level.getBlockEntity(pos) == entity, block + " lost its data in the turn");
            }
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
            player.setPos(pos.getX() + .5, pos.getY() + 2, pos.getZ() + .5);
            // Some tools do not break blocks in creative mode.
            var tool = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            check(player.gameMode.destroyBlock(corner), block + " did not break");
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            for (var cell : cells) check(level.getBlockState(cell).isAir(), block + " left a part at " + cell);
            check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4)).isEmpty(), block + " dropped in creative");
        }
    }

    /** The flow does not turn back in a long line, whichever way it runs and whichever end ticks first. */
    private static void verifyLongPressurizedLines() {
        var start = new BlockPos(8, 104, 8);
        var failures = new java.util.ArrayList<String>();
        for (var way : new Direction[] {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.UP}) for (int rate : new int[] {50, 200}) for (boolean first : new boolean[] {true, false}) {
            var line = new java.util.ArrayList<BlockPos>();
            for (int i = 0; i < 10; i++) line.add(start.relative(way, i));
            for (var cell : line) level.setBlock(cell, ModBlocks.GLASS_PIPE.get().defaultBlockState(), 3);
            var end = start.relative(way, 10);
            level.setBlock(end, ModBlocks.SETTLING_VAT.get().defaultBlockState(), 3);
            var order = first ? line : new java.util.ArrayList<>(line.reversed());
            int ticks = 7000 / rate, taken = 0;
            for (int t = 0; t < ticks; t++) {
                var head = pipeAt(start);
                try (var tx = Transaction.openRoot()) {
                    taken += head.tank().insert(FluidResource.of(Fluids.WATER), rate, tx);
                    tx.commit();
                }
                head.pressurize(20, rate, way.getOpposite());
                for (var cell : order) pipeAt(cell).tick();
            }
            int arrived = ((SettlingVatBlockEntity) level.getBlockEntity(end)).storedFluid(), held = 0;
            for (var cell : line) held += pipeAt(cell).storedFluid();
            check(arrived + held == taken, "a long line keeps every mB");
            if (taken < ticks * rate * .95) failures.add(way + " " + rate + " " + first + ": " + taken + " in, " + arrived + " out");
            for (var cell : line) level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(end, Blocks.AIR.defaultBlockState(), 3);
        }
        check(failures.isEmpty(), "long lines lose flow: " + failures);
    }

    private static FluidPipeBlockEntity pipeAt(BlockPos pos) { return (FluidPipeBlockEntity) level.getBlockEntity(pos); }

    private static void verifyPumpBottomIntake() {
        var pos=new BlockPos(11,100,10);
        var facing=net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        level.setBlock(pos,ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState().setValue(facing,Direction.EAST),3);
        level.setBlock(pos.east(),ModBlocks.SETTLING_VAT.get().defaultBlockState(),3);
        level.setBlock(pos.west(),Blocks.AIR.defaultBlockState(),3);
        var pump=(PeristalticPumpBlockEntity)level.getBlockEntity(pos);
        var target=(SettlingVatBlockEntity)level.getBlockEntity(pos.east());
        var bottom=pos.below();
        level.setBlock(bottom,Blocks.WATER.defaultBlockState(),3);
        check(pump.receiveEnergy(32)==32,"stage pump FE");
        check(!pump.pump(true)&&pump.energy()==32&&target.storedFluid()==0,"isolated source below does not generate water");
        level.setBlock(bottom.west(),Blocks.WATER.defaultBlockState(),3);
        level.setBlock(bottom.north(),Blocks.WATER.defaultBlockState(),3);
        check(pump.pump(true)&&pump.energy()==31&&target.storedFluid()==50,"bottom renewable water feeds pump at 50 mB per operation and 1 FE");
        check(level.getFluidState(bottom).isSource(),"renewable source remains");
        level.setBlock(pos.west(),ModBlocks.SETTLING_VAT.get().defaultBlockState(),3);
        var rear=(SettlingVatBlockEntity)level.getBlockEntity(pos.west());
        try(var tx=Transaction.openRoot()){
            check(rear.tank().insert(FluidResource.of(Fluids.WATER),50,tx)==50,"stage rear water");
            tx.commit();
        }
        check(pump.pump(true)&&rear.storedFluid()==0&&target.storedFluid()==100&&pump.energy()==30,
                "rear input retains priority and one operation cannot double flow");
        level.setBlock(bottom,ModBlocks.GLASS_PIPE.get().defaultBlockState(),3);
        var lower=(FluidPipeBlockEntity)level.getBlockEntity(bottom);
        for(Direction side:Direction.values())mode(bottom,side,ConnectionMode.NONE);
        mode(bottom,Direction.UP,ConnectionMode.PUSH);
        check(br.com.quantumindustries.block.FluidPipeBlock.end(lower.getBlockState(), Direction.UP)
                != br.com.quantumindustries.block.FluidPipeBlock.End.CLOSED, "bottom pipe visibly connects to pump");
        try(var tx=Transaction.openRoot()){
            check(lower.tank().insert(FluidResource.of(Fluids.WATER),50,tx)==50,"stage bottom pipe water");
            tx.commit();
        }
        check(pump.pump(true)&&lower.storedFluid()==0&&target.storedFluid()==150&&pump.energy()==29,
                "pump draws stored water from bottom pipe without prior pressure");
        check(!pump.pump(true)&&pump.energy()==29&&target.storedFluid()==150,"empty sources consume no energy");
        try(var tx=Transaction.openRoot()){
            check(lower.tank().insert(FluidResource.of(Fluids.WATER),50,tx)==50,"stage water for blocked outlet");
            tx.commit();
        }
        mode(bottom,Direction.UP,ConnectionMode.NONE);
        check(!pump.pump(true)&&lower.storedFluid()==50&&pump.energy()==29,"disabled bottom pipe respects port configuration");
        mode(bottom,Direction.UP,ConnectionMode.PUSH);
        level.setBlock(pos.east(),Blocks.AIR.defaultBlockState(),3);
        check(!pump.pump(true)&&lower.storedFluid()==50&&pump.energy()==29,"blocked outlet consumes neither water nor FE");
        level.setBlock(pos.above(),ModBlocks.GLASS_PIPE.get().defaultBlockState(),3);
        pipeAt(pos.above()).connectionChanged();
        level.setBlock(pos.east(),ModBlocks.SETTLING_VAT.get().defaultBlockState(),3);
        check(br.com.quantumindustries.block.FluidPipeBlock.end(level.getBlockState(pos.above()), Direction.DOWN)
                != br.com.quantumindustries.block.FluidPipeBlock.End.CLOSED, "top pipe visibly connects to pump");
        check(pump.pump(true)&&pipeAt(pos.above()).storedFluid()==50&&lower.storedFluid()==0&&pump.energy()==28
                &&((SettlingVatBlockEntity)level.getBlockEntity(pos.east())).storedFluid()==0,"the top outlet comes before the old front one");
        level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);
        level.setBlock(pos.east(),Blocks.AIR.defaultBlockState(),3);
        for(var cell:new BlockPos[]{pos,pos.west(),bottom,bottom.west(),bottom.north()})
            level.setBlock(cell,Blocks.AIR.defaultBlockState(),3);
    }

    private static final BlockPos PIEZO=new BlockPos(11,100,13);
    private static void setupPiezo(){
        level.setBlock(PIEZO,ModBlocks.PIEZO_SWITCH.get().defaultBlockState(),3);
        level.setBlock(PIEZO.east(),ModBlocks.INSULATED_CONDUIT.get().defaultBlockState(),3);
        level.setBlock(PIEZO.east(2),ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(),3);
        for(Direction side:Direction.values())mode(PIEZO.east(),side,ConnectionMode.NONE);
        mode(PIEZO.east(),Direction.WEST,ConnectionMode.PULL);
        mode(PIEZO.east(),Direction.EAST,ConnectionMode.PUSH);
        var plate=(PiezoSwitchBlockEntity)level.getBlockEntity(PIEZO);
        player.setPos(PIEZO.getX()+.30,PIEZO.getY()+.125,PIEZO.getZ()+.5);
        player.setDeltaMovement(Vec3.ZERO);
        plate.impact(player);
        check(plate.energy()==40,"real contact generates without reported player velocity");
        plate.impact(player);
        check(plate.energy()==40,"repeated callback cannot double a pulse");
        plate.tick();
        check(plate.energy()==0&&((LeadAcidAccumulatorBlockEntity)level.getBlockEntity(PIEZO.east(2))).energy()==40,
                "pulse transfers through insulated cable to battery");
    }
    private static void verifyPiezoContact(){
        if(ticks>31)return;
        var plate=(PiezoSwitchBlockEntity)level.getBlockEntity(PIEZO);
        var pile=(LeadAcidAccumulatorBlockEntity)level.getBlockEntity(PIEZO.east(2));
        player.setPos(PIEZO.getX()+(ticks==31?.65:.30),PIEZO.getY()+.125,PIEZO.getZ()+.5);
        player.setDeltaMovement(Vec3.ZERO);
        plate.impact(player);
        if(ticks<=30)check(plate.energy()+pile.energy()==40,"stationary contact does not generate after cooldown");
        if(ticks==31){
            check(plate.energy()+pile.energy()==80,"actual displacement generates even with zero velocity");
            plate.impact(player);
            check(plate.energy()+pile.energy()==80,"same-tick callback does not duplicate movement pulse");
        }
    }

    private static final BlockPos SMART = new BlockPos(1, 100, 14);
    private static ElectricAlloySmelterBlockEntity smartSmelter() {
        return (ElectricAlloySmelterBlockEntity) level.getBlockEntity(SMART.east(4));
    }
    private static void verifyInstrumentalAnalysis() {
        var pos = new BlockPos(1, 110, 5);
        var sample = new ItemStack(ModItems.ALLOY_INGOTS.get("constantan").get());
        var profile = br.com.quantumindustries.assay.InstrumentalAnalysis.profile(sample);
        check(profile != null && profile.id().equals("constantan"), "Tier 2 recognizes alloy");
        player.setPos(pos.getX()+.5, pos.getY(), pos.getZ()+1.5);
        var previousMain = player.getMainHandItem().copy();
        var previousOff = player.getOffhandItem().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, sample);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.PAPER, 2));
        player.setShiftKeyDown(true);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        level.setBlock(pos, ModBlocks.RESEARCH_TABLE_TIER_1.get().defaultBlockState(), 3);
        level.getBlockState(pos).useItemOn(sample, level, player, InteractionHand.MAIN_HAND, hit);
        check(!br.com.quantumindustries.assay.InstrumentalAnalysis.known(player, profile)
                && player.getOffhandItem().getCount()==2, "Tier 1 cannot perform instrumental characterization");
        player.closeContainer();
        level.setBlock(pos, ModBlocks.RESEARCH_TABLE.get().defaultBlockState(), 3);
        level.getBlockState(pos).useItemOn(sample, level, player, InteractionHand.MAIN_HAND, hit);
        check(br.com.quantumindustries.assay.InstrumentalAnalysis.known(player, profile)
                && player.getOffhandItem().getCount()==1 && sample.getCount()==1, "Tier 2 records analysis and uses one paper only");
        level.getBlockState(pos).useItemOn(sample, level, player, InteractionHand.MAIN_HAND, hit);
        check(player.getOffhandItem().getCount()==1, "known analysis is reusable");
        var study = br.com.quantumindustries.research.ResearchCatalog.find("industrial_generation");
        check(!WorldResearchData.get(level).evidenceSatisfied(player, study), "constantan alone does not satisfy industrial evidence");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.PAPER, 2));
        for (var metal : new net.minecraft.world.item.Item[]{Items.COPPER_INGOT, Items.IRON_INGOT}) {
            var ingot = new ItemStack(metal);
            player.setItemInHand(InteractionHand.MAIN_HAND, ingot);
            level.getBlockState(pos).useItemOn(ingot, level, player, InteractionHand.MAIN_HAND, hit);
        }
        check(WorldResearchData.get(level).evidenceSatisfied(player, study), "copper and iron analyses satisfy actual research evidence");
        check(player.getOffhandItem().isEmpty(), "exactly two additional paper consumed");
        player.setShiftKeyDown(false);
        int goldIndex = br.com.quantumindustries.assay.InstrumentalAnalysis.profiles().indexOf(
                br.com.quantumindustries.assay.InstrumentalAnalysis.profile(new ItemStack(Items.GOLD_INGOT)));
        var entity = (ResearchTableBlockEntity) level.getBlockEntity(pos);
        var menu = new br.com.quantumindustries.menu.ResearchTableMenu(9010, player.getInventory(), entity,
                new net.minecraft.world.inventory.SimpleContainerData(br.com.quantumindustries.menu.ResearchTableMenu.DATA_SIZE));
        player.containerMenu = menu;
        int action = br.com.quantumindustries.menu.ResearchTableMenu.INSTRUMENTAL_ANALYZE + goldIndex;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
        check(!menu.clickMenuButton(player,action),"GUI requires a paper");
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.PAPER,2));
        check(menu.clickMenuButton(player,action)&&menu.instrumentalKnown(goldIndex),"real research menu records analysis");
        check(player.getMainHandItem().getCount()==1&&player.getOffhandItem().getCount()==1,"menu preserves sample and spends one paper");
        check(!menu.clickMenuButton(player,action)&&player.getOffhandItem().getCount()==1,"repeat GUI action is free and idempotent");
        player.closeContainer();
        player.setItemInHand(InteractionHand.MAIN_HAND, previousMain);
        player.setItemInHand(InteractionHand.OFF_HAND, previousOff);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    private static void verifyProcessingAuthorization() {
        var guest = new FakePlayer(level, new GameProfile(UUID.fromString("cb5168a0-42a0-4925-80de-74a085a74fc2"), "ProcessingQA"));
        guest.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var pos = new BlockPos(10, 110, 2);
        record Fixture(net.minecraft.world.level.block.Block block, ItemStack ingredient) {}
        var fixtures = java.util.List.of(
            new Fixture(ModBlocks.ELECTROMECHANICAL_PRESS.get(), new ItemStack(Items.IRON_INGOT)),
            new Fixture(ModBlocks.WIRE_DRAWING_BENCH.get(), new ItemStack(ModItems.COPPER_SHEET.get())),
            new Fixture(ModBlocks.BELLOWS_BRAZIER.get(), new ItemStack(Items.IRON_INGOT)),
            new Fixture(ModBlocks.SETTLING_VAT.get(), new ItemStack(Items.LAPIS_LAZULI)),
            new Fixture(ModBlocks.MANUAL_GRAIN_MILL.get(), new ItemStack(Items.WHEAT)),
            new Fixture(ModBlocks.JAW_CRUSHER.get(), new ItemStack(Items.RAW_COPPER)),
            new Fixture(ModBlocks.BELLOWS_ALLOY_KILN.get(), new ItemStack(Items.COPPER_INGOT))
        );
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
        guest.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
        for (var fixture:fixtures) {
            level.setBlock(pos, fixture.block().defaultBlockState(), 3);
            var be = level.getBlockEntity(pos);
            java.util.function.Predicate<net.minecraft.world.entity.player.Player> bind = switch(be) {
                case ElectromechanicalPressBlockEntity press -> press::bindAutomation;
                case WireDrawingBenchBlockEntity wire -> wire::bindAutomation;
                case BellowsBrazierBlockEntity brazier -> brazier::bindAutomation;
                case SettlingVatBlockEntity vat -> vat::bindAutomation;
                case ManualGrainMillBlockEntity mill -> mill::bindAutomation;
                case JawCrusherBlockEntity jaw -> jaw::bindAutomation;
                case BellowsAlloyKilnBlockEntity kiln -> kiln::bindAutomation;
                default -> throw new AssertionError("unexpected processing fixture");
            };
            WorldResearchData.get(level).clearAll(guest);
            ItemStack item=fixture.ingredient().copy();
            if (be instanceof ElectromechanicalPressBlockEntity) {
                check(!ItemRouting.insert(level,pos,item,Direction.NORTH) && item.getCount() == 1, "the front of the press takes no items");
                var front = level.getCapability(Capabilities.Item.BLOCK, pos, Direction.NORTH);
                try (var tx = Transaction.openRoot()) {
                    check(front == null || front.insert(net.neoforged.neoforge.transfer.item.ItemResource.of(item), 1, tx) == 0, "other mods find the front closed");
                }
            }
            check(ItemRouting.insert(level,pos,item,Direction.WEST)&&item.isEmpty(),"automation works before player interaction");
            check(bind.test(guest), "legitimate operator can interact without research");
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
        }
    }

    private static void verifySharedEnergyLimits() {
        var pos = new BlockPos(7, 130, 7);
        record Device(net.minecraft.world.level.block.Block block, int limit) {}
        for (var device : java.util.List.of(
                new Device(ModBlocks.ELECTROMECHANICAL_PRESS.get(), 48),
                new Device(ModBlocks.ELECTRIC_ALLOY_SMELTER.get(), 64),
                new Device(ModBlocks.WIRE_DRAWING_BENCH.get(), 32),
                new Device(ModBlocks.BELLOWS_EJECTOR.get(), 32),
                new Device(ModBlocks.PERISTALTIC_PUMP.get(), 32),
                new Device(ModBlocks.LOAD_RELAY.get(), 48))) {
            level.setBlock(pos, device.block().defaultBlockState(), 3);
            var machine = (EnergyInspectable) level.getBlockEntity(pos);
            var top = level.getCapability(Capabilities.Energy.BLOCK, pos, Direction.UP);
            var bottom = level.getCapability(Capabilities.Energy.BLOCK, pos, Direction.DOWN);
            int limit = device.limit();
            try (var tx = Transaction.openRoot()) {
                check(top.insert(limit - 5, tx) == limit - 5 && bottom.insert(9, tx) == 5,
                        "sided ports share one input allowance " + device);
            }
            check(machine.energy() == 0 && machine.receiveEnergy(7) == 7, "simulation leaves battery unchanged");
            try (var tx = Transaction.openRoot()) {
                check(bottom.insert(999, tx) == limit - 7, "rollback restores budget, direct input consumes it");
                tx.commit();
            }
            check(machine.receiveEnergy(1) == 0 && machine.energy() == limit, "no second input budget " + device);
            if (machine instanceof LoadRelayBlockEntity relay) {
                level.setBlock(pos.west(), ModBlocks.VOLTAIC_PILE.get().defaultBlockState(), 3);
                var pile = (VoltaicPileBlockEntity) level.getBlockEntity(pos.west());
                int cutoff = (pile.capacity() + 9) / 10;
                pile.setStoredEnergy(cutoff - 1);
                try (var tx = Transaction.openRoot()) {
                    check(top.extract(48, tx) == 0, "cached capability observes low battery before relay tick");
                }
                check(relay.extractEnergy(1) == 0, "direct output respects cutoff");
                pile.setStoredEnergy(cutoff);
                try (var tx = Transaction.openRoot()) {
                    check(top.extract(12, tx) == 12, "relay resumes at exactly ten percent");
                    tx.commit();
                }
                level.setBlock(pos.east(), ModBlocks.INSULATED_CONDUIT.get().defaultBlockState(), 3);
                level.setBlock(pos.east(2), ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState(), 3);
                // The press shows its back to the relay, since its front takes no power.
                level.setBlock(pos.south(), ModBlocks.ELECTROMECHANICAL_PRESS.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
                relay.tick();
                check(((EnergyInspectable) level.getBlockEntity(pos.east(2))).energy() == 32
                        && ((EnergyInspectable) level.getBlockEntity(pos.south())).energy() == 4 && relay.energy() == 0,
                        "relay divides remaining 36 FE between cable and adjacent press");
                for (var p : java.util.List.of(pos.west(), pos.east(), pos.east(2), pos.south()))
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }

        level.setBlock(pos, ModBlocks.MANUAL_DYNAMO.get().defaultBlockState(), 3);
        var dynamo = (ManualDynamoBlockEntity) level.getBlockEntity(pos);
        var data = dynamo.saveWithoutMetadata(level.registryAccess());
        data.putInt("stored_fe", 60);
        dynamo.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
        var port = dynamo.energyPort();
        try (var tx = Transaction.openRoot()) {
            check(port.extract(10, tx) == 10, "dynamo permits external extraction");
            tx.commit();
        }
        check(dynamo.extractEnergy(60) == 14 && dynamo.extractEnergy(1) == 0 && dynamo.energy() == 36,
                "manual dynamo shares its 24 FE output limit");
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    private static final BlockPos FORK = new BlockPos(7, 140, 7);

    private static void verifyTubeRouting() {
        var pos = FORK;
        for (var p : java.util.List.of(pos, pos.north(), pos.north().east(), pos.east())) {
            level.setBlock(p, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), 3);
        }
        var seed = new ItemStack(Items.COPPER_INGOT, 7);
        check(!ItemRouting.hasAcceptingRoute(level, pos, Direction.WEST, seed), "closed loop cannot absorb items");
        level.setBlock(pos.east(2), Blocks.BARREL.defaultBlockState(), 3);
        check(ItemRouting.route(level, pos, Direction.WEST, seed, 0).next() == Direction.EAST,
                "short exit wins over the long loop");
        var barrel = (net.minecraft.world.Container) level.getBlockEntity(pos.east(2));
        for (int i = 0; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.STONE, 64));
        check(!ItemRouting.hasAcceptingRoute(level, pos, Direction.WEST, seed), "full inventory is not a destination");
        barrel.setItem(0, new ItemStack(Items.COPPER_INGOT, 62));
        check(ItemRouting.hasAcceptingRoute(level, pos, Direction.WEST, seed)
                && seed.getCount() == 7 && barrel.getItem(0).getCount() == 62, "route query is read-only");
        check(ItemRouting.insert(level, pos.east(2), seed, Direction.WEST)
                && seed.getCount() == 5 && barrel.getItem(0).getCount() == 64, "partial insert conserves remainder");
        for (var p : java.util.List.of(pos.north(), pos.north().east(), pos.east(), pos.east(2)))
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);

        level.setBlock(pos.west(), ModBlocks.BELLOWS_EJECTOR.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), 3);
        level.setBlock(pos.west(2), Blocks.BARREL.defaultBlockState(), 3);
        level.setBlock(pos.east(), ModBlocks.ELECTROMECHANICAL_PRESS.get().defaultBlockState(), 3);
        var source = (net.minecraft.world.Container) level.getBlockEntity(pos.west(2));
        source.setItem(0, new ItemStack(Items.DIRT, 3));
        source.setItem(1, new ItemStack(Items.COPPER_INGOT, 6));
        var ejector = (BellowsEjectorBlockEntity) level.getBlockEntity(pos.west());
        ejector.receiveEnergy(10);
        mode(pos, Direction.WEST, ConnectionMode.NONE);
        check(!ejector.pulse(1, true) && source.getItem(0).getCount() == 3 && source.getItem(1).getCount() == 6
                && ejector.energy() == 10, "closed tube costs no items or FE");
        mode(pos, Direction.WEST, ConnectionMode.AUTO);
        check(ejector.pulse(1, true) && source.getItem(0).getCount() == 3 && source.getItem(1).getCount() == 5
                && ejector.energy() == 0, "ejector skips incompatible items and pays exactly once");
        level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos.east(), Blocks.BARREL.defaultBlockState(), 3);
        level.setBlock(pos.north(), Blocks.BARREL.defaultBlockState(), 3);
        mode(pos, Direction.WEST, ConnectionMode.PULL);
        level.setBlock(pos.west(), Blocks.BARREL.defaultBlockState(), 3);
        ((net.minecraft.world.Container) level.getBlockEntity(pos.west())).setItem(0, new ItemStack(Items.COPPER_INGOT, 9));
    }

    private static void verifyFork() {
        var east = (net.minecraft.world.Container) level.getBlockEntity(FORK.east());
        var north = (net.minecraft.world.Container) level.getBlockEntity(FORK.north());
        check(east.getItem(0).getCount() == 5 && north.getItem(0).getCount() == 5,
                "equal exits each receive five of ten items");
    }

    private static void verifyLossBudget() {
        var origin = new BlockPos(1, 110, 2);
        level.setBlock(origin, ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(), 3);
        level.setBlock(origin.east(5), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState(), 3);
        for (int x = 1; x <= 4; x++) {
            level.setBlock(origin.east(x), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), 3);
            for (Direction side : Direction.values()) mode(origin.east(x), side, ConnectionMode.NONE);
            mode(origin.east(x), Direction.WEST, ConnectionMode.PULL);
            mode(origin.east(x), Direction.EAST, ConnectionMode.PUSH);
        }
        var source = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(origin);
        var target = (LeadAcidAccumulatorBlockEntity) level.getBlockEntity(origin.east(5));
        source.setStoredEnergy(64);
        br.com.quantumindustries.energy.CableNetwork.transfer(level, origin, source::energy, source::extractEnergy, 64);
        check(source.energy() == 32 && target.energy() == 31, "lossy route conserves FE: 32 extracted = 31 delivered + 1 lost");
        for (int x = 1; x <= 4; x++) {
            var cable = (CopperCableBlockEntity) level.getBlockEntity(origin.east(x));
            check(cable.availableThisTick(level.getGameTime()) == 0, "loss counts against every cable throughput limit");
        }
        br.com.quantumindustries.energy.CableNetwork.transfer(level, origin, source::energy, source::extractEnergy, 64);
        check(source.energy() == 32 && target.energy() == 31, "second transfer in same tick cannot exceed bare cable limit");
        for (int x = 0; x <= 5; x++) level.setBlock(origin.east(x), Blocks.AIR.defaultBlockState(), 3);
    }

    private static void setupSmartSmelter() {
        for (int i = 0; i <= 4; i++) level.setBlock(SMART.east(i), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(SMART, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(SMART.east(4), ModBlocks.ELECTRIC_ALLOY_SMELTER.get().defaultBlockState(), 3);
        for (int i = 1; i <= 3; i++) {
            level.setBlock(SMART.east(i), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), 3);
            for (Direction side : Direction.values()) mode(SMART.east(i), side, ConnectionMode.NONE);
            mode(SMART.east(i), Direction.WEST, ConnectionMode.PULL);
            mode(SMART.east(i), Direction.EAST, ConnectionMode.PUSH);
        }
        var source = (ChestBlockEntity) level.getBlockEntity(SMART);
        var machine = smartSmelter();
        var probe = new ItemStack(Items.COPPER_INGOT);
        check(machine.canInsertIngredient(probe) && probe.getCount() == 1, "fresh smelter accepts the valid metal");
        var guest = new FakePlayer(level, new GameProfile(UUID.fromString("bd7932cb-0472-4dda-997f-0e6a98116c18"), "UnauthorizedQA"));
        guest.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        guest.setPos(SMART.east(4).getX()+.5, SMART.getY(), SMART.getZ()+1.5);
        check(machine.bindAutomation(guest), "unresearched player can interact with smelter");
        player.setPos(SMART.east(4).getX()+.5, SMART.getY(), SMART.getZ()+1.5);
        check(machine.bindAutomation(player), "researched player authorizes automation");
        var copper = new ItemStack(Items.COPPER_INGOT, 16);
        while (!copper.isEmpty()) check(machine.insertIngredient(copper), "stage copper capacity");
        check(!machine.canInsertIngredient(new ItemStack(Items.COPPER_INGOT)), "full copper cannot use the second slot");
        var extra = new ItemStack(Items.COPPER_INGOT);
        check(!machine.insertIngredient(extra) && extra.getCount() == 1 && machine.inputB().isEmpty(), "automation rejects duplicate metal without consuming it");
        var menu = new br.com.quantumindustries.menu.MachineProcessingMenu(9001, player.getInventory(), SMART.east(4), false);
        check(!menu.getSlot(1).mayPlace(extra), "manual slot rejects metal already in other input");
        check(menu.getSlot(1).mayPlace(new ItemStack(ModItems.INGOTS.get("tin").get())), "manual slot permits compatible tin");
        source.setItem(0, new ItemStack(Items.COPPER_INGOT, 64));
        source.setItem(1, new ItemStack(ModItems.INGOTS.get("tin").get(), 64));
        var preview = new ItemStack(Items.COPPER_INGOT);
        check(!ItemRouting.hasAcceptingRoute(level, SMART.east(1), Direction.WEST, preview), "look-ahead sees full copper across three segments");
        check(source.getItem(0).getCount() == 64 && machine.inputA().getCount() == 16, "look-ahead has no inventory side effects");
        // Reproduce an existing saved copper packet blocking a line before the patch.
        var last = (PneumaticTubeBlockEntity) level.getBlockEntity(SMART.east(3));
        check(last.accept(preview, Direction.WEST), "stage already blocked copper packet");
    }
    private static void verifySmartSmelter() {
        var source = (ChestBlockEntity) level.getBlockEntity(SMART);
        var machine = smartSmelter();
        check(machine.inputA().is(Items.COPPER_INGOT) && machine.inputA().getCount() == 16, "copper remains in just one slot");
        check(machine.inputB().is(ModItems.INGOTS.get("tin").get()) && machine.inputB().getCount() == 16,
                "tin behind full copper is selected and delivered; input=" + machine.inputB() + ", source=" + source.getItem(1));
        int copper = 0, tin = 0;
        for (int slot = 0; slot < source.getContainerSize(); slot++) {
            var stack = source.getItem(slot);
            if (stack.is(Items.COPPER_INGOT)) copper += stack.getCount();
            if (stack.is(ModItems.INGOTS.get("tin").get())) tin += stack.getCount();
        }
        check(copper == 65 && tin == 48, "excess copper returns and both material totals are conserved");
        for (int i = 1; i <= 3; i++) check(((PneumaticTubeBlockEntity)level.getBlockEntity(SMART.east(i))).packet().isEmpty(), "no excess packet jams the line");
        for (int slot = 0; slot < source.getContainerSize(); slot++) source.setItem(slot, new ItemStack(Items.STONE, 64));
        var rejected = new ItemStack(Items.COPPER_INGOT);
        check(!ItemRouting.returnToSource(level, SMART.east(3), Direction.WEST, rejected) && rejected.getCount() == 1, "full return inventory cannot destroy or duplicate packet");
        mode(SMART.east(2), Direction.WEST, ConnectionMode.NONE);
        source.setItem(0, ItemStack.EMPTY);
        check(!ItemRouting.returnToSource(level, SMART.east(3), Direction.WEST, rejected) && rejected.getCount() == 1, "recovery respects disabled upstream connection");
    }

    private static int itemTotal() { return chest(0).getItem(0).getCount() + tube(1).packet().getCount() + tube(2).packet().getCount() + chest(3).getItem(0).getCount(); }
    private static int fluidTotal() { return vat(0).storedFluid() + pipe(1).storedFluid() + pipe(2).storedFluid() + vat(3).storedFluid(); }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) throws Exception {
        if (!active) return;
        try {
            ticks++;
            if (restart) {
                if (ticks == 30) {
                    check(itemTotal() == 11 && chest(3).getItem(0).getCount() == 10, "disabled item endpoint remains blocked after restart");
                    check(fluidTotal() == 1200 && vat(3).storedFluid() == 1000, "disabled fluid endpoint remains blocked after restart");
                    check(energy(0).energy() == 64 && energy(3).energy() == 128, "disabled energy endpoint remains blocked after restart");
                    for (BlockPos origin : new BlockPos[]{ITEMS, FLUID, ENERGY}) {
                        click(origin.east(2), Direction.EAST, false);
                        click(origin.east(2), Direction.EAST, false);
                        click(origin.east(2), Direction.EAST, false);
                    }
                }
                if (ticks == 70) {
                    check(chest(3).getItem(0).getCount() == 11 && itemTotal() == 11, "items resume exactly once after wrench reconfiguration");
                    check(vat(3).storedFluid() == 1200 && fluidTotal() == 1200, "fluid resumes without loss or creation");
                    check(energy(3).energy() == 192 && energy(0).energy() == 0, "energy resumes and conserves FE");
                    Files.writeString(Path.of("../complete.txt"), "PASS: connections restart and " + checks + " checks\n");
                    finish(null);
                }
                return;
            }
            verifyPiezoContact();
            checkItemBranches();
            if (ticks == 2) verifyInputLimits(true);
            check(itemTotal() == (ticks <= 200 ? 10 : 11), "item conservation on every server tick");
            check(fluidTotal() == (ticks <= 200 ? 1000 : 1200), "fluid conservation on every server tick");
            if (ticks == 30) {
                check(chest(3).getItem(0).isEmpty() && vat(3).storedFluid() == 0 && energy(3).energy() == 0, "None blocks all three resource types");
                for (BlockPos origin : new BlockPos[]{ITEMS, FLUID, ENERGY}) {
                    click(origin.east(2), Direction.EAST, false);
                    click(origin.east(2), Direction.EAST, false);
                    click(origin.east(2), Direction.EAST, false);
                }
            }
            if (ticks == 200) {
                check(chest(3).getItem(0).getCount() == 10, "item tubes pull from a chest and push into another chest");
                check(vat(3).storedFluid() == 1000, "copper and glass pipes transfer real water");
                check(energy(0).energy() == 0 && energy(3).energy() == 128, "energy input/output modes preserve real FE");
                for (BlockPos origin : new BlockPos[]{ITEMS, FLUID, ENERGY}) mode(origin.east(2), Direction.EAST, ConnectionMode.NONE);
                chest(0).setItem(0, new ItemStack(Items.IRON_INGOT));
                fillVat(0, 200);
                check(energy(0).receiveEnergy(64) == 64, "stage blocked energy for restart");
            }
            if (ticks == 240) {
                // The separate three-hop line pulls aligned to world time and can
                // miss a pull interval depending on the order of block entity ticks.
                verifySmartSmelter();
                VoltaicPileVerification.verifyChunkReload(level);
                verifyFork();
                check(tube(2).packet().getCount() == 1 && pipe(2).storedFluid() == 200, "blocked endpoints retain contents for restart");
                Files.writeString(Path.of("../restart-ready.txt"), "PASS: " + checks + " checks\n");
                finish(null);
            }
        } catch (Throwable error) { finish(error); }
    }

    private static void finish(Throwable error) throws Exception {
        active = false;
        Files.writeString(Path.of("../result.txt"), error == null ? "PASS: " + checks + " connection checks\n" : "FAIL: " + error);
        if (error != null) error.printStackTrace();
        level.getServer().halt(false);
    }
}
