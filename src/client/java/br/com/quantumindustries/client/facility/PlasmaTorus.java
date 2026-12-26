package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** One closed flux surface per tier. Positions are local to the centre of the solenoid. */
final class PlasmaTorus {
    static final PlasmaTorus[] SIZES = {new PlasmaTorus(3), new PlasmaTorus(5), new PlasmaTorus(7)};
    private static final int SIDES = 12;
    private static final float[] RADIAL = new float[SIDES], HEIGHT = new float[SIDES];
    static {
        for (int i = 0; i < SIDES; i++) {
            double a = Math.TAU * i / SIDES;
            RADIAL[i] = (float) Math.cos(a);
            HEIGHT[i] = (float) (1.24 * Math.sin(a));
        }
    }

    final int radius;
    private final int steps;
    private final float[] x, z, twistX, twistY;

    private PlasmaTorus(int radius) {
        this.radius = radius;
        steps = 40 + radius * 8;
        x = new float[steps];
        z = new float[steps];
        twistX = new float[steps];
        twistY = new float[steps];
        for (int i = 0; i < steps; i++) {
            double a = i * Math.TAU / steps;
            x[i] = (float) Math.cos(a);
            z[i] = (float) Math.sin(a);
            twistX[i] = (float) Math.cos(5 * a);
            twistY[i] = (float) Math.sin(5 * a);
        }
    }

    // Cylindrical coordinates avoid the flat profile of crossed billboards seen edge-on.
    private void vertex(PoseStack.Pose pose, VertexConsumer out, int i, int side, float width, int color) {
        float r = radius + width * RADIAL[side];
        // The centre stripe of origin_ray is opaque. Opacity belongs to the flux shell.
        out.addVertex(pose, r * x[i], width * HEIGHT[side], r * z[i])
                .setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(0xf000f0).setNormal(pose, 0, 1, 0);
    }

    void draw(PoseStack.Pose pose, VertexConsumer out, BeamMesh mesh, FusionRenderer.State state) {
        boolean burn = state.output() > 0;
        float field = state.field();
        int core = burn ? 0xffeffc : 0xc3f8ff, edge = burn ? 0xff519e : 0x289bef;
        float width = burn ? .23f + .135f * state.output() : .08f + .135f * field;
        double t = state.motion() * Math.TAU / 60;
        float c = (float) Math.cos(t), s = (float) Math.sin(t);
        int surface = burn ? 0x803eff : 0x2155e2;
        for (int i = 0; i < steps; i++) {
            int next = (i + 1) % steps;
            float w = width * (1 + .08f * (twistX[i] * c + twistY[i] * s));
            float v = width * (1 + .08f * (twistX[next] * c + twistY[next] * s));
            var a = new Vec3(radius * x[i], 0, radius * z[i]);
            var b = new Vec3(radius * x[next], 0, radius * z[next]);
            mesh.beam(a, b, w * 1.95, surface, 60);
            // The six-sided hot channel has a closed profile even from the plane of the ring.
            for (int j = 0; j < SIDES; j += 2) {
                int m = (j + 2) % SIDES;
                int color = 0xf8000000 | core;
                vertex(pose, out, i, j, w * .41f, color);
                vertex(pose, out, i, m, w * .41f, color);
                vertex(pose, out, next, m, v * .41f, color);
                vertex(pose, out, next, j, v * .41f, color);
            }
            for (int j = 0; j < SIDES; j++) {
                int m = (j + 1) % SIDES;
                float ripple = (twistX[i] * c + twistY[i] * s) * RADIAL[j]
                        + (twistY[i] * c - twistX[i] * s) * HEIGHT[j] / 1.24f;
                int alpha = (int) (91 + 31 * ripple);
                int color = alpha << 24 | (ripple > .88 ? core : ripple > -.70 ? edge : surface);
                vertex(pose, out, i, j, w, color);
                vertex(pose, out, i, m, w, color);
                vertex(pose, out, next, m, v, color);
                vertex(pose, out, next, j, v, color);
            }
        }
        for (int strand = 0; strand < 3; strand++) {
            double angle = Math.TAU * strand / 3 - t;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            double pitch = width * (strand == 0 ? 1.39 : 1.12);
            Vec3 prev = null;
            for (int i = 0; i <= steps; i++) {
                int k = i % steps;
                double r = radius + pitch * (twistX[k] * cos - twistY[k] * sin);
                double y = 1.24 * pitch * (twistY[k] * cos + twistX[k] * sin);
                var point = new Vec3(x[k] * r, y, z[k] * r);
                if (prev != null) mesh.beam(prev, point, .018 + .022 * field, strand == 0 ? 0x89efff : core, 204);
                prev = point;
            }
        }
        for (int i = 0; i < radius + 3; i++) {
            double a = t * .5 + i * Math.TAU / (radius + 3);
            double r = radius + width * 1.44 * Math.cos(5 * a - t);
            var spark = new Vec3(r * Math.cos(a), 1.75 * width * Math.sin(5 * a - t), r * Math.sin(a));
            mesh.sparkle(spark, .145 * field, core);
        }
    }
}
