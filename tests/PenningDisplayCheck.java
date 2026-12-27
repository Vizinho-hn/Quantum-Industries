package br.com.quantumindustries.client.facility;

/** The coil modules must leave the optional fin blocks free, even on the five-block vessel. */
public final class PenningDisplayCheck {
    private static void require(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    public static void main(String[] args) {
        int sections = 0;
        for (int tier = 0; tier < 3; tier++) {
            var layout = PenningDisplay.of(tier);
            int r = tier + 2;
            require(layout.seat() < r + .5, "detector beyond the frame");
            for (int floor : new int[]{1, 2 * r - 1}) {
                int installed = 0;
                for (int i = 0; i < layout.sectors(); i++) {
                    if (layout.open(floor, i)) continue;
                    installed++;
                    double angle = i * Math.TAU / layout.sectors();
                    double half = layout.chord(floor, i) / 2;
                    double outer = layout.radius() + layout.depth() * 7.5 / 16;
                    // Project all corners of the jacket onto the two horizontal axes.
                    double minZ = Double.MAX_VALUE, maxX = 0;
                    for (double u : new double[]{-half, half}) {
                        for (double v : new double[]{layout.inside(), outer}) {
                            double x = Math.abs(v * Math.sin(angle) + u * Math.cos(angle));
                            double z = Math.abs(v * Math.cos(angle) - u * Math.sin(angle));
                            require(Math.max(x, z) <= r + .5, "winding outside the footprint");
                            minZ = Math.min(minZ, z);
                            maxX = Math.max(maxX, x);
                        }
                    }
                    if (floor == 1) require(maxX < r - .5 || minZ > .5, "coolant slot obstructed");
                }
                require(installed == layout.lamps(floor), "wrong meter length");
                sections += installed;
                int last = 0;
                for (int ticks = 0; ticks <= 100; ticks++) {
                    int n = layout.illuminated(floor, ticks, 100);
                    require(n >= last && n <= installed && (n == 0) == (ticks == 0), "invalid reserve gauge");
                    last = n;
                }
                require(last == installed, "full reserve");
            }
        }
        require(!PenningDisplay.coincidence(-1) && PenningDisplay.coincidence(0)
                && PenningDisplay.coincidence(13.9f) && !PenningDisplay.coincidence(14)
                && !PenningDisplay.coincidence(Float.POSITIVE_INFINITY), "pulse timing");
        System.out.println("PASS Penning display, " + sections + " modules, fin clearance, reserve and pulse timing");
    }
}
