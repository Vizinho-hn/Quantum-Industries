package br.com.quantumindustries.client.origin;

import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.origin.OriginBeacon;
import br.com.quantumindustries.origin.ResonancePylon;
import br.com.quantumindustries.origin.SkyArray;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Collect immutable visual state on the client, including the four installed corner colours. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ObservatoryRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, ObservatoryRenderer.Frame> {
    private static final Identifier RAY = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/origin_ray.png");
    private final ItemModelResolver items;

    public static final class Frame extends BlockEntityRenderState {
        final ItemStackRenderState icon = new ItemStackRenderState();
        ProcessAssembly assembly;
        float time, elapsed, facing, turns, height, scale, angle;
        boolean lit, show, working;
        int samples;
    }
    public ObservatoryRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.ORIGIN_BEACON_ENTITY.get(), ObservatoryRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.RESONANCE_PYLON_ENTITY.get(), ObservatoryRenderer::new);
    }
    @Override public Frame createRenderState() { return new Frame(); }
    @Override public void extractRenderState(T entity, Frame frame, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, frame, partial, camera, overlay);
        frame.icon.clear();
        frame.assembly = ProcessAssembly.of(entity.getBlockState());
        if (entity.getLevel() == null || frame.assembly == null) return;
        frame.facing = 180 - entity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        frame.time = Math.floorMod(entity.getLevel().getGameTime(), 7200) + partial;
        frame.samples = 0;
        frame.show = frame.lit = frame.working = false;
        frame.elapsed = frame.turns = 0;
        ItemStack item = ItemStack.EMPTY;
        if (entity instanceof OriginBeacon core) {
            item = core.display();
            frame.samples = core.samples();
            frame.elapsed = core.position(partial);
            frame.working = core.observing();
            frame.show = core.phase() == OriginBeacon.Phase.SHINING;
            frame.lit = frame.working || frame.show;
            frame.turns = frame.show ? frame.time / 240f : frame.elapsed / 100f;
            float lift = StarPaths.ease((frame.elapsed - 80) / 115) * (1 - StarPaths.ease((frame.elapsed - 270) / 30));
            frame.height = 1.36f + lift * .98f + (frame.show ? .19f : 0);
            frame.scale = core.litStar() ? .68f : .48f;
            frame.angle = frame.show ? frame.time * 1.5f : frame.elapsed * 3.6f;
        } else if (entity instanceof ResonancePylon pedestal) {
            var tone = pedestal.tone();
            if (tone != null) {
                frame.lit = true;
                item = tone.icon();
                frame.turns = frame.time / 240f;
                frame.height = 1.25f;
                frame.scale = .43f;
                frame.angle = frame.time * 1.5f + 12 * tone.ordinal();
            }
        }
        if (frame.lit) frame.height += (float) Math.sin(frame.time * Math.TAU / 72) * .032f;
        if (!item.isEmpty()) items.updateForTopItem(frame.icon, item, ItemDisplayContext.FIXED, entity.getLevel(), null, 0);
    }
    @Override public void submit(Frame frame, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (frame.assembly == null) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(frame.facing));
        pose.translate(-.5, 0, -.5);
        frame.assembly.submit(pose, frame.turns, frame.lit ? 1 : 0, collector, frame.lightCoords);
        pose.popPose();
        if (frame.icon.isEmpty()) return;
        pose.pushPose();
        pose.translate(.5, frame.height, .5);
        pose.mulPose(Axis.YP.rotationDegrees(frame.angle));
        pose.scale(frame.scale, frame.scale, frame.scale);
        frame.icon.submit(pose, collector, frame.lit ? 0xF000F0 : frame.lightCoords, 655360, 0);
        pose.popPose();
        if (!frame.show && !frame.working) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrices, vertex) -> new StarPaths(matrices, vertex).draw(frame));
        pose.popPose();
    }
    @Override public AABB getRenderBoundingBox(T entity) {
        var box = new AABB(entity.getBlockPos());
        return entity instanceof OriginBeacon core && core.observing()
                ? box.inflate(8, 0, 4).expandTowards(0, 15, 0) : box.inflate(.5, 0, .5).expandTowards(0, 2, 0);
    }
}
