package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.block.entity.*;
import br.com.quantumindustries.client.gui.WorkshopTheme;
import br.com.quantumindustries.client.inspection.ClientHydraulicInspection;
import br.com.quantumindustries.client.inspection.ClientInspectionCache;
import br.com.quantumindustries.client.inspection.InspectionCard;
import br.com.quantumindustries.client.inspection.InspectionCard.Row;
import br.com.quantumindustries.energy.CableTelemetryWindow;
import br.com.quantumindustries.energy.VoltaicCharge;
import br.com.quantumindustries.energy.qes.ElectricalNetworkState.NetworkStatus;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.fluid.FluidInspectable;
import br.com.quantumindustries.inspection.InspectionSnapshot;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionTarget;
import br.com.quantumindustries.mechanical.StopReason;
import br.com.quantumindustries.thermal.ThermalParticipant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;

/** Picks what the goggles say: at most two rows at a glance, and the rest of the same card while Shift is held. */
final class GogglesReadings {
    private static final String KEY = "gui.quantumindustries.goggles.", MECHANICAL = "gui.quantumindustries.mechanical.",
            BIOFUEL = "gui.quantumindustries.biofuel.", GAS = "gui.quantumindustries.gas.", SAWMILL = "gui.quantumindustries.sawmill_hud.";
    private static final int TEXT = WorkshopTheme.TEXT, GOOD = WorkshopTheme.GOOD, POWER = WorkshopTheme.POWER, HOT = WorkshopTheme.HOT;

    private GogglesReadings() {}

    static List<Row> read(BlockEntity target, BlockHitResult hit, InspectionSnapshot snap, boolean shift) {
        var rows = new ArrayList<Row>();
        var shaft = snap != null && snap.kind() == InspectionSnapshot.Kind.MECHANICAL ? snap : null;
        switch (target) {
            case BiofuelMachineBlockEntity bio -> biofuel(rows, bio, hit.getDirection(), shift);
            case MechanicalSawmillBlockEntity saw -> sawmill(rows, saw, shaft, shift);
            case CopperCableBlockEntity cable -> cable(rows, cable, snap, hit, shift);
            case PneumaticTubeBlockEntity tube -> {
                rows.add(tube.destinationBlocked()
                        ? Row.text(Component.translatable("gui.quantumindustries.pneumatic.blocked." + lower(tube.blockage())), HOT)
                        : Row.text(tube.packet().isEmpty() ? Component.translatable("gui.quantumindustries.pneumatic.empty")
                                : Component.translatable("gui.quantumindustries.pneumatic.packet", tube.packet().getCount(), tube.packet().getHoverName()), TEXT));
                connection(rows, tube, hit);
                if (shift && !tube.packet().isEmpty()) rows.add(row("inlet", face(tube.inlet())));
            }
            case GasTransporterBlockEntity pipe -> {
                rows.add(gauge("pressure", pipe.pressureKpa(), GasTransporterBlockEntity.MAX_KPA, "kPa", POWER));
                connection(rows, pipe, hit);
                if (shift) {
                    if (pipe.gas() != null) rows.add(row("temperature", pipe.gas().temperatureC + " °C"));
                    rows.add(gauge("steam", pipe.amount(), GasTransporterBlockEntity.CAPACITY, "uV", TEXT));
                    rows.add(row("flow", pipe.flow() + " uV/t"));
                    if (pipe.flowDirection() != null) rows.add(row("direction", face(pipe.flowDirection())));
                }
            }
            case FluidTankBlockEntity tank -> {
                rows.add(gauge("fluid", tank.storedFluid(), tank.fluidCapacity(), "mB", POWER));
                if (shift) {
                    if (tank.storedFluid() > 0) rows.add(row("contents", tank.fluidContents()));
                    rows.add(Row.text(tank.fluidDetail(), WorkshopTheme.MUTED));
                }
            }
            case GasTankBlockEntity tank -> {
                rows.add(gauge("pressure", tank.pressureKpa(), GasTankBlockEntity.MAX_KPA, "kPa", POWER));
                if (shift) {
                    if (tank.gas() != null) rows.add(row("temperature", tank.gas().temperatureC + " °C"));
                    rows.add(gauge("steam", tank.amount(), GasTankBlockEntity.CAPACITY, "uV", TEXT));
                }
            }
            case FluidPipeBlockEntity pipe -> {
                rows.add(gauge("fluid", pipe.storedFluid(), pipe.fluidCapacity(), "mB", POWER));
                connection(rows, pipe, hit);
                if (shift) {
                    if (pipe.storedFluid() > 0) rows.add(row("contents", pipe.fluidContents()));
                    if (pipe.flowDirection() != null) rows.add(row("direction", face(pipe.flowDirection())));
                    rows.add(Row.text(pipe.fluidDetail(), WorkshopTheme.MUTED));
                }
            }
            default -> machine(rows, target, snap, shaft, shift);
        }
        return rows;
    }

