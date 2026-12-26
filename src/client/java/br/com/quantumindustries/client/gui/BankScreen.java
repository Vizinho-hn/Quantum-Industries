package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.client.matter.MatterRecipes;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.BankMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.client.gui.WorkshopTheme.HOT;

/** Periodic inventory with six physical blueprint slots. Selection is local, orders are checked on the server. */
public final class BankScreen extends TerminalScreen<BankMenu> {
    private static final int PITCH = 17;
    private static final int[] STARTS = {1, 3, 11, 19, 37, 55, 87};
    private static final String[] SYMBOL = {"Cu", "Sn", "Fe", "SiO₂", "C", "♦"};

    /** Greyed cells are reference positions only. A stock index always comes from the server's symbol order. */
    private record Cell(int x, int y, int number, int stock, int color) {
        String symbol() { return stock < 0 ? Integer.toString(number) : ElementStock.SYMBOLS.get(stock); }
    }
    private static final List<Cell> TABLE = table();
    private static final int[][] TRACKS = orbits();

    private static int[][] orbits() {
        int[][] result = new int[3][128];
        for (int track = 0; track < result.length; track++) {
            double angle = track*Math.PI/3, cos = Math.cos(angle), sin = Math.sin(angle);
            for (int i = 0; i < 64; i++) {
                double u = 19*Math.cos(i*Math.PI/32), v = 7*Math.sin(i*Math.PI/32);
                result[track][i*2] = (int)Math.round(u*cos-v*sin);
                result[track][i*2+1] = (int)Math.round(u*sin+v*cos);
            }
        }
        return result;
    }

    private static List<Cell> table() {
        var cells = new ArrayList<Cell>();
        for (int row = 0; row < 7; row++) {
            int number = STARTS[row];
            for (int col = 0; col < 18; col++) {
                if ((row == 0 && col > 0 && col < 17) || (row == 1 || row == 2) && col > 1 && col < 12) continue;
                if (row >= 5 && col == 2) {
                    for (int i = 0; i < 15; i++)
                        cells.add(cell(3+i, row+2, number++, row == 5 ? 0xff72c6ff : 0xffb599ff));
                    continue;
                }
                int tint = switch (col) {
                    case 0 -> row == 0 ? GREEN : 0xffff8789;
                    case 1 -> 0xffffbe65;
                    case 12, 13, 14, 15 -> row < 3 && col >= 13 ? GREEN : 0xff7cb6fe;
                    case 16 -> 0xffe4dc81;
                    case 17 -> 0xffd798ef;
                    default -> 0xff54d4cb;
                };
                cells.add(cell(col, row, number++, tint));
            }
        }
        cells.add(new Cell(11, 165, 0, ElementStock.SYMBOLS.indexOf("Rs"), 0xffff7978));
        cells.add(new Cell(31, 165, 0, ElementStock.SYMBOLS.indexOf("Lz"), 0xff76a8ff));
        return List.copyOf(cells);
    }

    private static Cell cell(int col, int row, int number, int tint) {
        String symbol = switch (number) {
            case 1 -> "H"; case 6 -> "C"; case 7 -> "N"; case 8 -> "O";
            case 13 -> "Al"; case 14 -> "Si"; case 16 -> "S"; case 20 -> "Ca";
            case 22 -> "Ti"; case 26 -> "Fe"; case 27 -> "Co"; case 28 -> "Ni";
            case 29 -> "Cu"; case 30 -> "Zn"; case 47 -> "Ag"; case 50 -> "Sn";
            case 74 -> "W"; case 76 -> "Os"; case 78 -> "Pt"; case 79 -> "Au";
            case 82 -> "Pb"; case 92 -> "U";
            default -> "";
        };
        return new Cell(8 + PITCH*col, 28 + PITCH*row + (row >= 7 ? 4 : 0),
                number, ElementStock.SYMBOLS.indexOf(symbol), tint);
    }

    private int selected;
    private Cell pinned;
    private Button one, eight, cancel, pack;
    private boolean started;

