package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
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
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.QuantumComputer.Mode;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.orders.TerminalLink.Action;
import br.com.quantumindustries.production.Station;
import com.mojang.blaze3d.platform.InputConstants;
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
public final class ComputerScreen extends QuiMachineScreen<ComputerMenu> {
    private static final int FRAME = 0xff0d121d, PANEL = 0xff1b2331, WELL = 0xff101723, FACE = 0xff2c374a,
            EDGE = 0xff46556c, WHITE = 0xffedf6ff, DIM = 0xffa6bbd0, CYAN = 0xff45e6fc, TEAL = 0xff153c4d,
            NIGHT = 0xff0a0f18, SHINE = 0xff34435a, RIM = 0xff2a3547, DEEP = 0xff0e6f86, FAINT = 0xff5d6f85,
            VIOLET = 0xffc59bff, GREEN = 0xff8de5aa, GOLD = 0xffffbd62, COPPER = 0xffd98761;
    private static final int STOCK = 0, JOBS = 1, NETWORK = 2, ASSIST = 3;
    private static final int COLS = 19, ROWS = 5, CELL = 20, GRID_X = 14, GRID_Y = 74;
    private static final int STAGES = 5, DEVICES = 7, JOB_ROWS = 10, FULL = 64;
    private static final int ALL = 0, STORED = 1, CRAFTABLE = 2, ATOMIC = 3;
    private final Map<Item, Long> local = new HashMap<>();
    private final List<Item> matches = new ArrayList<>();
    /** The computer itself comes first and null stands for the ME link. */
    private final List<FactoryReport.Node> machines = new ArrayList<>();
    private final Map<Item, String> keys = new HashMap<>();
    private final String[] filters = {"", "", ""};
    private final List<Button> controls = new ArrayList<>();
    private final List<BooleanSupplier> enabled = new ArrayList<>();
    private final Button[] up = new Button[QuantumComputer.QUEUE], cancel = new Button[QuantumComputer.QUEUE];
    private EditBox query;
    private Button split;
    private String gained;
    private TerminalLink lastLink;
    private FactoryReport lastReport;
    private CatalogReport lastCatalog;
    private int page, offset, view, chart;
    private boolean dirty = true, byCount = true;
    /** Item in the crafting dialog and the size of that order. */
    private Item crafting;
    private int lot = 1;
    /** Selected order, zero to follow the running one, and the selected step of its cascade. */
    private int follow;
    private CascadeReport.Kind stageKind;
    private Item stageOutput;
    private FactoryReport.Node current;
    private boolean mesh;
    private BlockPos target;
    private String watching = "";

