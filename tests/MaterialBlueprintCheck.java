package br.com.quantumindustries.research;

import java.util.Map;

public final class MaterialBlueprintCheck {
    public static void main(String[] args) {
        var quartz = MaterialBlueprint.quartz();
        require(quartz.complete() && quartz.conservesFormulaUnits(), "quartz blueprint is complete and balanced");
        var plan = MaterialBankContract.plan(quartz, Map.of("Si", 4, "O", 7), 3, 900).orElseThrow();
        require(plan.outputItemId().equals("minecraft:quartz") && plan.outputCount() == 3,
                "bank output is a raw material stack");
        require(plan.consumedAtoms().equals(Map.of("Si", 3, "O", 6)), "bank consumes exact formula proportions");
        require(plan.remainingAtoms().equals(Map.of("Si", 1, "O", 1)), "bank preserves excess atoms");
        require(plan.energyCost() == 900, "quartz bank cost uses 100 FE per atom");

        var graphite = MaterialBlueprint.graphite();
        var diamond = MaterialBlueprint.diamond();
        require(graphite.composition().equals(diamond.composition()), "carbon structures share composition");
        require(!graphite.structure().equals(diamond.structure()), "graphite and diamond retain distinct structures");

        var incomplete = new MaterialBlueprint("quartz", 1, Map.of("Si", 1), 1,
                "", "unknown", "");
        var preservedStocks = new java.util.HashMap<>(Map.of("Si", 8));
        require(MaterialBankContract.plan(incomplete, preservedStocks, 1, 1000).isEmpty(),
                "bank rejects incomplete blueprints");
        require(preservedStocks.equals(Map.of("Si", 8)), "rejection leaves element stock untouched");
        require(MaterialBankContract.plan(quartz, Map.of("Si", 4, "O", 5), 3, 1000).isEmpty(),
                "bank rejects shortages without a partial plan");
        require(MaterialBankContract.plan(quartz, Map.of("Si", 4, "O", 7), 0, 1000).isEmpty(),
                "bank rejects zero-unit requests");
        require(MaterialBankContract.plan(quartz, Map.of("Si", 4, "O", -1), 1, 1000).isEmpty(),
                "bank rejects invalid stock counts");
        var mismatched = new MaterialBlueprint("quartz", 1, Map.of("C", 1), 1,
                "cubic_diamond", "unknown", "quantumindustries:quartz_mk3_characterization");
        require(MaterialBankContract.plan(mismatched, Map.of("C", 4), 1, 1000).isEmpty(),
                "bank rejects composition and structure mismatched with material ID");
        var energyShortageStocks = new java.util.HashMap<>(Map.of("Si", 1, "O", 2));
        require(MaterialBankContract.plan(quartz, energyShortageStocks, 1, 299).isEmpty(),
                "bank rejects insufficient FE credit");
        require(energyShortageStocks.equals(Map.of("Si", 1, "O", 2)), "energy rejection does not debit atoms");
        System.out.println("Material blueprint and atomic bank contract checks passed.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
