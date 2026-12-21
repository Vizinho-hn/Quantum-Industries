package br.com.quantumindustries.facility;

/**
 * Pure synchrotron RF resonance and thermal-drift model for the Particle Accelerator.
 * No Minecraft dependencies so the curve can be verified standalone.
 */
public final class AcceleratorPhysics {
    public static final int MIN_FREQ = 20;
    public static final int MAX_FREQ = 120;
    public static final int STEP_FREQ = 10;
    public static final int STEP_COUNT = 11;
    public static final int DEFAULT_STEP = 3; // 50 MHz

    public static final double NOMINAL_PEAK = 80.0;
    public static final double THERMAL_DRIFT_PER_HEAT = 0.015;
    public static final double HALF_WIDTH = 24.0;
    public static final int MAX_FINS = 8;

    public static final int BASE_QUADRANT_FE = 400;
    public static final int BASE_QUADRANT_N2 = 50;
    public static final int BASE_QUADRANT_TICKS = 20;

    public static final int HEAT_WARN = 450;
    public static final int HEAT_TRIP = 850;
    public static final int HEAT_RECOVER = 300;

    public enum Regime {
        UNDERTUNED,
        OPTIMAL,
        HEATING,
        OVERDRIVE
    }

    private AcceleratorPhysics() {}

    public static int frequencyMHz(int step) {
        return MIN_FREQ + STEP_FREQ * Math.clamp(step, 0, STEP_COUNT - 1);
    }

    public static double resonantPeakMHz(int heat) {
        return NOMINAL_PEAK - THERMAL_DRIFT_PER_HEAT * Math.clamp(heat, 0, 1000);
    }

    public static double efficiency(int freqMHz, int fins, int heat) {
        double f0 = resonantPeakMHz(heat);
        double df = freqMHz - f0;
        double lorentz = (HALF_WIDTH * HALF_WIDTH) / (df * df + HALF_WIDTH * HALF_WIDTH);
        double finBonus = 0.10 * (Math.clamp(fins, 0, MAX_FINS) / (double) MAX_FINS);
        return Math.clamp(0.50 + 0.40 * lorentz + finBonus, 0.50, 1.00);
    }

    public static int efficiencyPercent(int freqMHz, int fins, int heat) {
        return (int) Math.round(100.0 * efficiency(freqMHz, fins, heat));
    }

    public static int quadrantFe(double eff) {
        return (int) Math.ceil(BASE_QUADRANT_FE / Math.max(0.50, eff));
    }

    public static int quadrantN2(double eff) {
        return (int) Math.ceil(BASE_QUADRANT_N2 / Math.max(0.50, eff));
    }

    public static int quadrantTicks(double eff) {
        int raw = (int) Math.ceil(BASE_QUADRANT_TICKS / Math.max(0.50, eff));
        return Math.max(BASE_QUADRANT_TICKS, ((raw + 4) / 5) * 5);
    }

    public static int heatDelta(int freqMHz, int fins, int heat) {
        double f0 = resonantPeakMHz(heat);
        double eff = efficiency(freqMHz, fins, heat);
        int dissipation = 16 + 4 * Math.clamp(fins, 0, MAX_FINS);
        double overdrive = freqMHz > f0 + 10.0 ? 1.8 * (freqMHz - f0 - 10.0) : 0.0;
        int gain = (int) Math.round(10.0 + 16.0 * (1.0 - eff) + overdrive);
        return gain - dissipation;
    }

    public static Regime regime(int freqMHz, int fins, int heat) {
        if (heat >= HEAT_TRIP) return Regime.OVERDRIVE;
        if (heat >= HEAT_WARN || heatDelta(freqMHz, fins, heat) > 8) return Regime.HEATING;
        if (Math.abs(freqMHz - resonantPeakMHz(heat)) <= 10.0) return Regime.OPTIMAL;
        return Regime.UNDERTUNED;
    }
}
