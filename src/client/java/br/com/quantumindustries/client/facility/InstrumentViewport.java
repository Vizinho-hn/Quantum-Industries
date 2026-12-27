package br.com.quantumindustries.client.facility;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Vector2f;

/** Local instruments use the screen's scaled coordinates, including the compact GUI layout. */
abstract class InstrumentViewport<T extends PictureInPictureRenderState> extends PictureInPictureRenderer<T> {
    private T drawn;

    InstrumentViewport(MultiBufferSource.BufferSource buffers) { super(buffers); }

    @Override protected float getTranslateY(int height, int guiScale) { return height * .5f; }

    @Override protected boolean textureIsReadyToBlit(T view) {
        return view.equals(drawn);
    }

    @Override protected final void renderToTexture(T view, PoseStack pose) {
        drawInstrument(view, pose);
        drawn = view;
    }

    protected abstract void drawInstrument(T view, PoseStack pose);

    static ScreenRectangle viewport(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        var from = g.pose().transformPosition(x, y, new Vector2f());
        var to = g.pose().transformPosition(x + width, y + height, new Vector2f());
        return new ScreenRectangle(Math.round(from.x), Math.round(from.y),
                Math.max(1, Math.round(to.x) - Math.round(from.x)), Math.max(1, Math.round(to.y) - Math.round(from.y)));
    }
}
