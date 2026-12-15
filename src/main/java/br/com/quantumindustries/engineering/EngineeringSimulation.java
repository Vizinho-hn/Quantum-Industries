package br.com.quantumindustries.engineering;

import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.ManualDynamoBlockEntity;
import br.com.quantumindustries.block.entity.MediumWaterWheelBlockEntity;
import br.com.quantumindustries.block.entity.LargeWaterWheelBlockEntity;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.CopperCableBlockEntity;
import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
import br.com.quantumindustries.energy.CableNetwork;
import br.com.quantumindustries.energy.EnergyPorts;
import br.com.quantumindustries.energy.qes.ElectricalSolver;
import br.com.quantumindustries.energy.GeneratorModel;
import br.com.quantumindustries.mechanical.KineticDynamics;
import br.com.quantumindustries.block.entity.MechanicalShaftBlockEntity;
import br.com.quantumindustries.block.entity.PrimitiveWaterWheelBlockEntity;
import br.com.quantumindustries.mechanical.HydraulicTorque;
import br.com.quantumindustries.mechanical.KineticLink;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.MechanicalParticipant;
import br.com.quantumindustries.mechanical.StopReason;
import br.com.quantumindustries.recipe.MechanicalProcessingRecipe;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Bounded virtual mechanical circuit. Cells, stores and flow samples belong only to this run. */
public final class EngineeringSimulation {
    public record Settings(int stock, boolean continuous, int flow) {
        public Settings {
            if (stock < 0 || stock > 64 || flow < -1 || flow > 1) throw new IllegalArgumentException("simulation_input");
        }
    }
    public record Cargo(BlockPos position, Direction facing, double fraction) {}
    public record Telemetry(int tick, int stock, int processed, int produced, int injected, int capacity, int load,
            String status, Map<BlockPos, Float> angles, int stored, List<Cargo> cargo, net.minecraft.resources.Identifier result,
            int generatedFe, int consumedFe, int storedFe, int lostFe, BlockPos diagnosticCell) {}
    public enum Support {
        SUPPORTED, PARTIAL, VISUAL_ONLY, NONE;
        public boolean isSimulated() { return this == SUPPORTED || this == PARTIAL; }
    }

    public static Support support(net.minecraft.world.level.block.state.BlockState state) {
        if (EngineeringTopology.part(state) != null) return Support.SUPPORTED;
        if (state.is(br.com.quantumindustries.core.ModBlocks.ELECTRIC_SAWMILL.get())
                || state.is(br.com.quantumindustries.core.ModBlocks.LEAD_ACID_ACCUMULATOR.get())
                || state.is(br.com.quantumindustries.core.ModBlocks.THERMOELECTRIC_GENERATOR.get())
                || state.is(br.com.quantumindustries.core.ModBlocks.THERMAL_GENERATOR.get())
                || state.getBlock() instanceof br.com.quantumindustries.block.CopperCableBlock) return Support.PARTIAL;
        return EngineeringCatalog.canPlace(state) ? Support.VISUAL_ONLY : Support.NONE;
    }

    private final Map<BlockPos, net.minecraft.world.level.block.state.BlockState> blocks;
    private final Map<BlockPos, List<Route>> routes = new LinkedHashMap<>();
    private final Map<BlockPos, Integer> cableUsage = new java.util.HashMap<>();
    private final Map<BlockPos, Map<String, String>> portModes;
    private final VirtualLiquids liquids;
    private final Map<BlockPos, ThermalCell> thermal = new LinkedHashMap<>();
    private final Map<BlockPos, ThermalGeneratorCell> thermalGenerators = new LinkedHashMap<>();
    private final boolean placedWater;
    private final Map<BlockPos, ElectricUnit> electric = new LinkedHashMap<>();
    private final Map<BlockPos, Unit> units = new LinkedHashMap<>();
    private final Map<BlockPos, Integer> chests = new LinkedHashMap<>();
    private final List<Circuit> circuits = new ArrayList<>();
    private final Settings settings;
    private final MechanicalProcessingRecipe recipe;
    private final int outputLimit;
    private final int pulpLimit;
    private int tick;
    private int flow;
    private int processed;
    private int produced;
    private int injected;
    private int generatedFe;
    private int consumedFe;
    private int lostFe;
    private boolean dirty = true;
    private static final int MAX_TICKS = 36000;

