package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.client.gui.ReactorScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.ConstructionCrew;
import br.com.quantumindustries.facility.ConstructionDock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.menu.FacilityMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** Film the real console and physical stock, without setting a single plan cell in the fixture. */
final class AssemblySitePreview extends FactoryScene<AssemblySitePreview.View> {
    enum View { ARRIVAL, BILL, FILTER, LIST, STAGED, DEPOT, PLAN, MODEL, SLICE, BACK, LAUNCH, LIVE, BUILD, READY, PROOF, ASSEMBLED }
    private final boolean orbit;
    private final BlockPos base;
    private final StellarCapture capture = new StellarCapture();
    private final boolean clips = Boolean.getBoolean("quantumindustries.captureFrames");
    private volatile boolean ready, rolling;
    private volatile int time;
    private int last = -2, finished = -1, floor = -1;
    private double focus;
    private Facility core;
    private ConstructionDock dock;

    AssemblySitePreview(boolean orbit) {
        super(View.values());
        this.orbit = orbit;
        base = orbit ? OrbitPreview.BASE : ORIGIN.north(29);
    }
    @Override protected int timeoutTicks() { return 6800; }
    @Override protected int duration(View view) { return ready ? 0 : 8000; }
    @Override protected boolean screen(View view) {
        return switch (view) {
            case BILL, FILTER, LIST, STAGED, DEPOT, PLAN, MODEL, SLICE, BACK, LAUNCH, LIVE, PROOF, ASSEMBLED -> true;
            default -> false;
        };
    }
    @Override protected String result() {
        return "Survival " + core.id() + " full automatic build, " + core.plan().required() + " parts in " + finished
                + " ticks, dock empty and machine off";
    }
    void frame() {
        if (!clips || !rolling || time < last + 2) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.screen != null) return;
        last = time;
        capture.grab(game, "build", last);
    }

    private void stand(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + 3.5, 180, 18);
    }
    @Override protected void enter(View view, ServerPlayer p, ServerLevel level) {
        ready = false;
        switch (view) {
            case ARRIVAL -> {
                if (orbit) new OrbitPreview().enter(OrbitPreview.View.ARRIVAL, p, level);
                else camera(p, base.north(9), 22, 150, 22);
            }
            case DEPOT -> {
                check(p.getInventory().isEmpty(), "all parts transferred from inventory");
                p.closeContainer();
                stand(p);
            }
            case BILL, PLAN, PROOF -> {
                p.closeContainer();
                stand(p);
            }
            case BUILD -> {
                p.closeContainer();
                p.setNoGravity(true);
                rolling = true;
            }
            case READY -> {
                rolling = false;
                check(dock.isEmpty() && !core.enabled() && !core.crew().active(), "exact debit, safe shutdown");
                var survey = core.plan().scan(level, p.getUUID());
                int requiredFins = core.plan().materials().getOrDefault(ModBlocks.COOLING_FIN.get(), 0);
                check(survey.ready() && survey.matched() == core.plan().required(), "final survey");
                check(core.fins() == requiredFins && survey.fins() == requiredFins, "mandatory cooling only");
                for (var cell : core.plan().cells()) {
                    if (cell.optional()) check(level.isEmptyBlock(cell.pos()), "optional socket occupied");
                }
            }
            default -> {}
        }
    }
    private boolean setup(ServerPlayer p, ServerLevel level) {
        if (age < 35 || orbit && level.dimension() != Level.END) return false;
        if (core == null) {
            for (int x = -1; x <= 1; x++) for (int z = -2; z <= 1; z++) {
                var at = base.offset(16 * x, 0, 16 * z);
                level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
                if (!level.isPositionEntityTicking(at)) return false;
            }
            br.com.quantumindustries.engineering.TechnologyCatalog.validate();
            if (orbit) OrbitPreview.pad(level);
            else new FactoryHall(level, base.north(9)).build(23, 19);
            stand(p);
            place(level, base.below(), ModBlocks.CONSTRUCTION_DOCK.get());
            place(level, base, orbit ? ModBlocks.MATRIOSHKA_BRAIN.get() : ModBlocks.FUSION_PLANT.get());
            core = (Facility) level.getBlockEntity(base);
            dock = (ConstructionDock) level.getBlockEntity(base.below());
            check(core.bind(p), "owner");
            for (int i = 1; i < core.tiers(); i++) check(core.command(p, Facility.Action.LARGER), "scale");
            ConstructionPreview.stock(core, p.getInventory());
            check(dock.getContainerSize() == 27 && core.matched() == 0, "empty site");
            p.setNoGravity(true);
            camera(p, base, 3.7, 154, 13, .65);
        }
        return age > 80;
    }
    @Override protected void tick(View view, ServerPlayer p, ServerLevel level) {
        if (view == View.ARRIVAL) {
            ready = setup(p, level);
            check(age < 720, "chunks");
            return;
        }
        if ((view == View.PLAN || view == View.PROOF || view == View.BILL || view == View.DEPOT)
                && age % 20 == 8 && p.containerMenu == p.inventoryMenu) click(p, base);
        if (view == View.LIVE) {
            check(core.crew().active() && !core.enabled(), "local model must not stop or power the machine");
            time++;
        }
        if (view == View.BUILD || view == View.READY) {
            time++;
            check(p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "survival");
            check(core.complete() || core.crew().state() == ConstructionCrew.State.FLIGHT, "stalled " + core.crew().state()
                    + " " + core.statusDetail().getString() + " matched " + core.matched());
            if (floor != core.layer()) {
                floor = core.layer();
                System.out.println("BUILD_FLOOR " + floor + " " + time + " " + core.matched());
            }
            if (core.complete() && finished < 0) finished = time;
            int count = 0;
            for (int i = 0; i < dock.getContainerSize(); i++) count += dock.getItem(i).getCount();
            check(count + core.matched() == core.plan().required(), "conservation at " + time);
            focus += Math.clamp(floor - focus, -.085, .085);
            if (orbit) {
                double radius = 6.2 + Math.min(16, focus) * 1.39;
                camera(p, base, radius, 132 + time * .094f, 23, 1.2 + focus * .61);
            } else camera(p, base.north(9), 17.8 + focus * .12, 132 + time * .049f, 28, 1.35 + focus * .34);
        }
        ready = switch (view) {
            case MODEL, SLICE, BACK -> age > 20 && core.layer() == 0 && core.matched() == 0 && !core.crew().active();
            case LIVE -> age > 64 && core.matched() >= 12;
            case LAUNCH -> age > 18 && core.crew().size() > 0;
            case BUILD -> finished >= 0 && time > finished + 35;
            case READY -> age > 42 && (!clips || capture.finished());
            case PROOF -> core.complete() && age > 32;
            default -> age > 24;
        };
        check(age < (view == View.BUILD ? 3300 : 200), "construction timeout " + p.containerMenu);
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return game.screen == null;
        if (view == View.DEPOT && game.screen instanceof ContainerScreen) return true;
        if (!(game.screen instanceof FacilityScreen || game.screen instanceof ReactorScreen)) return false;
        if (view == View.LIST) check(BiofuelPanelPreview.find(game, "model.home") != null, "part opened in model");
        if (view == View.BILL || view == View.LIST) press(game, "facility.bill");
        if (view == View.FILTER) {
            var preview = ((FacilityMenu) game.player.containerMenu).machine();
            var parts = new java.util.ArrayList<>(preview.plan().materials().keySet());
            int index = parts.indexOf(orbit ? ModBlocks.HEAT_LOOP.get() : ModBlocks.TOROIDAL_COIL.get());
            check(index >= 0 && index < 12, "material in first page");
            double x = game.screen.width / 2d, y = game.screen.height / 2d;
            if (orbit) BiofuelPanelPreview.click(game, x - 186 + index / 6 * 184, y - 77 + index % 6 * 20, false);
            else BiofuelPanelPreview.click(game, x - 71 + index % 4 * 40, y - 61 + index / 4 * 18, false);
        }
        if (view == View.STAGED) press(game, "facility.supply");
        if (view == View.DEPOT) press(game, "facility.dock");
        if (view == View.MODEL || view == View.LIVE || view == View.ASSEMBLED) press(game, "model.open");
        if (view == View.SLICE) {
            for (int i = 0; i < (orbit ? 7 : 4); i++) press(game, "model.lower");
        }
        if (view == View.BACK) press(game, "model.back");
        if (view == View.LAUNCH) press(game, "facility.deploy");
        if (view == View.PROOF) press(game, "facility.drawing");
        return true;
    }
}