    public BankScreen(BankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new ItemStack(ModItems.ATOMIC_BANK.get()));
    }

    @Override int bookY() { return 5; }
    @Override int recipesY() { return 30; }

    @Override void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        boolean card = x >= 320, output = y == 216;
        boolean focus = card && x == BankMenu.cardX(selected) && y == BankMenu.cardY(selected);
        int edge = focus ? CYAN : output ? 0xff44816c : card || x < 120 ? Stage.current().light : Stage.current().slotLight;
        plate(g, x-1, y-1, 18, 18, edge, output ? 0xff0b211f : Stage.current().slotDark);
        box(g, x, y, 16, 1, NIGHT);
    }

    private void action(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override protected void init() {
        super.init();
        for (int i = 0; i < MatterMaterial.ARCHIVE.size(); i++) {
            int n = i;
            tab("bank.choose." + MatterMaterial.ARCHIVE.get(i).getSerializedName(), SYMBOL[i],
                    BankMenu.cardX(i) - 4, BankMenu.cardY(i)+18, 24, 16, () -> selected == n, () -> {
                        started = true;
                        selected = n;
                        pinned = null;
                    });
        }
        one = tab("bank.one", "+1", 325, 171, 36, 16, () -> false, () -> action(BankMenu.ONE + selected));
        eight = tab("bank.eight", "+8", 364, 171, 37, 16, () -> false, () -> action(BankMenu.EIGHT + selected));
        cancel = tab("bank.cancel", null, 325, 189, 76, 16, () -> false, () -> action(BankMenu.CANCEL));
        pack = tab("bank.pack", null, 300, 235, 102, 16, () -> false, () -> action(BankMenu.PACK));
        tab("bio.run", null, 300, 217, 49, 16, () -> !menu.paused(), () -> action(BankMenu.RESUME));
        tab("bio.pause", null, 352, 217, 50, 16, menu::paused, () -> action(BankMenu.PAUSE));
    }

    private Cell at(double x, double y) {
        for (var cell : TABLE)
            if (cell.stock >= 0 && x >= cell.x && x < cell.x+16 && y >= cell.y && y < cell.y+16) return cell;
        return null;
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == 0 && menu.getCarried().isEmpty()) {
            var cell = at(logicalX(event.x())-leftPos, logicalY(event.y())-topPos);
            if (cell != null) {
                pinned = pinned == cell ? null : cell;
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    private void centered(GuiGraphicsExtractor g, String value, int x, int y, int w, float scale, int ink) {
        int size = Math.max(1, font.width(value));
        scale = Math.min(scale, (float)w/size);
        CodexTheme.drawScaledText(g, font, value, leftPos+x+Math.round((w-size*scale)/2), topPos+y, scale, ink);
    }

    private static int shade(int rgb, float intensity) {
        return 0xff000000 | (int)((rgb >> 16 & 255)*intensity) << 16
                | (int)((rgb >> 8 & 255)*intensity) << 8 | (int)((rgb & 255)*intensity);
    }

    private Cell ledger(GuiGraphicsExtractor g, int mx, int my) {
        var recipe = MatterMaterial.ARCHIVE.get(selected);
        Cell focus = at(mx-leftPos, my-topPos);
        if (focus == null) focus = pinned;
        if (focus == null) {
            for (var cell : TABLE) if (cell.stock >= 0 && recipe.units().containsKey(cell.symbol())) {
                focus = cell;
                if (menu.balance(cell.stock) < recipe.units().get(cell.symbol())) break;
            }
        }
        for (var cell : TABLE) {
            int x = cell.x, y = cell.y, color = cell.color;
            if (cell.stock < 0) {
                box(g, x, y, 16, 16, shade(color, .17f));
                box(g, x, y, 16, 1, shade(color, .33f));
                centered(g, cell.symbol(), x+1, y+5, 14, .7f, shade(color, .62f));
                continue;
            }
            int amount = menu.balance(cell.stock), need = recipe.units().getOrDefault(cell.symbol(), 0);
            int ink = need > 0 ? amount < need ? HOT : GREEN : color;
            int fill = cell == focus ? color : shade(color, amount > 0 ? .40f : .25f);
            plate(g, x, y, 16, 16, cell == focus ? WHITE : ink, fill);
            centered(g, cell.symbol(), x+1, y+2, 14, .82f, cell == focus ? NIGHT : color);
            centered(g, Integer.toString(amount), x+1, y+9, 14, .70f, cell == focus ? NIGHT : amount > 0 ? WHITE : DIM);
            if (need > 0) {
                box(g, x+12, y-1, 5, 4, NIGHT);
                box(g, x+13, y, 3, 2, ink);
            }
        }
        for (int i = 0; i < 2; i++) {
            int color = i == 0 ? 0xff72c6ff : 0xffb599ff;
            int y = 113 + PITCH*i;
            centered(g, i == 0 ? "57" : "89", 42, y, 16, .75f, color);
            centered(g, i == 0 ? "71" : "103", 42, y+8, 16, .75f, color);
            box(g, 53+i*3, 149, 1, 11+i*17, color);
            box(g, 53+i*3, 159+i*17, 5-i*3, 1, color);
        }
        centered(g, tr("bank.extra").getString(), 8, 154, 40, .78f, DIM);
        centered(g, tr("bank.table").getString(), 213, 33, 82, .92f, WHITE);
        if (focus != null) detail(g, focus, recipe.units().getOrDefault(focus.symbol(), 0));
        return focus;
    }

    private void detail(GuiGraphicsExtractor g, Cell cell, int need) {
        int amount = menu.balance(cell.stock), ink = cell.color;
        plate(g, 45, 28, 164, 48, Stage.current().slotLight, Stage.current().slotDark);
        atom(g, 69, 51, ink);
        plate(g, 93, 33, 32, 38, ink, shade(ink, .18f));
        centered(g, cell.number > 0 ? Integer.toString(cell.number) : "QI", 94, 37, 30, .85f, ink);
        centered(g, cell.symbol(), 95, 50, 28, 1.85f, WHITE);
        fitted(g, tr("bank.stock"), 131, 33, 72, .83f, ink);
        fitted(g, Component.literal(amount + " / " + ElementStock.LIMIT), 131, 44, 72, 1f, WHITE);
        box(g, 131, 55, 70, 3, Stage.current().slotLight);
        if (amount > 0) box(g, 131, 55, Math.max(1, 70*amount/ElementStock.LIMIT), 3, ink);
        fitted(g, need > 0 ? tr("bank.cost", need) : tr("bank.noselect"), 131, 62, 72, .85f,
                need == 0 ? DIM : amount >= need ? GREEN : HOT);
    }

    // A decorative atom, with three slow orbits while the bank is processing.
    private void atom(GuiGraphicsExtractor g, int x, int y, int color) {
        int offset = menu.draw() > 0 ? (int)(System.nanoTime()/65_000_000L % 64) : 0;
        int path = shade(color, .72f);
        for (int track = 0; track < TRACKS.length; track++) {
            int[] points = TRACKS[track];
            for (int i = 0; i < points.length; i+=2)
                box(g, x+points[i], y+points[i+1], 1, 1, path);
            int moving = 2*((offset + track*18)%64);
            box(g, x+points[moving]-1, y+points[moving+1]-1, 3, 3, WHITE);
        }
        plate(g, x-4, y-4, 9, 9, shade(color, .48f), color);
        box(g, x-2, y-2, 3, 3, WHITE);
    }

    private void ports(GuiGraphicsExtractor g) {
        panel(g, 7, 189, 114, 87);
        String input = (menu.layout() & 4) != 0 ? "bank.analyzer_input" : "bank.top";
        for (int i = 0; i < 2; i++) {
            boolean present = (menu.layout() & (1 << i)) != 0;
            int y = 194+22*i;
            fitted(g, tr(i == 0 ? "bank.split" : "bank.build"), 12, y, 62, .85f, !present ? HOT : i == 0 ? CYAN : GREEN);
            fitted(g, tr(present ? i == 0 ? input : "bank.bottom" : i == 0 ? "bank.left" : "bank.right"),
                    12, y+10, 62, .71f, present ? DIM : HOT);
        }
        int percent = menu.duration() == 0 ? 0 : menu.progress()*100/menu.duration();
        var caption = !menu.formula().isEmpty() ? menu.formula().getHoverName()
                : menu.working() < 0 ? tr("bank.in_out") : MatterMaterial.values()[menu.working()].sample().getHoverName();
        fitted(g, caption, 12, 241, 79, .85f, WHITE);
        fitted(g, Component.literal(percent+"%"), 94, 241, 22, .8f, GREEN);
        segments(g, 12, 251, 103, 9, percent, 100, menu.assembling() ? GREEN : CYAN);
        fitted(g, Component.literal(menu.draw()+" FE/t"), 12, 264, 54, .85f, GOLD);
        fitted(g, tr("plant.back"), 66, 264, 50, .78f, DIM);
    }

    private void archive(GuiGraphicsExtractor g) {
        panel(g, 317, 27, 92, 184);
        fitted(g, tr("bank.archive"), 325, 33, 61, .95f, WHITE);
        for (int i = 0; i < MatterMaterial.ARCHIVE.size(); i++) {
            int x = BankMenu.cardX(i), y = BankMenu.cardY(i);
            if (selected == i) plate(g, x-3, y-3, 22, 22, CYAN, DEEP);
            if (menu.pending() > 0 && menu.target() == i) box(g, x-5, y, 2, 16, GREEN);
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
        box(g, 323, 122, 80, 1, Stage.current().light);
        g.item(raw, leftPos+324, topPos+126);
        fitted(g, raw.getHoverName(), 342, 126, 61, .87f, WHITE);
        fitted(g, tr("bank.queue", menu.pending()), 342, 136, 61, .78f, GREEN);
        if (order) {
            fitted(g, Component.literal(entry.formula()), 325, 147, 58, .87f, CYAN);
            fitted(g, Component.literal(recipe.cost()+" FE  /  "+decimal(recipe.ticks()/20d)+" s"), 325, 159, 76, .83f, GOLD);
            if (entry == MatterMaterial.DIAMOND) g.item(entry.reagent(), leftPos+386, topPos+141);
        } else {
            var info = tr(recipe == null ? "bank.unknown" : !installed ? "bank.insert" : "bank.other");
            var lines = font.getSplitter().splitLines(info.getString(), 96, Style.EMPTY);
            for (int i = 0; i < Math.min(2, lines.size()); i++)
                fitted(g, Component.literal(lines.get(i).getString()), 325, 148+i*10, 76, .78f, GOLD);
        }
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
            case READY, SEALED, FORMING -> GREEN;
            case RECOVERING -> CYAN;
            case EMPTY, PAUSED, FEW -> DIM;
            case POWER -> GOLD;
            default -> HOT;
        };
        window(g, 0, 0, W, H);
        fitted(g, (menu.layout() & 4) != 0 ? tr("bank.integrated") : title, 11, 10, 109, 1, WHITE);
        int types = 0;
        for (int i = 0; i < ElementStock.SYMBOLS.size(); i++) if (menu.balance(i) > 0) types++;
        fitted(g, tr("bank.types", types, ElementStock.SYMBOLS.size()), 122, 10, 84, .87f, CYAN);
        fitted(g, Component.literal(menu.energy()+" FE"), 210, 10, 47, .89f, GOLD);
        segments(g, 258, 8, 38, 11, menu.energy(), AtomicBank.CAPACITY, GOLD);
        plate(g, 299, 6, 87, 15, Stage.current().slotLight, Stage.current().slotDark);
        box(g, 303, 11, 5, 5, tint);
        fitted(g, reason.text(), 312, 10, 71, .96f, tint);
        var shown = ledger(g, mx, my);
        if (shown != null && mx >= leftPos+93 && mx < leftPos+125 && my >= topPos+33 && my < topPos+71) {
            g.setTooltipForNextFrame(shown.number > 0 ? tr("bank.atomic_number", shown.number)
                    : tr("bank.special"), mx, my);
        }
        ports(g);
        archive(g);
        fitted(g, playerInventoryTitle, 128, 189, 158, .88f, DIM);
        panel(g, 294, 213, 115, 63);
        fitted(g, tr("bank.packing"), 301, 259, 100, .84f, DIM);
        for (int i = 0; i < 4; i++) {
            var slot = menu.getSlot(i < 2 ? i : i+6);
            if (!slot.hasItem() && mx >= leftPos+slot.x && mx < leftPos+slot.x+16 && my >= topPos+slot.y && my < topPos+slot.y+16)
                g.setTooltipForNextFrame(tr("bank.slot_"+(i < 2 ? i : i+6)), mx, my);
        }
        if (mx >= leftPos+210 && mx < leftPos+296 && my >= topPos+6 && my < topPos+22)
            g.setTooltipForNextFrame(Component.literal(menu.energy()+" / "+AtomicBank.CAPACITY+" FE"), mx, my);
        finish(g, mx, my, pt);
    }
}
