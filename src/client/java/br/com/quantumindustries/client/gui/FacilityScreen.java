package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.menu.FacilityMenu;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;
import static br.com.quantumindustries.facility.Facility.Action.*;

public final class FacilityScreen extends QuiMachineScreen<FacilityMenu> {
    private static final int GRID = 0xff243c40, CRT = 0xff0e1c24, MINT = 0xff8de7c0, BLUE = 0xff8ac0ee;
    private final Map<Facility.Action, Button> controls = new EnumMap<>(Facility.Action.class);
    private int page, materialPage;
    private Button earlier, later;
    private boolean visited;

    public FacilityScreen(FacilityMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, new ItemStack(inv.player.level().getBlockState(menu.position).getBlock()));
    }
    private void key(Facility.Action cmd, int x, int y, int w, String symbol) {
        var button = tab("facility." + cmd.name().toLowerCase(Locale.ROOT), symbol, x, y, w, 17,
                () -> cmd == PROJECT && menu.machine().projected() || cmd == START && menu.machine().enabled(),
                () -> {
                    if (minecraft.gameMode != null)
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, cmd.ordinal());
                });
        controls.put(cmd, button);
    }
    @Override protected void init() {
        super.init();
        if (!visited && menu.machine() != null) {
            page = menu.machine().complete() ? 0 : 1;
            visited = true;
        }
        tab("facility.work", null, 10, 29, 88, 16, () -> page == 0, () -> page = 0);
        tab("facility.drawing", null, 100, 29, 88, 16, () -> page == 1, () -> page = 1);
        tab("facility.bill", null, 190, 29, 90, 16, () -> page == 2, () -> page = 2);
        key(SMALLER, 290, 29, 19, "‹");
        key(LARGER, 363, 29, 19, "›");
        key(BELOW, 14, 240, 21, "–");
        key(ABOVE, 112, 240, 21, "+");
        key(PROJECT, 138, 240, 68, null);
        key(FIND, 208, 240, 54, null);
        key(BUILD, 264, 240, 60, null);
        key(FINS, 326, 240, 54, null);
        key(START, 14, 240, 67, null);
        key(STOP, 83, 240, 58, null);
        key(MODE, 143, 240, 64, null);
        key(ACCESS, 209, 240, 82, null);
        key(CLEAR, 293, 240, 87, null);
        earlier = tab("facility.earlier", "‹", 331, 240, 23, 17, () -> false, () -> materialPage--);
        later = tab("facility.later", "›", 356, 240, 23, 17, () -> false, () -> materialPage++);
    }
    private void keys(Facility m) {
        for (var entry : controls.entrySet()) {
            var button = entry.getValue();
            button.visible = switch (entry.getKey()) {
                case SMALLER, LARGER -> m.tiers() > 1;
                case BELOW, ABOVE, FIND, PROJECT, BUILD -> page == 1;
                case FINS -> page == 1 && m.plan().sockets() > 0;
                case START, STOP -> page == 0;
                case ACCESS -> page == 0 && m.hasAccess();
                case MODE -> page == 0 && m.settings() > 1;
                case CLEAR -> page == 0 && m.hasClear();
            };
        }
        controls.get(SMALLER).active = !m.locked() && m.tier() > 0;
        controls.get(LARGER).active = !m.locked() && m.tier() + 1 < m.tiers();
        controls.get(START).active = !m.enabled() && m.complete();
        controls.get(STOP).active = m.enabled();
        controls.get(FIND).active = m.problem() != null;
        int pages = Math.ceilDiv(m.plan().materials().size(), 12);
        materialPage = Math.clamp(materialPage, 0, Math.max(0, pages - 1));
        earlier.visible = later.visible = page == 2 && pages > 1;
        earlier.active = materialPage > 0;
        later.active = materialPage + 1 < pages;
    }
    private void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int ink) {
        g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, ink);
    }
    private void hover(GuiGraphicsExtractor g, int x, int y, int side, int mx, int my, Component what) {
        if (mx - leftPos >= x && my - topPos >= y && mx - leftPos < x + side && my - topPos < y + side)
            g.setTooltipForNextFrame(what, mx, my);
    }
    private void materials(GuiGraphicsExtractor g, Facility m) {
        int n = 0;
        for (var entry : m.plan().materials().entrySet()) {
            int i = n++ - materialPage * 12;
            if (i < 0 || i >= 12) continue;
            int x = 14 + (i / 6) * 184, y = 56 + (i % 6) * 20;
            var block = entry.getKey();
            int built = 0;
            for (var cell : m.plan().cells()) if (cell.block() == block && !cell.optional()
                    && cell.test(minecraft.level) == Blueprint.Fault.OK) built++;
            g.item(new ItemStack(block), leftPos + x, topPos + y);
            fitted(g, block.getName(), x + 20, y + 4, 114, .94f, TEXT);
            fitted(g, Component.literal(built + "/" + entry.getValue()), x + 138, y + 4, 37, .9f,
                    built >= entry.getValue() ? MINT : POWER);
        }
        fitted(g, tr("facility.optional", m.plan().sockets()), 16, 243, 290, 1f, COLD);
    }
    private void map(GuiGraphicsExtractor g, Facility m, int mx, int my) {
        var plan = m.plan();
        int minX = menu.position.getX(), minZ = menu.position.getZ(), maxX = minX, maxZ = minZ;
        for (var cell : plan.cells()) {
            minX = Math.min(minX, cell.pos().getX());
            maxX = Math.max(maxX, cell.pos().getX());
            minZ = Math.min(minZ, cell.pos().getZ());
            maxZ = Math.max(maxZ, cell.pos().getZ());
        }
        int step = Math.min(31, 124 / (1 + Math.max(maxX - minX, maxZ - minZ)));
        int x0 = 76 - step * (1 + maxX - minX) / 2, y0 = 118 - step * (1 + maxZ - minZ) / 2;
        box(g, 12, 54, 129, 127, CRT);
        for (var cell : plan.cells()) {
            if (cell.layer() != m.layer()) continue;
            var p = cell.pos();
            int x = x0 + (p.getX() - minX) * step, y = y0 + (p.getZ() - minZ) * step;
            var fault = cell.test(minecraft.level);
            var extra = cell.optional() && fault == Blueprint.Fault.OK && minecraft.level.isEmptyBlock(p);
            int ink = switch (fault) {
                case OK -> extra ? BLUE : cell.block() == Blocks.AIR ? GRID : MINT;
                case MISSING -> POWER;
                case UNLOADED -> MUTED;
                default -> HOT;
            };
            box(g, x, y, step - 1, step - 1, ink);
            if (step > 6) box(g, x + 1, y + 1, step - 3, step - 3, GRID);
            if (step > 17 && cell.block() != Blocks.AIR)
                g.item(new ItemStack(cell.block()), leftPos + x + step / 2 - 8, topPos + y + step / 2 - 8);
            var label = cell.block().getName().copy().append(" • " + p.toShortString());
            if (cell.face() != null) label.append(" • ").append(tr("facility." + cell.face().getName()));
            hover(g, x, y, step, mx, my, label);
        }
        if (m.layer() == 0) {
            int x = x0 + (menu.position.getX() - minX) * step, y = y0 + (menu.position.getZ() - minZ) * step;
            box(g, x, y, step - 1, step - 1, 0xffad83dd);
            if (step > 17) g.item(new ItemStack(m.getBlockState().getBlock()), leftPos + x + step / 2 - 8, topPos + y + step / 2 - 8);
            hover(g, x, y, step, mx, my, title);
        }
        fitted(g, tr("facility.top", m.layer()), 151, 59, 217, 1f, ACCENT);
        fitted(g, tr("facility.match", m.matched(), plan.required()), 151, 77, 216, 1f, MINT);
        bar(g, 151, 90, 219, 6, m.matched(), plan.required(), GOOD);
        String[] tips = {"needed", "wrong", "upgrade", "origin"};
        int[] inks = {POWER, HOT, BLUE, 0xffd4acff};
        for (int i = 0; i < tips.length; i++) {
            box(g, 151, 106 + i * 14, 6, 6, inks[i]);
            fitted(g, tr("facility." + tips[i]), 163, 105 + i * 14, 208, .93f, TEXT);
        }
        fitted(g, tr("facility.hover"), 151, 166, 218, .9f, MUTED);
        fitted(g, tr("facility.layer", m.layer()), 44, 245, 62, 1f, TEXT);
    }
    private void work(GuiGraphicsExtractor g, Facility m) {
        box(g, 13, 55, 153, 125, CRT);
        fitted(g, tr("facility.energy"), 20, 63, 132, .93f, POWER);
        fitted(g, Component.literal(m.charge() + " / " + ServiceHatch.CAPACITY + " FE"), 20, 75, 138, .94f, TEXT);
        bar(g, 20, 87, 137, 6, m.charge(), ServiceHatch.CAPACITY, POWER);
        fitted(g, tr("facility.coolant", m.supply()), 20, 101, 137, .93f, COLD);
        fitted(g, tr("facility.return", m.returns()), 20, 114, 138, .94f, TEXT);
        fitted(g, tr("facility.heat", m.heat() / 10), 20, 132, 138, .93f, HOT);
        bar(g, 20, 145, 137, 6, m.heat(), 1000, m.heat() > 650 ? HOT : GOOD);
        fitted(g, tr("facility.sinks", m.fins()), 20, 160, 138, .9f, MINT);
        for (int i = 0; i < 4; i++) fitted(g, m.line(i), 176, 61 + i * 17, 198, .96f, i == 0 ? ACCENT : TEXT);
        fitted(g, tr("facility.paid", m.cost(), m.used()), 176, 131, 198, .9f, COLD);
        bar(g, 176, 146, 197, 7, m.progress(), m.duration(), MINT);
        var profile = m.settings() == 1 ? tr("facility.elapsed", m.progress(), m.duration())
                : tr("facility." + m.id() + ".mode." + m.mode());
        fitted(g, profile, 176, 161, 198, .94f, POWER);
    }
    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        var m = menu.machine();
        if (m == null || minecraft.level == null) return;
        keys(m);
        int ink = switch (m.statusState()) {
            case IDLE -> MUTED;
            case WORKING -> MINT;
            case READY -> GOOD;
            default -> HOT;
        };
        frame(g, m.condition().text(), ink);
        var plan = m.plan();
        fitted(g, Component.literal(plan.width() + "×" + plan.depth() + "×" + plan.height()), 313, 34, 47, .91f, TEXT);
        panelAt(g, 7, 48, 377, 140);
        panelAt(g, 7, 191, 387, 82);
        fitted(g, m.problem() == null ? m.statusDetail() : m.statusDetail().copy().append(
                m.problem().face() == null ? Component.empty() : Component.literal(" • ").append(tr("facility." + m.problem().face().getName()))),
                15, 201, 361, 1f, m.problem() != null ? POWER : ink);
        fitted(g, switch (page) {
            case 1 -> tr("facility.guide");
            case 2 -> tr("facility.checklist");
            default -> m.line(4);
        }, 15, 219, 362, .95f, COLD);
        if (page == 1) map(g, m, mx, my);
        else if (page == 2) materials(g, m);
        else work(g, m);
        finish(g, mx, my, pt);
    }
}
