package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.entity.GasTankBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Renders the live rotating analog pressure gauge needle on the front of the 2A gas tank. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GasTankRenderer implements BlockEntityRenderer<GasTankBlockEntity, GasTankRenderer.State> {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/pipe_fluid.png");
    private static final int NEEDLE_COLOR = 0xFFB82424;

    public static final class State extends BlockEntityRenderState {
        float yRot;
        float needleDeg;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.GAS_TANK_ENTITY.get(), context -> new GasTankRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(GasTankBlockEntity entity, State state, float partial, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        Direction facing = entity.facing();
        state.yRot = switch (facing) {
            case NORTH -> 0f;
            case SOUTH -> 180f;
            case WEST -> 90f;
            case EAST -> -90f;
            default -> 0f;
        };
        float ratio = Math.clamp(entity.pressureKpa() / (float) GasTankBlockEntity.MAX_KPA, 0f, 1f);
        // Empty (0 kPa) points bottom-left (+125 deg), full (400 kPa) points bottom-right (-125 deg)
        state.needleDeg = 125f - 250f * ratio;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(state.yRot));
        pose.translate(0.0, 9.5 / 16.0, -0.5 + 1.94 / 16.0);
        pose.mulPose(Axis.ZP.rotationDegrees(state.needleDeg));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (transform, out) -> {
            float hw = 0.011f;
            float len = 0.088f;
            float tail = -0.018f;
            // Front-facing quad (-Z normal when facing north)
            out.addVertex(transform, -hw, tail, 0f).setColor(NEEDLE_COLOR).setUv(0f, 0f)
                    .setOverlay(655360).setLight(state.lightCoords).setNormal(transform, 0f, 0f, -1f);
            out.addVertex(transform, hw, tail, 0f).setColor(NEEDLE_COLOR).setUv(1f, 0f)
                    .setOverlay(655360).setLight(state.lightCoords).setNormal(transform, 0f, 0f, -1f);
            out.addVertex(transform, hw, len, 0f).setColor(NEEDLE_COLOR).setUv(1f, 1f)
                    .setOverlay(655360).setLight(state.lightCoords).setNormal(transform, 0f, 0f, -1f);
            out.addVertex(transform, -hw, len, 0f).setColor(NEEDLE_COLOR).setUv(0f, 1f)
                    .setOverlay(655360).setLight(state.lightCoords).setNormal(transform, 0f, 0f, -1f);
        });
        pose.popPose();
    }
}
