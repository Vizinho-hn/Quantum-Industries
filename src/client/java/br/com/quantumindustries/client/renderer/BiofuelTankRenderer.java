package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.client.render.MachinePose;
import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.client.renderer.MultiBufferSource;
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
    // Blockbench fronts are +Z. Leave room for the lower sill, glass and agitator bearing.
    private record Volume(float x0, float y0, float z0, float x1, float y1, float z1, int tint) {
        FluidPipeSightRenderer.LiquidBox at(float fill) {
            float surface = y0 + (y1 - y0) * Math.clamp(fill, 0, 1);
            return new FluidPipeSightRenderer.LiquidBox(x0 / 16, y0 / 16, z0 / 16,
                    x1 / 16, surface / 16, z1 / 16, tint);
        }
    }

    private static final Volume VAT = new Volume(3.05f, 3.55f, 3.05f, 12.95f, 11.45f, 13.46f, 0xb89baf49);
    private static final Volume GENERATOR = new Volume(11.02f, 4.02f, 14.03f, 12.98f, 9.98f, 14.96f, 0xff9baf49);

    public static final class State extends BlockEntityRenderState {
        MachinePose motion;
        float angle;
        ProcessAssembly assembly;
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
        state.motion = MachinePose.capture(entity, partial);
        state.assembly = ProcessAssembly.of(entity.getBlockState());
        state.angle = -BiofuelMachineBlock.front(entity.getBlockState()).toYRot();
    }

    private static Volume tank(ProcessAssembly assembly) {
        return assembly == ProcessAssembly.BIOFUEL ? GENERATOR : VAT;
    }

    public static void preview(ProcessAssembly assembly, float fill, PoseStack pose, MultiBufferSource buffers) {
        if (fill > 0) tank(assembly).at(fill).preview(pose, buffers);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.assembly == null) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(state.angle));
        pose.translate(-.5, 0, -.5);
        state.assembly.submit(pose, state.motion.turns(), collector, state.lightCoords);
        if (state.motion.fill() > 0)
            tank(state.assembly).at(state.motion.fill()).submit(pose, collector, state.lightCoords);
        pose.popPose();
    }
}