    public EngineeringSimulation(IndustrialProject project, MechanicalProcessingRecipe recipe, Settings settings) {
        this.recipe = recipe;
        outputLimit = recipe.result().getMaxStackSize();
        pulpLimit = br.com.quantumindustries.ModItems.WOOD_PULP.get().getDefaultInstance().getMaxStackSize();
        this.settings = settings;
        flow = settings.flow();
        blocks = EngineeringTopology.blocks(project);
        liquids = new VirtualLiquids(blocks);
        placedWater = blocks.values().stream().anyMatch(state -> state.is(net.minecraft.world.level.block.Blocks.WATER));
        portModes = EngineeringTopology.ports(project);
        for (var entry : blocks.entrySet()) {
            var part = EngineeringTopology.part(entry.getValue());
            var state = entry.getValue();
            if (part != null) units.put(entry.getKey(), new Unit(part, EngineeringTopology.axis(state, part),
                    part == EngineeringTopology.Part.BELT ? state.getValue(
                            net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) : null, settings.stock()));
            if (state.is(br.com.quantumindustries.core.ModBlocks.ELECTRIC_SAWMILL.get()))
                electric.put(entry.getKey(), new ElectricUnit(false, settings.stock()));
            if (state.is(br.com.quantumindustries.core.ModBlocks.LEAD_ACID_ACCUMULATOR.get()))
                electric.put(entry.getKey(), new ElectricUnit(true, 0));
            if (state.is(br.com.quantumindustries.core.ModBlocks.THERMOELECTRIC_GENERATOR.get()))
                thermal.put(entry.getKey(), new ThermalCell(entry.getKey(), liquids));
            if (state.is(br.com.quantumindustries.core.ModBlocks.THERMAL_GENERATOR.get()))
                thermalGenerators.put(entry.getKey(), new ThermalGeneratorCell(settings.stock(), 1000));
            if (EngineeringTopology.singleChest(state)) chests.put(entry.getKey(), 0);
        }
        for (var entry : units.entrySet()) {
            var pos = entry.getKey();
            var unit = entry.getValue();
            for (Direction side : Direction.values()) {
                var neighbor = units.get(pos.relative(side));
                if (neighbor == null) continue;
                if (EngineeringTopology.connects(blocks.get(pos), unit.part, side)
                        && EngineeringTopology.connects(blocks.get(pos.relative(side)), neighbor.part, side.getOpposite())) {
                    unit.links.add(new KineticLink(pos.relative(side), 1, 1));
                } else if (unit.facing != null && neighbor.facing != null
                        && side.getAxis() == unit.facing.getAxis() && side.getAxis() == neighbor.facing.getAxis()) {
                    unit.links.add(new KineticLink(pos.relative(side), 1, MechanicalConveyorBlockEntity.COUPLING_EFFICIENCY));
                }
            }
        }
        for (var entry : units.entrySet()) {
            if (entry.getValue().part == EngineeringTopology.Part.DYNAMO) routes.put(entry.getKey(), routesFrom(entry.getKey(), true));
        }
        for (var entry : electric.entrySet()) {
            if (entry.getValue().battery) routes.put(entry.getKey(), routesFrom(entry.getKey(), false));
        }
        for (var pos : thermal.keySet()) routes.put(pos, routesFrom(pos, true));
        var used = new java.util.HashSet<BlockPos>();
        for (BlockPos pos : units.keySet()) {
            if (used.contains(pos)) continue;
            var circuit = new Circuit(pos);
            circuit.topology = topology(pos);
            circuits.add(circuit);
            used.addAll(circuit.topology.members().keySet());
        }
    }

