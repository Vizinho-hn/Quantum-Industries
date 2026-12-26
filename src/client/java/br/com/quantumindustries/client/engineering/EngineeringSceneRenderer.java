package br.com.quantumindustries.client.engineering;

import br.com.quantumindustries.client.codex.CodexMachinePreviewRenderer;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class EngineeringSceneRenderer extends PictureInPictureRenderer<EngineeringScene> {
    private static final int FULL_LIGHT = 0xF000F0;
    private final Map<BlockState, List<BakedQuad>> cache = new HashMap<>();
    private Object cachedModelSet;

    public EngineeringSceneRenderer(MultiBufferSource.BufferSource buffers) { super(buffers); }

    @SubscribeEvent public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(EngineeringScene.class, EngineeringSceneRenderer::new);
    }

    @Override public Class<EngineeringScene> getRenderStateClass() { return EngineeringScene.class; }
    @Override protected String getTextureLabel() { return "quantum_engineering_scene"; }
    @Override protected float getTranslateY(int height, int guiScale) { return height / 2.0f; }

    @Override protected void renderToTexture(EngineeringScene scene, PoseStack pose) {
        var game = Minecraft.getInstance();
        game.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
        var models = game.getModelManager().getBlockStateModelSet();
        if (models != cachedModelSet) {
            cache.clear();
            cachedModelSet = models;
        }
        var light = new QuadInstance();
        light.setColor(0xFFFFFFFF);
        light.setLightCoords(FULL_LIGHT);
        light.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        pose.mulPose(Axis.XP.rotationDegrees(180 + scene.pitch()));
        pose.mulPose(Axis.YP.rotationDegrees(scene.yaw()));
        pose.translate(-scene.focus().x(), -scene.focus().y(), -scene.focus().z());
        for (var cell : scene.cells()) {
            var pos = cell.position();
            pose.pushPose();
            pose.translate(pos.getX(), pos.getY(), pos.getZ());
            if (br.com.quantumindustries.engineering.EngineeringCatalog.liquid(cell.block())) {
                br.com.quantumindustries.client.renderer.FluidPipeSightRenderer.previewLiquid(pose.last(), bufferSource, cell.block());
            } else if (!CodexMachinePreviewRenderer.submitVirtualMachine(cell.block(), pose, bufferSource,
                    scene.angles().getOrDefault(pos, 0f))) {
                var quads = cache.computeIfAbsent(cell.block(), state -> {
                    var parts = new ArrayList<BlockStateModelPart>();
                    models.get(state).collectParts(RandomSource.create(42L), parts);
                    var faces = new ArrayList<BakedQuad>();
                    for (var part : parts) {
                        faces.addAll(part.getQuads(null));
                        for (var dir : Direction.values()) faces.addAll(part.getQuads(dir));
                    }
                    return List.copyOf(faces);
                });
                for (var quad : quads) {
                    var type = quad.materialInfo().itemRenderType();
                    bufferSource.getBuffer(type == null ? RenderTypes.cutoutMovingBlock() : type)
                            .putBakedQuad(pose.last(), quad, light);
                }
            }
            pose.popPose();
        }
    }
}
