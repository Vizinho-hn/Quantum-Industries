package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.block.entity.AdvancedSolarPanelBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Renders the sun-tracking 3x3 Advanced Solar Panel. The pedestal & brushed-aluminum mast stay
 * aligned to block facing while the upper 3x3 photovoltaic array tilts east-to-west along the
 * real Minecraft sun arc.
 */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class AdvancedSolarPanelRenderer
        implements BlockEntityRenderer<AdvancedSolarPanelBlockEntity, AdvancedSolarPanelRenderer.State> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/advanced_solar_panel.png");

    public static final class State extends BlockEntityRenderState {
        float baseYaw;
        float tiltDegrees;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.ADVANCED_SOLAR_PANEL_ENTITY.get(),
                context -> new AdvancedSolarPanelRenderer());
    }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRenderOffScreen() { return true; }

    @Override public AABB getRenderBoundingBox(AdvancedSolarPanelBlockEntity panel) {
        return new AABB(panel.getBlockPos()).inflate(2.0, 0.0, 2.0).expandTowards(0.0, 4.0, 0.0);
    }

    @Override public void extractRenderState(AdvancedSolarPanelBlockEntity panel, State state, float partial,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(panel, state, partial, camera, overlay);
        state.baseYaw = 180.0f - panel.facing().toYRot();
        var level = panel.getLevel();
        state.tiltDegrees = level == null ? 0.0f : AdvancedSolarPanelBlockEntity.sunTiltDegrees(level, panel.getBlockPos());
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var mesh = QksModelCache.get("advanced_solar_panel");
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (transform, out) -> {
            var work = new PoseStack();
            work.last().pose().set(transform.pose());
            work.last().normal().set(transform.normal());

            // Fixed heavy base & aluminum mast aligned to facing
            work.pushPose();
            work.translate(0.5, 0.0, 0.5);
            work.mulPose(Axis.YP.rotationDegrees(state.baseYaw));
            work.translate(-0.5, 0.0, -0.5);
            QksCompiledModel.submitBone(mesh.bone("base"), work.last(), out, state.lightCoords);
            work.popPose();

            // Upper 3x3 array tilts smoothly East-West in world coordinates following the sun arc
            var array = mesh.bone("array");
            work.pushPose();
            work.translate(array.pivotX(), array.pivotY(), array.pivotZ());
            work.mulPose(Axis.ZP.rotationDegrees(state.tiltDegrees));
            work.translate(-array.pivotX(), -array.pivotY(), -array.pivotZ());
            QksCompiledModel.submitBone(array, work.last(), out, state.lightCoords);
            work.popPose();
        });
    }
}