    private static void biofuel(List<Row> rows, BiofuelMachineBlockEntity bio, Direction side, boolean shift) {
        int color = InspectionCard.stateColor(bio.statusState());
        if (bio.working() && bio.generator())
            rows.add(Row.text(Component.translatable(BIOFUEL + "output", BiofuelMachineBlockEntity.FE_PER_MB), color));
        else if (bio.working() && bio.progress() > 0) rows.add(new Row(null,
                Component.translatable(BIOFUEL + "progress", bio.progress() * 100 / BiofuelMachineBlockEntity.BATCH_TICKS),
                bio.progress() / (double) BiofuelMachineBlockEntity.BATCH_TICKS, color));
        else rows.add(Row.text(bio.statusDetail(), color));
        rows.add(gauge("fuel", bio.storedFluid(), bio.fluidCapacity(), "mB", POWER));
        if (!shift) return;
        if (bio.generator()) rows.add(energy(bio, null));
        else {
            rows.add(gauge("water", bio.waterAmount(), bio.fluidCapacity(), "mB", TEXT));
            rows.add(Row.text(Component.translatable(BIOFUEL + "stock", bio.biomassCount(), bio.residue().getCount()), TEXT));
        }
        var state = bio.getBlockState();
        rows.add(new Row(face(side), Component.translatable(BIOFUEL + "face." + lower(BiofuelMachineBlock.port(state, side))), -1, TEXT));
        rows.add(Row.text(Component.translatable(BIOFUEL + (bio.generator() ? "feed_engine" : "feed_vat"),
                face(BiofuelMachineBlock.input(state)), face(BiofuelMachineBlock.output(state))), WorkshopTheme.MUTED));
    }

    private static void sawmill(List<Row> rows, MechanicalSawmillBlockEntity saw, InspectionSnapshot shaft, boolean shift) {
        var state = saw.processingState();
        int color = switch (state) {
            case CUTTING -> GOOD;
            case WAITING -> TEXT;
            default -> HOT;
        };
        rows.add(new Row(null, Component.translatable(SAWMILL + "state." + lower(state)),
                saw.processingDuration() <= 0 ? -1 : saw.progress() / (double) saw.processingDuration(), color));
        rows.add(Row.text(Component.translatable(KEY + "stock", saw.input().getCount(), saw.output().getCount()), TEXT));
        if (!shift) return;
        rows.add(row("inlet", transport(saw.inputTransportState(), "receiving")));
        rows.add(row("outlet", transport(saw.outputTransportState(), "sending")));
        if (shaft != null) {
            rows.add(speed(shaft));
            rows.add(load(shaft));
        }
    }

    private static Component transport(int state, String moving) {
        return Component.translatable(SAWMILL + "transport." + (state == 2 ? moving : state == 3 ? "blocked" : state == 1 ? "waiting" : "missing"));
    }

