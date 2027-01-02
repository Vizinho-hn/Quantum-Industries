package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.menu.PortConfigurationMenu;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Small window with the machine at work behind glass, one reading below it and the rest on side tabs. */
public abstract class VisorScreen<M extends PortConfigurationMenu> extends AbstractContainerScreen<M> {
    static final int W = 184, VIEW_X = 11, VIEW_Y = 22, VIEW_W = 162, VIEW_H = 96, TAB = 22;
    static final int INK = 0xffd9e1ea, DIM = 0xff9aa7b8, AMBER = 0xfff0c069, GREEN = 0xff86cf86, RED = 0xfff08a78, BLUE = 0xff6bb9d8, GREY = 0xff6d7889;
    static final int OUTLINE = 0xff12151b, GLASS = 0xff0b1017;
    static final int FRAME = 94, FRAMES = 24, COLUMNS = 6;

    enum Icon {
        VIEW("...####...", ".##....##.", ".#......#.", "#..##....#", "#..###...#", "#..####..#", "#..###...#", ".#.##...#.", ".##....##.", "...####..."),
        GATE("....##....", "....##....", "..######..", "..#....#..", "..#.##.#..", "..#.##.#..", "..######..", ".########.", "..........", ".#.##.##.."),
        PORTS("....##....", "....##....", "...####...", ".#..##..#.", "##########", "##########", ".#..##..#.", "...####...", "....##....", "....##...."),
        PLAN("##########", "#...#....#", "#...#....#", "#...#....#", "#...######", "#........#", "#####....#", "#...#....#", "#...#....#", "##########"),
        LIST("..........", "##.#######", "##.#######", "..........", "##.#######", "##.#######", "..........", "##.#######", "##.#######", ".........."),
        ALL("###..###..", "###..###..", "###..###..", "..........", "..........", "###..###..", "###..###..", "###..###..", "..........", ".........."),
        MODEL("....##....", "..##..##..", "##......##", "#.##..##.#", "#...##...#", "#...##...#", "#...##...#", "##..##..##", "..######..", "....##...."),
        BOX("..........", ".########.", ".#......#.", ".########.", ".#......#.", ".#..##..#.", ".#..##..#.", ".#......#.", ".########.", ".........."),
        CRAFT("..####....", ".######...", ".######...", "..####....", "...##.....", "...###....", "....###...", ".....###..", "......###.", ".......##."),
        ATOM("....##....", "..######..", ".#..##..#.", ".#......#.", "##.#..#.##", "##..##..##", ".#..##..#.", ".#......#.", "..######..", "....##...."),
        COUNT("..........", "########..", "########..", "..........", "######....", "######....", "..........", "####......", "####......", ".........."),
        NAME("...##.....", "..#..#....", ".#....#...", ".######...", ".#....#...", ".#....#...", "..........", ".########.", "..........", ".....####."),
        QUEUE("##........", "##.#######", "..........", "...##.....", "...##.####", "..........", "......##..", "......##.#", "..........", ".........."),
        NET("...####...", "...#..#...", "...####...", "....##....", ".########.", ".#..##..#.", "###.##.###", "#.#.##.#.#", "###.##.###", ".........."),
        CHIP("..#.##.#..", ".########.", "##......##", ".#.####.#.", "##.#..#.##", "##.#..#.##", ".#.####.#.", "##......##", ".########.", "..#.##.#.."),
        PLAY("..........", "..##......", "..####....", "..######..", "..########", "..########", "..######..", "..####....", "..##......", ".........."),
        PAUSE("..........", ".###..###.", ".###..###.", ".###..###.", ".###..###.", ".###..###.", ".###..###.", ".###..###.", ".###..###.", ".........."),
        FAST("..........", "#....#....", "##...##...", "###..###..", "####.####.", "####.####.", "###..###..", "##...##...", "#....#....", ".........."),
        OUT("....##....", "...####...", "..######..", "....##....", "....##....", "....##....", "##......##", "##......##", "##########", "##########"),
        BOOK(".########.", ".#......#.", ".#.####.#.", ".#......#.", ".#.####.#.", ".#......#.", ".#.##...#.", ".#......#.", ".########.", ".#######..");

        private final String[] rows;
        Icon(String... rows) { this.rows = rows; }

        void draw(GuiGraphicsExtractor g, int x, int y, int color) {
            for (int j = 0; j < rows.length; j++) for (int i = 0; i < 10; ) {
                int end = i;
                while (end < 10 && rows[j].charAt(end) == '#') end++;
                if (end > i) g.fill(x + i, y + j, x + end, y + j + 1, color);
                i = end + 1;
            }
        }
    }

    private final Stage stage;
    private int tabs;
    private double phase, speed;
    private long drawn;

    VisorScreen(M menu, Inventory inventory, Component title, int height, Block machine) {
        super(menu, inventory, title, W, height);
        stage = Stage.of(machine);
        titleLabelY = inventoryLabelY = -10000;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Stage.enter(stage);
        super.extractRenderState(g, mx, my, partial);
    }

