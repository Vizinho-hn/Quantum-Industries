package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.FactoryMenu;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactoryReport.Node;
import br.com.quantumindustries.orders.FactoryReport.Role;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;
import static br.com.quantumindustries.orders.FactoryReport.*;

/** One local, read-only picture of a factory. All filtering and pagination stay on the client. */
public final class FactoryScreen extends QuiMachineScreen<FactoryMenu> {
    private static final int ROWS = 7, PLACES = 4, UNITS = 8;
    private static final List<String> TABS = List.of("home", "stock", "matter", "sites", "orders", "map");
    private final FactoryMap map = new FactoryMap();
    private final FactoryIndex index = new FactoryIndex();
    private final Button[] stockRows = new Button[ROWS], siteRows = new Button[UNITS], warnings = new Button[3];
    private final Button[] placeRows = new Button[PLACES];
    private Button prev, next, clear, filter, sort, earlier, later;
    private EditBox query;
    private int tab, first, detail, mode;
    private boolean byAmount = true;
    private Item selected;
    private BlockPos machine;
    private String text = "";

    public FactoryScreen(FactoryMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, new ItemStack(ModItems.QUANTUM_COMPUTER.get()));
    }
    private static Component msg(String key, Object... args) { return FactoryReport.tr(key, args); }
    private static Component raw(Object number) { return Component.literal(String.valueOf(number)); }
    private static String pos(Node n) { return n.pos().toShortString(); }
    private static Component name(Node node) { return new ItemStack(node.icon()).getHoverName(); }
    private void draw(GuiGraphicsExtractor g, Component message, int x, int y, int w, int tint) {
        fitted(g, message, x, y, w, .92f, tint);
    }
    private void fill(GuiGraphicsExtractor g, int x, int y, int w, int h, int tint) {
        g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, tint);
    }
    private void box(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        panelAt(g, x, y, w, h);
        fill(g, x + 3, y + 3, w - 6, h - 6, 0xff0b1017);
    }
    private void icon(GuiGraphicsExtractor g, Item item, int x, int y) {
        g.item(new ItemStack(item), leftPos + x, topPos + y);
    }
    private void tip(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, Component text) {
        if (mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h)
            g.setTooltipForNextFrame(text, mx, my);
    }
    private void rows(Button[] targets, int x, int y, int w, int h, IntConsumer select) {
        for (int i = 0; i < targets.length; i++) {
            int n = i;
            targets[i] = addRenderableWidget(new Button(Button.builder(msg("inspect"), b -> select.accept(n))
                    .bounds(leftPos + x, topPos + y + h * i, w, h)) {
                @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
                @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {}
            });
            targets[i].visible = false;
        }
    }
    private void resetFilter() {
        first = detail = 0;
        selected = null;
        index.filter(text, mode, byAmount);
    }
    private void show(int to) {
        tab = to;
        first = detail = 0;
        selected = null;
        machine = null;
        setFocused(null);
        toggle();
    }
    private void jump(Node n) {
        int at = index.devices.indexOf(n);
        if (at < 0) return;
        show(3);
        first = at / UNITS;
        machine = n.pos();
    }
    private FactoryIndex.Row chosen() {
        if (index.rows.isEmpty()) return null;
        int start = first * ROWS;
        if (start >= index.rows.size()) return null;
        for (int i = start; i < Math.min(start + ROWS, index.rows.size()); i++)
            if (index.rows.get(i).icon.getItem() == selected) return index.rows.get(i);
        detail = 0;
        var row = index.rows.get(start);
        selected = row.icon.getItem();
        return row;
    }
    private int pages() {
        return Math.max(1, switch (tab) {
            case 0 -> Math.ceilDiv(index.issues.size(), 3);
            case 1 -> Math.ceilDiv(index.rows.size(), ROWS);
            case 2 -> index.current == null ? 0 : index.current.banks().size();
            case 3 -> Math.ceilDiv(index.devices.size(), UNITS);
            case 5 -> map.pages();
            default -> 1;
        });
    }
    private void move(int steps) {
        int at = Math.clamp(first + steps, 0, pages() - 1);
        if (at != first) {
            first = at;
            selected = null;
            machine = null;
            detail = 0;
        }
    }
    @Override protected void init() {
        super.init();
        int x = 11;
        int[] widths = {53, 42, 72, 69, 50, 41};
        for (int i = 0; i < TABS.size(); i++) {
            int n = i;
            tab("central." + TABS.get(n), null, x, 30, widths[i], 15, () -> tab == n, () -> show(n));
            x += widths[i] + 2;
        }
        tab("central.back", "‹‹", 355, 30, 25, 15, () -> false, () -> {
            if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, FactoryMenu.BACK);
        });
        query = addRenderableWidget(new EditBox(font, leftPos + 16, topPos + 56, 169, 16, msg("search")));
        query.setMaxLength(64);
        query.setHint(msg("search"));
        query.setValue(text);
        query.setResponder(value -> { text = value; resetFilter(); });
        clear = tab("central.erase", "×", 187, 56, 16, 16, () -> false, () -> query.setValue(""));
        filter = tab("central.filter", "›", 288, 56, 19, 16, () -> mode != 0, () -> {
            mode = (mode + 1) % (Role.values().length + 1);
            resetFilter();
        });
        sort = tab("central.sort", "A / 9", 338, 56, 35, 16, () -> byAmount, () -> {
            byAmount = !byAmount;
            resetFilter();
        });
        prev = tab("central.prev", "‹", 294, 252, 21, 16, () -> false, () -> move(-1));
        next = tab("central.next", "›", 352, 252, 21, 16, () -> false, () -> move(1));
        earlier = tab("central.prev_place", "‹", 334, 151, 18, 15, () -> false, () -> detail--);
        later = tab("central.next_place", "›", 354, 151, 18, 15, () -> false, () -> detail++);
        rows(stockRows, 14, 95, 181, 21, i -> {
            int n = first * ROWS + i;
            if (n < index.rows.size()) { selected = index.rows.get(n).icon.getItem(); detail = 0; }
        });
        rows(siteRows, 14, 79, 181, 20, i -> {
            int n = first * UNITS + i;
            if (n < index.devices.size()) machine = index.devices.get(n).pos();
        });
        rows(warnings, 15, 180, 357, 20, i -> {
            int n = first * 3 + i;
            if (n < index.issues.size()) jump(index.issues.get(n));
        });
        rows(placeRows, 210, 167, 163, 18, i -> {
            var row = chosen();
            int at = detail * PLACES + i;
            if (row != null && at < row.lots.size()) jump(index.current.nodes().get(row.lots.get(at).node()));
        });
        toggle();
    }
    private void toggle() {
        query.visible = clear.visible = filter.visible = sort.visible = tab == 1;
        prev.visible = next.visible = pages() > 1;
        prev.active = first > 0;
        next.active = first + 1 < pages();
        earlier.visible = later.visible = false;
        for (var group : List.of(stockRows, warnings, siteRows, placeRows)) for (var b : group) b.visible = false;
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean twice) {
        if (tab == 5 && event.button() == 0) {
            var target = map.pick(logicalX(event.x()) - leftPos, logicalY(event.y()) - topPos);
            if (target != null) { jump(target); return true; }
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (tab == 5 && dy != 0 && map.zoom(logicalX(x) - leftPos, logicalY(y) - topPos, dy)) return true;
        if (dy != 0 && pages() > 1) { move(dy < 0 ? 1 : -1); return true; }
        return super.mouseScrolled(x, y, dx, dy);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_F && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            show(1);
            setFocused(query);
            return true;
        }
        if (getFocused() == query && query.visible) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
                setFocused(null);
                return true;
            }
            if (event.key() != GLFW.GLFW_KEY_TAB) {
                query.keyPressed(event);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void ratio(GuiGraphicsExtractor g, int x, int y, int width, long count, long max, int tint) {
        bar(g, x, y, width, 5, max == 0 ? 0 : (int) Math.clamp(count * 1000L / max, 0, 1000), 1000, tint);
    }
    private Component flag(FactoryReport r) {
        if ((r.flags() & CONFLICT) != 0) return msg("conflict");
        if ((r.flags() & TOO_LONG) != 0) return msg("too_long");
        if ((r.flags() & PARTIAL) != 0) return msg("partial");
        if ((r.flags() & NO_WIRE) != 0) return msg("wire");
        return null;
    }
    private void home(GuiGraphicsExtractor g, FactoryReport report) {
        box(g, 8, 49, 185, 80);
        box(g, 196, 49, 188, 80);
        draw(g, msg("total", index.count), 17, 57, 168, ACCENT);
        draw(g, msg("ready", index.ready), 17, 73, 168, GOOD);
        draw(g, msg("reserved", index.reserved), 17, 89, 168, COLD);
        draw(g, msg("delivery", index.delivery), 17, 105, 168, TEXT);
        draw(g, msg("power", index.energy, index.capacity), 205, 57, 169, POWER);
        ratio(g, 205, 71, 168, index.energy, index.capacity, POWER);
        draw(g, msg("fluid", index.nitrogen, index.water), 205, 82, 169, COLD);
        draw(g, msg("warmest", index.heat / 10), 205, 98, 169, index.heat >= 800 ? HOT : GOOD);
        ratio(g, 205, 112, 168, index.heat, 1000, HOT);
        box(g, 8, 131, 376, 113);
        draw(g, msg("network", index.online, report.wires(), report.banks().size()), 17, 139, 350, TEXT);
        var problem = flag(report);
        draw(g, problem != null ? problem : msg("activity", report.orders().size(), index.issues.size()),
                17, 155, 350, problem != null || !index.issues.isEmpty() ? HOT : GOOD);
        fill(g, 17, 170, 356, 1, Stage.current().hover);
        if (index.issues.isEmpty()) {
            icon(g, ModItems.STOCK_READER.get(), 19, 182);
            draw(g, msg("reader"), 42, 186, 326, COLD);
            draw(g, msg("access"), 18, 207, 354, MUTED);
            draw(g, msg("scope"), 18, 223, 354, MUTED);
        }
        for (int i = 0, n = first * 3; i < 3 && n < index.issues.size(); n++, i++) {
            int y = 180 + 20 * i;
            var n1 = index.issues.get(n);
            warnings[i].visible = true;
            fill(g, 15, y, 357, 19, warnings[i].isHoveredOrFocused() ? Stage.current().hover : Stage.current().slot);
            icon(g, n1.icon(), 17, y + 1);
            draw(g, name(n1), 36, y + 5, 117, TEXT);
            draw(g, n1.status(), 159, y + 5, 133, HOT);
            draw(g, raw(pos(n1)), 298, y + 5, 70, COLD);
        }
    }
    private void stock(GuiGraphicsExtractor g, int mx, int my, FactoryReport r) {
        box(g, 8, 49, 376, 30);
        draw(g, mode == 0 ? msg("any") : Role.values()[mode - 1].text(), 211, 60, 73, COLD);
        draw(g, raw(byAmount ? "99" : "AZ"), 316, 60, 20, POWER);
        box(g, 8, 80, 194, 166);
        box(g, 203, 80, 181, 166);
        var row = chosen();
        if (row == null) {
            draw(g, msg("no_items"), 17, 107, 168, TEXT);
            draw(g, msg("no_items_hint"), 212, 107, 161, MUTED);
            return;
        }
        draw(g, msg("types", index.rows.size()), 17, 85, 173, COLD);
        for (int i = 0, n = first * ROWS; i < ROWS && n < index.rows.size(); i++, n++) {
            var item = index.rows.get(n);
            stockRows[i].visible = true;
            int y = 95 + i * 21;
            fill(g, 14, y, 181, 20, item == row ? Stage.current().hover : stockRows[i].isHoveredOrFocused() ? Stage.current().slotLight : Stage.current().slot);
            g.item(item.icon, leftPos + 16, topPos + y + 2);
            draw(g, item.icon.getHoverName(), 36, y + 6, 116, item == row ? GOOD : TEXT);
            draw(g, raw(item.count(mode)), 156, y + 6, 36, POWER);
            tip(g, mx, my, 14, y, 181, 20, item.icon.getHoverName());
        }
        g.item(row.icon, leftPos + 212, topPos + 86);
        draw(g, row.icon.getHoverName(), 232, 90, 141, ACCENT);
        draw(g, msg("breakdown", row.total, row.counts[Role.READY.ordinal()]), 212, 108, 161, GOOD);
        draw(g, msg("committed", row.counts[Role.RESERVED.ordinal()], row.counts[Role.DELIVERY.ordinal()]),
                212, 122, 161, COLD);
        draw(g, row.variants ? msg("variants") : msg("track"), 212, 136, 161, row.variants ? POWER : MUTED);
        int count = Math.ceilDiv(row.lots.size(), PLACES);
        detail = Math.clamp(detail, 0, count - 1);
        earlier.visible = later.visible = count > 1;
        earlier.active = detail > 0;
        later.active = detail < count - 1;
        draw(g, msg("locations", detail + 1, count), 212, 154, 119, ACCENT);
        for (int i = 0, n = detail * PLACES; i < PLACES && n < row.lots.size(); i++, n++) {
            var lot = row.lots.get(n);
            var source = r.nodes().get(lot.node());
            placeRows[i].visible = true;
            int y = 167 + 18 * i;
            fill(g, 210, y, 163, 17, placeRows[i].isHoveredOrFocused() ? Stage.current().hover : Stage.current().slot);
            icon(g, source.icon(), 211, y);
            draw(g, lot.role().text(), 229, y + 4, 62, GOOD);
            draw(g, raw(pos(source)), 294, y + 4, 54, COLD);
            draw(g, raw(lot.amount()), 351, y + 4, 21, TEXT);
            tip(g, mx, my, 210, y, 163, 17, msg("at", name(source), pos(source)));
        }
    }

    private void matter(GuiGraphicsExtractor g, int mx, int my, FactoryReport r) {
        box(g, 8, 49, 376, 38);
        if (r.banks().isEmpty()) {
            draw(g, msg("no_bank"), 20, 63, 352, POWER);
            return;
        }
        var bank = r.banks().get(first);
        var device = r.nodes().get(bank.node());
        icon(g, device.icon(), 17, 59);
        draw(g, msg("bank", first + 1, r.banks().size(), pos(device)), 39, 57, 188, ACCENT);
        draw(g, device.status(), 39, 71, 188, device.warning() ? HOT : GOOD);
        draw(g, msg("split"), 242, 57, 108, TEXT);
        draw(g, msg("build"), 242, 71, 108, TEXT);
        for (int i = 0; i < 2; i++)
            fill(g, 358, 57 + 14 * i, 10, 8, (bank.arms() & 1 << i) != 0 ? GOOD : HOT);
        box(g, 8, 89, 205, 156);
        box(g, 215, 89, 169, 156);
        draw(g, msg("balances"), 17, 97, 185, COLD);
        draw(g, msg("designs", Integer.bitCount(bank.designs())), 224, 97, 151, ACCENT);
        for (int i = 0; i < ElementStock.SYMBOLS.size(); i++) {
            int x = 16 + 95 * (i % 2), y = 110 + i / 2 * 11;
            long total = 0;
            for (var b : r.banks()) total += b.balance().get(i);
            int value = bank.balance().get(i);
            var symbol = ElementStock.SYMBOLS.get(i);
            fill(g, x, y, 94, 10, Stage.current().slot);
            draw(g, raw(symbol), x + 3, y + 1, 15, POWER);
            draw(g, raw(value), x + 20, y + 1, 25, value > 0 ? TEXT : MUTED);
            ratio(g, x + 47, y + 2, 43, value, ElementStock.LIMIT, GOOD);
            tip(g, mx, my, x, y, 94, 10, msg("element", symbol, value, ElementStock.LIMIT, total));
        }
        for (int i = 0; i < MatterMaterial.ARCHIVE.size(); i++) {
            int y = 114 + i * 21;
            var material = MatterMaterial.ARCHIVE.get(i);
            boolean ready = (bank.designs() & 1 << material.ordinal()) != 0;
            fill(g, 222, y, 154, 19, Stage.current().slot);
            g.item(material.sample(), leftPos + 223, topPos + y + 1);
            draw(g, material.sample().getHoverName(), 242, y + 5, 90, ready ? TEXT : MUTED);
            draw(g, ready ? msg("yes") : msg("no"), 336, y + 5, 37, ready ? GOOD : HOT);
            tip(g, mx, my, 222, y, 154, 19, msg("formula", material.formula()));
        }
    }
    private void sites(GuiGraphicsExtractor g, int mx, int my, FactoryReport r) {
        box(g, 8, 49, 194, 196);
        box(g, 203, 49, 181, 196);
        draw(g, msg("connected", index.online, index.devices.size()), 17, 60, 174, ACCENT);
        Node current = null;
        for (int i = first * UNITS; i < Math.min(index.devices.size(), (first + 1) * UNITS); i++) {
            var target = index.devices.get(i);
            if (target.pos().equals(machine) || current == null) current = target;
        }
        if (current == null) return;
        machine = current.pos();
        for (int i = 0, n = first * UNITS; i < UNITS && n < index.devices.size(); i++, n++) {
            var node = index.devices.get(n);
            siteRows[i].visible = true;
            int y = 79 + i * 20;
            fill(g, 14, y, 181, 19, current == node ? Stage.current().hover : siteRows[i].isHoveredOrFocused() ? Stage.current().slotLight : Stage.current().slot);
            icon(g, node.icon(), 16, y + 1);
            draw(g, name(node), 35, y + 5, 97, node.warning() ? HOT : TEXT);
            draw(g, raw(pos(node)), 137, y + 5, 55, COLD);
        }
        icon(g, current.icon(), 212, 57);
        draw(g, name(current), 232, 61, 141, ACCENT);
        draw(g, raw(pos(current)), 212, 81, 162, COLD);
        draw(g, current.status(), 212, 96, 162, current.warning() ? HOT : GOOD);
        ratio(g, 212, 110, 160, current.progress(), 100, GOOD);
        if (current.capacity() > 0) {
            draw(g, msg("power", current.energy(), current.capacity()), 212, 124, 162, POWER);
            ratio(g, 212, 138, 160, current.energy(), current.capacity(), POWER);
            draw(g, msg("loop", current.coolant(), current.water(), current.heat() / 10), 212, 153, 162, COLD);
        } else if (!current.warning()) {
            draw(g, msg("readonly"), 212, 127, 162, GOOD);
            draw(g, msg("through"), 212, 146, 162, COLD);
        }
        fill(g, 212, 169, 161, 1, Stage.current().hover);
        long count = 0;
        int visible = 0;
        for (var lot : r.stock()) {
            if (r.nodes().get(lot.node()) != current) continue;
            count += lot.amount();
            if (visible < 14) {
                int x = 212 + (visible % 7) * 23, y = 194 + (visible / 7) * 22;
                var stack = new ItemStack(lot.item());
                g.item(stack, leftPos + x, topPos + y);
                tip(g, mx, my, x, y, 17, 17, msg("lots", lot.amount(), stack.getHoverName(), lot.role().text()));
                visible++;
            }
        }
        draw(g, msg("here", count), 212, 178, 162, TEXT);
    }
    private void orders(GuiGraphicsExtractor g, FactoryReport r) {
        box(g, 8, 49, 376, 128);
        var cpu = r.nodes().getFirst();
        draw(g, msg("queue", r.orders().size()), 17, 58, 145, ACCENT);
        draw(g, cpu.status(), 173, 58, 199, cpu.warning() ? HOT : GOOD);
        for (int i = 0; i < Math.min(4, r.orders().size()); i++) {
            var order = r.orders().get(i);
            int y = 74 + i * 24;
            fill(g, 16, y, 357, 22, Stage.current().slot);
            icon(g, order.item(), 19, y + 3);
            draw(g, new ItemStack(order.item()).getHoverName(), 40, y + 7, 116, TEXT);
            draw(g, msg(order.automatic() ? "auto" : "manual"), 162, y + 7, 64, COLD);
            ratio(g, 234, y + 9, 80, order.done(), order.total(), GOOD);
            draw(g, raw(order.done() + " / " + order.total()), 320, y + 7, 48, GOOD);
        }
        if (r.orders().isEmpty()) {
            draw(g, msg("empty"), 18, 91, 354, GOOD);
            draw(g, msg("place"), 18, 111, 354, TEXT);
        }
        box(g, 8, 179, 376, 66);
        draw(g, msg("delivery", index.delivery), 17, 189, 170, GOOD);
        draw(g, msg("reserved", index.reserved), 195, 189, 178, COLD);
        draw(g, msg("route"), 17, 207, 356, MUTED);
        draw(g, msg("pause"), 17, 224, 356, MUTED);
    }
    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        var report = menu.report();
        if (report != null && report != index.current) {
            index.update(report);
            map.update(report);
            index.filter(text, mode, byAmount);
            first = Math.min(first, pages() - 1);
        }
        boolean alert = report != null && (flag(report) != null || !index.issues.isEmpty());
        frame(g, msg(report == null ? "scan" : alert ? "warning" : "live"), alert ? HOT : GOOD);
        toggle();
        if (report != null && !report.nodes().isEmpty()) {
            switch (tab) {
                case 0 -> home(g, report);
                case 1 -> stock(g, mx, my, report);
                case 2 -> matter(g, mx, my, report);
                case 3 -> sites(g, mx, my, report);
                case 4 -> orders(g, report);
                case 5 -> {
                    box(g, 8, 49, 376, 196);
                    map.draw(this, g, first, mx - leftPos, my - topPos, leftPos, topPos);
                }
            }
            panelAt(g, 7, 246, 387, 27);
            var message = flag(report);
            draw(g, message != null && tab != 0 ? message : msg("tip." + TABS.get(tab)),
                    16, 256, pages() > 1 ? 268 : 354, message == null || tab == 0 ? MUTED : HOT);
            if (pages() > 1) draw(g, raw((first + 1) + "/" + pages()), 318, 256, 31, TEXT);
        } else {
            box(g, 8, 49, 376, 196);
            draw(g, msg("scan"), 160, 133, 105, COLD);
        }
        finish(g, mx, my, pt);
    }
}
