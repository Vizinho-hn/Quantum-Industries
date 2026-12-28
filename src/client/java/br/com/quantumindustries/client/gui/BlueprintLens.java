package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.facility.AssemblyGuide;
import br.com.quantumindustries.client.facility.BlueprintRenderer;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.client.gui.VisorScreen.tr;

/** Local cut plane, independent of the console's shared construction layer and the drone queue. */
final class BlueprintLens extends AbstractWidget {
    private final BlueprintRenderer.Preview preview = new BlueprintRenderer.Preview();
    private final Facility core;
    private Blueprint plan;
    private float yaw, pitch;
    private int cut, pin;
    private boolean single, picking;
    private double downX, downY;
    private boolean progress, locate, follow;
    private Block filter;

    BlueprintLens(Facility core, int x, int y, int width, int height) {
        super(x, y, width, height, tr("model.open"));
        this.core = core;
        reset();
    }

    void reset() {
        plan = core.plan();
        filter = null;
        pin = -1;
        single = picking = false;
        yaw = core.front().toYRot() - 32;
        pitch = 28;
        cut = plan.height() - 1;
        progress = follow = core.crew().active();
        if (follow) pitch = 40;
        locate = false;
    }
    void update() {
        if (core.plan() != plan) reset();
        if (follow) {
            if (core.crew().active() && core.problem() != null) cut = core.problem().layer();
            else {
                follow = false;
                cut = plan.height() - 1;
            }
        }
        if (locate) {
            var problem = core.problem();
            if (problem == null) reset();
            else cut = problem.layer();
        }
    }
    void inspect(Block material) {
        reset();
        progress = true;
        follow = false;
        filter = material;
    }
    Block filter() { return filter; }
    void focus() {
        if (core.problem() == null) return;
        follow = false;
        filter = null;
        pin = -1;
        progress = locate = true;
        pitch = 64;
        update();
    }
    void slice(int step) {
        follow = locate = false;
        pin = -1;
        cut = Math.clamp(cut + step, 0, plan.height() - 1);
    }
    boolean single() { return single; }
    void isolate() {
        single = !single;
        if (single) {
            if (pin >= 0) cut = plan.cells().get(pin).layer();
            pitch = Math.max(pitch, 54);
        }
    }
    Blueprint.Cell selected() {
        return pin < 0 ? null : plan.cells().get(pin);
    }
    private Blueprint.Cell candidate() { return locate ? core.problem() : selected(); }
    boolean canMark() { return candidate() != null || AssemblyGuide.target(core) != null; }
    boolean marked() {
        var mark = AssemblyGuide.target(core);
        return mark != null && (candidate() == null || mark.equals(candidate()));
    }
    void mark() { AssemblyGuide.toggle(core, candidate()); }

    Component selectionStatus() {
        var cell = selected();
        var level = core.getLevel();
        if (cell == null || level == null) return Component.empty();
        var fault = cell == core.problem() ? core.fault() : cell.test(level);
        if (fault != Blueprint.Fault.OK)
            return Facility.faultMessage(cell, fault);
        return tr(cell.optional() && level.isEmptyBlock(cell.pos()) ? "model.optional" : "model.built")
                .copy().append(" • ").append(cell.block().getName()).append(" • " + cell.pos().toShortString());
    }
    void toggle() {
        pin = -1;
        filter = null;
        locate = false;
        if (follow) cut = plan.height() - 1;
        progress = !progress;
        follow = progress && core.crew().active();
    }
    boolean work() { return progress; }
    boolean locating() { return locate; }
    int cut() { return cut; }
    Component heightLabel() { return tr(single ? "model.floor" : follow ? "model.follow" : "model.height", cut); }
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        preview.show(g, getX(), getY(), getWidth(), getHeight(), core, cut, progress, locate, single, filter, pin, pitch, yaw);
    }
    private void turn(double dx, double dy) {
        yaw = (float)((yaw + dx) % 360);
        pitch = (float)Math.clamp(pitch + dy, 6, 90);
    }
    @Override public void onClick(MouseButtonEvent event, boolean twice) {
        downX = event.x();
        downY = event.y();
        picking = true;
    }
    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        if (picking && Math.hypot(event.x() - downX, event.y() - downY) < 2) return;
        picking = false;
        turn(dx * 1.4, -dy);
    }
    @Override public void onRelease(MouseButtonEvent event) {
        if (!picking) return;
        picking = false;
        if (!visible || plan != core.plan() || Math.hypot(event.x() - downX, event.y() - downY) >= 2) return;
        int hit = preview.pick(plan, (downX - getX()) / getWidth(), (downY - getY()) / getHeight());
        pin = hit == pin ? -1 : hit;
        if (pin >= 0) follow = locate = false;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!isMouseOver(x, y) || dy == 0) return false;
        slice((int)Math.signum(dy));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (!visible || !isFocused()) return false;
        switch (event.key()) {
            case GLFW.GLFW_KEY_LEFT -> turn(-10, 0);
            case GLFW.GLFW_KEY_RIGHT -> turn(10, 0);
            case GLFW.GLFW_KEY_UP -> turn(0, 5);
            case GLFW.GLFW_KEY_DOWN -> turn(0, -5);
            case GLFW.GLFW_KEY_PAGE_UP -> slice(1);
            case GLFW.GLFW_KEY_PAGE_DOWN -> slice(-1);
            case GLFW.GLFW_KEY_SPACE -> toggle();
            case GLFW.GLFW_KEY_F -> isolate();
            case GLFW.GLFW_KEY_M -> mark();
            case GLFW.GLFW_KEY_HOME -> reset();
            default -> { return false; }
        }
        return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, tr("model.open"), heightLabel());
        output.add(NarratedElementType.USAGE, tr("model.help"), tr("model.keys"));
    }
}