    @Override protected void init() {
        tabs = 0;
        super.init();
    }

    /** Space beside the window that the item list must leave free. */
    public List<Rect2i> tabArea() {
        return List.of(new Rect2i(leftPos + W, topPos + VIEW_Y, TAB, tabs * (TAB + 2)));
    }

    /** A click on a side tab must not throw the stack held by the mouse. */
    @Override protected boolean hasClickedOutside(double x, double y, int left, int top) {
        return super.hasClickedOutside(x, y, left, top) && tabArea().stream().noneMatch(area -> area.contains((int) x, (int) y));
    }

    static Component tr(String key, Object... arguments) { return Component.translatable("gui.quantumindustries.qui." + key, arguments); }

    void press(int button) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    void codexTab() { sideTab(Icon.BOOK, "codex", () -> false, () -> press(PortConfigurationMenu.OPEN_CODEX)); }

    void sideTab(Icon icon, String key, BooleanSupplier selected, Runnable click) {
        int y = VIEW_Y + tabs++ * (TAB + 2);
        widget(key, W - 1, y, TAB, TAB, click, (g, button) -> {
            boolean on = selected.getAsBoolean();
            box(g, button.getX(), button.getY(), TAB, TAB, on ? stage.body : stage.key, stage.light, stage.dark);
            if (on) g.fill(button.getX() - 1, button.getY() + 1, button.getX() + 2, button.getY() + TAB - 1, stage.body);
            icon.draw(g, button.getX() + 6, button.getY() + 6, on ? AMBER : button.isHoveredOrFocused() ? INK : 0xff8a96a8);
        });
    }

    Button option(String key, String symbol, int x, int y, int w, int h, BooleanSupplier selected, Runnable click) {
        var label = symbol == null ? tr(key) : Component.literal(symbol);
        return variable(key, () -> label, x, y, w, h, selected, click);
    }

    /** Key of the panel. The selected one is lit. */
    Button variable(String key, Supplier<Component> label, int x, int y, int w, int h, BooleanSupplier selected, Runnable click) {
        return widget(key, x, y, w, h, click, (g, button) -> {
            boolean on = selected.getAsBoolean();
            int left = button.getX(), top = button.getY();
            box(g, left, top, w, h, on ? stage.on : button.active && button.isHoveredOrFocused() ? stage.hover : stage.key, on ? stage.onLight : stage.light, on ? stage.onDark : stage.dark);
            fitted(g, label.get(), left + w / 2, top + (h - 8) / 2, w - 6, !button.active ? GREY : on ? 0xfffff3e6 : INK);
        });
    }

    private interface Face { void draw(GuiGraphicsExtractor g, Button button); }

    private Button widget(String key, int x, int y, int w, int h, Runnable click, Face face) {
        var button = new Button(Button.builder(tr(key), b -> click.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) { face.draw(g, this); }
        };
        button.setTooltip(Tooltip.create(tr(key)));
        return addRenderableWidget(button);
    }

