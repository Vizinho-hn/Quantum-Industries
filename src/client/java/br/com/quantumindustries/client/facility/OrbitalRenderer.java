package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.facility.OrbitalStructure;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

    // Three nested shells occupy the gap between the radiator and collector decks.
    private static final Vec3 HUB = new Vec3(.5, 13.5, .5);
    private static final int SEGMENTS = 24;
    private static final int[] STEEL = {0x243648, 0x364b60, 0x50667b, 0x8293a0};
    private static final int[] COPPER = {0x743e29, 0xa85b36, 0xd9854c, 0xffbc74};
    private static final int[] PLASMA = {0x147dba, 0x20c6de, 0x65f7ff, 0xdeffff};

    private static Vec3 surface(double angle, double latitude, double radius) {
        double r = radius * Math.cos(latitude);
        return HUB.add(r * Math.cos(angle), radius * Math.sin(latitude), r * Math.sin(angle));
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 v, int rgb) {
        out.addVertex(pose, (float) v.x, (float) v.y, (float) v.z)
                .setColor(0xff000000 | rgb).setUv(.5f, .5f).setOverlay(655360)
                .setLight(0xf000f0).setNormal(pose, 0, 1, 0);
    }

    private static void tile(PoseStack.Pose pose, VertexConsumer out, double a, double b,
                             double low, double high, double radius, int color) {
        vertex(pose, out, surface(a, low, radius), color);
        vertex(pose, out, surface(a, high, radius), color);
        vertex(pose, out, surface(b, high, radius), color);
        vertex(pose, out, surface(b, low, radius), color);
    }

    static void shell(PoseStack.Pose pose, VertexConsumer out, FacilityRenderer.Frame f) {
        double arc = Math.TAU / SEGMENTS;
        for (int i = 0; i < SEGMENTS; i++) {
            double a = i * arc;
            for (int row = -5; row < 5; row++) {
                double low = row * Math.PI / 12;
                double high = low + Math.PI / 12;
                int shade = Math.clamp((int) (1.6 + Math.cos(a + .7) + .24 * row), 0, 3);
                int color = STEEL[shade];
                if (f.meridians != 0) {
                    double wave = Math.cos(3 * a + row * .8 - f.motion * .09);
                    int glow = (int) (3.25 - Math.abs(row + .5) * .68 + wave * .95);
                    color = PLASMA[Math.clamp(glow, 0, 3)];
                }
                tile(pose, out, a, a + arc, low, high, 2.04, color);
                // Separated copper ribs leave windows into the luminous inner sphere.
                if (i % 3 == 0 || Math.abs(row + .5) > 3) {
                    tile(pose, out, a + .012, a + arc - .012, low + .01, high - .01, 2.34, STEEL[shade]);
                    tile(pose, out, a + .07, a + arc - .07, low + .018, high - .018, 2.37, COPPER[shade]);
                }
            }
            for (int side : new int[]{-1, 1}) {
                double rim = side * .47;
                tile(pose, out, a, a + arc, rim - .075, rim + .075, 2.46, COPPER[1 + i % 3]);
            }
        }
    }

    private static void armature(BeamMesh mesh, FacilityRenderer.Frame f) {
        for (int band = 0; band < 3; band++) {
            double y = OrbitalStructure.level(band) - .17;
            double radius = OrbitalStructure.radius(band) + .64;
            Vec3 last = point(0, radius, y);
            for (int i = 1; i <= 64; i++) {
                Vec3 next = point(Math.TAU * i / 64, radius, y);
                mesh.beam(last, next, .15, band == 1 ? 0xd48147 : 0x657f94, 235);
                last = next;
            }
        }
        for (int axis = 0; axis < 3; axis++) {
            double yaw = axis * Math.TAU / 3;
            Vec3 u = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3 v = new Vec3(-Math.sin(yaw) * .8, .6, Math.cos(yaw) * .8);
            double radius = 3.18 + axis * .43;
            Vec3 last = HUB.add(u.scale(radius));
            for (int i = 1; i <= 48; i++) {
                double angle = i * Math.TAU / 48;
                Vec3 next = HUB.add(u.scale(Math.cos(angle) * radius)).add(v.scale(Math.sin(angle) * radius));
                mesh.beam(last, next, .095, i % 4 == 0 ? 0xffbe73 : 0xa56b44, 250);
                if (f.meridians != 0) {
                    double phase = angle - f.motion * .06 - yaw;
                    mesh.beam(last, next, .16, 0x43eeff, (int) (98 + 84 * Math.cos(phase)));
                    if (Math.cos(phase) > .99) mesh.sparkle(next, .25, 0xfff7ce);
                }
                last = next;
            }
        }
    }

    static void draw(BeamMesh mesh, FacilityRenderer.Frame f) {
        if (f.brainBuilt) armature(mesh, f);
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
        if (f.brainBuilt) return;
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
