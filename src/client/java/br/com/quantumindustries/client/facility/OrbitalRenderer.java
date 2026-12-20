package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.facility.OrbitalStructure;
import net.minecraft.world.phys.Vec3;

/** A signal travels only over a meridian actually selected by the server. No display entities. */
final class OrbitalRenderer {
    private static final int[] LIGHT = {0x70ffdd, 0xffb25d, 0x8ad8ff};
    private static final Vec3[] NORMAL = {new Vec3(0, 0, -1), new Vec3(-1, 0, 0),
            new Vec3(0, 0, 1), new Vec3(1, 0, 0)};
    private OrbitalRenderer() {}

    private static Vec3 point(double a, double r, double y) {
        return new Vec3(.5 - Math.sin(a) * r, y, .5 - Math.cos(a) * r);
    }
    private static void packet(BeamMesh mesh, Vec3 a, Vec3 b, double phase, int color) {
        Vec3 p = a.lerp(b, phase);
        mesh.beam(p, a.lerp(b, Math.min(1, phase + .082)), .074, color, 234);
        mesh.sparkle(p, .115, 0xe1fff8);
    }

    static void draw(BeamMesh mesh, FacilityRenderer.Frame f) {
        for (int card = 0; card < 4; card++) {
            boolean active = (f.meridians & 1 << card) != 0;
            Vec3 normal = NORMAL[card];
            for (int band = 0; band < 3; band++) {
                int mask = 1 << (4 * band + card);
                if ((f.orbits & mask) == 0) continue;
                int color = LIGHT[band];
                double radius = OrbitalStructure.radius(band);
                double y = OrbitalStructure.level(band) + .5;
                Vec3 origin = new Vec3(.5, y, .5);
                Vec3 lamp = origin.add(normal.scale(radius + .59));
                boolean ready = (f.online & mask) != 0;
                mesh.sparkle(lamp, active ? .27 : .15, ready ? color : 0xff744e);
                if (!active || !ready) continue;
                double t = (f.motion / 56d + card * .25 + band * .08) % 1;
                double angle = Math.PI * .5 * (card - .5);
                Vec3 last = point(angle, radius + 1.12, y);
                // A short moving stroke follows the outer edge without obscuring the block silhouette.
                for (int i = 1; i <= 16; i++) {
                    Vec3 next = point(angle + Math.PI * i / 32, radius + 1.12, y);
                    double amount = (t + 1 - i / 16d) % 1;
                    mesh.beam(last, next, .061, color, (int) (85 + 164 * Math.max(0, 1 - amount * 5)));
                    last = next;
                }
                Vec3 a = origin.add(normal.scale(.65)).add(0, -.63, 0);
                Vec3 b = origin.add(normal.scale(radius - .10)).add(0, -.63, 0);
                mesh.beam(a, b, .043, color, 145);
                packet(mesh, a, b, band == 1 ? t : 1 - t, color);
                if (band == 2) packet(mesh, a, b, (.5 + t) % 1, color);
            }
        }
        if (f.meridians == 0) return;
        double time = f.motion / 90;
        Vec3 top = new Vec3(.5, 16.1, .5), base = new Vec3(.5, 2.3, .5);
        for (int i = 0; i < 8; i++) {
            double t = (time + i / 8d) % 1;
            double a = t * Math.TAU * 2;
            Vec3 p = top.lerp(base, t).add(.75 * Math.cos(a), 0, .75 * Math.sin(a));
            mesh.beam(p, p.add(0, .44, 0), .069, 0xaffffb, 229);
        }
        // The three axes share one hub. The number of bright packets gives the current concurrency.
        Vec3 hub = new Vec3(.5, 13.4, .5);
        for (int axis = 0; axis < 3; axis++) {
            double angle = time * (axis == 1 ? -1 : 1) + axis * Math.TAU / 3;
            Vec3 u = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 v = new Vec3(-Math.sin(angle) * .6, .8, Math.cos(angle) * .6);
            double radius = 1.15 + axis * .38;
            Vec3 last = hub.add(u.scale(radius));
            for (int i = 1; i <= 24; i++) {
                double beta = Math.TAU * i / 24;
                Vec3 next = hub.add(u.scale(Math.cos(beta) * radius)).add(v.scale(Math.sin(beta) * radius));
                mesh.beam(last, next, .041, LIGHT[axis], 200);
                last = next;
            }
            for (int i = 0; i < 4; i++) {
                if ((f.meridians & 1 << i) == 0) continue;
                double a = time * 4 + i * Math.PI / 2;
                mesh.sparkle(hub.add(u.scale(Math.cos(a) * radius)).add(v.scale(Math.sin(a) * radius)), .22, LIGHT[axis]);
            }
        }
    }
}
