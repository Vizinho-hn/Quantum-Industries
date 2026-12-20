package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import net.minecraft.world.phys.Vec3;

/** One illuminated bar per paid rescue. Only the current printing operation projects a silhouette. */
final class EchoRenderer {
    private EchoRenderer() {}
    private static final int AQUA = 0x6cf5eb, IVORY = 0xfff0cc, DEEP = 0x37aaca;

    static void draw(BeamMesh mesh, FacilityRenderer.Frame f) {
        Vec3 pad = new Vec3(.5, 1.035, 1.5);
        for (int k = 0; k < f.echoes; k++) {
            var mark = pad.add(-.27 + k * .21, 0, -.70);
            mesh.beam(mark, mark.add(.12, 0, 0), .022, IVORY, 255);
        }
        if (f.returnFlash > 0) {
            double t = 1 - f.returnFlash;
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.TAU / 8 + t;
                var p = pad.add(.41 * Math.cos(angle), 0, .41 * Math.sin(angle));
                mesh.beam(p, p.add(0, 1.9, 0), f.returnFlash * .045, AQUA, 160);
                mesh.sparkle(p.add(0, 1.9 * t, 0), f.returnFlash * .115, IVORY);
            }
            FacilityRenderer.ring(mesh, pad.add(0, 1.9 * t, 0), .44, IVORY, .026 * f.returnFlash);
            return;
        }
        if (!f.active) return;
        var source = pad.add(0, 1.92, 0);
        double scan = .5 - .5 * Math.cos(f.motion * Math.TAU / 66);
        var center = pad.add(0, .08 + 1.71 * scan, 0);
        double radius = scan > .75 ? .31 : scan < .38 ? .32 : .453;
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2 + f.motion * .066;
            var to = center.add(radius * Math.cos(a), 0, radius * Math.sin(a));
            mesh.beam(source, to, .011, DEEP, 128);
            mesh.sparkle(to, .06, IVORY);
        }
        FacilityRenderer.ring(mesh, center, radius, AQUA, .018);
        for (int row = 0; row < 32; row++) {
            double height = row / 32d;
            if (height > f.fraction && Math.abs(height - scan) > .04) continue;
            double w = row < 12 || row >= 24 ? .21 : .406;
            double d = row < 24 ? .105 : .21;
            Vec3 base = pad.add(0, .08 + height * 1.71, 0);
            int color = Math.abs(height - scan) < .035 ? IVORY : row == 27 || row == 28 ? AQUA : DEEP;
            for (int side : new int[]{-1, 1}) {
                var edge = base.add(side * w, 0, 0);
                mesh.beam(edge.add(0, 0, -d), edge.add(0, 0, d), .014, color, 157);
                var p = base.add(0, 0, side * d);
                var split = p.add(row < 12 ? .021 : 0, 0, 0);
                mesh.beam(p.add(-w, 0, 0), p.add(row < 12 ? -.021 : 0, 0, 0), .017, color, 180);
                mesh.beam(split, p.add(w, 0, 0), .017, color, 180);
            }
        }
    }
}
