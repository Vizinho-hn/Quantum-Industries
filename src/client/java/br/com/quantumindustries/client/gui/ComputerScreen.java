package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.Station;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;
import static br.com.quantumindustries.menu.ComputerMenu.*;

public final class ComputerScreen extends QuiMachineScreen<ComputerMenu> {
    private static final int PHOSPHOR = 0xffa8eacf, TUBE = 0xff132827, GRID = 0xff254341;
    private static final String[] PROGRAMS = {"Cu", "Sn", "Fe", "SiO₂", "C", "♦"};
    private final Button[] choices = new Button[RequestPart.ALL.size()];
    private final Button[] remove = new Button[QuantumComputer.QUEUE], move = new Button[QuantumComputer.QUEUE];
    private final ItemStack[] icons = RequestPart.ALL.stream().map(RequestPart::icon).toArray(ItemStack[]::new);
    private Button submit, keep, stop;
    private int page, part, amount;
    private boolean selected;

    public ComputerScreen(ComputerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new ItemStack(ModItems.QUANTUM_COMPUTER.get()));
    }
    private void action(int button) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }
    private void row(int i, boolean cancel) {
        var order = menu.row(i);
        if (order != null) action(rowAction(order, cancel));
    }
    private void page(int which) {
        page = which;
        for (var choice : choices) choice.visible = page == 1;
        for (int i = 0; i < remove.length; i++) {
            remove[i].visible = page == 0 && menu.row(i) != null;
            move[i].visible = remove[i].visible && i > 0;
        }
    }
    private void choose(int index) {
        part = Math.floorMod(index, icons.length);
        selected = true;
    }
    private Button choice(int index) {
        var item = icons[index];
        var btn = new Button(Button.builder(item.getHoverName(), button -> { choose(index); page(0); })
                .bounds(leftPos + 195 + 18 * (index % 10), topPos + 49 + 21 * (index / 10), 18, 19)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                int ink = isHoveredOrFocused() ? ACCENT : index == part ? PHOSPHOR : GRID;
                g.fill(getX(), getY(), getX() + 18, getY() + 19, ink);
                g.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 18, TUBE);
                g.item(item, getX() + 1, getY() + 1);
            }
        };
        btn.setTooltip(Tooltip.create(item.getHoverName()));
        return addRenderableWidget(btn);
    }
    @Override protected void init() {
        super.init();
        tab("central.open", null, 297, 253, 56, 16, () -> false, () -> action(FACTORY));
        tab("cpu.queue", null, 193, 31, 48, 14, () -> page == 0, () -> page(0));
        tab("cpu.parts", null, 243, 31, 74, 14, () -> page == 1, () -> page(1));
        tab("cpu.network", null, 319, 31, 59, 14, () -> page == 2, () -> page(2));
        for (int i = 0; i < choices.length; i++) choices[i] = choice(i);
        for (int i = 0; i < move.length; i++) {
            int n = i;
            move[i] = tab("cpu.first", "↑", 343, 47 + 17 * i, 16, 16, () -> false, () -> row(n, false));
            remove[i] = tab("cpu.cancel", "×", 361, 47 + 17 * i, 16, 16, () -> false, () -> row(n, true));
        }
        tab("cpu.prev", "‹", 14, 131, 17, 19, () -> false, () -> choose(part - 1));
        tab("cpu.next", "›", 159, 131, 17, 19, () -> false, () -> choose(part + 1));
        for (int i = 0; i < AMOUNTS.size(); i++) {
            int qty = i;
            tab("cpu.amount", Integer.toString(AMOUNTS.get(i)), 14 + 23 * i, 160, 22, 18, () -> amount == qty,
                    () -> amount = qty);
        }
        submit = tab("cpu.submit", null, 109, 160, 67, 18, () -> false, () -> {
            action(command(ORDER, part, amount));
            page(0);
        });
        tab("bio.run", null, 15, 215, 48, 16, () -> !menu.paused(), () -> action(RESUME));
        tab("bio.pause", null, 65, 215, 49, 16, menu::paused, () -> action(PAUSE));
        keep = tab("cpu.keep", null, 15, 234, 99, 16, () -> false, () -> action(command(KEEP, part, amount)));
        stop = tab("cpu.stop", null, 15, 234, 99, 16, () -> true, () -> action(FORGET));
        tab("cpu.export", null, 15, 253, 99, 16, menu::exporting, () -> action(menu.exporting() ? CLOSE : OPEN));
        page(page);
    }
    private void monitor(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int sx = leftPos + x, sy = topPos + y;
        g.fill(sx, sy, sx + w, sy + h, 0xff090f13);
        g.fill(sx + 1, sy + 1, sx + w - 1, sy + h - 1, TUBE);
        for (int i = 3; i < h - 1; i += 4) g.fill(sx + 2, sy + i, sx + w - 2, sy + i + 1, 0xff172e2c);
    }
    private void queue(GuiGraphicsExtractor g) {
        if (menu.queued() == 0) {
            fitted(g, tr("cpu.empty"), 203, 59, 166, 1f, PHOSPHOR);
            fitted(g, tr("cpu.how"), 203, 74, 166, .89f, MUTED);
            fitted(g, tr("cpu.count", menu.delivered(), menu.operations()), 203, 96, 166, .88f, COLD);
        }
        for (int i = 0; i < menu.queued(); i++) {
            var order = menu.row(i);
            var icon = icons[order.part().ordinal()];
            int y = 47 + 17 * i;
            if (menu.occupied() && menu.active() == order.serial())
                g.fill(leftPos + 194, topPos + y, leftPos + 341, topPos + y + 16, GRID);
            g.item(icon, leftPos + 196, topPos + y);
            fitted(g, icon.getHoverName(), 215, y + 4, 92, .88f, order.automatic() ? POWER : TEXT);
            fitted(g, Component.literal(order.delivered() + "/" + order.total()), 311, y + 4, 29, .85f, PHOSPHOR);
        }
    }
    private void network(GuiGraphicsExtractor g, int mx, int my) {
        fitted(g, tr("cpu.connected", menu.devices(), menu.cables()), 197, 50, 177, .88f, PHOSPHOR);
        int i = 0;
        for (var station : Station.values()) {
            if ((menu.stations() & 1 << station.ordinal()) == 0) continue;
            int x = 197 + 18 * i++;
            var machine = new ItemStack(station.block());
            g.item(machine, leftPos + x, topPos + 61);
            hover(g, mx, my, x, 61, 17, 17, machine.getHoverName());
        }
        if (menu.banks() == 0) {
            fitted(g, tr("cpu.no_bank"), 197, 83, 176, .9f, COLD);
            fitted(g, tr("cpu.bank_how"), 197, 98, 176, .84f, MUTED);
            return;
        }
        int slot = 197 + 18 * i;
        g.item(new ItemStack(ModItems.ATOMIC_BANK.get()), leftPos + slot, topPos + 61);
        hover(g, mx, my, slot, 61, 17, 17, tr("cpu.banks", menu.banks()));
        fitted(g, tr("cpu.stock_label"), 197, 85, 34, .79f, COLD);
        fitted(g, tr("cpu.cards_label"), 197, 104, 34, .79f, ACCENT);
        for (i = 0; i < PROGRAMS.length; i++) {
            int x = 235 + 24 * i;
            fitted(g, Component.literal(ElementStock.SYMBOLS.get(i)), x, 80, 23, .87f, COLD);
            fitted(g, Component.literal(Integer.toString(menu.balance(i))), x, 91, 23, .86f, TEXT);
            boolean installed = (menu.archive() & 1 << i) != 0;
            fitted(g, Component.literal(PROGRAMS[i]), x, 104, 22, .85f, installed ? GOOD : EDGE);
            hover(g, mx, my, x, 102, 23, 12, tr(installed ? "cpu.known" : "cpu.absent",
                    MatterMaterial.ARCHIVE.get(i).sample().getHoverName()));
        }
    }
    private void hover(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, Component label) {
        if (mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h)
            g.setTooltipForNextFrame(label, mx, my);
    }
    private void track(GuiGraphicsExtractor g, int mx, int my, int tint) {
        monitor(g, 192, 127, 187, 56);
        var status = menu.state().text();
        fitted(g, status, 199, 133, 138, .92f, tint);
        fitted(g, Component.literal(menu.progress() + "%"), 345, 133, 28, .86f, PHOSPHOR);
        if (menu.hint() != Items.AIR) {
            var icon = new ItemStack(menu.hint());
            g.item(icon, leftPos + 198, topPos + 143);
            var label = Component.literal(menu.deficit() == 0 ? "" : menu.deficit() + "× ").append(icon.getHoverName());
            fitted(g, label, 219, 147, 153, .92f, TEXT);
        } else fitted(g, tr("cpu.wiring"), 199, 147, 171, .89f, MUTED);
        bar(g, 198, 161, 174, 5, menu.progress(), 100, tint);
        var cost = menu.steps() == 0 ? tr("cpu.count", menu.delivered(), menu.operations())
                : tr("cpu.quote", menu.steps(), menu.quote());
        fitted(g, cost, 199, 170, 171, .84f, COLD);
        hover(g, mx, my, 198, 169, 175, 12, tr("cpu.estimate"));
    }
    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        if (!selected && menu.queued() > 0) choose(menu.row(0).part().ordinal());
        int tint = switch (menu.state()) {
            case RUNNING -> PHOSPHOR;
            case COMPLETE -> GOOD;
            case IDLE, PAUSED, CANCELLED -> IDLE;
            case POWER, CELL_POWER -> POWER;
            default -> HOT;
        };
        frame(g, menu.state().text(), tint);
        labBadge(g, 4);
        panelAt(g, 7, 27, 178, 93);
        fitted(g, tr("cpu.stock"), 15, 34, 116, .95f, ACCENT);
        fitted(g, tr("cpu.delivery"), 15, 98, 78, .9f, GOOD);
        fitted(g, tr("cpu.top"), 132, 34, 45, .80f, MUTED);
        panelAt(g, 188, 27, 196, 93);
        monitor(g, 192, 46, 188, 70);
        page(page);
        if (page == 0) queue(g);
        if (page == 2) network(g, mx, my);
        panelAt(g, 7, 122, 178, 66);
        panelAt(g, 188, 122, 196, 66);
        g.item(icons[part], leftPos + 35, topPos + 132);
        fitted(g, icons[part].getHoverName(), 54, 136, 101, .91f, TEXT);
        hover(g, mx, my, 35, 132, 119, 18, icons[part].getHoverName());
        submit.active = menu.queued() < QuantumComputer.QUEUE;
        keep.visible = menu.keep() < 0;
        stop.visible = !keep.visible;
        if (stop.visible) stop.setTooltip(Tooltip.create(tr("cpu.running_keep", menu.threshold(),
                icons[menu.keep()].getHoverName())));
        track(g, mx, my, tint);
        fitted(g, tr("energy"), 298, 201, 89, .9f, COLD);
        fitted(g, Component.literal(menu.energy() + " / " + QuantumComputer.CAPACITY), 298, 215, 92, .92f, TEXT);
        bar(g, 298, 227, 91, 8, menu.energy(), QuantumComputer.CAPACITY, POWER);
        fitted(g, tr("cpu.fee", menu.fee()), 298, 240, 82, .82f, POWER);
        finish(g, mx, my, pt);
    }
}