    public void cycleFlow() {
        flow = flow == 1 ? 0 : flow == 0 ? -1 : 1;
        dirty = true;
    }

    public boolean tick() {
        if (tick >= MAX_TICKS) return false;
        tick++;
        cableUsage.clear();
        if (settings.continuous()) {
            for (var unit : units.values()) {
                if (unit.part == EngineeringTopology.Part.SAW && unit.input == 0 && canOutput(unit)) {
                    unit.input++;
                    injected++;
                    dirty = true;
                }
            }
        }
        if (dirty) {
            for (var circuit : circuits) circuit.topology = topology(circuit.root);
            dirty = false;
        }
        for (var circuit : circuits) {
            var previousMotion = circuit.motion;
            circuit.motion = KineticNetworkManager.advance(circuit.topology, previousMotion);
            for (var entry : circuit.topology.members().entrySet()) {
                BlockPos pos = entry.getKey();
                var unit = units.get(pos);
                unit.omega = circuit.motion.omega();
                unit.powered = circuit.motion.powered();
                if (unit.part == EngineeringTopology.Part.DYNAMO) {
                    double work = KineticNetworkManager.resistingWork(
                            ManualDynamoBlockEntity.MECHANICAL_LOAD * .75, entry.getValue().ratio(),
                            previousMotion, circuit.motion);
                    generate(unit, work);
                }
                if (!unit.powered || Math.abs(unit.omega) <= .001 || unit.part != EngineeringTopology.Part.SAW || !ready(unit)) continue;
                if (++unit.progress < recipe.ticks()) continue;
                unit.progress = 0;
                unit.input--;
                unit.output += recipe.output().count();
                processed++;
                produced += recipe.output().count();
                if (unit.input == 0 || !canOutput(unit)) dirty = true;
            }
        }
        for (var entry : units.entrySet()) {
            var unit = entry.getValue();
            if (unit.facing != null) moveCargo(entry.getKey(), unit);
            if (unit.part == EngineeringTopology.Part.DYNAMO) {
                int accepted = supply(entry.getKey(), Math.min(unit.energy, ManualDynamoBlockEntity.MAX_EXTRACT));
                unit.energy -= accepted;
                if (accepted > 0) dirty = true;
            }
        }
        for (var entry : thermal.entrySet()) {
            var generator = entry.getValue();
            generatedFe += generator.tick();
            generator.energy -= supply(entry.getKey(), Math.min(generator.energy,
                    br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity.TRANSFER));
        }
        for (var entry : thermalGenerators.entrySet()) {
            var generator = entry.getValue();
            generatedFe += generator.tick();
            int budget = Math.min(generator.energy(), ThermalGeneratorBlockEntity.TRANSFER_RATE);
            int extracted = supply(entry.getKey(), budget);
            generator.extractEnergy(extracted);
        }
        for (var entry : electric.entrySet()) {
            var device = entry.getValue();
            if (device.battery) device.energy -= supply(entry.getKey(), Math.min(device.energy, device.rate()));
            else workElectric(device);
        }
        return true;
    }

    private void generate(Unit generator, double resistingWork) {
        if (!generator.powered || Math.abs(generator.omega) <= .001 || generator.energy >= ManualDynamoBlockEntity.CAPACITY) {
            generator.remainder = 0;
            return;
        }
        int rate = GeneratorModel.workLimitedRate(GeneratorModel.dynamoRate(KineticDynamics.toRpm(generator.omega)),
                resistingWork);
        if (rate <= 0) {
            generator.remainder = 0;
            return;
        }
        int total = generator.remainder + rate;
        int produced = Math.min(total / GeneratorModel.SCALE, ManualDynamoBlockEntity.CAPACITY - generator.energy);
        generator.energy += produced;
        generator.remainder = generator.energy == ManualDynamoBlockEntity.CAPACITY ? 0 : total % GeneratorModel.SCALE;
        generatedFe += produced;
        if (generator.energy == ManualDynamoBlockEntity.CAPACITY) dirty = true;
    }

