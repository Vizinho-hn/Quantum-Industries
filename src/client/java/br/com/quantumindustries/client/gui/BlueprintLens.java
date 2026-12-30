package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.facility.AssemblyGuide;
import br.com.quantumindustries.client.facility.BlueprintRenderer;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.client.gui.VisorScreen.tr;

/** Local cut plane, independent of the console's shared construction layer and the drone queue. */
final class BlueprintLens extends AbstractWidget {
    private final BlueprintRenderer.Preview preview = new BlueprintRenderer.Preview();
    private final Facility core;
    private Blueprint plan;
    private float yaw, pitch;
    private int cut, pin, zoom;
    private boolean textured;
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
        zoom = 1;
        textured = true;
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
    boolean textured() { return textured && !progress; }
    int zoom() { return zoom; }
    private void texture() {
        textured = !textured();
        if (progress) {
            progress = locate = follow = false;
            filter = null;
        }
    }
    private void magnify() { zoom = zoom == 8 ? 1 : zoom * 2; }
    private void adjacent(int delta) {
        if (pin < 0 && filter == null) return;
        var cells = plan.cells();
        var block = pin < 0 ? filter : cells.get(pin).block();
        if (block == Blocks.AIR) return; // Clearances are hidden as soon as they are clear.
        int at = pin < 0 && delta < 0 ? 0 : pin;
        for (int n = 0; n < cells.size(); n++) {
            at = Math.floorMod(at + delta, cells.size());
            var cell = cells.get(at);
            if (cell.block() != block || filter != null && cell.optional()) continue;
            pin = at;
            cut = cell.layer();
            follow = locate = false;
            return;
        }
    }
    boolean work() { return progress; }
    boolean locating() { return locate; }
    int cut() { return cut; }
    Component heightLabel() { return tr(single ? "model.floor" : follow ? "model.follow" : "model.height", cut); }
    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        preview.show(g, getX(), pictureY(), getWidth(), pictureHeight(), core, cut, progress, locate, single,
                filter, pin, pitch, yaw, textured(), zoom);
        g.nextStratum();
        int over = tool(mx, my);
        chip(g, getX() + 2, MODE_WIDTH, tr(progress ? "model.work" : textured ? "model.blocks" : "model.colors"), over == 1);
        chip(g, getRight() - ZOOM_WIDTH - 2, ZOOM_WIDTH, Component.literal(zoom + "×"), over == 2);
        boolean guided = AssemblyGuide.following(core);
        if (core.problem() != null || guided)
            chip(g, getX() + MODE_WIDTH + 4, ROUTE_WIDTH, tr(guided ? "model.stop" : "model.guide"), over == 3 || guided);
        if (over > 0) {
            var hint = tr(over == 1 ? "model.change" : over == 2 ? "model.magnify" : "model.route");
            g.setTooltipForNextFrame(Minecraft.getInstance().font.split(hint, 180), mx, my);
        }
    }
    private static final int MODE_WIDTH = 38, ROUTE_WIDTH = 36, ZOOM_WIDTH = 19, TOOL_HEIGHT = 12;
    // Keep all selectable cells below the controls, even in the small reactor view.
    int pictureY() { return getY() + TOOL_HEIGHT + 4; }
    int pictureHeight() { return getBottom() - pictureY(); }

    private int tool(double x, double y) {
        if (y < getY() + 2 || y >= getY() + TOOL_HEIGHT + 2) return 0;
        if (x >= getX() + 2 && x < getX() + MODE_WIDTH + 2) return 1;
        if (x >= getX() + MODE_WIDTH + 4 && x < getX() + MODE_WIDTH + 4 + ROUTE_WIDTH
                && (core.problem() != null || AssemblyGuide.following(core))) return 3;
        return x >= getRight() - ZOOM_WIDTH - 2 && x < getRight() - 2 ? 2 : 0;
    }
    private void chip(GuiGraphicsExtractor g, int x, int width, Component text, boolean highlight) {
        var font = Minecraft.getInstance().font;
        int y = getY() + 2;
        g.fill(x, y, x + width, y + TOOL_HEIGHT, highlight ? 0xff638fab : 0xff304964);
        g.fill(x + 1, y + 1, x + width - 1, y + TOOL_HEIGHT - 1, highlight ? 0xff20415c : 0xff101f31);
        g.text(font, text, x + (width - font.width(text)) / 2, y + 2, highlight ? 0xffffdf90 : 0xff9adbef, false);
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
        int start = tool(downX, downY);
        if (start != 0) {
            if (start == tool(event.x(), event.y())) {
                if (start == 1) texture();
                else if (start == 2) magnify();
                else AssemblyGuide.toggleRoute(core);
            }
            return;
        }
        if (downY < pictureY()) return;
        int hit = preview.pick(plan, (downX - getX()) / getWidth(), (downY - pictureY()) / pictureHeight());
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
            case GLFW.GLFW_KEY_G -> AssemblyGuide.toggleRoute(core);
            case GLFW.GLFW_KEY_V -> texture();
            case GLFW.GLFW_KEY_Z -> magnify();
            case GLFW.GLFW_KEY_LEFT_BRACKET -> adjacent(-1);
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> adjacent(1);
            case GLFW.GLFW_KEY_HOME -> reset();
            default -> { return false; }
        }
        return true;
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, tr("model.open"), heightLabel());
        output.add(NarratedElementType.USAGE, tr("model.help"), tr("model.keys"), tr("model.zoom"), tr("model.route"));
    }
}
