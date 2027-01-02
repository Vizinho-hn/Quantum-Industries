package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.OrbitalGrid;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.CatalogReport;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.InsightReport;
import br.com.quantumindustries.orders.MachineBoosts;
import br.com.quantumindustries.orders.MachineReceiver;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.QuantumComputer.Mode;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.orders.TerminalLink.Action;
import br.com.quantumindustries.production.Station;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.menu.ComputerMenu.*;

/** Storage terminal, live cascades, connected devices and measured advice. Every action is a request to the server. */
public final class ComputerScreen extends TerminalScreen<ComputerMenu> {
    private static final int STOCK = 0, JOBS = 1, NETWORK = 2, ASSIST = 3, COMPUTER = 4, PAGES = 5;
    private static final int COLS = 9, CELL = 18, GRID_X = 71;
    /** Storage and computer share a narrow window. The storage grid grows upwards with the height of the canvas. */
    private static final int SMALL_X = 63, SMALL_W = 192, SMALL_END = 258, SHELF_END = 113, MIN_ROWS = 3, MAX_ROWS = 9,
            TOP = 22, TAB = 22, TAB_W = 26, KEYS = 20, CARTRIDGES = 27, BAR_X = 237, BAR_W = 9,
            VIEW_X = 109, VIEW_Y = 52, VIEW_W = 100, VIEW_H = 175;
    /** Colors of the drawing board. They replace those of the other instruments on this screen. */
    private static final int WHITE = 0xffeef3ff, DIM = 0xff9fb0cc, FAINT = 0xff6b7a99, CYAN = 0xff4dd4f5, GREEN = 0xff69db7c,
            GOLD = 0xffffa94d, VIOLET = 0xffc4a7ff, TEAL = 0xff173f50, CHOSEN = TEAL, NIGHT = 0xff0b101c, FRAME = NIGHT,
            LINE = 0xff33405f, KEY = 0xff1c2338, HOVER = 0xff2a3553, SLOT = 0xff232c45, CANVAS = 0xff10151f, BODY = 0xff161d2f, DARK = 0xff0d1322;
    private static final net.minecraft.resources.Identifier TABS =
            net.minecraft.resources.Identifier.fromNamespaceAndPath("quantumindustries", "textures/gui/terminal/tabs.png");
    private static final int DEVICES = 7;
    /** Crafting page: orders on a strip, the tree in the middle and the chosen step at the bottom. */
    private static final int TREE_X = 1, TREE_W = W - 2, TREE_Y = TOP + 4, QUEUE_X = 158, QUEUE_Y = 3, QUEUE_SHOWN = 10,
            FOOT_W = 190, FOOT_H = 37, FOOT_X = W - 6 - FOOT_W;
    private static final int ALL = 0, STORED = 1, CRAFTABLE = 2, ATOMIC = 3;
    private final Map<Item, Long> local = new HashMap<>();
    private final List<Item> matches = new ArrayList<>();
    /** The computer itself comes first and null stands for the ME link. */
    private final List<FactoryReport.Node> machines = new ArrayList<>();
    private static final Comparator<TerminalNames.Name> ALPHA = Comparator.comparing(TerminalNames.Name::text);
    private static final Comparator<TerminalNames.Name> GROUPED =
            Comparator.comparing(TerminalNames.Name::own).reversed().thenComparing(ALPHA);
    private final List<TerminalNames.Name> catalogNames = new ArrayList<>();
    private CatalogReport orderedCatalog;
    private net.minecraft.locale.Language sortedLanguage;
    private boolean grouped;
    private final String[] filters = {"", "", ""};
    private final List<Button> controls = new ArrayList<>();
    private final List<BooleanSupplier> enabled = new ArrayList<>();
    private Button up, cancel, run, pause;
    private EditBox query;
    private Button split;
    private String gained;
    private TerminalLink lastLink;
    private FactoryReport lastReport;
    private List<MachineBoosts.Entry> lastUpgrades = List.of();
    private MachineBoosts.Entry upgrade;
    private CatalogReport lastCatalog;
    private int page, offset, view, chart;
    private boolean dirty = true, byCount = true;
    /** Item in the crafting dialog and the size of that order. */
    private Item crafting;
    private CascadeReport.Option chosenRoute;
    private int routeOffset;
    private int routeLot;
    private int lot = 1;
    /** Selected order, zero to follow the running one, and the selected step of its cascade. */
    private int follow, jobOffset;
    private Button repeat;
    private CascadeReport.Kind stageKind;
    private Item stageOutput;
    private FactoryReport.Node current;
    /** Pinned rows of the network page: the ME grid and the Refined Storage network. */
    private boolean mesh, refined;
    private static final FactoryReport.Node RS = new FactoryReport.Node(BlockPos.ZERO, Items.AIR, Component.empty(),
            0, 0, 0, 0, 0, 0, 0, 0, false);
    private static final int BLUE = 0xff7aa2ff;
    private BlockPos target;
    private String watching = "";

