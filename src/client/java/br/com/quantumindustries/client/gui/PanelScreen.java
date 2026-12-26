package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexJeiBridge;
import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.item.QuantumGuidebookItem;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.logistics.MachineFaces.Medium;
import br.com.quantumindustries.menu.PortConfigurationMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Vector2d;

/**
 * Hand drawn panel of a machine: the sheet comes from tools/draw-panels.py and only the live values are written over it.
 * Connections and numbers stay on side tabs. The open tab closes with a second click.
 */
public abstract class PanelScreen<M extends PortConfigurationMenu> extends AbstractContainerScreen<M> {
    public enum Page { MAIN, PORTS, DETAILS }

    protected static final int PENCIL = 0xfff3f8fc, SOFT = 0xffb3c8dc, WARM = 0xfff6b553, ALERT = 0xffff9a8c;
    private static final int TOP = 22, LINE = 11, VIEW_TOP = 39, VIEW_HEIGHT = 112;

    private static final Identifier SHEET = Identifier.fromNamespaceAndPath("quantumindustries", "textures/gui/panel/blueprint.png");

    private final Block machine;
    private Page page = Page.MAIN;
    private Medium medium = Medium.ENERGY;
    private boolean sync, holding;
    private double dragged;
    private final MachineView view = new MachineView();
    private int tabs, mouseX, mouseY;
    private Runnable recipes;

    protected PanelScreen(M menu, Inventory inventory, Component title, Block machine, int width, int height) {
        super(menu, inventory, title, width, height);
        this.machine = machine;
        titleLabelY = inventoryLabelY = -10000;
    }

