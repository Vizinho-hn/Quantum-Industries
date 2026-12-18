package br.com.quantumindustries.matter;

import br.com.quantumindustries.research.MaterialBankContract;
import br.com.quantumindustries.research.MaterialBlueprint;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A unit is an element equivalent. No balance or rounding can be transferred to another element. */
public final class ElementStock {
    public static final int LIMIT = 4096;
    public static final List<String> SYMBOLS = List.of("Cu", "Sn", "Fe", "Si", "O", "C");
    private final Map<String, Integer> balances = new LinkedHashMap<>();

    public ElementStock() { SYMBOLS.forEach(s -> balances.put(s, 0)); }
    public int get(String element) { return balances.getOrDefault(element, 0); }
    public Map<String, Integer> snapshot() { return Map.copyOf(balances); }
    void restore(String element, int value) {
        if (SYMBOLS.contains(element)) balances.put(element, Math.clamp(value, 0, LIMIT));
    }
    public boolean hasRoom(MatterMaterial material) {
        for (var entry : material.units().entrySet()) {
            if (!balances.containsKey(entry.getKey()) || entry.getValue() <= 0
                    || get(entry.getKey()) > LIMIT - entry.getValue()) return false;
        }
        return true;
    }
    boolean recover(MatterMaterial material) {
        if (!hasRoom(material)) return false;
        material.units().forEach((s, n) -> balances.put(s, get(s) + n));
        return true;
    }

    public Optional<MaterialBankContract.Plan> quote(MaterialBlueprint blueprint, long paidEnergy) {
        return MaterialBankContract.plan(blueprint, balances, 1, paidEnergy);
    }
    boolean debit(MaterialBlueprint blueprint, long paidEnergy) {
        // Recompute on the server at the point of use. No caller-supplied quote can be replayed.
        var plan = quote(blueprint, paidEnergy);
        if (plan.isEmpty()) return false;
        balances.putAll(plan.get().remainingAtoms());
        return true;
    }
}
