package br.com.quantumindustries.menu;

/** Places of the panels of the two generators that burn coal and lava, shared by the slots and the drawing. */
public final class BurnerLayout {
    public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
    public static final int FUEL_X = 17, FUEL_Y = 28, LAVA_X = 64, LAVA_Y = 25, EMPTY_X = 64, EMPTY_Y = 47;
    public static final int FLAME_X = 18, FLAME_Y = 49, FLAME_W = 13, FLAME_H = 14;
    public static final int TANK_X = 47, TANK_Y = 22, TANK_W = 11, TANK_H = 44;
    public static final int PROGRESS_X = 92, PROGRESS_Y = 35, PROGRESS_W = 50, PROGRESS_H = 18;
    public static final int RATE_X = 90, RATE_Y = 24, RATE_W = 54;
    public static final int ENERGY_X = 152, ENERGY_Y = 22, ENERGY_W = 11, ENERGY_H = 44;
    /** Choice of fuel, only in the Thermal Generator. */
    public static final int MODE_X = 24, MODE_Y = 68, MODE_W = 132, MODE_H = 14;
    public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
    public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
    public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;

    private BurnerLayout() {}
}