    private record Route(BlockPos target, List<BlockPos> cable, int resistance) {}
    private record Path(BlockPos end, List<BlockPos> cable, int resistance) {}

    private List<Route> routesFrom(BlockPos source, boolean dynamo) {
        var found = new LinkedHashMap<BlockPos, Route>();
        var seen = new java.util.HashSet<BlockPos>();
        var queue = new java.util.ArrayDeque<Path>();
        queue.add(new Path(source, List.of(), 0));
        while (!queue.isEmpty() && seen.size() < 128) {
            var path = queue.removeFirst();
            for (var side : Direction.values()) {
                var previous = blocks.get(path.end());
                if (!EnergyPorts.connects(previous, side)
                        || !EngineeringTopology.mode(previous, portModes.get(path.end()), side).allowsOutput()) continue;
                var pos = path.end().relative(side);
                var next = blocks.get(pos);
                if (next == null || !EngineeringTopology.mode(next, portModes.get(pos), side.getOpposite()).allowsInput()) continue;
                var target = electric.get(pos);
                if (target != null && !pos.equals(source) && (dynamo || !target.battery)
                        && EnergyPorts.connects(blocks.get(pos), side.getOpposite())) {
                    found.putIfAbsent(pos, new Route(pos, path.cable(), path.resistance()));
                    continue;
                }
                var cable = blocks.get(pos);
                if (cable == null || !EngineeringTopology.isCable(cable) || !seen.add(pos)) continue;
                var wire = (br.com.quantumindustries.block.CopperCableBlock)cable.getBlock();
                var segments = new ArrayList<>(path.cable());
                segments.add(pos);
                queue.addLast(new Path(pos, List.copyOf(segments), path.resistance()
                        + (wire.insulated() ? CableNetwork.INSULATED_RESISTANCE_MOHM : CableNetwork.BARE_RESISTANCE_MOHM)));
            }
        }
        return List.copyOf(found.values());
    }

    private int supply(BlockPos source, int budget) {
        int initial = budget;
        for (var route : routes.getOrDefault(source, List.of())) {
            if (budget <= 0) break;
            var target = electric.get(route.target());
            if (target.receiveTick != tick) {
                target.receiveTick = tick;
                target.received = 0;
            }
            int demand = Math.min(target.capacity() - target.energy, target.rate() - target.received);
            int residual = budget;
            for (var segment : route.cable()) {
                residual = Math.min(residual, CopperCableBlockEntity.transferCapacity(blocks.get(segment))
                        - cableUsage.getOrDefault(segment, 0));
            }
            if (demand <= 0 || residual <= 0) continue;
            var quote = ElectricalSolver.quoteFeTransfer(residual, demand, route.resistance());
            var transfer = quote.accepted(quote.offered());
            int accepted = transfer.delivered();
            if (accepted <= 0) continue;
            target.energy += accepted;
            target.received += accepted;
            int extracted = accepted + transfer.loss();
            lostFe += transfer.loss();
            budget -= extracted;
            for (var segment : route.cable()) cableUsage.merge(segment, extracted, Integer::sum);
        }
        return initial - budget;
    }

    private boolean canOutput(ElectricUnit saw) {
        // The virtual saw retains both products. Planks and pulp cannot share a slot.
        int plankSlots = Math.ceilDiv(saw.output + ElectricSawmillBlockEntity.YIELD, outputLimit);
        int pulpSlots = Math.ceilDiv(saw.pulp + 1, pulpLimit);
        return plankSlots + pulpSlots <= ElectricSawmillBlockEntity.OUTPUT_SLOTS;
    }

