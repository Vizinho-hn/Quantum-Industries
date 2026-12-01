package br.com.quantumindustries.energy.qes;

import br.com.quantumindustries.research.MaterialPropertyCatalog;

import java.util.List;
import java.util.HashMap;
import java.util.Map;

/** Reproducible material-heater pilot using the same bounded QES source/load solver. */
public final class MaterialCircuitModel {
    public static final int SOURCE_VOLTAGE_MV = 9_000;
    public static final int SOURCE_MAX_CURRENT_MA = 3_000;
    public static final int MAX_HEATER_FE_PER_TICK = 8;
    public static final double HEATER_LENGTH_MM = 100_000;
    public static final double HEATER_AREA_MM2 = 1.0;
    private static Result copperReference;
    private static Result constantanReference;
    private static final Map<String, Result> OPERATING_POINTS = new HashMap<>();

    private MaterialCircuitModel() {}

    public static Result run(String materialId) {
        return run(materialId, MAX_HEATER_FE_PER_TICK);
    }

    private static Result run(String materialId, int availableFePerTick) {
        int resistance = MaterialPropertyCatalog.resistanceMilliOhms(
                materialId, HEATER_LENGTH_MM, HEATER_AREA_MM2);
        var state = ElectricalSolver.solve(1,
                List.of(new ElectricalSolver.Source(0, SOURCE_VOLTAGE_MV, 100,
                        SOURCE_MAX_CURRENT_MA, Math.clamp(availableFePerTick, 0, MAX_HEATER_FE_PER_TICK))),
                List.of(new ElectricalSolver.Load(0, resistance, 0)), List.of());
        return new Result(materialId, resistance, state, state.loads().getFirst());
    }

    public static synchronized Result operatingPoint(String materialId, int availableFePerTick) {
        int budget = Math.clamp(availableFePerTick, 0, MAX_HEATER_FE_PER_TICK);
        String key = materialId + "/" + budget;
        return OPERATING_POINTS.computeIfAbsent(key, ignored -> run(materialId, budget));
    }

    public static synchronized Result referencePilot(String materialId) {
        if ("copper".equals(materialId)) {
            if (copperReference == null) copperReference = operatingPoint(materialId, MAX_HEATER_FE_PER_TICK);
            return copperReference;
        }
        if ("constantan".equals(materialId)) {
            if (constantanReference == null) constantanReference = operatingPoint(materialId, MAX_HEATER_FE_PER_TICK);
            return constantanReference;
        }
        throw new IllegalArgumentException("Unsupported pilot material");
    }

    public record Result(String materialId, int resistanceMilliOhms,
                         ElectricalNetworkState network, ElectricalNodeState heater) {
        public double voltageMv() { return heater.potentialMv(); }
        public double currentMa() { return heater.currentMa(); }
        public double dissipatedFePerTick() { return heater.powerFePerTick(); }
        public ElectricalNetworkState.NetworkStatus status() { return heater.status(); }
    }
}
