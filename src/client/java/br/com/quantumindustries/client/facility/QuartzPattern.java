package br.com.quantumindustries.client.facility;

import java.util.List;

/** First-order powder diffraction for four selected alpha-quartz planes. No RF or production dependency. */
public final class QuartzPattern {
    public record Line(String plane, double spacing, double twoTheta, double radius, int rgb) {}
    // Approximate room-temperature hexagonal cell, in angstroms. The flat detector is 100 mm away.
    private static final double A = 4.913, C = 5.405, DISTANCE = 100;
    public static final double RADIUS_MM = 138;
    public static final List<QuartzPattern> PRESETS = List.of(new QuartzPattern(1.00), new QuartzPattern(1.25),
            new QuartzPattern(1.5406));
    public static final QuartzPattern REFERENCE = PRESETS.getLast();
    public final double wavelength;
    public final List<Line> lines;

    private QuartzPattern(double wavelength) {
        this.wavelength = wavelength;
        lines = List.of(line(1, 0, 0, 0xffb873), line(1, 0, 1, 0xe2a0ff),
                line(1, 1, 0, 0x87baff), line(1, 1, 2, 0x5ff5d0));
    }

    private Line line(int h, int k, int l, int rgb) {
        double invD2 = 4.0 * (h * h + h * k + k * k) / (3 * A * A) + l * l / (C * C);
        double d = 1 / Math.sqrt(invD2);
        double angle = 2 * Math.asin(wavelength / (2 * d));
        return new Line("(" + h + k + l + ")", d, Math.toDegrees(angle), DISTANCE * Math.tan(angle), rgb);
    }
}