    public ComputerScreen(ComputerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new ItemStack(ModItems.QUANTUM_COMPUTER.get()));
    }
    private boolean storage() { return page == STOCK && crafting == null; }
    private boolean small() { return storage() || page == COMPUTER; }
    private int rows() { return Math.clamp((height - 4 - areaEnd(0)) / CELL, MIN_ROWS, MAX_ROWS); }
    /** Height of the storage page with this many rows, tabs included. */
    private static int areaEnd(int rows) { return SMALL_END - SHELF_END + 24 + TOP + rows * CELL; }
    /** First line of the storage grid, in panel coordinates. */
    public int gridTop() { return SHELF_END - rows() * CELL; }
    private int windowX() { return small() ? SMALL_X : 0; }
    private int windowRight() { return small() ? SMALL_X + SMALL_W : W; }
    private int windowTop() { return storage() ? gridTop() - 24 : page == COMPUTER ? 30 : TOP; }
    private int windowEnd() { return page == JOBS ? Math.clamp(height - 4, 236, 330) : small() ? SMALL_END : crafting != null ? TOP + 166 : H; }
    @Override int areaX() { return small() ? windowX() - KEYS - 2 : 0; }
    @Override int areaY() { return windowTop() - TOP; }
    @Override int areaWidth() { return page == JOBS ? W : small() ? KEYS + 2 + SMALL_W + CARTRIDGES : W + TAB; }
    @Override int areaHeight() { return windowEnd() - areaY(); }
    @Override int toolX() { return page == JOBS ? 6 : small() ? windowX() - KEYS - 2 : W + 2; }
    @Override int bookY() { return page == JOBS ? TREE_Y + 72 : small() ? windowTop() + (storage() ? 64 : 24) : TOP + 119; }
    @Override int recipesY() { return small() || page == JOBS ? bookY() + 21 : TOP + 139; }
    /** Keys, tabs and cartridges sit outside the window. A miss there must not throw the held stack. */
    @Override protected boolean hasClickedOutside(double x, double y, int left, int top) {
        return x < left + areaX() || x >= left + areaX() + areaWidth() || y < top + areaY() || y >= top + windowEnd();
    }

    private void action(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }
    private void send(Action action, Item item, int amount, BlockPos pos) {
        ClientPacketDistributor.sendToServer(new TerminalLink.Request(menu.containerId, action, item, amount, pos));
    }
    private void send(Action action, Item item, int amount) { send(action, item, amount, menu.position); }
    private void show(int which) {
        if (which == page && crafting == null || !menu.getCarried().isEmpty()) return;
        if (which != page) offset = 0;
        page = which;
        crafting = null;
        dirty = true;
        setFocused(null);
        hideMachineSlots(page != STOCK);
        refresh();
        rebuildWidgets();
    }
    private void craft(Item item, int amount) {
        if (page != STOCK) offset = 0;
        page = STOCK;
        crafting = item;
        chosenRoute = null;
        routeOffset = 0;
        lot = Math.clamp(amount, 1, menu.maxOrder());
        dirty = true;
        setFocused(null);
        hideMachineSlots(true);
        rebuildWidgets();
    }
    /** Tells the server which live report this page needs, only when the choice changes. */
    private void watch() {
        String wanted = crafting != null ? BuiltInRegistries.ITEM.getKey(crafting) + " " + lot
                : Integer.toString(page == JOBS ? follow : page == STOCK || page == COMPUTER ? 0 : page == ASSIST ? VIEW_INSIGHT : VIEW_NETWORK);
        if (wanted.equals(watching)) return;
        watching = wanted;
        if (crafting != null) send(Action.PREVIEW, crafting, lot);
        else send(Action.WATCH, Items.AIR, Integer.parseInt(wanted));
    }
    private static Component msg(String key, Object... args) { return tr("terminal." + key, args); }
    private static Component raw(Object value) { return Component.literal(String.valueOf(value)); }
    /** Dark display with a pool of light under the subject. */
    private void stage(GuiGraphicsExtractor g, int x, int y, int w, int h, int tint) {
        Smooth.frame(g, leftPos + x, topPos + y, w, h, 7, .6f, LINE, KEY, CANVAS);
        for (int i = 1; i < 4; i++) Smooth.round(g, leftPos + x + w/2f - 9*i, topPos + y + h - 9 - 2*i, 18*i, 4*i, 2*i, Smooth.fade(tint, .12f));
    }
    /** Color mark inside the left edge of a row. */
    private void accent(GuiGraphicsExtractor g, int x, int y, int h, int tint) {
        Smooth.round(g, leftPos + x + 2, topPos + y + 5, 1.6f, h - 10, .8f, tint);
    }
    private void lamp(GuiGraphicsExtractor g, int x, int y, int tint, boolean busy) {
        Smooth.disc(g, leftPos + x + 3, topPos + y + 3, 4, Smooth.fade(tint, .25f));
        Smooth.disc(g, leftPos + x + 3, topPos + y + 3, 2.2f, busy && clock() % 1000 > 500 ? WHITE : tint);
    }
    @Override void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int edge, int fill) {
        Smooth.frame(g, leftPos + x, topPos + y, w, h, Math.min(5, h / 3f), edge, fill);
    }
    @Override void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Smooth.frame(g, leftPos + x, topPos + y, w, h, 7, LINE, CANVAS);
    }
    @Override void segments(GuiGraphicsExtractor g, int x, int y, int w, int h, long value, long max, int tint) {
        progress(g, leftPos + x, topPos + y + h/2f - 2, w, 4, max <= 0 ? 0 : (float) value / max, tint);
    }
    @Override void fitted(GuiGraphicsExtractor g, Component label, int x, int y, int width, float most, int color) {
        Smooth.text(g, label.getString(), leftPos + x, topPos + y, most, width, color, false);
    }
    @Override void mark(GuiGraphicsExtractor g, String text, int x, int y, int w, int h, int ink) {
        Smooth.text(g, text, x + (w - Smooth.width(g, text, 1)) / 2, y + (h - 8) / 2f, 1, ink);
    }
    @Override int face(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean chosen, boolean hover) {
        Smooth.frame(g, x, y, w, h, 5, chosen ? CYAN : LINE, chosen ? CHOSEN : hover ? HOVER : KEY);
        return active ? WHITE : FAINT;
    }
    private static long clock() { return System.nanoTime() / 1_000_000; }
    private String num(long n) {
        return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')), "%,d", n);
    }
    private boolean working() { return menu.inFlight() > 0 || menu.occupied(); }
    private int stateColor() {
        return switch (menu.state()) {
            case IDLE, COMPLETE, RUNNING -> GREEN;
            default -> GOLD;
        };
    }
    private void label(GuiGraphicsExtractor g, Component t, int x, int y, int w, int color) {
        fitted(g, t, x, y, w, 1, color);
    }
    private void right(GuiGraphicsExtractor g, Component t, int x, int y, int w, int ink) {
        label(g, t, x + Math.max(0, w - (int) Math.ceil(Smooth.width(g, t.getString(), 1))), y, w, ink);
    }
    private void sprite(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int size) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(leftPos + x, topPos + y).scale(size / 16f);
        g.item(stack, 0, 0);
        pose.popMatrix();
    }
    private void meter(GuiGraphicsExtractor g, int x, int y, int w, int value, int max, int tint) {
        progress(g, leftPos + x, topPos + y + 1, w, 3, max <= 0 ? 0 : (float) value / max, tint);
    }
    private void center(GuiGraphicsExtractor g, Component t, int x, int y, int w, int ink) {
        label(g, t, x + Math.max(0, Math.round((w - Smooth.width(g, t.getString(), 1)) / 2)), y, w, ink);
    }
    private Button control(Component name, int x, int y, int w, int h, Runnable click,
                           BooleanSupplier lit, BooleanSupplier usable) {
        return control(name, x, y, w, h, click, lit, usable, false);
    }
    private Button control(Component name, int x, int y, int w, int h, Runnable click,
                           BooleanSupplier lit, BooleanSupplier usable, boolean primary) {
        return control(name, null, x, y, w, h, click, lit, usable, primary);
    }
    private Button control(Component name, VisorScreen.Icon icon, int x, int y, int w, int h, Runnable click,
                           BooleanSupplier lit, BooleanSupplier usable, boolean primary) {
        return add(new Button(Button.builder(name, b -> click.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean on = lit.getAsBoolean(), hover = isHoveredOrFocused(), strong = active && primary;
                Smooth.frame(g, getX(), getY(), w, h, Math.min(5, h / 3f), strong || on ? CYAN : hover && active ? DIM : active ? LINE : KEY,
                        strong ? hover ? 0xff7be3fb : CYAN : on ? CHOSEN : hover && active ? HOVER : KEY);
                int ink = strong ? DARK : !active ? FAINT : on ? CYAN : WHITE;
                if (icon == null) center(g, getMessage(), x + 2, y + (h-8)/2, w - 4, ink);
                else if (!Smooth.icon(g, icon, getX() + (w-10)/2f, getY() + (h-10)/2f, ink)) icon.draw(g, getX()+(w-10)/2, getY()+(h-10)/2, ink);
            }
        }, usable);
    }
    private Button add(Button widget, BooleanSupplier usable) {
        controls.add(widget);
        enabled.add(usable);
        widget.active = usable.getAsBoolean();
        return addRenderableWidget(widget);
    }
    private static VisorScreen.Icon icon(int page) {
        return switch (page) {
            case STOCK -> VisorScreen.Icon.BOX;
            case JOBS -> VisorScreen.Icon.QUEUE;
            case NETWORK -> VisorScreen.Icon.NET;
            default -> VisorScreen.Icon.CHIP;
        };
    }
    /** Tabs in the first line of the window. */
    private void section(int n, Component name) {
        int x = windowX() + 4 + 29 * n;
        var tab = add(new Button(Button.builder(name, b -> show(n)).bounds(leftPos + x, topPos + windowTop() - TOP + 4, TAB_W, 19)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean on = page == n;
                if (on) Smooth.round(g, getX() - 2, getY() - 2, TAB_W + 4, 23, 8, Smooth.fade(CYAN, .18f));
                Smooth.frame(g, getX(), getY(), TAB_W, 19, 6, on ? .9f : .6f, on ? CYAN : LINE, on ? 0xff1f566c : isHoveredOrFocused() ? HOVER : KEY,
                        on ? CHOSEN : isHoveredOrFocused() ? HOVER : KEY);
                g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TABS, getX() + 5, getY() + 1, 16 * n, 0, 16, 16, 16 * PAGES, 16);
                int dot = notice(n);
                if (dot == 0) return;
                Smooth.disc(g, getX() + TAB_W - 2, getY() + 2, 3.4f, BODY);
                Smooth.disc(g, getX() + TAB_W - 2, getY() + 2, 2.4f, dot);
            }
        }, () -> true);
        tab.setTooltip(Tooltip.create(name));
    }
    /** Dot on a tab: orders in the queue, a machine that needs attention or advice worth reading. */
    private int notice(int n) {
        return switch (n) {
            case JOBS -> menu.queued() > 0 ? CYAN : 0;
            case NETWORK -> menu.report() != null && menu.report().nodes().stream().anyMatch(FactoryReport.Node::warning) ? GOLD
                    : online() ? VIOLET : refinedOnline() ? BLUE : 0;
            case ASSIST -> switch (menu.state()) {
                case IDLE, RUNNING, COMPLETE, CANCELLED, BUSY -> 0;
                default -> GOLD;
            };
            default -> 0;
        };
    }
    private boolean online() { return menu.link() != null && menu.link().state() == TerminalLink.State.ONLINE; }
    private boolean refinedOnline() { return menu.link() != null && menu.link().refined().state() == TerminalLink.State.ONLINE; }
    private EditBox field(int x, int y, int w, String hint) {
        var box = addRenderableWidget(new EditBox(Smooth.font(), leftPos + x + 15, topPos + y + 4, w - 18, 10, msg(hint)));
        box.setBordered(false);
        box.setMaxLength(64);
        box.setHint(msg(hint));
        return box;
    }
    private void searchFrame(GuiGraphicsExtractor g) {
        if (query == null) return;
        int x = query.getX() - leftPos - 15, y = query.getY() - topPos - 4, ink = query.isFocused() ? CYAN : LINE;
        plate(g, x, y, query.getWidth() + 18, 17, ink, NIGHT);
        float[] ring = new float[34];
        for (int i = 0; i < 17; i++) {
            ring[2*i] = leftPos + x + 7 + 2.6f * (float) Math.cos(i % 16 * Math.PI / 8);
            ring[2*i + 1] = topPos + y + 7.5f + 2.6f * (float) Math.sin(i % 16 * Math.PI / 8);
        }
        Smooth.line(g, ring, 1, ink == LINE ? DIM : ink);
        Smooth.line(g, new float[]{leftPos + x + 9, topPos + y + 9.5f, leftPos + x + 11.5f, topPos + y + 12}, 1.2f, ink == LINE ? DIM : ink);
    }
    private Button button(Component name, int x, int y, int w, Runnable click, BooleanSupplier usable) {
        return control(name, x, y, w, 17, click, () -> false, usable);
    }
    private Button toggle(String key, int x, int y, int w, int flag) {
        var widget = control(msg(key), x, y, w, 17, () -> action(INDUSTRIAL + flag),
                () -> (menu.policy() & flag) != 0, () -> menu.link() != null
                        && (menu.link().supports(flag) || (menu.policy() & flag) != 0));
        widget.setTooltip(Tooltip.create(msg(key + "_tip")));
        return widget;
    }

    @Override protected void init() {
        super.init();
        controls.clear();
        enabled.clear();
        grown = null;
        TerminalNames.prepare();
        dirty = true;
        var tabs = new Component[]{msg("stock"), msg("craft"), tr("cpu.network"), msg("ai"), msg("computer")};
        for (int i = 0; i < tabs.length; i++) section(i, tabs[i]);
        query = null;
        if (page == STOCK && crafting == null || page == NETWORK) {
            int width = page == STOCK ? 78 : 125, x = page == STOCK ? 169 : 12, y = page == STOCK ? gridTop() - 20 : 53;
            query = field(x, y, width, page == STOCK ? "find" : "search");
            query.setValue(filters[page]);
            query.setResponder(v -> { filters[page] = v; offset = 0; dirty = true; });
            if (page == NETWORK) button(raw("×"), x + width + 1, y, 16, () -> query.setValue(""), () -> true);
        }
        switch (page) {
            case STOCK -> {
                if (crafting != null) craftControls();
                else storageKeys();
            }
            case COMPUTER -> repeat = control(msg("make"), VIEW_X, VIEW_Y + VIEW_H + 4, VIEW_W, 20, () -> {
                var shown = shown();
                if (shown != null) craft(shown.item(), shown.total());
            }, () -> false, () -> shown() != null && menu.getCarried().isEmpty(), true);
            case JOBS -> jobsControls();
            case NETWORK -> networkControls();
            case ASSIST -> assistControls();
        }
    }

    // ---- Storage ----

    /** Order and filter stand outside the left edge. The small key clears the crafting grid. */
    private void storageKeys() {
        int x = toolX(), y = gridTop();
        var order = byCount ? msg("sort") : raw("A – Z");
        control(order, byCount ? VisorScreen.Icon.COUNT : VisorScreen.Icon.NAME, x, y, KEYS, 18, () -> {
            byCount = !byCount;
            offset = 0;
            rebuildWidgets();
        }, () -> false, () -> true, false).setTooltip(Tooltip.create(order));
        var icons = new VisorScreen.Icon[]{VisorScreen.Icon.ALL, VisorScreen.Icon.BOX, VisorScreen.Icon.CRAFT, VisorScreen.Icon.ATOM};
        control(msg("view." + view), icons[view], x, y + 20, KEYS, 18, () -> {
            view = (view + 1) % 4;
            offset = 0;
            rebuildWidgets();
        }, () -> view != ALL, () -> true, false).setTooltip(Tooltip.create(msg("view." + view).copy().append("\n").append(msg("view_tip").copy().withColor(DIM))));
        control(raw("×"), 146, 117, 13, 13, () -> action(CLEAR_GRID), () -> false, this::gridUsed)
                .setTooltip(Tooltip.create(msg("clear_grid")));
    }
    private boolean gridUsed() {
        for (int i = GRID; i < PLAYER; i++) if (menu.getSlot(i).hasItem()) return true;
        return false;
    }

    private boolean has(Item item, int flag) { return menu.catalog() != null && menu.catalog().has(item, flag); }
    private int reserve(Item item) { return menu.catalog() == null ? 0 : menu.catalog().reserves().getOrDefault(item, 0); }
    private long linked(Item item) { return menu.link() == null ? 0 : menu.link().available(item); }
    private long total(Item item) { return local.getOrDefault(item, 0L) + linked(item); }
    private String key(Item item) { return TerminalNames.of(item).text(); }

    /** The potentially large craftable list is already sorted. Sort live stock separately. */
    private void filterStock(String filter) {
        var stocked = new HashSet<>(local.keySet());
        if (lastLink != null) {
            stocked.addAll(lastLink.stock().keySet());
            stocked.addAll(lastLink.refined().stock().keySet());
        }
        if (lastCatalog != null) stocked.addAll(lastCatalog.reserves().keySet());
        for (var item : stocked)
            if (listed(item) && key(item).contains(filter)) matches.add(item);
        var alpha = Comparator.comparing(this::key);
        if (byCount) matches.sort(Comparator.comparingLong(this::total).reversed()
                .thenComparing(item -> !TerminalNames.of(item).own()).thenComparing(alpha));
        if (view != STORED && lastCatalog != null) {
            var language = net.minecraft.locale.Language.getInstance();
            if (orderedCatalog != lastCatalog || grouped != byCount || sortedLanguage != language) {
                catalogNames.clear();
                for (var item : lastCatalog.flags().keySet()) catalogNames.add(TerminalNames.of(item));
                catalogNames.sort(byCount ? GROUPED : ALPHA);
                orderedCatalog = lastCatalog;
                grouped = byCount;
                sortedLanguage = language;
            }
            int mask = view == CRAFTABLE ? CatalogReport.CRAFT : view == ATOMIC ? CatalogReport.ATOMS
                    : CatalogReport.CRAFT | CatalogReport.ATOMS;
            for (var name : catalogNames) {
                if (!name.text().contains(filter) || stocked.contains(name.item())) continue;
                if (lastCatalog.has(name.item(), mask)) matches.add(name.item());
            }
        }
        if (!byCount && !stocked.isEmpty()) matches.sort(alpha);
    }
    private boolean listed(Item item) {
        return switch (view) {
            case STORED -> total(item) > 0 || reserve(item) > 0;
            case CRAFTABLE -> has(item, CatalogReport.CRAFT);
            case ATOMIC -> has(item, CatalogReport.ATOMS);
            default -> total(item) > 0 || has(item, CatalogReport.CRAFT) || has(item, CatalogReport.ATOMS);
        };
    }
    private int maxOffset() {
        return switch (page) {
            case STOCK -> Math.max(0, (matches.size() + COLS - 1) / COLS - rows());
            case NETWORK -> Math.max(0, machines.size() - DEVICES);
            default -> 0;
        };
    }
    private void refresh() {
        if (!dirty && lastLink == menu.link() && lastUpgrades == menu.upgrades() && lastReport == menu.report() && lastCatalog == menu.catalog()) return;
        // A progress or FE update changes the header, not the ordering of thousands of catalog entries.
        boolean sameStock = !dirty && page == STOCK && lastCatalog == menu.catalog()
                && (lastLink == menu.link() || lastLink != null && menu.link() != null
                        && lastLink.stock().equals(menu.link().stock())
                        && lastLink.refined().stock().equals(menu.link().refined().stock()));
        var previous = sameStock ? Map.copyOf(local) : null;
        dirty = false;
        lastLink = menu.link();
        lastReport = menu.report();
        lastUpgrades = menu.upgrades();
        lastCatalog = menu.catalog();
        local.clear();
        if (lastReport != null) {
            var supplies = new java.util.HashSet<net.minecraft.core.BlockPos>();
            for (var link : lastReport.links()) if (link.kind() == FactoryReport.Kind.SUPPLY) supplies.add(link.pos());
            for (var entry : lastReport.stock()) {
                if (entry.variant()) continue;
                boolean shelf = entry.node() == 0 && (entry.role() == FactoryReport.Role.READY
                        || entry.role() == FactoryReport.Role.DELIVERY);
                boolean storage = entry.role() == FactoryReport.Role.STORED && entry.node() >= 0
                        && entry.node() < lastReport.nodes().size() && supplies.contains(lastReport.nodes().get(entry.node()).pos());
                if (shelf || storage) local.merge(entry.item(), (long) entry.amount(), Long::sum);
            }
        }
        if (page == STOCK) {
            if (crafting != null || sameStock && local.equals(previous)) return;
            matches.clear();
            String filter = FactoryIndex.normalize(filters[STOCK]);
            filterStock(filter);
            // A full registry id must lead its variants, even with a translated name or a smaller count.
            if (filter.contains(":")) {
                var id = net.minecraft.resources.Identifier.tryParse(filter);
                var exact = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
                if (exact != null && matches.remove(exact)) matches.addFirst(exact);
            }
        } else if (page == NETWORK) devices();
        offset = Math.min(maxOffset(), offset);
    }
    @Override protected void containerTick() {
        super.containerTick();
        refresh();
        watch();
        if (crafting != null && routeLot != lot) {
            routeLot = lot;
            chosenRoute = null;
            routeOffset = 0;
        }
        if (page == NETWORK && panelKind != kind()) rebuildWidgets();
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_F && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            if (crafting != null) show(STOCK);
            if (query != null) {
                setFocused(query);
                return true;
            }
        }
        if (query != null && getFocused() == query) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
                setFocused(null);
                return true;
            }
            // The slot under the mouse would answer to the same keys: drop, swap and hotbar.
            if (event.key() != GLFW.GLFW_KEY_TAB) {
                query.keyPressed(event);
                return true;
            }
        } else if (crafting != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
            show(STOCK);
            return true;
        }
        return super.keyPressed(event);
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (crafting != null && dy != 0) {
            lot = Math.clamp(lot + (int) Math.signum(dy) * (minecraft.hasShiftDown() ? 16 : 1), 1, menu.maxOrder());
            return true;
        }
        if (page == JOBS && dy != 0) {
            int px = (int) Math.floor(logicalX(x)) - leftPos, py = (int) Math.floor(logicalY(y)) - topPos;
            if (py < TREE_Y) jobOffset = Math.clamp(jobOffset - (int) Math.signum(dy), 0, Math.max(0, jobList().size() - QUEUE_SHOWN));
            else if (overTree(px, py)) zoom(px, py, dy > 0);
            return true;
        }
        if (page != ASSIST && page != COMPUTER && dy != 0 && maxOffset() > 0) {
            offset = Math.clamp(offset - (int) Math.signum(dy), 0, maxOffset());
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }
    /** Index of the item, order, stage or device under a point of the panel, or -1. */
    private int hit(int x, int y) {
        return switch (page) {
            case STOCK -> crafting != null || x < GRID_X || x >= GRID_X + COLS*CELL || y < gridTop() || y >= SHELF_END ? -1
                    : (offset + (y-gridTop())/CELL)*COLS + (x-GRID_X)/CELL;
            case NETWORK -> x >= 12 && x < 155 && y >= 75 && y < 75 + DEVICES*27 ? offset + (y-75)/27 : -1;
            default -> -1;
        };
    }
    private boolean swallow, sliding;
    /** Scroll bar of the storage grid. */
    private boolean slide(int x, int y, boolean holding) {
        if (!holding && (x < BAR_X || x >= BAR_X + BAR_W || y < gridTop() || y >= SHELF_END)) return false;
        int size = knob(), room = SHELF_END - gridTop() - 2 - size;
        sliding = true;
        offset = Math.clamp(Math.round((y - gridTop() - 1 - size / 2f) * maxOffset() / room), 0, maxOffset());
        return true;
    }
    private int knob() { return Math.max(12, (SHELF_END - gridTop() - 2) * rows() / (rows() + maxOffset())); }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (sliding && storage()) return slide(0, (int) Math.floor(logicalY(event.y())) - topPos, true);
        if (panning && page == JOBS) {
            panX += (float) (dx / fit());
            panY += (float) (dy / fit());
            travel += Math.abs(dx) + Math.abs(dy);
            if (travel >= 3) moved = true;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        // The press already moved items through the terminal. The container must not see its release.
        sliding = false;
        if (panning) {
            panning = false;
            if (travel < 3 && page == JOBS)
                pick((int) Math.floor(logicalX(event.x())) - leftPos, (int) Math.floor(logicalY(event.y())) - topPos);
        }
        if (swallow) {
            swallow = false;
            setDragging(false);
            return true;
        }
        return super.mouseReleased(event);
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        // Multiple characters in one frame (paste or IME) require one search before hit testing.
        if (dirty) refresh();
        int x = (int) Math.floor(logicalX(event.x())) - leftPos, y = (int) Math.floor(logicalY(event.y())) - topPos;
        int i = hit(x, y), button = event.button();
        if (crafting != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && chooseRoute(x, y)) {
            swallow = true;
            return true;
        }
        // The keys over the board answer before it.
        if (page == JOBS && getChildAt(logicalX(event.x()), logicalY(event.y())).isPresent()) return super.mouseClicked(event, twice);
        boolean handled = switch (page) {
            case STOCK -> crafting == null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && slide(x, y, false)
                    || stockClick(i, button, event.hasShiftDown());
            case COMPUTER -> button == GLFW.GLFW_MOUSE_BUTTON_LEFT && x >= VIEW_X && x < VIEW_X + VIEW_W && y >= VIEW_Y && y < VIEW_Y + VIEW_H && openJobs();
            case JOBS -> jobsClick(x, y, button);
            case NETWORK -> networkClick(i, x, y, button);
            default -> false;
        };
        if (!handled) return super.mouseClicked(event, twice);
        setFocused(null);
        swallow = true;
        return true;
    }
    private boolean openJobs() {
        show(JOBS);
        return true;
    }
    private boolean stockClick(int i, int button, boolean shift) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && i < 0) {
            // The wheel also works on anything already in a slot.
            if (hoveredSlot == null || !hoveredSlot.hasItem() || !menu.getCarried().isEmpty()) return false;
            var item = hoveredSlot.getItem().getItem();
            if (!has(item, CatalogReport.CRAFT | CatalogReport.ATOMS | CatalogReport.SEPARABLE)) return false;
            craft(item, 1);
            return true;
        }
        if (i < 0 || button > GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return false;
        var held = menu.getCarried();
        if (!held.isEmpty()) {
            if (button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE) send(Action.STORE, held.getItem(), button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? 0 : 1);
            return true;
        }
        if (i >= matches.size()) return true;
        var item = matches.get(i);
        int stack = new ItemStack(item).getMaxStackSize();
        long stored = total(item);
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || stored == 0) craft(item, 1);
        else if (shift) send(Action.WITHDRAW, item, stack);
        else send(Action.TAKE, item, button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? stack : (int) (Math.min(stored, stack) + 1) / 2);
        return true;
    }
    private static String compact(long n) {
        return n < 1000 ? Long.toString(n) : n < 1_000_000 ? (n/1000)+"k" : n < 1_000_000_000 ? (n/1_000_000)+"M" : (n/1_000_000_000)+"G";
    }
    private void scroll(GuiGraphicsExtractor g, int x, int y, int h) {
        int max = maxOffset();
        if (max == 0) return;
        int size = Math.max(14, h/(max+1));
        Smooth.round(g, leftPos + x, topPos + y, 3, h, 1.5f, NIGHT);
        Smooth.round(g, leftPos + x, topPos + y + (h-size)*offset/(float) max, 3, size, 1.5f, 0xff5b6b93);
    }
    /** Cell with the cold blue outline of the computer. */
    private void cell(GuiGraphicsExtractor g, int x, int y, int line) {
        float gap = 1 / Smooth.pixels(g);
        if (line == LINE) Smooth.round(g, leftPos + x + gap, topPos + y + gap, CELL - 2*gap, CELL - 2*gap, 3.5f, SLOT);
        else Smooth.frame(g, leftPos + x, topPos + y, CELL, CELL, 4, .9f, line, SLOT, SLOT);
    }
    private void grid(GuiGraphicsExtractor g, int mx, int my) {
        int hover = hit(mx-leftPos, my-topPos), top = gridTop();
        boolean holding = !menu.getCarried().isEmpty();
        for (int i = 0; i < COLS*rows(); i++) {
            int j = i + offset*COLS, x = GRID_X + (i%COLS)*CELL, y = top + (i/COLS)*CELL;
            cell(g, x, y, LINE);
            if (j >= matches.size()) continue;
            var item = matches.get(j);
            var icon = new ItemStack(item);
            long stored = total(item);
            boolean over = hover == j && !holding;
            if (over) Smooth.frame(g, leftPos+x, topPos+y, CELL, CELL, 4, CYAN, 0xff2f4c68);
            g.item(icon, leftPos+x+1, topPos+y+1);
            if (stored == 0) box(g, x+1, y+1, CELL-2, CELL-2, 0x90000000 | SLOT & 0xffffff);
            count(g, stored > 0 ? compact(stored) : "+", x+17, y+17, stored > 0 ? 0xffffffff : GOLD);
            if (reserve(item) > 0) box(g, x+14, y+2, 2, 2, GREEN);
            if (over) g.setComponentTooltipForNextFrame(font, describe(item, icon, stored), mx, my);
        }
        int h = SHELF_END - top, max = maxOffset(), size = knob();
        Smooth.round(g, leftPos + BAR_X + 2, topPos + top + 1, BAR_W - 4, h - 2, 3, NIGHT);
        if (max > 0) Smooth.round(g, leftPos + BAR_X + 2, topPos + top + 1 + (h - 2 - size) * offset / (float) max, BAR_W - 4, size, 3,
                sliding ? CYAN : 0xff5b6b93);
        if (matches.isEmpty()) center(g, msg(!filters[STOCK].isEmpty() || view != ALL ? "no_results" : "empty"), GRID_X + 6, top + h/2 - 4, 150, DIM);
        if (holding && hover >= 0) g.setTooltipForNextFrame(msg("hand.store"), mx, my);
    }
    /** Plates outside the right edge, one for each cartridge. */
    private void cartridges(GuiGraphicsExtractor g) {
        for (int i = 0; i < RESULT; i++) {
            int y = 38 + 26 * i, x = SMALL_X + SMALL_W - 1;
            boolean full = menu.getSlot(i).hasItem();
            Smooth.frame(g, leftPos + x + 3, topPos + y, 24, 24, 6, full ? GOLD : LINE, BODY);
        }
    }
    private void bench(GuiGraphicsExtractor g) {
        // Arrow from the grid to the crafted item.
        int ink = menu.getSlot(RESULT).hasItem() ? CYAN : 0xff5b688c;
        float x = leftPos + 151, y = topPos + 143.5f;
        Smooth.line(g, new float[]{x, y, x + 17, y}, 1.6f, ink);
        Smooth.line(g, new float[]{x + 12.5f, y - 4.5f, x + 17.3f, y, x + 12.5f, y + 4.5f}, 1.6f, ink);
    }
    /** Half-size number, rounded up to whole screen pixels so the digits stay sharp. */
    private void count(GuiGraphicsExtractor g, String text, int right, int bottom, int color) {
        float w = Smooth.width(g, text, .78f);
        Smooth.text(g, text, leftPos + right - w, topPos + bottom - 7, .78f, Float.MAX_VALUE, color, true);
    }
    private List<Component> describe(Item item, ItemStack icon, long stored) {
        var lines = new ArrayList<Component>();
        lines.add(icon.getHoverName());
        if (stored > 0) {
            lines.add(msg("available_count", num(stored)).copy().withColor(CYAN));
        }
        if (reserve(item) > 0) lines.add(msg("reserved", reserve(item)).copy().withColor(GREEN));
        if (has(item, CatalogReport.ATOMS)) lines.add(msg("learned").copy().withColor(GREEN));
        if (stored > 0) lines.add(msg("hand.take").copy().withColor(DIM));
        if (has(item, CatalogReport.CRAFT | CatalogReport.ATOMS)) lines.add(msg("hand.craft").copy().withColor(DIM));
        return lines;
    }
    private Component linkLabel() { return linkLabel(menu.link() == null ? null : menu.link().state()); }
    private Component refinedLabel() { return linkLabel(menu.link() == null ? null : menu.link().refined().state()); }
    private Component linkLabel(TerminalLink.State state) {
        return msg(state == null ? "waiting" : state.name().toLowerCase(Locale.ROOT));
    }
    private void stock(GuiGraphicsExtractor g, int mx, int my) {
        if (crafting != null) {
            panel(g, 7, 49, 402, 132);
            recipe(g, mx, my);
            return;
        }
        grid(g, mx, my);
        cartridges(g);
        bench(g);
    }

    /** The running order or, when the computer rests, the last delivery. */
    private CascadeReport.Job shown() {
        var report = menu.cascade();
        if (report != null && report.target() != null && report.target().serial() != 0 && !report.target().closed() && working()) return report.target();
        var last = menu.completion(0);
        return menu.completionId() == 0 || last.count() <= 0 || last.item() == Items.AIR ? null
                : new CascadeReport.Job(0, last.item(), Mode.STOCK, Math.clamp(last.count(), 1, menu.maxOrder()), last.count(), false, true, false);
    }
    /** The refrigerator behind glass, with the order that it is working on. */
    private void live(GuiGraphicsExtractor g, int mx, int my) {
        Smooth.frame(g, leftPos + VIEW_X - 3, topPos + VIEW_Y - 3, VIEW_W + 6, VIEW_H + 6, 7, LINE, NIGHT);
        int x = leftPos + VIEW_X + 3, y = topPos + VIEW_Y + 1;
        if (working()) VisorScreen.frame(g, "cryostat", (int) (clock() / 65 % 24), x, y);
        else VisorScreen.still(g, "cryostat", x, y);
        int full = (int) Math.clamp(84L * menu.energy() / QuantumComputer.CAPACITY, 0, 84);
        box(g, VIEW_X + 5, VIEW_Y + 7, 3, 84, 0xff1a2029);
        box(g, VIEW_X + 5, VIEW_Y + 91 - full, 3, full, 0xffcfa952);

        var job = shown();
        boolean stuck = stateColor() == GOLD;
        if (job == null) center(g, menu.state().text(), VIEW_X + 6, VIEW_Y + 132, VIEW_W - 12, stuck ? GOLD : DIM);
        else {
            var icon = new ItemStack(job.item());
            sprite(g, icon, VIEW_X + 34, VIEW_Y + 95, 32);
            center(g, icon.getHoverName(), VIEW_X + 5, VIEW_Y + 134, VIEW_W - 10, WHITE);
            if (job.serial() != 0) {
                box(g, VIEW_X + 12, VIEW_Y + 149, VIEW_W - 24, 3, 0xff232b36);
                box(g, VIEW_X + 12, VIEW_Y + 149, (int) Math.clamp((long) (VIEW_W - 24) * job.done() / Math.max(1, job.total()), 0, VIEW_W - 24), 3, CYAN);
            }
            center(g, stuck ? menu.state().text() : raw(job.serial() == 0 ? "+" + num(job.done()) : num(job.done()) + " / " + num(job.total())),
                    VIEW_X + 5, VIEW_Y + 158, VIEW_W - 10, stuck ? GOLD : job.serial() == 0 ? GREEN : DIM);
        }
        repeat.setMessage(job == null ? msg("make") : msg("repeat", job.total()));
        if (!inside(mx, my, VIEW_X, VIEW_Y, VIEW_W, VIEW_H)) return;
        var lines = new ArrayList<Component>();
        lines.add(menu.state().text().copy().withColor(stateColor()));
        lines.add(raw(num(menu.energy()) + " / " + num(QuantumComputer.CAPACITY) + " FE").copy().withColor(GOLD));
        lines.add(tr("cpu.queue").copy().append(": " + menu.queued() + " / " + menu.queueLimit()).withColor(DIM));
        if (menu.completionId() != 0) lines.add(msg("recent_crafts").copy().withColor(GREEN));
        for (int i = 0; i < QuantumComputer.RECENT; i++) {
            var result = menu.completion(i);
            if (result.count() > 0 && result.item() != Items.AIR)
                lines.add(raw("+" + num(result.count()) + " ").copy().append(new ItemStack(result.item()).getHoverName()).withColor(DIM));
        }
        g.setComponentTooltipForNextFrame(font, lines, mx, my);
    }

    // ---- Crafting dialog ----

    /** The quote for exactly what the dialog shows. An older answer is ignored until the new one arrives. */
    private CascadeReport quote() {
        var report = menu.cascade();
        return report != null && report.target() != null && report.target().serial() == 0
                && report.target().item() == crafting && report.target().total() == lot ? report : null;
    }
    private boolean quoted(int flags) {
        var report = quote();
        return report != null && (report.flags() & flags) == flags;
    }
    private boolean room() { return menu.queued() < menu.queueLimit() && menu.getCarried().isEmpty(); }
    private void order(Action action) {
        send(action, crafting, lot);
        follow = 0;
        show(STOCK);
    }
    private CascadeReport.Option selectedRoute() {
        var report = quote();
        if (report == null || report.options().isEmpty()) return null;
        if (report.options().size() == 1 && chosenRoute == null) return report.options().getFirst();
        for (var option : report.options()) if (option.equals(chosenRoute)) return option;
        return null;
    }
    private boolean chooseRoute(int x, int y) {
        var report = quote();
        if (report == null || report.options().isEmpty() || x < 220 || x >= 404) return false;
        int count = report.options().size();
        if (count > 3 && x >= 348 && x < 384 && y >= 53 && y < 68) {
            routeOffset = Math.clamp(routeOffset + (x < 366 ? -3 : 3), 0, (count-1)/3*3);
            return true;
        }
        if (y < 70 || y >= 154 || (y-70)%28 >= 26) return false;
        int index = routeOffset + (y-70)/28;
        if (index >= count) return false;
        chosenRoute = report.options().get(index);
        return true;
    }
    private void confirmRoute() {
        var route = selectedRoute();
        if (route == null || !room()) return;
        var action = route.atomic() ? Action.ATOMS : Action.CRAFT;
        ClientPacketDistributor.sendToServer(new TerminalLink.Request(menu.containerId, action, crafting, lot, menu.position,
                route.key(), menu.cascade().revision()));
        follow = 0;
        show(STOCK);
    }

    private void craftControls() {
        button(raw("×"), 388, 53, 16, () -> show(STOCK), () -> true).setTooltip(Tooltip.create(msg("back")));
        button(raw("−"), 116, 66, 20, () -> lot = Math.max(1, lot-1), () -> lot > 1);
        button(raw("+"), 192, 66, 20, () -> lot = Math.min(menu.maxOrder(), lot+1), () -> lot < menu.maxOrder());
        for (int i = 0; i < AMOUNTS.size(); i++) {
            int n = AMOUNTS.get(i);
            control(raw(n), 116+24*i, 87, 23, 15, () -> lot = n, () -> lot == n, () -> true);
        }
        control(msg("make"), 220, 159, 184, 18, this::confirmRoute, () -> false,
                () -> room() && selectedRoute() != null, true).setTooltip(Tooltip.create(msg("confirm_tip")));
        split = control(msg("split"), 116, 159, 48, 18, () -> order(Action.DISMANTLE), () -> false,
                () -> room() && total(crafting) > 0 && quoted(CascadeReport.SEPARABLE | CascadeReport.SPLIT_ARM) && !quote().gain().isEmpty());
        gained = null;
        control(msg("keep"), 167, 159, 48, 18, () -> send(Action.RESERVE, crafting, reserve(crafting) > 0 ? 0 : lot),
                () -> reserve(crafting) > 0, () -> has(crafting, CatalogReport.CRAFT) || reserve(crafting) > 0)
                .setTooltip(Tooltip.create(msg("keep_tip")));
    }
    /** The yield changes with the amount, because fractions of an atom are lost. */
    private void explainSplit(CascadeReport report) {
        var text = new StringBuilder();
        if (report != null) for (var atom : report.gain()) text.append(text.isEmpty() ? "" : "  ")
                .append(ElementStock.SYMBOLS.get(atom.symbol())).append(' ').append(atom.need());
        if (text.toString().equals(gained)) return;
        gained = text.toString();
        split.setTooltip(Tooltip.create(msg("split_tip").copy().append("\n\n")
                .append(gained.isEmpty() ? msg("gain_none", lot) : msg("gain", lot, gained)).withColor(WHITE)));
    }
    private void recipe(GuiGraphicsExtractor g, int mx, int my) {
        var icon = new ItemStack(crafting);
        var report = quote();
        boolean archived = report != null && (report.flags() & CascadeReport.ARCHIVED) != 0;
        boolean known = archived || has(crafting, CatalogReport.LEARNED);
        stage(g, 12, 54, 98, 66, known ? GREEN : CYAN);
        sprite(g, icon, 37, 60, 48);
        center(g, icon.getHoverName(), 12, 124, 98, WHITE);
        center(g, msg("have", num(total(crafting))), 12, 136, 98, CYAN);
        lamp(g, 14, 149, known ? GREEN : LINE, false);
        label(g, msg(archived ? "archived" : known ? "learned" : "unlearned"), 24, 148, 86, known ? GREEN : DIM);
        if (reserve(crafting) > 0) label(g, msg("reserved", reserve(crafting)), 14, 163, 96, GREEN);
        label(g, msg("amount"), 116, 55, 96, DIM);
        plate(g, 138, 66, 52, 17, LINE, NIGHT);
        center(g, raw(lot), 138, 71, 52, WHITE);
        explainSplit(report);
        var chosen = selectedRoute();
        boolean direct = chosen == null || chosen.atomic() || chosen.archived();
        label(g, msg(direct ? "formula" : "item_formula"), 116, 107, 96, DIM);
        if (report != null && report.atoms().isEmpty()) label(g, msg("no_formula"), 116, 119, 98, FAINT);
        if (report != null) for (int i = 0; i < Math.min(9, report.atoms().size()); i++) {
            var atom = report.atoms().get(i);
            int x = 116 + i%3*33, y = 118 + i/3*13;
            boolean enough = atom.have() >= atom.need();
            boolean over = inside(mx, my, x, y, 32, 12);
            plate(g, x, y, 32, 12, over ? WHITE : direct && enough ? 0xff3f7a5c : LINE, CANVAS);
            fitted(g, raw(ElementStock.SYMBOLS.get(atom.symbol()) + " " + compact(atom.need())), x+3, y+3, 27, .85f, !direct ? DIM : enough ? GREEN : GOLD);
            if (over) g.setTooltipForNextFrame(msg("atom_have", ElementStock.SYMBOLS.get(atom.symbol()), num(atom.need()), num(atom.have())), mx, my);
        }
        if (report != null && report.reagent() > 0) {
            // The chosen route names the source of the condensate.
            int n = Math.min(8, report.atoms().size()), x = 116 + n%3*33, y = 118 + n/3*13;
            var echo = MatterMaterial.DIAMOND.reagent();
            plate(g, x, y, 32, 12, LINE, CANVAS);
            sprite(g, echo, x+2, y+1, 10);
            fitted(g, raw(report.reagent()), x+14, y+3, 16, .85f, WHITE);
            if (inside(mx, my, x, y, 32, 12)) g.setTooltipForNextFrame(raw(report.reagent() + "× ").copy().append(echo.getHoverName()), mx, my);
        }
        if (report != null && !report.options().isEmpty()) {
            routeList(g, report, mx, my);
            return;
        }
        plate(g, 220, 54, 164, 101, LINE, CANVAS);
        if (report == null) {
            center(g, msg("waiting"), 224, 100, 156, DIM);
            return;
        }
        label(g, msg("unavailable"), 226, 59, 147, GOLD);
        if (report.stages().isEmpty()) {
            int y = 77;
            if (known && (report.flags() & CascadeReport.BUILD_ARM) != 0) {
                for (var atom : report.atoms()) {
                    if (atom.need() <= atom.have() || y > 138) continue;
                    String symbol = ElementStock.SYMBOLS.get(atom.symbol());
                    label(g, msg("missing_atom", num(atom.need() - atom.have()), symbol), 226, y, 152, GOLD);
                    label(g, msg("bank_balance", num(atom.have()), num(atom.need())), 226, y+11, 152, DIM);
                    y += 25;
                }
            }
            if (y == 77) center(g, msg(!report.atoms().isEmpty() && known ? "check_bank" : "no_recipe"), 224, 96, 156, DIM);
            return;
        }

        int shown = Math.min(report.parts().size(), report.parts().size() > 8 ? 7 : 8);
        for (int i = 0; i < shown; i++) {
            var part = report.parts().get(i);
            int x = 226 + i%2*78, y = 70 + i/2*17;
            boolean lacking = part.need() > part.have() + linked(part.item());
            boolean over = inside(mx, my, x, y, 76, 17);
            if (over) box(g, x, y, 76, 17, HOVER);
            g.item(new ItemStack(part.item()), leftPos+x, topPos+y);
            fitted(g, raw(compact(part.need()) + " / " + compact(part.have() + linked(part.item()))), x+20, y+5, 55, .9f, lacking ? GOLD : WHITE);
            if (over) g.setComponentTooltipForNextFrame(font, List.of(new ItemStack(part.item()).getHoverName(),
                    msg("part_need", num(part.need()), num(part.have() + linked(part.item()))).copy().withColor(lacking ? GOLD : DIM)), mx, my);
        }
        if (shown < report.parts().size()) label(g, raw("+" + (report.parts().size()-shown)), 304, 126, 40, DIM);
        var absent = report.stages().stream().filter(s -> s.phase() == CascadeReport.Phase.ABSENT).findFirst();
        if (absent.isPresent()) label(g, msg("no_machine", new ItemStack(absent.get().machine()).getHoverName()), 226, 143, 152, GOLD);
        else label(g, msg("energy", num(report.energy())), 226, 143, 152, DIM);
    }
    private void routeList(GuiGraphicsExtractor g, CascadeReport report, int mx, int my) {
        int count = report.options().size();
        routeOffset = Math.min(routeOffset, (count-1)/3*3);
        var selected = selectedRoute();
        label(g, msg(count > 1 ? "choose_route" : "single_route"), 221, 57, 124, selected == null ? GOLD : WHITE);
        if (count > 3) {
            for (int i = 0; i < 2; i++) {
                int x = 348+18*i;
                plate(g, x, 53, 16, 15, inside(mx, my, x, 53, 16, 15) ? CYAN : LINE, HOVER);
                center(g, raw(i == 0 ? "<" : ">"), x, 57, 16, WHITE);
            }
        }
        if (count > 3) right(g, raw((1 + routeOffset/3) + "/" + Math.ceilDiv(count, 3)), 319, 57, 25, DIM);
        for (int i = 0; i < Math.min(3, count-routeOffset); i++) {
            var option = report.options().get(routeOffset+i);
            int y = 70+28*i;
            boolean active = option.equals(selected), over = inside(mx, my, 220, y, 184, 26);
            int tint = option.atomic() || option.archived() ? GREEN : option.mixed() ? VIOLET : CYAN;
            plate(g, 220, y, 184, 26, active ? tint : over ? WHITE : LINE, active ? TEAL : over ? HOVER : CANVAS);
            accent(g, 220, y, 26, tint);
            g.item(new ItemStack(option.machine()), leftPos+227, topPos+y+5);
            Component name = option.partial() ? msg("route_orbit") : option.atomic() ? msg("route_atoms") : option.archived() ? msg("route_archive")
                    : option.mixed() ? msg(option.usesMe() ? option.usesRefined() ? "route_net_bank" : "route_me_bank"
                            : option.usesRefined() ? "route_rs_bank" : "route_mixed") : option.key().startsWith("grid/") ? msg("route_grid")
                    : new ItemStack(option.machine()).getHoverName();
            fitted(g, name, 248, y+4, 102, .9f, active ? WHITE : tint);
            right(g, raw(num(option.energy()) + " FE"), 351, y+4, 48, DIM);
            var details = new ArrayList<Component>();
            details.add(name.copy().withColor(tint));
            if (option.partial()) {
                fitted(g, msg("orbit_step"), 248, y+15, 116, .8f, GOLD);
                details.add(msg("orbit_tip").copy().withColor(GOLD));
            } else routeSupplies(g, report, option, details, y);
            right(g, raw("×" + option.output()), 367, y+15, 32, active ? WHITE : tint);
            details.add(msg("energy", num(option.energy())).copy().withColor(DIM));
            if (!option.partial()) details.add(msg("route_cost_tip").copy().withColor(DIM));
            if (over) g.setComponentTooltipForNextFrame(font, details, mx, my);
        }
        if (selected != null && count < 3 && (selected.external() || selected.mixed()))
            sourceRows(g, selected, count);
    }

    private void sourceRows(GuiGraphicsExtractor g, CascadeReport.Option option, int count) {
        int y = count == 1 ? 102 : 128;
        box(g, 222, y-2, 180, 1, LINE);
        for (var source : option.sources()) {
            if (source.me() > 0) y = sourceRow(g, y, "origin_me", VIOLET, source.item(), source.me());
            if (source.refined() > 0) y = sourceRow(g, y, "origin_rs", BLUE, source.item(), source.refined());
            if (source.local() > 0) y = sourceRow(g, y, "origin_local", CYAN, source.item(), source.local());
            if (option.mixed() && source.bank() > 0) y = sourceRow(g, y, "origin_bank", GREEN, source.item(), source.bank());
            if (y > 142) break;
        }
    }

    private int sourceRow(GuiGraphicsExtractor g, int y, String origin, int color, Item item, int count) {
        if (y > 142) return y;
        var stack = new ItemStack(item);
        box(g, 223, y+4, 3, 3, color);
        fitted(g, msg(origin), 230, y+2, 43, .88f, color);
        sprite(g, stack, 274, y, 11);
        fitted(g, stack.getHoverName(), 288, y+2, 88, .87f, WHITE);
        right(g, raw("×" + compact(count)), 377, y+2, 23, color);
        return y+13;
    }

    private void routeSupplies(GuiGraphicsExtractor g, CascadeReport report, CascadeReport.Option option,
                               List<Component> details, int y) {
        int x = 248;
        var atoms = new java.util.LinkedHashMap<String, Integer>();
        if (option.atomic() || option.archived()) {
            for (var atom : report.atoms()) {
                var symbol = ElementStock.SYMBOLS.get(atom.symbol());
                atoms.put(symbol, atom.need());
                details.add(msg("atom_have", symbol, num(atom.need()), num(atom.have())));
            }
        }
        boolean split = option.mixed() || option.external() || option.atomic() || option.archived();
        if (!split) {
            for (var part : option.inputs()) {
                var stack = new ItemStack(part.item());
                details.add(raw(part.need() + " × ").copy().append(stack.getHoverName()));
                if (x < 351) {
                    sprite(g, stack, x, y+14, 10);
                    fitted(g, raw(part.need()), x+11, y+15, 16, .8f, WHITE);
                    x += 27;
                }
            }
            if (option.inputs().size() > 4) label(g, raw("+"), 356, y+15, 8, DIM);
            return;
        }
        boolean more = false;
        for (var source : option.sources()) {
            var stack = new ItemStack(source.item());
            for (boolean rs : new boolean[]{false, true}) {
                int amount = rs ? source.refined() : source.me(), ink = rs ? BLUE : VIOLET;
                if (amount <= 0) continue;
                details.add(msg(rs ? "supply_rs" : "supply_me", num(amount), stack.getHoverName()).copy().withColor(ink));
                if (x <= 318) {
                    fitted(g, raw(rs ? "RS" : "ME"), x, y+15, 13, .85f, ink);
                    sprite(g, stack, x+15, y+14, 10);
                    fitted(g, raw(compact(amount)), x+26, y+15, 16, .85f, WHITE);
                    x += 41;
                } else more = true;
            }
            if (source.local() > 0) {
                details.add(msg("supply_local", num(source.local()), stack.getHoverName()).copy().withColor(CYAN));
                if (x <= 330) {
                    sprite(g, stack, x, y+14, 10);
                    fitted(g, raw(compact(source.local())), x+11, y+15, 16, .85f, CYAN);
                    x += 27;
                } else more = true;
            }
            if (source.bank() > 0) {
                details.add(msg("supply_bank", num(source.bank()), stack.getHoverName()).copy().withColor(GREEN));
                if (option.mixed()) for (var material : MatterMaterial.ARCHIVE) if (material.item() == source.item())
                    material.units().forEach((symbol, units) -> atoms.merge(symbol, units * source.bank(), Integer::sum));
            }
        }
        if (!atoms.isEmpty()) {
            var cost = new StringBuilder();
            for (var entry : atoms.entrySet()) {
                if (!cost.isEmpty()) cost.append("  ");
                cost.append(entry.getValue()).append(' ').append(entry.getKey());
            }
            if (option.mixed()) details.add(msg("supply_atoms", cost.toString()).copy().withColor(GREEN));
            if (x <= 326) fitted(g, raw((x == 248 ? "" : "+ ") + cost), x, y+15, 356-x, .85f, GREEN);
            else more = true;
        } else if (x == 248) fitted(g, msg("from_bank"), x, y+15, 114, .8f, DIM);
        if (more) label(g, raw("+"), 356, y+15, 8, DIM);
    }

    private boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx-leftPos >= x && mx-leftPos < x+w && my-topPos >= y && my-topPos < y+h;
    }

    // ---- Live cascade ----

    private void jobsControls() {
        int x = toolX(), y = TREE_Y + 5;
        run = flowKey(tr("bio.run"), VisorScreen.Icon.PLAY, x, y, () -> action(RESUME), () -> true, () -> menu.paused(), tr("bio.run"));
        pause = flowKey(tr("bio.pause"), VisorScreen.Icon.PAUSE, x, y, () -> action(PAUSE), () -> false, () -> !menu.paused(), tr("bio.pause"));
        flowKey(msg("quantum_short"), VisorScreen.Icon.FAST, x, y + 21, () -> action(ACCELERATE), menu::accelerated, () -> menu.inFlight() == 0,
                msg("quantum_short").copy().append("\n").append(msg("quantum_tip").copy().withColor(DIM)));
        flowKey(tr("cpu.export"), VisorScreen.Icon.OUT, x, y + 42, () -> action(menu.exporting() ? CLOSE : OPEN), menu::exporting, () -> true, tr("cpu.export"));
        up = control(raw("↑"), W - 42, 5, 17, 17, () -> order(false), () -> false,
                () -> editable() && jobList().getFirst().serial() != cascade().target().serial());
        up.setTooltip(Tooltip.create(tr("cpu.first")));
        cancel = control(raw("×"), W - 23, 5, 17, 17, () -> order(true), () -> false, this::editable);
        cancel.setTooltip(Tooltip.create(tr("cpu.cancel")));
        control(msg("see"), VisorScreen.Icon.NET, W - 29, footY() + 9, 19, 19, () -> {
            var step = selectedStage();
            if (step == null || step.pos() == null) return;
            target = step.pos();
            mesh = refined = false;
            filters[NETWORK] = "";
            show(NETWORK);
        }, () -> false, () -> leaf == null && selectedStage() != null && selectedStage().pos() != null, false).setTooltip(Tooltip.create(msg("see")));
    }
    private Button flowKey(Component name, VisorScreen.Icon icon, int x, int y, Runnable click, BooleanSupplier lit, BooleanSupplier usable, Component tip) {
        var key = control(name, icon, x, y, KEYS, 18, click, lit, usable, false);
        key.setTooltip(Tooltip.create(tip));
        return key;
    }
    private boolean editable() { return cascade() != null && !cascade().target().closed(); }
    private void order(boolean cancel) { if (editable()) action(rowAction(cascade().target().serial(), cancel)); }
    private CascadeReport cascade() {
        var report = menu.cascade();
        return report == null || report.target() == null || report.target().serial() == 0 ? null : report;
    }
    /** Follows the step that is running until the player picks one. */
    private CascadeReport.Stage selectedStage() {
        var report = cascade();
        if (report == null || report.stages().isEmpty()) return null;
        CascadeReport.Stage busy = null;
        for (var step : report.stages()) {
            if (stageKind == step.kind() && stageOutput == step.output()) return step;
            if (busy == null && step.phase() == CascadeReport.Phase.RUNNING) busy = step;
        }
        return busy == null ? report.stages().getLast() : busy;
    }
    /** Live orders come from the queue itself, the finished ones from the server's short history. */
    private List<CascadeReport.Job> jobList() {
        return menu.cascade() == null ? List.of() : menu.cascade().jobs();
    }
    private boolean jobsClick(int x, int y, int button) {
        if (overTree(x, y) && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
            // The right button brings the whole tree back into view.
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) moved = false;
            else {
                panning = true;
                travel = 0;
            }
            return true;
        }
        int i = jobAt(x, y);
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || i < 0) return false;
        follow = jobList().get(i).serial();
        forget();
        return true;
    }
    private int jobAt(int x, int y) {
        int i = (x - QUEUE_X) / 21;
        return x < QUEUE_X || i >= QUEUE_SHOWN || (x - QUEUE_X) % 21 == 20 || y < QUEUE_Y || y >= QUEUE_Y + 20
                || i + jobOffset >= jobList().size() ? -1 : i + jobOffset;
    }
    /** Another order starts with its own choice, folds and view. */
    private void forget() {
        stageKind = null;
        stageOutput = leaf = null;
        unfolded.clear();
        grown = null;
        moved = false;
    }
    private static int tone(CascadeReport.Phase phase) {
        return switch (phase) { case RUNNING -> CYAN; case DONE -> GREEN; case ABSENT -> GOLD; case WAITING -> DIM; };
    }
    private Component phase(CascadeReport.Stage step) {
        return step.phase() == CascadeReport.Phase.RUNNING ? msg("phase.running", step.progress())
                : msg("phase." + step.phase().name().toLowerCase(Locale.ROOT));
    }
    private Component machineName(CascadeReport.Stage step) {
        return step.kind() == CascadeReport.Kind.CPU ? msg("cpu_grid") : new ItemStack(step.machine()).getHoverName();
    }
    private ItemStack product(CascadeReport.Stage step) {
        return new ItemStack(step.output() == Items.AIR ? ModItems.ELEMENT_CELL.get() : step.output());
    }
    private void arrow(GuiGraphicsExtractor g, int x, int y, int ink) {
        box(g, x, y, 6, 1, ink);
        box(g, x+3, y-1, 2, 3, ink);
        box(g, x+3, y-2, 1, 5, ink);
    }
    private void badge(GuiGraphicsExtractor g, Component text, int x, int y, int ink) {
        int w = Math.min(17, (int) Math.ceil(font.width(text)*.7));
        box(g, x+17-w, y+10, w, 7, 0xcb070e18);
        fitted(g, text, x+17-w, y+10, w, .7f, ink);
    }
    private void jobs(GuiGraphicsExtractor g, int mx, int my) {
        run.visible = menu.paused();
        pause.visible = !menu.paused();
        up.visible = cancel.visible = editable();
        strip(g, mx, my);
        if (cascade() != null && grown != cascade()) plant(cascade());
        if (cascade() != null) aim();
        g.enableScissor(leftPos + TREE_X, topPos + TREE_Y, leftPos + TREE_X + TREE_W, topPos + treeEnd());
        float step = 10 * scale;
        while (step < 7) step *= 2;
        Smooth.dots(g, leftPos + TREE_X + 2, topPos + TREE_Y, TREE_W - 4, treeEnd() - TREE_Y - 2, step, panX, panY, 0xff313c5a);
        if (cascade() != null) tree(g, mx, my);
        g.disableScissor();
        var report = cascade();
        if (report == null) {
            int mid = (TREE_Y + treeEnd()) / 2;
            sprite(g, new ItemStack(ModItems.QUANTUM_COMPUTER.get()), W/2 - 20, mid - 44, 40);
            center(g, tr("cpu.empty"), TREE_X + 4, mid + 6, TREE_W - 8, WHITE);
            center(g, msg("wheel"), TREE_X + 4, mid + 20, TREE_W - 8, DIM);
            return;
        }
        if (stateColor() == GOLD && !report.target().closed()) {
            var text = trouble();
            int room = FOOT_X - 40, w = Math.min(room, (int) Math.ceil(Smooth.width(g, text.getString(), .9f)) + 20), y = treeEnd() - 24;
            Smooth.frame(g, leftPos + 31, topPos + y, w, 17, 7, GOLD, shade(GOLD));
            lamp(g, 36, y + 5, GOLD, false);
            fitted(g, text, 46, y + 5, w - 19, .9f, GOLD);
        }
        step(g, report, mx, my);
    }
    private void plant(CascadeReport report) {
        if (report.target().serial() != treeSerial) {
            if (treeSerial != 0) forget();
            treeSerial = report.target().serial();
        }
        grow(report);
    }
    /** What holds the computer back, with the missing item. */
    private Component trouble() {
        var text = menu.state().text().copy();
        if (menu.hint() != Items.AIR) text.append(" · ").append(raw(menu.deficit() > 0 ? num(menu.deficit()) + "× " : ""))
                .append(new ItemStack(menu.hint()).getHoverName());
        return text;
    }
    private static int tone(CascadeReport.Job job) { return job.cancelled() ? GOLD : job.closed() ? GREEN : CYAN; }
    /** Orders as icons: the queue first and the finished ones after it. */
    private void strip(GuiGraphicsExtractor g, int mx, int my) {
        var list = jobList();
        jobOffset = Math.clamp(jobOffset, 0, Math.max(0, list.size() - QUEUE_SHOWN));
        int shown = cascade() == null ? 0 : cascade().target().serial(), over = jobAt(mx - leftPos, my - topPos);
        for (int i = jobOffset; i < Math.min(list.size(), jobOffset + QUEUE_SHOWN); i++) {
            var job = list.get(i);
            int x = QUEUE_X + 21*(i - jobOffset), y = QUEUE_Y;
            boolean chosen = job.serial() == shown;
            plate(g, x, y, 20, 20, chosen ? CYAN : over == i ? WHITE : LINE, chosen ? TEAL : SLOT);
            g.item(new ItemStack(job.item()), leftPos + x + 2, topPos + y + 1);
            if (job.closed() && !chosen) Smooth.round(g, leftPos + x + 1, topPos + y + 1, 18, 18, 4, 0x70000000 | SLOT & 0xffffff);
            bar(g, x + 2, y + 17, 16, job.closed() && !job.cancelled() ? 1 : (float) job.done() / Math.max(1, job.total()), tone(job));
            if (over != i) continue;
            var lines = new ArrayList<Component>();
            lines.add(new ItemStack(job.item()).getHoverName());
            lines.add(raw(num(job.done()) + " / " + num(job.total())).copy().append(" · ").append(job.cancelled() ? msg("cancelled")
                    : job.closed() ? msg("finished") : msg("mode." + job.mode().name().toLowerCase(Locale.ROOT))).withColor(tone(job)));
            lines.add(tr("cpu.queue").copy().append(": " + menu.queued() + " / " + menu.queueLimit()).withColor(DIM));
            g.setComponentTooltipForNextFrame(font, lines, mx, my);
        }
        // Small marks tell that the strip goes on.
        if (jobOffset > 0) box(g, QUEUE_X - 4, QUEUE_Y + 6, 2, 8, CYAN);
        if (jobOffset + QUEUE_SHOWN < list.size()) box(g, QUEUE_X + 21*QUEUE_SHOWN + 1, QUEUE_Y + 6, 2, 8, CYAN);
    }
    private void bar(GuiGraphicsExtractor g, int x, int y, int w, float part, int ink) {
        progress(g, leftPos + x, topPos + y, w, 2, part, ink);
    }

    /** One item of the tree. Each item appears once, with everything the order needs of it. */
    private static final class Knot {
        final ItemStack icon;
        final List<Knot> feeds = new ArrayList<>(), users = new ArrayList<>(), kids = new ArrayList<>();
        CascadeReport.Stage stage;
        CascadeReport.Part part;
        CascadeReport.Atom atom;
        boolean seen, done, root;
        int made, total, depth, size = 24;
        float x, y, shift, label;
        List<Float> low, high;
        Knot(ItemStack icon) { this.icon = icon; }
        boolean ready() { return stage != null && stage.phase() == CascadeReport.Phase.DONE; }
    }
    private static final int QUIET = 0xff8b97b5;
    private final HashSet<Item> unfolded = new HashSet<>();
    private final List<Knot> knots = new ArrayList<>();
    private CascadeReport grown;
    private Item leaf;
    private boolean panning, moved;
    private double travel;
    private float panX, panY, scale = 1, treeWidth = 1, treeHeight = 1;
    private int treeSerial;

    private int treeEnd() { return windowEnd() - 1; }
    private int footY() { return windowEnd() - 6 - FOOT_H; }
    private boolean overTree(int x, int y) {
        return cascade() != null && x >= TREE_X && x < TREE_X + TREE_W && y >= TREE_Y && y < treeEnd()
                && (x < FOOT_X || y < footY());
    }
    private boolean folded(Knot knot) {
        return !knot.root && knot.ready() && !knot.feeds.isEmpty() && !unfolded.contains(knot.icon.getItem());
    }

    private void grow(CascadeReport report) {
        if (grown == report) return;
        grown = report;
        knots.clear();
        var all = new java.util.LinkedHashMap<Item, Knot>();
        for (var step : report.stages()) {
            var knot = all.computeIfAbsent(product(step).getItem(), item -> new Knot(new ItemStack(item)));
            knot.made += step.made();
            knot.total += step.total();
            if (knot.stage == null || step.phase() == CascadeReport.Phase.RUNNING || knot.ready()) knot.stage = step;
        }
        var job = report.target();
        var root = all.computeIfAbsent(job.mode() == Mode.DISMANTLE ? ModItems.ELEMENT_CELL.get() : job.item(),
                item -> new Knot(new ItemStack(item)));
        root.root = true;
        root.size = 32;
        root.total = job.total();
        root.made = job.done();
        for (var step : report.stages()) {
            var knot = all.get(product(step).getItem());
            for (var part : step.inputs()) {
                var feed = all.computeIfAbsent(part.item(), item -> new Knot(new ItemStack(item)));
                if (feed != knot && !knot.feeds.contains(feed)) knot.feeds.add(feed);
            }
        }
        for (var part : report.parts()) {
            var knot = all.computeIfAbsent(part.item(), item -> new Knot(new ItemStack(item)));
            knot.part = part;
            if (knot.stage == null && !knot.root) knot.total = part.used() + part.need();
        }
        if (job.mode() == Mode.ATOMS) for (var atom : report.atoms()) {
            var knot = new Knot(new ItemStack(ModItems.ELEMENT_CELL.get()));
            knot.atom = atom;
            knot.total = atom.need();
            root.feeds.add(knot);
        }
        // Whatever no step claims hangs from the product, so nothing goes missing.
        reach(root);
        for (var knot : new ArrayList<>(all.values()).reversed()) if (!knot.seen) {
            root.feeds.add(knot);
            reach(knot);
        }
        for (var knot : all.values()) knot.seen = false;
        for (var knot : root.feeds) knot.seen = false;
        var order = new ArrayList<Knot>();
        walk(root, order);
        int deepest = 0;
        for (var knot : order.reversed()) {
            knots.add(knot);
            deepest = Math.max(deepest, knot.depth);
            for (var feed : knot.feeds) if (feed.users.contains(knot)) feed.depth = Math.max(feed.depth, knot.depth + 1);
        }
        for (var knot : knots) for (var user : knot.users) if (user.depth == knot.depth - 1) {
            user.kids.add(knot);
            break;
        }
        for (var knot : knots) knot.kids.sort(Comparator.comparingInt(kid -> knot.feeds.indexOf(kid)));
        arrange(deepest);
    }
    private static void reach(Knot knot) {
        if (knot.seen) return;
        knot.seen = true;
        knot.feeds.forEach(ComputerScreen::reach);
    }
    /** Postorder over the open branches. A link that closes a circle, as in packing and unpacking, is left out. */
    private void walk(Knot knot, List<Knot> order) {
        knot.seen = true;
        if (!folded(knot)) for (var feed : knot.feeds) {
            if (feed.seen && !feed.done) continue;
            if (!feed.seen) walk(feed, order);
            feed.users.add(knot);
        }
        knot.done = true;
        order.add(knot);
    }
    /** Row of the tree: the line with names or, when the order is large, only the icons. */
    private static final int GAP = 20;
    private boolean names;
    private void arrange(int deepest) {
        names = true;
        lay(deepest);
        float named = fitting(treeEnd() - TREE_Y);
        if (named >= .8f) return;
        names = false;
        lay(deepest);
        // Names go away only when that really gives the icons more room.
        if (fitting(treeEnd() - TREE_Y) > named * 1.1f) return;
        names = true;
        lay(deepest);
    }
    private void lay(int deepest) {
        for (var knot : knots) knot.label = !names || knot.atom != null ? 0
                : Math.min(74, Math.max(font.width(knot.icon.getHoverName()) * .8f, 20)) + 5;
        var root = knots.getFirst();
        measure(root);
        float left = java.util.Collections.min(root.low);
        treeWidth = java.util.Collections.max(root.high) - left;
        place(root, -left);
        treeHeight = deepest == 0 ? root.size : root.size + GAP + 24 + (24 + GAP) * (deepest - 1);
    }
    /** Finds the edges of a branch on every line, so that its neighbors can move in where it is narrow. */
    private static void measure(Knot knot) {
        var low = new ArrayList<Float>();
        var high = new ArrayList<Float>();
        float at = 0;
        for (var kid : knot.kids) {
            measure(kid);
            at = 0;
            for (int i = 0; i < Math.min(high.size(), kid.low.size()); i++) at = Math.max(at, high.get(i) - kid.low.get(i));
            kid.shift = at;
            for (int i = 0; i < kid.low.size(); i++) {
                if (i == low.size()) {
                    low.add(at + kid.low.get(i));
                    high.add(at + kid.high.get(i));
                } else {
                    low.set(i, Math.min(low.get(i), at + kid.low.get(i)));
                    high.set(i, Math.max(high.get(i), at + kid.high.get(i)));
                }
            }
        }
        // The product of a step stands over the middle of its own items.
        float middle = at / 2, half = knot.size / 2f + 4;
        for (var kid : knot.kids) kid.shift -= middle;
        low.replaceAll(edge -> edge - middle);
        high.replaceAll(edge -> edge - middle);
        low.addFirst(-half);
        high.addFirst(half + knot.label);
        knot.low = low;
        knot.high = high;
    }
    private static void place(Knot knot, float x) {
        knot.x = x;
        knot.y = knot.depth == 0 ? 0 : 32 + GAP + (24 + GAP) * (knot.depth - 1);
        for (var kid : knot.kids) place(kid, x + kid.shift);
    }
    private float fitting(int room) { return Math.min((TREE_W - 44) / treeWidth, (room - 16) / treeHeight); }
    /** Shows the whole tree and moves it up only when the card at the bottom would cover something. */
    private void aim() {
        int h = treeEnd() - TREE_Y;
        if (!moved) {
            for (int room : new int[]{h, h - FOOT_H - 6}) {
                scale = Math.clamp(fitting(room), .5f, 1.25f);
                panX = Math.max(34, 30 + (TREE_W - 34 - treeWidth * scale) / 2);
                panY = Math.max(8, (room - treeHeight * scale) / 2);
                boolean covered = false;
                for (var knot : knots) covered |= panX + (knot.x + knot.size/2f + knot.label) * scale > FOOT_X - TREE_X - 3
                        && panY + (knot.y + knot.size + 6) * scale > footY() - TREE_Y - 3;
                if (!covered) return;
            }
            return;
        }
        // The middle of the tree never leaves the board.
        float halfX = treeWidth * scale / 2, halfY = treeHeight * scale / 2;
        panX = Math.clamp(panX, 50 - halfX, TREE_W - 50 - halfX);
        panY = Math.clamp(panY, 30 - halfY, h - 30 - halfY);
    }
    private void zoom(int x, int y, boolean in) {
        float next = Math.clamp(in ? scale * 1.25f : scale / 1.25f, .4f, 2f);
        if (Math.abs(next - 1) < .06f) next = 1;
        float px = x - TREE_X, py = y - TREE_Y;
        panX = px - (px - panX) * next / scale;
        panY = py - (py - panY) * next / scale;
        scale = next;
        moved = true;
    }
    private Knot knotAt(int x, int y) {
        if (!overTree(x, y)) return null;
        float wx = (x + .5f - TREE_X - panX) / scale, wy = (y + .5f - TREE_Y - panY) / scale;
        for (var knot : knots)
            if (Math.abs(wx - knot.x) <= knot.size / 2f && wy >= knot.y && wy < knot.y + knot.size) return knot;
        return null;
    }
    /** Middle of an item of the tree in panel coordinates, or null while it is hidden. */
    public int[] spot(Item item) {
        for (var knot : knots) if (knot.icon.is(item) && knot.atom == null)
            return new int[]{Math.round(TREE_X + panX + knot.x * scale), Math.round(TREE_Y + panY + (knot.y + knot.size / 2f) * scale)};
        return null;
    }
    private void pick(int x, int y) {
        var knot = knotAt(x, y);
        if (knot == null || knot.atom != null) return;
        if (knot.ready() && !knot.root && !knot.feeds.isEmpty()) {
            if (!unfolded.remove(knot.icon.getItem())) unfolded.add(knot.icon.getItem());
            grown = null;
        }
        leaf = knot.stage == null ? knot.icon.getItem() : null;
        stageKind = knot.stage == null ? null : knot.stage.kind();
        stageOutput = knot.stage == null ? null : knot.stage.output();
    }
    private boolean lacking(CascadeReport.Part part) { return part.need() > part.have() + linked(part.item()); }
    private int tone(Knot knot) {
        var job = cascade() == null ? null : cascade().target();
        if (job != null && job.closed()) return job.cancelled() && knot.stage != null && !knot.ready() ? GOLD : GREEN;
        if (knot.stage != null) return knot.stage.phase() == CascadeReport.Phase.WAITING ? QUIET : tone(knot.stage.phase());
        if (knot.atom != null) return knot.atom.have() >= knot.atom.need() ? GREEN : GOLD;
        return knot.part == null ? knot.root ? QUIET : GREEN : lacking(knot.part) ? GOLD : GREEN;
    }
    private void tree(GuiGraphicsExtractor g, int mx, int my) {
        var over = knotAt(mx - leftPos, my - topPos);
        var picked = selectedStage();
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(leftPos + TREE_X + panX, topPos + TREE_Y + panY).scale(scale);
        for (var knot : knots) for (var kid : knot.kids) branch(g, knot, kid);
        for (var knot : knots) {
            boolean chosen = knot.stage != null ? leaf == null && knot.stage == picked
                    : leaf != null && knot.atom == null && knot.icon.is(leaf);
            boolean near = over != null && (over == knot || over.feeds.contains(knot) || knot.feeds.contains(over));
            knot(g, knot, chosen, near);
        }
        pose.popMatrix();
        if (over != null && !panning) g.setComponentTooltipForNextFrame(font, describe(over), mx, my);
    }
    /** Curved arrow to an item. Light runs up while a machine makes it. */
    private void branch(GuiGraphicsExtractor g, Knot knot, Knot kid) {
        int ink = tone(kid);
        float end = kid.y - 2;
        var line = Smooth.bend(knot.x, knot.y + knot.size + (knot.root ? .5f : 1), kid.x, end);
        if (ink == QUIET) Smooth.dashes(g, line, 1.1f, 2, 2.6f, ink);
        else {
            Smooth.glow(g, line, 7, Smooth.fade(ink, .28f));
            Smooth.line(g, line, 1.2f, ink);
        }
        Smooth.line(g, new float[]{kid.x - 2.8f, end - 3.2f, kid.x, end, kid.x + 2.8f, end - 3.2f}, 1.2f, ink);
        if (kid.stage == null || kid.stage.phase() != CascadeReport.Phase.RUNNING) return;
        for (int i = 0; i < 3; i++) {
            var at = Smooth.along(line, 1 - (clock() % 1800 / 1800f + i / 3f) % 1);
            Smooth.disc(g, at[0], at[1], 3, Smooth.fade(ink, .35f));
            Smooth.disc(g, at[0], at[1], 1.5f, 0xffe6fbff);
        }
    }
    /** Background of a card in the color of its state. */
    private static int shade(int ink) {
        return ink == GREEN ? 0xff1d3b2c : ink == CYAN ? 0xff173f50 : ink == GOLD ? 0xff4a3318 : 0xff232b42;
    }
    private void knot(GuiGraphicsExtractor g, Knot knot, boolean chosen, boolean near) {
        var pose = g.pose();
        int ink = tone(knot), size = knot.size;
        float x = knot.x - size/2f, y = knot.y, r = size * .22f;
        boolean made = knot.stage != null || knot.root;
        if (ink == CYAN || chosen) Smooth.round(g, x - 2.5f, y - 2.5f, size + 5, size + 5, r + 2.5f, Smooth.fade(ink, .22f));
        else Smooth.round(g, x + .6f, y + 1.6f, size, size, r, 0x8005070d);
        Smooth.frame(g, x, y, size, size, r, chosen ? 1.5f : .9f, near ? WHITE : ink, Smooth.lift(shade(ink)), shade(ink));
        if (knot.atom != null) {
            var symbol = ElementStock.SYMBOLS.get(knot.atom.symbol());
            Smooth.text(g, symbol, x + (size - Smooth.width(g, symbol, 1.1f)) / 2, y + 4, 1.1f, ink);
        } else {
            float icon = knot.root ? 22 : 16;
            pose.pushMatrix();
            pose.translate(knot.x - icon/2, y + (made ? knot.root ? 3 : 2.5f : 4)).scale(icon / 16);
            g.item(knot.icon, 0, 0);
            pose.popMatrix();
        }
        if (made) {
            float part = knot.ready() ? 1 : (float) knot.made / Math.max(1, knot.total);
            if (knot.stage != null && knot.stage.running() > 0)
                part += knot.stage.running() * knot.stage.progress() / 100f / Math.max(1, knot.total);
            progress(g, x + 4, y + size - 4.5f, size - 8, 1.8f, part, ink);
        }
        var count = made && !knot.ready() ? compact(knot.made) + "/" + compact(knot.total) : "×" + compact(knot.total);
        if (knot.label > 0) {
            Smooth.text(g, knot.icon.getHoverName().getString(), x + size + 4, y + size/2f - 8, .8f, knot.label - 3, WHITE, false);
            Smooth.text(g, count, x + size + 4, y + size/2f + 1, .8f, ink);
        } else if (knot.total > 1 || knot.atom != null) {
            float w = Smooth.width(g, count, .62f) + 4;
            Smooth.round(g, x + size - w + 3, y + size - 4, w, 7, 3.5f, ink);
            Smooth.text(g, count, x + size - w + 5, y + size - 3.1f, .62f, 0xff0d1322);
        }
        if (!folded(knot)) return;
        // A finished branch is folded under this mark.
        Smooth.disc(g, knot.x, y + size + 2, 4, 0xff10151f);
        Smooth.disc(g, knot.x, y + size + 2, 3.4f, ink);
        Smooth.line(g, new float[]{knot.x - 1.8f, y + size + 2, knot.x + 1.8f, y + size + 2}, .9f, 0xff0d1322);
        Smooth.line(g, new float[]{knot.x, y + size + .2f, knot.x, y + size + 3.8f}, .9f, 0xff0d1322);
    }
    private static void progress(GuiGraphicsExtractor g, float x, float y, float w, float h, float part, int ink) {
        Smooth.round(g, x, y, w, h, h/2, 0xff0b101c);
        if (part > 0) Smooth.round(g, x, y, Math.max(h, w * Math.min(1, part)), h, h/2, ink);
    }
    private List<Component> describe(Knot knot) {
        var lines = new ArrayList<Component>();
        int ink = tone(knot);
        if (knot.atom != null) {
            lines.add(msg("atom_have", ElementStock.SYMBOLS.get(knot.atom.symbol()), num(knot.atom.need()), num(knot.atom.have())).copy().withColor(ink));
            return lines;
        }
        lines.add(knot.icon.getHoverName());
        if (knot.stage != null) {
            lines.add(raw(num(knot.made) + " / " + num(knot.total) + " · ").copy().append(phase(knot.stage)).withColor(ink));
            lines.add(machineName(knot.stage).copy().withColor(DIM));
            for (var part : knot.stage.inputs())
                lines.add(raw(num(part.need()) + "× ").copy().append(new ItemStack(part.item()).getHoverName()).withColor(DIM));
            var matter = matter(cascade(), knot.stage);
            if (!matter.isEmpty()) lines.add(msg("supply_atoms", matter).copy().withColor(GREEN));
        }
        if (knot.part != null) {
            if (knot.part.used() > 0) lines.add(msg("part_used", num(knot.part.used())).copy().withColor(GREEN));
            if (knot.part.need() > 0) lines.add(msg("part_need", num(knot.part.need()), num(knot.part.have() + linked(knot.part.item()))).copy()
                    .withColor(lacking(knot.part) ? GOLD : DIM));
        }
        if (folded(knot)) lines.add(msg("unfold").copy().withColor(CYAN));
        return lines;
    }
    /** Card with the machine of the chosen item, what it makes and how far it is. */
    private void step(GuiGraphicsExtractor g, CascadeReport report, int mx, int my) {
        int x = FOOT_X, y = footY();
        Smooth.round(g, leftPos + x + 1, topPos + y + 2, FOOT_W, FOOT_H, 7, 0x8005070d);
        Smooth.frame(g, leftPos + x, topPos + y, FOOT_W, FOOT_H, 7, LINE, KEY);
        if (leaf != null) {
            var stack = new ItemStack(leaf);
            sprite(g, stack, x + 8, y + 7, 22);
            label(g, stack.getHoverName(), x + 37, y + 8, FOOT_W - 44, WHITE);
            for (var part : report.parts()) if (part.item() == leaf) {
                boolean lacking = lacking(part) && !report.target().closed();
                fitted(g, part.need() > 0 ? msg("part_need", num(part.need()), num(part.have() + linked(leaf))) : msg("part_used", num(part.used())),
                        x + 37, y + 20, FOOT_W - 44, .9f, lacking ? GOLD : GREEN);
            }
            return;
        }
        var step = selectedStage();
        if (step == null) {
            label(g, msg("cascade_wait"), x + 9, y + 14, FOOT_W - 18, DIM);
            return;
        }
        int ink = tone(step.phase());
        sprite(g, new ItemStack(step.machine()), x + 6, y + 7, 22);
        float ax = leftPos + x + 31, ay = topPos + y + 18;
        Smooth.line(g, new float[]{ax, ay, ax + 8, ay}, 1.2f, ink);
        Smooth.line(g, new float[]{ax + 5.3f, ay - 2.8f, ax + 8.3f, ay, ax + 5.3f, ay + 2.8f}, 1.2f, ink);
        g.item(product(step), leftPos + x + 42, topPos + y + 10);
        label(g, machineName(step), x + 64, y + 5, 98, WHITE);
        var made = num(step.made()) + "/" + num(step.total());
        int w = (int) Math.ceil(Smooth.width(g, made, .85f));
        fitted(g, step.phase() == CascadeReport.Phase.ABSENT ? msg("connect") : phase(step), x + 64, y + 16, 94 - w, .85f, ink);
        fitted(g, raw(made), x + 162 - w, y + 16, w + 2, .85f, ink);
        int part = step.phase() == CascadeReport.Phase.DONE ? 100 : step.phase() == CascadeReport.Phase.RUNNING ? step.progress() : 0;
        progress(g, leftPos + x + 64, topPos + y + 28, 98, 3, part / 100f, ink);
        var machine = node(step.pos());
        if (machine == null || !inside(mx, my, x, y, FOOT_W - 24, FOOT_H)) return;
        var lines = new ArrayList<Component>();
        lines.add(machineName(step));
        lines.add(machine.status().copy().withColor(machine.warning() ? GOLD : ink));
        lines.add((step.kind() == CascadeReport.Kind.CPU ? msg("fee", menu.fee()) : msg("burn", num(machine.draw()))).copy().withColor(GOLD));
        lines.add(msg("reserve_fe", num(machine.energy()), num(machine.capacity())).copy().withColor(DIM));
        if (machine.left() > 0) lines.add(msg("left", decimal(machine.left()/20d)).copy().withColor(CYAN));
        g.setComponentTooltipForNextFrame(font, lines, mx, my);
    }
    /** The bank has no ingredients to draw. It pays with atoms from its own stock. */
    private static String matter(CascadeReport report, CascadeReport.Stage step) {
        if (step.kind() != CascadeReport.Kind.BANK) return "";
        var cost = new StringBuilder();
        if (report.target().mode() == Mode.ATOMS) for (var atom : report.atoms())
            cost.append(cost.isEmpty() ? "" : "  ").append(atom.need()).append(' ').append(ElementStock.SYMBOLS.get(atom.symbol()));
        else for (var material : MatterMaterial.ARCHIVE) if (material.item() == step.output())
            material.units().forEach((symbol, units) ->
                    cost.append(cost.isEmpty() ? "" : "  ").append(units * step.total()).append(' ').append(symbol));
        return cost.toString();
    }
    private FactoryReport.Node node(BlockPos pos) {
        if (pos != null && menu.report() != null) for (var node : menu.report().nodes()) if (node.pos().equals(pos)) return node;
        return null;
    }

    // ---- Network ----

    private static final int HUB = 0, GRID = 1, STATION = 2, BANK = 3, UPGRADE = 4, PERIPHERAL = 5, REFINED = 6;
    private final Map<BlockPos, FactoryReport.Link> paths = new HashMap<>();
    private final Map<FactoryReport.Node, Component> deviceLabels = new java.util.IdentityHashMap<>();
    private int radioCount, cableCount;
    private int panelKind = -1;
    private int kind() {
        if (mesh) return GRID;
        if (refined) return REFINED;
        if (upgrade != null) return UPGRADE;
        if (current == null || current.pos().equals(menu.position)) return HUB;
        var path = paths.get(current.pos());
        if (path != null && (path.kind() == FactoryReport.Kind.WORKSTATION || path.kind() == FactoryReport.Kind.SUPPLY))
            return PERIPHERAL;
        return current.icon() == ModBlocks.ATOMIC_BANK.get().asItem() ? BANK : STATION;
    }
    private boolean radioLink(FactoryReport.Link path) {
        return path != null && path.parent().equals(menu.position) && switch (path.kind()) {
            case TERMINAL, WORKSTATION, SUPPLY -> true;
            default -> false;
        };
    }
    private Component connection(BlockPos pos) {
        var path = paths.get(pos);
        if (path == null) return raw("AE2 / ME");
        if (!radioLink(path)) return msg("link.cable");
        int distance = (int) Math.ceil(Math.sqrt(pos.distSqr(menu.position)));
        if (path.kind() == FactoryReport.Kind.TERMINAL) return msg("link.native", distance);
        return msg(distance <= MachineReceiver.NEAR ? "link.near" : "link.receiver", distance);
    }
    private void devices() {
        machines.clear();
        paths.clear();
        deviceLabels.clear();
        radioCount = cableCount = 0;
        current = null;
        upgrade = null;
        String filter = FactoryIndex.normalize(filters[NETWORK]);
        var pending = new java.util.LinkedHashMap<BlockPos, MachineBoosts.Entry>();
        for (var entry : lastUpgrades) pending.put(entry.pos(), entry);
        if (lastReport != null) {
            for (var path : lastReport.links()) {
                paths.put(path.pos(), path);
                switch (path.kind()) {
                    case TERMINAL, WORKSTATION, SUPPLY -> {
                        if (radioLink(path)) radioCount++;
                        else cableCount++;
                    }
                    case READER -> cableCount++;
                    default -> {}
                }
            }
            for (var node : lastReport.nodes()) {
                var entry = pending.get(node.pos());
                if (entry != null && node.icon() == entry.item()) {
                    pending.remove(node.pos());
                    addUpgrade(entry, filter);
                } else {
                    var path = paths.get(node.pos());
                    if (!node.warning() && radioLink(path) && path.kind() != FactoryReport.Kind.TERMINAL)
                        deviceLabels.put(node, connection(node.pos()));
                    if (node.pos().equals(target)) current = node;
                    if (key(node.icon()).contains(filter)) machines.add(node);
                }
                if (node == lastReport.nodes().getFirst() && menu.link() != null
                        && menu.link().state() != TerminalLink.State.ABSENT
                        && "ae2 me applied energistics".contains(filter)) machines.add(null);
                if (node == lastReport.nodes().getFirst() && menu.link() != null
                        && menu.link().refined().state() != TerminalLink.State.ABSENT
                        && "rs refined storage".contains(filter)) machines.add(RS);
            }
        }
        for (var entry : pending.values()) addUpgrade(entry, filter);
        if (current == null) target = null;
    }
    private void addUpgrade(MachineBoosts.Entry entry, String filter) {
        var pos = entry.pos();
        boolean warning = switch (entry.state()) {
            case POWER, BUSY, NO_LINK, PAUSED -> true;
            default -> false;
        };
        var line = Component.literal((1 << entry.tier()) + "×  ·  ").append(warning
                ? msg("upgrade." + entry.state().name().toLowerCase(Locale.ROOT)) : connection(pos));
        var node = new FactoryReport.Node(pos, entry.item(), line, 0, 0, 0, 0, 0, 0, 0, 0, warning);
        if (pos.equals(target)) {
            current = node;
            upgrade = entry;
        }
        if (key(entry.item()).contains(filter)) machines.add(node);
    }
    private void pick(FactoryReport.Node node) {
        mesh = node == null;
        refined = node == RS;
        target = mesh || refined ? null : node.pos();
        dirty = true;
        refresh();
        rebuildWidgets();
    }
    /** A machine that works for an order keeps its controls locked until the delivery. */
    private boolean booked(FactoryReport.Node node) {
        for (var entry : menu.report().stock()) if (entry.role() == FactoryReport.Role.RESERVED
                && menu.report().nodes().get(entry.node()).pos().equals(node.pos())) return true;
        return false;
    }
    private boolean controllable(FactoryReport.Node node) {
        if (node == null || menu.remote() || menu.report() == null || booked(node)) return false;
        for (var station : Station.values()) if (station.block().asItem() == node.icon()) return true;
        return false;
    }
    private boolean hasPanel() {
        if (current == null || menu.remote() || minecraft.level == null || !minecraft.level.hasChunkAt(current.pos())) return false;
        return controllable(current) || current.icon() == ModBlocks.ATOMIC_BANK.get().asItem()
                || current.icon() instanceof net.minecraft.world.item.BlockItem item
                && item.getBlock() instanceof br.com.quantumindustries.facility.ConsoleBlock;
    }
    private boolean canSelectCable() {
        return menu.link() != null && (menu.link().route().controller() || menu.link().route().cable() != null);
    }
    private boolean nativeMachine() {
        if (current == null || upgrade == null) return false;
        String mod = BuiltInRegistries.ITEM.getKey(current.icon()).getNamespace();
        return mod.equals("mekanism") || mod.equals("energizedpower");
    }
    private boolean accessibleMachine() {
        return nativeMachine() && !menu.remote() && minecraft.level != null && minecraft.level.hasChunkAt(current.pos())
                && upgrade.state() != MachineBoosts.State.NO_LINK && upgrade.state() != MachineBoosts.State.BUSY;
    }
    private void hardware(String label, Action action, int x, int width) {
        button(msg("hardware." + label), x, 242, width, () -> send(action, current.icon(), 1, current.pos()),
                this::accessibleMachine).setTooltip(Tooltip.create(msg("hardware." + label + "_tip")));
    }
    private void networkControls() {
        panelKind = kind();
        switch (panelKind) {
            case HUB -> {
                button(msg("run_all"), 177, 252, 70, () -> send(Action.RESUME, ModItems.QUANTUM_COMPUTER.get(), 1), () -> !menu.remote())
                        .setTooltip(Tooltip.create(msg("all_tip")));
                button(msg("pause_all"), 250, 252, 70, () -> send(Action.PAUSE, ModItems.QUANTUM_COMPUTER.get(), 1), () -> !menu.remote())
                        .setTooltip(Tooltip.create(msg("all_tip")));
                button(tr("central.open"), 323, 252, 78, () -> action(FACTORY), () -> true).setTooltip(Tooltip.create(msg("detail")));
            }
            case UPGRADE -> {
                if (nativeMachine()) {
                    hardware("speed", Action.INSTALL_SPEED, 182, 76);
                    hardware("energy", Action.INSTALL_ENERGY, 261, 65);
                    hardware("open", Action.OPEN_MACHINE, 329, 65);
                }
                for (int i = 0; i <= MachineBoosts.maxTier(current.icon()); i++) {
                    int tier = i;
                    control(raw((1 << tier) + "×"), 177 + 45 * tier, 185, 42, 20,
                            () -> send(Action.UPGRADE, current.icon(), tier, current.pos()),
                            () -> upgrade != null && upgrade.tier() == tier, () -> adjustable(tier))
                            .setTooltip(Tooltip.create(tier == 0 ? msg("upgrade.clear") : MachineBoosts.shaft(current.icon())
                                    ? msg(tier > MachineBoosts.SHAFT_TIER ? "upgrade.shaft_star" : "upgrade.shaft_tip", 1 << tier,
                                            MachineBoosts.cost(tier), MachineBoosts.heat(tier))
                                    : msg("upgrade.tip", 1 << tier, MachineBoosts.cost(tier), MachineBoosts.heat(tier))));
                }
            }
            case GRID -> {
                BooleanSupplier more = () -> menu.processors() < IndustrialController.MAX_CPUS
                        && menu.link() != null && menu.link().state() != TerminalLink.State.ABSENT;
                toggle("auto", 177, 178, 108, IndustrialController.AUTO);
                toggle("boost", 289, 178, 110, IndustrialController.CHANNELS);
                button(msg("cpu_none"), 263, 200, 20, () -> action(REMOVE_CPUS), menu::canReduce).setTooltip(Tooltip.create(msg("cpu_none_tip")));
                button(msg("cpu_less"), 286, 200, 20, () -> action(REMOVE_CPU), menu::canReduce).setTooltip(Tooltip.create(msg("socket_tip")));
                button(msg("cpu_more"), 309, 200, 20, () -> action(ADD_CPU), more).setTooltip(Tooltip.create(msg("socket_tip")));
                button(msg("max_cpu"), 332, 200, 67, () -> action(MAX_CPU), more).setTooltip(Tooltip.create(msg("socket_tip")));
                button(msg("cable_prev"), 353, 222, 21, () -> action(PREV_CABLE), this::canSelectCable).setTooltip(Tooltip.create(msg("cable_tip")));
                button(msg("cable_next"), 378, 222, 21, () -> action(NEXT_CABLE), this::canSelectCable).setTooltip(Tooltip.create(msg("cable_tip")));
            }
            case REFINED -> toggle("auto", 177, 178, 108, IndustrialController.AUTO);
            case PERIPHERAL -> {} // External inventory and table controls stay with their own mod.
            default -> {
                button(tr("bio.run"), 177, 252, 72, () -> send(Action.RESUME, current.icon(), 1, current.pos()), () -> controllable(current));
                button(tr("bio.pause"), 253, 252, 72, () -> send(Action.PAUSE, current.icon(), 1, current.pos()), () -> controllable(current));
                button(msg("panel"), 329, 252, 72, () -> send(Action.PANEL, current.icon(), 1, current.pos()), this::hasPanel);
            }
        }
    }
    private boolean networkClick(int i, int x, int y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (i >= 0 && i < machines.size()) {
            pick(machines.get(i));
            return true;
        }
        if (kind() == HUB && menu.report() != null) for (int n = 1; n < menu.report().nodes().size() && n <= 10; n++)
            if (x >= nodeX(n) && x < nodeX(n)+22 && y >= nodeY(n) && y < nodeY(n)+22) {
                filters[NETWORK] = "";
                pick(menu.report().nodes().get(n));
                return true;
            }
        return false;
    }
    /** Two columns of five on each side of the computer. */
    private static int nodeX(int n) { return n % 2 == 1 ? 184 : 370; }
    private static int nodeY(int n) { return 74 + (n-1)/2*26; }
    private ItemStack meIcon() { return networkIcon("ae2"); }
    private ItemStack networkIcon(String mod) {
        var item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(mod, "controller"));
        return new ItemStack(item == Items.AIR ? ModBlocks.DATA_BUS.get().asItem() : item);
    }
    private void network(GuiGraphicsExtractor g, int mx, int my) {
        panel(g, 7, 49, 156, 226);
        panel(g, 167, 49, 242, 226);
        int hovered = hit(mx-leftPos, my-topPos);
        scroll(g, 156, 75, 189);
        for (int i = offset; i < Math.min(offset+DEVICES, machines.size()); i++) {
            var n = machines.get(i);
            int y = 75 + 27*(i-offset);
            boolean chosen = n == null ? mesh : n == RS ? refined : !mesh && !refined && (current == null ? n.pos().equals(menu.position) : n == current);
            boolean warn = n != null && n.warning();
            plate(g, 12, y, 142, 25, chosen ? CYAN : hovered == i ? DIM : LINE, chosen ? TEAL : hovered == i ? HOVER : CANVAS);
            accent(g, 12, y, 25, warn ? GOLD : n == null ? online() ? VIOLET : LINE
                    : n == RS ? refinedOnline() ? BLUE : LINE : GREEN);
            g.item(n == null ? meIcon() : n == RS ? networkIcon("refinedstorage") : new ItemStack(n.icon()), leftPos+18, topPos+y+4);
            label(g, n == null ? raw("AE2 / ME") : n == RS ? raw("Refined Storage") : new ItemStack(n.icon()).getHoverName(), 38, y+3, 112, WHITE);
            var path = n == null || n == RS ? null : paths.get(n.pos());
            boolean linked = radioLink(path);
            var line = n == null ? linkLabel() : n == RS ? refinedLabel() : deviceLabels.getOrDefault(n, n.status());
            fitted(g, line, 38, y+13, 112, .8f, warn ? GOLD : n == null ? VIOLET : n == RS ? BLUE : linked ? CYAN : GREEN);
            if (n != null && n.capacity() > 0) {
                progress(g, leftPos + 38, topPos + y + 21, 112, 1.6f, (float) n.energy() / n.capacity(), GOLD);
            }
        }
        if (machines.isEmpty()) center(g, msg("no_results"), 14, 119, 138, DIM);
        switch (kind()) {
            case HUB -> map(g, mx, my);
            case GRID -> grid(g);
            case REFINED -> refined(g, mx, my);
            case UPGRADE -> upgradePanel(g);
            case PERIPHERAL -> peripheral(g, mx, my);
            default -> machine(g, mx, my);
        }
    }
    private void map(GuiGraphicsExtractor g, int mx, int my) {
        if (lastReport != null && (lastReport.flags() & FactoryReport.WIFI) != 0) {
            fitted(g, msg("link.count", radioCount, cableCount), 177, 58, 184, 1f, CYAN);
            g.item(new ItemStack(ModItems.WIRELESS_RECEIVER.get()), leftPos+383, topPos+53);
            g.item(new ItemStack(ModItems.WIRELESS_MODULE.get()), leftPos+364, topPos+53);
            if (inside(mx, my, 364, 53, 35, 16)) {
                var id = "item.quantumindustries.wireless_module.";
                g.setComponentTooltipForNextFrame(font, List.of(
                        Component.translatable(id + "near", MachineReceiver.NEAR),
                        Component.translatable(id + "range", MachineReceiver.RANGE),
                        Component.translatable("item.quantumindustries.wireless_receiver.usage")), mx, my);
            }
        } else label(g, tr("cpu.connected", menu.devices(), menu.cables()), 177, 58, 222, WHITE);
        plate(g, 176, 70, 224, 137, LINE, NIGHT);
        for (int x = 184; x < 398; x += 12) for (int y = 78; y < 204; y += 12) box(g, x, y, 1, 1, LINE);
        var nodes = menu.report() == null ? List.<FactoryReport.Node>of() : menu.report().nodes();
        int count = Math.min(10, nodes.size()-1);
        for (int n = 1; n <= count; n++) {
            var node = nodes.get(n);
            boolean left = n % 2 == 1;
            int x = nodeX(n), y = nodeY(n), ink = node.warning() ? GOLD : CYAN, wire = node.warning() ? 0xff8a6636 : DEEP;
            int branch = left ? 226 : 350, mid = y+10;
            box(g, left ? branch : 312, 137, 40, 2, DEEP);
            box(g, branch, Math.min(137, mid), 2, Math.abs(137-mid)+2, DEEP);
            if (radioLink(paths.get(node.pos()))) {
                for (int d = 0; d < 20; d += 5) box(g, (left ? x+22 : branch)+d, mid, 3, 2, CYAN);
            } else box(g, left ? x+22 : branch, mid, left ? branch-x-22 : x-branch, 2, wire);
            plate(g, branch-2, mid-2, 6, 6, NIGHT, ink);
            boolean over = inside(mx, my, x, y, 22, 22);
            plate(g, x, y, 22, 22, over ? WHITE : node.warning() ? GOLD : LINE, over ? HOVER : SLOT);
            box(g, left ? x+20 : x, y+7, 2, 8, ink);
            g.item(new ItemStack(node.icon()), leftPos+x+3, topPos+y+3);
            if (over) g.setTooltipForNextFrame(new ItemStack(node.icon()).getHoverName().copy().append(" · ").append(node.status()), mx, my);
            if (working() && node.progress() > 0 && !node.warning()) {
                int length = 20 + Math.abs(137-mid) + 38, d = (int) ((clock()/12 + n*37L) % length), from = left ? x+22 : x;
                int px = d < 20 ? from + (left ? d : -d) : d < 20 + Math.abs(137-mid) ? branch : branch + (left ? 1 : -1)*(d-20-Math.abs(137-mid));
                int py = d < 20 ? mid : d < 20 + Math.abs(137-mid) ? mid + Integer.signum(137-mid)*(d-20) : 137;
                box(g, px-1, py-1, 4, 4, WHITE);
            }
        }
        if (nodes.size() > 11) label(g, raw("+" + (nodes.size()-11)), 280, 192, 34, DIM);
        boolean both = online() && refinedOnline();
        if (online()) {
            int x = both ? 253 : 265, w = both ? 34 : 46;
            box(g, both ? 270 : 287, 98, 2, 20, VIOLET);
            plate(g, x, 80, w, 18, VIOLET, 0xff33284a);
            center(g, raw("AE2"), x, 85, w, VIOLET);
        }
        if (refinedOnline()) {
            int x = both ? 289 : 265, w = both ? 34 : 46;
            box(g, both ? 305 : 287, 98, 2, 20, BLUE);
            plate(g, x, 80, w, 18, BLUE, 0xff24304f);
            center(g, raw("RS"), x, 85, w, BLUE);
        }
        // Accelerated groups stay on the local channels, so the orbital supply is not in use.
        if (menu.remoteFlights() > 0) {
            center(g, msg("parallel", menu.inFlight(), menu.remoteFlights()), 231, 170, 116, CYAN);
            center(g, msg("orbital_cost", num((long) menu.remoteFlights()*OrbitalGrid.POWER), menu.orbitalGas()), 231, 181, 116, DIM);
        } else if (menu.orbitalLanes() != -1) center(g, menu.orbitalLanes() == -2 ? msg("sleep")
                : menu.orbitalLanes() == 0 ? msg("orbit_offline") : msg("orbit", menu.orbitalLanes()), 231, 170, 116, menu.orbitalLanes() == 0 ? GOLD : CYAN);
        for (int i=0; i<6; i++) {
            int pin = i*7;
            box(g, 258, 119+pin, 60, 3, i==2 || i==3 ? CYAN : COPPER);
            box(g, 269+pin, 109, 3, 57, COPPER);
        }
        plate(g, 261, 112, 54, 52, LINE, NIGHT);
        plate(g, 263, 114, 50, 48, working() ? CYAN : DEEP, SLOT);
        sprite(g, new ItemStack(ModItems.QUANTUM_COMPUTER.get()), 268, 118, 40);
        box(g, 300, 213, 1, 20, LINE);
        label(g, msg("tank", menu.nitrogen()), 177, 213, 120, CYAN);
        segments(g, 177, 224, 120, 9, menu.nitrogen(), 1000, CYAN);
        label(g, tr("cpu.fee", menu.fee()), 306, 213, 94, DIM);
        label(g, tr("cpu.count", num(menu.delivered()), num(menu.operations())), 177, 238, 222, DIM);
        label(g, menu.banks() == 0 ? tr("cpu.no_bank") : tr("cpu.banks", menu.banks()), 306, 225, 94, menu.banks() == 0 ? FAINT : DIM);
    }
    private void grid(GuiGraphicsExtractor g) {
        var link = menu.link();
        label(g, raw("AE2  /  ME"), 177, 58, 100, VIOLET);
        lamp(g, 290, 59, online() ? GREEN : LINE, false);
        label(g, linkLabel(), 300, 58, 98, WHITE);
        plate(g, 176, 72, 224, 82, LINE, CANVAS);
        if (online()) {
            label(g, link.partial() ? msg("partial") : msg("items", num(link.stock().size())), 183, 79, 104, link.partial() ? GOLD : DIM);
            right(g, msg("bytes", num(link.bytes())), 290, 79, 104, DIM);
            label(g, msg("channels", link.channelLimit() > 0
                    ? link.channels() + " / " + (link.channelLimit() == Integer.MAX_VALUE ? "∞" : link.channelLimit()) : link.channels()), 183, 94, 210, WHITE);
            segments(g, 183, 105, 210, 9, link.channels(), Math.max(1, link.channelLimit()), CYAN);
            label(g, msg("cpus", link.busy(), link.cpus()), 183, 122, 210, WHITE);
            segments(g, 183, 133, 210, 9, link.busy(), Math.max(1, link.cpus()), VIOLET);
        } else {
            center(g, msg("me_tip"), 183, 100, 210, DIM);
            center(g, msg("me_power"), 183, 114, 210, DIM);
        }
        var state = IndustrialController.Status.values()[menu.industrialStatus()];
        int tone = state == IndustrialController.Status.ONLINE ? GREEN : state == IndustrialController.Status.OFF ? LINE : GOLD;
        lamp(g, 178, 163, tone, false);
        label(g, msg("boost." + state.name().toLowerCase(Locale.ROOT)), 188, 162, 108, tone == LINE ? DIM : tone);
        right(g, msg("cost", menu.mePower(), menu.paid()), 300, 162, 98, DIM);
        label(g, raw("+" + menu.processors() + " CPU"), 178, 205, 80, menu.processors() > 0 ? CYAN : DIM);
        if (!canSelectCable()) label(g, msg("grid_scope"), 178, 227, 170, DIM);
        else {
            var route = link.route();
            label(g, route.cable() == null ? msg("choose_cable") : msg("cable_scope", route.cable().toShortString()), 178, 227, 170, VIOLET);
            if (route.cable() != null) label(g, route.capacity() > 0 ? msg("channels", route.used() + " / "
                    + (route.capacity() == Integer.MAX_VALUE ? "∞" : route.capacity())) : msg("boost.cable"), 178, 243, 220, WHITE);
        }
        if ((menu.policy() & IndustrialController.AUTO) != 0) label(g, msg("auto_count", num(menu.autoSupplied())), 178, 259, 220, DIM);
    }
    /** Refined Storage only lends its items. It has no virtual CPUs or channels to extend. */
    private void refined(GuiGraphicsExtractor g, int mx, int my) {
        label(g, raw("Refined Storage"), 177, 58, 110, BLUE);
        lamp(g, 290, 59, refinedOnline() ? GREEN : LINE, false);
        label(g, refinedLabel(), 300, 58, 98, WHITE);
        plate(g, 176, 72, 224, 98, LINE, CANVAS);
        if (refinedOnline()) {
            var link = menu.link().refined();
            label(g, link.partial() ? msg("partial") : msg("items", num(link.stock().size())), 183, 79, 210, link.partial() ? GOLD : DIM);
            var top = link.stock().entrySet().stream().sorted(Map.Entry.<Item, Long>comparingByValue().reversed()
                    .thenComparing(entry -> key(entry.getKey()))).limit(33).toList();
            for (int i = 0; i < top.size(); i++) {
                int x = 184 + i%11*19, y = 94 + i/11*24;
                var stack = new ItemStack(top.get(i).getKey());
                g.item(stack, leftPos+x, topPos+y);
                badge(g, raw(compact(top.get(i).getValue())), x, y, WHITE);
                if (inside(mx, my, x, y, 17, 17)) g.setComponentTooltipForNextFrame(font, List.of(stack.getHoverName(),
                        msg("available_count", num(top.get(i).getValue())).copy().withColor(BLUE)), mx, my);
            }
        } else {
            center(g, msg("rs_tip"), 183, 108, 210, DIM);
            center(g, msg("rs_place"), 183, 122, 210, DIM);
        }
        if ((menu.policy() & IndustrialController.AUTO) != 0) label(g, msg("auto_count", num(menu.autoSupplied())), 178, 205, 220, DIM);
    }
    private boolean adjustable(int tier) {
        if (upgrade == null || menu.remote() || upgrade.tier() == tier) return false;
        if (tier == 0) return true;
        if (tier > MachineBoosts.available(upgrade.item(), menu.orbitalLanes() > 0)) return false;
        if (upgrade.state() == MachineBoosts.State.NO_LINK || upgrade.state() == MachineBoosts.State.BUSY) return false;
        return upgrade.tier() != 0 || lastUpgrades.stream().filter(e -> e.tier() > 0).count() < MachineBoosts.LIMIT;
    }
    private void upgradePanel(GuiGraphicsExtractor g) {
        int tier = upgrade.tier();
        boolean live = upgrade.state() == MachineBoosts.State.WORKING;
        boolean paid = live || upgrade.state() == MachineBoosts.State.READY;
        int tone = current.warning() ? GOLD : live ? GREEN : tier > 0 ? CYAN : DIM;
        var stack = new ItemStack(current.icon());
        label(g, stack.getHoverName(), 177, 58, 222, WHITE);
        label(g, raw(current.pos().toShortString()), 177, 71, 92, DIM);
        lamp(g, 272, 72, tone, live);
        label(g, msg("upgrade." + upgrade.state().name().toLowerCase(Locale.ROOT)), 282, 71, 118, tone);
        stage(g, 177, 86, 76, 76, tone);
        sprite(g, stack, 185, 89, 60);
        boolean shaft = MachineBoosts.shaft(current.icon());
        label(g, shaft ? new ItemStack(ModItems.ROTATION_GOVERNOR.get()).getHoverName() : msg("upgrade.name"), 263, 89, 135, CYAN);
        label(g, msg("upgrade.speed"), 263, 106, shaft ? 58 : 98, DIM);
        if (shaft) right(g, raw(num(upgrade.rpm()) + " RPM"), 321, 106, 77, live ? GREEN : WHITE);
        else right(g, raw((1 << tier) + "×"), 360, 106, 38, WHITE);
        for (int i = 0; i <= MachineBoosts.maxTier(current.icon()); i++)
            box(g, 263 + 27*i, 118, 24, 5, i > tier ? LINE : paid ? CYAN : tone);
        label(g, msg("upgrade.draw"), 263, 132, 79, DIM);
        right(g, raw((paid ? upgrade.draw() : 0) + " FE/t"), 343, 132, 55, GOLD);
        label(g, msg("upgrade.heat"), 263, 146, 100, DIM);
        right(g, raw("+" + (paid ? MachineBoosts.heat(tier) : 0)), 366, 146, 32, COPPER);
        label(g, msg(shaft ? "upgrade.shaft_select" : "upgrade.select"), 177, 172, 219, WHITE);
        plate(g, 177, 213, 222, 54, LINE, CANVAS);
        if (nativeMachine()) {
            label(g, msg("hardware.title"), 184, 220, 208, CYAN);
            fitted(g, msg("hardware.stock"), 184, 231, 208, .85f, DIM);
            return;
        }
        var mod = BuiltInRegistries.ITEM.getKey(current.icon()).getNamespace();
        label(g, msg("upgrade." + mod), 184, 221, 208, mod.equals("occultism") ? VIOLET : CYAN);
        fitted(g, msg(shaft ? "upgrade.shaft_work" : "upgrade.reserve"), 184, 236, 208, .9f, DIM);
        var route = upgrade.state() == MachineBoosts.State.NO_LINK ? msg("upgrade.no_link") : connection(current.pos());
        fitted(g, route, 184, 249, 208, .9f, radioLink(paths.get(current.pos())) ? CYAN : DIM);
    }
    private void peripheral(GuiGraphicsExtractor g, int mx, int my) {
        var path = paths.get(current.pos());
        boolean supply = path.kind() == FactoryReport.Kind.SUPPLY;
        boolean radio = radioLink(path);
        int tone = radio ? CYAN : COPPER;
        var stack = new ItemStack(current.icon());
        label(g, stack.getHoverName(), 177, 58, 222, WHITE);
        label(g, raw(current.pos().toShortString()), 177, 71, 94, DIM);
        lamp(g, 272, 72, GREEN, false);
        fitted(g, current.status(), 282, 71, 118, .85f, GREEN);
        stage(g, 177, 86, 76, 76, tone);
        sprite(g, stack, 185, 89, 60);
        label(g, msg(supply ? "link.supply" : "link.station"), 263, 91, 135, WHITE);
        fitted(g, connection(current.pos()), 263, 108, 135, .9f, tone);
        var icon = radio ? current.pos().distSqr(menu.position) <= MachineReceiver.NEAR
                ? ModItems.WIRELESS_MODULE.get() : ModItems.WIRELESS_RECEIVER.get() : ModBlocks.DATA_BUS.get().asItem();
        g.item(new ItemStack(icon), leftPos+263, topPos+128);
        for (int d=0; d<7; d++) box(g, 284+d*8, 135, radio ? 4 : 8, 2, tone);
        g.item(new ItemStack(ModItems.QUANTUM_COMPUTER.get()), leftPos+344, topPos+128);
        if (inside(mx, my, 263, 128, 16, 16)) g.setTooltipForNextFrame(new ItemStack(icon).getHoverName(), mx, my);
        if (supply) {
            label(g, msg("link.contents"), 177, 172, 222, DIM);
            int i = 0;
            for (var lot : lastReport.stock()) {
                if (lastReport.nodes().get(lot.node()) != current || i >= 27) continue;
                int x = 178 + 24*(i%9), y = 185 + 26*(i/9);
                boolean over = inside(mx, my, x, y, 23, 25);
                plate(g, x, y, 23, 25, over ? WHITE : LINE, SLOT);
                g.item(new ItemStack(lot.item()), leftPos+x+3, topPos+y+1);
                fitted(g, raw(compact(lot.amount())), x+3, y+17, 18, .72f, WHITE);
                if (over) g.setTooltipForNextFrame(new ItemStack(lot.item()).getHoverName(), mx, my);
                i++;
            }
            if (i == 0) center(g, msg("machine_empty"), 182, 208, 210, FAINT);
        } else {
            plate(g, 177, 180, 222, 70, LINE, CANVAS);
            fitted(g, msg("link.connected"), 184, 193, 208, .95f, tone);
            fitted(g, msg("link.native_panel"), 184, 211, 208, .9f, DIM);
            fitted(g, msg("link.power"), 184, 228, 208, .9f, DIM);
        }
    }
    private void machine(GuiGraphicsExtractor g, int mx, int my) {
        var n = current;
        int tone = n.warning() ? GOLD : GREEN;
        label(g, new ItemStack(n.icon()).getHoverName(), 177, 58, 219, WHITE);
        label(g, raw(n.pos().toShortString()), 177, 70, 90, DIM);
        lamp(g, 270, 71, tone, n.progress() > 0 && !n.warning());
        label(g, n.status(), 280, 70, 118, tone);
        if (kind() == BANK) atoms(g, n, mx, my);
        else {
            stage(g, 176, 83, 84, 92, tone);
            sprite(g, new ItemStack(n.icon()), 182, 91, 72);
            label(g, msg("progress"), 268, 86, 90, DIM);
            right(g, raw(n.progress() + "%"), 368, 86, 30, CYAN);
            segments(g, 268, 97, 130, 10, n.progress(), 100, CYAN);
            label(g, raw(num(n.energy()) + " / " + num(n.capacity()) + " FE"), 268, 116, 130, GOLD);
            segments(g, 268, 127, 130, 10, n.energy(), n.capacity(), GOLD);
            label(g, msg("burn_now", num(n.draw())), 268, 146, 130, n.draw() > 0 ? GOLD : FAINT);
            label(g, n.left() > 0 ? msg("left_now", decimal(n.left()/20d)) : msg("no_job"), 268, 160, 130, n.left() > 0 ? CYAN : FAINT);
        }
        plate(g, 176, 197, 222, 49, LINE, CANVAS);
        int x = 182;
        for (var entry : menu.report().stock()) {
            if (menu.report().nodes().get(entry.node()) != n || x > 370) continue;
            boolean over = inside(mx, my, x, 200, 23, 32);
            plate(g, x, 200, 23, 22, over ? WHITE : LINE, SLOT);
            g.item(new ItemStack(entry.item()), leftPos+x+3, topPos+203);
            center(g, raw(compact(entry.amount())), x, 224, 23, WHITE);
            if (over) g.setTooltipForNextFrame(entry.role().text().copy().append(" · ").append(new ItemStack(entry.item()).getHoverName()), mx, my);
            x += 27;
        }
        if (x == 182) center(g, msg("machine_empty"), 182, 209, 210, FAINT);
        boolean wireless = radioLink(paths.get(n.pos()));
        var note = booked(n) ? msg("booked") : menu.remote() ? msg("on_site") : wireless ? connection(n.pos())
                : msg(controllable(n) ? "permission" : "readonly");
        fitted(g, note, 182, 236, 210, .85f, wireless ? CYAN : DIM);
        if (kind() != BANK) label(g, msg("role"), 177, 183, 220, DIM);
    }
    private void atoms(GuiGraphicsExtractor g, FactoryReport.Node n, int mx, int my) {
        FactoryReport.Bank bank = null;
        for (var entry : menu.report().banks()) if (menu.report().nodes().get(entry.node()) == n) bank = entry;
        if (bank == null) return;
        for (int i = 0; i < ElementStock.SYMBOLS.size(); i++) {
            int x = 176 + i%6*37, y = 84 + i/6*24, value = bank.balance().get(i);
            boolean over = inside(mx, my, x, y, 36, 22);
            plate(g, x, y, 36, 22, over ? WHITE : value > 0 ? DEEP : LINE, value > 0 ? TEAL : CANVAS);
            fitted(g, raw(ElementStock.SYMBOLS.get(i)), x+4, y+3, 14, .9f, value > 0 ? CYAN : FAINT);
            right(g, raw(compact(value)), x+16, y+3, 16, value > 0 ? WHITE : FAINT);
            box(g, x+4, y+15, 28, 3, NIGHT);
            box(g, x+4, y+15, (int) Math.clamp(value*28L/ElementStock.LIMIT, value > 0 ? 1 : 0, 28), 3, GREEN);
            if (over) g.setTooltipForNextFrame(raw(ElementStock.SYMBOLS.get(i) + "  " + num(value) + " / " + num(ElementStock.LIMIT)), mx, my);
        }
        label(g, raw(num(n.energy()) + " / " + num(n.capacity()) + " FE"), 177, 183, 100, GOLD);
        for (int i = 0; i < MatterMaterial.ARCHIVE.size(); i++) if ((bank.designs() & 1 << i) != 0) {
            var sample = MatterMaterial.ARCHIVE.get(i).sample();
            g.item(sample, leftPos+284+19*i, topPos+179);
            if (inside(mx, my, 284+19*i, 179, 17, 17)) g.setTooltipForNextFrame(tr("cpu.known", sample.getHoverName()), mx, my);
        }
    }

    // ---- Measured advice ----

    private final Button[] plans = new Button[InsightReport.TIPS];
    private List<InsightReport.Advice> advice() { return menu.insight() == null ? List.of() : menu.insight().advice(); }
    private void assistControls() {
        for (int i = 0; i < plans.length; i++) {
            int n = i;
            plans[i] = control(raw(""), 189, 71+34*i, 50, 17, () -> follow(n), () -> false, () -> n < advice().size());
        }
        for (int i = 0; i < 3; i++) {
            int n = i;
            control(msg("chart." + i), 254+50*i, 54, 49, 17, () -> chart = n, () -> chart == n, () -> true);
        }
    }
    /** The word on the button says exactly which of the player's own actions it starts. */
    private static String deed(InsightReport.Tip tip) {
        return switch (tip) {
            case SUPPLY -> "fetch";
            case CRAFT, ATOMS, BUILD, ANOTHER, FIND, LOW, MORE_ATOMS -> "make";
            case RESERVE -> "keep";
            case QUANTUM -> "enable";
            case RESUME -> "resume";
            case IDLE -> "split";
            case GOOD -> "";
            default -> "see";
        };
    }
    private void follow(int i) {
        if (i >= advice().size()) return;
        var tip = advice().get(i);
        switch (tip.tip()) {
            case SUPPLY -> send(Action.SUPPLY, tip.item(), 1);
            case RESERVE -> send(Action.RESERVE, tip.item(), Math.clamp(tip.value(), 1, menu.maxOrder()));
            case QUANTUM -> action(ACCELERATE);
            case RESUME -> action(RESUME);
            case CRAFT, ATOMS, IDLE -> craft(tip.item(), tip.value());
            case BUILD, ANOTHER, FIND, LOW, MORE_ATOMS -> {
                if (has(tip.item(), CatalogReport.CRAFT | CatalogReport.ATOMS)) craft(tip.item(), 1);
                else {
                    filters[STOCK] = new ItemStack(tip.item()).getHoverName().getString();
                    view = ALL;
                    show(STOCK);
                }
            }
            case SHELF, SPACE, TRAY -> {
                filters[STOCK] = "";
                view = STORED;
                show(STOCK);
            }
            default -> {
                mesh = refined = false;
                target = null;
                if (menu.report() != null) for (var node : menu.report().nodes()) if (node.icon() == tip.item()) target = node.pos();
                filters[NETWORK] = "";
                show(NETWORK);
            }
        }
    }
    private void assist(GuiGraphicsExtractor g, int mx, int my) {
        panel(g, 7, 49, 238, 226);
        panel(g, 249, 49, 160, 226);
        label(g, msg("improve"), 13, 54, 130, WHITE);
        var report = menu.insight();
        if (report != null) right(g, msg("measured", decimal(report.ticks()/1200d)), 146, 54, 92, DIM);
        var tips = advice();
        for (int i = 0; i < plans.length; i++) {
            boolean usable = i < tips.size() && !deed(tips.get(i).tip()).isEmpty();
            plans[i].visible = usable;
            if (usable) plans[i].setMessage(msg("do." + deed(tips.get(i).tip())));
            if (i >= tips.size()) continue;
            var tip = tips.get(i);
            int y = 64 + 34*i, ink = tip.tip() == InsightReport.Tip.GOOD ? GREEN : tip.urgent() ? GOLD : CYAN;
            String key = "tip." + tip.tip().name().toLowerCase(Locale.ROOT);
            var name = new ItemStack(tip.item()).getHoverName();
            plate(g, 12, y, 230, 32, tip.urgent() ? 0xff8a6636 : LINE, CANVAS);
            accent(g, 12, y, 32, ink);
            sprite(g, new ItemStack(tip.item()), 18, y+6, 20);
            int room = usable ? 142 : 196;
            var why = font.getSplitter().splitLines(msg(key + ".why", name, num(tip.value())).getString(), (int) (room/.75f), Style.EMPTY);
            boolean tall = why.size() > 1;
            fitted(g, msg(key, name, num(tip.value())), 43, tall ? y+4 : y+6, room, .95f, ink == CYAN ? WHITE : ink);
            for (int n = 0; n < Math.min(2, why.size()); n++)
                fitted(g, raw(why.get(n).getString()), 43, (tall ? y+15 : y+18) + 8*n, room, .75f, DIM);
            if (inside(mx, my, 12, y, 176, 32)) g.setComponentTooltipForNextFrame(font, List.of(
                    msg(key, name, num(tip.value())), msg(key + ".why", name, num(tip.value())).copy().withColor(DIM)), mx, my);
        }
        if (report == null) {
            center(g, msg("waiting"), 14, 130, 224, DIM);
            return;
        }
        if (tips.size() <= 3) insightDial(g, report, Math.max(103, 68 + tips.size()*34));
        switch (chart) {
            case 0 -> {
                long top = report.stations().stream().mapToLong(InsightReport.Work::energy).max().orElse(0);
                for (int i = 0; i < Math.min(8, report.stations().size()); i++) {
                    var work = report.stations().get(i);
                    line(g, i, new ItemStack(work.item()), new ItemStack(work.item()).getHoverName(), num(work.energy()) + " FE",
                            work.energy(), top, i == 0 ? GOLD : CYAN);
                    if (inside(mx, my, 254, 78+24*i, 150, 22)) g.setComponentTooltipForNextFrame(font, List.of(
                            new ItemStack(work.item()).getHoverName(), msg("work", num(work.batches()),
                            decimal(work.ticks()/20d), num(work.energy()))), mx, my);
                }
                if (report.stations().isEmpty()) center(g, msg("no_data"), 254, 160, 150, DIM);
            }
            case 1 -> {
                var spent = report.items().stream().filter(flow -> flow.used() > 0).toList();
                long top = spent.isEmpty() ? 0 : spent.getFirst().used();
                int most = Math.min(spent.size() > 7 ? 4 : 7, spent.size()), least = Math.min(3, spent.size()-most);
                for (int i = 0; i < most + least; i++) {
                    boolean low = i >= most;
                    var flow = spent.get(low ? spent.size() - (most+least-i) : i);
                    int row = low ? i+1 : i;
                    line(g, row, new ItemStack(flow.item()), new ItemStack(flow.item()).getHoverName(), num(flow.used()),
                            flow.used(), top, low ? GREEN : GOLD);
                    if (inside(mx, my, 254, 78+24*row, 150, 22)) g.setComponentTooltipForNextFrame(font, List.of(
                            new ItemStack(flow.item()).getHoverName(), msg("flow", num(flow.used()), num(flow.made())),
                            msg("have", num(flow.have())), msg("missed", num(flow.missed()))), mx, my);
                }
                if (least > 0) center(g, msg("least"), 254, 78+24*most+8, 150, GREEN);
                if (spent.isEmpty()) center(g, msg("no_data"), 254, 160, 150, DIM);
            }
            default -> {
                for (int i = 0; i < Math.min(8, report.waits().size()); i++) {
                    var wait = report.waits().get(i);
                    line(g, i, ItemStack.EMPTY, wait.code().text(), Math.round(100d*wait.ticks()/Math.max(1, report.ticks())) + "%",
                            wait.ticks(), Math.max(1, report.ticks()), GOLD);
                }
                if (report.waits().isEmpty()) {
                    plate(g, 254, 78, 150, 188, LINE, CANVAS);
                    if (report.ticks() > 0) {
                        plate(g, 316, 148, 26, 26, GREEN, NIGHT);
                        Smooth.line(g, new float[]{leftPos + 322.5f, topPos + 161.5f, leftPos + 327, topPos + 166, leftPos + 335.5f, topPos + 156.5f}, 1.8f, GREEN);
                        center(g, msg("no_wait"), 258, 182, 142, WHITE);
                    } else center(g, msg("no_data"), 258, 165, 142, DIM);
                }
            }
        }
    }
    private void ring(GuiGraphicsExtractor g, int x, int y, float part, int ink) {
        int n = Math.max(2, Math.round(64 * part) + 1);
        var p = new float[2 * n];
        for (int i = 0; i < n; i++) {
            double turn = 2 * Math.PI * part * (i == n - 1 && part == 1 ? 0 : i / (double) (n - 1));
            p[2*i] = leftPos + x + 32 * (float) Math.sin(turn);
            p[2*i + 1] = topPos + y - 32 * (float) Math.cos(turn);
        }
        if (ink != LINE) Smooth.glow(g, p, 12, Smooth.fade(ink, .3f));
        Smooth.line(g, p, 4, ink);
    }
    /** Show how dominant the first entry is. Waiting time uses the entire observation window. */
    private void insightDial(GuiGraphicsExtractor g, InsightReport report, int y) {
        long total, peak;
        Component subject;
        Item icon;
        int color;
        if (chart == 0) {
            total = report.stations().stream().mapToLong(InsightReport.Work::energy).sum();
            var first = report.stations().isEmpty() ? null : report.stations().getFirst();
            peak = first == null ? 0 : first.energy();
            icon = first == null ? Items.AIR : first.item();
            subject = new ItemStack(icon).getHoverName();
            color = GOLD;
        } else if (chart == 1) {
            total = report.items().stream().mapToLong(InsightReport.Flow::used).sum();
            var first = report.items().isEmpty() ? null : report.items().getFirst();
            peak = first == null ? 0 : first.used();
            icon = first == null ? Items.AIR : first.item();
            subject = new ItemStack(icon).getHoverName();
            color = CYAN;
        } else {
            total = report.ticks();
            peak = report.waits().stream().mapToLong(InsightReport.Wait::ticks).sum();
            icon = Items.CLOCK;
            subject = msg("wait_total");
            color = peak == 0 ? GREEN : GOLD;
        }
        int h = 269-y, mid = y + (h >= 145 ? 62 : h/2);
        plate(g, 12, y, 228, h, LINE, NIGHT);
        int pct = total > 0 ? Math.clamp(Math.round(100d*peak/total), 0, 100) : 0;
        ring(g, 60, mid, 1, LINE);
        if (pct > 0) ring(g, 60, mid, pct / 100f, color);
        if (total > 0 && icon != Items.AIR) {
            sprite(g, new ItemStack(icon), 49, mid-18, 24);
            center(g, raw(pct+"%"), 39, mid+10, 43, color);
        } else icon(ASSIST).draw(g, leftPos + 55, topPos + mid - 5, DIM);
        label(g, msg("share."+chart), 105, mid-34, 126, color);
        label(g, total == 0 ? msg("no_results") : subject, 105, mid-20, 126, WHITE);
        String amount = chart == 2 ? decimal(peak/20d)+" s" : num(peak) + (chart == 0 ? " FE" : "");
        if (total > 0) label(g, raw(amount), 105, mid-7, 126, color);
        box(g, 105, mid+7, 124, 1, LINE);
        var sum = chart == 2 ? decimal(total/20d)+" s" : num(total) + (chart == 0 ? " FE" : "");
        label(g, msg("sum."+chart, sum), 105, mid+17, 127, DIM);
        if (h >= 145) {
            int bottom = y+h-35;
            plate(g, 17, bottom, 218, 30, LINE, SLOT);
            icon(NETWORK).draw(g, leftPos + 25, topPos + bottom + 10, CYAN);
            fitted(g, tr("cpu.connected",menu.devices(),menu.cables()),44,bottom+5,184,.9f,WHITE);
            fitted(g, tr("cpu.count",num(menu.delivered()),num(menu.operations())),44,bottom+17,184,.85f,DIM);
        }
    }

    /** Long names end in dots before they become too small to read. Every such row spells the name out on hover. */
    private void line(GuiGraphicsExtractor g, int row, ItemStack icon, Component name, String value, long amount, long top, int ink) {
        int y = 78 + 24*row, x = icon.isEmpty() ? 256 : 274;
        if (row%2 == 0) box(g,253,y-2,152,23,CANVAS);
        if (!icon.isEmpty()) {
            plate(g,254,y,18,18,LINE,NIGHT);
            g.item(icon, leftPos+255, topPos+y+1);
        }
        fitted(g, name, x, y+3, 402-x-44, .85f, WHITE);
        right(g, raw(value), 360, y+3, 43, ink);
        progress(g, leftPos + x, topPos + y + 15, 402 - x, 3, top <= 0 ? 0 : (float) amount / top, ink);
    }

    private void header(GuiGraphicsExtractor g, int mx, int my) {
        var name = new ItemStack(ModItems.QUANTUM_COMPUTER.get()).getHoverName();
        Smooth.round(g, leftPos + windowX() + 1, topPos + windowTop() - TOP + 2, windowRight() - windowX(), windowEnd() - windowTop() + TOP, 9, 0x6005070d);
        Smooth.frame(g, leftPos + windowX(), topPos + windowTop() - TOP, windowRight() - windowX(), windowEnd() - windowTop() + TOP, 9, .9f, 0xff3b4a6e, 0xff1a2238, CANVAS);
        int x = windowX(), y = windowTop(), right = windowRight() - 14;
        if (storage()) {
            label(g, menu.remote() ? msg("remote") : msg("stock"), GRID_X, y + 9, 94, menu.remote() ? CYAN : WHITE);
            if (menu.remote() && inside(mx, my, GRID_X, y + 5, 94, 14)) g.setTooltipForNextFrame(msg("remote_tip"), mx, my);
            return;
        }
        if (page == JOBS) return;
        lamp(g, right, y + 9, working() ? GREEN : stateColor(), false);
        if (menu.remote()) {
            label(g, name.copy().append("  ").append(msg("remote").copy().withColor(CYAN)), x + 10, y + 8, small() ? 260 : 170, WHITE);
            if (inside(mx, my, x + 10, y + 5, 170, 14)) g.setTooltipForNextFrame(msg("remote_tip"), mx, my);
        } else label(g, name, x + 10, y + 8, 170, WHITE);
        if (small()) return;
        right(g, menu.state().text(), right - 6 - 110, y + 8, 110, stateColor() == GOLD ? GOLD : DIM);
        right(g, raw(num(menu.energy()) + " FE"), 186, y + 8, 92, GOLD);
    }
    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        refresh();
        header(g, mx, my);
        for (int i = 0; i < controls.size(); i++) controls.get(i).active = enabled.get(i).getAsBoolean();
        switch (page) {
            case STOCK -> stock(g, mx, my);
            case JOBS -> jobs(g, mx, my);
            case NETWORK -> network(g, mx, my);
            case ASSIST -> assist(g, mx, my);
            case COMPUTER -> live(g, mx, my);
        }
        searchFrame(g);
        finish(g, mx, my, pt);
    }

    @Override void finish(GuiGraphicsExtractor g, int mx, int my, float pt) {
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.getSlot(i);
            if (!slot.isActive()) continue;
            cell(g, slot.x - 1, slot.y - 1, i == RESULT || i < RESULT && slot.hasItem() ? COPPER : LINE);
            if (i >= RESULT || slot.hasItem()) continue;
            // An empty socket shows which cartridge belongs there.
            g.item(new ItemStack(br.com.quantumindustries.facility.CabinetModule.values()[i].item()), leftPos + slot.x, topPos + slot.y);
            box(g, slot.x, slot.y, 16, 16, 0xb0000000 | SLOT & 0xffffff);
            if (inside(mx, my, slot.x, slot.y, 16, 16) && menu.getCarried().isEmpty())
                g.setTooltipForNextFrame(new ItemStack(br.com.quantumindustries.facility.CabinetModule.values()[i].item()).getHoverName(), mx, my);
        }
        drawWidgets(g, mx, my, pt);
    }
}