    static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int body, int light, int dark) {
        g.fill(x + 1, y, x + w - 1, y + h, OUTLINE);
        g.fill(x, y + 1, x + w, y + h - 1, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, light);
        g.fill(x + 2, y + 2, x + w - 1, y + h - 1, dark);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, body);
    }

    private static void well(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + h, Stage.current().rim);
        g.fill(x, y, x + w - 1, y + h - 1, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
    }

    /** Window, name, state lamp, glass and slots. */
    void window(GuiGraphicsExtractor g, int lamp) {
        stage.window(g, leftPos, topPos, W, imageHeight);
        g.text(font, title, leftPos + VIEW_X, topPos + 8, INK, false);
        int x = leftPos + VIEW_X + VIEW_W - 5, y = topPos + 9;
        g.fill(x, y, x + 5, y + 5, lamp);
        g.fill(x, y + 4, x + 5, y + 5, 0x50000000);
        g.fill(x + 4, y, x + 5, y + 4, 0x50000000);
        well(g, leftPos + VIEW_X, topPos + VIEW_Y, VIEW_W, VIEW_H, GLASS);
        for (var slot : menu.slots) if (slot.isActive()) {
            int left = leftPos + slot.x - 1, top = topPos + slot.y - 1;
            g.fill(left, top, left + 18, top + 18, stage.slotLight);
            g.fill(left, top, left + 17, top + 17, stage.slotDark);
            g.fill(left + 1, top + 1, left + 17, top + 17, stage.slot);
        }
    }

    /** Frames per second. The machine gains and loses speed gradually, and a negative rate runs it backwards. */
    void machine(GuiGraphicsExtractor g, String name, double rate) {
        long now = Util.getMillis();
        double seconds = drawn == 0 ? 0 : Math.min(.25, (now - drawn) / 1000d);
        drawn = now;
        speed += (rate - speed) * Math.min(1, 2.5 * seconds);
        phase += speed * seconds;
        frame(g, name, (int) Math.floor(phase), leftPos + VIEW_X + (VIEW_W - FRAME) / 2, topPos + VIEW_Y + 1);
    }

    static void frame(GuiGraphicsExtractor g, String name, int step, int x, int y) {
        int frame = Math.floorMod(step, FRAMES);
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("quantumindustries", "textures/gui/visor/" + name + ".png"), x, y, frame % COLUMNS * FRAME, frame / COLUMNS * FRAME,
                FRAME, FRAME, COLUMNS * FRAME, FRAMES / COLUMNS * FRAME);
    }

    /** The same machine with its lights out. */
    void resting(GuiGraphicsExtractor g, String name) {
        speed = 0;
        drawn = 0;
        still(g, name, leftPos + VIEW_X + (VIEW_W - FRAME) / 2, topPos + VIEW_Y + 1);
    }

    static void still(GuiGraphicsExtractor g, String name, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath("quantumindustries", "textures/gui/visor/" + name + "_off.png"), x, y, 0, 0, FRAME, FRAME, FRAME, FRAME);
    }

    void progress(GuiGraphicsExtractor g, int y, double fill, int color) {
        g.fill(leftPos + VIEW_X, topPos + y, leftPos + VIEW_X + VIEW_W, topPos + y + 2, 0xff1a2029);
        g.fill(leftPos + VIEW_X, topPos + y, leftPos + VIEW_X + (int) Math.round(VIEW_W * Math.clamp(fill, 0d, 1d)), topPos + y + 2, color);
    }

    void gauge(GuiGraphicsExtractor g, boolean right, double fill, int color) {
        int x = leftPos + VIEW_X + (right ? VIEW_W - 11 : 6), y = topPos + VIEW_Y + 7, h = VIEW_H - 14;
        int filled = fill <= 0 ? 0 : (int) Math.clamp(Math.round(fill * h), 1, h);
        g.fill(x, y, x + 5, y + h, 0xff1a2029);
        if (filled == 0) return;
        g.fill(x, y + h - filled, x + 5, y + h, color);
        g.fill(x, y + h - filled, x + 1, y + h, 0x30ffffff);
        g.fill(x + 4, y + h - filled, x + 5, y + h, 0x38000000);
        g.fill(x, y + h - filled, x + 5, y + h - filled + 1, 0x90ffffff);
    }

    boolean onGauge(boolean right, int mx, int my) {
        return over(right ? VIEW_X + VIEW_W - 18 : VIEW_X, VIEW_Y, 18, VIEW_H, mx, my);
    }

    boolean over(int x, int y, int w, int h, int mx, int my) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h;
    }

    void reading(GuiGraphicsExtractor g, Component value, int color) {
        fitted(g, value, leftPos + W / 2, topPos + 124, VIEW_W, color);
    }

    boolean onReading(int mx, int my) { return over(VIEW_X, 120, VIEW_W, 15, mx, my); }

    void fitted(GuiGraphicsExtractor g, Component label, int center, int y, int width, int color) {
        int length = font.width(label);
        if (length <= width) g.text(font, label, center - length / 2, y, color, false);
        else CodexTheme.drawScaledText(g, font, label.getString(), center - width / 2, y + 1, width / (float) length, color);
    }

    /** Name on the left and value on the right, inside the glass. */
    void line(GuiGraphicsExtractor g, int y, Component name, Component value, int color) {
        g.text(font, name, leftPos + VIEW_X + 7, topPos + VIEW_Y + y, DIM, false);
        g.text(font, value, leftPos + VIEW_X + VIEW_W - 7 - font.width(value), topPos + VIEW_Y + y, color, false);
    }

    void tooltip(GuiGraphicsExtractor g, int mx, int my, Component... lines) {
        g.setComponentTooltipForNextFrame(font, List.of(lines), mx, my);
    }

    abstract String port(Direction face, Direction front);

    /** The six faces with what each one connects. The block beside it shows on hover. */
    void ports(GuiGraphicsExtractor g, int mx, int my) {
        var front = minecraft.level.getBlockState(menu.position).getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        var sides = new Direction[] { front, front.getOpposite(), front.getClockWise(), front.getCounterClockWise(), Direction.UP, Direction.DOWN };
        String[] names = { "front", "back", "left", "right", "top", "bottom" };
        for (int i = 0; i < sides.length; i++) {
            var port = port(sides[i], front);
            line(g, 6 + i * 15, tr(names[i]), port.equals("fixed") ? Component.literal("—") : tr(port), port.equals("fixed") ? GREY : INK);
            if (!over(VIEW_X, VIEW_Y + 2 + i * 15, VIEW_W, 15, mx, my)) continue;
            var pos = menu.position.relative(sides[i]);
            var neighbor = minecraft.level.hasChunkAt(pos) ? minecraft.level.getBlockState(pos) : null;
            tooltip(g, mx, my, Component.translatable("gui.quantumindustries.connection.face." + sides[i].getName()),
                    neighbor == null || neighbor.isAir() ? tr("visor.nothing") : neighbor.getBlock().getName());
        }
    }

    void finish(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractContents(g, mx, my, partial);
        extractTooltip(g, mx, my);
    }
}
