package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import br.com.quantumindustries.facility.PositronTrap;
import br.com.quantumindustries.facility.Synchrotron;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.core.Direction.NORTH;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class TrapPreview extends FactoryScene<TrapPreview.View> {
    enum View { PLAN, LANDING, COUPLED, VESSEL, CONNECTION, BASIC, PEAK, FLY, LINK, CAPTURE, BACKUP, SUPPLY, ASSAY, RESULT, SIGNALS, NARROW, MID, WIDE, REPLAY, LIVE, RECORD, LAB, TEST, SIZES, WINDOW, SHIELDS }
    private static final TrapPreview RUN = "trap".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new TrapPreview() : null;
    private volatile boolean shot;

    private TrapPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    private static final BlockPos BASE = ORIGIN.north(39);
    private Synchrotron ring;
    private PositronTrap trap;
    private BlockPos site, bottle;
    private ServiceHatch power, feed, outlet, accelerator;
    private int budget, signalsEnergy, signalsGas;
    private long pulse;
    private boolean charge;

    @Override protected boolean screen(View v) {
        return switch (v) {
            case PLAN, CONNECTION, BASIC, PEAK, BACKUP, SUPPLY, RESULT, SIGNALS, NARROW, MID, WIDE, REPLAY, LIVE, RECORD, LAB, TEST -> true;
            default -> false;
        };
    }
    @Override protected boolean clip(View v) {
        return v == View.VESSEL || v == View.FLY || v == View.CAPTURE || v == View.ASSAY || v == View.LINK;
    }
    @Override protected String result() {
        return "Positron spectroscopy. Three vessel sizes, physical capture, backup, coincidence, recorder and lab.";
    }
    private void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        var hall = new FactoryHall(level, BASE.north(14));
        hall.build(23, 24);
        hall.sector(0, 4, 10);
        hall.sector(0, -11, 4);
        ring = LabScene.plant(p, BASE, ModBlocks.SYNCHROTRON.get(), Synchrotron.class, 2, true);
        check(ring.configure(p, 9), "phase");
        var line = ring.plan().scan(level, p.getUUID());
        accelerator = line.port(FE_INLET);
        check(line.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "cool");
        check(line.port(MATERIAL_INLET).supply(new ItemStack(ModItems.MINERAL_CARTRIDGE.get(), 4)), "cartridges");
        site = ring.trapPosition();
        bottle = site.south(4);
    }
    private void build(ServerPlayer p, ServerLevel level) {
        trap = LabScene.plant(p, site, ModBlocks.POSITRON_TRAP.get(), PositronTrap.class, 2, false, NORTH);
        var ports = trap.plan().scan(level, p.getUUID());
        power = ports.port(FE_INLET);
        feed = ports.port(MATERIAL_INLET);
        outlet = ports.port(MATERIAL_OUTLET);
        check(trap.paired() && trap.ringPosition().equals(BASE), "contact");
        check(ports.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "nitrogen");
        check(feed.supply(new ItemStack(ModItems.PHASE_CHIP.get(), 4)), "chips");
        check(power.receiveEnergy(480) == 480, "exact reserve");
        close(p);
        camera(p, BASE.north(14), 19.5, 143, 32, 3.8);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case PLAN -> setup(p, level);
            case LANDING -> {
                check(ring.command(p, PROJECT), "mark trap site");
                close(p);
                camera(p, site, 6.8, 28, 21, .8);
            }
            case COUPLED -> build(p, level);
            case VESSEL -> camera(p, bottle, 10.3, 49, 18, 4.45);
            case SIZES -> {
                p.closeContainer();
                var small = LabScene.plant(p, site.east(10).south(2), ModBlocks.POSITRON_TRAP.get(),
                        PositronTrap.class, 0, true, NORTH);
                var medium = LabScene.plant(p, site.west(11).south(1), ModBlocks.POSITRON_TRAP.get(),
                        PositronTrap.class, 1, true, NORTH);
                check(small.capacity() == 1 && medium.capacity() == 2 && trap.capacity() == 4, "vessel size");
                check(small.fins() == 2 && medium.fins() == 4 && trap.fins() == 6, "coolant clearance");
                close(p);
                camera(p, bottle, 17.5, 180, 18, 3.9);
            }
            case WINDOW -> camera(p, bottle.east(10), 6.6, 32, 18, 2.5);
            case SHIELDS -> camera(p, bottle.west(11), 9.2, -39, 19, 3.5);
            case CONNECTION, BACKUP, RESULT -> LabScene.face(p, site, NORTH);
            case PEAK -> {
                for (int y = 1; y <= 3; y++) check(trap.plan().build(p, y, true, 9) == 2, "fins");
            }
            case FLY -> {
                close(p);
                budget = 9280;
            }
            case LINK -> camera(p, site.south(8), 8, 73, 24, 3.4);
            case CAPTURE -> camera(p, bottle, 4.2, 4, 3, 4.5);
            case SUPPLY -> charge = true;
            case ASSAY -> {
                close(p);
                camera(p, bottle, 2.6, -2, 3, 4.5);
            }
            case SIGNALS -> {
                charge = false;
                signalsEnergy = trap.charge();
                signalsGas = trap.supply();
                pulse = trap.flash();
                check(Math.abs(PositronTrap.acceptance(150) - .71349520314) < 1e-10
                        && Math.abs(PositronTrap.acceptance(600) - .993262053) < 1e-9, "ideal lifetime");
                check(PositronTrap.performance(150, 91) == 65 && PositronTrap.performance(600, 100) == 100,
                        "existing normalized speed");
            }
            case RECORD -> {
                p.closeContainer();
                var recorder = new ItemStack(ModItems.SETUP_RECORDER.get());
                p.setItemInHand(InteractionHand.MAIN_HAND, recorder);
                var hit = new BlockHitResult(site.getCenter(), NORTH, site, false);
                p.setShiftKeyDown(true);
                check(recorder.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit)).consumesAction(), "record");
                p.setShiftKeyDown(false);
                check(trap.configure(p, 0) && trap.configure(p, 10), "reset");
                var response = level.getBlockState(site).useItemOn(recorder, level, p, InteractionHand.MAIN_HAND, hit);
                check(response.consumesAction() && trap.mode() == 9 && trap.coolingEnabled(), "apply");
            }
            case LAB -> QuantumGuidebookMenu.open(p, "positron_trap");
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (age == 8 && (v == View.PLAN || v == View.CONNECTION || v == View.BACKUP || v == View.RESULT))
            click(p, v == View.PLAN ? BASE : site);
        if (budget > 0) budget -= accelerator.receiveEnergy(Math.min(512, budget));
        if (charge) power.receiveEnergy(512);
        if (v == View.VESSEL) camera(p, bottle, 10.3, 49 - age * .34f, 18, 4.45);
        if (v == View.FLY) camera(p, BASE.north(13), 19.5, 143 - age * .27f, 29, 3.8);
        shot = switch (v) {
            case PLAN -> age > 36;
            case COUPLED -> age > 31 && ring.docked();
            case VESSEL -> age > 60 && trap.confined() == 0 && trap.flash() == 0;
            case SIZES, WINDOW, SHIELDS -> age > 42;
            case BASIC -> age > 20 && trap.efficiency() == 65 && trap.condition() == Facility.Condition.ARMED;
            case PEAK -> age > 20 && trap.efficiency() == 100;
            case FLY -> ring.marks() == 3;
            case LINK -> trap.confined() == 4;
            case CAPTURE -> age > 25 && trap.reserve() >= 45;
            case BACKUP -> age > 11 && trap.reserve() <= 50 && trap.confined() == 4;
            case SUPPLY -> trap.progress() >= 300 && trap.running() && trap.reserve() >= 95 && trap.reservedChips() == 4;
            case ASSAY -> trap.analyzed() == 4 && level.getGameTime() - trap.flash() >= 5;
            case SIGNALS, NARROW, MID, WIDE, REPLAY, LIVE -> {
                check(trap.mode() == 9 && trap.window() == 600 && trap.analyzed() == 4 && trap.flash() == pulse
                        && trap.charge() == signalsEnergy && trap.supply() == signalsGas
                        && outlet.product().getCount() == 4, "preview is local");
                yield age > (v == View.REPLAY ? 24 : 18);
            }
            case RESULT -> age > 25 && outlet.product().getCount() == 4 && trap.admitted() == 4 && trap.lost() == 0;
            default -> age > 24;
        };
        check(age < 350, "stalled " + ring.condition() + " " + (trap == null ? "no trap" :
                trap.condition() + " " + trap.admitted() + " " + trap.reserve() + " " + trap.analyzed()));
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.TEST) {
            for (int i = 0; i < 9; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (v == View.ASSAY) {
            if (game.screen != null || !(game.level.getBlockEntity(site) instanceof PositronTrap seen)
                    || seen.analyzed() != 4) return false;
            long elapsed = game.level.getGameTime() - seen.flash();
            check(seen.flash() > 0 && elapsed < 14, "coincidence sent to client");
            return elapsed >= 3;
        }
        if (!screen(v) || v == View.RECORD) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case PLAN, CONNECTION -> press(game, "beam.dock");
            case SIGNALS -> press(game, "signal.tab");
            case NARROW -> press(game, "signal.150");
            case MID -> press(game, "signal.300");
            case WIDE -> press(game, "signal.600");
            case REPLAY -> press(game, "signal.replay");
            case LIVE -> press(game, "signal.live");
            case BASIC -> press(game, "facility.work");
            case PEAK -> { for (int i = 0; i < 9; i++) press(game, "curve.raise"); }
            default -> {}
        }
        return true;
    }
}
