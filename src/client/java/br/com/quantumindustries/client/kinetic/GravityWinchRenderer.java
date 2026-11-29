package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.block.entity.GravityWinchBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GravityWinchRenderer implements BlockEntityRenderer<GravityWinchBlockEntity, GravityWinchRenderer.State> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/gravity_winch.png");
    private static final float FULL_REEL_RADIUS = 4.5f / 16;
    private static final float HUB_SCALE = .6f;
    private static final float HANGING_HOOK = -.03f;
    private static final float BLOCK_TOP_OFFSET = -.18f;
    private static final float LOAD_SIZE = .75f;

    public static final class State extends BlockEntityRenderState {
        Direction.Axis axle;
        float angle;
        boolean ropeInstalled;
        float reelScale;
        boolean showWraps;
        float ropeTop;
        float hookY;
        int hookLight;
        final List<BlockStateModelPart> loadParts = new ArrayList<>();
        final int[] ropeLights = new int[GravityWinchBlockEntity.MAX_SHAFT_DEPTH + 1];
        GravityWinchBlockEntity.MassTier mass;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.GRAVITY_WINCH_ENTITY.get(), context -> new GravityWinchRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(GravityWinchBlockEntity winch, State state, float partialTick,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(winch, state, partialTick, camera, overlay);
        state.axle = winch.axle();
        state.angle = (float) winch.visualDrumAngle(partialTick);
        state.ropeInstalled = winch.hasRope();
        double wound = state.ropeInstalled ? winch.woundRopeFraction(partialTick) : 0;
        state.showWraps = wound > 0;
        // The area of an annulus is proportional to the length still on the reel.
        float hubArea = HUB_SCALE * HUB_SCALE;
        state.reelScale = (float) Math.sqrt(hubArea + wound * (1 - hubArea));
        state.ropeTop = .5f - FULL_REEL_RADIUS * state.reelScale + .015f;
        state.mass = winch.canHangWeight() ? winch.massTier() : GravityWinchBlockEntity.MassTier.NONE;
        state.hookY = state.mass == GravityWinchBlockEntity.MassTier.NONE
                ? .06f : HANGING_HOOK - (float) winch.visualDrop(partialTick);
        state.loadParts.clear();
        var load = state.mass == GravityWinchBlockEntity.MassTier.NONE ? null : winch.visualCounterweightBlock();
        if (load != null) {
            var block = load.defaultBlockState();
            Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(block)
                    .collectParts(RandomSource.create(block.getSeed(winch.getBlockPos())), state.loadParts);
        }

        if (!state.ropeInstalled) return;
        var level = winch.getLevel();
        state.hookLight = level == null ? state.lightCoords : LevelRenderer.getLightCoords(level,
                winch.getBlockPos().below((int) Math.ceil(-state.hookY - BLOCK_TOP_OFFSET)));
        int segment = 0;
        for (float top = state.ropeTop; top > state.hookY; top -= 1) {
            float middle = (top + Math.max(top - 1, state.hookY)) * .5f;
            state.ropeLights[segment++] = level == null ? state.lightCoords : LevelRenderer.getLightCoords(
                    level, winch.getBlockPos().below((int) Math.ceil(-middle)));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var model = QksModelCache.get("gravity_winch");
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (pass, buffer) -> {
            PoseStack work = new PoseStack();
            work.last().pose().set(pass.pose());
            work.last().normal().set(pass.normal());
            work.pushPose();
            work.translate(.5, .5, .5);
            if (state.axle == Direction.Axis.X) work.mulPose(Axis.YP.rotationDegrees(-90));
            if (state.axle == Direction.Axis.Y) work.mulPose(Axis.XP.rotationDegrees(-90));
            work.mulPose(Axis.ZP.rotation(state.angle));
            work.translate(-.5, -.5, -.5);
            QksCompiledModel.submitBone(model.bone("drum"), work.last(), buffer, state.lightCoords);
            if (state.showWraps) {
                work.translate(.5, .5, .5);
                work.scale(state.reelScale, state.reelScale, 1);
                work.translate(-.5, -.5, -.5);
                QksCompiledModel.submitBone(model.bone("wound_rope"), work.last(), buffer, state.lightCoords);
            }
            work.popPose();
            if (!state.ropeInstalled) return;

            int segment = 0;
            for (float top = state.ropeTop; top > state.hookY; top -= 1) {
                work.pushPose();
                work.translate(0, top, 0);
                work.scale(1, Math.min(1, top - state.hookY), 1);
                QksCompiledModel.submitBone(model.bone("rope"), work.last(), buffer, state.ropeLights[segment++]);
                work.popPose();
            }
            work.translate(0, state.hookY, 0);
            QksCompiledModel.submitBone(model.bone("hook"), work.last(), buffer, state.hookLight);
            if (state.mass == GravityWinchBlockEntity.MassTier.LEAD && state.loadParts.isEmpty()) {
                // Legacy brass weights still use the compact counterweight mesh.
                QksCompiledModel.submitBone(model.bone("lead"), work.last(), buffer, state.hookLight);
            }
        });
        if (!state.loadParts.isEmpty()) {
            pose.pushPose();
            pose.translate((1 - LOAD_SIZE) / 2, state.hookY + BLOCK_TOP_OFFSET - LOAD_SIZE, (1 - LOAD_SIZE) / 2);
            pose.scale(LOAD_SIZE, LOAD_SIZE, LOAD_SIZE);
            collector.submitBlockModel(pose, RenderTypes.solidMovingBlock(), state.loadParts,
                    null, state.hookLight, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    // A player down the shaft may see the rope while the winch's chunk section is occluded.
    @Override public boolean shouldRenderOffScreen() { return true; }

    @Override public AABB getRenderBoundingBox(GravityWinchBlockEntity winch) {
        var bounds = new AABB(winch.getBlockPos());
        return winch.hasRope()
                ? bounds.expandTowards(0, -Math.max(winch.visualDrop(0), winch.visualDrop(1)) - 1, 0)
                : bounds;
    }
}