    private void workElectric(ElectricUnit saw) {
        int cost = ElectricSawmillBlockEntity.FE_PER_TICK;
        if (!canOutput(saw)) return;
        if (saw.input == 0 && settings.continuous()) {
            saw.input++;
            injected++;
        }
        if (saw.input == 0 || saw.energy < cost) return;
        saw.energy -= cost;
        consumedFe += cost;
        if (++saw.progress < ElectricSawmillBlockEntity.WORK_TICKS) return;
        saw.progress = 0;
        saw.input--;
        saw.output += ElectricSawmillBlockEntity.YIELD;
        saw.pulp++;
        processed++;
        produced += ElectricSawmillBlockEntity.YIELD;
    }

    private void moveCargo(BlockPos pos, Unit belt) {
        if (!belt.powered || Math.abs(belt.omega) <= .001 || belt.acceptedTick == tick) return;
        boolean forward = belt.omega > 0;
        Direction travel = forward ? belt.facing : belt.facing.getOpposite();
        if (!belt.cargo) {
            var source = units.get(pos.relative(travel.getOpposite()));
            if (source != null && source.part == EngineeringTopology.Part.SAW && source.output > 0) {
                source.output--;
                acceptCargo(belt, forward);
            }
            return;
        }
        double step = MechanicalConveyorBlockEntity.travelStep(belt.omega);
        belt.fraction = Math.clamp(belt.fraction + (forward ? step : -step), 0, 1);
        if (forward ? belt.fraction < 1 : belt.fraction > 0) return;
        var destination = pos.relative(travel);
        var target = units.get(destination);
        if (target != null && target.facing != null && target.facing.getAxis() == travel.getAxis()
                && !target.cargo && target.powered && Math.abs(target.omega) > .001
                && (target.omega > 0 ? target.facing : target.facing.getOpposite()) == travel) {
            acceptCargo(target, target.omega > 0);
        } else {
            Integer stored = chests.get(destination);
            if (stored == null || stored >= 27 * outputLimit) return;
            chests.put(destination, stored + 1);
        }
        belt.cargo = false;
        dirty = true;
    }

    private void acceptCargo(Unit target, boolean forward) {
        target.cargo = true;
        target.fraction = forward ? 0 : 1;
        target.acceptedTick = tick;
        dirty = true;
    }

    public Telemetry snapshot() {
        var angles = new LinkedHashMap<BlockPos, Float>();
        int capacity = 0, load = 0, stock = 0;
        var cargo = new ArrayList<Cargo>();
        String status = "unsupported";
        BlockPos diagnosticCell = null;
        for (var circuit : circuits) {
            capacity += circuit.topology.capacity();
            load += circuit.topology.load();
            for (var node : circuit.topology.members().entrySet()) {
                var unit = units.get(node.getKey());
                angles.put(node.getKey(), (float)(Math.toDegrees(circuit.motion.unwrappedAngle() * node.getValue().ratio()) % 360));
                if (unit.cargo) cargo.add(new Cargo(node.getKey(), unit.facing, unit.fraction));
                if (unit.part != EngineeringTopology.Part.SAW) continue;
                stock += unit.input;
                if ("unsupported".equals(status)) {
                    status = status(unit, circuit.motion);
                    diagnosticCell = node.getKey();
                }
            }
        }
        for (var entry : electric.entrySet()) {
            var device = entry.getValue();
            if (device.battery) continue;
            stock += device.input;
            if ("unsupported".equals(status)) {
                status = !canOutput(device) ? "output_full"
                        : device.input == 0 ? "no_input" : device.energy < ElectricSawmillBlockEntity.FE_PER_TICK
                        ? "no_energy" : "working";
                diagnosticCell = entry.getKey();
            }
        }
        if ("unsupported".equals(status)) {
            for (var circuit : circuits) {
                var generator = circuit.topology.members().keySet().stream()
                        .filter(position -> units.get(position).part == EngineeringTopology.Part.DYNAMO).findFirst();
                if (generator.isEmpty()) continue;
                diagnosticCell = generator.get();
                status = circuit.motion.reason() == StopReason.OVERLOADED ? "overload"
                        : !circuit.motion.powered() || Math.abs(circuit.motion.omega()) <= .001 ? "generator_no_motion"
                        : routes.getOrDefault(diagnosticCell, List.of()).isEmpty() ? "generator_no_route"
                        : "generator_connected";
                break;
            }
        }
        if ("unsupported".equals(status) && !thermal.isEmpty()) {
            var entry = thermal.entrySet().iterator().next();
            diagnosticCell = entry.getKey();
            status = entry.getValue().diagnostic();
        }
        if ("unsupported".equals(status) && !thermalGenerators.isEmpty()) {
            var entry = thermalGenerators.entrySet().iterator().next();
            diagnosticCell = entry.getKey();
            status = entry.getValue().diagnostic();
        }
        return new Telemetry(tick, stock, processed, produced, injected, capacity, load, status, Map.copyOf(angles),
                chests.values().stream().mapToInt(Integer::intValue).sum(), List.copyOf(cargo),
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(recipe.result().getItem()), generatedFe, consumedFe,
                electric.values().stream().mapToInt(device -> device.energy).sum()
                        + units.values().stream().mapToInt(unit -> unit.energy).sum()
                        + thermal.values().stream().mapToInt(unit -> unit.energy).sum()
                        + thermalGenerators.values().stream().mapToInt(ThermalGeneratorCell::energy).sum(), lostFe, diagnosticCell);
    }

