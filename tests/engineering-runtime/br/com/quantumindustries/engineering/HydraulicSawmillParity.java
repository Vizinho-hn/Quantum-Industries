package br.com.quantumindustries.engineering;

import br.com.quantumindustries.block.entity.CopperCableBlockEntity;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.ManualDynamoBlockEntity;
import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.recipe.MechanicalProcesses;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Compares live world execution against workbench simulation across cold start, shutdown, busbar saturation and full output. */
final class HydraulicSawmillParity {
    private enum Stage { COLD_START, HYDRAULIC_SHUTDOWN, SATURATED_FULL_OUTPUT }

    private static final BlockPos ORIGIN = new BlockPos(4, 100, 4);
    private static final BlockPos WHEEL = new BlockPos(1, 1, 1);
    private static final BlockPos SHAFT = WHEEL.east();
    private static final BlockPos DYNAMO = SHAFT.east();
    private static final BlockPos CABLE = DYNAMO.east();
    private static final BlockPos SAWMILL = CABLE.east();
    private static final BlockPos FALL = WHEEL.south();

    private static final BlockPos BUSBAR = new BlockPos(5, 1, 5);
    private static final BlockPos THERMO_SAWMILL = new BlockPos(6, 1, 5);

    private static final int FALLING_WATER_LEVEL = 8;
    private static final int COLD_START_STOCK = 1;
    private static final int FULL_OUTPUT_STOCK = 33;
    // Three stacks of oak planks and one partial stack of wood pulp fill all four slots.
    private static final int FULL_OUTPUT_PLANKS = 3 * 64;
    private static final int FULL_OUTPUT_CUTS = FULL_OUTPUT_PLANKS / ElectricSawmillBlockEntity.YIELD;
    private static final int SHUTDOWN_TRIGGER_TICK = 30;
    private static final int STOPPED_SETTLE_TICKS = 10;
    private static final int POST_FULL_SETTLE_TICKS = 15;
    private static final int MIN_SATURATED_TICKS = 10;
    private static final int TICK_LIMIT = 2400;
    // Simulation telemetry stores the phase in float degrees, the server uses double radians.
    private static final double PHASE_TOLERANCE_DEGREES = 1e-4;

    private record Sample(int capacity, int load, int stock, int processed, int produced,
            int progress, int generatedFe, int consumedFe, int storedFe, int lostFe) {}

    private final ServerLevel level;
    private final ChunkPos chunk = ChunkPos.containing(ORIGIN);
    private final boolean forcedByFixture;
    private final List<BlockPos> placed = new ArrayList<>();
    private final List<ThermoelectricGeneratorBlockEntity> thermoelectricGenerators = new ArrayList<>();
    private Stage stage = Stage.COLD_START;
    private EngineeringSimulation simulation;
    private ManualDynamoBlockEntity dynamo;
    private CopperCableBlockEntity cable;
    private ElectricSawmillBlockEntity sawmill;
    private int stockTarget;
    private int waitingTicks;
    private long startTime;
    private int previousGeneratorFe;
    private int previousSawmillFe;
    private int generatedFe;
    private int consumedFe;
    private int lostFe;
    private boolean shutdownTriggered;
    private int stoppedTicks;
    private double lastVirtualPhase = Double.NaN;
    private int saturatedTicks;
    private int fullOutputTicks;

    HydraulicSawmillParity(ServerLevel level) {
        this.level = level;
        forcedByFixture = level.setChunkForced(chunk.x(), chunk.z(), true);
    }

