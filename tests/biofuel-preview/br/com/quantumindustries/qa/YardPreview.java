package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.DispatchYard;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.util.List;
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

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.orders.RequestPart.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class YardPreview extends FactoryScene<YardPreview.View> {
    enum View { BRIDGES, YARD, ROUTES, PROGRAM, CONTROL, PICK, MOVE, STOCK, DRAW, REPLACE, READY }
    private static final YardPreview RUN = "yard".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new YardPreview() : null;
    private static final BlockPos BASE = ORIGIN.above(17), HUB = BASE.east(7), CORE = HUB.north(13).above();
    private ChamberRig rig;
    private DispatchYard yard;
    private ServiceHatch battery;
    private PlantBlockEntity lathe;
    private QuantumComputer desk;
    private List<ServiceHatch> outlets;
    private volatile boolean shot;

    private YardPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View view) { return shot ? 11 : 2000; }
    @Override protected boolean screen(View v) {
        return switch (v) { case ROUTES, PROGRAM, CONTROL, STOCK, DRAW, READY -> true; default -> false; };
    }
    @Override protected boolean clip(View v) { return v == View.PICK || v == View.MOVE || v == View.REPLACE; }
    @Override protected String result() { return "Three scales, six bays. Removed 12 copper and restocked exactly 12."; }

    private DispatchYard assemble(ServerPlayer player, ServerLevel level, int tier) {
        var origin = HUB.west(tier == 2 ? 0 : tier == 1 ? 9 : 16);
        place(level, origin, ModBlocks.DISPATCH_YARD.get());
        var site = (DispatchYard) level.getBlockEntity(origin);
        CabinetPreview.stand(player, origin);
        check(site.bind(player), "bind");
        for (int n = 0; n < tier; n++) check(site.command(player, LARGER), "tier");
        for (int y = 0; y < site.plan().height(); y++) site.plan().build(player, y, false, 256);
        check(site.plan().scan(level, player.getUUID()).ready(), "yard build");
        return site;
    }
    private void setup(ServerPlayer player, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        CabinetPreview.platform(level, BASE.north(6), 16, 14);
        for (int i = 0; i < 3; i++) yard = assemble(player, level, i);
        var survey = yard.plan().scan(level, player.getUUID());
        battery = survey.port(FE_INLET);
        outlets = survey.all(MATERIAL_OUTLET);
        var loads = List.of(BRONZE_INGOT, COPPER_INGOT, IRON_INGOT, QUARTZ, DIAMOND, TIN_INGOT);
        var goals = List.of(BRONZE_GEAR, COPPER_INGOT, IRON_INGOT, QUARTZ, DIAMOND, TIN_INGOT);
        for (int i = 0; i < 6; i++) {
            check(survey.all(MATERIAL_INLET).get(i).supply(new ItemStack(loads.get(i).item(), 32)), "inlet " + i);
            if (i > 0) check(yard.configure(player, DispatchYard.rule(i, goals.get(i), i == 1 ? 3 : 2)), "rule " + i);
        }
        rig = ChamberRig.at(player, level, CORE);
        rig.fill();
        desk = rig.desk();
        // The cable leaves the rear of the yard, goes around the chamber and enters its data socket.
        for (int x = 0; x <= 3; x++) {
            place(level, HUB.north(9).west(x), ModBlocks.DATA_BUS.get());
            place(level, HUB.north(16).west(x), ModBlocks.DATA_BUS.get());
        }
        for (int z = 10; z < 16; z++) place(level, HUB.north(z).west(3), ModBlocks.DATA_BUS.get());
        var turn = HUB.north(9).west(4);
        place(level, turn, Station.PRECISION_LATHE.block());
        lathe = (PlantBlockEntity) level.getBlockEntity(turn);
        check(desk.bind(player) && desk.supply(new ItemStack(ModItems.PLANT_GREASE.get(), 16)), "desk");
        desk.allowExport(true);
        close(player);
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (view) {
            case BRIDGES -> {
                setup(player, level);
                camera(player, BASE.north(3), 18, 155, 24, 1.8);
            }
            case YARD -> camera(player, HUB.north(3), 11, 146, 22, 2);
            case ROUTES, STOCK, READY -> CabinetPreview.stand(player, HUB);
            case PICK -> {
                close(player);
                check(yard.enabled() && yard.goal(0) == 4, "GUI rule and start");
                camera(player, HUB, 7.7, 166, 4, 2.1);
            }
            case MOVE -> camera(player, HUB, 7.4, 208, 9, 2.15);
            case DRAW -> {
                check(yard.ready() == 6 && outlets.get(1).takeProduct(12).getCount() == 12, "take 12");
            }
            case REPLACE -> {
                close(player);
                camera(player, HUB.west(1), 5.4, 153, 7, 2.2);
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        battery.receiveEnergy(512);
        rig.battery().receiveEnergy(512);
        desk.receiveEnergy(96);
        lathe.receiveEnergy(64);
        if (age == 5 && (v == View.ROUTES || v == View.STOCK || v == View.READY)) click(player, HUB);
        shot = switch (v) {
            case BRIDGES -> age >= 52 && desk.workAllowed();
            case CONTROL -> yard.enabled() && age > 12;
            case PICK -> yard.lane() >= 0 && yard.progress() >= 10 && age > 24;
            case MOVE -> age > 76 && yard.lane() >= 0 && yard.progress() >= 10;
            case STOCK -> age > 42 && yard.ready() == 6;
            case DRAW -> yard.stored(1) == 4 && age > 7;
            case REPLACE -> yard.sent(1) == 28 && age > 26;
            case READY -> age > 34 && yard.ready() == 6 && yard.comparator() == 15;
            default -> age > 27;
        };
        check(age < 1000, "stalled " + v + " " + yard.statusDetail() + " " + yard.ready() + " " + desk.statusDetail());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case ROUTES -> press(game, "yard.routes");
            case PROGRAM -> press(game, "yard.set");
            case CONTROL -> { press(game, "facility.work"); return falseIfStartHidden(game); }
            default -> press(game, "facility.work");
        }
        return true;
    }
    private boolean falseIfStartHidden(Minecraft game) {
        for (var element : game.screen.children())
            if (element instanceof net.minecraft.client.gui.components.Button key && key.visible && key.active
                    && key.getMessage().equals(net.minecraft.network.chat.Component.translatable("gui.quantumindustries.qui.facility.start"))) {
                press(game, "facility.start");
                return true;
            }
        return false;
    }
}
