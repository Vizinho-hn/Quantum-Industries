package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.entity.PressureRegulatorBlockEntity;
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

/** Renders the live analog pressure gauge needle on the recessed front console of PressureRegulator (3B). */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PressureRegulatorRenderer implements BlockEntityRenderer<PressureRegulatorBlockEntity, PressureRegulatorRenderer.State> {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/pipe_fluid.png");
    private static final int NEEDLE_COLOR = 0xFF2B2F36;

    public static final class State extends BlockEntityRenderState {
        float yRot;
        float needleDeg;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.PRESSURE_REGULATOR_ENTITY.get(), context -> new PressureRegulatorRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(PressureRegulatorBlockEntity entity, State state, float partial, Vec3 camera,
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
        float ratio = Math.clamp(entity.pressureKpa() / (float) PressureRegulatorBlockEntity.MAX_KPA, 0f, 1f);
        // Empty points left (+115 deg), full points right (-115 deg)
        state.needleDeg = 115f - 230f * ratio;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(state.yRot));
        // Centered in the recessed front dial window (y = 8.0, z = 1.32 from north edge in front of dial_face at z=1.5)
        pose.translate(0.0, 8.0 / 16.0, -0.5 + 1.30 / 16.0);
        pose.mulPose(Axis.ZP.rotationDegrees(state.needleDeg));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (transform, out) -> {
            float hw = 0.013f;
            float len = 0.140f;
            float tail = -0.022f;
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
