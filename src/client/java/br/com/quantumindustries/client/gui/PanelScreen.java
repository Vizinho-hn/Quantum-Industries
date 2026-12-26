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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Hand drawn panel of a machine: the sheet comes from tools/draw-panels.py and only the live values are written over it.
 * Connections and numbers stay on side tabs. The open tab closes with a second click.
 */
public abstract class PanelScreen<M extends PortConfigurationMenu> extends AbstractContainerScreen<M> {
    public enum Page { MAIN, PORTS, DETAILS }

    protected static final int PENCIL = 0xfff3f8fc, SOFT = 0xffb3c8dc, WARM = 0xfff6b553, ALERT = 0xffff9a8c;
    private static final int TOP = 22, CELL = 19, COLUMN = 91, LINE = 11;
    private static final String[] SIDES = { "front", "back", "left", "right", "top", "bottom" };
    /** Column and row of each side on the unfolded machine. */
    private static final int[][] NET = { { 1, 1 }, { 3, 1 }, { 0, 1 }, { 2, 1 }, { 1, 0 }, { 1, 2 } };

    private final Identifier sheet;
    private final Block machine;
    private Page page = Page.MAIN;
    private Medium medium = Medium.ENERGY;
    private boolean sync;
    private int tabs, mouseX, mouseY;
    private Runnable recipes;

    protected PanelScreen(M menu, Inventory inventory, Component title, Block machine, int width, int height) {
        super(menu, inventory, title, width, height);
        this.machine = machine;
        sheet = Identifier.fromNamespaceAndPath("quantumindustries",
                "textures/gui/panel/" + BuiltInRegistries.BLOCK.getKey(machine).getPath() + ".png");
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
        key("energy", COLUMN, TOP, 40, 0, 42, 206, 206, () -> medium == Medium.ENERGY, () -> medium = Medium.ENERGY);
        key("items", COLUMN + 40, TOP, 40, 0, 42, 206, 206, () -> medium == Medium.ITEMS, () -> medium = Medium.ITEMS);
        key("panel.sync", COLUMN, TOP + 17, 80, 84, 84, 206, 222, () -> sync, () -> sync = !sync);
        for (int i = 0; i < SIDES.length; i++) {
            int side = i;
            widget(SIDES[i], cellX(i), cellY(i), 18, 18, () -> turn(side), (g, button) -> drawFace(g, button, side));
        }
    }

    /** Opens a page, or goes back to the machine when it is already open. */
    private void open(Page next) {
        page = page == next ? Page.MAIN : next;
        boolean hidden = page != Page.MAIN;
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
            case PORTS -> drawPorts(g);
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
        return super.mouseClicked(event, twice);
    }

    protected static Component tr(String key, Object... arguments) { return Component.translatable("gui.quantumindustries.qui." + key, arguments); }

    protected final String decimal(double number) {
        return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')), "%.1f", number);
    }

    protected final void sprite(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) { sprite(g, x, y, u, v, w, h, -1); }

    private void sprite(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h, int tint) {
        if (w > 0 && h > 0) g.blit(RenderPipelines.GUI_TEXTURED, sheet, leftPos + x, topPos + y, u, v, w, h, 256, 256, tint);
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
            int length = Math.min(w - 6, font.width(name));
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

    private static int cellX(int side) { return 9 + NET[side][0] * CELL; }
    private static int cellY(int side) { return TOP + NET[side][1] * CELL; }

    private Direction direction(int side) {
        var front = minecraft.level.getBlockState(menu.position).getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        return switch (side) {
            case 0 -> front;
            case 1 -> front.getOpposite();
            case 2 -> front.getClockWise();
            case 3 -> front.getCounterClockWise();
            case 4 -> Direction.UP;
            default -> Direction.DOWN;
        };
    }

    private void turn(int side) {
        var entity = minecraft.level.getBlockEntity(menu.position);
        var face = direction(side);
        if (entity instanceof MachineFaces.Owner && MachineFaces.physical(entity, medium, face) != ConnectionMode.NONE)
            press(MachineFaces.button(medium, face, MachineFaces.next(entity, medium, face), sync));
    }

    private Component mode(int side) {
        var entity = minecraft.level.getBlockEntity(menu.position);
        var face = direction(side);
        if (entity == null || MachineFaces.physical(entity, medium, face) == ConnectionMode.NONE) return tr("fixed");
        var mode = MachineFaces.effective(entity, medium, face);
        return switch (mode) {
            case PULL -> tr("input");
            case PUSH -> tr("output");
            default -> mode.label();
        };
    }

    private void drawFace(GuiGraphicsExtractor g, Button button, int side) {
        int x = cellX(side), y = cellY(side);
        sprite(g, x, y, button.isHoveredOrFocused() ? 204 : 184, 54, 18, 18);
        var entity = minecraft.level.getBlockEntity(menu.position);
        var face = direction(side);
        if (entity != null && MachineFaces.physical(entity, medium, face) != ConnectionMode.NONE) {
            var mode = MachineFaces.effective(entity, medium, face);
            int icon = switch (mode) { case PULL -> 184; case PUSH -> 194; case AUTO -> 204; case NONE -> 214; };
            sprite(g, x + 4, y + 4, icon, 42, 9, 9, mode == ConnectionMode.NONE ? 0xff8fb0cf : -1);
        }
        if (button.isHovered()) faceTooltip(g, side);
    }

    private void faceTooltip(GuiGraphicsExtractor g, int side) {
        var face = direction(side);
        var lines = new ArrayList<Component>();
        var name = tr(SIDES[side]).copy();
        if (face.getAxis().isHorizontal()) name.append(" · ").append(Component.translatable("gui.quantumindustries.connection.face." + face.getName()));
        lines.add(name);
        lines.add(mode(side));
        BlockPos beside = menu.position.relative(face);
        var neighbor = minecraft.level.hasChunkAt(beside) ? minecraft.level.getBlockState(beside) : null;
        var next = neighbor == null || neighbor.isAir() ? tr("visor.nothing") : neighbor.getBlock().getName();
        var entity = neighbor == null ? null : minecraft.level.getBlockEntity(beside);
        if (MachineFaces.compatible(entity, medium) && entity instanceof ConfigurableConduit conduit)
            next = next.copy().append(" · ").append(conduit.connectionMode(face.getOpposite()).label());
        lines.add(next.copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip(g, lines.toArray(Component[]::new));
    }

    /** The machine unfolded: the front in the middle, what each side does and the side under the mouse in words. */
    private void drawPorts(GuiGraphicsExtractor g) {
        int side = 0;
        for (int i = 0; i < SIDES.length; i++) if (over(cellX(i), cellY(i), 18, 18, mouseX, mouseY)) side = i;
        label(g, tr(SIDES[side]), COLUMN, TOP + 36, 80, SOFT);
        label(g, mode(side), COLUMN, TOP + 47, 80, PENCIL);
        label(g, playerInventoryTitle, 9, 83, 80, PENCIL);
    }
}
