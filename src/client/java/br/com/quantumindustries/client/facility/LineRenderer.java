package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.client.render.ProcessAssembly;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.phys.Vec3;

/** Move both reserved feeds under each die, close the tool, then scan towards the rear outlet. */
final class LineRenderer {
    private LineRenderer() {}
    private static float ramp(float t, float lo, float hi) {
        float value = Math.clamp((t - lo) / (hi - lo), 0f, 1f);
        return value * value * (3 - 2 * value);
    }
    private static float z(float t) { return 1.5f + ramp(t, .72f, .99f); }

    static void submit(FacilityRenderer.Frame f, PoseStack pose, SubmitNodeCollector collector) {
        float t = f.fraction;
        float press = ramp(t, .31f, .48f) - ramp(t, .57f, .70f);
        for (int i = 0; i < f.presses; i++) {
            int x = f.tier - i * 2;
            boolean live = i < f.filled;
            pose.pushPose();
            pose.translate(x, 3, 1);
            ProcessAssembly.BONDING_HEAD.submit(pose, 0, live ? press : 0, collector, f.lightCoords);
            pose.popPose();
            if (!live) continue;
            float spread = .245f * (1 - ramp(t, .07f, .30f));
            float at = x + .5f;
            if (t < .42f)
                part(pose, collector, f.trolley, at + spread, 1.44f + .47f * (1 - ramp(t, .15f, .42f)),
                        1.5f, .39f, -25);
            part(pose, collector, f.specimen, at - spread, 1.39f, z(t), t > .63f ? .76f : .6f, 18);
        }
    }
    private static void part(PoseStack pose, SubmitNodeCollector collector, ItemStackRenderState stack,
                             float x, float y, float z, float scale, int degrees) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(degrees));
        stack.submit(pose, collector, 0xf000f0, 655360, 0);
        pose.popPose();
    }
    static void inspect(BeamMesh mesh, FacilityRenderer.Frame f) {
        float t = f.fraction;
        for (int i = 0; i < f.filled; i++) {
            double x = .5 + f.tier - i * 2;
            int color = f.nano ? 0xbe96ff : 0xffb356;
            if (t > .43 && t < .61) {
                for (int j = 0; j < 6; j++) {
                    double a = Math.TAU * j / 6;
                    double p = (j * .42 + f.motion / 12) % 1;
                    var to = new Vec3(x + Math.sin(a) * (.19 + p * .26), 1.69 - p * p * .22,
                            1.5 + Math.cos(a) * .3);
                    mesh.sparkle(to, .075 * (1 - p), color);
                }
            } else if (t > .70) {
                var target = new Vec3(x, 1.08 + .75 * ramp(t, .73f, .98f), z(t));
                mesh.beam(new Vec3(x, 1.5, 3), target, .013, color, 238);
                FacilityRenderer.ring(mesh, target, .37, 0x71f9d3, .017);
            }
        }
    }
}
