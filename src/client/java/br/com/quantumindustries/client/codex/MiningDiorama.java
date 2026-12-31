package br.com.quantumindustries.client.codex;

import br.com.quantumindustries.client.render.MachinePose;
import br.com.quantumindustries.production.MiningCycle;
import br.com.quantumindustries.production.MiningCycle.Phase;
import java.util.ArrayList;
import java.util.List;

/** A local loop of the first copper cut. Only immutable positions cross into the Codex render pass. */
public record MiningDiorama(Phase phase, MiningCycle.Pose head) {
    private static final List<MiningDiorama> TRIP = firstTrip();

    private static List<MiningDiorama> firstTrip() {
        var trip = new ArrayList<MiningDiorama>();
        var demo = new MiningCycle(1);
        while (demo.cursor() == 0) {
            var step = new MiningDiorama(demo.phase(), demo.pose(0));
            trip.add(step);
            if (demo.phase() == Phase.UNLOAD) {
                for (int i = 1; i < 90; i++) trip.add(step);
                demo.emptied();
            } else if (demo.drive(.065, 3)) {
                if (demo.phase() == Phase.CUT) demo.cut(false);
                else demo.completeMotion();
            }
        }
        return List.copyOf(trip);
    }

    public static MachinePose clock(long elapsedNanos) {
        long duration = TRIP.size() * 1_000_000_000L / 60;
        float progress = (float) (Math.floorMod(elapsedNanos, duration) / (double) duration);
        return new MachinePose(true, progress * 6, progress, 0, 0, true);
    }

    public static MiningDiorama at(float progress) {
        return TRIP.get(Math.clamp((int) (progress * TRIP.size()), 0, TRIP.size() - 1));
    }

    public boolean hasOre() { return phase == Phase.OUT || phase == Phase.LOWER || phase == Phase.CUT; }
    public boolean loaded() { return phase == Phase.LIFT || phase == Phase.BACK || phase == Phase.TIP || phase == Phase.UNLOAD; }
}
