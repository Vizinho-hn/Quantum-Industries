package br.com.quantumindustries.client.render;

import br.com.quantumindustries.client.kinetic.QksCompiledModel.CompiledBone;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;

/** Draws the temperature and output indicators together with the installed modules. */
public final class ThermalRack {
    private ThermalRack() {}

    public static void submit(PoseStack pose, MachinePose motion, Consumer<CompiledBone> draw, Consumer<CompiledBone> glow) {
        var model = QksModelCache.get("thermoelectric_generator");
        if (motion.fill() > 0) {
            var bar = model.bone("indicator");
            pose.pushPose();
            pose.translate(0, bar.pivotY() * (1 - motion.fill()), 0);
            pose.scale(1, motion.fill(), 1);
            draw.accept(bar);
            pose.popPose();
        }
        if (motion.active()) {
            var light = model.bone("output");
            pose.pushPose();
            float pulse = .625f + .375f * (float) Math.sin(2 * Math.PI * motion.turns());
            pose.translate(0, 5 * (1 - pulse) / 16f, 0);
            pose.scale(1, pulse, 1);
            glow.accept(light);
            pose.popPose();
        }
        ThermalModuleRenderer.submit(pose, motion, model, draw);
    }
}