    boolean afterTick() {
        if (simulation == null) {
            if (level.isPositionTickingWithEntitiesLoaded(ChunkPos.pack(ORIGIN))) {
                setupStage();
                startTime = level.getGameTime();
            } else if (++waitingTicks >= TICK_LIMIT) {
                throw new AssertionError("Parity fixture chunk never became entity-ticking for " + stage);
            }
            return false;
        }

        long time = level.getGameTime();
        if (!level.isPositionTickingWithEntitiesLoaded(ChunkPos.pack(ORIGIN))
                || !simulation.tick()) {
            throw new AssertionError("Workbench parity fixture stopped ticking at game time " + time + " during " + stage);
        }
        var virtual = simulation.snapshot();
        int tick = virtual.tick();
        if (time - startTime != tick) {
            throw new AssertionError("Parity tick alignment lost during " + stage + ": simulation tick " + tick
                    + ", elapsed server ticks " + (time - startTime));
        }

        int extracted = cable.capacity() - cable.availableThisTick(time);
        int loss = extracted == 0 ? 0 : cable.loss();
        Sample expected;
        Sample actual;
        if (stage == Stage.SATURATED_FULL_OUTPUT) {
            expected = new Sample(0, 0, virtual.stock(), virtual.processed(), virtual.produced(),
                    virtualProgress(virtual), virtual.generatedFe(), virtual.consumedFe(),
                    virtual.storedFe(), virtual.lostFe());
            actual = serverSample(0, 0, extracted, loss);
            if (extracted == CopperCableBlockEntity.transferCapacity(cable.getBlockState())
                    && cable.availableThisTick(time) == 0 && totalGeneratorFe() > 0) {
                saturatedTicks++;
            }
            if (!expected.equals(actual)) {
                throw new AssertionError("Saturated/full-output parity divergence at tick " + tick + " (server time " + time
                        + "): simulation=" + expected + ", server=" + actual
                        + ", busbarExtracted=" + extracted + ", busbarAvail=" + cable.availableThisTick(time)
                        + ", sawmillFE=" + sawmill.energy() + ", stateCode=" + sawmill.stateCode());
            }
            if (actual.produced() == FULL_OUTPUT_PLANKS && actual.processed() == FULL_OUTPUT_CUTS) {
                if (sawmill.inventory().countItem(br.com.quantumindustries.ModItems.WOOD_PULP.get()) != FULL_OUTPUT_CUTS
                        || actual.stock() != FULL_OUTPUT_STOCK - FULL_OUTPUT_CUTS) {
                    throw new AssertionError("Full output must preserve every pulp item and all unprocessed logs");
                }
                if (!"output_full".equals(virtual.status())) {
                    throw new AssertionError("Expected output_full simulation status at tick " + tick + ", got " + virtual.status());
                }
                if (fullOutputTicks > 0 && (sawmill.stateCode() != 3 || sawmill.working())) {
                    throw new AssertionError("Sawmill did not stop cleanly at full output: stateCode="
                            + sawmill.stateCode() + ", working=" + sawmill.working());
                }
                if (++fullOutputTicks > POST_FULL_SETTLE_TICKS) {
                    if (saturatedTicks < MIN_SATURATED_TICKS) {
                        throw new AssertionError("Busbar saturation count too low: " + saturatedTicks);
                    }
                    if (actual.consumedFe() != FULL_OUTPUT_CUTS * ElectricSawmillBlockEntity.WORK_TICKS * ElectricSawmillBlockEntity.FE_PER_TICK) {
                        throw new AssertionError("Unexpected total consumedFe at full output: " + actual.consumedFe());
                    }
                    cleanupStage();
                    if (forcedByFixture) level.setChunkForced(chunk.x(), chunk.z(), false);
                    return true;
                }
            }
        } else {
            var kinetic = KineticNetworkManager.snapshot(level, ORIGIN.offset(DYNAMO));
            expected = new Sample(virtual.capacity(), virtual.load(), virtual.stock(), virtual.processed(),
                    virtual.produced(), virtualProgress(virtual), virtual.generatedFe(), virtual.consumedFe(),
                    virtual.storedFe(), virtual.lostFe());
            actual = serverSample(kinetic.capacity(), kinetic.load(), extracted, loss);
            double simulationPhase = virtual.angles().get(DYNAMO);
            double serverPhase = Math.toDegrees(kinetic.angleRadians());
            double phaseDifference = Math.abs(Math.IEEEremainder(simulationPhase - serverPhase, 360));
            if (!expected.equals(actual) || !(phaseDifference <= PHASE_TOLERANCE_DEGREES)) {
                throw new AssertionError("Hydraulic parity divergence in " + stage + " at tick " + tick
                        + " (server time " + time + "): simulation=" + expected + ", dynamo phase=" + simulationPhase
                        + "; server=" + actual + ", dynamo phase=" + serverPhase
                        + ", dynamo FE=" + dynamo.energy() + ", sawmill FE=" + sawmill.energy()
                        + ", water=" + level.getFluidState(ORIGIN.offset(FALL)));
            }
            if (stage == Stage.COLD_START
                    && actual.produced() == ElectricSawmillBlockEntity.YIELD && actual.processed() == COLD_START_STOCK) {
                cleanupStage();
                stage = Stage.HYDRAULIC_SHUTDOWN;
                return false;
            }
            if (stage == Stage.HYDRAULIC_SHUTDOWN) {
                if (!shutdownTriggered && tick == SHUTDOWN_TRIGGER_TICK) {
                    if (actual.capacity() <= 0 || Math.abs(kinetic.angularVelocity()) <= 0.01) {
                        throw new AssertionError("Expected active hydraulic rotation before shutdown at tick " + tick);
                    }
                    simulation.cycleFlow();
                    level.setBlock(ORIGIN.offset(FALL.above()), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(ORIGIN.offset(FALL), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    shutdownTriggered = true;
                } else if (shutdownTriggered) {
                    boolean phaseStopped = !Double.isNaN(lastVirtualPhase)
                            && Math.abs(Math.IEEEremainder(simulationPhase - lastVirtualPhase, 360)) < 1e-6;
                    if (kinetic.capacity() == 0 && Math.abs(kinetic.angularVelocity()) == 0.0 && phaseStopped) {
                        if (++stoppedTicks >= STOPPED_SETTLE_TICKS) {
                            cleanupStage();
                            stage = Stage.SATURATED_FULL_OUTPUT;
                            return false;
                        }
                    } else {
                        stoppedTicks = 0;
                    }
                }
                lastVirtualPhase = simulationPhase;
            }
        }

        if (tick >= TICK_LIMIT) {
            throw new AssertionError("Parity stage " + stage + " timed out at tick " + tick + ": " + actual);
        }
        return false;
    }

    private int virtualProgress(EngineeringSimulation.Telemetry virtual) {
        return (virtual.consumedFe() / ElectricSawmillBlockEntity.FE_PER_TICK)
                % ElectricSawmillBlockEntity.WORK_TICKS;
    }

    private Sample serverSample(int capacity, int load, int extracted, int loss) {
        int generatorFe = totalGeneratorFe();
        int sawmillFe = sawmill.energy();
        generatedFe += generatorFe - previousGeneratorFe + extracted;
        consumedFe += previousSawmillFe + extracted - loss - sawmillFe;
        lostFe += loss;
        previousGeneratorFe = generatorFe;
        previousSawmillFe = sawmillFe;
        var inventory = sawmill.inventory();
        int stock = inventory.countItem(Items.OAK_LOG);
        return new Sample(capacity, load, stock, stockTarget - stock, inventory.countItem(Items.OAK_PLANKS),
                sawmill.progress(), generatedFe, consumedFe, generatorFe + sawmillFe, lostFe);
    }

    private int totalGeneratorFe() {
        if (dynamo != null) return dynamo.energy();
        int sum = 0;
        for (var generator : thermoelectricGenerators) sum += generator.energy();
        return sum;
    }

    private void setupStage() {
        waitingTicks = 0;
        previousGeneratorFe = 0;
        previousSawmillFe = 0;
        generatedFe = 0;
        consumedFe = 0;
        lostFe = 0;
        shutdownTriggered = false;
        stoppedTicks = 0;
        lastVirtualPhase = Double.NaN;
        saturatedTicks = 0;
        fullOutputTicks = 0;
        dynamo = null;
        cable = null;
        sawmill = null;
        thermoelectricGenerators.clear();

        if (stage == Stage.SATURATED_FULL_OUTPUT) {
            setupSaturatedFullOutput();
        } else {
            setupHydraulicStage(stage == Stage.COLD_START);
        }
    }

    private void setupHydraulicStage(boolean includeWaterInProject) {
        stockTarget = COLD_START_STOCK;
        var elements = new ArrayList<IndustrialProject.Element>();
        elements.add(EngineeringCatalog.capture(WHEEL, ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)));
        elements.add(EngineeringCatalog.capture(SHAFT, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X)));
        elements.add(EngineeringCatalog.capture(DYNAMO, ModBlocks.MANUAL_DYNAMO.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)));
        elements.add(EngineeringCatalog.capture(CABLE, ModBlocks.INSULATED_CONDUIT.get().defaultBlockState()));
        elements.add(EngineeringCatalog.capture(SAWMILL, ModBlocks.ELECTRIC_SAWMILL.get().defaultBlockState()));
        for (var wall : List.of(FALL.below(), FALL.east(), FALL.west(), FALL.south(),
                FALL.above().east(), FALL.above().west(), FALL.above().south(), WHEEL.above())) {
            elements.add(EngineeringCatalog.capture(wall, Blocks.STONE.defaultBlockState()));
        }
        var waterAbove = EngineeringCatalog.capture(FALL.above(), Blocks.WATER.defaultBlockState());
        var waterFall = EngineeringCatalog.capture(FALL, Blocks.WATER.defaultBlockState()
                .setValue(LiquidBlock.LEVEL, FALLING_WATER_LEVEL));
        if (includeWaterInProject) {
            elements.add(waterAbove);
            elements.add(waterFall);
        }
        var fixtureId = UUID.randomUUID();
        var project = new IndustrialProject(fixtureId, fixtureId, "Hydraulic parity " + stage,
                IndustrialProject.VERSION, 0, 0, new BlockPos(6, 4, 4), elements,
                Set.of(), Map.of(), Map.of(), Optional.empty());
        placeElements(elements);
        if (!includeWaterInProject) {
            // Simulation uses synthetic flow=1 without water blocks; world places matching falling water until shutdown.
            placeElements(List.of(waterAbove, waterFall));
        }
        dynamo = (ManualDynamoBlockEntity) level.getBlockEntity(ORIGIN.offset(DYNAMO));
        cable = (CopperCableBlockEntity) level.getBlockEntity(ORIGIN.offset(CABLE));
        sawmill = (ElectricSawmillBlockEntity) level.getBlockEntity(ORIGIN.offset(SAWMILL));
        var input = Items.OAK_LOG.getDefaultInstance().copyWithCount(stockTarget);
        var recipe = MechanicalProcesses.find(level, input).value();
        sawmill.inventory().setItem(0, input);
        int syntheticFlow = includeWaterInProject ? 0 : 1;
        simulation = new EngineeringSimulation(project, recipe, new EngineeringSimulation.Settings(stockTarget, false, syntheticFlow));
    }

    private void setupSaturatedFullOutput() {
        stockTarget = FULL_OUTPUT_STOCK;
        var elements = new ArrayList<IndustrialProject.Element>();
        List<Map.Entry<BlockPos, Direction>> generators = List.of(
                Map.entry(new BlockPos(2, 1, 5), Direction.EAST),
                Map.entry(new BlockPos(3, 1, 4), Direction.SOUTH),
                Map.entry(new BlockPos(3, 1, 6), Direction.NORTH),
                Map.entry(new BlockPos(5, 1, 2), Direction.SOUTH),
                Map.entry(new BlockPos(4, 1, 3), Direction.EAST),
                Map.entry(new BlockPos(6, 1, 3), Direction.WEST),
                Map.entry(new BlockPos(5, 1, 8), Direction.NORTH),
                Map.entry(new BlockPos(4, 1, 7), Direction.EAST),
                Map.entry(new BlockPos(6, 1, 7), Direction.WEST));
        for (var entry : generators) {
            var pos = entry.getKey();
            elements.add(EngineeringCatalog.capture(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState()));
            elements.add(EngineeringCatalog.capture(pos.above(), Blocks.BLUE_ICE.defaultBlockState()));
            elements.add(EngineeringCatalog.capture(pos, ModBlocks.THERMOELECTRIC_GENERATOR.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, entry.getValue())));
        }
        for (var conduitPos : List.of(
                new BlockPos(3, 1, 5), new BlockPos(4, 1, 5),
                new BlockPos(5, 1, 3), new BlockPos(5, 1, 4),
                new BlockPos(5, 1, 7), new BlockPos(5, 1, 6))) {
            elements.add(EngineeringCatalog.capture(conduitPos, ModBlocks.INSULATED_CONDUIT.get().defaultBlockState()));
        }
        elements.add(EngineeringCatalog.capture(BUSBAR, ModBlocks.COPPER_BUSBAR.get().defaultBlockState()));
        elements.add(EngineeringCatalog.capture(THERMO_SAWMILL, ModBlocks.ELECTRIC_SAWMILL.get().defaultBlockState()));
        var fixtureId = UUID.randomUUID();
        var project = new IndustrialProject(fixtureId, fixtureId, "Saturated full output parity",
                IndustrialProject.VERSION, 0, 0, new BlockPos(9, 4, 10), elements,
                Set.of(), Map.of(), Map.of(), Optional.empty());
        placeElements(elements);
        for (var entry : generators) {
            thermoelectricGenerators.add((ThermoelectricGeneratorBlockEntity) level.getBlockEntity(ORIGIN.offset(entry.getKey())));
        }
        cable = (CopperCableBlockEntity) level.getBlockEntity(ORIGIN.offset(BUSBAR));
        sawmill = (ElectricSawmillBlockEntity) level.getBlockEntity(ORIGIN.offset(THERMO_SAWMILL));
        var input = Items.OAK_LOG.getDefaultInstance().copyWithCount(stockTarget);
        var recipe = MechanicalProcesses.find(level, input).value();
        sawmill.inventory().setItem(0, input);
        simulation = new EngineeringSimulation(project, recipe, new EngineeringSimulation.Settings(stockTarget, false, 0));
    }

    private void placeElements(List<IndustrialProject.Element> elements) {
        for (var element : elements) {
            var pos = ORIGIN.offset(element.position());
            var state = EngineeringCatalog.resolve(element).orElseThrow();
            if (!level.getBlockState(pos).isAir() || !level.setBlock(pos, state, Block.UPDATE_ALL)) {
                throw new AssertionError("Could not place parity fixture at " + pos + " for " + stage);
            }
            placed.add(pos);
        }
    }

    private void cleanupStage() {
        if (sawmill != null) sawmill.inventory().clearContent();
        for (var pos : placed.reversed()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        placed.clear();
        thermoelectricGenerators.clear();
        dynamo = null;
        cable = null;
        sawmill = null;
        simulation = null;
    }
}
