package br.com.quantumindustries.hydro;

/** Shared by the plant and its panel. One block of water is 1,000 mB and one block of height is one metre. */
public final class HydroModel {
    public static final int FULL_FLOW = 400, RATED_POWER = 2048, MIN_HEAD = 2;
    /** Water that falls one block to make 1 FE. */
    public static final double METRE_MB_PER_FE = 3.125;
    public static final int MAX_AREA = 1024;
    public static final int GATE_STEPS = 10;
    public static final double PUMP_COST = 1.25;

    private HydroModel() {}

    public static double power(double flow, double head) {
        return head < MIN_HEAD || flow <= 0 ? 0 : Math.min(RATED_POWER, flow * head / METRE_MB_PER_FE);
    }
    /** A tall fall reaches the rated power with less water, so the gates never waste any. */
    public static double usefulFlow(double head) {
        return head < MIN_HEAD ? 0 : Math.min(FULL_FLOW, RATED_POWER * METRE_MB_PER_FE / head);
    }
    /** Lifting water costs more than its fall returns, so the lake stores energy but never creates it. */
    public static double lift(double flow, double head) {
        return PUMP_COST * flow * head / METRE_MB_PER_FE;
    }
    /** A square metre of lake collects 1 mB per tick, twice as much in the rain and three times in a storm. */
    public static double inflow(int area, int weather) {
        return Math.min(MAX_AREA, Math.max(0, area)) * (1d + Math.clamp(weather, 0, 2));
    }
    /** Automatic operation spends what the lake receives and lets a low lake recover. */
    public static double sustainable(double inflow, double fill, int turbines) {
        return inflow / Math.max(1, turbines) * Math.clamp(2 * fill, .25, 1);
    }
}
