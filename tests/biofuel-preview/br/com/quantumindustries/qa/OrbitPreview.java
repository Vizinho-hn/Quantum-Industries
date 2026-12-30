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
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.StellarTransit;
import br.com.quantumindustries.facility.StellarProgress;
import net.neoforged.neoforge.client.event.ViewportEvent;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static br.com.quantumindustries.facility.OrbitalStructure.section;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class OrbitPreview extends FactoryScene<OrbitPreview.View> {
    enum View { ARRIVAL, INSIDE, TOWER, SHELL, WINGS, ROSTER, MAP, PARTS, BASIC, PARALLEL, COLD, DRIVE, DEAD, RED, ISOLATED, FLOW, RETURN, REPORT, BOOK, LAW, GAIN }
    static final BlockPos BASE = ORIGIN.east(352).above(16);
    private static final FactoryScene<?> RUN = switch (System.getProperty("quantumindustries.productionPreview", "")) {
        case "orbital" -> new OrbitalLinkPreview();
        case "suit" -> new SuitPreview();
        case "orbit" -> new OrbitPreview();
        case "observatory" -> new Observatory();
        case "megastructures" -> new MegastructurePreview();
        case "construction" -> new ConstructionPreview();
        case "blueprints" -> new BlueprintPreview();
        case "assembly-guide" -> new AssemblyGuidePreview();
        case "auto-orbit" -> new AssemblySitePreview(true);
        case "auto-fusion" -> new AssemblySitePreview(false);
        case "stellar" -> new Flight();
        case "stellar-return" -> new ReturnVisit();
        case "orbit-states" -> new States();
        default -> null;
    };
    private volatile boolean shot;

    OrbitPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN instanceof Flight flight) flight.frame(); else if (RUN instanceof AssemblySitePreview site) site.frame(); else if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    MatrioshkaBrain brain;
    private Blueprint.Survey ports;
    private int charged;
    private boolean built;

    @Override protected boolean screen(View v) {
        return switch (v) {
            case ARRIVAL, INSIDE, TOWER, SHELL, WINGS, DRIVE, DEAD, FLOW, RETURN -> false;
            default -> true;
        };
    }
    @Override protected boolean clip(View v) {
        return v == View.DRIVE || v == View.FLOW || v == View.INSIDE || v == View.RETURN && age < 105;
    }
    @Override protected String result() { return "End. Three orbital rings, four processors, partial loss, recovery and link circuits."; }
    static void pad(ServerLevel level) {
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            int d = Math.abs(x) + Math.abs(z), r = Math.max(Math.abs(x), Math.abs(z));
            if (d > 10) continue;
            var p = BASE.offset(x, -1, z);
            var block = d == 10 || r == 8 ? Blocks.PURPUR_PILLAR : d >= 9 || r >= 7 ? Blocks.POLISHED_BLACKSTONE_BRICKS
                    : r == 3 ? Blocks.POLISHED_BLACKSTONE : Blocks.END_STONE_BRICKS;
            if (d == 9 && Math.min(Math.abs(x), Math.abs(z)) == 2 || d == 5 && r == 5) block = Blocks.SEA_LANTERN;
            place(level, p, block);
            if (r <= 3 || d == 9) place(level, p.below(), Blocks.POLISHED_BLACKSTONE);
            if (d == 10 && r == 6) {
                place(level, p.above(), Blocks.POLISHED_BLACKSTONE);
                place(level, p.above(2), Blocks.END_ROD);
            }
        }
    }
    void build(ServerPlayer p, int first, int last) {
        stand(p, BASE);
        for (int y = first; y <= last; y++) check(brain.plan().build(p, y, false, 256) > 0, "layer " + y);
        close(p);
    }
    void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        pad(level);
        stand(p, BASE);
        place(level, BASE, ModBlocks.MATRIOSHKA_BRAIN.get());
        brain = (MatrioshkaBrain) level.getBlockEntity(BASE);
        check(brain.bind(p), "owner");
        build(p, 0, 5);
        camera(p, BASE, 10.3, 152, 19, 2.2);
    }
    private void assemble(ServerPlayer p, ServerLevel level) {
        build(p, 13, 18);
        stand(p, BASE);
        ports = brain.plan().scan(level, p.getUUID());
        check(ports.ready(), "not ready " + ports.problem());
        for (int i = 0; i < 4; i++) {
            check(ports.port(section(1, i), CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 6)), "N₂");
            check(ports.port(section(2, i), ORBITAL_RECEIVER).supply(new ItemStack(ModItems.CALIBRATED_PANEL.get(), 8)), "panels");
        }
    }
    void finish(ServerPlayer p, ServerLevel level) {
        assemble(p, level);
        check(brain.command(p, START), "commission");
        close(p);
        camera(p, BASE, 26, 148, 23, 11.6);
    }
    private enum Stage { INCOMPLETE, ASSEMBLED, DORMANT_DETAIL, RUNNING, PULSE, LIVE_DETAIL }

    private static final class States extends FactoryScene<Stage> {
        private final OrbitPreview setup = new OrbitPreview();
        private volatile boolean ready;

        States() { super(Stage.values()); }
        @Override protected int duration(Stage stage) { return ready ? 15 : 2000; }
        @Override protected String result() { return "Matrioshka: incomplete, assembled, computing, second pulse"; }

        @Override protected void enter(Stage stage, ServerPlayer player, ServerLevel level) {
            ready = false;
            switch (stage) {
                case INCOMPLETE -> setup.enter(View.ARRIVAL, player, level);
                case ASSEMBLED -> {
                    setup.assemble(player, level);
                    close(player);
                }
                case RUNNING -> {
                    stand(player, BASE);
                    check(setup.brain.command(player, START), "start");
                    check(setup.ports.port(MATERIAL_INLET).supply(
                            new ItemStack(ModItems.CHARACTERIZED_CHIP.get(), 2)), "supply chips");
                    close(player);
                }
                case DORMANT_DETAIL, PULSE, LIVE_DETAIL -> {}
            }
        }

        @Override protected void tick(Stage stage, ServerPlayer player, ServerLevel level) {
            check(age < 430, "timeout " + stage);
            if (!setup.built) {
                setup.age = age;
                setup.tick(View.ARRIVAL, player, level);
                if (!setup.built) return;
                setup.build(player, 6, 12);
                close(player);
                age = 0;
            }
            if (stage == Stage.DORMANT_DETAIL || stage == Stage.LIVE_DETAIL)
                camera(player, BASE, 10, 145, 1, 13.5);
            else camera(player, BASE, 26, 145, 10, 10);
            var brain = setup.brain;
            if (setup.ports != null && setup.charged < 48) {
                for (int i = 0; i < 4; i++) setup.ports.port(section(2, i), FE_INLET).receiveEnergy(256);
                setup.charged++;
            }
            ready = age >= 48 && switch (stage) {
                case INCOMPLETE -> !brain.complete();
                case ASSEMBLED, DORMANT_DETAIL -> brain.complete() && !brain.running() && brain.activeMask() == 0;
                case RUNNING, PULSE, LIVE_DETAIL -> brain.complete() && brain.running() && brain.activeMask() != 0;
            };
        }
    }

    @SubscribeEvent public static void telescope(ViewportEvent.ComputeFov event) {
        if (RUN instanceof Flight flight && event.usedConfiguredFov()) event.setFOV(flight.fov);
    }

    private enum ReturnShot { DISTANT, TRANSLATED }

    private static final class ReturnVisit extends FactoryScene<ReturnShot> {
        private volatile boolean verified;
        ReturnVisit() { super(ReturnShot.values()); }
        @Override protected int duration(ReturnShot shot) { return verified ? 60 : 2000; }
        @Override protected String result() { return "End sky restored outside controller tracking range"; }
        @Override protected void enter(ReturnShot shot, ServerPlayer player, ServerLevel level) {
            verified = false;
            if (level.dimension() != Level.END) new OrbitPreview().enter(View.ARRIVAL, player, level);
        }
        @Override protected void tick(ReturnShot shot, ServerPlayer player, ServerLevel level) {
            if (level.dimension() != Level.END) return;
            check(StellarProgress.read(level) == StellarProgress.FINISHED, "missing saved construction");
            int offset = shot == ReturnShot.DISTANT ? 375 : 615;
            player.connection.teleport(BASE.getX()+offset,BASE.getY()+36,BASE.getZ()+48,180,-27);
        }
        @Override protected boolean interact(ReturnShot shot, Minecraft game) {
            if (game.level == null || game.level.dimension()!=Level.END) return false;
            verified = StellarProgress.read(game.level)==StellarProgress.FINISHED
                    && game.level.getChunkSource().getChunkNow(BASE.getX()>>4, BASE.getZ()>>4)==null;
            return verified;
        }
    }

    private enum Watch { BEFORE, BUILDING, TRANSIT, CATCH_UP, BUILT, REPLAY, PAUSED, BACK, AHEAD, RESUMED, LIVE, FIRST, SECOND, THIRD, FOURTH, FIFTH, SIXTH, SEVENTH, WIDE, DRAG, SECTORS }

    private static final class Observatory extends FactoryScene<Watch> {
        private final OrbitPreview setup = new OrbitPreview();
        private volatile boolean ready;
        private int completeFrames;
        @Override protected boolean clip(Watch stage) {
            return stage == Watch.BUILDING || stage == Watch.BUILT || stage == Watch.FIRST
                    || stage == Watch.THIRD || stage == Watch.SEVENTH;
        }
        Observatory() {
            super(Watch.values());
            br.com.quantumindustries.client.gui.OrbitalPlaybackChecks.verify();
        }
        @Override protected int duration(Watch stage) { return ready ? 10 : 2000; }
        @Override protected int timeoutTicks() { return 1100; }
        @Override protected boolean screen(Watch stage) { return true; }
        @Override protected String result() { return "End observatory, live assembly, local playback and sector controls"; }
        @Override protected void enter(Watch stage, ServerPlayer player, ServerLevel level) {
            ready = false;
            if (stage == Watch.BEFORE) setup.enter(View.ARRIVAL, player, level);
            if (stage == Watch.BUILDING) {
                check(setup.brain.command(player, START), "commission");
                check(setup.ports.port(MATERIAL_INLET).supply(
                        new ItemStack(ModItems.CHARACTERIZED_CHIP.get(), 2)), "supply");
            }
        }
        @Override protected void tick(Watch stage, ServerPlayer player, ServerLevel level) {
            check(age < 720, "timeout " + stage);
            if (!setup.built) {
                setup.age = age;
                setup.tick(View.ARRIVAL, player, level);
                if (!setup.built) return;
                setup.build(player, 6, 12);
                setup.assemble(player, level);
                stand(player, BASE);
                age = 0;
            }
            if (stage == Watch.BEFORE && age == 24) click(player, BASE);
            for (int i = 0; i < 4; i++) setup.ports.port(section(2, i), FE_INLET).receiveEnergy(256);
            int t = StellarProgress.read(level);
            if (stage.ordinal() >= Watch.REPLAY.ordinal()) check(t == StellarProgress.FINISHED, "no server rewind");
            ready = switch (stage) {
                case BEFORE -> age > 40 && t == 0;
                case BUILDING -> t >= 195;
                case BUILT -> t == StellarProgress.FINISHED;
                case REPLAY -> age >= 120;
                case FIRST, SECOND, THIRD, FOURTH, FIFTH, SIXTH, SEVENTH -> age >= 50;
                default -> age >= 15;
            };
        }
        @Override protected boolean interact(Watch stage, Minecraft game) {
            if (!(game.screen instanceof FacilityScreen) || game.level == null) return false;
            int t = StellarProgress.read(game.level);
            if (stage == Watch.BUILT && (t != StellarProgress.FINISHED || ++completeFrames < 9)) return false;
            switch (stage) {
                case BEFORE -> press(game, "sky.tab");
                case TRANSIT, DRAG -> br.com.quantumindustries.client.gui.OrbitalPlaybackChecks.scrub(game, stage == Watch.DRAG);
                case CATCH_UP -> press(game, "sky.live");
                case REPLAY -> press(game, "sky.replay");
                case PAUSED -> press(game, "sky.pause");
                case BACK -> press(game, "sky.back");
                case AHEAD -> press(game, "sky.forward");
                case RESUMED -> press(game, "sky.resume");
                case LIVE -> press(game, "sky.live");
                case FIRST, SECOND, THIRD, FOURTH, FIFTH, SIXTH, SEVENTH, WIDE -> {
                    int index = Math.min(6, stage.ordinal() - Watch.FIRST.ordinal());
                    var screen = game.screen;
                    BiofuelPanelPreview.click(game, (screen.width - 416) / 2 + 204 + index * 26,
                            (screen.height - 282) / 2 + 158, false);
                }
                case SECTORS -> press(game, "orbits.tab");
                default -> {}
            }
            return true;
        }
    }

    private enum Shot { PLATFORM, FLIGHT }

    private static final class Flight extends FactoryScene<Shot> {
        private final OrbitPreview setup = new OrbitPreview();
        private volatile boolean settled;
        private int last = -1;
        private volatile float fov = 70;
        private final StellarCapture capture = new StellarCapture();
        private int transfers;

        Flight() { super(Shot.values()); }
        @Override protected int timeoutTicks() { return 1600; }
        @Override protected int duration(Shot shot) { return settled ? 10 : 1000; }
        @Override protected String result() { return "End gateway and stellar construction"; }

        void frame() {
            var game = Minecraft.getInstance();
            if (game.level == null || game.level.dimension() != Level.END ||
                    !(game.level.getBlockEntity(BASE) instanceof MatrioshkaBrain brain) || !brain.running()) return;
            int tick = (int)(3 * brain.motion(game.getDeltaTracker().getGameTimeDeltaPartialTick(false)));
            if (tick <= last || tick > 1350) return;
            last = tick;
            capture.grab(game, tick);
        }

        @Override protected void enter(Shot shot, ServerPlayer player, ServerLevel level) {
            settled = false;
            if (shot == Shot.PLATFORM) setup.enter(View.ARRIVAL, player, level);
            else {
                stand(player, BASE);
                level.getServer().tickRateManager().setTickRate(7f);
                check(setup.brain.command(player, START), "start");
                check(setup.ports.port(MATERIAL_INLET).supply(
                        new ItemStack(ModItems.CHARACTERIZED_CHIP.get(), 2)), "chips");
                close(player);
            }
        }

        @Override protected void tick(Shot shot, ServerPlayer player, ServerLevel level) {
            check(age < 620, "construction timed out");
            if (!setup.built) {
                setup.age = age;
                setup.tick(View.ARRIVAL, player, level);
                if (!setup.built) return;
                setup.build(player, 6, 12);
                setup.assemble(player, level);
                close(player);
                age = 0;
            }
            for (int i = 0; i < 4; i++) setup.ports.port(section(2, i), FE_INLET).receiveEnergy(256);
            int t = (int) setup.brain.motion(0);
            for (int id=0; id<StellarTransit.COUNT; id++) {
                int bit = 1 << id;
                check(((setup.brain.localBuilders() & bit)!=0) == (t < StellarTransit.crossing(id)), "local " + id);
                check(((setup.brain.orbitalBuilders() & bit)!=0) == (t >= StellarTransit.arrival(id)), "remote " + id);
                if (t==StellarTransit.arrival(id)) transfers |= bit;
            }
            // Fixed wide lens during dispatch. A separate observation shot isolates assembly.
            boolean telescope = t>=123 && t<403;
            fov = telescope ? 40 : 70;
            double x = t<123 ? 7.4 : 13.9;
            double z = t<123 ? 9.6 : 17.6;
            player.connection.teleport(BASE.getX()+x, BASE.getY()+22.4-player.getEyeHeight(),
                    BASE.getZ()+z, telescope ? 180 : 159, telescope ? -27 : -16);
            if (t>=425) {
                check(transfers==StellarTransit.ALL, "all seven builders must transfer");
                check(StellarProgress.read(level)==StellarProgress.FINISHED, "incomplete sky record");
            }
            settled = shot == Shot.PLATFORM ? age >= 50 && setup.brain.complete()
                    : t >= 460 && setup.brain.activeMask() != 0 && capture.finished();
        }
    }

    private void isolate(ServerLevel level, boolean off) {
        level.setBlockAndUpdate(brain.node(0, 1).below(), (off ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
    }

    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case ARRIVAL -> p.teleport(new net.minecraft.world.level.portal.TeleportTransition(
                    level.getServer().getLevel(Level.END), BASE.getCenter().add(0, 6, 4), Vec3.ZERO, 180, 25,
                    net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
            case TOWER -> {
                build(p, 6, 12);
                camera(p, BASE, 18, 155, 18, 6.8);
            }
            case SHELL -> finish(p, level);
            case WINGS -> camera(p, BASE.south(15), 10.3, 204, 9, 17.4);
            case ROSTER, RED, REPORT -> stand(p, BASE);
            case BASIC -> {
                if (brain.projected()) check(brain.command(p, PROJECT), "hide overlay");
                check(ports.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CHARACTERIZED_CHIP.get(), 2)), "chips");
            }
            case COLD -> check(brain.plan().build(p, 12, true, 4) == 4, "fins");
            case DRIVE -> close(p);
            case DEAD -> {
                isolate(level, true);
                camera(p, BASE.east(4), 3.4, 101, 14, 4.40);
            }
            case FLOW -> {
                isolate(level, false);
                close(p);
            }
            case BOOK -> {
                stand(p, BASE);
                QuantumGuidebookMenu.open(p, "matrioshka_brain");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (!built && level.dimension() == Level.END && age >= 3) {
            check(age < 680, "End generation");
            boolean ready = true;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                var pos = BASE.offset(x * 16, 0, z * 16);
                level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
                ready &= level.isPositionEntityTicking(pos);
            }
            if (!ready || age < 35) return;
            setup(p, level);
            built = true;
        }
        if (!built) return;
        if (ports != null && charged < 48) {
            for (int i = 0; i < 4; i++) ports.port(section(2, i), FE_INLET).receiveEnergy(256);
            charged++;
        }
        if (age == 8 && (v == View.ROSTER || v == View.RED || v == View.REPORT)) click(p, BASE);
        if (v == View.INSIDE) camera(p, BASE, 9.8, 147 + age * .33f, 22, 2.6);
        if (v == View.DRIVE) camera(p, BASE, 26.5, 130 + age * .33f, 16, 11.8);
        if (v == View.FLOW) camera(p, BASE, 12.5, 197 - age * .36f, 3, 11.6);
        if (v == View.RETURN) camera(p, BASE, 24.9, 221 - Math.min(age, 130) * .24f, 31, 12.9);
        shot = switch (v) {
            case ARRIVAL -> age > 75;
            case INSIDE -> age > 52;
            case BASIC -> age > 40 && brain.efficiency() == 64;
            case PARALLEL -> age > 31 && brain.efficiency() == 91;
            case COLD -> age > 32 && brain.efficiency() == 100;
            case DRIVE -> age > 110;
            case DEAD -> age > 37 && brain.activeMask() == 13;
            case RED -> age > 35 && brain.efficiency() == 88 && brain.reroutes() >= 1;
            case FLOW -> age > 83 && brain.activeMask() == 15;
            case RETURN -> age > 84 && brain.cycles() == 2;
            case REPORT -> age > 45 && brain.boards() == 8 && ports.port(MATERIAL_OUTLET).product().getCount() == 8;
            default -> age > 33;
        };
        check(age < 450, "stalled " + brain.condition() + " " + brain.progress() + " " + brain.efficiency());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (v == View.BOOK) return game.screen instanceof br.com.quantumindustries.client.QuantumGuidebookScreen;
        if (v == View.LAW) return LabScene.tap(game, 438, 87);
        if (v == View.GAIN) {
            LabScene.tap(game, 360, 221);
            LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (!screen(v)) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case ROSTER, ISOLATED -> press(game, "orbits.tab");
            case MAP -> press(game, "orbits.jump2");
            case PARTS -> press(game, "facility.bill");
            case BASIC -> press(game, "facility.work");
            case PARALLEL -> { press(game, "curve.raise"); press(game, "curve.raise"); }
            case COLD -> press(game, "curve.cooling");
            default -> {}
        }
        return true;
    }
}
