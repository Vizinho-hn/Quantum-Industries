package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import net.minecraft.world.phys.Vec3;

/** The four pickup lights latch to server marks. Only the dot between readings is interpolated. */
final class BeamlineRenderer {
    private BeamlineRenderer() {}
    private static final int ICE = 0x6fffe4;
    private static Vec3 point(double t, int r, double y) {
        double distance = (t + 8 * r) % (8 * r);
        int side = (int) (distance / (2 * r));
        double p = distance - 2 * side * r;
        double x = Math.min(r, p), z = Math.max(0, p - r);
        if (Math.abs(p - r) < .33) {
            double a = (p - r + .33) * Math.PI / 1.32;
            x = r - .33 + .33 * Math.sin(a);
            z = .33 - .33 * Math.cos(a);
        }
        z -= r;
        for (int i = 0; i < side; i++) {
            double prev = x;
            x = -z;
            z = prev;
        }
        return new Vec3(.5 - x, y, .5 + r + z);
    }
    static void draw(BeamMesh mesh, FacilityRenderer.Frame f) {
        int r = 4 + f.tier * 3, h = 1 + f.tier;
        double y = h + .548;
        double distance = 8 * r * f.fraction;
        for (int sector = 0; sector < 4; sector++) {
            boolean lit = f.step >= (sector + 1) * 1000;
            boolean next = f.active && sector == f.step / 1000;
            if (!lit && !next) continue;
            var corner = new Vec3(.5 + (sector < 2 ? -r : r), 2 * h + .55,
                    .5 + (sector == 0 || sector == 3 ? 0 : 2 * r));
            int ink = lit ? ICE : 0xffd28b;
            FacilityRenderer.ring(mesh, corner, .46, ink, .060);
            if (lit) mesh.beam(corner.add(0, .39, 0), corner.add(0, .52, 0), .15, ICE, 250);
            if (next) mesh.sparkle(corner.add(0, .57, 0), .20 + .06 * Math.sin(f.motion * .3), ink);
        }
        var chamber = new Vec3(.5, h + .55, r + .5);
        for (int i = 0; i < f.step / 1000; i++) {
            double a = i * Math.PI / 2;
            mesh.sparkle(chamber.add(.18 * Math.cos(a), 0, .18 * Math.sin(a)), .14, ICE);
        }
        if (!f.active) return;
        // The low-energy pilot trace is inside the guide. The brighter packet follows the work counter.
        var previous = point(0, r, y);
        for (int i = 1; i <= 8 * r; i++) {
            int start = i - 1;
            if (i % (2 * r) == r || start % (2 * r) == r) {
                for (int k = 1; k < 4; k++) {
                    var next = point(start + k * .25, r, y);
                    mesh.beam(previous, next, .023, ICE, 109);
                    previous = next;
                }
            }
            var next = point(i, r, y);
            mesh.beam(previous, next, .023, ICE, 109);
            previous = next;
        }
        var tip = point(distance, r, y);
        mesh.sparkle(tip, .47, 0xe3fff9);
        mesh.beam(tip.add(0, -.145, 0), tip.add(0, .145, 0), .162, 0xffffff, 254);
        previous = tip;
        for (int i = 1; i <= 24; i++) {
            var next = point(distance - i * .19, r, y);
            mesh.beam(previous, next, .172 - i * .006, i < 5 ? 0xffffff : ICE, 255 - 5 * i);
            if (i % 6 == 1) mesh.sparkle(next, .19, ICE);
            previous = next;
        }
        FacilityRenderer.ring(mesh, chamber, .215, ICE, .023);
    }
}
