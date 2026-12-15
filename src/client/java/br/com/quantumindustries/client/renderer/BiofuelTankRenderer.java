package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class BiofuelTankRenderer implements BlockEntityRenderer<BiofuelMachineBlockEntity, BiofuelTankRenderer.State> {
    // Interior bounds from the separate liquid parts in the south-facing Blockbench sources.
    private record Volume(float x0, float y0, float z0, float x1, float y1, float z1) {}
    private static final Volume VAT = new Volume(3.04f, 3.38f, 3.16f, 12.96f, 11.56f, 13.78f);
    private static final Volume GENERATOR = new Volume(5.84f, 4.48f, 14.18f, 9.84f, 8.67f, 14.7f);

    public static final class State extends BlockEntityRenderState {
        float fill;
        int angle;
        Volume volume;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.BIOFUEL_MACHINE_ENTITY.get(), context -> new BiofuelTankRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(BiofuelMachineBlockEntity entity, State state, float partial, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        state.fill = entity.storedFluid() / (float) entity.fluidCapacity();
        state.volume = entity.generator() ? GENERATOR : VAT;
        state.angle = switch (BiofuelMachineBlock.front(entity.getBlockState())) {
            case EAST -> 90;
            case WEST -> -90;
            case NORTH -> 180;
            default -> 0;
        };
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fill <= 0) return;
        Volume volume = state.volume;
        float surface = volume.y0() + (volume.y1() - volume.y0()) * state.fill;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(state.angle));
        pose.translate(-.5, 0, -.5);
        FluidPipeSightRenderer.submitBiofuelBox(pose, collector, state.lightCoords,
                volume.x0()/16, volume.y0()/16, volume.z0()/16, volume.x1()/16, surface/16, volume.z1()/16);
        pose.popPose();
    }
}