    private static void cable(List<Row> rows, CopperCableBlockEntity cable, InspectionSnapshot snap, BlockHitResult hit, boolean shift) {
        boolean ready = snap != null && snap.kind() == InspectionSnapshot.Kind.ENERGY;
        int flow = ready ? snap.powerFePerTick() : cable.flow(), limit = ready ? snap.localLoad() : cable.capacity();
        var states = NetworkStatus.values();
        var status = !ready ? cable.qesStatus() : snap.electricalStateOrdinal() >= 0 && snap.electricalStateOrdinal() < states.length
                ? states[snap.electricalStateOrdinal()] : NetworkStatus.IDLE;
        boolean normal = status == NetworkStatus.ACTIVE || status == NetworkStatus.IDLE;
        if (shift && !normal) rows.add(Row.text(Component.translatable("gui.quantumindustries.qes.state." + lower(status)), HOT));
        rows.add(gauge("flow", flow, limit, "FE/t", normal ? POWER : HOT));
        connection(rows, cable, hit);
        if (!shift) return;
        var loss = ClientInspectionCache.cableLoss(cable.getBlockPos());
        rows.add(loss == null ? row("loss", "…") : row("loss", Component.translatable(KEY + "loss.window", loss.lossFe(), CableTelemetryWindow.TICKS)));
        // The cable stores nothing. This is what the machines on this stretch hold.
        if (ready) rows.add(gauge("network", snap.load(), snap.capacity(), "FE", GOOD));
        if (ready && (snap.voltageMv() != 0 || snap.currentMa() != 0)) rows.add(row("measured",
                String.format(Locale.ROOT, "%.1f V · %.2f A", snap.voltageMv() / 1000d, snap.currentMa() / 1000d)));
    }

    private static void connection(List<Row> rows, ConfigurableConduit conduit, BlockHitResult hit) {
        var side = ConnectionTarget.face(hit.getBlockPos(), hit.getLocation(), hit.getDirection());
        rows.add(new Row(face(side), conduit.connectionMode(side).label(), -1, TEXT));
    }

