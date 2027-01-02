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
    private static final class Sky {
        float construction, time, resonance;
        int arrived;
    }
    private static final Sky SKY = new Sky();
    private static final float PULSE_PERIOD = 160f, FADE_PER_TICK = 0.025f;
    private static int previous, current = -1;
    private static long receivedAt;
    private static double lastSample = -1;
    private static float resonanceMix;
    private MatrioshkaSky() {}

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel) {
            current = -1;
            lastSample = -1;
            resonanceMix = 0f;
        }
    }

    @SubscribeEvent public static void extract(ExtractLevelRenderStateEvent event) {
        var state = event.getRenderState();
        state.setRenderData(KEY, null);
        var level = event.getLevel();
        if (level.dimension() != Level.END) return;
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float t = construction(level, partial);
        long now = level.getGameTime();
        double sample = now + partial;
        float dt = lastSample < 0 || sample < lastSample ? 0f : (float) Math.min(20.0, sample - lastSample);
        lastSample = sample;
        float target = StellarProgress.resonant(level) ? 1f : 0f;
        resonanceMix += (target - resonanceMix) * Math.min(1f, dt * FADE_PER_TICK);
        if (Math.abs(target - resonanceMix) < 0.002f) resonanceMix = target;
        float time = (now % 24000) + partial;
        float wave = 0.5f + 0.5f * (float) Math.sin(time * Math.TAU / PULSE_PERIOD);
        SKY.construction = t;
        SKY.arrived = StellarTransit.arrivedAt((int) t);
        SKY.time = time;
        SKY.resonance = resonanceMix * (0.45f + 0.55f * wave);
        state.setRenderData(KEY, SKY);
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
        StellarConstruction.draw(pose.last(), buffers.getBuffer(layer), sky.construction, sky.arrived, sky.time,
                sky.resonance);
        pose.popPose();
        buffers.endBatch(layer);
    }
}