    public ComputerScreen(ComputerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new ItemStack(ModItems.QUANTUM_COMPUTER.get()));
    }
    @Override int toolX() { return 390; }
    @Override int bookY() { return 5; }
    @Override int recipesY() { return 28; }

    @Override void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        // The four delivery slots share the green of their label.
        boolean delivery = y == 254 && x < 180;
        plate(g, x-1, y-1, 18, 18, delivery ? 0xff3f7a5c : RIM, WELL);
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
        page = which;
        offset = 0;
        crafting = null;
        dirty = true;
        setFocused(null);
        hideMachineSlots(page != STOCK);
        refresh();
        rebuildWidgets();
    }
    private void craft(Item item, int amount) {
        page = STOCK;
        offset = 0;
        crafting = item;
        lot = Math.clamp(amount, 1, FULL);
        dirty = true;
        setFocused(null);
        hideMachineSlots(false);
        rebuildWidgets();
    }
    /** Tells the server which live report this page needs, only when the choice changes. */
    private void watch() {
        String wanted = crafting != null ? BuiltInRegistries.ITEM.getKey(crafting) + " " + lot
                : Integer.toString(page == JOBS ? follow : page == ASSIST ? VIEW_INSIGHT : VIEW_NONE);
        if (wanted.equals(watching)) return;
        watching = wanted;
        if (crafting != null) send(Action.PREVIEW, crafting, lot);
        else send(Action.WATCH, Items.AIR, Integer.parseInt(wanted));
    }
    private static Component msg(String key, Object... args) { return tr("terminal." + key, args); }
    private static Component raw(Object value) { return Component.literal(String.valueOf(value)); }
    private void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, color);
    }
    /** Plate with clipped corners. */
    private void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int edge, int fill) {
        box(g, x + 1, y, w - 2, h, edge);
        box(g, x, y + 1, w, h - 2, edge);
        box(g, x + 1, y + 1, w - 2, h - 2, fill);
    }
    private void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        plate(g, x, y, w, h, EDGE, PANEL);
        box(g, x + 2, y + 1, w - 4, 1, SHINE);
        box(g, x + 2, y + h - 2, w - 4, 1, WELL);
    }
    /** Dark display with corner brackets and a stepped pool of light under the subject. */
    private void stage(GuiGraphicsExtractor g, int x, int y, int w, int h, int tint) {
        plate(g, x, y, w, h, RIM, WELL);
        for (int i = x + 6; i < x + w - 3; i += 8) for (int j = y + 5; j < y + h - 3; j += 8) box(g, i, j, 1, 1, RIM);
        for (int i = 0; i < 4; i++) box(g, x + w/2 - 26 + i*6, y + h - 8 + i, 52 - i*12, 1, i == 0 ? tint : DEEP);
        for (int side = 0; side < 2; side++) {
            int left = side == 0 ? x + 2 : x + w - 7, edge = side == 0 ? x + 2 : x + w - 3;
            box(g, left, y + 2, 5, 1, tint);
            box(g, edge, y + 2, 1, 5, tint);
            box(g, left, y + h - 3, 5, 1, tint);
            box(g, edge, y + h - 7, 1, 5, tint);
        }
    }
    private void segments(GuiGraphicsExtractor g, int x, int y, int w, int h, long value, long max, int tint) {
        plate(g, x, y, w, h, RIM, NIGHT);
        int cells = (w - 3) / 5;
        int lit = max <= 0 || value <= 0 ? 0 : (int) Math.clamp((value * cells + max - 1) / max, 1, cells);
        for (int i = 0; i < cells; i++) box(g, x + 2 + i*5, y + 2, 4, h - 4, i < lit ? tint : FACE);
    }
    private void lamp(GuiGraphicsExtractor g, int x, int y, int tint, boolean busy) {
        plate(g, x, y, 6, 6, NIGHT, busy && clock() % 1000 > 500 ? WHITE : tint);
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
        label(g, t, x + Math.max(0, w - font.width(t)), y, w, ink);
    }
    private void sprite(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int size) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(leftPos + x, topPos + y).scale(size / 16f);
        g.item(stack, 0, 0);
        pose.popMatrix();
    }
    private void meter(GuiGraphicsExtractor g, int x, int y, int w, int value, int max, int tint) {
        box(g, x, y, w, 5, FRAME);
        if (max > 0) box(g, x + 1, y + 1, Math.clamp((long) value * (w - 2) / max, 0, w - 2), 3, tint);
    }
    private void center(GuiGraphicsExtractor g, Component t, int x, int y, int w, int ink) {
        label(g, t, x + Math.max(0, (w - font.width(t)) / 2), y, w, ink);
    }
    private Button control(Component name, int x, int y, int w, int h, Runnable click,
                           BooleanSupplier lit, BooleanSupplier usable) {
        return control(name, x, y, w, h, click, lit, usable, false);
    }
    private Button control(Component name, int x, int y, int w, int h, Runnable click,
                           BooleanSupplier lit, BooleanSupplier usable, boolean primary) {
        return add(new Button(Button.builder(name, b -> click.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean on = lit.getAsBoolean(), hover = isHoveredOrFocused();
                if (!active) plate(g, x, y, w, h, RIM, WELL);
                else {
                    plate(g, x, y, w, h, on || hover || primary ? CYAN : EDGE, on ? TEAL : primary ? hover ? 0xff148ba6 : DEEP : hover ? EDGE : FACE);
                    box(g, x+2, y+1, w-4, 1, on ? DEEP : primary ? 0xff2fb4cd : SHINE);
                    box(g, x+2, y+h-2, w-4, 1, on ? CYAN : 0x60000000);
                }
                center(g, getMessage(), x+3, y+(h-8)/2, w-6, !active ? 0xff66788d : on ? CYAN : WHITE);
            }
        }, usable);
    }
    private Button add(Button widget, BooleanSupplier usable) {
        controls.add(widget);
        enabled.add(usable);
        widget.active = usable.getAsBoolean();
        return addRenderableWidget(widget);
    }
    private void section(int n, Component name, Item icon, int x, int w) {
        add(new Button(Button.builder(name, b -> show(n)).bounds(leftPos + x, topPos + 27, w, 18)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean on = page == n, hover = isHoveredOrFocused();
                plate(g, x, 27, w, 19, on ? CYAN : RIM, on ? TEAL : hover ? FACE : WELL);
                box(g, x+1, 28, w-2, on ? 2 : 1, on ? CYAN : SHINE);
                sprite(g, new ItemStack(icon), x+4, 30, 14);
                center(g, getMessage(), x+20, 33, w-26, on || hover ? WHITE : DIM);
                int dot = notice(n);
                if (dot != 0) box(g, x+w-6, 31, 3, 3, dot);
            }
        }, () -> true);
    }
    /** Dot on a tab: orders in the queue, a machine that needs attention or advice worth reading. */
    private int notice(int n) {
        return switch (n) {
            case JOBS -> menu.queued() > 0 ? CYAN : 0;
            case NETWORK -> menu.report() != null && menu.report().nodes().stream().anyMatch(FactoryReport.Node::warning) ? GOLD
                    : online() ? VIOLET : 0;
            case ASSIST -> switch (menu.state()) {
                case IDLE, RUNNING, COMPLETE, CANCELLED, BUSY -> 0;
                default -> GOLD;
            };
            default -> 0;
        };
    }
    private boolean online() { return menu.link() != null && menu.link().state() == TerminalLink.State.ONLINE; }
    private EditBox field(int x, int y, int w, String hint) {
        var box = addRenderableWidget(new EditBox(font, leftPos + x + 15, topPos + y + 4, w - 18, 10, msg(hint)));
        box.setBordered(false);
        box.setMaxLength(64);
        box.setHint(msg(hint));
        return box;
    }
    private void searchFrame(GuiGraphicsExtractor g) {
        if (query == null) return;
        int x = query.getX() - leftPos - 15, y = query.getY() - topPos - 4, ink = query.isFocused() ? CYAN : EDGE;
        plate(g, x, y, query.getWidth() + 18, 17, ink, NIGHT);
        plate(g, x+4, y+4, 6, 6, ink, NIGHT);
        box(g, x+9, y+9, 2, 2, ink);
        box(g, x+11, y+11, 1, 1, ink);
    }
    private Button button(Component name, int x, int y, int w, Runnable click, BooleanSupplier usable) {
        return control(name, x, y, w, 17, click, () -> false, usable);
    }
    private Button toggle(String key, int x, int y, int w, int flag) {
        var widget = control(msg(key), x, y, w, 17, () -> action(INDUSTRIAL + flag),
                () -> (menu.policy() & flag) != 0, () -> menu.link() != null
                        && (menu.link().state() != TerminalLink.State.ABSENT || (menu.policy() & flag) != 0));
        widget.setTooltip(Tooltip.create(msg(key + "_tip")));
        return widget;
    }

    @Override protected void init() {
        super.init();
        controls.clear();
        enabled.clear();
        keys.clear();
        dirty = true;
        var tabs = new Component[]{msg("stock"), msg("craft"), tr("cpu.network"), msg("ai")};
        var icons = new Item[]{Items.CHEST, Items.CRAFTING_TABLE, ModItems.QUANTUM_COMPUTER.get(), ModItems.ETCHED_PROCESSOR.get()};
        for (int i = 0; i < tabs.length; i++) section(i, tabs[i], icons[i], 8 + 94*i, 92);
        query = null;
        if (page == STOCK && crafting == null || page == NETWORK) {
            int width = page == STOCK ? 150 : 125;
            query = field(12, 53, width, "search");
            query.setValue(filters[page]);
            query.setResponder(v -> { filters[page] = v; offset = 0; dirty = true; refresh(); });
            button(raw("×"), 14 + width, 53, 16, () -> query.setValue(""), () -> true);
        }
        switch (page) {
            case STOCK -> {
                if (crafting != null) craftControls();
                else {
                    control(msg("view." + view), 184, 53, 84, 17, () -> {
                        view = (view + 1) % 4;
                        offset = 0;
                        rebuildWidgets();
                    }, () -> view != ALL, () -> true).setTooltip(Tooltip.create(msg("view_tip")));
                    button(byCount ? msg("sort") : raw("A – Z"), 271, 53, 52, () -> {
                        byCount = !byCount;
                        offset = 0;
                        rebuildWidgets();
                    }, () -> true);
                }
                button(tr("cpu.queue"), 353, 257, 56, () -> show(JOBS), () -> menu.getCarried().isEmpty());
            }
            case JOBS -> jobsControls();
            case NETWORK -> networkControls();
            case ASSIST -> assistControls();
        }
    }

    // ---- Storage ----

    private boolean has(Item item, int flag) { return menu.catalog() != null && menu.catalog().has(item, flag); }
    private int reserve(Item item) { return menu.catalog() == null ? 0 : menu.catalog().reserves().getOrDefault(item, 0); }
    private long me(Item item) { return menu.link() == null ? 0 : menu.link().stock().getOrDefault(item, 0L); }
    private long total(Item item) { return local.getOrDefault(item, 0L) + me(item); }
    private String key(Item item) {
        return keys.computeIfAbsent(item, i -> FactoryIndex.normalize(new ItemStack(i).getHoverName().getString()
                + " " + BuiltInRegistries.ITEM.getKey(i)));
    }
    private boolean own(Item item) { return BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(QuantumIndustries.MODID); }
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
            case STOCK -> crafting != null ? 0 : Math.max(0, (matches.size() + COLS - 1) / COLS - ROWS);
            case JOBS -> menu.cascade() == null ? 0 : Math.max(0, menu.cascade().stages().size() + 1 - STAGES);
            case NETWORK -> Math.max(0, machines.size() - DEVICES);
            default -> 0;
        };
    }
    private void refresh() {
        if (!dirty && lastLink == menu.link() && lastReport == menu.report() && lastCatalog == menu.catalog()) return;
        dirty = false;
        lastLink = menu.link();
        lastReport = menu.report();
        lastCatalog = menu.catalog();
        local.clear();
        if (lastReport != null) for (var entry : lastReport.stock())
            if (entry.node() == 0 && !entry.variant() && (entry.role() == FactoryReport.Role.READY
                    || entry.role() == FactoryReport.Role.DELIVERY)) local.merge(entry.item(), (long) entry.amount(), Long::sum);
        if (page == STOCK) {
            matches.clear();
            String filter = FactoryIndex.normalize(filters[STOCK]);
            var all = new HashSet<>(local.keySet());
            if (lastLink != null) all.addAll(lastLink.stock().keySet());
            if (lastCatalog != null) {
                all.addAll(lastCatalog.flags().keySet());
                all.addAll(lastCatalog.reserves().keySet());
            }
            for (var item : all) if (listed(item) && key(item).contains(filter)) matches.add(item);
            var alpha = Comparator.comparing(this::key);
            // Stored items lead. Among the ones still to be made, this mod's parts come first.
            matches.sort(byCount ? Comparator.comparingLong(this::total).reversed()
                    .thenComparing(item -> !own(item)).thenComparing(alpha) : alpha);
        } else if (page == NETWORK) devices();
        offset = Math.min(maxOffset(), offset);
    }
    @Override protected void containerTick() {
        super.containerTick();
        refresh();
        watch();
        if (page == NETWORK && panelKind != kind()) rebuildWidgets();
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (query != null && event.key() == GLFW.GLFW_KEY_F && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            setFocused(query);
            return true;
        }
        if (query != null && getFocused() == query) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
                setFocused(null);
                return true;
            }
            if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(event))) {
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
            lot = Math.clamp(lot + (int) Math.signum(dy), 1, FULL);
            return true;
        }
        if (page != ASSIST && dy != 0 && maxOffset() > 0) {
            offset = Math.clamp(offset - (int) Math.signum(dy), 0, maxOffset());
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }
    /** Index of the item, order, stage or device under a point of the panel, or -1. */
    private int hit(int x, int y) {
        return switch (page) {
            case STOCK -> crafting != null || x < GRID_X || x >= GRID_X + COLS*CELL || y < GRID_Y || y >= GRID_Y + ROWS*CELL ? -1
                    : (offset + (y-GRID_Y)/CELL)*COLS + (x-GRID_X)/CELL;
            case JOBS -> x >= 160 && x < 397 && y >= 88 && y < 88 + STAGES*23 ? offset + (y-88)/23 : -1;
            case NETWORK -> x >= 12 && x < 155 && y >= 75 && y < 75 + DEVICES*27 ? offset + (y-75)/27 : -1;
            default -> -1;
        };
    }
    private boolean swallow;
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        // The press already moved items through the terminal. The container must not see its release.
        if (swallow) {
            swallow = false;
            setDragging(false);
            return true;
        }
        return super.mouseReleased(event);
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        int x = (int) Math.floor(logical(event.x(), width)) - leftPos, y = (int) Math.floor(logical(event.y(), height)) - topPos;
        int i = hit(x, y), button = event.button();
        boolean handled = switch (page) {
            case STOCK -> stockClick(i, button, event.hasShiftDown());
            case JOBS -> jobsClick(i, x, y, button);
            case NETWORK -> networkClick(i, x, y, button);
            default -> false;
        };
        if (!handled) return super.mouseClicked(event, twice);
        setFocused(null);
        swallow = true;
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
        box(g, x, y, 4, h, NIGHT);
        int size = Math.max(14, h/(max+1));
        plate(g, x, y+(h-size)*offset/max, 4, size, CYAN, DEEP);
    }
    private void grid(GuiGraphicsExtractor g, int mx, int my) {
        int hover = hit(mx-leftPos, my-topPos);
        boolean holding = !menu.getCarried().isEmpty();
        for (int i = 0; i < COLS*ROWS; i++) {
            int j = i + offset*COLS, x = GRID_X + (i%COLS)*CELL, y = GRID_Y + (i/COLS)*CELL;
            if (j >= matches.size()) {
                plate(g, x, y, CELL-1, CELL-1, WELL, 0xff141c29);
                continue;
            }
            var item = matches.get(j);
            var icon = new ItemStack(item);
            long stored = total(item);
            boolean over = hover == j && !holding;
            plate(g, x, y, CELL-1, CELL-1, over ? WHITE : RIM, over ? FACE : WELL);
            g.item(icon, leftPos+x+1, topPos+y+1);
            if (stored > 0) {
                String count = compact(stored);
                int w = Math.min(18, (int) Math.ceil(font.width(count)*.75));
                box(g, x+18-w, y+12, w+1, 7, 0xcb070e18);
                fitted(g, raw(count), x+18-w, y+12, w, .75f, WHITE);
            } else {
                box(g, x+1, y+1, CELL-3, CELL-3, 0x48101723);
                plate(g, x+11, y+11, 7, 7, DEEP, TEAL);
                box(g, x+13, y+14, 3, 1, CYAN);
                box(g, x+14, y+13, 1, 3, CYAN);
            }
            // Violet corner: part of it is in the ME network. Green corner: kept in stock.
            if (me(item) > 0) box(g, x+2, y+2, 3, 3, VIOLET);
            if (reserve(item) > 0) box(g, x+14, y+2, 3, 3, GREEN);
            if (over) g.setComponentTooltipForNextFrame(font, describe(item, icon, stored), mx, my);
        }
        scroll(g, 398, GRID_Y, 99);
        if (matches.isEmpty()) center(g, msg(!filters[STOCK].isEmpty() || view != ALL ? "no_results" : "empty"), 30, 119, 350, DIM);
        if (holding && hover >= 0) g.setTooltipForNextFrame(msg("hand.store"), mx, my);
    }
    private List<Component> describe(Item item, ItemStack icon, long stored) {
        var lines = new ArrayList<Component>();
        lines.add(icon.getHoverName());
        if (stored > 0) {
            lines.add(msg("local", num(local.getOrDefault(item, 0L))).copy().withColor(CYAN));
            if (me(item) > 0) lines.add(raw("ME  " + num(me(item))).copy().withColor(VIOLET));
        }
        if (reserve(item) > 0) lines.add(msg("reserved", reserve(item)).copy().withColor(GREEN));
        if (has(item, CatalogReport.ATOMS)) lines.add(msg("learned").copy().withColor(GREEN));
        if (stored > 0) lines.add(msg("hand.take").copy().withColor(DIM));
        if (has(item, CatalogReport.CRAFT | CatalogReport.ATOMS)) lines.add(msg("hand.craft").copy().withColor(DIM));
        return lines;
    }
    private Component linkLabel() {
        return msg(menu.link() == null ? "waiting" : menu.link().state().name().toLowerCase(Locale.ROOT));
    }
    private void stock(GuiGraphicsExtractor g, int mx, int my) {
        panel(g, 7, 49, 402, 132);
        if (crafting != null) recipe(g, mx, my);
        else {
            grid(g, mx, my);
            right(g, msg("items", num(matches.size())), 330, 58, 72, DIM);
        }
        panel(g, 7, 185, 168, 90);
        panel(g, 179, 185, 170, 90);
        panel(g, 353, 185, 56, 69);
        label(g, tr("cpu.stock"), 12, 193, 154, WHITE);
        label(g, tr("cpu.delivery"), 12, 258, 81, GREEN);
        fitted(g, playerInventoryTitle, 185, 188, 156, .9f, DIM);
        label(g, raw("AE2"), 358, 190, 30, VIOLET);
        lamp(g, 398, 191, online() ? VIOLET : EDGE, false);
        label(g, linkLabel(), 358, 202, 46, DIM);
        box(g, 358, 214, 46, 1, RIM);
        label(g, tr("cpu.queue"), 358, 219, 46, DIM);
        label(g, raw(menu.queued() + " / " + QuantumComputer.QUEUE), 358, 231, 46, WHITE);
        for (int i = 0; i < QuantumComputer.QUEUE; i++) box(g, 358+12*i, 244, 10, 3, i < menu.queued() ? CYAN : NIGHT);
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
    private boolean room() { return menu.queued() < QuantumComputer.QUEUE && menu.getCarried().isEmpty(); }
    private void order(Action action) {
        send(action, crafting, lot);
        follow = 0;
        show(JOBS);
    }
    private void craftControls() {
        button(raw("×"), 388, 53, 16, () -> show(STOCK), () -> true).setTooltip(Tooltip.create(msg("back")));
        button(raw("−"), 116, 66, 20, () -> lot = Math.max(1, lot-1), () -> lot > 1);
        button(raw("+"), 192, 66, 20, () -> lot = Math.min(FULL, lot+1), () -> lot < FULL);
        for (int i = 0; i < AMOUNTS.size(); i++) {
            int n = AMOUNTS.get(i);
            control(raw(n), 116+24*i, 87, 23, 15, () -> lot = n, () -> lot == n, () -> true);
        }
        control(msg("make"), 220, 159, 86, 18, () -> order(Action.CRAFT), () -> false,
                () -> room() && has(crafting, CatalogReport.CRAFT), true).setTooltip(Tooltip.create(msg("make_tip")));
        control(msg("atoms"), 310, 159, 94, 18, () -> order(Action.ATOMS), () -> false,
                () -> room() && quoted(CascadeReport.LEARNED | CascadeReport.FORMULA | CascadeReport.BUILD_ARM))
                .setTooltip(Tooltip.create(msg("atoms_tip")));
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
        boolean known = has(crafting, CatalogReport.LEARNED);
        stage(g, 12, 54, 98, 66, known ? GREEN : CYAN);
        sprite(g, icon, 37, 60, 48);
        center(g, icon.getHoverName(), 12, 124, 98, WHITE);
        center(g, msg("have", num(total(crafting))), 12, 136, 98, CYAN);
        lamp(g, 14, 149, known ? GREEN : EDGE, false);
        label(g, msg(known ? "learned" : "unlearned"), 24, 148, 86, known ? GREEN : DIM);
        if (reserve(crafting) > 0) label(g, msg("reserved", reserve(crafting)), 14, 163, 96, GREEN);
        label(g, msg("amount"), 116, 55, 96, DIM);
        plate(g, 138, 66, 52, 17, RIM, NIGHT);
        center(g, raw(lot), 138, 71, 52, WHITE);
        var report = quote();
        explainSplit(report);
        // Atoms charged by the assembler, in green while the bank can pay for them.
        label(g, msg("formula"), 116, 107, 96, DIM);
        if (report != null && report.atoms().isEmpty()) label(g, msg("no_formula"), 116, 119, 98, FAINT);
        if (report != null) for (int i = 0; i < Math.min(9, report.atoms().size()); i++) {
            var atom = report.atoms().get(i);
            int x = 116 + i%3*33, y = 118 + i/3*13;
            boolean enough = atom.have() >= atom.need();
            boolean over = inside(mx, my, x, y, 32, 12);
            plate(g, x, y, 32, 12, over ? WHITE : enough ? 0xff3f7a5c : RIM, WELL);
            fitted(g, raw(ElementStock.SYMBOLS.get(atom.symbol()) + " " + compact(atom.need())), x+3, y+3, 27, .85f, enough ? GREEN : GOLD);
            if (over) g.setTooltipForNextFrame(msg("atom_have", ElementStock.SYMBOLS.get(atom.symbol()), num(atom.need()), num(atom.have())), mx, my);
        }
        if (report != null && report.reagent() > 0) {
            // Diamond lattices also take condensate from the shelf.
            int n = Math.min(8, report.atoms().size()), x = 116 + n%3*33, y = 118 + n/3*13;
            var echo = MatterMaterial.DIAMOND.reagent();
            plate(g, x, y, 32, 12, RIM, WELL);
            sprite(g, echo, x+2, y+1, 10);
            fitted(g, raw(report.reagent()), x+14, y+3, 16, .85f, WHITE);
            if (inside(mx, my, x, y, 32, 12)) g.setTooltipForNextFrame(raw(report.reagent() + "× ").copy().append(echo.getHoverName()), mx, my);
        }
        plate(g, 220, 54, 164, 101, RIM, WELL);
        if (report == null) {
            center(g, msg("waiting"), 224, 100, 156, DIM);
            return;
        }
        label(g, msg("needs"), 226, 59, 90, WHITE);
        if (report.stages().isEmpty()) {
            center(g, msg("no_recipe"), 224, 96, 156, DIM);
            return;
        }
        right(g, tr("cpu.quote_steps", report.stages().size()), 318, 59, 60, DIM);
        int shown = Math.min(report.parts().size(), report.parts().size() > 8 ? 7 : 8);
        for (int i = 0; i < shown; i++) {
            var part = report.parts().get(i);
            int x = 226 + i%2*78, y = 70 + i/2*17;
            boolean lacking = part.need() > part.have() + me(part.item());
            boolean over = inside(mx, my, x, y, 76, 17);
            if (over) box(g, x, y, 76, 17, FACE);
            g.item(new ItemStack(part.item()), leftPos+x, topPos+y);
            fitted(g, raw(compact(part.need()) + " / " + compact(part.have() + me(part.item()))), x+20, y+5, 55, .9f, lacking ? GOLD : WHITE);
            if (over) g.setComponentTooltipForNextFrame(font, List.of(new ItemStack(part.item()).getHoverName(),
                    msg("part_need", num(part.need()), num(part.have() + me(part.item()))).copy().withColor(lacking ? GOLD : DIM)), mx, my);
        }
        if (shown < report.parts().size()) label(g, raw("+" + (report.parts().size()-shown)), 304, 126, 40, DIM);
        var absent = report.stages().stream().filter(s -> s.phase() == CascadeReport.Phase.ABSENT).findFirst();
        if (absent.isPresent()) label(g, msg("no_machine", new ItemStack(absent.get().machine()).getHoverName()), 226, 143, 152, GOLD);
        else label(g, msg("energy", num(report.energy())), 226, 143, 152, DIM);
    }
    private boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx-leftPos >= x && mx-leftPos < x+w && my-topPos >= y && my-topPos < y+h;
    }

    // ---- Live cascade ----

    private void jobsControls() {
        control(msg("quantum_short"), 236, 53, 26, 17, () -> action(ACCELERATE), menu::accelerated,
                () -> menu.inFlight() == 0).setTooltip(Tooltip.create(msg("quantum_tip")));
        control(tr("bio.run"), 265, 53, 32, 17, () -> action(RESUME), () -> !menu.paused(), () -> menu.paused());
        control(tr("bio.pause"), 300, 53, 36, 17, () -> action(PAUSE), menu::paused, () -> !menu.paused());
        control(tr("cpu.export"), 339, 53, 63, 17, () -> action(menu.exporting() ? CLOSE : OPEN), menu::exporting, () -> true);
        for (int i = 0; i < QuantumComputer.QUEUE; i++) {
            int n = i;
            up[i] = control(raw("↑"), 98, 70+20*i, 16, 15, () -> row(n, false), () -> false, () -> menu.row(n) != null && n > 0);
            up[i].setTooltip(Tooltip.create(tr("cpu.first")));
            cancel[i] = control(raw("×"), 116, 70+20*i, 16, 15, () -> row(n, true), () -> false, () -> menu.row(n) != null);
            cancel[i].setTooltip(Tooltip.create(tr("cpu.cancel")));
        }
        button(msg("see"), 336, 249, 62, () -> {
            var step = selectedStage();
            if (step == null || step.pos() == null) return;
            target = step.pos();
            mesh = false;
            filters[NETWORK] = "";
            show(NETWORK);
        }, () -> selectedStage() != null && selectedStage().pos() != null);
    }
    private void row(int i, boolean cancel) {
        var order = menu.row(i);
        if (order != null) action(rowAction(order, cancel));
    }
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
        var list = new ArrayList<CascadeReport.Job>();
        for (int i = 0; i < menu.queued(); i++) {
            var order = menu.row(i);
            list.add(new CascadeReport.Job(order.serial(), order.item(), order.mode(), order.total(), order.delivered(),
                    order.managed(), false, false));
        }
        if (menu.cascade() != null) for (var job : menu.cascade().jobs()) if (job.closed() && list.size() < JOB_ROWS) list.add(job);
        return list;
    }
    private boolean jobsClick(int i, int x, int y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        var list = jobList();
        int row = x >= 11 && x < (y < 68 + 20*menu.queued() ? 97 : 135) && y >= 68 ? (y-68)/20 : -1;
        if (row >= 0 && row < list.size()) {
            follow = list.get(row).serial();
            stageKind = null;
            stageOutput = null;
            offset = 0;
            return true;
        }
        var report = cascade();
        if (report == null || i < 1 || i > report.stages().size()) return false;
        stageKind = report.stages().get(i-1).kind();
        stageOutput = report.stages().get(i-1).output();
        return true;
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
        var list = jobList();
        for (int i = 0; i < up.length; i++) {
            up[i].visible = i > 0 && i < menu.queued();
            cancel[i].visible = i < menu.queued();
        }
        panel(g, 7, 49, 132, 226);
        panel(g, 143, 49, 266, 226);
        label(g, tr("cpu.queue"), 13, 56, 60, WHITE);
        right(g, raw(menu.queued() + " / " + QuantumComputer.QUEUE), 100, 56, 32, DIM);
        var report = cascade();
        int shown = report == null ? 0 : report.target().serial();
        for (int i = 0; i < Math.min(JOB_ROWS, list.size()); i++) {
            var job = list.get(i);
            int y = 68 + 20*i;
            boolean chosen = job.serial() == shown, over = inside(mx, my, 11, y, job.closed() ? 124 : 86, 19);
            plate(g, 11, y, 124, 19, chosen ? CYAN : over ? DIM : RIM, chosen ? TEAL : job.closed() ? WELL : FACE);
            int ink = job.cancelled() ? GOLD : job.closed() ? GREEN : job.managed() ? GOLD : CYAN;
            box(g, 11, y+1, 2, 17, ink);
            g.item(new ItemStack(job.item()), leftPos+15, topPos+y+1);
            fitted(g, new ItemStack(job.item()).getHoverName(), 34, y+3, job.closed() ? 98 : 62, .85f, job.closed() ? DIM : WHITE);
            var amount = raw(job.done() + "/" + job.total());
            var state = job.cancelled() ? msg("cancelled") : job.closed() ? msg("finished") : job.mode() == Mode.STOCK ? amount
                    : amount.copy().append(" · ").append(msg("mode." + job.mode().name().toLowerCase(Locale.ROOT)));
            fitted(g, state, 34, y+11, job.closed() ? 98 : 62, .7f, job.closed() ? ink : DIM);
        }
        if (list.isEmpty()) {
            center(g, tr("cpu.empty"), 13, 130, 120, WHITE);
            center(g, msg("wheel_short"), 13, 145, 120, DIM);
        }
        if (report == null) {
            stage(g, 150, 88, 252, 112, EDGE);
            sprite(g, new ItemStack(ModItems.QUANTUM_COMPUTER.get()), 256, 100, 40);
            center(g, tr("cpu.empty"), 156, 152, 240, WHITE);
            center(g, msg("wheel"), 156, 168, 240, DIM);
            status(g, 150, 58, 108);
            footer(g);
            return;
        }
        var job = report.target();
        g.item(new ItemStack(job.item()), leftPos+149, topPos+53);
        label(g, new ItemStack(job.item()).getHoverName(), 168, 53, 64, WHITE);
        fitted(g, raw(job.done() + " / " + job.total()), 168, 63, 64, .85f, CYAN);
        status(g, 150, 75, 250);
        flow(g, report, mx, my);
        detail(g, mx, my);
    }
    /** What the whole computer is doing, with the item that holds it back. */
    private void status(GuiGraphicsExtractor g, int x, int y, int w) {
        lamp(g, x, y+1, stateColor(), working());
        var text = menu.state().text().copy();
        if (menu.hint() != Items.AIR && menu.state() != QuantumComputer.StateCode.RUNNING) text.append(" · ")
                .append(raw(menu.deficit() > 0 ? menu.deficit() + "× " : "")).append(new ItemStack(menu.hint()).getHoverName());
        else if (menu.remoteFlights() > 0) text.append(" · ").append(msg("parallel", menu.inFlight(), menu.remoteFlights()));
        else if (menu.batches() > 1) text.append(" · ").append(msg("array", menu.batches(), menu.inFlight()));
        label(g, text, x+10, y, w-10, stateColor());
    }
    private void flow(GuiGraphicsExtractor g, CascadeReport report, int mx, int my) {
        int rows = report.stages().size() + 1, hover = hit(mx-leftPos, my-topPos);
        int last = Math.min(offset + STAGES, rows) - 1;
        var picked = selectedStage();
        // The cable that joins every step. Packets run along it while something is being made.
        box(g, 152, 98, 2, (last-offset)*23 + 2, DEEP);
        if (working() && last > offset) {
            int length = (last-offset)*23, at = (int) (clock()/14 % length);
            for (int i = 0; i < 2; i++) box(g, 151, 97 + (at + i*length/2) % length, 4, 4, WHITE);
        }
        for (int r = offset; r <= last; r++) {
            int y = 88 + (r-offset)*23;
            boolean over = hover == r;
            if (r == 0) {
                plate(g, 160, y, 236, 21, RIM, WELL);
                plate(g, 149, y+7, 8, 8, NIGHT, VIOLET);
                g.item(new ItemStack(Items.CHEST), leftPos+163, topPos+y+2);
                fitted(g, msg("from_stock"), 182, y+7, 50, .85f, WHITE);
                supplies(g, report, y, mx, my);
                continue;
            }
            var step = report.stages().get(r-1);
            int ink = tone(step.phase());
            boolean chosen = picked == step, busy = step.phase() == CascadeReport.Phase.RUNNING;
            plate(g, 160, y, 236, 21, chosen ? CYAN : over ? DIM : RIM, busy ? TEAL : over ? FACE : WELL);
            plate(g, 149, y+7, 8, 8, NIGHT, busy && clock() % 800 > 400 ? WHITE : ink);
            int many = step.inputs().size();
            for (int i = 0; i < Math.min(3, many); i++) {
                int x = 163 + 18*i;
                if (i == 2 && many > 3) {
                    fitted(g, raw("+" + (many-2)), x+2, y+7, 14, .85f, DIM);
                    break;
                }
                var part = step.inputs().get(i);
                g.item(new ItemStack(part.item()), leftPos+x, topPos+y+2);
                if (part.need() > 1) badge(g, raw(part.need()), x, y+2, WHITE);
            }
            arrow(g, 219, y+10, ink);
            g.item(new ItemStack(step.machine()), leftPos+229, topPos+y+2);
            fitted(g, machineName(step), 249, y+3, 84, .85f, WHITE);
            fitted(g, phase(step), 249, y+11, 84, .75f, ink);
            if (busy) {
                box(g, 249, y+18, 84, 2, NIGHT);
                box(g, 249, y+18, 84*Math.clamp(step.progress(), 0, 100)/100, 2, CYAN);
            }
            arrow(g, 338, y+10, ink);
            g.item(product(step), leftPos+348, topPos+y+2);
            fitted(g, raw((step.made()) + "/" + step.total()), 367, y+7, 27, .85f, step.made() >= step.total() ? GREEN : WHITE);
            if (over) {
                var lines = new ArrayList<Component>();
                lines.add(machineName(step));
                lines.add(phase(step).copy().withColor(ink));
                for (var part : step.inputs()) lines.add(raw(part.need() + "× ").copy()
                        .append(new ItemStack(part.item()).getHoverName()).withColor(DIM));
                lines.add(raw("→ ").copy().append(product(step).getHoverName()).withColor(CYAN));
                g.setComponentTooltipForNextFrame(font, lines, mx, my);
            }
        }
        scroll(g, 400, 88, STAGES*23 - 2);
    }
    private void supplies(GuiGraphicsExtractor g, CascadeReport report, int y, int mx, int my) {
        if (report.target().mode() == Mode.ATOMS && report.parts().isEmpty()) {
            for (int i = 0; i < Math.min(6, report.atoms().size()); i++) {
                var atom = report.atoms().get(i);
                // A finished order lists what it spent. The bank no longer holds it.
                boolean spent = report.target().closed();
                fitted(g, raw(ElementStock.SYMBOLS.get(atom.symbol()) + " " + atom.need() + (spent ? "" : "/" + compact(atom.have()))),
                        236 + i%3*53, y + (report.atoms().size() > 3 ? 3 + i/3*9 : 7), 50, .85f,
                        spent || atom.have() >= atom.need() ? GREEN : GOLD);
            }
            return;
        }
        int many = report.parts().size();
        for (int i = 0; i < Math.min(6, many); i++) {
            int x = 236 + 26*i;
            if (i == 5 && many > 6) {
                fitted(g, raw("+" + (many-5)), x+3, y+7, 18, .85f, DIM);
                break;
            }
            var part = report.parts().get(i);
            boolean lacking = part.need() > part.have() + me(part.item());
            if (lacking) plate(g, x-1, y+1, 19, 19, GOLD, WELL);
            g.item(new ItemStack(part.item()), leftPos+x, topPos+y+2);
            badge(g, raw(compact(part.used() + part.need())), x, y+2, lacking ? GOLD : WHITE);
            if (inside(mx, my, x, y+2, 18, 18)) g.setComponentTooltipForNextFrame(font, List.of(new ItemStack(part.item()).getHoverName(),
                    msg("part_used", num(part.used())).copy().withColor(GREEN),
                    msg("part_need", num(part.need()), num(part.have() + me(part.item()))).copy().withColor(lacking ? GOLD : DIM)), mx, my);
        }
    }
    private FactoryReport.Node node(BlockPos pos) {
        if (pos != null && menu.report() != null) for (var node : menu.report().nodes()) if (node.pos().equals(pos)) return node;
        return null;
    }
    private void detail(GuiGraphicsExtractor g, int mx, int my) {
        plate(g, 148, 206, 256, 65, RIM, WELL);
        var step = selectedStage();
        if (step == null) {
            center(g, msg("cascade_wait"), 152, 234, 248, DIM);
            return;
        }
        boolean cpu = step.kind() == CascadeReport.Kind.CPU;
        plate(g, 152, 210, 42, 42, tone(step.phase()), PANEL);
        sprite(g, new ItemStack(step.machine()), 156, 214, 34);
        label(g, machineName(step), 200, 210, 130, WHITE);
        var machine = node(step.pos());
        if (machine == null) {
            label(g, msg("phase.absent"), 200, 222, 130, GOLD);
            label(g, msg("connect"), 200, 238, 196, DIM);
            return;
        }
        fitted(g, cpu ? phase(step) : machine.status(), 200, 221, 130, .85f, machine.warning() ? GOLD : tone(step.phase()));
        int x = 200;
        for (var entry : menu.report().stock()) {
            if (menu.report().nodes().get(entry.node()) != machine || x > 310 || cpu && entry.role() != FactoryReport.Role.RESERVED
                    || entry.role() == FactoryReport.Role.INSTALLED) continue;
            var stack = new ItemStack(entry.item());
            g.item(stack, leftPos+x, topPos+231);
            badge(g, raw(compact(entry.amount())), x, 231, WHITE);
            if (inside(mx, my, x, 231, 17, 17)) g.setTooltipForNextFrame(entry.role().text().copy().append(" · ").append(stack.getHoverName()), mx, my);
            x += 21;
        }
        if (x == 200) label(g, msg("machine_empty"), 200, 235, 126, FAINT);
        right(g, cpu ? msg("fee", menu.fee()) : msg("burn", num(machine.draw())), 334, 210, 64, GOLD);
        right(g, machine.left() > 0 ? msg("left", decimal(machine.left()/20d)) : raw(machine.progress() + "%"), 334, 222, 64, CYAN);
        segments(g, 152, 255, 176, 9, cpu ? step.progress() : machine.progress(), 100, CYAN);
        fitted(g, msg("reserve_fe", num(machine.energy()), num(machine.capacity())), 334, 236, 64, .8f, DIM);
    }
    private void footer(GuiGraphicsExtractor g) {
        plate(g, 148, 206, 256, 65, RIM, WELL);
        label(g, tr("cpu.count", num(menu.delivered()), num(menu.operations())), 156, 216, 240, DIM);
        label(g, tr("cpu.fee", menu.fee()), 156, 230, 172, DIM);
        if (menu.lastBatches() > 0) {
            label(g, msg("quantum_last", menu.lastBatches(), menu.lastMachines()), 156, 244, 240, CYAN);
            label(g, msg("quantum_charge", num(menu.lastCharge())), 156, 256, 172, GOLD);
        } else if (menu.accelerated()) label(g, msg("quantum_idle"), 156, 248, 172, CYAN);
    }

    // ---- Network ----

    private static final int HUB = 0, GRID = 1, STATION = 2, BANK = 3;
    private int panelKind = -1;
    private int kind() {
        if (mesh) return GRID;
        if (current == null || current.pos().equals(menu.position)) return HUB;
        return current.icon() == ModBlocks.ATOMIC_BANK.get().asItem() ? BANK : STATION;
    }
    private void devices() {
        machines.clear();
        String filter = FactoryIndex.normalize(filters[NETWORK]);
        current = null;
        if (lastReport != null) for (var node : lastReport.nodes()) {
            if (node.pos().equals(target)) current = node;
            if (key(node.icon()).contains(filter)) machines.add(node);
            if (node == lastReport.nodes().getFirst() && "ae2 me applied energistics".contains(filter)) machines.add(null);
        }
        if (current == null) target = null;
    }
    private void pick(FactoryReport.Node node) {
        mesh = node == null;
        target = node == null ? null : node.pos();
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
    private ItemStack meIcon() {
        var item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("ae2", "controller"));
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
            boolean chosen = n == null ? mesh : !mesh && (current == null ? n.pos().equals(menu.position) : n == current);
            boolean warn = n != null && n.warning();
            plate(g, 12, y, 142, 25, chosen ? CYAN : hovered == i ? DIM : RIM, chosen ? TEAL : hovered == i ? FACE : WELL);
            box(g, 12, y+1, 2, 23, warn ? GOLD : n == null ? online() ? VIOLET : EDGE : GREEN);
            g.item(n == null ? meIcon() : new ItemStack(n.icon()), leftPos+18, topPos+y+4);
            label(g, n == null ? raw("AE2 / ME") : new ItemStack(n.icon()).getHoverName(), 38, y+3, 112, WHITE);
            fitted(g, n == null ? linkLabel() : n.status(), 38, y+13, 112, .8f, warn ? GOLD : n == null ? VIOLET : GREEN);
            if (n != null && n.capacity() > 0) {
                box(g, 38, y+21, 112, 2, NIGHT);
                box(g, 38, y+21, (int) Math.clamp(n.energy()*112L/n.capacity(), 0, 112), 2, GOLD);
            }
        }
        if (machines.isEmpty()) center(g, msg("no_results"), 14, 119, 138, DIM);
        switch (kind()) {
            case HUB -> map(g, mx, my);
            case GRID -> grid(g);
            default -> machine(g, mx, my);
        }
    }
    private void map(GuiGraphicsExtractor g, int mx, int my) {
        label(g, tr("cpu.connected", menu.devices(), menu.cables()), 177, 58, 222, WHITE);
        plate(g, 176, 70, 224, 137, RIM, NIGHT);
        for (int x = 184; x < 398; x += 12) for (int y = 78; y < 204; y += 12) box(g, x, y, 1, 1, RIM);
        var nodes = menu.report() == null ? List.<FactoryReport.Node>of() : menu.report().nodes();
        int count = Math.min(10, nodes.size()-1);
        for (int n = 1; n <= count; n++) {
            var node = nodes.get(n);
            boolean left = n % 2 == 1;
            int x = nodeX(n), y = nodeY(n), ink = node.warning() ? GOLD : CYAN, wire = node.warning() ? 0xff8a6636 : DEEP;
            int branch = left ? 226 : 350, mid = y+10;
            box(g, left ? branch : 312, 137, Math.abs(left ? 264-branch : branch-312) + 2, 2, wire);
            box(g, branch, Math.min(137, mid), 2, Math.abs(137-mid)+2, wire);
            box(g, left ? x+22 : branch, mid, left ? branch-x-22 : x-branch, 2, wire);
            boolean over = inside(mx, my, x, y, 22, 22);
            plate(g, x, y, 22, 22, over ? WHITE : ink, over ? FACE : PANEL);
            g.item(new ItemStack(node.icon()), leftPos+x+3, topPos+y+3);
            if (over) g.setTooltipForNextFrame(new ItemStack(node.icon()).getHoverName().copy().append(" · ").append(node.status()), mx, my);
            if (working() && node.progress() > 0 && !node.warning()) {
                int length = 38 + Math.abs(137-mid) + 38, d = (int) ((clock()/12 + n*37L) % length), from = left ? x+22 : x;
                int px = d < 20 ? from + (left ? d : -d) : d < 20 + Math.abs(137-mid) ? branch : branch + (left ? 1 : -1)*(d-20-Math.abs(137-mid));
                int py = d < 20 ? mid : d < 20 + Math.abs(137-mid) ? mid + Integer.signum(137-mid)*(d-20) : 137;
                box(g, px-1, py-1, 4, 4, WHITE);
            }
        }
        if (nodes.size() > 11) label(g, raw("+" + (nodes.size()-11)), 280, 192, 34, DIM);
        if (online()) {
            box(g, 287, 98, 2, 20, VIOLET);
            plate(g, 265, 80, 46, 18, VIOLET, 0xff33284a);
            center(g, raw("AE2"), 265, 85, 46, VIOLET);
        }
        // Accelerated groups stay on the local channels, so the orbital supply is not in use.
        if (menu.remoteFlights() > 0) {
            center(g, msg("parallel", menu.inFlight(), menu.remoteFlights()), 231, 170, 116, CYAN);
            center(g, msg("orbital_cost", num((long) menu.remoteFlights()*OrbitalGrid.POWER), menu.orbitalGas()), 231, 181, 116, DIM);
        } else if (menu.orbitalLanes() != -1) center(g, menu.orbitalLanes() == -2 ? msg("sleep")
                : menu.orbitalLanes() == 0 ? msg("orbit_offline") : msg("orbit", menu.orbitalLanes()), 231, 170, 116, menu.orbitalLanes() == 0 ? GOLD : CYAN);
        plate(g, 263, 114, 50, 48, working() ? CYAN : DEEP, PANEL);
        sprite(g, new ItemStack(ModItems.QUANTUM_COMPUTER.get()), 268, 118, 40);
        label(g, msg("tank", menu.nitrogen()), 177, 213, 120, CYAN);
        segments(g, 177, 224, 120, 9, menu.nitrogen(), 1000, CYAN);
        label(g, tr("cpu.fee", menu.fee()), 306, 213, 94, DIM);
        label(g, tr("cpu.count", num(menu.delivered()), num(menu.operations())), 177, 238, 222, DIM);
        label(g, menu.banks() == 0 ? tr("cpu.no_bank") : tr("cpu.banks", menu.banks()), 306, 225, 94, menu.banks() == 0 ? FAINT : DIM);
    }
    private void grid(GuiGraphicsExtractor g) {
        var link = menu.link();
        label(g, raw("AE2  /  ME"), 177, 58, 100, VIOLET);
        lamp(g, 290, 59, online() ? GREEN : EDGE, false);
        label(g, linkLabel(), 300, 58, 98, WHITE);
        plate(g, 176, 72, 224, 82, RIM, WELL);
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
        int tone = state == IndustrialController.Status.ONLINE ? GREEN : state == IndustrialController.Status.OFF ? EDGE : GOLD;
        lamp(g, 178, 163, tone, false);
        label(g, msg("boost." + state.name().toLowerCase(Locale.ROOT)), 188, 162, 108, tone == EDGE ? DIM : tone);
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
        plate(g, 176, 197, 222, 49, RIM, WELL);
        int x = 182;
        for (var entry : menu.report().stock()) {
            if (menu.report().nodes().get(entry.node()) != n || x > 370) continue;
            boolean over = inside(mx, my, x, 200, 23, 32);
            plate(g, x, 200, 23, 22, over ? WHITE : EDGE, PANEL);
            g.item(new ItemStack(entry.item()), leftPos+x+3, topPos+203);
            center(g, raw(compact(entry.amount())), x, 224, 23, WHITE);
            if (over) g.setTooltipForNextFrame(entry.role().text().copy().append(" · ").append(new ItemStack(entry.item()).getHoverName()), mx, my);
            x += 27;
        }
        if (x == 182) center(g, msg("machine_empty"), 182, 209, 210, FAINT);
        boolean wireless = (menu.report().flags() & FactoryReport.WIFI) != 0
                && menu.report().links().stream().anyMatch(link -> link.pos().equals(n.pos())
                    && link.kind() == FactoryReport.Kind.TERMINAL && link.parent().equals(menu.position));
        fitted(g, msg(booked(n) ? "booked" : menu.remote() ? "on_site" : wireless ? "radio" : controllable(n) ? "permission" : "readonly"), 182, 236, 210, .85f, wireless ? CYAN : DIM);
        if (kind() != BANK) label(g, msg("role"), 177, 183, 220, DIM);
    }
    private void atoms(GuiGraphicsExtractor g, FactoryReport.Node n, int mx, int my) {
        FactoryReport.Bank bank = null;
        for (var entry : menu.report().banks()) if (menu.report().nodes().get(entry.node()) == n) bank = entry;
        if (bank == null) return;
        for (int i = 0; i < ElementStock.SYMBOLS.size(); i++) {
            int x = 176 + i%6*37, y = 84 + i/6*24, value = bank.balance().get(i);
            boolean over = inside(mx, my, x, y, 36, 22);
            plate(g, x, y, 36, 22, over ? WHITE : value > 0 ? DEEP : RIM, value > 0 ? TEAL : WELL);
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
            case RESERVE -> send(Action.RESERVE, tip.item(), Math.clamp(tip.value(), 1, FULL));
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
                mesh = false;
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
            plate(g, 12, y, 230, 32, tip.urgent() ? 0xff8a6636 : RIM, WELL);
            box(g, 12, y+1, 2, 30, ink);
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
        switch (chart) {
            case 0 -> {
                long top = report.stations().stream().mapToLong(InsightReport.Work::energy).max().orElse(0);
                for (int i = 0; i < Math.min(8, report.stations().size()); i++) {
                    var work = report.stations().get(i);
                    line(g, i, new ItemStack(work.item()), new ItemStack(work.item()).getHoverName(), compact(work.energy()) + " FE",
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
                if (report.waits().isEmpty()) center(g, msg("no_wait"), 254, 160, 150, DIM);
            }
        }
    }
    /** Long names end in dots before they become too small to read. Every such row spells the name out on hover. */
    @Override void fitted(GuiGraphicsExtractor g, Component label, int x, int y, int width, float maxScale, int color) {
        float least = .62f;
        if (font.width(label) * least > width)
            label = raw(font.plainSubstrByWidth(label.getString(), (int) (width / least) - font.width("...")).strip() + "...");
        super.fitted(g, label, x, y, width, maxScale, color);
    }
    private void line(GuiGraphicsExtractor g, int row, ItemStack icon, Component name, String value, long amount, long top, int ink) {
        int y = 78 + 24*row, x = icon.isEmpty() ? 256 : 274;
        if (!icon.isEmpty()) g.item(icon, leftPos+254, topPos+y+2);
        fitted(g, name, x, y+3, 402-x-44, .85f, WHITE);
        right(g, raw(value), 360, y+3, 43, ink);
        box(g, x, y+14, 402-x, 4, NIGHT);
        box(g, x, y+14, (int) Math.clamp(top <= 0 ? 0 : amount*(402-x)/top, amount > 0 ? 1 : 0, 402-x), 4, ink);
    }

    private void header(GuiGraphicsExtractor g, int mx, int my) {
        plate(g, 0, 0, W, H, NIGHT, EDGE);
        plate(g, 2, 2, W-4, H-4, NIGHT, FRAME);
        box(g, 3, 3, W-6, 21, PANEL);
        box(g, 3, 3, W-6, 1, SHINE);
        for (int x : new int[]{1, W-13}) for (int y : new int[]{1, H-3}) box(g, x, y, 12, 2, COPPER);
        for (int x : new int[]{1, W-3}) for (int y : new int[]{1, H-13}) box(g, x, y, 2, 12, COPPER);
        plate(g, 7, 4, 19, 19, DEEP, WELL);
        sprite(g, new ItemStack(ModItems.QUANTUM_COMPUTER.get()), 8, 5, 17);
        label(g, new ItemStack(ModItems.QUANTUM_COMPUTER.get()).getHoverName(), 31, 10, 104, WHITE);
        if (menu.remote()) {
            plate(g, 138, 6, 38, 15, CYAN, TEAL);
            center(g, msg("remote"), 141, 10, 32, CYAN);
            if (inside(mx, my, 138, 6, 38, 15)) g.setTooltipForNextFrame(msg("remote_tip"), mx, my);
        }
        label(g, raw(num(menu.energy()) + " FE"), 180, 10, 53, GOLD);
        segments(g, 235, 8, 48, 11, menu.energy(), QuantumComputer.CAPACITY, GOLD);
        plate(g, 287, 6, 99, 15, RIM, WELL);
        lamp(g, 291, 10, stateColor(), working());
        label(g, menu.state().text(), 301, 10, 81, stateColor());
        box(g, 7, 46, 402, 1, CYAN);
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
        }
        searchFrame(g);
        finish(g, mx, my, pt);
    }
}
