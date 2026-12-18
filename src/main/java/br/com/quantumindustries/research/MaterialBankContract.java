package br.com.quantumindustries.research;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Material and energy floor shared by the physical bank and production plans. */
public final class MaterialBankContract {
    public static final long FE_PER_ATOM = 100;
    private static final Map<String, String> RAW_OUTPUTS = Map.of(
            "copper", "minecraft:copper_ingot",
            "tin", "quantumindustries:tin_ingot",
            "iron", "minecraft:iron_ingot",
            "quartz", "minecraft:quartz",
            "graphite", "quantumindustries:graphite_dust",
            "diamond", "minecraft:diamond");

    public record Plan(String outputItemId, int outputCount, Map<String, Integer> consumedAtoms,
            Map<String, Integer> remainingAtoms, long energyCost) {
        public Plan {
            consumedAtoms = Map.copyOf(consumedAtoms);
            remainingAtoms = Map.copyOf(remainingAtoms);
        }
    }

    private MaterialBankContract() {}

    public static Optional<String> outputId(MaterialBlueprint blueprint) {
        return blueprint != null && blueprint.conservesFormulaUnits()
                ? Optional.ofNullable(RAW_OUTPUTS.get(blueprint.materialId())) : Optional.empty();
    }

    /** Stocks and formula coefficients use whole atoms. Validation is side-effect free. */
    public static Optional<Plan> plan(MaterialBlueprint blueprint, Map<String, Integer> atomStocks,
            int formulaUnits, long availableEnergy) {
        if (blueprint == null || !blueprint.conservesFormulaUnits() || formulaUnits <= 0
                || atomStocks == null || availableEnergy < 0) {
            return Optional.empty();
        }
        String output = RAW_OUTPUTS.get(blueprint.materialId());
        if (output == null || atomStocks.values().stream().anyMatch(count -> count == null || count < 0)) return Optional.empty();
        try {
            Map<String, Integer> consumed = new HashMap<>();
            Map<String, Integer> remaining = new HashMap<>(atomStocks);
            for (var element : blueprint.composition().entrySet()) {
                int available = atomStocks.getOrDefault(element.getKey(), 0);
                if (available < 0) return Optional.empty();
                int required = Math.multiplyExact(element.getValue(), formulaUnits);
                if (available < required) return Optional.empty();
                consumed.put(element.getKey(), required);
                remaining.put(element.getKey(), available - required);
            }
            long energyCost = Math.multiplyExact((long) blueprint.proportionBasis(), formulaUnits * FE_PER_ATOM);
            if (availableEnergy < energyCost) return Optional.empty();
            return Optional.of(new Plan(output, formulaUnits, consumed, remaining, energyCost));
        } catch (ArithmeticException overflow) {
            return Optional.empty();
        }
    }
}