    private String status(Unit saw, KineticNetworkManager.Motion motion) {
        if (!canOutput(saw)) return "output_full";
        if (saw.input == 0) return "no_input";
        if (motion.reason() == StopReason.OVERLOADED) return "overload";
        return motion.powered() && Math.abs(motion.omega()) > .001 ? "working" : "no_motion";
    }

    private boolean canOutput(Unit unit) {
        return unit.output + recipe.output().count() <= outputLimit;
    }

    private boolean ready(Unit unit) { return unit.input > 0 && canOutput(unit); }

    private KineticNetworkManager.Topology topology(BlockPos root) {
        return KineticNetworkManager.evaluate(root, pos -> {
            var unit = units.get(pos);
            if (unit == null) return null;
            int load = unit.part == EngineeringTopology.Part.SAW && ready(unit) ? recipe.mechanicalLoad()
                    : unit.cargo ? MechanicalConveyorBlockEntity.LOAD
                    : unit.part == EngineeringTopology.Part.DYNAMO && unit.energy < ManualDynamoBlockEntity.CAPACITY
                    ? ManualDynamoBlockEntity.MECHANICAL_LOAD : 0;
            var wet = unit.part == EngineeringTopology.Part.WHEEL ? wetted(pos, unit.axle()) : null;
            boolean driving = wet != null && wet.active();
            var state = blocks.get(pos);
            int radius = state.is(br.com.quantumindustries.core.ModBlocks.LARGE_WATER_WHEEL.get()) ? LargeWaterWheelBlockEntity.RADIUS
                    : state.is(br.com.quantumindustries.core.ModBlocks.MEDIUM_WATER_WHEEL.get()) ? MediumWaterWheelBlockEntity.RADIUS : 0;
            int capacity = driving ? PrimitiveWaterWheelBlockEntity.CAPACITY : 0;
            double inertia = unit.kineticInertia(), drag = unit.drag(driving);
            double drive = driving ? PrimitiveWaterWheelBlockEntity.driveTorque(wet) : 0;
            if (radius != 0) {
                int rated = radius == 1 ? MediumWaterWheelBlockEntity.CAPACITY
                        : LargeWaterWheelBlockEntity.CAPACITY;
                var rim = HydraulicTorque.evaluateRim(unit.axle(), liquids.wheelContacts(pos, unit.axle(), radius), radius, rated);
                capacity = rim.capacity();
                drive = rim.torque();
                boolean medium = radius == MediumWaterWheelBlockEntity.RADIUS;
                inertia = medium ? MediumWaterWheelBlockEntity.INERTIA : LargeWaterWheelBlockEntity.INERTIA;
                double dryDrag = medium ? MediumWaterWheelBlockEntity.DRY_DRAG : LargeWaterWheelBlockEntity.DRY_DRAG;
                double wetDrag = medium ? MediumWaterWheelBlockEntity.WET_DRAG : LargeWaterWheelBlockEntity.WET_DRAG;
                drag = dryDrag + (wetDrag - dryDrag) * rim.wettedFraction();
            }
            return new KineticNetworkManager.Node(unit.links, capacity,
                    load, inertia, drag, drive, load * .75,
                    unit.staticFrictionTorque(), unit.maxAngularSpeed(), 0, 0);
        }, IndustrialProject.MAX_BLOCKS);
    }

