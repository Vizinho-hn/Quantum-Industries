package br.com.quantumindustries.client.render;

import br.com.quantumindustries.client.kinetic.ClientKineticTracker;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.production.MiningCycle;
import br.com.quantumindustries.production.MiningRig;
import br.com.quantumindustries.production.MiningWinchBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The drive shaft may idle. Travel, cutting and dumping follow only the server's paid stroke. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MiningWinchRenderer implements BlockEntityRenderer<MiningWinchBlockEntity, MiningWinchRenderer.State> {
    private final ItemModelResolver items;

    public MiningWinchRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.MINING_WINCH_ENTITY.get(), MiningWinchRenderer::new);
    }

    public static final class State extends BlockEntityRenderState {
        private final ItemStackRenderState ore = new ItemStackRenderState();
        private final MetalStock material = new MetalStock();
        private final int[] ropeLights = new int[MiningRig.of(3).depthLimit() + 4];
        private Direction front;
        private int radius, deckLight, headLight;
        private boolean raised, equipped;
        private float angle, payout;
        private MiningCycle.Pose head;
    }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRenderOffScreen() { return true; }
    @Override public AABB getRenderBoundingBox(MiningWinchBlockEntity winch) {
        if (!winch.formed()) return new AABB(winch.getBlockPos());
        var frame = winch.frame();
        int r = frame.rig().radius();
        return new AABB(frame.at(-r, -frame.rig().depthLimit(), 0)).minmax(new AABB(frame.at(r, 3, 2 * r)));
    }

    @Override public void extractRenderState(MiningWinchBlockEntity winch, State s, float partial,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(winch, s, partial, camera, overlay);
        ClientKineticTracker.applyPending(winch);
        var level = winch.getLevel();
        s.front = winch.front();
        s.angle = winch.rotation(level.getGameTime() + partial);
        if (s.front == Direction.SOUTH || s.front == Direction.WEST) s.angle *= -1;
        s.raised = winch.braked() || winch.done() || winch.waiting();
        s.equipped = winch.equipped();
        s.ore.clear();
        s.material.clear();
        s.payout = 0;
        s.head = winch.formed() ? winch.pose(partial) : null;
        if (s.head == null) return;
        var frame = winch.frame();
        s.radius = frame.rig().radius();
        s.payout = (float) s.head.payout(frame.rig().depthLimit());
        var column = frame.at((int) Math.round(s.head.x()), 0, (int) Math.round(s.head.z()));
        s.deckLight = LevelRenderer.getLightCoords(level, column.above(3));
        s.headLight = LevelRenderer.getLightCoords(level, column.above((int) Math.floor(s.head.y() + .5)));
        for (int i = 0; i + 1 < MiningAssembly.ROPE_TOP - s.head.y(); i++)
            s.ropeLights[i] = LevelRenderer.getLightCoords(level, column.above((int) Math.floor(s.head.y() + i + 1)));
        var sample = winch.sample();
        if (!sample.isEmpty()) {
            items.updateForTopItem(s.ore, sample, ItemDisplayContext.FIXED, level, null, 0);
            // In the skip, raw ore and dust have volume and take their tint from the inventory sprite.
            if (!s.ore.isEmpty() && !s.ore.usesBlockLight()) s.material.set(sample, s.ore, 1);
        }
    }

    @Override public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - s.front.toYRot()));
        pose.translate(-.5, 0, -.5);
        MiningAssembly.Painter paint = (texture, bone, light) ->
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture),
                        (pass, vertices) -> QksCompiledModel.submitBone(bone, pass, vertices, light));
        MiningAssembly.drive(pose, paint, s.lightCoords, s.angle, s.raised, s.payout);
        if (s.head != null) {
            MiningAssembly.hoist(pose, paint, s.radius, s.head, s.equipped, s.deckLight, s.headLight, s.ropeLights);
            if (!s.ore.isEmpty()) discharge(s, pose, collector);
        }
        pose.popPose();
    }

    // Lift the sample over the lip, then let it fall into the receiving tray until extraction succeeds.
    private static void discharge(State s, PoseStack pose, SubmitNodeCollector collector) {
        var bounds = s.ore.getModelBoundingBox();
        float scale = (float) Math.min(4.8 / Math.max(.5, Math.max(bounds.getXsize(), bounds.getYsize())),
                3.8 / Math.max(.5, bounds.getZsize()));
        boolean heap = s.material.count() > 0;
        pose.pushPose();
        MiningAssembly.locatePayload(pose, s.head, heap ? 4.8 : bounds.getYsize() * scale);
        if (heap) {
            s.material.submitBar(pose, collector, s.headLight, 0, -2.4f, 0, 1.6f, 3.2f);
        } else {
            pose.scale(scale / 16, scale / 16, scale / 16);
            var centre = bounds.getCenter();
            pose.translate(-centre.x, -centre.y, -centre.z);
            s.ore.submit(pose, collector, s.headLight, OverlayTexture.NO_OVERLAY, 0);
        }
        pose.popPose();
    }
}
