package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.matter.MatterRecipes;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.BankMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** Six ledger windows and six physical card slots. Selection is local, orders are checked on the server. */
public final class BankScreen extends QuiMachineScreen<BankMenu> {
    private static final int[] INK = {0xfff7a572, 0xffbddcde, 0xffece2d0, 0xffcaa6ef, 0xff84ddff, 0xffc6c6b4};
    private static final int WINDOWS = 6, PAGES = Math.ceilDiv(ElementStock.SYMBOLS.size(), WINDOWS);
    private static final String[] SYMBOL = {"Cu", "Sn", "Fe", "SiO₂", "C", "♦"};
    private int selected, page;
    private Button one, eight, cancel, pack;
    private boolean started;

    public BankScreen(BankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new ItemStack(ModItems.ATOMIC_BANK.get()));
    }

    private void action(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }
    @Override protected void init() {
        super.init();
        for (int i = 0; i < MatterMaterial.ARCHIVE.size(); i++) {
            int n = i;
            tab("bank.choose." + MatterMaterial.ARCHIVE.get(i).getSerializedName(), SYMBOL[i],
                    BankMenu.cardX(i) - 4, 163, 24, 17, () -> selected == n, () -> selected = n);
        }
        tab("bank.more", "›", 246, 30, 15, 13, () -> false, () -> page = (page + 1) % PAGES);
        one = tab("bank.one", "+1", 198, 163, 39, 17, () -> false, () -> action(BankMenu.ONE + selected));
        eight = tab("bank.eight", "+8", 240, 163, 39, 17, () -> false, () -> action(BankMenu.EIGHT + selected));
        cancel = tab("bank.cancel", null, 283, 163, 91, 17, () -> false, () -> action(BankMenu.CANCEL));
        pack = tab("bank.pack", null, 15, 216, 99, 16, () -> false, () -> action(BankMenu.PACK));
        tab("bio.run", null, 15, 235, 47, 17, () -> !menu.paused(), () -> action(BankMenu.RESUME));
        tab("bio.pause", null, 65, 235, 49, 17, menu::paused, () -> action(BankMenu.PAUSE));
    }
    private void lane(GuiGraphicsExtractor g, int index, int y) {
        var stack = menu.getSlot(index).getItem();
        var name = stack.isEmpty() ? tr("bank.slot_" + index) : stack.getHoverName();
        fitted(g, name, index < 2 ? 36 : 295, y, index < 2 ? 73 : 82, .91f, stack.isEmpty() ? MUTED : TEXT);
    }

    private void ledger(GuiGraphicsExtractor g, int mx, int my) {
        panelAt(g, 118, 27, 147, 93);
        fitted(g, tr("bank.ledger", ElementStock.LIMIT), 125, 33, 98, .91f, COLD);
        fitted(g, Component.literal((page + 1) + "/" + PAGES), 226, 33, 18, .86f, MUTED);
        for (int i = page * WINDOWS; i < Math.min((page + 1) * WINDOWS, ElementStock.SYMBOLS.size()); i++) {
            String symbol = ElementStock.SYMBOLS.get(i);
            int cell = i % WINDOWS, x = 124 + 46 * (cell % 3), y = 46 + 23 * (cell / 3), amount = menu.balance(i);
            var material = MatterMaterial.ARCHIVE.get(selected);
            int need = material.units().getOrDefault(symbol, 0);
            int ink = need == 0 ? INK[cell] : amount >= need ? GOOD : HOT;
            int left = leftPos + x, top = topPos + y;
            g.fill(left - 1, top - 1, left + 42, top + 20, need == 0 ? 0xff14181a : ink);
            g.fill(left, top, left + 41, top + 19, 0xff1c2526);
            fitted(g, Component.literal(symbol), x + 2, y + 3, 13, .92f, INK[cell]);
            fitted(g, Component.literal(Integer.toString(amount)), x + 16, y + 3, 24, .86f, TEXT);
            bar(g, x + 2, y + 13, 37, 5, amount, ElementStock.LIMIT, ink);
            if (mx >= left && mx < left + 42 && my >= top && my < top + 20)
                g.setTooltipForNextFrame(tr("bank.details", symbol, amount, ElementStock.LIMIT, need), mx, my);
        }
        int percent = menu.duration() == 0 ? 0 : menu.progress() * 100 / menu.duration();
        var caption = !menu.formula().isEmpty() ? menu.formula().getHoverName() : menu.working() < 0 ? tr("bank.in_out") : MatterMaterial.values()[menu.working()].sample().getHoverName();
        fitted(g, caption, 124, 94, 104, .86f, TEXT);
        fitted(g, Component.literal(percent + "%"), 231, 94, 27, .85f, GOOD);
        bar(g, 124, 106, 135, 7, percent, 100, menu.assembling() ? POWER : COLD);
    }
    private void archive(GuiGraphicsExtractor g) {
        panelAt(g, 7, 122, 177, 66);
        panelAt(g, 186, 122, 198, 66);
        fitted(g, tr("bank.archive"), 15, 129, 161, .9f, ACCENT);
        for (int i = 0; i < MatterMaterial.ARCHIVE.size(); i++) {
            int x = leftPos + BankMenu.cardX(i);
            if (selected == i) g.fill(x - 3, topPos + 139, x + 19, topPos + 161, 0xffc79758);
            if (menu.pending() > 0 && menu.target() == i) g.fill(x, topPos + 182, x + 16, topPos + 184, GOOD);
        }
        var entry = MatterMaterial.ARCHIVE.get(selected);
        var raw = entry.sample();
        var recipe = MatterRecipes.rates().synthesis().get(entry);
        boolean installed = entry.permits(menu.getSlot(AtomicBank.CARDS + selected).getItem());
        boolean order = installed && recipe != null && (menu.pending() == 0 || menu.target() == selected);
        one.active = order && menu.pending() < AtomicBank.MAX_ORDER;
        eight.active = order && menu.pending() <= AtomicBank.MAX_ORDER - 8;
        cancel.active = menu.pending() > 0;
        pack.active = !cancel.active && menu.working() < 0 && menu.formula().isEmpty() && !menu.getSlot(AtomicBank.RETURN).hasItem()
                && java.util.stream.IntStream.range(0, ElementStock.SYMBOLS.size()).anyMatch(i -> menu.balance(i) > 0);
        g.item(raw, leftPos + 196, topPos + 128);
        fitted(g, raw.getHoverName(), 216, 132, 97, .94f, TEXT);
        fitted(g, tr("bank.queue", menu.pending()), 316, 132, 59, .9f, GOOD);
        Component info = recipe == null ? tr("bank.unknown") : !installed ? tr("bank.insert") : !order ? tr("bank.other")
                : Component.literal(entry.formula() + "  •  " + recipe.cost() + " FE  •  " + decimal(recipe.ticks() / 20d) + " s");
        fitted(g, info, 198, 149, entry == MatterMaterial.DIAMOND ? 154 : 177, .91f, order ? COLD : ACCENT);
        if (entry == MatterMaterial.DIAMOND) g.item(entry.reagent(), leftPos + 357, topPos + 143);
    }
    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        if (!started) {
            started = true;
            if (menu.pending() > 0) selected = menu.target();
            else for (int i = 0; i < MatterMaterial.ARCHIVE.size(); i++)
                if (menu.getSlot(AtomicBank.CARDS + i).hasItem()) { selected = i; break; }
        }
        var reason = menu.reason();
        int tint = switch (reason) {
            case READY, SEALED, FORMING -> GOOD;
            case RECOVERING -> COLD;
            case EMPTY, PAUSED, FEW -> IDLE;
            case POWER -> POWER;
            default -> HOT;
        };
        frame(g, reason.text(), tint);
        labBadge(g, 3);
        panelAt(g, 7, 27, 109, 93);
        panelAt(g, 267, 27, 117, 93);
        for (int i = 0; i < 2; i++) {
            int x = i == 0 ? 15 : 275;
            boolean present = (menu.layout() & 1 << i) != 0;
            lamp(g, leftPos + x, topPos + 33, present ? GOOD : HOT);
            fitted(g, tr(i == 0 ? "bank.split" : "bank.build"), x + 13, 34, 81, .92f, present ? TEXT : HOT);
            lane(g, i == 0 ? 0 : 8, 53);
            lane(g, i == 0 ? 1 : 9, 79);
            fitted(g, tr(present ? i == 0 ? "bank.top" : "bank.bottom" : i == 0 ? "bank.left" : "bank.right"),
                    x, 102, 94, .86f, present ? MUTED : HOT);
        }
        ledger(g, mx, my);
        archive(g);
        fitted(g, tr("bank.packing"), 15, 260, 99, .80f, MUTED);
        fitted(g, tr("energy"), 298, 201, 89, .9f, COLD);
        fitted(g, Component.literal(menu.energy() + " / " + AtomicBank.CAPACITY), 298, 215, 92, .92f, TEXT);
        bar(g, 298, 227, 91, 8, menu.energy(), AtomicBank.CAPACITY, POWER);
        fitted(g, Component.literal(menu.draw() + " FE/t"), 298, 240, 56, .95f, POWER);
        fitted(g, tr("plant.back"), 298, 255, 57, .86f, MUTED);
        finish(g, mx, my, pt);
    }
}
