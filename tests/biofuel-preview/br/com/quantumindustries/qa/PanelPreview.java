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
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PanelPreview extends FactoryScene<PanelPreview.View> {
    enum View { STATION, BASIC, BLANK, SINGLE, CASSETTE, ALIGN, COOL, STACK, BACK, TUNE, SELECT, DONE, DELIVERY, GUIDE, LAB, CENTER, MIRROR }
    private static final PanelPreview RUN = "panels".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new PanelPreview() : null;
    private volatile boolean shot;

    private PanelPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    private static final BlockPos BASE = ORIGIN.north(27);
    private Calibration lab;
    private ServiceHatch power, input, output;
    private int lot;
    @Override protected boolean screen(View v) {
        return switch (v) {
            case STATION, BLANK, STACK, DELIVERY -> false;
            default -> true;
        };
    }
    @Override protected boolean clip(View v) { return v == View.BLANK || v == View.STACK; }
    @Override protected String result() {
        return "Optical bench. Polarization, extra cooling, one panel plus one 8-panel cassette, matching lot and 4560 FE.";
    }
    private void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        var hall = new FactoryHall(level, BASE.north());
        hall.build(14, 11);
        hall.sector(0, 0, 1);
        lab = LabScene.plant(p, BASE, ModBlocks.CALIBRATION_CHAMBER.get(), Calibration.class, 0, false);
        var ports = lab.plan().scan(level, p.getUUID());
        power = ports.port(FE_INLET);
        input = ports.port(MATERIAL_INLET);
        output = ports.port(MATERIAL_OUTLET);
        check(ports.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 3)), "N₂");
        close(p);
        camera(p, BASE.north(), 3.85, 151, 17, 1.48);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case STATION -> setup(p, level);
            case BASIC -> {
                stand(p, BASE);
                check(input.supply(new ItemStack(ModItems.PANEL_BLANK.get())), "blank");
            }
            case BLANK, STACK -> close(p);
            case SINGLE, BACK -> stand(p, BASE);
            case CASSETTE -> {
                lot = lab.lot();
                check(input.supply(new ItemStack(ModItems.PANEL_PACK.get())), "cassette");
            }
            case DELIVERY -> {
                close(p);
                camera(p, BASE, 1.54, 187, 9, .66);
            }
            case GUIDE, LAB -> {
                stand(p, BASE);
                QuantumGuidebookMenu.open(p, v == View.GUIDE ? "calibrated_panel" : "calibration_chamber");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (lab.cycles() == 0) power.receiveEnergy(Math.min(512, 1200 - (int)lab.cost() - power.energy()));
        if (v.ordinal() >= View.COOL.ordinal() && age > 10 && lab.cycles() == 1)
            power.receiveEnergy(Math.min(512, 4560 - (int)lab.cost() - power.energy()));
        if (age == 9 && (v == View.BASIC || v == View.SINGLE || v == View.BACK)) click(p, BASE);
        if (v == View.BLANK) camera(p, BASE, 1.2, 202f - age * .34f, 5, 1.48);
        if (v == View.STACK) camera(p, BASE, 1.48, 187f - age * .32f, 4, 1.32);
        shot = switch (v) {
            case STATION -> age > 56;
            case BLANK -> age > 100;
            case BASIC -> age > 33 && lab.efficiency() == 65;
            case SINGLE -> age > 34 && lab.cost() == 1200 && output.product().getCount() == 1;
            case ALIGN -> age > 26 && lab.efficiency() == 91;
            case COOL -> age > 27 && lab.efficiency() == 100 && lab.panels() == 8 && lab.running();
            case STACK -> age > 81;
            case TUNE -> age > 25 && lab.mode() == 11;
            case SELECT -> age > 21 && lab.efficiency() == 100;
            case DONE -> age > 29 && lab.cycles() == 2 && output.product().getCount() == 9 && lot == lab.lot()
                    && lab.cost() == 4560 && lab.used() == 2100;
            default -> age > 28;
        };
        check(age < 420, "stall " + lab.mode() + " " + lab.condition() + " " + lab.progress() + " " + lab.cost() + " " + lab.used());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (v == View.GUIDE) return game.screen instanceof br.com.quantumindustries.client.QuantumGuidebookScreen;
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.CENTER || v == View.MIRROR) {
            for (int i = 0; i < 6; i++) LabScene.tap(game, 360, 221);
            return v == View.MIRROR || LabScene.tap(game, 417, 221);
        }
        if (!screen(v)) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case ALIGN -> { for (int i = 0; i < 6; i++) press(game, "curve.raise"); }
            case COOL -> press(game, "curve.cooling");
            case TUNE -> { for (int i = 0; i < 5; i++) press(game, "curve.raise"); }
            case SELECT -> { for (int i = 0; i < 5; i++) press(game, "curve.lower"); }
            default -> {}
        }
        return true;
    }
}
