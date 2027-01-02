package br.com.quantumindustries.qa;

import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Only included by tests/expansion.init.gradle. Two server processes share a single disposable world. */
@EventBusSubscriber(modid = "quantumindustries")
public abstract class RestartScene {
    protected static final BlockPos ORIGIN = new BlockPos(8, 148, 8);
    protected final boolean resumed = Boolean.getBoolean("quantumindustries.resume");
    protected final ServerLevel level;
    protected int ticks;
    private int checks;
    private static RestartScene scene;

    protected RestartScene(ServerLevel level) { this.level = level; }
    /** Set in start() by scenes whose computer needs a cold chamber. The clock and begin() wait for it. */
    protected Chamber chamber;
    private boolean begun;
    private int cooling;
    protected abstract void start() throws Exception;
    protected void begin() throws Exception {}
    protected int timeout() { return 2400; }
    protected abstract boolean tick() throws Exception;
    protected void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError("tick " + ticks + " " + message);
    }
    protected FakePlayer player(String name) {
        var id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var user = new FakePlayer(level, new GameProfile(id, name));
        user.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        user.setPos(ORIGIN.getCenter().add(0, 0, 2.5));
        return user;
    }
    protected void place(BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        level.setBlockAndUpdate(pos, state);
    }

    @SubscribeEvent public static void boot(ServerStartedEvent event) throws Exception {
        var level = event.getServer().overworld();
        scene = switch (System.getProperty("quantumindustries.expansion", "")) {
            case "central" -> new CentralRestart(level);
            case "ecosystem" -> new EcosystemRestart(level);
            case "yard" -> new YardRestart(level);
            case "reactor" -> new ReactorRestart(level);
            case "crystal" -> new CrystalRestart(level);
            case "geothermal" -> new GeothermalRestart(level);
            case "sorption" -> new SorptionRestart(level);
            case "ring" -> new RingRestart(level);
            case "trap" -> new TrapRestart(level);
            case "fission" -> new FissionRestart(level);
            case "panels" -> new PanelRestart(level);
            case "orbit" -> new OrbitRestart(level);
            case "phase" -> new PhaseRestart(level);
            case "mind" -> new MindRestart(level);
            case "overdrive" -> new OverdriveRestart(level);
            case "precision" -> new PrecisionRestart(level);
            case "swarm" -> new SwarmRestart(level);
            case "isotope" -> new IsotopeRestart(level);
            case "fusion" -> new FusionRestart(level);
            case "lift" -> new LiftRestart(level);
            case "workshop" -> new WorkshopRestart(level);
            case "matter" -> new MatterRestart(level);
            case "stellar" -> new StellarRestart(level);
            case "orders" -> new OrdersRestart(level);
            case "origin" -> new OriginRestart(level);
            case "relay" -> new RelayRestart(level);
            case "facility" -> new FacilityRestart(level);
            case "cryoroom" -> new CryoRoomRestart(level);
            case "construction" -> new ConstructionRestart(level);
            case "quantum" -> new QuantumRestart(level);
            case "terminal" -> new TerminalRestart(level);
            case "autarchy" -> new AutarchyRestart(level);
            default -> null;
        };
        if (scene == null) return;
        try {
            level.setChunkForced(0, 0, true);
            scene.start();
        } catch (Throwable failure) { scene.finish(failure); }
    }
    @SubscribeEvent public static void post(ServerTickEvent.Post event) throws Exception {
        if (scene == null) return;
        try {
            if (scene.chamber != null) {
                boolean ready = scene.chamber.ready();
                if (!scene.begun) {
                    if (++scene.cooling > 600) throw new AssertionError("chamber " + scene.chamber.hub().statusDetail());
                    if (!ready) return;
                    scene.begun = true;
                    scene.begin();
                    return;
                }
            }
            if (++scene.ticks > scene.timeout()) throw new AssertionError("No completion after " + scene.timeout() + " ticks");
            if (scene.tick()) scene.finish(null);
        } catch (Throwable failure) { scene.finish(failure); }
    }
    private void finish(Throwable error) throws Exception {
        scene = null;
        String label = getClass().getSimpleName() + (resumed ? " after restart" : " before restart");
        String result = (error == null ? "PASS " + label + ", " + checks + " checks in " + ticks + " ticks"
                : "FAIL " + label + " " + error) + "\n";
        Files.writeString(Path.of("../result-" + resumed + ".txt"), result);
        if (error != null) error.printStackTrace();
        level.getServer().halt(false);
    }
}
