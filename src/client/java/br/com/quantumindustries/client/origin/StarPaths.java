package br.com.quantumindustries.client.origin;

import br.com.quantumindustries.origin.SkyArray;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** Narrow crossed ribbons in world space. The display uses no entities, world edits or per-particle packets. */
final class StarPaths {
    private static final int GOLD = 0xFFCB65, ICE = 0x83FFED, WHITE = 0xFFEECF;
    private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);
    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    StarPaths(PoseStack.Pose pose, VertexConsumer out) {
        this.pose = pose;
        this.out = out;
    }
    static float ease(float u) {
        u = Math.clamp(u, 0f, 1f);
        return u * u * (3 - 2 * u);
    }
    void draw(ObservatoryRenderer.Frame f) {
        double t = f.elapsed;
        var focus = new Vec3(0, f.height, 0);
        if (f.show) {
            // After the message, leave just a small tilted system of stars above the lens.
            orbit(focus, f.time * Math.TAU / 240, .60, 0x47, f.samples);
            return;
        }
        double pulse = Math.sin(t * Math.TAU / 26);
        for (int i = 0; i < 4; i++) {
            var tone = SkyArray.sample(f.samples, i);
            if (tone == null || t <= 20 * i) continue;
            int color = tone.tint();
            var origin = new Vec3(i == 0 || i == 3 ? -2 : 2, 1.27, i < 2 ? -2 : 2);
            double k = ease((float) (t - 20 * i) / 16);
            var end = origin.lerp(focus, k);
            beam(origin, end, .061, color, 211);
            beam(origin, end, .018, WHITE, 194);
            double jet = ((t - 20 * i) % 34) / 34;
            sparkle(origin.lerp(end, jet), .145, color);
        }
        if (t > 64) {
            double r = .56 + 1.02 * ease((float) (t - 64) / 112) * (1 - ease((float) (t - 257) / 43));
            orbit(focus, t * Math.TAU / 155, r, (int) (107 + 23 * pulse), f.samples);
        }
        if (t > 100 && t < 242) {
            float reach = ease((float) (t - 100) / 84) * (1 - ease((float) (t - 203) / 39));
            var apex = focus.add(0, 9.5 * reach, 0);
            beam(focus, apex, .31 + .045 * pulse, ICE, 106);
            beam(focus, apex, .085, WHITE, 242);
            sparkle(apex, .54 * reach, WHITE);
            for (int i = 0; i < 11; i++) {
                double v = ((t + 4 * i) % 44) / 44, a = v * Math.TAU * 1.5 + i * 2.64;
                double r = .37 * (1 - v);
                sparkle(focus.lerp(apex, v).add(r * Math.cos(a), 0, r * Math.sin(a)), .067, ICE);
            }
        }
        if (t > 199 && t < 287) {
            double v = Math.min(1, (t - 199) / 88);
            double travel = v * v * (.48 + .52 * v);
            var head = comet(focus, travel);
            for (int j = 1; j <= 8; j++) {
                var tail = comet(focus, Math.max(0, travel - .045 * j));
                beam(head, tail, .025 * (9 - j), j < 3 ? WHITE : j < 5 ? GOLD : 0xEB7242, 243 - j * 24);
                head = tail;
            }
            var streak = comet(focus, travel);
            sparkle(streak, .54 + .10 * pulse, GOLD);
            beam(streak.add(-.2, -.2, 0), streak.add(.2, .2, 0), .06, WHITE, 242);
            beam(streak.add(-.2, .2, 0), streak.add(.2, -.2, 0), .06, WHITE, 242);
        }
        if (t > 273) {
            double spread = (t - 273) / 27;
            for (int i = 0; i < 16; i++) {
                double a = Math.TAU * i / 16;
                double r = (.25 + 3.1 * spread) * (i % 2 == 0 ? 1 : .68);
                sparkle(focus.add(r * Math.cos(a), (i % 3) * .43 * spread, r * Math.sin(a)),
                        .26 * (1 - spread), i % 2 == 0 ? WHITE : GOLD);
            }
        }
    }
    private static Vec3 comet(Vec3 focus, double r) {
        return focus.add(-7.5 * (1 - r), 9.8 * (1 - r * r), -2.7 * (1 - r));
    }
    private void orbit(Vec3 focus, double a, double radius, int alpha, int samples) {
        Vec3 prev = null;
        for (int i = 0; i <= 24; i++) {
            double v = a + Math.TAU * i / 24;
            var next = focus.add(Math.cos(v) * radius, Math.sin(v + a) * radius * .32, Math.sin(v) * radius);
            if (prev != null) beam(prev, next, .025, GOLD, alpha);
            if (i < 24 && i % 6 == 0) {
                var tone = SkyArray.sample(samples, i / 6);
                sparkle(next, .09, tone == null ? WHITE : tone.tint());
            }
            prev = next;
        }
    }
    private void sparkle(Vec3 center, double size, int color) {
        if (size < .002) return;
        Vec3 up = Y.scale(size), side = X.scale(size * .76), deep = Z.scale(size * .76);
        beam(center.subtract(up), center.add(up), size * .18, color, 230);
        beam(center.subtract(side), center.add(side), size * .17, color, 235);
        beam(center.subtract(deep), center.add(deep), size * .17, WHITE, 240);
    }
    private void beam(Vec3 start, Vec3 end, double size, int rgb, int alpha) {
        Vec3 delta = end.subtract(start);
        if (delta.lengthSqr() < 1.0e-7) return;
        Vec3 normal = delta.normalize();
        Vec3 perpendicular = normal.cross(Math.abs(normal.y) < .95 ? Y : X).normalize().scale(size);
        int tint = (alpha << 24) | rgb;
        strip(start, end, perpendicular, tint);
        strip(start, end, normal.cross(perpendicular), tint);
    }
    private void strip(Vec3 a, Vec3 b, Vec3 w, int argb) {
        vertex(a, w, -1, 0, 0, argb);
        vertex(a, w,  1, 1, 0, argb);
        vertex(b, w,  1, 1, 1, argb);
        vertex(b, w, -1, 0, 1, argb);
    }
    private void vertex(Vec3 p, Vec3 w, int side, float u, float v, int color) {
        out.addVertex(pose, (float) (p.x + side * w.x), (float) (p.y + side * w.y), (float) (p.z + side * w.z))
                .setColor(color).setUv(u, v).setOverlay(655360).setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }
}
