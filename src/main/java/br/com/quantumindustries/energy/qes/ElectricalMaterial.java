package br.com.quantumindustries.energy.qes;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Relative resistivity at equal geometry and gameplay operating limits. */
public enum ElectricalMaterial {
    COPPER(1.0, 800, 1_000, true, 0.00393),
    SILVER(0.95, 750, 1_100, true, 0.00380),
    GOLD(1.45, 750, 750, true, 0.00340),
    ELECTRUM(1.8, 700, 650, true, 0.00180),
    CONSTANTAN(29.0, 650, 450, false, 0.00001),
    PORCELAIN(Double.POSITIVE_INFINITY, 600, 0, false, Double.NaN),
    EBONITE(Double.POSITIVE_INFINITY, 80, 0, false, Double.NaN),
    LEATHER(Double.POSITIVE_INFINITY, 120, 0, false, Double.NaN);

    public static final int REFERENCE_TEMP_C = 20;
    public static final int MIN_TEMP_C = -60;

    private final double relativeResistivity;
    private final int thermalLimitC;
    private final int currentLimitMa;
    private final boolean distributionConductor;
    private final double temperatureCoeffPerC;

    ElectricalMaterial(double relativeResistivity, int thermalLimitC, int currentLimitMa,
                       boolean distributionConductor, double temperatureCoeffPerC) {
        this.relativeResistivity = relativeResistivity;
        this.thermalLimitC = thermalLimitC;
        this.currentLimitMa = currentLimitMa;
        this.distributionConductor = distributionConductor;
        this.temperatureCoeffPerC = temperatureCoeffPerC;
    }

    public double relativeResistivity() { return relativeResistivity; }
    public double relativeConductance() { return 1 / relativeResistivity; }
    public int thermalLimitC() { return thermalLimitC; }
    public int currentLimitMa() { return currentLimitMa; }
    public boolean distributionConductor() { return distributionConductor; }
    public boolean conductive() { return Double.isFinite(relativeResistivity) && Double.isFinite(temperatureCoeffPerC); }
    public double temperatureCoeffPerC() { return temperatureCoeffPerC; }

    public static OptionalDouble resistanceMultiplier(ElectricalMaterial material, double temperatureC) {
        if (material == null || !material.conductive() || !Double.isFinite(temperatureC)) {
            return OptionalDouble.empty();
        }
        double clamped = Math.clamp(temperatureC, MIN_TEMP_C, material.thermalLimitC);
        return OptionalDouble.of(1.0 + material.temperatureCoeffPerC * (clamped - REFERENCE_TEMP_C));
    }

    public static OptionalInt resistanceMOhmAtTemperature(ElectricalMaterial material, int nominalMOhm,
                                                          double temperatureC) {
        if (nominalMOhm <= 0) return OptionalInt.empty();
        OptionalDouble mult = resistanceMultiplier(material, temperatureC);
        if (mult.isEmpty()) return OptionalInt.empty();
        if (Math.clamp(temperatureC, MIN_TEMP_C, material.thermalLimitC) == REFERENCE_TEMP_C) {
            return OptionalInt.of(nominalMOhm);
        }
        return OptionalInt.of(Math.max(1, (int) Math.round(nominalMOhm * mult.getAsDouble())));
    }

    /** Series thermocouple/bridge lead resistance scaling (exact nominal value at 20 C). */
    public static int coupleResistanceMOhm(int nominalMOhm, double copperShare, double temperatureC) {
        if (nominalMOhm <= 0) throw new IllegalArgumentException("Nominal resistance must be positive");
        double share = Math.clamp(copperShare, 0.0, 1.0);
        double cu = resistanceMultiplier(COPPER, temperatureC).orElse(1.0);
        double ct = resistanceMultiplier(CONSTANTAN, temperatureC).orElse(1.0);
        if (temperatureC == REFERENCE_TEMP_C) return nominalMOhm;
        return Math.max(1, (int) Math.round(nominalMOhm * (share * cu + (1.0 - share) * ct)));
    }
}