    private static void machine(List<Row> rows, BlockEntity target, InspectionSnapshot snap, InspectionSnapshot shaft, boolean shift) {
        var status = target instanceof MachineStatusInspectable machine ? machine : null;
        int color = status == null ? TEXT : InspectionCard.stateColor(status.statusState());
        var energy = target instanceof EnergyInspectable store && store.capacity() > 0 ? store : null;
        var fluid = target instanceof FluidInspectable tank && tank.fluidCapacity() > 0 ? tank : null;
        boolean shaftShown = false;
        int glance = 2;
        switch (target) {
            case SteamBoilerBlockEntity boiler -> {
                boolean dry = boiler.storedFluid() == 0;
                if (dry) rows.add(Row.text(Component.translatable(KEY + "no_water"), HOT));
                if (!dry || shift) rows.add(gauge("steam", boiler.steam(), SteamBoilerBlockEntity.STEAM_CAPACITY, "uV", color));
                if (!dry && shift) rows.add(gauge("water", boiler.storedFluid(), boiler.fluidCapacity(), "mB", TEXT));
                fluid = null;
                glance = 1;
            }
            case ThermoelectricGeneratorBlockEntity generator -> {
                rows.add(new Row(generator.conditionText(), Component.literal(perTick(generator.netPower() / 100d)), -1, color));
                glance = 1;
            }
            case CombustionGeneratorBlockEntity generator -> {
                var condition = CombustionGeneratorBlockEntity.Condition.values()[generator.conditionCode()];
                rows.add(new Row(Component.translatable("message.quantumindustries.combustion_generator." + lower(condition)),
                        Component.literal(generator.generation() + " FE/t"), -1, color));
                glance = 1;
            }
            case ThermalGeneratorBlockEntity generator -> {
                rows.add(row("generation", generator.generatedPerTick() + " FE/t"));
                glance = 1;
            }
            case RotaryConversionBlockEntity engine -> {
                rows.add(new Row(Component.translatable(GAS + (!engine.isEnabled() ? "disabled" : engine.isSpinning() ? "active" : "idle")),
                        Component.literal(decimal(Math.abs(engine.rpm())) + " RPM"), -1, color));
                shaftShown = true;
                glance = 1;
                if (!engine.isMotor()) {
                    if (shift) rows.add(gauge("steam", engine.steamReserve(), RotaryConversionBlockEntity.STEAM_RESERVE, "uV", POWER));
                    energy = null;
                }
            }
            case ManualDynamoBlockEntity dynamo -> {
                if (shaft != null) rows.add(speed(shaft));
                shaftShown = shaft != null;
            }
            case ElectricFurnaceBlockEntity furnace -> {
                rows.add(work(furnace, furnace.progress(), color));
                glance = 1;
            }
            case ElectricAlloySmelterBlockEntity smelter -> {
                rows.add(work(smelter, smelter.progress(), color));
                glance = 1;
            }
            case ElectromechanicalPressBlockEntity press -> {
                rows.add(work(press, press.progress(), color));
                glance = 1;
            }
            case ElectricSawmillBlockEntity saw -> {
                rows.add(work(saw, saw.progress(), color));
                glance = 1;
            }
            case WireDrawingBenchBlockEntity bench -> {
                rows.add(work(bench, bench.progress(), color));
                glance = 1;
            }
            case JawCrusherBlockEntity crusher -> {
                rows.add(work(crusher, crusher.progress(), color));
                glance = 1;
            }
            case LoadRelayBlockEntity relay -> rows.add(Row.text(relay.inspectDetail(), TEXT));
            case CreativeEnergySourceBlockEntity source -> {
                rows.add(Row.text(source.inspectDetail(), TEXT));
                energy = null;
            }
            default -> {
                if (status != null) rows.add(new Row(null, status.statusDetail(),
                        status.statusState() == MachineStatusInspectable.State.WORKING ? status.statusProgress() : -1, color));
            }
        }
        var spare = new ArrayList<Row>();
        if (energy != null) spare.add(energy(energy, snap));
        if (fluid != null) spare.add(gauge("fluid", fluid.storedFluid(), fluid.fluidCapacity(), "mB", POWER));
        if (shaft != null) {
            if (!shaftShown) spare.add(speed(shaft));
            spare.add(load(shaft));
        }
        while (!spare.isEmpty() && (shift || rows.size() < glance)) rows.add(spare.removeFirst());
        boolean thermal = snap != null && snap.hasThermal();
        // The thermoelectric generator lists its two sides instead.
        if (thermal && !(target instanceof ThermoelectricGeneratorBlockEntity) && (shift || rows.size() < glance)) rows.add(temperature(target, snap));
        if (!shift) return;

        // Fuel, water and pressure say more about these than the heat of one tick.
        boolean brief = target instanceof SteamBoilerBlockEntity || target instanceof CombustionGeneratorBlockEntity || target instanceof RotaryConversionBlockEntity;
        if (thermal && !brief && (snap.heatingRateTu() != 0 || snap.coolingRateTu() != 0)) rows.add(row("heat", "+" + snap.heatingRateTu() + " −" + snap.coolingRateTu() + " TU/t"));
        switch (target) {
            case SteamBoilerBlockEntity boiler -> {
                rows.add(row("coal", "×" + boiler.fuelCount()));
                rows.add(row("pressure", boiler.outletPressureKpa() + " kPa"));
            }
            case ThermoelectricGeneratorBlockEntity generator ->
                    rows.add(row("sides", generator.hotTemperature() + " / " + generator.coldTemperature() + " °C"));
            case RotaryConversionBlockEntity engine when !engine.isMotor() -> rows.add(row("pressure", engine.inletPressureKpa() + " kPa"));
            default -> {}
        }
        int limit = target instanceof EnergyInspectable port ? transferLimit(port) : 0;
        if (limit > 0) rows.add(row("limit", Facility.grouped(limit) + " FE/t"));
        // Machines keep to speed and load. The shafts and gears of the network carry the physics.
        if (shaft != null && energy == null && status == null) physics(rows, target, shaft);
    }

