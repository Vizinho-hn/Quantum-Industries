package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.StellarTransit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderPipelines;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;

/** Same star, builders, atlas and deployment curves as the sky. No camera or world mutation. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class StellarObservatoryRenderer extends InstrumentViewport<StellarObservatoryRenderer.View> {
    public record View(int x0, int y0, int x1, int y1, float scale, ScreenRectangle scissorArea,
                       ScreenRectangle bounds, float tick, float time, int selected) implements PictureInPictureRenderState {}

    public StellarObservatoryRenderer(MultiBufferSource.BufferSource buffers) { super(buffers); }
    @SubscribeEvent public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(View.class, StellarObservatoryRenderer::new);
    }
    @Override public Class<View> getRenderStateClass() { return View.class; }
    @Override protected String getTextureLabel() { return "quantum_observatory"; }
    @Override protected void drawInstrument(View view, PoseStack pose) {
        // The GUI pass starts with negative Z. Restore the sky’s front-to-back ordering.
        pose.scale(1, -1, -1);
        if (view.selected >= 0) {
            var route = OrbitalAssembly.ROUTES.get(view.selected);
            var target = StellarConstruction.target(route, view.tick, view.time);
            if (target != null) {
                double ease = OrbitalBuilder.ease((view.tick - StellarTransit.arrival(view.selected)) / 12.)
                        * OrbitalBuilder.ease((route.finish() + 21 - view.tick) / 16.);
                float zoom = (float) (1 + 3.8 * ease);
                double follow = ease * MatrioshkaSky.DISTANCE / (MatrioshkaSky.DISTANCE - target.z);
                pose.scale(zoom, zoom, 1);
                pose.translate(-target.x * follow, -target.y * follow, 0);
            }
        }
        var layer = RenderTypes.entityTranslucentEmissive(MatrioshkaSky.ATLAS);
        // Reproduce the perspective of the End camera inside an orthographic GUI.
        var projected = new VertexConsumerWrapper(bufferSource.getBuffer(layer)) {
            @Override public VertexConsumer addVertex(float x, float y, float z) {
                float perspective = MatrioshkaSky.DISTANCE / (MatrioshkaSky.DISTANCE - z);
                parent.addVertex(pose.last(), x * perspective, y * perspective, z);
                return this;
            }
        };
        StellarConstruction.drawSystem(new PoseStack().last(), projected, view.tick(),
                StellarTransit.arrivedAt((int) view.tick()), view.time());
    }

    public record Route(int layer, int completed, int total, int start, double finish) {}
    public static Route route(int id, float tick) {
        var route = OrbitalAssembly.ROUTES.get(id);
        return new Route(route.layer(), (int) route.advance(tick), route.count(), route.start(), route.finish());
    }

    public static int sectorCount() { return OrbitalAssembly.SECTORS; }
    public static int finished(int layer, float ticks) {
        int sum = 0;
        for (var route : OrbitalAssembly.ROUTES) if (route.layer() == layer) sum += (int) route.advance(ticks);
        return sum;
    }

    public static void show(GuiGraphicsExtractor g, int x, int y, int width, int height, float tick, float time, int selected) {
        g.blit(RenderPipelines.GUI_TEXTURED, MatrioshkaSky.ATLAS, x, y, 160f, 0f, width, height,
                704, 512, 1024, 1024);
        var clip = viewport(g, x, y, width, height);
        g.submitPictureInPictureRenderState(new View(clip.left(), clip.top(), clip.right(), clip.bottom(),
                clip.height() / 39f, clip, clip, tick, time, selected));
    }
}
