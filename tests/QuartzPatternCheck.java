package br.com.quantumindustries.client.facility;

/** Independent numerical checkpoints for the 100 mm flat detector, in the same units as the panel. */
public final class QuartzPatternCheck {
    private static void near(double actual, double expected, double tolerance, String name) {
        if (!Double.isFinite(actual) || Math.abs(actual - expected) > tolerance)
            throw new AssertionError(name + " expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        var settings = QuartzPattern.PRESETS;
        String[] planes = {"(100)", "(101)", "(110)", "(112)"};
        double[] spacing = {4.2548, 3.3432, 2.4565, 1.8178};
        double[] referenceAngles = {20.8611, 26.6421, 36.5498, 50.1445};
        double[][] radii = {{24.003, 30.960, 43.457, 62.321},
                {30.371, 39.490, 56.530, 84.568}, {38.108, 50.168, 74.131, 119.788}};
        if (settings.size() != radii.length || QuartzPattern.REFERENCE != settings.getLast())
            throw new AssertionError("The world and the default local view must share a reference");
        near(QuartzPattern.REFERENCE.wavelength, 1.5406, 1e-8, "reference wavelength");
        for (int preset = 0; preset < settings.size(); preset++) {
            var pattern = settings.get(preset);
            if (pattern.lines.size() != planes.length) throw new AssertionError("Selected planes");
            for (int i = 0; i < planes.length; i++) {
                var line = pattern.lines.get(i);
                if (!line.plane().equals(planes[i]) || line.radius() >= QuartzPattern.RADIUS_MM)
                    throw new AssertionError("Detector coverage " + line);
                near(line.spacing(), spacing[i], .00006, "d " + planes[i]);
                near(line.radius(), radii[preset][i], .00051, "R " + planes[i]);
                near(2 * line.spacing() * Math.sin(Math.toRadians(line.twoTheta() / 2)),
                        pattern.wavelength, 1e-9, "Bragg " + planes[i]);
                if (pattern == QuartzPattern.REFERENCE)
                    near(line.twoTheta(), referenceAngles[i], .00006, "diffraction angle " + planes[i]);
            }
        }
        System.out.println("PASS quartz diffraction, 4 planes at 3 wavelengths");
    }
}