    private static void physics(List<Row> rows, BlockEntity target, InspectionSnapshot shaft) {
        boolean moving = Math.abs(shaft.angularVelocity()) > 1e-6;
        int turn = moving ? (shaft.angularVelocity() < 0 ? -1 : 1) : shaft.spinDirection();
        if (target instanceof CompactGearboxBlockEntity gearbox) {
            rows.add(new Row(axle(shaft.axle()), spin(turn), -1, TEXT));
            rows.add(new Row(axle(gearbox.secondaryAxle()), spin(-turn), -1, TEXT));
            rows.add(row("gear_loss", Math.round((1 - gearbox.PORT_EFFICIENCY * gearbox.PORT_EFFICIENCY) * 100) + "%"));
        } else rows.add(new Row(axle(shaft.axle()), spin(turn), -1, TEXT));
        if (target instanceof MainspringDrumBlockEntity drum) {
            rows.add(new Row(Component.translatable(drum.effectiveMode().translationKey()), Component.literal(Math.round(drum.elasticEnergyJoules()) + "/"
                    + Math.round(MainspringDrumBlockEntity.MAX_ENERGY_JOULES) + " J"), drum.tension(), POWER));
        }
        rows.add(row("torque", decimal(shaft.driveTorque()) + " / " + decimal(shaft.loadTorque())));
        var water = ClientHydraulicInspection.active();
        if (water != null && water.target().equals(shaft.target())) {
            rows.add(row("current", "+" + decimal(water.positive()) + " −" + decimal(Math.abs(water.negative()))));
            rows.add(Row.text(Component.translatable(KEY + (Math.abs(water.omega()) < 1e-6 ? "arrows.rest" : "arrows")), WorkshopTheme.MUTED));
            return;
        }
        rows.add(row("inertia", decimal(shaft.equivalentInertia())));
        rows.add(row("power", decimal(shaft.mechanicalPower())));
        if (target instanceof IronFlywheelBlockEntity) rows.add(row("kinetic",
                decimal(.5 * shaft.localInertia() * shaft.angularVelocity() * shaft.angularVelocity())));
        rows.add(row("ratio", decimal(shaft.effectiveRatio())));
    }

    /** The reason for a stop takes the place of the label, so a jammed shaft reads as such at a glance. */
    private static Row speed(InspectionSnapshot shaft) {
        boolean fault = shaft.stopReason() != StopReason.NONE, moving = Math.abs(shaft.angularVelocity()) > 1e-6;
        var label = fault ? Component.translatable(MECHANICAL + "stop_reason." + lower(shaft.stopReason()))
                : Component.translatable(MECHANICAL + "state." + (shaft.powered() ? "powered" : moving ? "coasting" : "stalled"));
        return new Row(label, Component.translatable(MECHANICAL + "rpm", decimal(Math.abs(shaft.rpm()))), -1, fault ? HOT : shaft.powered() ? GOOD : TEXT);
    }

    private static Row load(InspectionSnapshot shaft) {
        return gauge("load", shaft.load(), shaft.capacity(), "UM", shaft.load() > shaft.capacity() ? HOT : POWER);
    }

    private static Row temperature(BlockEntity target, InspectionSnapshot snap) {
        boolean measured = target instanceof ThermalParticipant
                || target instanceof CombustionGeneratorBlockEntity;
        return gauge(measured ? "temperature" : "temperature_estimate", snap.temperatureC(), snap.maxTemperatureC(), "°C", HOT);
    }

