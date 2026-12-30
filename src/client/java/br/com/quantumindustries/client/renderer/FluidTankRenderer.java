package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.entity.FluidTankBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.Biofuel;
import br.com.quantumindustries.fluid.FluidTransfer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Renders the live liquid column inside the 1B fluid tank glass cage. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FluidTankRenderer implements BlockEntityRenderer<FluidTankBlockEntity, FluidTankRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        float fill;
        int color;
        boolean lava;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.FLUID_TANK_ENTITY.get(), context -> new FluidTankRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(FluidTankBlockEntity entity, State state, float partial, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        var resource = entity.fluidResource();
        state.fill = entity.storedFluid() <= 0 || resource.isEmpty()
                ? 0f : Math.clamp(entity.storedFluid() / (float) FluidTankBlockEntity.CAPACITY, 0f, 1f);
        state.lava = FluidTransfer.isLava(resource);
        state.color = state.lava ? 0xFFFF8620
                : resource.is(Fluids.WATER) ? 0xC83C94E8
                : resource.is(Biofuel.SOURCE.get()) ? 0xD49BAF49
                : 0xC88FCFB9;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fill <= 0f) return;
        float top = 3.05f + (12.95f - 3.05f) * state.fill;
        int light = state.lava ? 0xF000F0 : state.lightCoords;
        new FluidPipeSightRenderer.LiquidBox(
                2.35f / 16f, 3.05f / 16f, 2.35f / 16f,
                13.65f / 16f, top / 16f, 13.65f / 16f,
                state.color).submit(pose, collector, light);
    }
}
