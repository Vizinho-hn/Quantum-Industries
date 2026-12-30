package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.hydro.HydroGeneratorBlockEntity;
import br.com.quantumindustries.hydro.HydroMenu;
import br.com.quantumindustries.hydro.HydroModel;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The wheel turns with the water that the server reports. The lake is on the left and the stored energy on the right. */
public final class HydroScreen extends VisorScreen<HydroMenu> {
    private enum Page { VIEW, GATE, PORTS }
    private static final int STEP_X = VIEW_X + 26, STEP_Y = VIEW_Y + 31, STEP = 11;
    private Page page = Page.VIEW;

    public HydroScreen(HydroMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, 222, br.com.quantumindustries.core.ModBlocks.HYDRO_TURBINE.get()); }

    @Override protected void init() {
        super.init();
        sideTab(Icon.VIEW, "monitor", () -> page == Page.VIEW, () -> show(Page.VIEW));
        sideTab(Icon.GATE, "hydro.command", () -> page == Page.GATE, () -> show(Page.GATE));
        sideTab(Icon.PORTS, "connections", () -> page == Page.PORTS, () -> show(Page.PORTS));
        codexTab();
        if (page != Page.GATE) return;
        option("hydro.automatic", null, VIEW_X + 6, VIEW_Y + 7, 62, 16, () -> menu.automatic() && !menu.pumping(), () -> press(HydroMenu.AUTOMATIC));
        option("hydro.manual", null, VIEW_X + 68, VIEW_Y + 7, 40, 16, () -> !menu.automatic() && !menu.pumping(), () -> press(HydroMenu.GATE + opening()));
        option("hydro.pump", null, VIEW_X + 108, VIEW_Y + 7, 48, 16, menu::pumping, () -> press(HydroMenu.PUMP));
        option("hydro.close", "−", VIEW_X + 6, VIEW_Y + 30, 16, 16, () -> false, () -> press(HydroMenu.GATE + Math.max(0, opening() - 1)));
        option("hydro.open", "+", VIEW_X + 140, VIEW_Y + 30, 16, 16, () -> false, () -> press(HydroMenu.GATE + Math.min(HydroModel.GATE_STEPS, opening() + 1)));
    }

    private void show(Page target) {
        if (page == target) return;
        page = target;
        rebuildWidgets();
    }

    /** In automatic mode the first click continues from the opening in use. */
    private int opening() {
        double full = HydroModel.usefulFlow(menu.head());
        return !menu.automatic() ? menu.gate() : full == 0 ? 0
                : (int) Math.clamp(Math.round(HydroModel.GATE_STEPS * menu.flow() / full), 0, HydroModel.GATE_STEPS);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        int step = (int) Math.floor((event.x() - leftPos - STEP_X) / STEP);
        if (page == Page.GATE && event.button() == 0 && step >= 0 && step < HydroModel.GATE_STEPS
                && over(STEP_X, STEP_Y, HydroModel.GATE_STEPS * STEP, 14, (int) event.x(), (int) event.y())) {
            press(HydroMenu.GATE + step + 1);
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override String port(Direction face, Direction front) {
        return face == front ? "hydro.outlet" : face == front.getOpposite() ? "hydro.penstock"
                : face == Direction.UP ? "hydro.shaft" : "fixed";
    }

    private Component status() { return tr("hydro." + menu.condition().name().toLowerCase(Locale.ROOT)); }
    private static Component flow(double rate) { return Component.literal(Facility.grouped(Math.round(rate)) + " mB/t"); }
    private static Component energy(double rate) { return Component.literal(Facility.grouped(Math.round(rate)) + " FE/t"); }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        int tint = switch (menu.condition()) {
            case RUNNING -> GREEN;
            case PUMPING -> BLUE;
            case FULL, LAKE_FULL, CLOSED -> GREY;
            default -> RED;
        };
        window(g, tint);
        switch (page) {
            case VIEW -> {
                machine(g, "turbine", menu.power() == 0 ? 0 : Math.signum(menu.power()) * (6 + 14 * Math.min(1, Math.abs(menu.power()) / HydroModel.RATED_POWER)));
                gauge(g, false, menu.fill(), BLUE);
                gauge(g, true, menu.energy() / (double) HydroGeneratorBlockEntity.CAPACITY, 0xffcfa952);
            }
            case GATE -> {
                int open = opening();
                for (int i = 0; i < HydroModel.GATE_STEPS; i++) {
                    int x = leftPos + STEP_X + i * STEP, y = topPos + STEP_Y;
                    g.fill(x, y, x + STEP - 1, y + 14, i < open ? menu.automatic() ? BLUE : AMBER : 0xff232b36);
                }
                line(g, 54, tr("hydro.head"), Component.literal(String.format(Locale.ROOT, "%.0f m", menu.head())), INK);
                line(g, 67, tr("hydro.enters"), flow(menu.inflow()), INK);
                line(g, 80, tr("hydro.leaves"), flow(menu.outflow()), INK);
            }
            case PORTS -> ports(g, mx, my);
        }
        boolean moving = menu.power() != 0;
        reading(g, moving ? energy(menu.power()) : status(), menu.pumping() ? BLUE : moving ? AMBER : tint == RED ? RED : DIM);
        if (page == Page.VIEW && onGauge(false, mx, my))
            tooltip(g, mx, my, tr("hydro.lake").copy().append(": " + Math.round(100 * menu.fill()) + "%"), tr("hydro.lake_size", menu.area(), menu.cells()),
                    tr("hydro.on_lake").copy().append(": " + menu.turbines()));
        else if (page == Page.VIEW && onGauge(true, mx, my))
            tooltip(g, mx, my, tr("hydro.storage", Facility.grouped(menu.energy()), Facility.grouped(HydroGeneratorBlockEntity.CAPACITY)),
                    tr("hydro.sent").copy().append(": ").append(energy(menu.sent())));
        else if (onReading(mx, my)) {
            String step = switch (menu.condition()) {
                case NO_LAKE -> "intake";
                case NO_PIPE -> "pipe";
                case NO_GENERATOR -> "generator";
                default -> null;
            };
            if (step == null) tooltip(g, mx, my, status());
            else tooltip(g, mx, my, tr("hydro.step_" + step), tr("hydro.step_" + step + ".detail"));
        }
        finish(g, mx, my, partial);
    }
}
