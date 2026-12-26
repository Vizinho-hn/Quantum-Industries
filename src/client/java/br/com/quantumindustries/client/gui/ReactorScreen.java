package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.CoreReactor;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.FissionPlant;
import br.com.quantumindustries.facility.FusionPlant;
import br.com.quantumindustries.facility.GeneratorFacility;
import br.com.quantumindustries.facility.GeothermalPlant;
import br.com.quantumindustries.facility.OperatingCurve;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.menu.FacilityMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.facility.Facility.Action.*;

/** The large generators. Coolant is on the left and the energy waiting to leave is on the right. */
public final class ReactorScreen extends VisorScreen<FacilityMenu> {
    private enum Page { VIEW, PLAN, LIST, PLASMA }
    private static final int ROW = 140, SECOND = 161, MAP = 88, CELL = 40, COLUMNS = 4, ROWS = 5;
    private Page page;
    private Button start, stop, lower, raise, find, smaller, larger;
    private int scroll;
    private boolean remote;
    private PlasmaLens lens;
    private final ItemStack[] cylinders;

    public ReactorScreen(FacilityMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 188, inventory.player.level().getBlockState(menu.position).getBlock());
        page = menu.machine().complete() ? Page.VIEW : Page.PLAN;
        cylinders = menu.machine() instanceof FusionPlant ? new ItemStack[]{
                new ItemStack(ModItems.DEUTERIUM_CYLINDER.get()), new ItemStack(ModItems.HELIUM3_CYLINDER.get()),
                new ItemStack(ModItems.HELIUM4_CYLINDER.get()), new ItemStack(ModItems.EMPTY_CYLINDER.get())
        } : new ItemStack[0];
    }

    @Override protected void init() {
        super.init();
        remote = menu.remote();
        start = stop = lower = raise = find = smaller = larger = null;
        sideTab(Icon.VIEW, "facility.work", () -> page == Page.VIEW, () -> show(Page.VIEW));
        sideTab(Icon.PLAN, "facility.drawing", () -> page == Page.PLAN, () -> show(Page.PLAN));
        sideTab(Icon.LIST, "facility.bill", () -> page == Page.LIST, () -> show(Page.LIST));
        lens = null;
        if (menu.machine() instanceof FusionPlant plant) {
            sideTab(Icon.ATOM, "fusion.tab", () -> page == Page.PLASMA, () -> show(Page.PLASMA));
            if (page == Page.PLASMA) lens = addRenderableWidget(new PlasmaLens(plant,
                    leftPos + VIEW_X + 17, topPos + VIEW_Y + 2, VIEW_W - 34, VIEW_H - 4));
        }
        if (!menu.remote()) codexTab();
        if (page == Page.VIEW) operation();
        else if (page == Page.PLAN && !menu.remote()) construction();
    }

    private void operation() {
        var m = menu.machine();
        start = option("facility.start", null, VIEW_X, ROW, VIEW_W, 18, () -> start.active, () -> send(START));
        stop = option("facility.stop", null, VIEW_X, ROW, VIEW_W, 18, () -> false, () -> send(STOP));
        if (menu.remote()) return;
        if (!(m instanceof OperatingCurve.Instrument sensor)) {
            variable("facility.mode", () -> tr("generator.mode." + m.mode()), VIEW_X, SECOND, VIEW_W, 16, () -> false, () -> send(MODE));
            return;
        }
        lower = option("curve.lower", "−", VIEW_X, SECOND, 16, 16, () -> false, () -> press(FacilityMenu.DOWN));
        raise = option("curve.raise", "+", VIEW_X + 88, SECOND, 16, 16, () -> false, () -> press(FacilityMenu.UP));
        option("curve.cooling", null, VIEW_X + 108, SECOND, 54, 16, sensor::coolingEnabled, () -> press(FacilityMenu.OPTION + m.settings()));
    }

    private void construction() {
        smaller = option("facility.smaller", "‹", VIEW_X + 98, VIEW_Y + 5, 14, 14, () -> false, () -> send(SMALLER));
        larger = option("facility.larger", "›", VIEW_X + 144, VIEW_Y + 5, 14, 14, () -> false, () -> send(LARGER));
        option("facility.below", "−", VIEW_X + 98, VIEW_Y + 24, 14, 14, () -> false, () -> send(BELOW));
        option("facility.above", "+", VIEW_X + 144, VIEW_Y + 24, 14, 14, () -> false, () -> send(ABOVE));
        option("facility.project", null, VIEW_X, ROW, 80, 18, () -> menu.machine().projected(), () -> send(PROJECT));
        find = option("facility.find", null, VIEW_X + 82, ROW, 80, 18, () -> false, () -> send(FIND));
        option("facility.build", null, VIEW_X, SECOND, 80, 18, () -> false, () -> send(BUILD));
        option("facility.fins", null, VIEW_X + 82, SECOND, 80, 18, () -> false, () -> send(FINS)).active = menu.machine().plan().sockets() > 0;
    }

    private void show(Page target) {
        if (page == target) return;
        page = target;
        scroll = 0;
        rebuildWidgets();
    }

    private void send(Facility.Action action) { press(action.ordinal()); }

    private void keys(Facility m) {
        // The server tells the distance only after the window opens.
        if (remote != menu.remote()) rebuildWidgets();
        if (start != null) {
            start.visible = !m.enabled();
            start.active = m.operational();
            stop.visible = m.enabled();
        }
        if (lower != null) {
            lower.active = m.mode() > 0;
            raise.active = m.mode() + 1 < m.settings();
        }
        if (find != null) {
            find.active = m.problem() != null;
            smaller.active = !m.locked() && m.tier() > 0;
            larger.active = !m.locked() && m.tier() + 1 < m.tiers();
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (lens != null && lens.mouseScrolled(x, y, dx, dy)) return true;
        if (page != Page.LIST) return super.mouseScrolled(x, y, dx, dy);
        scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, Math.ceilDiv(menu.machine().plan().materials().size(), COLUMNS) - ROWS));
        return true;
    }

    @Override String port(Direction face, Direction front) { return "fixed"; }

    private static String view(Facility m) {
        return m instanceof FusionPlant ? "tokamak" : m instanceof FissionPlant ? "fission" : m instanceof CoreReactor ? "core" : m instanceof GeothermalPlant ? "geothermal" : "crystal";
    }

    private static Component energy(int rate) { return Component.literal(Facility.grouped(rate) + " FE/t"); }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        var m = menu.machine();
        if (minecraft.level == null) return;
        keys(m);
        int lamp = switch (m.statusState()) {
            case WORKING, READY -> GREEN;
            case IDLE -> GREY;
            default -> RED;
        };
        window(g, lamp);
        switch (page) {
            case VIEW -> operation(g, m, lamp, mx, my);
            case PLAN -> plan(g, m, mx, my);
            case LIST -> list(g, m, mx, my);
            case PLASMA -> plasma(g, (FusionPlant) m, mx, my);
        }
        finish(g, mx, my, partial);
    }

    private void operation(GuiGraphicsExtractor g, Facility m, int lamp, int mx, int my) {
        int output, rated, stored, capacity;
        boolean water;
        if (m instanceof FusionPlant plant) {
            output = plant.lastOutput();
            rated = plant.ratedPower();
            stored = plant.buffer();
            capacity = plant.capacity();
            water = false;
        } else {
            var plant = (GeneratorFacility) m;
            output = plant.lastOutput();
            rated = plant.ratedPower();
            stored = plant.charge();
            capacity = ServiceHatch.OUTLET_CAPACITY;
            water = plant.wet();
        }
        boolean ignition = m instanceof FusionPlant plant && m.running() && output == 0 && plant.warmup() < plant.warmSteps();
        if (output > 0 || m.running()) machine(g, view(m), ignition ? 4 : 7 + 11 * Math.min(1, output / (double) Math.max(1, rated)));
        else resting(g, view(m));
        gauge(g, false, m.supply() / (double) (water ? ServiceHatch.WATER_CAPACITY : 64 * ServiceHatch.CYLINDER), BLUE);
        gauge(g, true, stored / (double) capacity, 0xffcfa952);

        int heating = ignition ? 100 * ((FusionPlant) m).warmup() / ((FusionPlant) m).warmSteps() : 0;
        reading(g, ignition ? tr("visor.heating", heating) : output > 0 ? energy(output) : m.condition().text(),
                output > 0 ? AMBER : ignition ? BLUE : lamp == RED ? RED : DIM);
        progress(g, 135, ignition ? heating / 100d : m.condition() == Facility.Condition.COMPLETE ? 1 : m.statusProgress(), ignition ? BLUE : AMBER);

        var curve = m instanceof OperatingCurve.Instrument sensor ? sensor.curve() : null;
        if (lower != null) {
            int x = leftPos + VIEW_X + 19, y = topPos + SECOND + 1, steps = m.settings();
            for (int i = 0; i < steps; i++)
                g.fill(x + 66 * i / steps, y, x + 66 * (i + 1) / steps - 1, y + 14, i <= m.mode() ? AMBER : 0xff232b36);
        }
        if (onGauge(false, mx, my)) tooltip(g, mx, my, tr(water ? "generator.water" : "facility.coolant", Facility.grouped(m.supply())), tr("facility.sinks", m.fins()));
        else if (onGauge(true, mx, my) && m instanceof GeothermalPlant) tooltip(g, mx, my, tr("generator.buffer", Facility.grouped(stored), Facility.grouped(capacity)), m.line(2));
        else if (onGauge(true, mx, my)) tooltip(g, mx, my, tr("generator.buffer", Facility.grouped(stored), Facility.grouped(capacity)));
        else if (lower != null && over(VIEW_X + 18, SECOND, 68, 16, mx, my))
            tooltip(g, mx, my, curve.reading(), tr("curve.target").copy().append(": " + curve.percent() + "%"));
        else if (onReading(mx, my)) tooltip(g, mx, my, m.statusDetail(), m.line(m instanceof CoreReactor || m instanceof FusionPlant || m instanceof FissionPlant ? 1 : 0),
                Component.empty().append(m.line(4)).withColor(DIM & 0xffffff));
    }

    /** The original controls stay on the operation tab. Everything on this page is local to this viewer. */
    private void plasma(GuiGraphicsExtractor g, FusionPlant m, int mx, int my) {
        boolean help = over(VIEW_X + VIEW_W - 42, 4, 32, 15, mx, my);
        fitted(g, Component.literal(lens.elevation() + "° ?"), leftPos + VIEW_X + VIEW_W - 26, topPos + 8, 32,
                help ? AMBER : BLUE);
        if (help) tooltip(g, mx, my, tr("fusion.section"), tr(lens.toggleHint()), tr("fusion.how"), tr("fusion.keys"));
        boolean heating = m.running() && !m.charged();
        boolean complete = m.condition() == Facility.Condition.COMPLETE;
        int count = heating ? m.warmup() : complete ? m.pulses() : m.pulse();
        int steps = heating ? m.warmSteps() : m.pulses();
        int color = heating ? BLUE : m.lastOutput() > 0 ? 0xffff91cd : DIM;
        gauge(g, false, m.supply() / (64d * ServiceHatch.CYLINDER), BLUE);
        gauge(g, true, m.buffer() / (double) m.capacity(), AMBER);
        reading(g, heating ? tr("visor.heating", 100 * count / steps)
                : m.lastOutput() > 0 ? energy(m.lastOutput())
                : m.generated() > 0 ? tr("fusion.sum", Facility.grouped(m.generated())) : m.condition().text(), color);
        progress(g, 135, count / (double) steps, color);

        var phase = heating ? tr("fusion.start", count, steps, m.starts())
                : tr("fusion.burn", count, steps, m.cycles());
        fitted(g, phase, leftPos + W / 2, topPos + ROW + 2, VIEW_W, INK);
        for (int i = 0; i < cylinders.length; i++) {
            int left = VIEW_X + (i < 2 ? 0 : 87) + (i % 2) * 38;
            int amount = switch (i) {
                case 0 -> m.deuterium();
                case 1 -> m.helium();
                case 2 -> m.waste();
                default -> m.empties();
            };
            g.fill(leftPos + left, topPos + 155, leftPos + left + 36, topPos + 175, Stage.current().slotDark);
            g.item(cylinders[i], leftPos + left + 2, topPos + 157);
            fitted(g, Component.literal("×" + amount), leftPos + left + 26, topPos + 161, 17, i < 2 ? BLUE : GREEN);
            if (over(left, 155, 36, 20, mx, my))
                tooltip(g, mx, my, cylinders[i].getHoverName(), tr(i < 2 ? "fusion.from" : "fusion.to"));
        }
        fitted(g, Component.literal("→"), leftPos + W / 2, topPos + 161, 11, color);
        if (onGauge(false, mx, my)) tooltip(g, mx, my, tr("facility.coolant", Facility.grouped(m.supply())),
                tr("facility.sinks", m.fins()));
        else if (onGauge(true, mx, my)) tooltip(g, mx, my, tr("fusion.buffer", m.outlets(),
                Facility.grouped(m.buffer()), Facility.grouped(m.capacity())));
        else if (onReading(mx, my) || over(VIEW_X, 135, VIEW_W, 19, mx, my))
            tooltip(g, mx, my, m.statusDetail(), m.line(0), tr("fusion.total", Facility.grouped(m.generated()), Facility.grouped(m.cost())));
    }

    /** One level of the structure seen from above, with what is missing in amber. */
    private void plan(GuiGraphicsExtractor g, Facility m, int mx, int my) {
        var plan = m.plan();
        int minX = menu.position.getX(), minZ = menu.position.getZ(), maxX = minX, maxZ = minZ;
        for (var cell : plan.cells()) {
            minX = Math.min(minX, cell.pos().getX());
            maxX = Math.max(maxX, cell.pos().getX());
            minZ = Math.min(minZ, cell.pos().getZ());
            maxZ = Math.max(maxZ, cell.pos().getZ());
        }
        int step = Math.min(17, MAP / (1 + Math.max(maxX - minX, maxZ - minZ)));
        int left = leftPos + VIEW_X + 4 + (MAP - step * (1 + maxX - minX)) / 2, top = topPos + VIEW_Y + 4 + (MAP - step * (1 + maxZ - minZ)) / 2;
        for (var cell : plan.cells()) {
            if (cell.layer() != m.layer()) continue;
            var pos = cell.pos();
            int x = left + (pos.getX() - minX) * step, y = top + (pos.getZ() - minZ) * step;
            var fault = cell.test(minecraft.level);
            int color = switch (fault) {
                case OK -> cell.optional() && minecraft.level.isEmptyBlock(pos) ? BLUE : cell.block() == Blocks.AIR ? 0xff1a2029 : 0xff566173;
                case MISSING -> AMBER;
                case UNLOADED -> 0xff2c333e;
                default -> RED;
            };
            g.fill(x, y, x + step - 1, y + step - 1, color);
            if (mx < x || my < y || mx >= x + step || my >= y + step) continue;
            var where = Component.literal(pos.toShortString());
            if (cell.face() != null) where.append("  ").append(tr("facility." + cell.face().getName()));
            tooltip(g, mx, my, cell.block().getName(), where.withColor(DIM & 0xffffff));
        }
        if (m.layer() == 0) {
            int x = left + (menu.position.getX() - minX) * step, y = top + (menu.position.getZ() - minZ) * step;
            g.fill(x, y, x + step - 1, y + step - 1, 0xffd99866);
            if (mx >= x && my >= y && mx < x + step && my < y + step) tooltip(g, mx, my, title);
        }
        int center = leftPos + VIEW_X + 128;
        fitted(g, Component.literal(String.valueOf(m.tier() + 1)), center, topPos + VIEW_Y + 8, 28, INK);
        fitted(g, Component.literal("+" + m.layer()), center, topPos + VIEW_Y + 27, 28, INK);
        fitted(g, Component.literal(plan.width() + "×" + plan.depth() + "×" + plan.height()), center, topPos + VIEW_Y + 48, 60, DIM);
        fitted(g, Component.literal(100 * m.matched() / Math.max(1, plan.required()) + "%"), center, topPos + VIEW_Y + 66, 60, m.complete() ? GREEN : AMBER);
        if (over(VIEW_X + 98, VIEW_Y + 60, 60, 20, mx, my)) tooltip(g, mx, my, tr("facility.match", m.matched(), plan.required()));
        var problem = m.problem();
        reading(g, problem == null ? tr("visor.built") : m.fault() == Blueprint.Fault.MISSING ? problem.block().getName() : tr("facility.wrong"),
                problem == null ? GREEN : m.fault() == Blueprint.Fault.MISSING ? AMBER : RED);
        progress(g, 135, m.matched() / (double) Math.max(1, plan.required()), problem == null ? GREEN : AMBER);
        if (onReading(mx, my) && problem != null) tooltip(g, mx, my, m.statusDetail());
    }

    /** Each block of the structure with how many are still missing. */
    private void list(GuiGraphicsExtractor g, Facility m, int mx, int my) {
        List<Block> blocks = new ArrayList<>(m.plan().materials().keySet());
        for (int i = scroll * COLUMNS; i < Math.min(blocks.size(), (scroll + ROWS) * COLUMNS); i++) {
            var block = blocks.get(i);
            int built = 0, total = m.plan().materials().get(block), n = i - scroll * COLUMNS;
            for (var cell : m.plan().cells())
                if (cell.block() == block && !cell.optional() && cell.test(minecraft.level) == Blueprint.Fault.OK) built++;
            int x = VIEW_X + 2 + n % COLUMNS * CELL, y = VIEW_Y + 3 + n / COLUMNS * 18;
            g.item(new ItemStack(block), leftPos + x, topPos + y);
            CodexTheme.drawScaledText(g, font, built >= total ? "✔" : String.valueOf(total - built), leftPos + x + 18, topPos + y + 5, 1, built >= total ? GREEN : AMBER);
            if (over(x, y, CELL, 18, mx, my)) tooltip(g, mx, my, block.getName(), Component.literal(built + " / " + total).withColor(DIM & 0xffffff));
        }
        int missing = Math.max(0, m.plan().required() - m.matched());
        reading(g, missing == 0 ? tr("visor.built") : tr("visor.missing", missing), missing == 0 ? GREEN : AMBER);
        progress(g, 135, m.matched() / (double) Math.max(1, m.plan().required()), missing == 0 ? GREEN : AMBER);
    }
}
