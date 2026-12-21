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
import br.com.quantumindustries.facility.IsotopeCascade;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class IsotopePreview extends FactoryScene<IsotopePreview.View> {
    enum View { PLANT, TUNE, PEAK, COOL, SOURCE, WRONG, WATER, FLOW, OUT, END, DISH, WIND, SELECT, CAPTURE, SHADE, REPORT, RECOVER, METERS, BOOK, PEAKS, FOCUS, HELIUM }
    private static final IsotopePreview RUN = "isotope".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new IsotopePreview() : null;
    private volatile boolean shot;

    private IsotopePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 8 : 2000; }

    private static final BlockPos BASE = ORIGIN.north(32), SITE = ORIGIN.east(352).above(16);
    private IsotopeCascade machine;
    private ServiceHatch power, inlet, out;
    private int d, h;
    private boolean ready;
    @Override protected boolean screen(View v) {
        return switch (v) {
            case PLANT, FLOW, END, DISH, CAPTURE, SHADE, RECOVER -> false;
            default -> true;
        };
    }
    @Override protected boolean clip(View v) {
        return switch (v) {
            case PLANT, FLOW, DISH, CAPTURE, RECOVER -> true;
            default -> false;
        };
    }
    @Override protected String result() { return "Cascades in Overworld and End. D " + d + ", He-3 " + h; }
    private void setup(ServerPlayer p, ServerLevel level, boolean end) {
        var base = end ? SITE : BASE;
        if (end) {
            LabScene.terrace(level, base);
            for (int x : new int[]{-9, 9}) {
                LabScene.plant(p, base.offset(x, 0, 0), ModBlocks.ISOTOPE_CASCADE.get(), IsotopeCascade.class,
                        x < 0 ? 0 : 1, true);
            }
        } else {
            br.com.quantumindustries.engineering.TechnologyCatalog.validate();
            var hall = new FactoryHall(level, BASE.north(2));
            hall.build(18, 14);
            hall.sector(0, 0, 4);
        }
        machine = LabScene.plant(p, base, ModBlocks.ISOTOPE_CASCADE.get(), IsotopeCascade.class, 2, true);
        var ports = machine.plan().scan(level, p.getUUID());
        power = ports.port(FE_INLET);
        inlet = ports.port(MATERIAL_INLET);
        out = ports.port(MATERIAL_OUTLET);
        check(ports.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4)), "coolant");
        if (end) {
            check(machine.configure(p, 5) && machine.configure(p, machine.settings()), "wind peak");
        } else {
            var water = ports.port(WATER_INLET);
            try (var tx = Transaction.openRoot()) {
                check(water.fluid(water.face()).insert(FluidResource.of(Fluids.WATER), 9000, tx) == 9000, "water");
                tx.commit();
            }
        }
        close(p);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case PLANT -> setup(p, level, false);
            case TUNE, OUT -> stand(p, BASE);
            case WIND, REPORT, METERS -> stand(p, SITE);
            case FLOW, CAPTURE -> {
                close(p);
                check(inlet.supply(new ItemStack(ModItems.EMPTY_CYLINDER.get(), 3)), "cylinders");
            }
            case END -> {
                d = out.takeProduct(64).getCount();
                check(d == 3 && machine.consumedWater() == 9000, "deuterium");
                close(p);
                p.teleport(new TeleportTransition(level.getServer().getLevel(Level.END),
                        SITE.getCenter().add(0, 6, 4), Vec3.ZERO, 180, 25, TeleportTransition.DO_NOTHING));
            }
            case SHADE -> place(level, SITE.north(2).above(7), Blocks.PURPUR_BLOCK);
            case RECOVER -> {
                close(p);
                place(level, SITE.north(2).above(7), Blocks.AIR);
            }
            case BOOK, HELIUM -> {
                stand(p, SITE);
                QuantumGuidebookMenu.open(p, v == View.BOOK ? "isotope_cascade" : "helium3_cylinder");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (v == View.END && !ready) {
            if (age < 35 || level.dimension() != Level.END || !level.isPositionEntityTicking(SITE)) return;
            setup(p, level, true);
            ready = true;
        }
        power.receiveEnergy(512);
        if (age == 8) switch (v) {
            case TUNE, OUT -> click(p, BASE);
            case WIND, METERS, REPORT -> click(p, SITE);
            default -> {}
        }
        switch (v) {
            case PLANT -> camera(p, BASE.north(2), 9.2, 135 + age * .49f, 13, 3.2);
            case FLOW -> camera(p, BASE.north(2), 6.3, 164 + age * .45f, 6, 3.4);
            case END -> camera(p, SITE.north(2), 19.5, 164, 15, 3);
            case DISH -> camera(p, SITE.north(2), 6.1, 123 + age * .94f, 23, 6.3);
            case CAPTURE -> camera(p, SITE.north(2), 9.3, 184 + age * .43f, 22, 3.65);
            case SHADE -> camera(p, SITE.north(2), 8.1, 197, 24, 5.8);
            case RECOVER -> camera(p, SITE.north(2), 6.7, 148 + age * .54f, 10, 4.1);
            case METERS -> h = machine.produced(true);
            default -> {}
        }
        shot = switch (v) {
            case PLANT, DISH -> age > 59;
            case TUNE -> age > 36 && machine.curve().percent() == 65;
            case PEAK -> age > 20 && machine.curve().percent() == 90;
            case COOL -> age > 21 && machine.curve().percent() == 100;
            case WRONG -> age > 25 && machine.condition() == Facility.Condition.DIMENSION;
            case WATER -> age > 25 && !machine.stellar();
            case FLOW -> age > 80;
            case OUT -> age > 53 && machine.produced(false) == 3;
            case END -> age > 79;
            case SELECT -> age > 24 && machine.stellar() && machine.collectors() == 3;
            case CAPTURE, RECOVER -> age > 65 && machine.running();
            case REPORT -> age > 35 && machine.condition() == Facility.Condition.ISOLATED;
            case METERS -> h == 3 && age > 33;
            default -> age > 31;
        };
        check(age < 660, "wait " + machine.condition() + " " + machine.progress() + " " + machine.collectors());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (v == View.BOOK || v == View.HELIUM) return game.screen instanceof br.com.quantumindustries.client.QuantumGuidebookScreen;
        if (v == View.PEAKS) return LabScene.tap(game, 438, 87);
        if (v == View.FOCUS) {
            for (int i = 0; i < 5; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (!screen(v)) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case PEAK -> { for (int i = 0; i < 5; i++) press(game, "curve.raise"); }
            case COOL -> press(game, "curve.cooling");
            case SOURCE, WIND, REPORT, METERS -> press(game, "iso.tab");
            case WRONG, SELECT -> press(game, "iso.h");
            case WATER -> press(game, "iso.d");
            default -> {}
        }
        return true;
    }
}
