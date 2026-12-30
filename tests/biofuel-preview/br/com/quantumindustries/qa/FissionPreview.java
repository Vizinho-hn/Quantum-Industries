package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.ReactorScreen;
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
import br.com.quantumindustries.facility.FissionPlant;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FissionPreview extends FactoryScene<FissionPreview.View> {
    enum View { PLANTS, COMPACT, VESSEL, ROOF, PLAN, PARTS, BASIC, HEAT, COLD, CYCLE, ROTOR, TRIP, ALARM, RESUME, ACTIVE, AXLE, DONE, VAULT, LAB, LIMIT }
    private static final FissionPreview RUN = "fission".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new FissionPreview() : null;
    private volatile boolean shot;
    private int planLayerClicks;

    private FissionPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    private static final BlockPos BASE = ORIGIN.north(42), FOCUS = BASE.north(5);
    private FissionPlant plant;
    private ServiceHatch outlet, feed, cask;
    private long delivered;

    @Override protected boolean screen(View v) {
        return switch (v) {
            case PLANTS, COMPACT, VESSEL, ROOF, ALARM, ACTIVE, ROTOR, AXLE, VAULT -> false;
            default -> true;
        };
    }
    @Override protected boolean clip(View v) {
        return switch (v) {
            case VESSEL, ROTOR, ACTIVE, AXLE -> true;
            default -> false;
        };
    }
    @Override protected String result() {
        return "Fission. Three vessels, two Carnot adjustments, emergency trip, manual reset, spent fuel in dry storage.";
    }
    private void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        var hall = new FactoryHall(level, FOCUS);
        hall.build(22, 15);
        for (int n = 0; n <= 2; n++) {
            int x = n == 0 ? -13 : n == 1 ? 13 : 0;
            hall.sector(x, 0, n + 3);
            var site = FOCUS.offset(x, 0, n + 3);
            plant = LabScene.plant(p, site, ModBlocks.FISSION_PLANT.get(), FissionPlant.class, n, false);
        }
        var ports = plant.plan().scan(level, p.getUUID());
        outlet = ports.port(FE_OUTLET);
        feed = ports.port(MATERIAL_INLET);
        var tank = ports.port(WATER_INLET);
        try (var tx = Transaction.openRoot()) {
            check(tank.fluid(tank.face()).insert(FluidResource.of(Fluids.WATER), 8000, tx) == 8000, "water");
            tx.commit();
        }
        var bin = ports.port(MATERIAL_OUTLET).getBlockPos().south();
        level.setBlockAndUpdate(bin, ModBlocks.DRY_CASK.get().defaultBlockState().setValue(HORIZONTAL_FACING, NORTH));
        cask = (ServiceHatch) level.getBlockEntity(bin);
        cask.assign(p.getUUID());
        close(p);
        camera(p, FOCUS, 21, 176, 23, 2);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case PLANTS -> setup(p, level);
            case COMPACT -> camera(p, FOCUS.west(13), 9.3, 150, 17, 2.2);
            case ROOF -> camera(p, FOCUS, 13.8, 133, 43, 4.4);
            case PLAN, DONE -> stand(p, BASE);
            case BASIC -> check(feed.supply(new ItemStack(ModItems.FUEL_BUNDLE.get())), "assembly");
            case COLD -> check(plant.plan().build(p, 8, true, 4) == 4, "extra cooling");
            case ROTOR, ACTIVE -> close(p);
            case TRIP -> {
                stand(p, BASE);
                level.setBlockAndUpdate(BASE.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            case ALARM -> {
                close(p);
                camera(p, FOCUS, 14, 161, 16, 4);
            }
            case RESUME -> {
                stand(p, BASE);
                level.removeBlock(BASE.south(), false);
            }
            case VAULT -> {
                close(p);
                camera(p, cask.getBlockPos(), 1.75, 147, 14, .76);
            }
            case LAB -> {
                stand(p, BASE);
                QuantumGuidebookMenu.open(p, "fission_plant");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        delivered += outlet.extractEnergy(ServiceHatch.OUTLET_RATE);
        if (age == 9 && (v == View.PLAN || v == View.TRIP || v == View.RESUME || v == View.DONE)) click(p, BASE);
        if (v == View.VESSEL) camera(p, FOCUS, 14.1, 140f + age * .36f, 18, 3.7);
        if (v == View.ROTOR) camera(p, BASE, 1.6, 174f + age * .17f, 3, 4.52);
        if (v == View.ACTIVE) camera(p, FOCUS, 13.8, 192f + age * .23f, 16, 3.82);
        if (v == View.AXLE) camera(p, BASE, 2.4, 183, 2, 4.44);
        shot = switch (v) {
            case PLANTS -> age > 53;
            case COMPACT, ROOF -> age > 36;
            case ALARM -> age > 46 && plant.needsReset() && !plant.running() && plant.trips() == 1;
            case VESSEL -> age > 64;
            case BASIC -> age > 22 && plant.efficiency() == 65 && plant.progress() > 0;
            case HEAT -> age > 26 && plant.efficiency() == 90;
            case COLD -> age > 22 && plant.efficiency() == 100;
            case ROTOR -> age > 68 && plant.running();
            case TRIP -> age > 28 && plant.needsReset() && plant.trips() == 1;
            case RESUME -> age > 31 && !plant.needsReset() && plant.running();
            case ACTIVE -> age > 74;
            case AXLE -> age > 35 && plant.cycles() == 1;
            case DONE -> age > 30 && cask.stock().getCount() == 1 && plant.generated() == delivered;
            default -> age > 26;
        };
        check(age < 365, "stalled " + plant.condition() + " " + plant.progress() + " " + plant.efficiency());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.LIMIT) {
            for (int i = 0; i < 6; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (!screen(v)) return game.screen == null;
        if (!(game.screen instanceof ReactorScreen)) return false;
        switch (v) {
            case PLAN -> {
                var screen = game.screen;
                var label = net.minecraft.network.chat.Component.translatable("gui.quantumindustries.qui.facility.above");
                boolean layerVisible = screen.children().stream().anyMatch(widget ->
                        widget instanceof net.minecraft.client.gui.components.Button button
                                && button.visible && button.active && button.getMessage().equals(label));
                if (!layerVisible) {
                    press(game, "facility.drawing");
                    return false;
                }
                press(game, "facility.above");
                return ++planLayerClicks == 4;
            }
            case PARTS -> press(game, "facility.bill");
            case BASIC -> press(game, "facility.work");
            case HEAT -> { for (int i = 0; i < 6; i++) press(game, "curve.raise"); }
            case RESUME -> press(game, "facility.start");
            default -> {}
        }
        return true;
    }
}
