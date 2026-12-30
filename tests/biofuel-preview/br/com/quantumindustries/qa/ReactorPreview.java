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
import br.com.quantumindustries.facility.CoreReactor;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.client.gui.FactoryScreen;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ReactorPreview extends FactoryScene<ReactorPreview.View> {
    enum View { CONTOUR, DRAW, MATERIALS, PLANT, CASING, STARTUP, RUNNING, CORE, TRIP, REFILL, RESUME, OUTPUT, CENTRAL }
    private static final ReactorPreview RUN = "reactor".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new ReactorPreview() : null;
    private volatile boolean shot;

    private ReactorPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? (v == View.RESUME ? 4 : 15) : 2000; }

    private static final BlockPos BASE = ORIGIN.above(17), HUB = BASE.east(11), CORE = HUB.east(8).south(5).above();
    private ChamberRig rig;
    private CoreReactor unit;
    private ServiceHatch tank, out;
    private boolean opened;

    @Override protected boolean screen(View v) {
        return switch (v) {
            case DRAW, MATERIALS, STARTUP, TRIP, REFILL, RESUME, OUTPUT, CENTRAL -> true;
            default -> false;
        };
    }
    @Override protected boolean clip(View v) { return v == View.CONTOUR || v == View.RUNNING || v == View.CORE; }
    @Override protected String result() { return "Built all sizes, resumed generation, 19660800 FE and one spent matrix."; }

    private static void complete(ServerPlayer player, Facility site) {
        stand(player, site.getBlockPos());
        for (int y = 0; y < site.plan().height(); y++) {
            site.plan().build(player, y, false, 256);
            site.plan().build(player, y, true, 256);
        }
    }
    private void fill(int water) {
        try (var tx = Transaction.openRoot()) {
            check(tank.fluid(tank.face()).insert(FluidResource.of(Fluids.WATER), water, tx) == water, "supply");
            tx.commit();
        }
    }
    private void setup(ServerPlayer player, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        CabinetPreview.platform(level, BASE.north(2), 22, 14);
        for (int tier = 0; tier < 3; tier++) {
            var origin = HUB.west(tier == 2 ? 0 : tier == 1 ? 12 : 22);
            place(level, origin, ModBlocks.CORE_REACTOR.get());
            unit = (CoreReactor) level.getBlockEntity(origin);
            stand(player, origin);
            check(unit.bind(player), "owner");
            for (int i = 0; i < tier; i++) check(unit.command(player, LARGER), "tier");
            if (tier == 2) break;
            complete(player, unit);
            check(unit.plan().scan(level, player.getUUID()).ready(), "structure");
        }
        check(unit.command(player, PROJECT), "projection");
    }
    private void finishPlant(ServerPlayer player, ServerLevel level) {
        complete(player, unit);
        var layout = unit.plan().scan(level, player.getUUID());
        check(layout.ready(), "build " + layout.problem());
        tank = layout.port(WATER_INLET);
        out = layout.port(FE_OUTLET);
        check(layout.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CORE_CHARGE.get())), "charge");
        fill(2800);
        var p = out.getBlockPos();
        place(level, p.east(), ModBlocks.INSULATED_CONDUIT.get());
        level.setBlockAndUpdate(p.east(2), ModBlocks.FE_INLET.get().defaultBlockState().setValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.WEST));
        rig = ChamberRig.at(player, level, CORE);
        rig.fill();
        for (int i = 0; i <= 8; i++) place(level, HUB.east(i).below(), ModBlocks.DATA_BUS.get());
        for (int i = 1; i <= 2; i++) place(level, HUB.east(8).below().south(i), ModBlocks.DATA_BUS.get());
        place(level, HUB.east(8).south(2), ModBlocks.DATA_BUS.get());
        stand(player, HUB);
        check(unit.command(player, PROJECT), "hide");
        close(player);
    }
    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (v) {
            case DRAW -> stand(player, HUB);
            case CONTOUR -> {
                setup(player, level);
                close(player);
                camera(player, HUB.north(5), 10.5, 145, 36, .5);
            }
            case PLANT -> {
                close(player);
                finishPlant(player, level);
                camera(player, BASE.north(4), 23, 157, 22, 3.1);
            }
            case CASING -> camera(player, HUB.north(5), 14, 147, 18, 4.4);
            case STARTUP -> {
                level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(), "time set 12500");
                stand(player, HUB);
            }
            case TRIP, OUTPUT -> stand(player, HUB);
            case RUNNING -> {
                close(player);
                camera(player, HUB.north(5), 11.5, 178, 5, 4.4);
            }
            case CORE -> camera(player, HUB.north(5), 4.07, 166, 6, 4.5);
            case REFILL -> fill(1200);
            case CENTRAL -> {
                close(player);
                check(unit.generated() == 76800L * ServiceHatch.REACTOR_SCALE && tank.water() == 800 && unit.residue() == 1, "final balance");
                stand(player, rig.rack().getBlockPos());
            }
            default -> {}
        }
    }
    private int pressed, since = -1;
    private long before;
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        if (rig != null) rig.battery().receiveEnergy(512);
        if (out != null) out.extractEnergy(ServiceHatch.OUTLET_RATE);
        if (age == 10) switch (v) {
            case DRAW, STARTUP, TRIP, OUTPUT -> {
                click(player, HUB);
                check(player.containerMenu instanceof br.com.quantumindustries.menu.FacilityMenu, "menu " + player.position());
            }
            case CENTRAL -> rig.open(player);
            default -> {}
        }
        shot = switch (v) {
            case DRAW, PLANT -> age > 48;
            case STARTUP -> unit.running() && age > 18;
            case RESUME -> unit.enabled() && (unit.progress() > 140 || unit.cycles() == 1);
            case TRIP, REFILL -> unit.needsReset() && age > 25;
            case RUNNING -> age > 40;
            case CORE -> age > 49;
            case OUTPUT -> unit.cycles() == 1 && age > 38;
            case CENTRAL -> age > 48;
            default -> age > 29;
        };
        // Any button makes the console look again at once. It must not bring the next pulse forward.
        if (v == View.RESUME && since < 0 && unit.running()) { since = age; pressed = 0; before = unit.generated(); }
        if (v == View.RESUME && since >= 0 && age < since + 20 && unit.command(player, PROJECT)) pressed++;
        if (v == View.RESUME && since >= 0 && age == since + 20) {
            long pulses = (unit.generated() - before) / unit.pulseFE();
            System.out.println("REACTOR " + pressed + " clicks, " + pulses + " pulses, one every " + unit.pulseTicks());
            check(pressed == 20 && pulses <= 20 / unit.pulseTicks() + 1, "clicks made " + pulses + " pulses");
        }
        check(age < 800, "stalled " + unit.condition() + " " + unit.progress());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (v == View.CENTRAL) {
            if (game.screen instanceof ComputerScreen && !opened) {
                press(game, "cpu.network");
                press(game, "central.open");
                opened = true;
            }
            return game.screen instanceof FactoryScreen;
        }
        if (!(game.screen instanceof ReactorScreen)) return false;
        switch (v) {
            case MATERIALS -> press(game, "facility.bill");
            case STARTUP, RESUME -> press(game, "facility.start");
            default -> {}
        }
        return true;
    }
}
