package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.StellarProgress;
import br.com.quantumindustries.facility.StellarTransit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.client.gui.QuiMachineScreen.tr;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** The rail spans the complete assembly. Its available part grows with the shared End clock. */
final class OrbitalTimeline extends AbstractWidget {
    private final OrbitalPlayback playback;

    OrbitalTimeline(int x, int y, OrbitalPlayback playback) {
        super(x, y, 177, 11, tr("sky.timeline"));
        this.playback = playback;
    }

    int frame() { return (int) playback.position(); }
    private int pixel(float tick) {
        return getX() + Math.round((getWidth() - 1) * tick / StellarProgress.FINISHED);
    }
    private int sample(double x) {
        double t = Math.clamp((x - getX()) / (getWidth() - 1), 0, 1);
        return Math.min(playback.limit(), (int) Math.round(t * StellarProgress.FINISHED));
    }
    private void scrub(double x) {
        if (visible && active) playback.scrub(sample(x));
    }
    @Override public void onClick(MouseButtonEvent event, boolean twice) { scrub(event.x()); }
    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) { scrub(event.x()); }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0 || !isMouseOver(x, y) || !active) return false;
        playback.scrub(frame() + (dy > 0 ? 1 : -1));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (!isFocused() || !visible || !active) return false;
        switch (event.key()) {
            case GLFW.GLFW_KEY_LEFT -> playback.scrub(frame() - 1);
            case GLFW.GLFW_KEY_RIGHT -> playback.scrub(frame() + 1);
            case GLFW.GLFW_KEY_HOME -> playback.scrub(0);
            case GLFW.GLFW_KEY_END -> playback.scrub(playback.limit());
            default -> { return false; }
        }
        return true;
    }
    private Component readout(int t) {
        return tr("sky.frame", t, playback.limit());
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, getMessage(), readout(frame()));
        out.add(NarratedElementType.USAGE, tr("sky.scrub"));
    }
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int y = getY() + 5, head = pixel(playback.position());
        g.fill(getX(), y - 2, getRight(), y + 2, 0xff273940);
        if (playback.limit() == 0) return;
        g.fill(getX(), y - 2, pixel(playback.limit()) + 1, y + 2, 0xff397488);
        g.fill(getX(), y - 2, head + 1, y + 2, 0xff8de7c0);
        for (int id = 0; id < StellarTransit.COUNT; id++) {
            int t = StellarTransit.crossing(id);
            if (t > playback.limit()) break;
            int x = pixel(t);
            g.fill(x, y - 3, x + 1, y + 3, id == playback.selected() ? TEXT : 0xff694a2a);
            g.fill(x, y - 3, x + 1, y - 1, ACCENT);
        }
        if (isHovered()) {
            int t = sample(mx), x = pixel(t);
            g.fill(x, y - 4, x + 1, y + 4, TEXT);
            var hint = readout(frame()).copy().append("\n").append(tr("sky.scrub"));
            g.setTooltipForNextFrame(Minecraft.getInstance().font.split(hint, 178), mx, my);
        }
        g.fill(head - 1, y - 4, head + 2, y + 4, isHoveredOrFocused() ? TEXT : ACCENT);
        g.fill(head, y - 2, head + 1, y + 2, 0xff52371c);
    }
}
