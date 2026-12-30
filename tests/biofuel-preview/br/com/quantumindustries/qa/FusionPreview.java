package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import br.com.quantumindustries.client.gui.ReactorScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.lwjgl.glfw.GLFW;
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
import br.com.quantumindustries.facility.FusionPlant;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FusionPreview extends FactoryScene<FusionPreview.View> {
    enum View { SCALES, CROWN, SMALL, SMALL_PANEL, MEDIUM_PANEL, TORUS, PLAN, BILL, CONSOLE, PEAK, COLD, INPUTS, RAMP, IGNITE, DISCHARGE, JETS, GLASS, RUN, OVERHEAD, FIELD, PROFILE, HOLD, RETURN, OUTPUT, TOTAL, BOOK, LAB, GAIN }
    private static final FusionPreview RUN = "fusion".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new FusionPreview() : null;
    private volatile boolean shot;

    private FusionPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 8 : 2000; }

    private static final BlockPos FOCUS = ORIGIN.north(38), BASE = FOCUS.south(9);
    private static final BlockPos SMALL_BASE = FOCUS.west(18).south(5), MEDIUM_BASE = FOCUS.east(19).south(7);
    private FusionPlant reactor;
    private ServiceHatch d, he, ash, shells, input;
    /** One battery behind a high voltage cable on each outlet. */
    private java.util.List<BlockPos> batteries;
    private long exported;

    @Override protected boolean screen(View v) {
        return switch (v) {
            case SCALES, CROWN, SMALL, TORUS, IGNITE, DISCHARGE, JETS, GLASS, RETURN -> false;
            default -> true;
        };
    }
    @Override protected boolean clip(View v) {
        return switch (v) {
            case TORUS, IGNITE, DISCHARGE, JETS, GLASS, RAMP, RUN -> true;
            default -> false;
        };
    }
    @Override protected String result() {
        return "Tokamak, two pairs of D + He-3, " + reactor.starts() + " startup, " + exported + " FE stored in batteries";
    }
    private void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        var hall = new FactoryHall(level, FOCUS);
        hall.build(31, 19);
        for (int n = 0; n < 3; n++) {
            int x = n == 0 ? -18 : n == 1 ? 19 : 0;
            hall.sector(x, 0, 5 + 2 * n);
            var site = FOCUS.offset(x, 0, 5 + 2 * n);
            reactor = LabScene.plant(p, site, ModBlocks.FUSION_PLANT.get(), FusionPlant.class, n, true);
        }
        var ports = reactor.plan().scan(level, p.getUUID());
        input = ports.port(FE_INLET);
        d = ports.port(1, MATERIAL_INLET);
        he = ports.port(2, MATERIAL_INLET);
        ash = ports.port(1, MATERIAL_OUTLET);
        shells = ports.port(2, MATERIAL_OUTLET);
        batteries = new java.util.ArrayList<>();
        for (var outlet : ports.all(FE_OUTLET)) {
            var cable = outlet.getBlockPos().relative(outlet.face());
            var cell = cable.relative(outlet.face());
            check(batteries.stream().noneMatch(cell::equals), "two outlets share " + cell);
            // The drawers look away from the cable.
            level.setBlockAndUpdate(cell, ModBlocks.GRID_BATTERY.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                            outlet.face().getAxis().isHorizontal() ? outlet.face() : net.minecraft.core.Direction.NORTH));
            level.setBlockAndUpdate(cable, ModBlocks.HIGH_VOLTAGE_CABLE.get().defaultBlockState());
            level.setBlock(cable, CopperCableBlock.computeState(level, cable, level.getBlockState(cable)), 3);
            batteries.add(cell);
        }
        check(batteries.size() == 8, "outlets " + batteries.size());
        check(ports.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 16)), "N2");
        close(p);
        camera(p, FOCUS, 31, 185, 20, 2.6);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case SCALES -> setup(p, level);
            case CROWN -> camera(p, FOCUS, 19.5, 144, 35, 4.0);
            case SMALL -> camera(p, FOCUS.west(18), 11.3, 159, 15, 2.45);
            case SMALL_PANEL -> stand(p, SMALL_BASE);
            case MEDIUM_PANEL -> {
                close(p);
                stand(p, MEDIUM_BASE);
            }
            case TORUS -> close(p);
            case PLAN, RUN, OUTPUT -> stand(p, BASE);
            case RAMP -> {
                check(reactor.power() == 3840 * ServiceHatch.REACTOR_SCALE, "peak reached");
                check(d.supply(new ItemStack(ModItems.DEUTERIUM_CYLINDER.get(), 2)), "D");
                check(he.supply(new ItemStack(ModItems.HELIUM3_CYLINDER.get(), 2)), "He");
            }
            case IGNITE -> close(p);
            case RETURN -> {
                close(p);
                camera(p, FOCUS, 13, 328, 9, 3.35);
            }
            case BOOK -> {
                check(ash.product().is(ModItems.HELIUM4_CYLINDER.get()) && ash.product().getCount() == 2
                        && shells.product().getCount() == 2, "recovered");
                check(exported == 3_840_000L * ServiceHatch.REACTOR_SCALE && reactor.starts() == 1 && reactor.cost() == 20480, "continuous field");
                QuantumGuidebookMenu.open(p, "fusion_plant");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        input.receiveEnergy(512);
        exported = 0;
        for (var cell : batteries) if (level.getBlockEntity(cell) instanceof GridBatteryBlockEntity battery) exported += battery.energy();
        if (age == 8) {
            switch (v) {
                case SMALL_PANEL -> click(p, SMALL_BASE);
                case MEDIUM_PANEL -> click(p, MEDIUM_BASE);
                case PLAN, RUN, OUTPUT -> click(p, BASE);
                default -> {}
            }
        }
        if (v == View.TORUS) camera(p, FOCUS, 17, 137 + age * .72f, 24, 3.8);
        if (v == View.IGNITE) camera(p, FOCUS, 14.9, 159 + age * .26f, 12, 4.33);
        if (v == View.DISCHARGE) camera(p, FOCUS, 18.3, 166 + age * .19f, 21, 4.2);
        if (v == View.JETS) camera(p, FOCUS, 10.7, 178 - age * .43f, 4, 4.5);
        if (v == View.GLASS) camera(p, FOCUS, 5.7, 190 + age * .72f, 0, 4.5);
        shot = switch (v) {
            case SCALES, CROWN, SMALL -> age > 51;
            case TORUS, JETS, GLASS -> age > 64;
            case PLAN -> age > 42;
            case PEAK -> reactor.curve().percent() == 92 && age > 23;
            case COLD -> reactor.curve().percent() == 100 && age > 24;
            case RAMP -> age > 40 && reactor.warmup() > 0;
            case IGNITE -> reactor.warmup() >= 27;
            case DISCHARGE -> reactor.lastOutput() == 3840 * ServiceHatch.REACTOR_SCALE && age > 73;
            case RUN -> age > 62;
            case HOLD -> reactor.cycles() == 1 && age > 28;
            case RETURN -> reactor.cycles() == 1 && reactor.pulse() > 55;
            case TOTAL -> reactor.cycles() == 2 && !reactor.charged() && age > 20;
            case OUTPUT -> exported == 3_840_000L * ServiceHatch.REACTOR_SCALE && age > 32;
            default -> age > 30;
        };
        check(age < 670, "wait " + reactor.condition() + " " + reactor.pulse() + " " + reactor.cycles() + " " + exported);
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (v == View.BOOK) return game.screen instanceof br.com.quantumindustries.client.QuantumGuidebookScreen;
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.GAIN) {
            for (int i = 0; i < 6; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (!screen(v)) return game.screen == null;
        if (!(game.screen instanceof ReactorScreen)) return false;
        switch (v) {
            case PLAN -> press(game, "facility.drawing");
            case BILL -> press(game, "facility.bill");
            case CONSOLE -> press(game, "facility.work");
            case PEAK -> { for (int i = 0; i < 6; i++) press(game, "curve.raise"); }
            case COLD -> press(game, "curve.cooling");
            case SMALL_PANEL, MEDIUM_PANEL, INPUTS, RUN, OUTPUT -> press(game, "fusion.tab");
            case OVERHEAD -> {
                var ui = game.screen;
                double x = ui.width / 2d, y = ui.height / 2d - 23;
                var left = new MouseButtonInfo(0, 0);
                var down = new MouseButtonEvent(x, y, left);
                var drag = new MouseButtonEvent(x + 30, y - 34, left);
                check(ui.mouseClicked(down, false), "focus cutaway");
                check(ui.mouseDragged(drag, 30, -34), "rotate and tilt");
                ui.mouseReleased(drag);
                check(ui.mouseScrolled(x, y, 0, 7), "overhead view");
            }
            case FIELD -> {
                var ui = game.screen;
                BiofuelPanelPreview.click(game, ui.width / 2d, ui.height / 2d - 23, false);
            }
            case PROFILE -> {
                var ui = game.screen;
                check(ui.keyPressed(new KeyEvent(GLFW.GLFW_KEY_SPACE, 0, 0)), "restore structure");
                check(ui.keyPressed(new KeyEvent(GLFW.GLFW_KEY_HOME, 0, 0)), "reset");
                check(ui.mouseScrolled(ui.width / 2d, ui.height / 2d - 23, 0, -4), "profile");
                check(ui.keyPressed(new KeyEvent(GLFW.GLFW_KEY_LEFT, 0, 0)), "rotate");
            }
            case TOTAL -> {
                var plant = (FusionPlant) ((ReactorScreen) game.screen).getMenu().machine();
                if (plant.charged() || plant.cycles() != 2 || plant.waste() != 2 || plant.empties() != 2) return false;
                check(plant.generated() == 3_840_000L * ServiceHatch.REACTOR_SCALE, "client energy");
                check(plant.starts() == 1 && plant.cost() == 20480, "client startup");
            }
            case HOLD -> check(game.screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_HOME, 0, 0)), "reset on next cycle");
            default -> {}
        }
        return true;
    }
}