    /** The server reading wins. In energy snapshots the local fields are the charge and the capacity of the machine. */
    private static Row energy(EnergyInspectable store, InspectionSnapshot snap) {
        boolean ready = snap != null && snap.kind() == InspectionSnapshot.Kind.ENERGY;
        return gauge("energy", ready ? snap.localCapacity() : store.energy(), ready ? snap.localLoad() : store.capacity(), "FE", GOOD);
    }

    private static int transferLimit(EnergyInspectable target) {
        return switch (target) {
            case ElectromechanicalPressBlockEntity press -> ElectromechanicalPressBlockEntity.MAX_RECEIVE;
            case ElectricSawmillBlockEntity saw -> ElectricSawmillBlockEntity.RECEIVE_RATE;
            case WireDrawingBenchBlockEntity bench -> WireDrawingBenchBlockEntity.MAX_RECEIVE;
            case BellowsEjectorBlockEntity ejector -> BellowsEjectorBlockEntity.MAX_RECEIVE;
            case PeristalticPumpBlockEntity pump -> PeristalticPumpBlockEntity.MAX_RECEIVE;
            case PumpMotorBlockEntity motor -> PeristalticPumpBlockEntity.MAX_RECEIVE;
            case SubmersiblePumpBlockEntity pump -> SubmersiblePumpBlockEntity.MAX_RECEIVE;
            case ManualDynamoBlockEntity dynamo -> ManualDynamoBlockEntity.MAX_EXTRACT;
            case LoadRelayBlockEntity relay -> LoadRelayBlockEntity.TRANSFER;
            case VoltaicPileBlockEntity pile -> VoltaicCharge.MAX_OUTPUT;
            case LeadAcidAccumulatorBlockEntity accumulator -> LeadAcidAccumulatorBlockEntity.TRANSFER_RATE;
            case GridBatteryBlockEntity bank -> GridBatteryBlockEntity.RATE;
            case ElectricFurnaceBlockEntity furnace -> ElectricFurnaceBlockEntity.MAX_RECEIVE;
            case ElectricAlloySmelterBlockEntity smelter -> ElectricAlloySmelterBlockEntity.MAX_RECEIVE;
            case ThermoelectricGeneratorBlockEntity generator -> ThermoelectricGeneratorBlockEntity.TRANSFER;
            case CombustionGeneratorBlockEntity generator -> CombustionGeneratorBlockEntity.TRANSFER;
            case ThermalGeneratorBlockEntity generator -> ThermalGeneratorBlockEntity.TRANSFER_RATE;
            default -> 0;
        };
    }

    /** The state is enough at a glance. The bar appears once something is melting. */
    private static Row work(MachineStatusInspectable machine, int progress, int color) {
        return new Row(null, machine.statusDetail(), progress > 0 ? machine.statusProgress() : -1, color);
    }

    private static Row row(String label, String value) { return row(label, Component.literal(value)); }

    private static Row row(String label, Component value) { return new Row(Component.translatable(KEY + label), value, -1, TEXT); }

    private static Row gauge(String label, int value, int capacity, String unit, int color) {
        return new Row(Component.translatable(KEY + label), Component.literal(capacity <= 0 ? Facility.grouped(value) + " " + unit
                : Facility.grouped(value) + "/" + Facility.grouped(capacity) + " " + unit), capacity <= 0 ? -1 : value / (double) capacity, color);
    }

    private static Component face(Direction side) { return Component.translatable("gui.quantumindustries.connection.face." + side.getName()); }

    private static Component axle(Direction.Axis axis) { return Component.translatable(KEY + "axle", axis.getName().toUpperCase(Locale.ROOT)); }

    private static Component spin(int turn) { return Component.translatable(MECHANICAL + "spin." + (turn < 0 ? "ccw" : "cw")); }

    private static String perTick(double value) { return decimal(value) + " FE/t"; }

    private static String decimal(double value) { return String.format(Locale.ROOT, "%.1f", value); }

    private static String lower(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
}
