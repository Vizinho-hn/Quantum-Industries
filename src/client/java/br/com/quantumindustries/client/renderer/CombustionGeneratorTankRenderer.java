package br.com.quantumindustries.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;

/** The caller already rotated the pose to the engine's front face. */
public final class CombustionGeneratorTankRenderer {
    private CombustionGeneratorTankRenderer() {}

    public static void submit(float fill, PoseStack pose, SubmitNodeCollector collector) {
        if (fill > 0) lava(fill).submit(pose, collector, 0xF000F0);
    }

    public static void preview(float fill, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers) {
        if (fill > 0) lava(fill).preview(pose, buffers);
    }

    private static FluidPipeSightRenderer.LiquidBox lava(float fill) {
        // The middle rib leaves the two animated fire windows visible during dual combustion.
        float bottom = 3.125f / 16;
        float surface = bottom + Math.min(1f, fill) * (2.75f / 16);
        return new FluidPipeSightRenderer.LiquidBox(7.25f / 16, bottom, .625f / 16,
                8.75f / 16, surface, .98f / 16, 0xffff8b24);
    }
}
