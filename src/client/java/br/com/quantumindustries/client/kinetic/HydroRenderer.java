package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.block.MultiCell;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.hydro.HydroGeneratorBlockEntity;
import br.com.quantumindustries.hydro.HydroTurbineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.BiFunction;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The wheel of the turbine and the rotor above it share one vertical shaft. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class HydroRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, HydroRenderer.State> {
    private final String model, bone;
    private final Identifier texture, largeTexture;
    private final BiFunction<T, Float, Float> angle;

    private HydroRenderer(String model, String bone, BiFunction<T, Float, Float> angle) {
        this.model = model;
        this.bone = bone;
        this.angle = angle;
        texture = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/" + model + ".png");
        largeTexture = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/" + model + "_large.png");
    }

    public static final class State extends BlockEntityRenderState { float angle; boolean large; }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.HYDRO_TURBINE_ENTITY.get(),
                context -> new HydroRenderer<>("hydro_turbine", "runner", HydroTurbineBlockEntity::angle));
        event.registerBlockEntityRenderer(ModBlocks.HYDRO_GENERATOR_ENTITY.get(),
                context -> new HydroRenderer<>("hydro_generator", "rotor", HydroGeneratorBlockEntity::angle));
    }

    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(T machine, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(machine, state, partial, camera, overlay);
        state.angle = angle.apply(machine, partial);
        state.large = ((MultiCell) machine.getBlockState().getBlock()).cells(machine.getBlockPos(), machine.getBlockState()).size() > 1;
    }
    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var part = QksModelCache.get(state.large ? model + "_large" : model).bone(bone);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(state.angle));
        pose.translate(-.5, 0, -.5);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(state.large ? largeTexture : texture),
                (transform, out) -> QksCompiledModel.submitBone(part, transform, out, state.lightCoords));
        pose.popPose();
    }
}
