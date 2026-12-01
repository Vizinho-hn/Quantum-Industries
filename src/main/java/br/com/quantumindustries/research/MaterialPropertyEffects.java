package br.com.quantumindustries.research;

/** Calibrated gameplay effects derived from the material catalog's 0–100 indices. */
public final class MaterialPropertyEffects {
    private MaterialPropertyEffects() {}

    /** Tough targets consume more impact charge, while harder tool steel reduces that cost. */
    public static int impactChargeCost(float targetHardness, int steelHardnessIndex) {
        int hardness = Math.clamp(steelHardnessIndex, 1, 100);
        if (!Float.isFinite(targetHardness) || targetHardness <= 0) return 1;
        return Math.clamp((int) Math.ceil(targetHardness * 100.0 / (hardness * 8.0)), 1, 12);
    }

    /** Full charge gives the design boost. Partial charge scales that boost linearly. */
    public static float impactSpeedMultiplier(int charge, int capacity) {
        if (capacity <= 0) return 1.0f;
        float fraction = Math.clamp((float) charge / capacity, 0.0f, 1.0f);
        return 1.0f + 0.75f * fraction;
    }

    /** Hot-work window in ticks. A 0–100 stability index maps to 15–35 seconds. */
    public static long hotWorkTicks(int thermalStabilityIndex) {
        return 300L + Math.clamp(thermalStabilityIndex, 0, 100) * 4L;
    }
}
