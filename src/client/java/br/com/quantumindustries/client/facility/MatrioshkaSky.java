package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.StellarProgress;
import br.com.quantumindustries.facility.StellarTransit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** An End sky layer. No controller lookup, camera translation or terrain depth writes. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class MatrioshkaSky {
    private static final ContextKey<Sky> KEY = new ContextKey<>(
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "matrioshka_sky"));
    static final float DISTANCE = 53;
    static final Identifier ATLAS = Identifier.fromNamespaceAndPath(
            QuantumIndustries.MODID, "textures/environment/stellar_atlas.png");
    private record Sky(float construction, int arrived, float time) {}
    private static int previous, current = -1;
    private static long receivedAt;
    private MatrioshkaSky() {}

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel) current = -1;
    }

    @SubscribeEvent public static void extract(ExtractLevelRenderStateEvent event) {
        var state = event.getRenderState();
        state.setRenderData(KEY, null);
        var level = event.getLevel();
        if (level.dimension() != Level.END) return;
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float t = construction(level, partial);
        state.setRenderData(KEY, new Sky(t, StellarTransit.arrivedAt((int)t), (level.getGameTime() % 24000) + partial));
    }

    /** Both views interpolate confirmed work on the same clock. Joining a save skips the launch. */
    public static float construction(Level level, float partial) {
        if (level.dimension() != Level.END) return 0;
        int step = StellarProgress.read(level);
        long now = level.getGameTime();
        if (current != step || now < receivedAt) {
            previous = current < 0 || step < current || step - current > 5 || now < receivedAt ? step : current;
            receivedAt = now;
            current = step;
        }
        return previous + Math.clamp(now - receivedAt + partial, 0f, (float) (current - previous));
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent.AfterSky event) {
        Sky sky = event.getLevelRenderState().getRenderData(KEY);
        if (sky == null) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var layer = RenderTypes.entityTranslucentEmissive(ATLAS);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(27));
        // Angular radius atan(6.1 / 53). A separate sky pass keeps distant terrain in front.
        pose.scale(.5f, .5f, .5f);
        pose.translate(0, 0, -DISTANCE);
        StellarConstruction.draw(pose.last(), buffers.getBuffer(layer), sky.construction, sky.arrived, sky.time);
        pose.popPose();
        buffers.endBatch(layer);
    }
}

