package br.com.quantumindustries.client.facility;

/** Dimensions in block units. Both end windings sit at the existing solenoid levels. */
record PenningDisplay(double radius, float depth, int sectors, float pickup) {
    private static final PenningDisplay[] SIZES = {
            new PenningDisplay(1.72, .64f, 12, 1.02f),
            new PenningDisplay(2.07, .78f, 16, 1.43f),
            new PenningDisplay(2.69, 1.03f, 20, 1.86f)
    };
    static PenningDisplay of(int tier) { return SIZES[tier]; }
    double inside() { return radius - depth * 3 / 16; }
    float chord(int layer, int index) {
        double width = 2 * inside() * Math.tan(Math.PI / sectors);
        // Clip the two shoulders of each opening to keep a full block of clearance for a fin.
        if (open(layer, index + 1) || open(layer, index - 1)) width = Math.min(width, .64);
        return (float) width;
    }
    double seat() { return 1.5 + pickup * 13 / 16; }

    // The smallest plant has its optional coolers in the two lateral windows of the lower winding.
    boolean open(int layer, int index) {
        return layer == 1 && sectors == 12 && Math.floorMod(index, sectors / 2) == sectors / 4;
    }
    int lamps(int layer) { return sectors - (open(layer, sectors / 4) ? 2 : 0); }
    int illuminated(int layer, int reserve, int capacity) {
        return Math.ceilDiv(Math.clamp(reserve, 0, capacity) * lamps(layer), capacity);
    }
    static boolean coincidence(float elapsed) { return elapsed >= 0 && elapsed < 14; }
}
