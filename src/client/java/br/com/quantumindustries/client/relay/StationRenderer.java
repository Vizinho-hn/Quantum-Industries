package br.com.quantumindustries.client.relay;

import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.relay.ReturnAntenna;
import br.com.quantumindustries.relay.ReturnStation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class StationRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, StationRenderer.Frame> {
    private static final Identifier RAY = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/origin_ray.png");

    public static final class Frame extends BlockEntityRenderState {
        ProcessAssembly assembly;
        float facing, elapsed;
        int distance;
        boolean reply, lit;
    }
    public StationRenderer(BlockEntityRendererProvider.Context context) {}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.RETURN_ANTENNA_ENTITY.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.RETURN_STATION_ENTITY.get(), StationRenderer::new);
    }
    @Override public Frame createRenderState() { return new Frame(); }
    @Override public void extractRenderState(T entity, Frame frame, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, frame, partial, camera, overlay);
        frame.assembly = ProcessAssembly.of(entity.getBlockState());
        frame.facing = 180 - entity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        frame.elapsed = frame.distance = 0;
        frame.reply = frame.lit = false;
        var station = entity instanceof ReturnAntenna aerial ? aerial.base() : (ReturnStation) entity;
        if (station == null) return;
        frame.reply = station.phase() == ReturnStation.Phase.BACK;
        frame.elapsed = station.position(partial);
        frame.lit = station.live();
        if (frame.lit && station.broadcasting() && entity instanceof ReturnAntenna) frame.distance = station.distance();
    }
    @Override public void submit(Frame frame, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (frame.assembly == null) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(frame.facing));
        pose.translate(-.5, 0, -.5);
        frame.assembly.submit(pose, frame.elapsed / (frame.reply ? -30f : 30f), frame.lit ? 1 : 0, collector, frame.lightCoords);
        if (frame.distance >= 4) {
            pose.translate(.5, 9 / 16., -.002);
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                    (matrix, out) -> pulses(new BeamMesh(matrix, out), frame));
        }
        pose.popPose();
    }
    private static void pulses(BeamMesh mesh, Frame frame) {
        int tone = frame.reply ? 0xffbe59 : 0x76ead9;
        double length = frame.distance - 1;
        mesh.beam(Vec3.ZERO, new Vec3(0, 0, -length), .018, tone, 100);
        for (int i = 0; i < 4; i++) {
            double t = ((frame.elapsed / ReturnStation.TICKS) * 3 + i / 4.) % 1;
            double a = Math.sin(Math.PI * t);
            Vec3 center = new Vec3(0, 0, -t * length);
            mesh.sparkle(center, .14, tone);
            double r = .08 + .28 * a;
            double tail = Math.min(length * t, a * .65);
            for (int j = 0; j < 8; j++) {
                double start = j * Math.TAU / 8, end = (j + 1) * Math.TAU / 8;
                mesh.beam(center.add(Math.sin(start) * r, Math.cos(start) * r, tail),
                        center.add(Math.sin(end) * r, Math.cos(end) * r, tail), .022, tone, 214);
            }
        }
    }
    @Override public AABB getRenderBoundingBox(T entity) {
        if (entity instanceof ReturnAntenna antenna && antenna.base() instanceof ReturnStation radio && radio.broadcasting())
            return new AABB(entity.getBlockPos()).expandTowards(Vec3.atLowerCornerOf(radio.front().getUnitVec3i()).scale(radio.distance()));
        return new AABB(entity.getBlockPos());
    }
}
