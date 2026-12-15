package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.block.entity.WindTurbineBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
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
public final class WindTurbineRenderer implements BlockEntityRenderer<WindTurbineBlockEntity, WindTurbineRenderer.State> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/wind_turbine.png");
    private final WeakHashMap<WindTurbineBlockEntity, Turn> turns = new WeakHashMap<>();

    private record Turn(float start, float target, double time) {
        float angle(double now) {
            double progress = Math.clamp((now - time) / WindTurbineBlockEntity.YAW_SYNC_INTERVAL, 0, 1);
            return start + Mth.wrapDegrees(target - start) * (float) progress;
        }
    }

    public static final class State extends BlockEntityRenderState {
        float baseYaw, headYaw, angle;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.WIND_TURBINE_ENTITY.get(), context -> new WindTurbineRenderer());
    }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRenderOffScreen() { return true; }

    @Override public AABB getRenderBoundingBox(WindTurbineBlockEntity turbine) {
        return new AABB(turbine.getBlockPos()).inflate(2.5, 0, 2.5).expandTowards(0, 7, 0);
    }

    @Override public void extractRenderState(WindTurbineBlockEntity turbine, State state, float partial,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(turbine, state, partial, camera, overlay);
        long time = turbine.getLevel() == null ? 0 : turbine.getLevel().getGameTime();
        double renderTime = time + (double) partial;
        float heading = turbine.heading();
        Turn turn = turns.computeIfAbsent(turbine, unused -> new Turn(heading, heading, renderTime));
        if (turn.target() != heading) {
            turn = new Turn(turn.angle(renderTime), heading, renderTime);
            turns.put(turbine, turn);
        }
        state.baseYaw = 180 - turbine.facing().toYRot();
        state.headYaw = -turn.angle(renderTime);
        state.angle = turbine.rotation(renderTime);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var mesh = QksModelCache.get("wind_turbine");
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (transform, out) -> {
            var work = new PoseStack();
            work.last().pose().set(transform.pose());
            work.last().normal().set(transform.normal());
            work.pushPose();
            yaw(work, state.baseYaw);
            QksCompiledModel.submitBone(mesh.bone("tower"), work.last(), out, state.lightCoords);
            spin(mesh.bone("shaft"), Axis.YP, state.angle, work, out, state.lightCoords);
            spin(mesh.bone("output"), Axis.XP, state.angle, work, out, state.lightCoords);
            work.popPose();
            yaw(work, state.headYaw);
            QksCompiledModel.submitBone(mesh.bone("head"), work.last(), out, state.lightCoords);
            spin(mesh.bone("rotor"), Axis.ZP, state.angle, work, out, state.lightCoords);
        });
    }

    private static void yaw(PoseStack pose, float angle) {
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(-.5, 0, -.5);
    }

    private static void spin(QksCompiledModel.CompiledBone bone, Axis axis, float angle, PoseStack work,
            com.mojang.blaze3d.vertex.VertexConsumer out, int light) {
        work.pushPose();
        work.translate(bone.pivotX(), bone.pivotY(), bone.pivotZ());
        work.mulPose(axis.rotationDegrees(angle));
        work.translate(-bone.pivotX(), -bone.pivotY(), -bone.pivotZ());
        QksCompiledModel.submitBone(bone, work.last(), out, light);
        work.popPose();
    }
}
