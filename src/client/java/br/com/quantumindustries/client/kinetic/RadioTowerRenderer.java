package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.block.entity.RadioTowerBlockEntity;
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
public final class RadioTowerRenderer implements BlockEntityRenderer<RadioTowerBlockEntity, RadioTowerRenderer.State> {
    private static final Identifier STEEL = Identifier.withDefaultNamespace("textures/block/polished_deepslate.png");
    private static final Identifier COPPER = Identifier.withDefaultNamespace("textures/block/cut_copper.png");
    private static final int TURN_TICKS = 8;
    private final WeakHashMap<RadioTowerBlockEntity, Turn> turns = new WeakHashMap<>();

    private record Turn(float start, float target, double tick) {
        float angle(double now) {
            return start + Mth.wrapDegrees(target - start) * (float) Math.clamp((now - tick) / TURN_TICKS, 0, 1);
        }
    }

    public static final class State extends BlockEntityRenderState {
        float angle;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.RADIO_TOWER_ENTITY.get(), context -> new RadioTowerRenderer());
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RadioTowerBlockEntity tower, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(tower, state, partialTick, camera, overlay);
        double tick = (tower.getLevel() == null ? 0L : tower.getLevel().getGameTime()) + (double) partialTick;
        float target = tower.antennaAngle();
        Turn turn = turns.computeIfAbsent(tower, unused -> new Turn(target, target, tick));
        if (turn.target() != target) {
            turn = new Turn(turn.angle(tick), target, tick);
            turns.put(tower, turn);
        }
        state.angle = turn.angle(tick);
    }

    @Override
    public AABB getRenderBoundingBox(RadioTowerBlockEntity tower) {
        return new AABB(tower.getBlockPos()).inflate(.1);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var mesh = QksModelCache.get("radio_tower_head");
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.angle));
        pose.translate(-.5, 0, -.5);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(STEEL),
                (transform, buffer) -> QksCompiledModel.submitBone(mesh.bone("steel"), transform, buffer, state.lightCoords));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(COPPER),
                (transform, buffer) -> QksCompiledModel.submitBone(mesh.bone("copper"), transform, buffer, state.lightCoords));
        pose.popPose();
    }
}
