package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.CryoHeatExchanger;
import br.com.quantumindustries.facility.CryoHeatExchangerBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Draws the fan only. It turns while the server reports an active room and a clear exhaust. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CryoHeatExchangerRenderer implements BlockEntityRenderer<CryoHeatExchanger, CryoHeatExchangerRenderer.Frame> {
    private static final int TICKS_PER_TURN = 30;
    public static final class Frame extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        float turns;
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.CRYO_HEAT_EXCHANGER_ENTITY.get(), context -> new CryoHeatExchangerRenderer());
    }
    @Override public Frame createRenderState() { return new Frame(); }
    @Override public void extractRenderState(CryoHeatExchanger entity, Frame frame, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, frame, partial, camera, overlay);
        var state = entity.getBlockState();
        frame.facing = state.getValue(CryoHeatExchangerBlock.FACING);
        var level = entity.getLevel();
        frame.turns = level == null || !state.getValue(CryoHeatExchangerBlock.LIT) ? 0
                : (Math.floorMod(level.getGameTime(), TICKS_PER_TURN) + partial) / TICKS_PER_TURN;
    }
    @Override public void submit(Frame frame, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5, .5, .5);
        if (frame.facing.getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(frame.facing == Direction.UP ? 90 : -90));
        else pose.mulPose(Axis.YP.rotationDegrees(180 - frame.facing.toYRot()));
        pose.translate(-.5, -.5, -.5);
        ProcessAssembly.CRYO_HEAT_EXCHANGER.submit(pose, frame.turns, collector, frame.lightCoords);
        pose.popPose();
    }
}
