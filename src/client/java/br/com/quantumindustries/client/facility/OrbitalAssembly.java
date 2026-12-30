package br.com.quantumindustries.client.facility;

import java.util.List;

/** One continuous construction front per builder. Times are measured in controller ticks. */
record OrbitalAssembly(int id, int layer, int first, int count, int start, double ticksPerSector) {
    static final int SECTORS = 40;
    static final List<OrbitalAssembly> ROUTES = List.of(
            new OrbitalAssembly(0, 0,  0, 20,  79, 5.6),
            new OrbitalAssembly(1, 0, 20, 20, 107, 5.6),
            new OrbitalAssembly(2, 1,  0, 20, 144, 5.9),
            new OrbitalAssembly(3, 1, 20, 20, 186, 5.9),
            new OrbitalAssembly(4, 2,  0, 16, 244, 6.2),
            new OrbitalAssembly(5, 2, 16, 14, 287, 6.2),
            new OrbitalAssembly(6, 2, 30, 10, 333, 5.4));

    private static final double RAMP = 7;
    double finish() { return start + count*ticksPerSector + RAMP; }

    // Integrate a trapezoidal velocity profile. Panel hinges and the tool use this same coordinate.
    double advance(double tick) {
        double elapsed = tick-start, remaining = finish()-tick;
        if (elapsed <= 0) return 0;
        if (remaining <= 0) return count;
        if (elapsed < RAMP) return elapsed*elapsed / (2*RAMP*ticksPerSector);
        if (remaining < RAMP) return count - remaining*remaining / (2*RAMP*ticksPerSector);
        return (elapsed-RAMP*.5) / ticksPerSector;
    }
}
