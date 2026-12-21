package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import net.minecraft.world.phys.Vec3;

/** One closed ring with a bright center and helical traces through the bore of the windings. */
final class FusionRenderer {
    private FusionRenderer() {}
    private static Vec3 point(Vec3 center, double radius, double a, double phase, double pitch) {
        double r = radius + pitch * Math.cos(phase);
        return center.add(r * Math.cos(a), pitch * 1.18 * Math.sin(phase), r * Math.sin(a));
    }

    static void draw(BeamMesh mesh, FacilityRenderer.Frame f) {
        double radius = 3 + 2 * f.tier;
        var center = new Vec3(.5, 2.5 + f.tier, 2.5 + radius);
        double t = f.motion * .13;
        double field = f.field;
        int steps = 64 + 24 * f.tier;
        int core = f.plasma ? 0xffebf9 : 0x90ecff;
        int edge = f.plasma ? 0xfb5fb7 : 0x40a8ec;
        double w = (.045 + .18 * field) * (f.plasma ? 1 : .58);
        for (int j = 0; j < steps; j++) {
            double a = j * Math.TAU / steps, b = (j + 1) * Math.TAU / steps;
            var p = point(center, radius, a, 0, 0);
            var q = point(center, radius, b, 0, 0);
            double spread = w * (1 + .074 * Math.sin(a * 8 - t * 2));
            mesh.beam(p, q, spread * 2.48, 0x8548f7, 68);
            mesh.beam(p, q, spread * 1.56, edge, 182);
            mesh.beam(p, q, spread * .61, core, 245);
        }
        for (int strand = 0; strand < 3; strand++) {
            double start = Math.TAU * strand / 3 + t * .7;
            double pitch = (f.plasma ? .39 : .29) * field;
            var prev = point(center, radius, 0, start, pitch);
            for (int j = 1; j <= steps; j++) {
                double a = j * Math.TAU / steps;
                var next = point(center, radius, a, start + 5 * a, pitch);
                mesh.beam(prev, next, .023 + .011 * field, strand == 0 ? 0x80edff : edge, 182);
                prev = next;
            }
        }
        for (int i = 0; i < 6 + 2 * f.tier; i++) {
            double a = t * .52 + i * Math.TAU / (6 + 2 * f.tier);
            var head = point(center, radius, a, a * 5 + t * .7, .42 * field);
            var tail = point(center, radius, a - .1, (a - .1) * 5 + t * .7, .42 * field);
            mesh.beam(head, tail, .056, core, 230);
            mesh.sparkle(head, .11, core);
        }
    }
}