    protected abstract void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial);
    protected abstract void drawDetails(GuiGraphicsExtractor g, int mx, int my);

    public final Page page() { return page; }

    @Override protected void init() {
        super.init();
        tabs = 0;
        recipes = CodexJeiBridge.process(BuiltInRegistries.BLOCK.getKey(machine).getPath());
        tab("connections", 184, () -> open(Page.PORTS), Page.PORTS);
        tab("information", 197, () -> open(Page.DETAILS), Page.DETAILS);
        if (QuantumGuidebookItem.chapterFor(machine) != null) tab("codex", 210, () -> press(PortConfigurationMenu.OPEN_CODEX), null);
        if (page != Page.PORTS) return;
        key("energy", 9, TOP, 44, 0, 46, 206, 206, () -> medium == Medium.ENERGY, () -> medium = Medium.ENERGY);
        key("items", 53, TOP, 32, 0, 46, 222, 222, () -> medium == Medium.ITEMS, () -> medium = Medium.ITEMS);
        key("panel.sync", imageWidth - 93, TOP, 84, 94, 94, 206, 222, () -> sync, () -> sync = !sync);
        view.place(leftPos + 5, topPos + VIEW_TOP, imageWidth - 10, VIEW_HEIGHT);
    }

    /** Opens a page, or goes back to the machine when it is already open. */
    private void open(Page next) {
        page = page == next ? Page.MAIN : next;
        boolean hidden = page != Page.MAIN;
        holding = false;
        menu.coveringInventory = page == Page.PORTS;
        if (page == Page.PORTS) view.aim(front());
        if (menu.showingFaces != hidden) {
            menu.showingFaces = hidden;
            press(hidden ? PortConfigurationMenu.HIDE_MACHINE_SLOTS : PortConfigurationMenu.SHOW_MACHINE_SLOTS);
        }
        rebuildWidgets();
    }

    private void press(int button) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        mouseX = mx;
        mouseY = my;
        sprite(g, 0, 0, 0, 0, imageWidth, imageHeight);
        label(g, title, 9, 8, imageWidth - 18, PENCIL);
        switch (page) {
            case MAIN -> drawMain(g, mx, my, partial);
            case PORTS -> drawPorts(g, mx, my);
            case DETAILS -> drawDetails(g, mx, my);
        }
        super.extractContents(g, mx, my, partial);
        extractTooltip(g, mx, my);
    }

    /** Space beside the panel that the item list must leave free. */
    public final List<Rect2i> tabArea() {
        return List.of(new Rect2i(leftPos + imageWidth, topPos + 9, 22, tabs * 25));
    }

    /** A click on a side tab must not throw the stack held by the mouse. */
    @Override protected boolean hasClickedOutside(double x, double y, int left, int top) {
        return super.hasClickedOutside(x, y, left, top) && tabArea().stream().noneMatch(area -> area.contains((int) x, (int) y));
    }

    /** Area that opens the recipes of the machine in the item list, usually the arrow. */
    protected Rect2i recipeArea() { return null; }

    protected final boolean hasRecipes() { return recipes != null; }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        var area = recipeArea();
        if (page == Page.MAIN && recipes != null && area != null && event.button() == 0 && menu.getCarried().isEmpty()
                && over(area.getX(), area.getY(), area.getWidth(), area.getHeight(), (int) event.x(), (int) event.y())) {
            recipes.run();
            return true;
        }
        if (page == Page.PORTS && event.button() <= 1 && view.contains(event.x(), event.y())) {
            holding = true;
            dragged = 0;
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!holding) return super.mouseDragged(event, dx, dy);
        dragged += Math.abs(dx) + Math.abs(dy);
        if (dragged >= 3) view.turn(dx, dy);
        return true;
    }

    /** A press that did not move the machine is a click on one of its sides. */
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (!holding) return super.mouseReleased(event);
        holding = false;
        var side = dragged < 3 && event.button() == 0 ? view.pick(event.x(), event.y()) : null;
        if (side != null) turn(side);
        return true;
    }

    protected static Component tr(String key, Object... arguments) { return Component.translatable("gui.quantumindustries.qui." + key, arguments); }

    protected final String decimal(double number) {
        return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')), "%.1f", number);
    }

    protected final void sprite(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) { sprite(g, x, y, u, v, w, h, -1); }

    private void sprite(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int tint) {
        if (w > 0 && h > 0) g.blit(RenderPipelines.GUI_TEXTURED, SHEET, leftPos + x, topPos + y, u, v, w, h, 256, 256, tint);
    }

    /** Slot of the machine. The wide one marks what goes in and what comes out. */
    protected final void slot(GuiGraphicsExtractor g, int x, int y, boolean wide) {
        if (wide) sprite(g, x - 3, y - 3, 184, 74, 22, 22);
        else sprite(g, x - 1, y - 1, 208, 74, 18, 18);
    }

    /** Arrow of 50 x 18 filled from the left. */
    protected final void arrow(GuiGraphicsExtractor g, int x, int y, int value, int max) {
        sprite(g, x, y, 0, 184, 50, 18);
        sprite(g, x, y, 52, 184, value <= 0 || max <= 0 ? 0 : 1 + Math.clamp((long) value * 48 / max, 1, 49), 18);
    }

    /** Tube of 11 x 44 filled from the bottom. */
    protected final void tube(GuiGraphicsExtractor g, int x, int y, int value, int max) {
        int filled = value <= 0 || max <= 0 ? 0 : (int) Math.clamp((long) value * 42 / max, 1, 42);
        sprite(g, x, y, 184, 98, 11, 44);
        sprite(g, x + 1, y + 43 - filled, 198, 141 - filled, 9, filled);
    }

    protected final void plus(GuiGraphicsExtractor g, int x, int y) { sprite(g, x, y, 226, 42, 5, 9); }

    protected final void thermometer(GuiGraphicsExtractor g, int x, int y) { sprite(g, x, y, 224, 24, 9, 16); }

    /** Text that shrinks to 70% to fit. What is still too long ends in an ellipsis and shows in full on hover. */
    protected final void label(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        String shown = text.getString();
        int length = font.width(shown);
        if (length <= width) {
            g.text(font, shown, leftPos + x, topPos + y, color, false);
            return;
        }
        float scale = Math.max(.7f, width / (float) length);
        if (length * scale > width + .5f) {
            shown = font.plainSubstrByWidth(shown, (int) (width / scale) - font.width("…")) + "…";
            if (over(x, y - 1, width, 10, mouseX, mouseY)) tooltip(g, text);
        }
        CodexTheme.drawScaledText(g, font, shown, leftPos + x, topPos + y + Math.round((1 - scale) * 4), scale, color);
    }

    protected final void labelRight(GuiGraphicsExtractor g, Component text, int right, int y, int width, int color) {
        int length = Math.min(width, font.width(text));
        label(g, text, right - length, y, length, color);
    }

    /** One line of the page of numbers. */
    protected final void row(GuiGraphicsExtractor g, int index, Component name, String value) {
        int y = TOP + 1 + index * LINE, right = imageWidth - 9, length = Math.min(100, font.width(value));
        labelRight(g, Component.literal(value), right, y, 100, PENCIL);
        label(g, name, 9, y, imageWidth - 24 - length, SOFT);
    }

    protected final boolean over(int x, int y, int w, int h, int mx, int my) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h;
    }

    protected final void tooltip(GuiGraphicsExtractor g, Component... lines) {
        g.setComponentTooltipForNextFrame(font, List.of(lines), mouseX, mouseY);
    }

    /** Why there is no power. A new machine starts with every side closed, so a cable beside it does nothing yet. */
    protected final Component noPower() {
        var entity = minecraft.level.getBlockEntity(menu.position);
        if (entity != null) for (var side : Direction.values())
            if (MachineFaces.effective(entity, Medium.ENERGY, side).allowsInput()) return tr("no_power");
        return tr("no_open_side");
    }

    protected final void energyHint(GuiGraphicsExtractor g, int energy, int capacity, String rate) {
        tooltip(g, tr("energy"), Component.literal(energy + " / " + capacity + " FE"), Component.literal(rate + " FE/t"));
    }

    protected final void progressHint(GuiGraphicsExtractor g, int progress, int duration) {
        var lines = new ArrayList<Component>();
        lines.add(Component.literal((duration > 0 ? Math.clamp(progress * 100L / duration, 0, 100) : 0) + "%"));
        if (progress > 0) lines.add(tr("remaining", decimal(Math.max(0, duration - progress) / 20d) + " s"));
        if (hasRecipes()) lines.add(tr("process_recipes"));
        tooltip(g, lines.toArray(Component[]::new));
    }

    private void tab(String key, int icon, Runnable click, Page opens) {
        int y = 9 + tabs++ * 25;
        widget(key, imageWidth - 1, y, 22, 22, click, (g, button) -> {
            boolean on = opens != null && opens == page;
            if (on) sprite(g, imageWidth - 4, y, 208, 0, 25, 22);
            else sprite(g, imageWidth - 1, y, 184, 0, 22, 22);
            sprite(g, imageWidth + 4, y + 5, icon, 24, 12, 12, on || button.isHoveredOrFocused() ? WARM : -1);
            if (button.isHovered()) tooltip(g, on ? tr("panel.back") : tr(key));
        });
    }

    private void key(String key, int x, int y, int w, int off, int on, int offV, int onV, java.util.function.BooleanSupplier selected, Runnable click) {
        widget(key, x, y, w, 14, click, (g, button) -> {
            boolean lit = selected.getAsBoolean();
            sprite(g, x, y, lit ? on : off, lit ? onV : offV, w, 14);
            var name = tr(key.equals("energy") ? "panel.energy" : key);
            int length = Math.min(w - 4, font.width(name));
            label(g, name, x + (w - length) / 2, y + 3, length, lit ? PENCIL : button.isHoveredOrFocused() ? WARM : SOFT);
            if (button.isHovered() && key.equals("panel.sync")) tooltip(g, tr("sync"));
        });
    }

    private interface Face { void draw(GuiGraphicsExtractor g, Button button); }

    private void widget(String key, int x, int y, int w, int h, Runnable click, Face face) {
        addRenderableWidget(new Button(Button.builder(tr(key), b -> click.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) { face.draw(g, this); }
        });
    }

    private BlockState state() {
        var state = minecraft.level.getBlockState(menu.position);
        return state.is(machine) ? state : machine.defaultBlockState();
    }

    private Direction front() { return state().getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH); }

    private void turn(Direction side) {
        var entity = minecraft.level.getBlockEntity(menu.position);
        if (!(entity instanceof MachineFaces.Owner) || MachineFaces.physical(entity, medium, side) == ConnectionMode.NONE) return;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        press(MachineFaces.button(medium, side, MachineFaces.next(entity, medium, side), sync));
    }

    /** What a side does, or null when nothing can be connected to it. */
    private ConnectionMode mode(Direction side) {
        var entity = minecraft.level.getBlockEntity(menu.position);
        return entity == null || MachineFaces.physical(entity, medium, side) == ConnectionMode.NONE ? null
                : MachineFaces.effective(entity, medium, side);
    }

    private static Component name(ConnectionMode mode) {
        return switch (mode) {
            case null -> tr("fixed");
            case PULL -> tr("input");
            case PUSH -> tr("output");
            default -> mode.label();
        };
    }

    private static int color(ConnectionMode mode) {
        return switch (mode) {
            case PUSH -> WARM;
            case PULL -> 0xff8fd8ff;
            case AUTO -> PENCIL;
            case NONE -> 0xff8fb0cf;
        };
    }

    private Component sideName(Direction side) {
        var front = front();
        var name = tr(side == Direction.UP ? "top" : side == Direction.DOWN ? "bottom" : side == front ? "front"
                : side == front.getOpposite() ? "back" : side == front.getClockWise() ? "left" : "right");
        return side.getAxis().isVertical() ? name : name.copy().append(" · ")
                .append(Component.translatable("gui.quantumindustries.connection.face." + side.getName()));
    }

    private Component neighbor(Direction side) {
        BlockPos beside = menu.position.relative(side);
        var state = minecraft.level.hasChunkAt(beside) ? minecraft.level.getBlockState(beside) : null;
        if (state == null || state.isAir()) return tr("visor.nothing");
        var entity = minecraft.level.getBlockEntity(beside);
        var name = state.getBlock().getName();
        return MachineFaces.compatible(entity, medium) && entity instanceof ConfigurableConduit conduit
                ? name.append(" · ").append(conduit.connectionMode(side.getOpposite()).label()) : name;
    }

    /** Icon of a neighbor that may exchange something with the machine. Floor and walls stay out. */
    private void note(GuiGraphicsExtractor g, Direction side) {
        var beside = menu.position.relative(side);
        if (!view.clear(side) || !minecraft.level.hasChunkAt(beside) || minecraft.level.getBlockEntity(beside) == null) return;
        var icon = new ItemStack(minecraft.level.getBlockState(beside).getBlock());
        if (icon.isEmpty()) return;
        var middle = view.note(g, side, SOFT);
        g.fakeItem(icon, (int) Math.round(middle.x) - 8, (int) Math.round(middle.y) - 8);
    }

    /** The machine as it stands in the world, with the icons of its neighbors around it. Each side in sight shows what it does. */
    private void drawPorts(GuiGraphicsExtractor g, int mx, int my) {
        // Blank paper over the inventory. The grid repeats every nine pixels, so the lines meet.
        sprite(g, 4, 94, 4, 4, imageWidth - 8, 82);
        for (var side : Direction.values()) note(g, side);
        view.draw(g, state());
        var under = holding && dragged >= 3 ? null : view.pick(mx, my);
        if (under != null) view.outline(g, under, mode(under) == null ? SOFT : WARM);
        for (var side : Direction.values()) {
            var mode = mode(side);
            if (mode == null || !view.shows(side)) continue;
            var middle = view.middle(side);
            int x = (int) Math.round(middle.x) - 7, y = (int) Math.round(middle.y) - 7, color = color(mode);
            g.fill(x, y, x + 15, y + 15, 0xff183f67);
            g.outline(x, y, 15, 15, color);
            int icon = switch (mode) { case PULL -> 184; case PUSH -> 194; case AUTO -> 204; case NONE -> 214; };
            sprite(g, x + 3 - leftPos, y + 3 - topPos, icon, 42, 9, 9, color);
        }
        int line = VIEW_TOP + VIEW_HEIGHT + 2;
        if (under == null) {
            label(g, tr("panel.turn"), 9, line, imageWidth - 18, SOFT);
            label(g, tr("panel.click"), 9, line + LINE, imageWidth - 18, SOFT);
            return;
        }
        var mode = mode(under);
        label(g, sideName(under), 9, line, 92, PENCIL);
        labelRight(g, name(mode), imageWidth - 9, line, 66, mode == null ? SOFT : color(mode));
        label(g, neighbor(under), 9, line + LINE, imageWidth - 18, SOFT);
    }

    /** Where a side is on the screen, or null when it is turned away. */
    public final Vector2d sideOnScreen(Direction side) { return page == Page.PORTS && view.shows(side) ? view.middle(side) : null; }
}
