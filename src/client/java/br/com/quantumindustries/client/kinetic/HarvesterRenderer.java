package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.production.HarvesterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class HarvesterRenderer implements BlockEntityRenderer<HarvesterBlockEntity, HarvesterRenderer.State> {
    private static final Identifier BASE = texture("mechanical_harvester"), BOOM = texture("harvester_boom");
    private final WeakHashMap<HarvesterBlockEntity, Sweep> sweeps = new WeakHashMap<>();

    /** The server reports the arm every few ticks. The client crosses the gap at an even pace. */
    private record Sweep(float start, float target, long sample, double time) {
        float angle(double now) {
            return start + Mth.wrapDegrees(target - start) * (float) Math.clamp((now - time) / HarvesterBlockEntity.SYNC, 0, 1);
        }
    }

    public static final class State extends BlockEntityRenderState {
        float heading, reel;
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/" + name + ".png");
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.HARVESTER_ENTITY.get(), context -> new HarvesterRenderer());
    }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRenderOffScreen() { return true; }
    @Override public AABB getRenderBoundingBox(HarvesterBlockEntity machine) {
        return new AABB(machine.getBlockPos()).inflate(6, 0, 6).expandTowards(0, 1, 0);
    }

    @Override public void extractRenderState(HarvesterBlockEntity machine, State state, float partial,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(machine, state, partial, camera, overlay);
        double now = (machine.getLevel() == null ? 0 : machine.getLevel().getGameTime()) + (double) partial;
        float heading = machine.heading();
        var sweep = sweeps.computeIfAbsent(machine, unused -> new Sweep(heading, heading, machine.sampledAt(), now));
        if (sweep.sample() != machine.sampledAt()) {
            sweep = new Sweep(sweep.angle(now), heading, machine.sampledAt(), now);
            sweeps.put(machine, sweep);
        }
        state.heading = sweep.angle(now);
        state.reel = machine.turning() ? machine.rotation(now) : 0;
    }

    /** Extra reach, in blocks, that keeps the tip on the edge of the square field. */
    private static float extension(float heading) {
        double radians = Math.toRadians(heading);
        double edge = 1 / Math.max(Math.abs(Math.cos(radians)), Math.abs(Math.sin(radians)));
        return (float) (HarvesterBlockEntity.RADIUS * (edge - 1));
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var base = QksModelCache.get("mechanical_harvester");
        var boom = QksModelCache.get("harvester_boom");
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(BASE), (transform, out) -> {
            var work = turned(transform, state.heading);
            QksCompiledModel.submitBone(base.bone("hub"), work.last(), out, state.lightCoords);
        });
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(BOOM), (transform, out) -> {
            var work = turned(transform, state.heading);
            QksCompiledModel.submitBone(boom.bone("boom"), work.last(), out, state.lightCoords);
            work.pushPose();
            work.translate(extension(state.heading), 0, 0);
            QksCompiledModel.submitBone(boom.bone("tip"), work.last(), out, state.lightCoords);
            work.popPose();
            var reel = boom.bone("reel");
            work.translate(reel.pivotX(), reel.pivotY(), reel.pivotZ());
            work.mulPose(Axis.XP.rotationDegrees(state.reel));
            work.translate(-reel.pivotX(), -reel.pivotY(), -reel.pivotZ());
            QksCompiledModel.submitBone(reel, work.last(), out, state.lightCoords);
        });
    }

    private static PoseStack turned(PoseStack.Pose transform, float heading) {
        var work = new PoseStack();
        work.last().pose().set(transform.pose());
        work.last().normal().set(transform.normal());
        work.translate(.5, 0, .5);
        work.mulPose(Axis.YP.rotationDegrees(-heading));
        work.translate(-.5, 0, -.5);
        return work;
    }
}
