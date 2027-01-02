package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CabinetPreview extends FactoryScene<CabinetPreview.View> {
    enum View { STARTER, BLUEPRINT, MATERIALS, PROJECTION, CALIBRATE, PULSES, SMALL, FE, CRYO, TOP, CONSOLE, MEDIUM, LARGE, SCALE, DISPATCH, FOUR, TURN, RESULT }
    private static final CabinetPreview RUN = "cabinet".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new CabinetPreview() : null;
    private static final BlockPos BASE = ORIGIN.above(19), LAB = BASE.east(7), HUB = BASE.east(4).north(8);
    private volatile boolean shot;
    private final List<PlantBlockEntity> cells = new ArrayList<>();
    private final List<ServiceHatch> batteries = new ArrayList<>();
    private Calibration bench;
    private Cabinet rack;

    private CabinetPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View view) { return shot ? 11 : 2000; }
    @Override protected boolean screen(View view) {
        return switch (view) {
            case BLUEPRINT, MATERIALS, PULSES, FOUR, RESULT -> true;
            default -> false;
        };
    }
    @Override protected boolean clip(View view) { return view == View.CALIBRATE || view == View.DISPATCH || view == View.TURN; }
    @Override protected String result() { return "Three scales. Ten pulses, four live machines and 16 delivered gears."; }

    static void platform(ServerLevel level, BlockPos center, int width, int depth) {
        for (int x = -width; x <= width; x++) for (int z = -depth; z <= depth; z++) {
            int i = Math.abs(x), j = Math.abs(z);
            BlockPos p = center.offset(x, -1, z);
            place(level, p, i % 9 == 5 || j % 9 == 5 ? Blocks.WAXED_OXIDIZED_CUT_COPPER :
                    (i + j) % 3 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
            if (i == width || j == depth) {
                boolean pillar = i == width && j % 5 == 0 || j == depth && i % 5 == 0;
                place(level, p.above(), pillar ? Blocks.STONE_BRICKS : Blocks.IRON_BARS);
                if (pillar) place(level, p.above(2), Blocks.LANTERN);
            }
        }
    }
    static void stand(ServerPlayer player, BlockPos site) {
        player.setGameMode(GameType.CREATIVE);
        player.connection.teleport(site.getX() + .5, site.getY(), site.getZ() + 3.5, 180, 18);
    }
    private void build(ServerPlayer user, ServerLevel level, Facility machine) {
        stand(user, machine.getBlockPos());
        for (int i = 0; i < machine.plan().height(); i++) {
            machine.plan().build(user, i, false, 256);
            machine.plan().build(user, i, true, 256);
        }
        var report = machine.plan().scan(level, user.getUUID());
        check(report.ready(), "missing " + report.problem());
        batteries.add(report.port(FE_INLET));
        check(report.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 6)), "gas");
        if (machine instanceof Calibration) check(report.port(MATERIAL_INLET).supply(new ItemStack(ModItems.RAW_CORE.get())), "test sample");
        check(machine.command(user, START), "controller");
        close(user);
    }
    private Cabinet cabinet(ServerPlayer player, ServerLevel level, int size) {
        var p = HUB.west(size == 2 ? 0 : size == 1 ? 8 : 14);
        place(level, p, ModBlocks.CABINET_CONSOLE.get());
        var hub = (Cabinet) level.getBlockEntity(p);
        stand(player, p);
        ChamberRig.compact(hub);
        check(hub.bind(player), "owner");
        for (int i = 0; i < size; i++) check(hub.command(player, LARGER), "resize");
        build(player, level, hub);
        return hub;
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (view) {
            case STARTER -> {
                br.com.quantumindustries.engineering.TechnologyCatalog.validate();
                platform(level, BASE.north(7), 18, 15);
                place(level, LAB, ModBlocks.CALIBRATION_CHAMBER.get());
                bench = (Calibration) level.getBlockEntity(LAB);
                camera(player, LAB, 2.3, 143, 24, .5);
            }
            case BLUEPRINT -> stand(player, LAB);
            case PROJECTION -> {
                close(player);
                camera(player, LAB.north(), 4.1, 153, 28, .7);
            }
            case CALIBRATE -> {
                check(bench.projected(), "missing projection");
                build(player, level, bench);
                camera(player, LAB.north(), 4.7, 151, 16, 1.32);
            }
            case PULSES -> stand(player, LAB);
            case SMALL, MEDIUM, LARGE -> {
                close(player);
                int size = view == View.SMALL ? 0 : view == View.MEDIUM ? 1 : 2;
                rack = cabinet(player, level, size);
                camera(player, rack.getBlockPos().north(2 + size), 8.4 + 3.3 * size, 151, 13, 2.45 + size * .5);
            }
            case FE -> camera(player, rack.computerPos(), 7.75, 244, 12, 1.25);
            case CRYO -> camera(player, rack.computerPos(), 7.75, 113, 12, 1.25);
            case TOP -> camera(player, rack.computerPos(), 6.9, 140, 41, 2.05);
            case CONSOLE -> camera(player, rack.getBlockPos(), 2.45, 171, 7, .66);
            case SCALE -> {
                camera(player, HUB.west(6).north(2), 17.2, 184, 9, 3);
                for (int x = 0; x <= 10; x++) place(level, HUB.offset(x, 1, -10), ModBlocks.DATA_BUS.get());
                place(level, HUB.offset(0, 1, -9), ModBlocks.DATA_BUS.get());
                for (int j = -3; j <= 6; j++) place(level, HUB.offset(10, 1, -7 + j), ModBlocks.DATA_BUS.get());
                for (int i = 0; i < 4; i++) {
                    var cell = HUB.offset(9, 1, -1 - 2 * i);
                    place(level, cell.below(), ModBlocks.INVAR_FRAME.get());
                    place(level, cell, Station.PRECISION_LATHE.block());
                    cells.add((PlantBlockEntity) level.getBlockEntity(cell));
                }
            }
            case DISPATCH -> {
                var cpu = rack.computer();
                check(cpu.supply(new ItemStack(RequestPart.BRONZE_INGOT.item(), 32))
                        && cpu.supply(new ItemStack(ModItems.PLANT_GREASE.get(), 16)), "load");
                check(cpu.request(RequestPart.BRONZE_GEAR, 16), "order");
                camera(player, HUB.north(3), 14.4, 177, 9, 3.5);
            }
            case FOUR, RESULT -> stand(player, HUB);
            case TURN -> {
                close(player);
                camera(player, HUB.offset(9, 1, -4), 5.7, 119, 22, .6);
            }
            default -> {}
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        for (var battery : batteries) battery.receiveEnergy(512);
        for (var cell : cells) cell.receiveEnergy(64);
        if (age == 6 && screen(view) && view != View.MATERIALS)
            click(player, view == View.BLUEPRINT || view == View.PULSES ? LAB : HUB);
        shot = switch (view) {
            case STARTER -> age >= 43;
            case CALIBRATE -> bench.readings() >= 6;
            case PULSES -> age >= 29 && bench.readings() >= 8;
            case SMALL, MEDIUM, LARGE -> rack.ready() && rack.computer().workAllowed() && age >= 145;
            case DISPATCH -> rack.busy() == 4 && age >= 63;
            case FOUR -> rack.busy() == 4 && age >= 43;
            case TURN -> rack.computer().delivered() >= 16;
            case RESULT -> age >= 36 && rack.cycles() == 16 && bench.cycles() == 1;
            default -> age >= 31;
        };
        check(age < 410, "stalled " + (rack == null ? bench.condition() : rack.condition() + " " + rack.computer().state()
                + " " + rack.computer().devices() + " " + rack.computer().delivered()));
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (view) {
            case BLUEPRINT -> BiofuelPanelPreview.press(game, "facility.project");
            case MATERIALS -> BiofuelPanelPreview.press(game, "facility.bill");
            default -> BiofuelPanelPreview.press(game, "facility.work");
        }
        return true;
    }
}
