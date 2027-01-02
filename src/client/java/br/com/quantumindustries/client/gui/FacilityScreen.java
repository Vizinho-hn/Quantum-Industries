package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.facility.MatrioshkaSky;
import br.com.quantumindustries.client.facility.StellarObservatoryRenderer;
import br.com.quantumindustries.facility.StellarProgress;
import br.com.quantumindustries.facility.StellarTransit;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.DispatchYard;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.QuantumArmor;
import br.com.quantumindustries.item.personal.SuitMind;
import br.com.quantumindustries.facility.OrbitalGrid;
import br.com.quantumindustries.facility.OrbitalStructure;
import br.com.quantumindustries.facility.OperatingCurve;
import br.com.quantumindustries.facility.Synchrotron;
import br.com.quantumindustries.facility.PositronTrap;
import br.com.quantumindustries.facility.PrecisionLine;
import br.com.quantumindustries.facility.IsotopeCascade;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.menu.FacilityMenu;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;
import static br.com.quantumindustries.facility.Facility.Action.*;

public final class FacilityScreen extends QuiMachineScreen<FacilityMenu> {
    private final Map<Facility.Action, Button> controls = new EnumMap<>(Facility.Action.class);
    private int page, materialPage;
    private Button earlier, later, lower, raise, coolant, deuterium, helium;
    private Button pair, revoke, replenish, mind, train;
    private boolean visited;
    private YardPanel yard;
    private DiffractionPanel diffraction;
    private CoincidencePanel coincidence;
    private BlueprintLens model;
    private AssemblyMap floor;
    private Button openModel, modelBelow, modelAbove, modelSingle, modelProgress, modelFocus, modelHome, modelBack, modelMark, modelUnmark;
    private final ConstructionBill bill = new ConstructionBill();
    private final Button[] sectors = new Button[3];

    private final Button[] builders = new Button[StellarTransit.COUNT];
    private final OrbitalPlayback playback = new OrbitalPlayback();
    private Button live, replay, back, pause, resume, forward;
    private OrbitalTimeline timeline;

