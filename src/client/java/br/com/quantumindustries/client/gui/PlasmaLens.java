package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.facility.FusionRenderer;
import br.com.quantumindustries.facility.FusionPlant;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.client.gui.VisorScreen.tr;

/** A local camera, with the same plasma as the multiblock. It cannot send a reactor command. */
final class PlasmaLens extends AbstractWidget {
    private final FusionPlant plant;
    private float elevation = 27;
    private float yaw = -12;
    private boolean structure = true, pressed;
    private double distance;

    PlasmaLens(FusionPlant plant, int x, int y, int width, int height) {
        super(x, y, width, height, tr("fusion.tab"));
        this.plant = plant;
    }

    String toggleHint() { return structure ? "fusion.hide" : "fusion.show"; }
    int elevation() { return Math.round(elevation); }

    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        FusionRenderer.show(g, getX(), getY(), getWidth(), getHeight(), plant, partial, elevation, yaw, structure);
    }
    @Override public void onClick(MouseButtonEvent event, boolean twice) {
        pressed = true;
        distance = 0;
    }
    @Override public void onRelease(MouseButtonEvent event) {
        if (pressed && distance < 1 && isMouseOver(event.x(), event.y())) structure = !structure;
        pressed = false;
    }
    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        distance += Math.abs(dx) + Math.abs(dy);
        turn(dx * 1.5, -dy);
    }
    private void turn(double azimuth, double tilt) {
        yaw = (float) ((yaw + azimuth) % 360);
        elevation = (float) Math.clamp(elevation + tilt, 3, 90);
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!isMouseOver(x, y) || dy == 0) return false;
        turn(0, 5 * dy);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (!isFocused()) return false;
        switch (event.key()) {
            case GLFW.GLFW_KEY_LEFT -> turn(-10, 0);
            case GLFW.GLFW_KEY_RIGHT -> turn(10, 0);
            case GLFW.GLFW_KEY_UP -> turn(0, 5);
            case GLFW.GLFW_KEY_DOWN -> turn(0, -5);
            case GLFW.GLFW_KEY_SPACE -> structure = !structure;
            case GLFW.GLFW_KEY_HOME -> { elevation = 27; yaw = -12; }
            default -> { return false; }
        }
        return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, tr("fusion.axis", elevation()));
        out.add(NarratedElementType.USAGE, tr(toggleHint()), tr("fusion.keys"));
    }
}
