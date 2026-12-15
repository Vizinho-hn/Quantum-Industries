package br.com.quantumindustries.energy;

/** Forge Energy values used by both forms of the primary cell. */
public final class VoltaicCharge {
    public static final int CAPACITY = 5_000;
    public static final int MAX_OUTPUT = 4;
    public static final String STORAGE_KEY = "stored_fe";

    private VoltaicCharge() {}

    public static int clamp(int amount) {
        return Math.clamp(amount, 0, CAPACITY);
    }

    public static int percent(int amount) {
        return clamp(amount) * 100 / CAPACITY;
    }

    public static int stage(int amount) {
        if (amount <= 0) return 0;
        return amount <= CAPACITY / 2 ? 1 : 2;
    }
}
