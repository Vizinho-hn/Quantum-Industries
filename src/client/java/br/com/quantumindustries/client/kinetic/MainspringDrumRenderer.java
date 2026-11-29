package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.block.entity.MainspringDrumBlockEntity;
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

/** Native QKS renderer for the Helical Mainspring Drum with procedural spiral spring deformation. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MainspringDrumRenderer
        implements BlockEntityRenderer<MainspringDrumBlockEntity, MainspringDrumRenderer.State> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/mainspring_drum.png");

    public static final class State extends BlockEntityRenderState {
        Direction.Axis axle = Direction.Axis.Z;
        float axleAngleDegrees;
        float tension;
        float leverAngleDegrees;
        boolean crankVisible;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.MAINSPRING_DRUM_ENTITY.get(),
                context -> new MainspringDrumRenderer());
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MainspringDrumBlockEntity drum, State state, float partialTick,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(drum, state, partialTick, camera, overlay);
        ClientKineticTracker.applyPending(drum);
        double time = drum.getLevel() == null ? 0.0 : drum.getLevel().getGameTime() + partialTick;
        state.axle = drum.axle();
        state.axleAngleDegrees = drum.rotation(time);
        state.tension = (float) drum.visualTension(partialTick);
        state.crankVisible = drum.installed();
        state.leverAngleDegrees = switch (drum.effectiveMode()) {
            case WINDING -> -28.0f;
            case LOCKED -> 0.0f;
            case RELEASING -> 30.0f;
        };
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        QksCompiledModel model = QksModelCache.get("mainspring_drum");
        pose.pushPose();
        if (state.axle == Direction.Axis.X) {
            pose.translate(0.5f, 0.5f, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(-90.0f));
            pose.translate(-0.5f, -0.5f, -0.5f);
        } else if (state.axle == Direction.Axis.Y) {
            pose.translate(0.5f, 0.5f, 0.5f);
            pose.mulPose(Axis.XP.rotationDegrees(90.0f));
            pose.translate(-0.5f, -0.5f, -0.5f);
        }

        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (passPose, consumer) -> {
            PoseStack work = new PoseStack();
            work.last().pose().set(passPose.pose());
            work.last().normal().set(passPose.normal());

            // 1. Stationary housing, feet, bearings and spring clamp
            QksCompiledModel.submitBone(model.bone("base"), work.last(), consumer, state.lightCoords);

            // 2. Mode & ratchet lever around its pivot
            var lever = model.bone("lever");
            work.pushPose();
            work.translate(lever.pivotX(), lever.pivotY(), lever.pivotZ());
            work.mulPose(Axis.XP.rotationDegrees(state.leverAngleDegrees));
            work.translate(-lever.pivotX(), -lever.pivotY(), -lever.pivotZ());
            QksCompiledModel.submitBone(lever, work.last(), consumer, state.lightCoords);
            work.popPose();

            // 3. Central through-axle & crank (rotates with QKS motion)
            var rotor = model.bone("rotor");
            work.pushPose();
            work.translate(rotor.pivotX(), rotor.pivotY(), rotor.pivotZ());
            work.mulPose(Axis.ZP.rotationDegrees(state.axleAngleDegrees));
            work.translate(-rotor.pivotX(), -rotor.pivotY(), -rotor.pivotZ());
            QksCompiledModel.submitBone(rotor, work.last(), consumer, state.lightCoords);
            if (state.crankVisible) {
                QksCompiledModel.submitBone(model.bone("crank"), work.last(), consumer, state.lightCoords);
            }
            work.popPose();

            // 4. Inner spring anchor hub locked to the spiral's inner tip angle
            var hub = model.bone("hub");
            if (hub != null) {
                work.pushPose();
                work.translate(hub.pivotX(), hub.pivotY(), hub.pivotZ());
                work.mulPose(Axis.ZP.rotationDegrees(MainspringSpiralMesh.innerTwistDegrees(state.tension)));
                work.translate(-hub.pivotX(), -hub.pivotY(), -hub.pivotZ());
                QksCompiledModel.submitBone(hub, work.last(), consumer, state.lightCoords);
                work.popPose();
            }

            // 5. Procedural spiral spring ribbon (anchored to outer clamp, coiling inward with real tension)
            MainspringSpiralMesh.submit(state.tension, work.last(), consumer, state.lightCoords);
        });

        pose.popPose();
    }
}