    private HydraulicTorque.Result wetted(BlockPos pos, Direction.Axis axis) {
        if (placedWater) return HydraulicTorque.evaluate(axis, liquids.wheelContacts(pos, axis, 0));
        // Explicitly synthetic falling water on one tangential face, with the real axial torque calculation.
        var contact = axis == Direction.Axis.X
                ? new HydraulicTorque.Sample(0, 0, flow, 0, -1, 0)
                : new HydraulicTorque.Sample(-flow, 0, 0, 0, -1, 0);
        return HydraulicTorque.evaluate(axis, List.of(contact));
    }

    private static final class ElectricUnit {
        private int pulp;
        private final boolean battery;
        private int energy, receiveTick, received, input, output, progress;

        ElectricUnit(boolean battery, int input) {
            this.battery = battery;
            this.input = input;
        }

        int capacity() {
            return battery ? br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity.CAPACITY
                    : ElectricSawmillBlockEntity.CAPACITY;
        }

        int rate() {
            return battery ? br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity.TRANSFER_RATE : ElectricSawmillBlockEntity.RECEIVE_RATE;
        }
    }

    private static final class Circuit {
        private final BlockPos root;
        private KineticNetworkManager.Topology topology;
        private KineticNetworkManager.Motion motion = new KineticNetworkManager.Motion(0, 0, 0, 0, false, StopReason.NO_SOURCE);

        Circuit(BlockPos root) { this.root = root; }
    }

    private static final class Unit implements MechanicalParticipant {
        private final EngineeringTopology.Part part;
        private final Direction.Axis axis;
        private final List<KineticLink> links = new ArrayList<>();
        private int input;
        private int output;
        private int progress;
        private final Direction facing;
        private boolean cargo;
        private double fraction;
        private int acceptedTick;
        private boolean powered;
        private double omega;
        private int energy, remainder;

        Unit(EngineeringTopology.Part part, Direction.Axis axis, Direction facing, int stock) {
            this.part = part;
            this.axis = axis;
            this.facing = facing;
            this.input = part == EngineeringTopology.Part.SAW ? stock : 0;
        }

        @Override public Direction.Axis axle() { return axis; }

        @Override public double kineticInertia() {
            return switch (part) {
                case WHEEL -> PrimitiveWaterWheelBlockEntity.INERTIA;
                case SHAFT -> MechanicalShaftBlockEntity.INERTIA;
                case SAW -> MechanicalSawmillBlockEntity.INERTIA;
                case BELT -> MechanicalConveyorBlockEntity.INERTIA;
                case DYNAMO -> ManualDynamoBlockEntity.INERTIA;
            };
        }

        double drag(boolean driving) {
            return switch (part) {
                case WHEEL -> driving ? PrimitiveWaterWheelBlockEntity.WET_DRAG : PrimitiveWaterWheelBlockEntity.DRY_DRAG;
                case SHAFT -> MechanicalShaftBlockEntity.DRAG;
                case SAW -> MechanicalSawmillBlockEntity.DRAG;
                case BELT -> MechanicalConveyorBlockEntity.DRAG;
                case DYNAMO -> ManualDynamoBlockEntity.DRAG;
            };
        }
    }
}
