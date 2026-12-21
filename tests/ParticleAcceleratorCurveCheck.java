package br.com.quantumindustries.facility;

public final class ParticleAcceleratorCurveCheck {
    public static void main(String[] args) {
        int defFreq = AcceleratorPhysics.frequencyMHz(AcceleratorPhysics.DEFAULT_STEP);
        require(defFreq == 50, "default frequency is 50 MHz");
        int defPct = AcceleratorPhysics.efficiencyPercent(defFreq, 0, 0);
        require(defPct >= 60 && defPct <= 70, "default efficiency 60-70%: " + defPct);

        int wellPct = AcceleratorPhysics.efficiencyPercent(80, 0, 0);
        require(wellPct >= 85 && wellPct <= 95, "tuned peak 85-95%: " + wellPct);

        int optPct = AcceleratorPhysics.efficiencyPercent(80, AcceleratorPhysics.MAX_FINS, 0);
        require(optPct == 100, "optimized with 8 fins reaches 100%: " + optPct);

        for (int step = 0; step < AcceleratorPhysics.STEP_COUNT; step++) {
            int f = AcceleratorPhysics.frequencyMHz(step);
            int pct = AcceleratorPhysics.efficiencyPercent(f, 0, 0);
            require(pct >= 50, "minimum efficiency >= 50% at " + f + " MHz: " + pct);
        }

        double coldPeak = AcceleratorPhysics.resonantPeakMHz(0);
        double hotPeak = AcceleratorPhysics.resonantPeakMHz(500);
        require(hotPeak < coldPeak, "thermal drift lowers resonant peak");

        int odDelta = AcceleratorPhysics.heatDelta(120, 0, 0);
        require(odDelta > 0, "overdrive 120 MHz without fins heats up: " + odDelta);
        require(AcceleratorPhysics.regime(120, 0, 460) == AcceleratorPhysics.Regime.HEATING,
                "pre-trip warning state is HEATING");
        require(AcceleratorPhysics.regime(120, 0, AcceleratorPhysics.HEAT_TRIP) == AcceleratorPhysics.Regime.OVERDRIVE,
                "trip state is OVERDRIVE");

        require(AcceleratorPhysics.heatDelta(defFreq, 0, 0) <= 0, "default 50 MHz is thermally stable");
        require(AcceleratorPhysics.heatDelta(80, 0, 0) <= 0, "peak 80 MHz is thermally stable");

        double lowEff = AcceleratorPhysics.efficiency(20, 0, 0);
        double highEff = AcceleratorPhysics.efficiency(80, AcceleratorPhysics.MAX_FINS, 0);
        require(AcceleratorPhysics.quadrantFe(highEff) > 0 && AcceleratorPhysics.quadrantFe(highEff) <= AcceleratorPhysics.quadrantFe(lowEff),
                "higher efficiency reduces or preserves FE cost");
        require(AcceleratorPhysics.quadrantN2(highEff) > 0 && AcceleratorPhysics.quadrantN2(highEff) <= AcceleratorPhysics.quadrantN2(lowEff),
                "higher efficiency reduces or preserves N2 cost");
        require(AcceleratorPhysics.quadrantTicks(highEff) >= AcceleratorPhysics.BASE_QUADRANT_TICKS
                && AcceleratorPhysics.quadrantTicks(highEff) <= AcceleratorPhysics.quadrantTicks(lowEff),
                "higher efficiency reduces or preserves ticks");
    }

    private static void require(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }
}
