package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.facility.FusionPlant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;

/** The cutaway and the world share exactly the same ramp, field and power reading. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class FusionRenderer extends InstrumentViewport<FusionRenderer.View> {
    private static final Identifier RAY = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "textures/block/origin_ray.png");

    record State(int tier, float field, float output, float motion) {}
    public record View(int x0, int y0, int x1, int y1, float scale, ScreenRectangle scissorArea,
                       ScreenRectangle bounds, State state, FusionCutaway frame, float tilt, float yaw) implements PictureInPictureRenderState {}

    public FusionRenderer(MultiBufferSource.BufferSource buffers) { super(buffers); }
    @SubscribeEvent public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(View.class, FusionRenderer::new);
    }
    @Override public Class<View> getRenderStateClass() { return View.class; }
    @Override protected String getTextureLabel() { return "quantum_plasma"; }

    static State state(FusionPlant plant, float partial) {
        float field = !plant.complete() ? 0 : plant.charged() ? 1
                : plant.running() ? (float) plant.warmup() / plant.warmSteps() : 0;
        float output = field == 1 ? (float) plant.lastOutput() / plant.ratedPower() : 0;
        return new State(plant.tier(), field, output, field > 0 ? plant.motion(partial) : 0);
    }

    static void draw(PoseStack.Pose matrix, VertexConsumer out, State state) {
        var torus = PlasmaTorus.SIZES[state.tier];
        var local = new PoseStack();
        local.last().pose().set(matrix.pose());
        local.last().normal().set(matrix.normal());
        local.translate(.5, 2.5 + state.tier, 2.5 + torus.radius);
        torus.draw(local.last(), out, new BeamMesh(local.last(), out), state);
    }

    public static void show(GuiGraphicsExtractor g, int x, int y, int width, int height,
                            FusionPlant plant, float pt, float elevation, float yaw, boolean structure) {
        var clip = viewport(g, x, y, width, height);
        var state = state(plant, pt);
        var frame = structure ? FusionCutaway.of(plant) : null;
        float radius = structure ? frame.radius : PlasmaTorus.SIZES[state.tier].radius + 1.15f;
        float heightLimit = structure ? frame.height : .95f;
        float tilt = (float) Math.toRadians(elevation);
        float halfHeight = radius * (float) Math.sin(tilt) + heightLimit * (float) Math.cos(tilt);
        float scale = .5f * Math.min(clip.width() / radius, clip.height() / halfHeight);
        g.submitPictureInPictureRenderState(new View(clip.left(), clip.top(), clip.right(), clip.bottom(),
                scale, clip, clip, state, frame, tilt, yaw));
    }

    @Override protected void drawInstrument(View view, PoseStack pose) {
        var state = view.state;
        var torus = PlasmaTorus.SIZES[state.tier];
        pose.scale(1, -1, -1);
        pose.mulPose(Axis.XP.rotation(view.tilt));
        pose.mulPose(Axis.YP.rotationDegrees(view.yaw));
        // The colours on the instrument encode state. Rotating the view must not darken the readout.
        pose.last().normal().identity().rotateX((float) Math.PI + .4f);
        var out = bufferSource.getBuffer(RenderTypes.entityTranslucentEmissive(RAY));
        var mesh = new BeamMesh(pose.last(), out);
        if (view.frame != null) view.frame.draw(pose.last(), out);
        else {
            FacilityRenderer.ring(mesh, Vec3.ZERO, torus.radius, 0x35576a, .045);
            for (int i = 0; i < 16; i++) {
                double angle = Math.TAU * i / 16;
                var dir = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                mesh.beam(dir.scale(torus.radius + .65), dir.scale(torus.radius + (i % 4 == 0 ? 1.04 : .81)),
                        .045, i % 4 == 0 ? 0xffbc66 : 0x5486a0, 240);
            }
        }
        if (state.field > 0) torus.draw(pose.last(), out, mesh, state);
    }
}