    public FacilityScreen(FacilityMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, new ItemStack(inv.player.level().getBlockState(menu.position).getBlock()));
    }
    private void key(Facility.Action cmd, int x, int y, int w, String symbol) {
        String label = cmd == START && menu.machine() instanceof Cabinet ? "prepare" : cmd.name().toLowerCase(Locale.ROOT);
        var button = tab("facility." + label, symbol, x, y, w, 17,
                () -> cmd == PAUSE || cmd == PROJECT && menu.machine().projected() || cmd == START && menu.machine().enabled(),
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
        boolean routes = menu.machine() instanceof DispatchYard;
        boolean beam = menu.machine() instanceof Synchrotron || menu.machine() instanceof PositronTrap;
        boolean orbital = menu.machine() instanceof MatrioshkaBrain;
        boolean echo = menu.machine() instanceof ReconstructionChamber;
        boolean press = menu.machine() instanceof PrecisionLine;
        boolean cascade = menu.machine() instanceof IsotopeCascade;
        int width = orbital || beam ? 54 : routes || echo || press || cascade ? 68 : 90;
        if (cascade) {
            tab("iso.tab", null, 214, 29, 66, 16, () -> page == 3, () -> showPage(3));
            deuterium = tab("iso.d", null, 14, 240, 178, 17,
                    () -> menu.machine() instanceof IsotopeCascade m && !m.stellar(),
                    () -> adjust(FacilityMenu.OPTION + IsotopeCascade.WATER));
            helium = tab("iso.h", null, 197, 240, 180, 17,
                    () -> menu.machine() instanceof IsotopeCascade m && m.stellar(),
                    () -> adjust(FacilityMenu.OPTION + IsotopeCascade.WIND));
        }
        if (press) tab("line.tab", null, 214, 29, 66, 16, () -> page == 3, () -> showPage(3));
        if (echo) {
            tab("echo.tab", null, 214, 29, 66, 16, () -> page == 3 || page == 4, () -> showPage(3));
            mind = tab("echo.mind", null, 291, 240, 86, 17, () -> page == 4, () -> showPage(page == 3 ? 4 : 3));
            pair = tab("echo.pair", null, 15, 240, 87, 17, menu::linkedSuit,
                    () -> adjust(FacilityMenu.OPTION + ReconstructionChamber.BIND));
            revoke = tab("echo.revoke", null, 105, 240, 87, 17, () -> false,
                    () -> adjust(FacilityMenu.OPTION + ReconstructionChamber.UNBIND));
            replenish = tab("echo.recharge", null, 195, 240, 93, 17, () -> false,
                    () -> adjust(FacilityMenu.OPTION + ReconstructionChamber.RECHARGE));
        }
        if (orbital) {
            train = tab("echo.train", null, 279, 240, 98, 17, () -> false,
                    () -> adjust(FacilityMenu.OPTION + 13));
            tab("orbits.tab", null, 10 + width * 3, 29, width - 2, 16, () -> page == 3, () -> showPage(3));
            tab("sky.tab", null, 10 + width * 4, 29, 62, 16, () -> page == 5, () -> showPage(5));
            timeline = addRenderableWidget(new OrbitalTimeline(leftPos + 194, topPos + 70, playback));
            for (int i = 0; i < builders.length; i++) {
                int id = i;
                var button = tab("sky.fleet", Integer.toString(id + 1), 194 + 26 * id, 149, 21, 19,
                        () -> playback.selected() == id, () -> {
                            var route = StellarObservatoryRenderer.route(id, playback.position());
                            playback.select(id, StellarTransit.arrival(id), route.start(), route.finish());
                        });
                button.setMessage(tr("sky.track", id + 1));
                builders[id] = button;
            }
            live = tab("sky.live", null, 14, 240, 65, 17, playback::live, playback::follow);
            replay = tab("sky.replay", null, 81, 240, 73, 17, () -> false, playback::replay);
            back = tab("sky.back", null, 156, 240, 61, 17, () -> false, () -> playback.seek(-40));
            pause = tab("sky.pause", null, 219, 240, 92, 17, () -> false, playback::toggle);
            resume = tab("sky.resume", null, 219, 240, 92, 17, () -> false, playback::toggle);
            forward = tab("sky.forward", null, 313, 240, 65, 17, () -> false, () -> playback.seek(40));
            for (int i = 0; i < 3; i++) {
                int band = i;
                sectors[i] = tab("orbits.jump" + i, null, 15 + 88 * i, 240, 85, 17, () -> false, () -> {
                    adjust(FacilityMenu.OPTION + 10 + band);
                    showPage(1);
                });
            }
        }
        if (beam) tab("beam.dock", null, 10 + width * 3, 29, width - 2, 16, () -> page == 3, () -> showPage(3));
        if (menu.machine() instanceof Synchrotron) {
            tab("diffract.tab", null, 10 + width * 4, 29, 62, 16, () -> page == 6, () -> showPage(6));
            if (diffraction == null) diffraction = new DiffractionPanel(this,
                    Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')));
            diffraction.init();
        } else if (menu.machine() instanceof PositronTrap) {
            tab("signal.tab", null, 10 + width * 4, 29, 62, 16, () -> page == 6, () -> showPage(6));
            if (coincidence == null) coincidence = new CoincidencePanel(this,
                    Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')));
            coincidence.init();
        }
        tab("facility.work", null, 10, 29, width - 2, 16, () -> page == 0, () -> showPage(0));
        tab("facility.drawing", null, 10 + width, 29, width - 2, 16, () -> page == 1 || page == 7, () -> showPage(1));
        tab("facility.bill", null, 10 + width * 2, 29, width - 2, 16, () -> page == 2, () -> showPage(2));
        if (routes) {
            tab("yard.routes", null, 214, 29, 66, 16, () -> page == 3, () -> showPage(3));
            yard = new YardPanel();
        }
        key(SMALLER, 290, 29, 19, "‹");
        key(LARGER, 363, 29, 19, "›");
        key(BELOW, 14, 240, 21, "–");
        key(ABOVE, 112, 240, 21, "+");
        key(PROJECT, 138, 240, 68, null);
        key(FIND, 208, 240, 54, null);
        key(BUILD, 264, 240, 60, null);
        key(FINS, 326, 240, 54, null);
        key(DOCK, 151, 164, 101, null);
        key(SUPPLY, 214, 240, 114, null);
        key(DEPLOY, 255, 164, 116, null);
        key(PAUSE, 255, 164, 116, null);
        key(START, 14, 240, 67, null);
        key(STOP, 83, 240, 58, null);
        key(MODE, 143, 240, 64, null);
        key(ACCESS, 209, 240, 82, null);
        if (menu.machine() instanceof OperatingCurve.Instrument sensor) {
            lower = tab("curve.lower", "–", 143, 240, 30, 17, () -> false, () -> adjust(FacilityMenu.DOWN));
            raise = tab("curve.raise", "+", 175, 240, 32, 17, () -> false, () -> adjust(FacilityMenu.UP));
            if (sensor.adjustableCooling())
                coolant = tab("curve.cooling", null, 209, 240, 82, 17,
                        () -> menu.machine() instanceof OperatingCurve.Instrument i && i.coolingEnabled(),
                        () -> adjust(FacilityMenu.OPTION + menu.machine().settings()));
        }
        key(CLEAR, 293, 240, 87, null);
        earlier = tab("facility.earlier", "‹", 331, 240, 23, 17, () -> false, () -> materialPage--);
        later = tab("facility.later", "›", 356, 240, 23, 17, () -> false, () -> materialPage++);
        if (menu.machine() != null) {
            model = addRenderableWidget(new BlueprintLens(menu.machine(), leftPos + 14, topPos + 54, 222, 128));
            openModel = tab("model.open", null, 300, 54, 72, 16, () -> false, () -> { model.reset(); showPage(7); });
            modelBelow = tab("model.lower", "−", 14, 240, 21, 17, () -> false, () -> model.slice(-1));
            modelAbove = tab("model.higher", "+", 37, 240, 21, 17, () -> false, () -> model.slice(1));
            modelSingle = tab("model.single", null, 60, 240, 54, 17, model::single, model::isolate);
            modelProgress = tab("model.work", null, 116, 240, 38, 17, model::work, model::toggle);
            modelFocus = tab("model.focus", null, 156, 240, 53, 17, model::locating, model::focus);
            modelMark = tab("model.mark", null, 211, 240, 51, 17, () -> false, model::mark);
            modelUnmark = tab("model.unmark", null, 211, 240, 51, 17, () -> true, model::mark);
            modelHome = tab("model.home", null, 264, 240, 56, 17, () -> false, model::reset);
            modelBack = tab("model.back", null, 322, 240, 56, 17, () -> false, () -> showPage(1));
            // Input can arrive before the first render. Hide overlapping controls from the other pages now.
            if (minecraft.level != null) keys(menu.machine(), 0);
        }
    }
    private void showPage(int next) {
        page = next;
        // Rapid clicks or keyboard events can open a tab and use its controls within one frame.
        if (menu.machine() != null && minecraft.level != null) keys(menu.machine(), 0);
    }
    private void adjust(int value) {
        if (minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, value);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (page == 1 && event.button() == 0 && menu.getCarried().isEmpty() && menu.machine() != null
                && floorGrid(menu.machine()).click(menu.machine(), logicalX(event.x()) - leftPos, logicalY(event.y()) - topPos)) return true;
        if (page == 2 && model != null && event.button() == 0 && menu.getCarried().isEmpty()
                && minecraft.level != null && menu.machine() != null) {
            double x = logicalX(event.x()) - leftPos - 14, y = logicalY(event.y()) - topPos - 56;
            if (x >= 0 && x < 368 && x % 184 < 180 && y >= 0 && y < 120 && y % 20 < 18) {
                int index = materialPage * 12 + (int)(x / 184) * 6 + (int)(y / 20);
                bill.refresh(menu, minecraft.level);
                if (index < bill.rows().size()) {
                    model.inspect(bill.rows().get(index).block);
                    showPage(7);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (page == 7 && model != null && model.mouseScrolled(logicalX(x), logicalY(y), dx, dy)) return true;
        // AbstractContainerScreen only forwards wheel input to hovered item slots.
        if (page == 5 && timeline != null && timeline.mouseScrolled(logicalX(x), logicalY(y), dx, dy))
            return true;
        return super.mouseScrolled(x, y, dx, dy);
    }
    @Override protected void containerTick() {
        super.containerTick();
        if (menu.machine() instanceof MatrioshkaBrain) playback.tick();
    }
    private void keys(Facility m, float pt) {
        if (yard != null) yard.keys((DispatchYard) m);
        if (model != null) {
            openModel.visible = page == 1;
            model.visible = modelBelow.visible = modelAbove.visible = modelSingle.visible = modelProgress.visible = modelFocus.visible =
                    modelHome.visible = modelBack.visible = page == 7;
            modelMark.visible = modelUnmark.visible = false;
            if (page == 7) {
                model.update();
                modelUnmark.visible = model.marked();
                modelMark.visible = !modelUnmark.visible;
                modelMark.active = model.canMark();
                modelBelow.active = model.cut() > 0;
                modelAbove.active = model.cut() + 1 < m.plan().height();
                modelFocus.active = m.problem() != null;
            }
        }
        if (diffraction != null) diffraction.visible(page == 6 && m instanceof Synchrotron);
        if (coincidence != null && m instanceof PositronTrap trap)
            coincidence.visible(page == 6, trap, minecraft.level.getGameTime());
        if (m instanceof IsotopeCascade cascade) {
            deuterium.visible = helium.visible = page == 3;
            deuterium.active = helium.active = cascade.batch() == 0;
        }
        if (m instanceof ReconstructionChamber echo) {
            mind.visible = page == 3 || page == 4;
            pair.visible = revoke.visible = replenish.visible = page == 3;
            pair.active = echo.complete() && !menu.linkedSuit() && QuantumArmor.complete(minecraft.player);
            revoke.active = echo.linked();
            replenish.active = echo.complete() && menu.capacity() > menu.battery()
                    && echo.charge() >= ReconstructionChamber.PRICE;
        }
        if (m instanceof MatrioshkaBrain) {
            for (var button : sectors) button.visible = page == 3;
            train.visible = page == 3;
            playback.observe(StellarProgress.read(minecraft.level), MatrioshkaSky.construction(minecraft.level, pt),
                    minecraft.level.getGameTime() % 24000 + pt, pt);
            for (int i = 0; i < builders.length; i++) {
                builders[i].visible = page == 5;
                builders[i].active = playback.limit() > StellarTransit.arrival(i);
            }
            live.visible = replay.visible = back.visible = forward.visible = page == 5;
            pause.visible = page == 5 && !playback.paused();
            resume.visible = page == 5 && playback.paused();
            float frame = playback.position();
            timeline.visible = page == 5;
            replay.active = pause.active = timeline.active = playback.limit() > 0;
            back.active = frame > 0;
            forward.active = resume.active = frame < playback.limit();
        }
        if (lower != null) {
            lower.visible = raise.visible = page == 0 && m.settings() > 1;
            lower.active = m.mode() > 0;
            raise.active = m.mode() + 1 < m.settings();
            if (coolant != null) coolant.visible = page == 0;
        }
        for (var entry : controls.entrySet()) {
            var button = entry.getValue();
            button.visible = switch (entry.getKey()) {
                case SMALLER, LARGER -> m.tiers() > 1;
                case BELOW, ABOVE, FIND, BUILD, DOCK -> page == 1;
                case SUPPLY -> page == 2 && menu.docked();
                case DEPLOY -> page == 1 && !m.crew().active();
                case PAUSE -> page == 1 && m.crew().active();
                case PROJECT -> page == 1 || page == 3 && (m instanceof Synchrotron || m instanceof PositronTrap);
                case FINS -> page == 1 && m.plan().sockets() > 0;
                case START, STOP -> page == 0;
                case ACCESS -> page == 0 && m.hasAccess();
                case MODE -> lower == null && page == 0 && m.settings() > 1;
                case CLEAR -> page == 0 && m.hasClear();
            };
        }
        boolean assembling = m.crew().active();
        controls.get(SUPPLY).active = !m.complete();
        controls.get(DEPLOY).active = !m.enabled() && !m.complete();
        controls.get(BUILD).active = controls.get(FINS).active = !assembling;
        controls.get(SMALLER).active = !assembling && !m.locked() && m.tier() > 0;
        controls.get(LARGER).active = !assembling && !m.locked() && m.tier() + 1 < m.tiers();
        controls.get(START).active = !assembling && !m.enabled() && m.operational();
        if (m instanceof Cabinet chamber) {
            controls.get(ACCESS).active = chamber.ready() && chamber.condition() != Facility.Condition.POWER;
        }
        controls.get(STOP).active = m.enabled();
        controls.get(FIND).active = m.problem() != null || m instanceof Cabinet cold && !cold.complete();
        if (menu.remote()) {
            controls.forEach((action, button) -> {
                if (action != BELOW && action != ABOVE && (!m.reactor() || action != START && action != STOP))
                    button.visible = false;
            });
            if (lower != null) lower.visible = raise.visible = false;
            if (coolant != null) coolant.visible = false;
            if (train != null) {
                train.visible = false;
                for (var sector : sectors) sector.visible = false;
            }
            if (deuterium != null) deuterium.visible = helium.visible = false;
            if (mind != null) mind.visible = pair.visible = revoke.visible = replenish.visible = false;
        }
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
    private void materials(GuiGraphicsExtractor g, Facility m, int mx, int my) {
        bill.refresh(menu, minecraft.level);
        int start = materialPage * 12;
        for (int i = 0; i < 12 && start + i < bill.rows().size(); i++) {
            var row = bill.rows().get(start + i);
            int x = 14 + (i / 6) * 184, y = 56 + (i % 6) * 20;
            var block = row.block;
            g.item(row.icon, leftPos + x, topPos + y);
            int built = row.built, total = row.total, stocked = row.stocked, left = row.needed();
            int ink = built >= total ? GOOD : left == 0 ? COLD : POWER;
            fitted(g, block.getName(), x + 20, y + 4, menu.docked() ? 96 : 114, .94f, TEXT);
            String amounts = menu.docked() ? built + "+" + stocked + "/" + total : built + "/" + total;
            fitted(g, Component.literal(amounts), x + (menu.docked() ? 119 : 138), y + 4, menu.docked() ? 55 : 37, .9f, ink);
            if (menu.docked()) {
                box(g, x + 20, y + 15, 154, 2, 0xff273749);
                if (stocked > 0) box(g, x + 20, y + 15, 154 * Math.min(built + stocked, total) / total, 2, COLD);
                if (built > 0) box(g, x + 20, y + 15, 154 * built / total, 2, GOOD);
            }
            if (mx >= leftPos + x && mx < leftPos + x + 180 && my >= topPos + y && my < topPos + y + 18)
                g.setComponentTooltipForNextFrame(font, java.util.List.of(block.getName(),
                        tr("facility.ledger", built, stocked, left), tr("model.inspect")), mx, my);
        }
        fitted(g, tr("facility.optional", m.plan().sockets()), 16, 243, menu.docked() ? 194 : 290, 1f, COLD);
    }
    private AssemblyMap floorGrid(Facility core) {
        if (floor == null || floor.plan() != core.plan())
            floor = AssemblyMap.fit(core, 76, 118, 124, 31);
        return floor;
    }

    private void map(GuiGraphicsExtractor g, Facility m, int mx, int my) {
        var plan = m.plan();
        var grid = floorGrid(m);
        int step = grid.step();
        box(g, 12, 54, 129, 127, 0xff0b1017);
        for (var cell : grid.layer(m.layer())) {
            var p = cell.pos();
            int x = grid.x(p), y = grid.y(p);
            var fault = cell.test(minecraft.level);
            var extra = cell.optional() && fault == Blueprint.Fault.OK && minecraft.level.isEmptyBlock(p);
            int ink = switch (fault) {
                case OK -> extra ? COLD : cell.block() == Blocks.AIR ? Stage.current().slotLight : GOOD;
                case MISSING -> POWER;
                case UNLOADED -> MUTED;
                default -> HOT;
            };
            box(g, x, y, step - 1, step - 1, ink);
            if (step > 6) box(g, x + 1, y + 1, step - 3, step - 3, Stage.current().slotLight);
            if (step > 17 && cell.block() != Blocks.AIR)
                g.item(new ItemStack(cell.block()), leftPos + x + step / 2 - 8, topPos + y + step / 2 - 8);
            grid.annotate(g, m, cell, leftPos + x, topPos + y);
            if (mx < leftPos + x || my < topPos + y || mx >= leftPos + x + step || my >= topPos + y + step) continue;
            var label = AssemblyMap.name(cell).copy().append(" • " + p.toShortString());
            if (cell.face() != null) label.append(" • ").append(tr("facility." + cell.face().getName()));
            g.setComponentTooltipForNextFrame(font, java.util.List.of(label, AssemblyMap.hint(m, cell)), mx, my);
        }
        if (m.layer() == 0) {
            int x = grid.x(menu.position), y = grid.y(menu.position);
            box(g, x, y, step - 1, step - 1, 0xffad83dd);
            if (step > 17) g.item(new ItemStack(m.getBlockState().getBlock()), leftPos + x + step / 2 - 8, topPos + y + step / 2 - 8);
            hover(g, x, y, step, mx, my, title);
        }
        fitted(g, tr("facility.top", m.layer()), 151, 59, 145, 1f, ACCENT);
        fitted(g, tr("facility.match", m.matched(), plan.required()), 151, 77, 216, 1f, GOOD);
        bar(g, 151, 90, 219, 6, m.matched(), plan.required(), GOOD);
        String[] tips = {"needed", "wrong", "upgrade", "origin"};
        int[] inks = {POWER, HOT, COLD, 0xffd4acff};
        for (int i = 0; i < tips.length; i++) {
            box(g, 151, 106 + i * 14, 6, 6, inks[i]);
            fitted(g, tr("facility." + tips[i]), 163, 105 + i * 14, 208, .93f, TEXT);
        }
        if (menu.remote()) fitted(g, tr("facility.hover"), 151, 166, 218, .9f, MUTED);
        fitted(g, tr("facility.layer", m.layer()), 44, 245, 62, 1f, TEXT);
    }

    private void miniature(GuiGraphicsExtractor g, Facility m) {
        box(g, 14, 54, 222, 128, 0xff0b1623);
        for (int x = 22; x < 236; x += 14) box(g, x, 54, 1, 128, 0xff122436);
        for (int y = 61; y < 182; y += 14) box(g, 14, y, 222, 1, 0xff122436);
        fitted(g, model.heightLabel(), 246, 58, 124, 1f, ACCENT);
        fitted(g, tr("facility.match", m.matched(), m.plan().required()), 246, 76, 124, .95f, TEXT);
        bar(g, 246, 90, 124, 5, m.matched(), m.plan().required(), GOOD);
        if (model.selected() != null || model.locating() && m.problem() != null) {
            var target = model.selected() != null ? model.selected() : m.problem();
            g.item(new ItemStack(target.block()), leftPos + 246, topPos + 105);
            String heading = target.block() == Blocks.AIR ? "model.gap" : model.locating() ? "model.target" : "model.pinned";
            fitted(g, tr(heading), 267, 110, 101, .94f, model.locating() ? HOT : COLD);
            fitted(g, AssemblyMap.name(target), 246, 131, 125, .96f, TEXT);
            fitted(g, Component.literal(target.pos().toShortString()), 246, 147, 125, .93f, COLD);
            if (target.face() != null) fitted(g, tr("facility." + target.face().getName()), 246, 164, 125, .95f, TEXT);
            else if (target.optional()) fitted(g, tr("model.optional"), 246, 164, 125, .95f, ACCENT);
        } else if (model.filter() != null) {
            bill.refresh(menu, minecraft.level);
            var row = bill.find(model.filter());
            if (row == null) return;
            g.item(row.icon, leftPos + 246, topPos + 104);
            fitted(g, row.block.getName(), 266, 108, 105, .94f, TEXT);
            fitted(g, tr("model.count", row.built, row.total), 246, 128, 126, .97f, GOOD);
            fitted(g, tr("model.toPlace", row.total - row.built), 246, 145, 126, .95f, ACCENT);
            bar(g, 246, 163, 124, 5, row.built, row.total, GOOD);
        } else if (model.textured()) {
            fitted(g, tr("model.blocks"), 246, 105, 124, 1f, COLD);
            fitted(g, tr("model.change"), 246, 124, 125, .96f, TEXT);
            fitted(g, tr("model.magnify"), 246, 142, 125, .96f, TEXT);
            fitted(g, tr("model.navigate"), 246, 160, 125, .96f, TEXT);
        } else {
            String[] keys = model.work() ? new String[]{"built", "missing", "wrong", "drone", "origin"}
                    : new String[]{"base", "copper", "sinks", "ports", "origin"};
            int[] inks = model.work() ? new int[]{GOOD, ACCENT, HOT, 0xfffffaac, 0xffd897fc}
                    : new int[]{0xff839dbd, 0xffffad5e, 0xff50cbff, 0xff75f4c8, 0xffd897fc};
            for (int i = 0; i < keys.length; i++) {
                box(g, 246, 106 + i * 15, 6, 6, inks[i]);
                fitted(g, tr("model." + keys[i]), 257, 105 + i * 15, 116, .95f, TEXT);
            }
        }
    }

    private final class YardPanel {
        private int lane, amount = 1;
        private RequestPart part = RequestPart.BRONZE_GEAR;
        private final Button[] lanes = new Button[DispatchYard.MAX];
        private final Button[] amounts = new Button[DispatchYard.TARGETS.size()];
        private final Button[] parts = new Button[RequestPart.ALL.size()];
        private final Button apply, erase;

        YardPanel() {
            for (int i = 0; i < lanes.length; i++) {
                int n = i;
                lanes[i] = tab("yard.select", Integer.toString(i + 1), 15, 61 + 20 * i, 21, 17,
                        () -> lane == n, () -> select(n));
            }
            for (int i = 0; i < amounts.length; i++) {
                int n = i;
                amounts[i] = tab("yard.amount", String.valueOf(DispatchYard.TARGETS.get(n)), 14 + i * 28, 240, 26, 17,
                        () -> amount == n, () -> amount = n);
            }
            for (var entry : RequestPart.ALL) {
                var item = entry.icon();
                int i = entry.ordinal();
                var key = new Button(Button.builder(item.getHoverName(), b -> part = entry)
                        .bounds(leftPos + 192 + i % 10 * 18, topPos + 59 + i / 10 * 19, 18, 18)) {
                    @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector) {}
                    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                        g.fill(getX(), getY(), getX() + 18, getY() + 18, isHoveredOrFocused() ? ACCENT : part == entry ? GOOD : Stage.current().slotLight);
                        g.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0xff0b1017);
                        g.item(item, getX() + 1, getY() + 1);
                    }
                };
                key.setTooltip(net.minecraft.client.gui.components.Tooltip.create(item.getHoverName()));
                parts[i] = addRenderableWidget(key);
            }
            apply = tab("yard.set", null, 190, 240, 93, 17, () -> false, () -> save(part));
            erase = tab("yard.off", null, 286, 240, 91, 17, () -> false, () -> save(null));
        }
        private void select(int at) {
            var machine = (DispatchYard) menu.machine();
            lane = at;
            if (machine.target(at) != null) {
                part = machine.target(at);
                amount = Math.max(0, DispatchYard.TARGETS.indexOf(machine.goal(at)));
            }
        }
        private void save(RequestPart item) {
            if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    FacilityMenu.OPTION + DispatchYard.rule(lane, item, amount));
        }
        void keys(DispatchYard y) {
            lane = Math.min(lane, y.bays() - 1);
            for (int i = 0; i < lanes.length; i++) lanes[i].visible = page == 3 && i < y.bays();
            for (var key : amounts) key.visible = page == 3;
            for (var key : parts) key.visible = page == 3;
            apply.visible = erase.visible = page == 3;
            apply.active = lane != y.lane();
            erase.active = apply.active && y.target(lane) != null;
        }
        void draw(GuiGraphicsExtractor g, DispatchYard y, int mx, int my, boolean edit) {
            box(g, 12, 54, 171, 129, 0xff0b1017);
            for (int i = 0; i < y.bays(); i++) {
                int py = 61 + i * 20;
                var target = y.target(i);
                int ink = y.stored(i) < 0 ? HOT : y.stored(i) >= y.goal(i) ? GOOD : POWER;
                box(g, 37, py, 142, 18, edit && lane == i ? Stage.current().hover : Stage.current().slot);
                if (!edit) fitted(g, Component.literal(Integer.toString(i + 1)), 21, py + 5, 11, .96f, i == y.lane() ? POWER : COLD);
                if (target == null) fitted(g, tr("yard.empty"), 44, py + 5, 126, .91f, MUTED);
                else {
                    var stack = target.icon();
                    g.item(stack, leftPos + 39, topPos + py + 1);
                    fitted(g, stack.getHoverName(), 59, py + 5, 80, .88f, TEXT);
                    var count = Component.literal(y.stored(i) < 0 ? "!" : y.stored(i) + "/" + y.goal(i));
                    fitted(g, count, 144, py + 5, 33, .88f, ink);
                }
                if (mx - leftPos >= 37 && mx - leftPos < 179 && my - topPos >= py && my - topPos < py + 18)
                    g.setTooltipForNextFrame(tr("yard.at", y.exit(i).toShortString(), y.sent(i)), mx, my);
            }
            if (edit) {
                var chosen = part.icon();
                int n = Math.min(chosen.getMaxStackSize(), DispatchYard.TARGETS.get(amount));
                fitted(g, tr("yard.plan", lane + 1, n, chosen.getHoverName()), 192, 144, 181, .93f, ACCENT);
                fitted(g, tr("yard.exit", y.exit(lane).toShortString()), 192, 162, 181, .92f, COLD);
            } else {
                for (int i = 0; i < 4; i++) fitted(g, y.line(i), 192, 60 + i * 16, 181, .94f, i == 0 ? ACCENT : TEXT);
                bar(g, 192, 123, 181, 5, y.charge(), ServiceHatch.CAPACITY, POWER);
                fitted(g, tr("facility.dispatch_yard.mode." + y.mode()), 192, 137, 181, .92f, GOOD);
                fitted(g, tr("yard.lift"), 192, 155, 181, .85f, MUTED);
                bar(g, 192, 168, 181, 6, y.progress(), y.duration(), GOOD);
            }
        }
    }

    private void isotopes(GuiGraphicsExtractor g, IsotopeCascade m, int mx, int my) {
        box(g, 13, 55, 365, 125, 0xff0b1017);
        for (int i = 0; i < 2; i++) {
            boolean wind = i == 1;
            int x = 19 + 180 * i;
            boolean selected = m.stellar() == wind;
            int tint = wind ? POWER : COLD;
            box(g, x, 61, 173, 2, selected ? tint : Stage.current().slotLight);
            box(g, x, 66, 173, 42, selected ? Stage.current().slotLight : Stage.current().slotDark);
            var icon = IsotopeCascade.product(wind, 1);
            g.item(icon, leftPos + x + 6, topPos + 78);
            hover(g, x + 5, 78, 18, mx, my, icon.getHoverName());
            fitted(g, tr(wind ? "iso.he" : "iso.water"), x + 28, 73, 138, 1f, tint);
            fitted(g, tr(wind ? "iso.end" : "iso.feed"), x + 28, 89, 139, .9f, TEXT);
            fitted(g, tr("iso.meter", wind ? 300 : 200, m.produced(wind)), x + 2, 114, 167, .9f, MUTED);
            fitted(g, wind ? tr("iso.sky", m.collectors(), m.lanes()) : tr("iso.tank", m.water()), x + 2, 130, 167, .95f, tint);
        }
        fitted(g, tr("iso.total", m.lanes(), 5 * m.steps(), m.energyStep(m.lanes()) * m.steps()),
                21, 148, 346, .93f, TEXT);
        bar(g, 20, 166, 350, 4, m.progress(), m.duration(), m.stellar() ? POWER : COLD);
    }

    private void processLine(GuiGraphicsExtractor g, PrecisionLine line, int mx, int my) {
        box(g, 13, 54, 365, 127, 0xff0b1017);
        int n = line.loading() == 0 ? line.lanes() : line.loading();
        for (var recipe : PrecisionLine.Job.values()) {
            int row = recipe.ordinal(), y = 62 + row * 42;
            boolean chosen = line.job() == recipe;
            int color = chosen ? GOOD : MUTED;
            box(g, 19, y, 3, 33, color);
            fitted(g, tr("line.job" + row), 28, y + 3, 89, 1f, color);
            fitted(g, tr("line.origin" + row), 28, y + 19, 99, .9f, MUTED);
            int j = 0;
            for (var item : new ItemStack[]{recipe.feed(1), recipe.carrier(1), recipe.product(1)}) {
                int x = 130 + 82 * j;
                box(g, x, y + 1, 58, 31, Stage.current().slotLight);
                g.item(item, leftPos + x + 5, topPos + y + 8);
                fitted(g, Component.literal("× " + item.getCount()), x + 30, y + 12, 26, .92f, TEXT);
                if (mx >= leftPos + x && mx < leftPos + x + 58 && my >= topPos + y && my < topPos + y + 33)
                    g.setTooltipForNextFrame(item.getHoverName(), mx, my);
                if (j < 2) value(g, j == 0 ? "+" : "→", x + 67, y + 12, color);
                j++;
            }
        }
        fitted(g, tr("line.steps", n, line.workEnergy(n), line.workGas(n)), 21, 148, 345, .93f, COLD);
        bar(g, 21, 166, 345, 4, line.progress(), line.duration(), GOOD);
    }

    private void mind(GuiGraphicsExtractor g) {
        box(g, 13, 55, 365, 125, 0xff0b1017);
        fitted(g, tr(menu.trained() ? "echo.adaptive" : "echo.local"), 20, 62, 165, 1f, GOOD);
        var guess = menu.forecast();
        var next = guess < 0 ? tr("echo.wait") : tr("echo.forecast", SuitMind.Task.values()[guess].title());
        fitted(g, next, 194, 62, 175, .94f, guess >= 0 ? POWER : MUTED);
        var icons = new ItemStack[]{new ItemStack(ModItems.PHASE_BRACER.get()),
                new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE),
                new ItemStack(ModItems.QUANTUM_CHESTPLATE.get())};
        for (var task : SuitMind.Task.values()) {
            int i = task.ordinal(), y = 81 + 32 * i;
            int xp = menu.experience(task), rank = task.rank(xp, menu.trained());
            int target = task.target(rank);
            boolean bonus = guess == i;
            int color = bonus ? POWER : COLD;
            box(g, 18, y - 4, 354, 1, Stage.current().slotLight);
            g.item(icons[i], leftPos + 21, topPos + y + 3);
            fitted(g, task.title(), 44, y + 1, 70, .95f, TEXT);
            fitted(g, tr("echo.xp" + i, xp, target), 44, y + 14, 128, .90f, MUTED);
            for (int k = 0; k < 3; k++) box(g, 125 + 14 * k, y + 2, 11, 6, k < rank ? color : Stage.current().slotLight);
            bar(g, 178, y + 9, 62, 5, xp, target, color);
            var effect = switch (task) {
                case TRAVEL -> tr("echo.range", SuitMind.range(rank), bonus ? 4 : 10);
                case MINING -> tr("echo.speed", 25 * rank + (bonus ? 50 : 0));
                case GUARD -> tr("echo.guard", 10 * rank + (bonus ? 10 : 0));
            };
            fitted(g, effect, 248, y + 7, 120, .97f, color);
        }
    }

    private void echo(GuiGraphicsExtractor g, ReconstructionChamber chamber) {
        boolean paired = menu.linkedSuit();
        boolean ready = paired && chamber.complete() && chamber.enabled() && chamber.stored() > 0;
        box(g, 13, 55, 154, 125, 0xff0b1017);
        fitted(g, tr("echo.worn"), 20, 62, 140, 1f, MUTED);
        var pieces = new ItemStack[]{new ItemStack(ModItems.QUANTUM_HELMET.get()),
                new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()), new ItemStack(ModItems.QUANTUM_LEGGINGS.get()),
                new ItemStack(ModItems.QUANTUM_BOOTS.get())};
        var slots = new EquipmentSlot[]{EquipmentSlot.HEAD,
                EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET};
        for (int i = 0; i < pieces.length; i++) {
            int x = 20 + i * 36;
            boolean worn = minecraft.player.getItemBySlot(slots[i]).is(pieces[i].getItem());
            box(g, x, 78, 30, 26, Stage.current().slotLight);
            box(g, x, 104, 30, 2, worn ? GOOD : HOT);
            g.item(pieces[i], leftPos + x + 7, topPos + 83);
        }
        fitted(g, tr(paired ? "echo.match" : chamber.linked() ? "echo.other" : "echo.none"),
                20, 114, 140, .97f, paired ? GOOD : POWER);
        int cap = menu.capacity();
        if (cap > 0) {
            g.item(new ItemStack(cap == PhaseDrive.SUIT ? ModItems.QUANTUM_CHESTPLATE.get()
                    : ModItems.PHASE_BRACER.get()), leftPos + 19, topPos + 133);
            fitted(g, tr("echo.charge", menu.battery(), cap), 41, 137, 118, 1f, COLD);
            bar(g, 20, 156, 138, 6, menu.battery(), cap, COLD);
        } else fitted(g, tr("echo.equip"), 20, 139, 140, .9f, TEXT);
        fitted(g, tr("echo.reserves"), 176, 62, 198, 1f, TEXT);
        for (int i = 0; i < ReconstructionChamber.LIMIT; i++) {
            int x = 176 + 67 * i;
            boolean full = i < chamber.stored();
            box(g, x, 78, 62, 27, 0xff0b1017);
            if (full) g.item(new ItemStack(ModItems.ECHO_MATRIX.get()), leftPos + x + 23, topPos + 83);
            else value(g, "0" + (i + 1), x + 25, 87, MUTED);
            bar(g, x, 105, 62, 3, full ? 1 : 0, 1, GOOD);
        }
        String hint = ready ? "armed" : !paired ? "link" : !chamber.complete() ? "fault"
                : !chamber.enabled() ? "stop" : "empty";
        fitted(g, tr("echo." + hint), 176, 116, 198, 1f, ready ? GOOD : POWER);
        fitted(g, tr("echo.tally", chamber.rescues()), 176, 138, 198, .95f, TEXT);
        fitted(g, tr("echo.balance", chamber.charge(), ReconstructionChamber.PRICE), 176, 156, 198, .95f, COLD);
    }

    private void sky(GuiGraphicsExtractor g, int mx, int my) {
        float tick = playback.position();
        int local = StellarTransit.localAt((int) tick);
        int arrived = StellarTransit.arrivedAt((int) tick);
        int transit = StellarTransit.ALL & ~(local | arrived);
        int total = StellarObservatoryRenderer.sectorCount();
        box(g, 13, 54, 365, 127, 0xff0b1017);
        StellarObservatoryRenderer.show(g, leftPos + 14, topPos + 55, 171, 125, tick,
                playback.time(), playback.selected());
        int x = 194;
        fitted(g, tr(playback.live() ? "sky.live" : playback.paused() ? "sky.frozen" : "sky.review"),
                x, 61, 75, .94f, playback.live() ? GOOD : ACCENT);
        fitted(g, tr("sky.time", decimal(tick / 20), StellarProgress.FINISHED / 20), 274, 61, 98, .96f, TEXT);
        for (int layer = 0; layer < 3; layer++) {
            int y = 83 + layer * 17;
            int count = StellarObservatoryRenderer.finished(layer, tick);
            int color = layer == 0 ? ACCENT : layer == 1 ? GOOD : COLD;
            fitted(g, tr("sky.layer" + layer), x, y, 61, .9f, color);
            bar(g, 256, y + 1, 73, 6, count, total, color);
            fitted(g, Component.literal(count + "/" + total), 334, y, 39, .95f, TEXT);
        }
        fitted(g, tr("sky.fleet"), x, 136, 174, .93f, MUTED);
        for (int id = 0; id < StellarTransit.COUNT; id++) {
            int bit = 1 << id, left = x + id * 26;
            boolean away = (arrived & bit) != 0, crossing = (transit & bit) != 0;
            int ink = away ? GOOD : crossing ? ACCENT : COLD;
            box(g, left, 170, 21, 2, ink);
            hover(g, left, 149, 21, mx, my, tr(away ? "sky.away" : crossing ? "sky.transit" : "sky.docked", id + 1));
        }
        int selected = playback.selected();
        if (selected >= 0) {
            var route = StellarObservatoryRenderer.route(selected, tick);
            fitted(g, tr("sky.route", selected + 1, tr("sky.layer" + route.layer()), route.completed(), route.total()),
                    15, 201, 362, 1f, TEXT);
        } else {
            fitted(g, tr("sky.counts", Integer.bitCount(local), Integer.bitCount(transit), Integer.bitCount(arrived)),
                    15, 201, 362, 1f, TEXT);
        }
    }

    private void orbits(GuiGraphicsExtractor g, MatrioshkaBrain brain, int mx, int my) {
        var grid = brain.grid();
        box(g, 12, 54, 366, 127, 0xff0b1017);
        fitted(g, tr("orbits.sector"), 19, 60, 62, .93f, MUTED);
        for (int row = 0; row < 3; row++) {
            int band = 2 - row;
            int y = 76 + row * 33;
            box(g, 16, y - 2, 358, 1, Stage.current().slotLight);
            fitted(g, tr("orbits.band" + band), 19, y + 4, 65, .95f, TEXT);
            fitted(g, tr("orbits.level", OrbitalStructure.level(band), Integer.bitCount(grid.ready(band))),
                    19, y + 17, 64, .88f, MUTED);
            for (int i = 0; i < 4; i++) {
                int x = 88 + 72 * i;
                boolean busy = (brain.activeMask() & (1 << i)) != 0;
                if (row == 0) {
                    var face = OrbitalStructure.face(brain.front(), i);
                    fitted(g, tr("facility." + face.getName()), x + 7, 60, 62, .96f, busy ? GOOD : TEXT);
                }
                var state = grid.state(band, i);
                boolean ready = state == OrbitalGrid.State.AVAILABLE;
                int ink = ready ? busy ? GOOD : COLD : state == OrbitalGrid.State.INCOMPLETE ? HOT : POWER;
                box(g, x, y + 3, 2, 23, ink);
                var top = !ready ? state.text() : switch (band) {
                    case 2 -> tr("orbits.panels", grid.panels(i));
                    case 1 -> Component.literal(grid.coolant(i) + " mB");
                    default -> tr(busy ? "orbits.busy" : "orbits.wait");
                };
                fitted(g, top, x + 6, y + 4, 62, .9f, ink);
                Component bottom = switch (band) {
                    case 2 -> Component.literal(grid.energy(i) + " FE");
                    case 1 -> tr("orbits.debit", brain.nitrogen());
                    default -> tr("orbits.node", i + 1);
                };
                fitted(g, bottom, x + 6, y + 17, 62, .88f, ready ? TEXT : MUTED);
                if (mx - leftPos >= x && mx - leftPos < x + 69 && my - topPos >= y && my - topPos < y + 29) {
                    var line = state.text().copy().append(" • " + brain.node(band, i).toShortString());
                    if (band == 2 && grid.panels(i) > 0) line.append(" • ").append(tr("orbits.lot", grid.lot(i)));
                    g.setTooltipForNextFrame(line, mx, my);
                }
            }
        }
    }

    private void dock(GuiGraphicsExtractor g, Facility m) {
        boolean ring = m instanceof Synchrotron;
        boolean connected = ring ? ((Synchrotron) m).docked() : ((PositronTrap) m).paired();
        var peer = ring ? ((Synchrotron) m).trapPosition() : ((PositronTrap) m).ringPosition();
        int color = connected ? GOOD : POWER;
        int w = 5 + 2 * m.tier(), d = 9 + 6 * m.tier();
        box(g, 13, 55, 148, 126, 0xff0b1017);
        // Top view from the accelerator. The two consoles face away from one another.
        box(g, 69, 60, 36, 36, GOOD);
        box(g, 72, 63, 30, 30, Stage.current().slotLight);
        box(g, 49, 96, 76, 76, COLD);
        box(g, 53, 100, 68, 68, 0xff0b1017);
        for (int x : new int[]{48, 119}) for (int y : new int[]{95, 166}) box(g, x, y, 7, 7, Stage.current().slotLight);
        box(g, 85, 87, 4, 25, color);
        box(g, 80, 58, 14, 7, ring ? GOOD : POWER);
        box(g, 80, 167, 14, 7, ring ? POWER : COLD);
        g.item(new ItemStack(br.com.quantumindustries.ModItems.POSITRON_TRAP.get()), leftPos + 79, topPos + 68);
        g.item(new ItemStack(br.com.quantumindustries.ModItems.SYNCHROTRON.get()), leftPos + 79, topPos + 128);
        fitted(g, tr(connected ? "beam.linked" : "beam.missing"), 174, 61, 197, .97f, color);
        fitted(g, tr("beam.span", d, w), 174, 78, 197, .93f, TEXT);
        fitted(g, tr(ring ? "beam.trap" : "beam.ring"), 174, 98, 197, .9f, MUTED);
        fitted(g, Component.literal(peer.toShortString()), 174, 111, 197, 1f, ACCENT);
        fitted(g, tr("beam.face", tr("facility." + m.front().getOpposite().getName())), 174, 128, 197, .93f, COLD);
        fitted(g, tr("beam.user"), 174, 143, 197, .91f, TEXT);
        fitted(g, tr("beam.pulse"), 174, 161, 197, .91f, GOOD);
    }

    private void instrument(GuiGraphicsExtractor g, Facility m, OperatingCurve curve) {
        box(g, 13, 55, 153, 125, 0xff0b1017);
        fitted(g, tr(m.running() ? "curve.yield" : "curve.target"), 20, 61, 88, .96f, TEXT);
        String score = curve.percent() + "%";
        value(g, score, 157 - font.width(score), 61, POWER);
        EfficiencyGraph.draw(g, curve, leftPos + 43, topPos + 80, 110, 53);
        fitted(g, Component.literal("100"), 19, 76, 20, .88f, MUTED);
        value(g, "0", 31, 129, MUTED);
        value(g, Integer.toString(curve.minimum()), 40, 139, MUTED);
        String max = Integer.toString(curve.maximum());
        value(g, max, 158 - font.width(max), 139, MUTED);
        bar(g, 20, 153, 138, 3, curve.percent(), 100, COLD);
        fitted(g, curve.reading(), 20, 163, 138, 1f, COLD);
        for (int i = 0; i < 4; i++)
            fitted(g, m.line(i), 176, 61 + i * 16, 198, .95f, i == 0 ? ACCENT : TEXT);
        if (m instanceof PositronTrap trap && trap.confined() > 0)
            bar(g, 176, 72, 197, 3, trap.reserve(), PositronTrap.AUTONOMY, trap.reserve() < 55 ? HOT : COLD);
        fitted(g, tr("curve.buffer", Facility.grouped(m.charge()), m.supply()), 176, 128, 198, .92f, COLD);
        bar(g, 176, 143, 197, 7, m.progress(), m.duration(), GOOD);
        fitted(g, tr("facility.paid", m.cost(), m.used()), 176, 161, 198, .9f, MUTED);
    }

    private void work(GuiGraphicsExtractor g, Facility m) {
        if (m instanceof Cabinet chamber && chamber.preparing()) {
            box(g,13,55,153,125,0xff0b1017);
            fitted(g,tr("facility.energy"),20,63,132,.93f,POWER);
            fitted(g,Component.literal(m.charge()+" FE"),20,77,137,.95f,TEXT);
            fitted(g,m.line(3),20,98,137,.96f,COLD);
            bar(g,20,112,137,6,chamber.liquid(),1000,COLD);
            fitted(g,tr("facility.inlet_n2",m.supply()),20,132,137,.92f,TEXT);
            fitted(g,chamber.circuit(),20,157,137,.92f,POWER);
            int[] values = {chamber.vacuum(),chamber.refrigeration(),chamber.stability()};
            for (int i=0; i<3; i++) {
                int y=62+i*38;
                fitted(g,m.line(i),176,y,197,.98f,values[i]==100?GOOD:TEXT);
                bar(g,176,y+15,197,6,values[i],100,i==1?COLD:GOOD);
            }
            return;
        }
        box(g, 13, 55, 153, 125, 0xff0b1017);
        fitted(g, tr("facility.energy"), 20, 63, 132, .93f, POWER);
        int capacity = ServiceHatch.CAPACITY + (m instanceof Cabinet ? br.com.quantumindustries.orders.QuantumComputer.CAPACITY : 0);
        fitted(g, Component.literal(Facility.grouped(m.charge()) + " / " + Facility.grouped(capacity) + " FE"), 20, 75, 138, .94f, TEXT);
        bar(g, 20, 87, 137, 6, m.charge(), capacity, POWER);
        fitted(g, tr(m instanceof Cabinet ? "facility.inlet_n2" : "facility.coolant", m.supply()), 20, 101, 137, .93f, COLD);
        fitted(g, tr("facility.return", m.returns()), 20, 114, 138, .94f, TEXT);
        fitted(g, tr("facility.heat", m.heat() / 10), 20, 132, 138, .93f, HOT);
        bar(g, 20, 145, 137, 6, m.heat(), 1000, m.heat() > 650 ? HOT : GOOD);
        fitted(g, m instanceof Cabinet rack ? rack.circuit() : tr("facility.sinks", m.fins()), 20, 160, 138, .9f, GOOD);
        for (int i = 0; i < 4; i++) fitted(g, m.line(i), 176, 61 + i * 17, 198, .96f, i == 0 ? ACCENT : TEXT);
        fitted(g, tr("facility.paid", m.cost(), m.used()), 176, 131, 198, .9f, COLD);
        bar(g, 176, 146, 197, 7, m.progress(), m.duration(), GOOD);
        var profile = m.settings() == 1 ? tr("facility.elapsed", m.progress(), m.duration())
                : tr("facility." + m.id() + ".mode." + m.mode());
        fitted(g, profile, 176, 161, 198, .94f, POWER);
    }
    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        var m = menu.machine();
        if (m == null || minecraft.level == null) return;
        keys(m, pt);
        int ink = switch (m.statusState()) {
            case IDLE -> MUTED;
            case WORKING -> GOOD;
            case READY -> GOOD;
            default -> HOT;
        };
        frame(g, m.condition().text(), ink);
        var plan = m.plan();
        fitted(g, m instanceof Cabinet free && free.customRoom() ? Component.translatable("gui.quantumindustries.facility.cabinet.room.size", free.volume())
                : Component.literal(plan.width() + "×" + plan.depth() + "×" + plan.height()), 313, 34, 47, .91f, TEXT);
        panelAt(g, 7, 48, 377, 140);
        panelAt(g, 7, 191, 387, 82);
        if (page == 7 && model != null && model.selected() != null)
            fitted(g, model.selectionStatus(), 15, 201, 361, 1f, TEXT);
        else if (page != 5) fitted(g, m.problem() == null ? m.statusDetail() : m.statusDetail().copy().append(
                m.problem().face() == null ? Component.empty() : Component.literal(" • ").append(tr("facility." + m.problem().face().getName()))),
                15, 201, 361, 1f, m.problem() != null ? POWER : ink);
        fitted(g, switch (page) {
            case 1 -> menu.remote() ? tr("facility.hover") : m.crew().message();
            case 2 -> tr(menu.docked() ? "facility.packing" : "facility.checklist");
            case 7 -> tr(model != null && model.selected() != null ? "model.unpin"
                    : model != null && model.filter() != null ? "model.all" : "model.help");
            case 6 -> tr(m instanceof PositronTrap ? "signal.note" : "diffract.note");
            case 5 -> tr(playback.limit() == 0 ? "sky.first" : playback.selected() >= 0 ? "sky.wide"
                    : playback.live() ? "sky.how" : "sky.local");
            case 4 -> tr(menu.trained() ? "echo.history" : "echo.unlock");
            case 3 -> tr(yard != null ? "yard.how" : m instanceof MatrioshkaBrain ? "orbits.how"
                    : m instanceof IsotopeCascade cascade ? cascade.batch() == 0 ? "iso.pick" : "iso.locked"
                    : m instanceof PrecisionLine ? "line.how"
                    : m instanceof ReconstructionChamber ? "echo.how"
                    : "beam.how");
            default -> m.line(4);
        }, 15, 219, 362, .95f, COLD);
        if (menu.remote() && page == 0) fitted(g,tr("facility.remote"),151,245,219,.95f,COLD);
        if (page == 7 && model != null) miniature(g, m);
        else if (page == 1) map(g, m, mx, my);
        else if (page == 2) materials(g, m, mx, my);
        else if (yard != null) yard.draw(g, (DispatchYard) m, mx, my, page == 3);
        else if (page == 3 && m instanceof IsotopeCascade cascade) isotopes(g, cascade, mx, my);
        else if (page == 3 && m instanceof PrecisionLine line) processLine(g, line, mx, my);
        else if (page == 4 && m instanceof ReconstructionChamber) mind(g);
        else if (page == 3 && m instanceof ReconstructionChamber chamber) echo(g, chamber);
        else if (page == 6 && m instanceof Synchrotron ring && diffraction != null)
            diffraction.draw(g, ring, leftPos, topPos, mx, my);
        else if (page == 6 && m instanceof PositronTrap trap && coincidence != null)
            coincidence.draw(g, trap, leftPos, topPos, mx, my, pt);
        else if (page == 5 && m instanceof MatrioshkaBrain) sky(g, mx, my);
        else if (page == 3 && m instanceof MatrioshkaBrain brain) orbits(g, brain, mx, my);
        else if (page == 3 && (m instanceof Synchrotron || m instanceof PositronTrap)) dock(g, m);
        else if (m instanceof OperatingCurve.Instrument sensor) instrument(g, m, sensor.curve());
        else work(g, m);
        finish(g, mx, my, pt);
    }
}
