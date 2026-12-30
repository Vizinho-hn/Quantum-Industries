package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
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
import br.com.quantumindustries.facility.Synchrotron;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.world.level.block.state.BlockState;

import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class RingPreview extends FactoryScene<RingPreview.View> {
    enum View { PLANTS, ARC, PLAN, MODEL, ROTATE, PARTS, BASIC, PHASE, TURN, FAULT_MAP, FAULT_MODEL, LOCATE, REPAIR, LAP, CORNER, BREAK, RETAINED,
        RETURN, DETECTOR, READY, DIFFRACTION, SHORT, MEDIUM, REFERENCE, COUPLING, OUTPUT, LAB, OPTIMUM }
    private static final RingPreview RUN = "ring".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new RingPreview() : null;
    private volatile boolean shot;

    private RingPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    private static final BlockPos BASE = ORIGIN.north(44), FOCUS = BASE.north(10), GUIDE = BASE.above(3).east(3);
    private Synchrotron unit;
    private final ServiceHatch[] battery = new ServiceHatch[3];
    private ServiceHatch output;
    private BlockState aligned;
    private int budget;

    @Override protected boolean screen(View v) {
        return switch (v) {
            case PLAN, MODEL, ROTATE, PARTS, BASIC, PHASE, TURN, FAULT_MAP, FAULT_MODEL, LOCATE, REPAIR, BREAK, RETAINED, READY, DIFFRACTION,
                    SHORT, MEDIUM, REFERENCE, COUPLING, LAB, OPTIMUM -> true;
            default -> false;
        };
    }
    @Override protected boolean clip(View v) {
        return v == View.ARC || v == View.LAP || v == View.CORNER || v == View.RETURN || v == View.DETECTOR;
    }
    @Override protected String result() {
        return "Synchrotron. 9, 15 and 21 blocks, 3D model, local cut and guide location, RF controls, power pause, four witnesses, local quartz diffraction at three wavelengths.";
    }
    private void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        var hall = new FactoryHall(level, FOCUS);
        hall.build(36, 19);
        hall.sector(0, 0, 10);
        hall.sector(23, 0, 7);
        hall.sector(-21, 0, 4);
        for (int size = 0; size <= 2; size++) {
            var site = size == 2 ? BASE : size == 1 ? BASE.east(23).north(3) : BASE.west(21).north(6);
            unit = LabScene.plant(p, site, ModBlocks.SYNCHROTRON.get(), Synchrotron.class, size, false);
            var ports = unit.plan().scan(level, p.getUUID());
            battery[size] = ports.port(FE_INLET);
            output = ports.port(MATERIAL_OUTLET);
            check(ports.port(MATERIAL_INLET).supply(new ItemStack(ModItems.MINERAL_CARTRIDGE.get(), size == 2 ? 4 : 9)), "cartridges");
            check(ports.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4)), "cold");
        }
        close(p);
        camera(p, FOCUS, 29, 177, 29, 2.5);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case PLANTS -> setup(p, level);
            case PLAN, BREAK, READY -> stand(p, BASE);
            case BASIC -> budget = 800;
            case TURN -> {
                aligned = level.getBlockState(GUIDE);
                check(unit.samples() == 4 && unit.progress() > 0, "retained");
                level.setBlockAndUpdate(GUIDE, aligned.setValue(HORIZONTAL_FACING, NORTH));
            }
            case REPAIR -> {
                level.setBlockAndUpdate(GUIDE, aligned);
                for (int y = 1; y <= 3; y++) check(unit.plan().build(p, y, true, 2) == 2, "fins");
            }
            case LAP -> {
                close(p);
                budget = 6960;
            }
            case RETURN -> {
                close(p);
                budget = 2320;
            }
            case OUTPUT -> {
                close(p);
                camera(p, BASE, 2.7, 161, 8, 1);
            }
            case LAB -> {
                stand(p, BASE);
                QuantumGuidebookMenu.open(p, "synchrotron");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        battery[0].receiveEnergy(150);
        battery[1].receiveEnergy(150);
        if (budget > 0) budget -= battery[2].receiveEnergy(Math.min(budget, 512));
        if (age == 9 && (v == View.PLAN || v == View.BREAK || v == View.READY)) click(p, BASE);
        if (v == View.ARC) camera(p, FOCUS.east(23), 13.7, 143f + age * .32f, 29, 2.4);
        if (v == View.LAP) camera(p, FOCUS, 16.2, 150f + age * .29f, 39, 3.5);
        if (v == View.DETECTOR) camera(p, FOCUS, 10.7, 123 + age * .38f, 30, 5.1);
        if (v == View.CORNER) camera(p, BASE.west(10).north(15), 7.5, 218f, 26, 3.3);
        if (v == View.RETURN) camera(p, FOCUS, 16.6, 199f + age * .17f, 35, 3.5);
        shot = switch (v) {
            case PLANTS -> age > 130;
            case ARC -> age > 56;
            case MODEL, ROTATE -> age > 24 && unit.layer() == 3 && unit.cost() == 0;
            case FAULT_MAP, FAULT_MODEL, LOCATE -> age > 24 && unit.problem() != null
                    && unit.problem().pos().equals(GUIDE) && unit.samples() == 4 && unit.resets() == 1;
            case BASIC -> age > 16 && unit.efficiency() == 64 && unit.cost() == 800;
            case PHASE -> age > 20 && unit.efficiency() == 91;
            case TURN -> age > 19 && unit.resets() == 1 && unit.faults() == 1;
            case REPAIR -> age > 18 && unit.efficiency() == 100 && unit.complete();
            case LAP -> unit.marks() >= 2;
            case CORNER -> age > 56 && unit.marks() == 3;
            case BREAK -> age > 23 && unit.marks() == 3 && unit.condition() == Facility.Condition.POWER;
            case RETAINED -> age > 18 && unit.marks() == 3 && unit.condition() == Facility.Condition.POWER;
            case DETECTOR -> age > 61;
            case RETURN -> age > 55 && unit.completed() == 4;
            case READY, DIFFRACTION, SHORT, MEDIUM, REFERENCE, COUPLING -> age > 27 && unit.cost() == 10080 && unit.used() == 840 && unit.cycles() == 1
                    && unit.scans() == 4 && output.product().getCount() == 4;
            default -> age > 25;
        };
        check(age < 360, "stalled " + unit.cost() + " " + unit.used() + " " + unit.progress() + " " + unit.condition());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.OPTIMUM) {
            for (int i = 0; i < 9; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (!screen(v)) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case PLAN -> {
                press(game, "facility.drawing");
                for (int i = 0; i < 3; i++) press(game, "facility.above");
            }
            case MODEL, FAULT_MODEL -> press(game, "model.open");
            case ROTATE -> {
                var ui = game.screen;
                double x = BiofuelPanelPreview.canvas(ui, "logicalX", ui.width / 2d - 83);
                double y = BiofuelPanelPreview.canvas(ui, "logicalY", ui.height / 2d - 23);
                var left = new MouseButtonInfo(0, 0);
                var down = new MouseButtonEvent(x, y, left);
                var drag = new MouseButtonEvent(x + 40, y - 22, left);
                check(ui.mouseClicked(down, false), "focus scale model");
                check(ui.mouseDragged(drag, 40, -22), "turn scale model");
                ui.mouseReleased(drag);
                check(ui.mouseScrolled(x, y, 0, -1), "local section");
                press(game, "model.work");
            }
            case FAULT_MAP -> press(game, "facility.drawing");
            case LOCATE -> press(game, "model.focus");
            case REPAIR -> press(game, "facility.work");
            case PARTS -> press(game, "facility.bill");
            case RETAINED, DIFFRACTION -> press(game, "diffract.tab");
            case SHORT -> press(game, "diffract.short");
            case MEDIUM -> press(game, "diffract.medium");
            case REFERENCE -> press(game, "diffract.reference");
            case COUPLING -> press(game, "beam.dock");
            case BASIC -> press(game, "facility.work");
            case PHASE -> { for (int i = 0; i < 9; i++) press(game, "curve.raise"); }
            default -> {}
        }
        return true;
    }
}
