package br.com.quantumindustries.production;

/** One positively driven carriage. Only the server advances the stroke or acknowledges a cut. */
public final class MiningCycle {
    public enum Phase { OUT, LOWER, FEED, CUT, LIFT, BACK, TIP, UNLOAD, RESET, DONE }
    public record Payload(double y, double z, double angle) {}
    public record Pose(double x, double y, double z, double tilt, double spin, double fall) {
        public double bucketAngle() { return -62 * tilt; }
        public double payout(int depthLimit) { return (HOME - y) / (HOME + depthLimit - 1); }

        /** Centre in sixteenths of a block, relative to the head. Clear the rim before falling. */
        public Payload payload(double height) {
            double rest = 10.03 + height / 2;
            double arm = (rest - 11.5) * (1 - tilt) + 7.4 * tilt;
            double angle = Math.toRadians(bucketAngle());
            double y = 11.5 + Math.cos(angle) * arm;
            double z = 8 + Math.sin(angle) * arm;
            double tray = 14.53 + height / 2 - HOME * 16;
            double centre = 3.5 - DOCK_Z * 16;
            return new Payload(y + (tray - y) * fall * fall, z + (centre - z) * fall * (2 - fall),
                    bucketAngle() * Math.max(0, 1 - 4 * fall));
        }
    }
    public static final double HOME = 1.25;
    // Leave four model units between the cutter and the falling ore at the receiving tray.
    public static final double DOCK_Z = .25;
    private static final double RELEASE = .55;
    private final MiningRig rig;
    private int cursor, closed;
    private Phase phase = Phase.OUT;
    private double stroke;

    public MiningCycle(int radius) { rig = MiningRig.of(radius); }
    public MiningRig rig() { return rig; }
    public int cursor() { return cursor; }
    public int closed() { return closed; }
    public Phase phase() { return phase; }
    public double stroke() { return stroke; }
    public int signal(boolean carrying) {
        if (phase == Phase.DONE) return 15;
        if (phase == Phase.UNLOAD && carrying) return 14;
        return 13 * cursor / (rig.capacity() - 1);
    }
    public MiningRig.Cell cell() { return rig.cell(Math.min(cursor, rig.capacity() - 1)); }
    public boolean parked() { return phase == Phase.DONE || phase == Phase.OUT && stroke == 0; }
    public boolean returning() {
        return switch (phase) {
            case LIFT, BACK, TIP, UNLOAD, RESET -> true;
            default -> false;
        };
    }
    public int load() {
        return phase == Phase.DONE || phase == Phase.UNLOAD ? 0
                : 6 * rig.radius() + 2 * ((cell().depth() - 1) / 12);
    }

    public static MiningCycle restore(int radius, int cursor, int closed, String phase, double stroke) {
        var cycle = new MiningCycle(radius);
        cycle.cursor = Math.clamp(cursor, 0, cycle.rig.capacity());
        cycle.closed = closed & ((1 << cycle.rig.columns()) - 1);
        Phase saved;
        try {
            saved = Phase.valueOf(phase);
        } catch (IllegalArgumentException invalid) {
            saved = Phase.OUT;
        }
        cycle.phase = cycle.cursor == cycle.rig.capacity() ? Phase.DONE : saved;
        if (cycle.phase == Phase.DONE) cycle.cursor = cycle.rig.capacity();
        cycle.stroke = Double.isFinite(stroke) ? Math.clamp(stroke, 0, 1) : 0;
        return cycle;
    }

    // Convert paid local shaft radians to linear motion. The governor caps speed, never grants work.
    public boolean drive(double radians, double hardness) {
        if (!Double.isFinite(radians) || radians <= 0 || load() == 0) return false;
        var cell = cell();
        double advance = switch (phase) {
            case OUT, BACK -> Math.min(.19, radians * .42) / (cell.distance() - DOCK_Z);
            case LOWER, LIFT -> Math.min(.24, radians * .38) / (HOME - cell.top());
            case FEED -> Math.min(.16, radians * .25);
            case CUT -> Math.min(.065, radians / (3 + 2 * Math.clamp(hardness, 0, 50)));
            case TIP -> Math.min(.05, radians * .12);
            case RESET -> Math.min(.10, radians * .20);
            default -> 0;
        };
        if (!Double.isFinite(advance)) return false;
        stroke = Math.min(1, stroke + advance);
        return stroke == 1;
    }

    /** A protected or flooded column stays closed at all deeper levels of this run. */
    public void closeColumn() {
        if ((phase != Phase.OUT && phase != Phase.CUT) || stroke < 1)
            throw new IllegalStateException("Column can only close on arrival or at the end of a cut");
        closed |= 1 << cell().column();
        if (phase == Phase.OUT) enter(Phase.BACK);
        else enter(Phase.LIFT);
    }

    public void restartCut() {
        if (phase == Phase.CUT) stroke = 0;
    }

    public void cut(boolean canContinue) {
        if (phase != Phase.CUT || stroke < 1) throw new IllegalStateException("Unpaid cut");
        if (canContinue && cell().depth() % rig.radius() != 0) {
            cursor++;
            enter(Phase.FEED);
        } else enter(Phase.LIFT);
    }

    public void completeMotion() {
        if (stroke < 1) throw new IllegalStateException("Unpaid travel");
        switch (phase) {
            case OUT -> enter(Phase.LOWER);
            case LOWER, FEED -> enter(Phase.CUT);
            case LIFT -> enter(Phase.BACK);
            case BACK -> enter(Phase.TIP);
            case TIP -> enter(Phase.UNLOAD);
            case RESET -> next();
            default -> throw new IllegalStateException("Expected a moving stage");
        }
    }

    public void emptied() {
        if (phase != Phase.UNLOAD) throw new IllegalStateException("Skip away from discharge chute");
        enter(Phase.RESET);
    }

    private void next() {
        do {
            cursor++;
        } while (cursor < rig.capacity() && (closed & (1 << cell().column())) != 0);
        enter(cursor == rig.capacity() ? Phase.DONE : Phase.OUT);
    }

    private void enter(Phase next) { phase = next; stroke = 0; }

    /** The crosshead first travels down the rails, then across the beam. Never swing over a post. */
    public Pose pose(double prediction) {
        var cell = cell();
        double t = Math.clamp(stroke + prediction, 0, 1);
        double travel = switch (phase) {
            case OUT -> t;
            case BACK -> 1 - t;
            case LOWER, CUT, FEED, LIFT -> 1;
            default -> 0;
        };
        double path = DOCK_Z + travel * (cell.distance() - DOCK_Z);
        double z = Math.min(path, cell.z());
        double x = Math.copySign(path - z, cell.x());
        double y = switch (phase) {
            case LOWER -> HOME + (cell.top() - HOME) * t;
            case FEED -> cell.top() + 1 - t;
            case CUT -> cell.top();
            case LIFT -> cell.top() + (HOME - cell.top()) * t;
            default -> HOME;
        };
        double tilt = switch (phase) {
            case TIP -> Math.min(1, t / RELEASE);
            case UNLOAD -> 1;
            case RESET -> 1 - t;
            default -> 0;
        };
        double fall = phase == Phase.UNLOAD ? 1 : phase == Phase.TIP ? Math.max(0, (t - RELEASE) / (1 - RELEASE)) : 0;
        return new Pose(x, y, z, tilt * tilt * (3 - 2 * tilt), phase == Phase.CUT ? 1080 * t : 0, fall);
    }
}
