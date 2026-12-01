package br.com.quantumindustries.research;

import java.util.Map;
import java.util.Objects;

/** Versioned material data exported after a complete MK3 characterization. */
public record MaterialBlueprint(String materialId, int version, Map<String, Integer> composition,
        int proportionBasis, String structure, String purity, String evidence) {
    public static final int CURRENT_VERSION = 1;

    public MaterialBlueprint {
        composition = Map.copyOf(composition);
        Objects.requireNonNull(materialId);
        Objects.requireNonNull(structure);
        Objects.requireNonNull(purity);
        Objects.requireNonNull(evidence);
    }

    public boolean complete() {
        return version == CURRENT_VERSION && !materialId.isBlank() && proportionBasis > 0
                && !composition.isEmpty() && composition.values().stream().allMatch(amount -> amount > 0)
                && !structure.isBlank() && !evidence.isBlank() && "unknown".equals(purity)
                && supportedMaterial();
    }

    private boolean supportedMaterial() {
        return switch (materialId) {
            case "quartz" -> composition.equals(Map.of("Si", 1, "O", 2)) && proportionBasis == 3
                    && "trigonal".equals(structure) && "quantumindustries:quartz_mk3_characterization".equals(evidence);
            case "graphite" -> composition.equals(Map.of("C", 1)) && proportionBasis == 1
                    && "hexagonal_layered".equals(structure) && "quantumindustries:carbon_structure_reference".equals(evidence);
            case "diamond" -> composition.equals(Map.of("C", 1)) && proportionBasis == 1
                    && "cubic_diamond".equals(structure) && "quantumindustries:carbon_structure_reference".equals(evidence);
            default -> false;
        };
    }

    public boolean conservesFormulaUnits() {
        return complete() && composition.values().stream().mapToInt(Integer::intValue).sum() == proportionBasis;
    }

    public static MaterialBlueprint quartz() {
        return new MaterialBlueprint("quartz", CURRENT_VERSION, Map.of("Si", 1, "O", 2), 3,
                "trigonal", "unknown", "quantumindustries:quartz_mk3_characterization");
    }

    public static MaterialBlueprint graphite() {
        return new MaterialBlueprint("graphite", CURRENT_VERSION, Map.of("C", 1), 1,
                "hexagonal_layered", "unknown", "quantumindustries:carbon_structure_reference");
    }

    public static MaterialBlueprint diamond() {
        return new MaterialBlueprint("diamond", CURRENT_VERSION, Map.of("C", 1), 1,
                "cubic_diamond", "unknown", "quantumindustries:carbon_structure_reference");
    }
}
