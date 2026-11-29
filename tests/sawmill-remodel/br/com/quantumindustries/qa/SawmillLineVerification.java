package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity.ProcessingState;
import br.com.quantumindustries.research.WorldResearchData;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class SawmillLineVerification {
    private record Batch(SawmillLine line, Item input, Item output, int logs) {}
    private static final List<Batch> BATCHES = new ArrayList<>();
    private static final Path REPORT = Path.of("line-report.txt");
    private static ServerLevel level;
    private static int ticks, pausedAt, pausedProgress, blockedAt, checks;
    private static boolean active, reversed;
    private static final int BLOCKED_LOGS = 11;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.verifySawmillLine")) return;
        level = event.getServer().overworld();
        try {
            level.setChunkForced(0, 0, true);
            var player = new FakePlayer(level, new GameProfile(UUID.fromString("da39d058-9022-432f-8643-96fcc60adbea"), "SawLineQA"));
            WorldResearchData.get(level).unlockAll(player);
            Item[] wood = {Items.OAK_LOG, Items.STRIPPED_BIRCH_WOOD, Items.SPRUCE_LOG, Items.CRIMSON_STEM};
            Item[] boards = {Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS, Items.CRIMSON_PLANKS};
            int i = 0;
            for (var front : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
                var center = new BlockPos(8, 100 + i * 12, 8);
                var side = i % 2 == 0 ? front.getClockWise() : front.getCounterClockWise();
                var line = new SawmillLine(level, center, front, side, i < 2 ? 1 : -1);
                player.setPos(center.getX() + .5, center.getY(), center.getZ() + .5);
                line.build(player);
                int logs = i == 0 ? BLOCKED_LOGS : 1;
                line.chest(front).setItem(0, new ItemStack(wood[i], logs));
                if (i == 0)
                    for (int slot = 0; slot < line.chest(front.getOpposite()).getContainerSize(); slot++)
                        line.chest(front.getOpposite()).setItem(slot, new ItemStack(Items.STONE, 64));
                BATCHES.add(new Batch(line, wood[i], boards[i], logs));
                check(line.saw().connectsMechanical(side) && line.saw().connectsMechanical(side.getOpposite())
                        && !line.saw().connectsMechanical(front), front + " coaxial lateral ports");
                i++;
            }
            event.getServer().tickRateManager().setTickRate(80f);
            active = true;
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public static void afterTick(ServerTickEvent.Post event) throws Exception {
        if (!active) return;
        try {
            ticks++;
            var main = BATCHES.getFirst().line();
            if (pausedAt == 0 && main.saw().progress() >= 30) {
                pausedAt = ticks;
                pausedProgress = main.saw().progress();
                main.water(0);
            } else if (ticks == pausedAt + 25 && pausedAt != 0) {
                check(main.saw().progress() == pausedProgress && main.saw().output().isEmpty(),
                        "loss of hydraulic torque preserves the partial cut");
                main.water(main.flow());
            }
            if (main.saw().processingState() == ProcessingState.OUTPUT_FULL) {
                if (blockedAt == 0) {
                    blockedAt = ticks;
                    check(main.saw().input().getCount() == 1
                                    && main.belt(main.front().getOpposite()).packet().is(Items.OAK_PLANKS),
                            "full chest filled conveyor and backed up output with one log pending");
                    check(main.saw().isSpinning(), "blade still follows powered QKS while output is blocked");
                } else if (ticks - blockedAt == 24) {
                    check(main.saw().progress() == 0, "blocked output admits no new progress");
                    main.chest(main.front().getOpposite()).clearContent();
                }
            }
            for (var batch : BATCHES) verifyResources(batch);
            if (blockedAt > 0 && BATCHES.stream().allMatch(SawmillLineVerification::delivered)) {
                if (!reversed) {
                    for (var batch : BATCHES) batch.line().water(0);
                    // Invert only the isolated saw, keeping finished planks in the output chest.
                    var line = BATCHES.get(1).line();
                    for (var side : List.of(line.front(), line.front().getOpposite())) {
                        level.setBlockAndUpdate(line.center().relative(side), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    line.water(-line.flow());
                    reversed = true;
                } else if (BATCHES.get(1).line().saw().angularVelocity() < -0.01) {
                    check(pausedAt > 0 && pausedProgress >= 30, "partial cut was interrupted and resumed");
                    check(BATCHES.get(1).line().saw().output().isEmpty(), "reversed empty saw rotates without producing");
                    finish(null);
                }
            }
            if (ticks % 200 == 0) Files.writeString(Path.of("line-progress.txt"),
                    "tick=" + ticks + " saw=" + main.saw().input() + "/" + main.saw().output()
                            + " progress=" + main.saw().progress() + " omega=" + main.saw().angularVelocity()
                            + " intake=" + main.belt(main.front()).packet() + " exhausted=" + blockedAt + "\n");
            check(ticks < 7000, "line timed out");
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static void verifyResources(Batch batch) {
        var line = batch.line();
        int logs = count(line.chest(line.front()), batch.input()) + line.saw().input().getCount();
        int planks = count(line.chest(line.front().getOpposite()), batch.output()) + line.saw().output().getCount();
        if (!reversed) {
            var incoming = line.belt(line.front()).packet();
            var outgoing = line.belt(line.front().getOpposite()).packet();
            check(incoming.isEmpty() || incoming.is(batch.input()), "incoming belt carries the source species");
            check(outgoing.isEmpty() || outgoing.is(batch.output()), "outgoing belt carries the sawn species");
            logs += incoming.getCount();
            planks += outgoing.getCount();
        }
        check(6 * logs + planks == 6 * batch.logs(), line.front() + " conserves logs and planks");
        check(level.getEntitiesOfClass(ItemEntity.class, new AABB(line.center()).inflate(4)).isEmpty(),
                "process and transfer do not spawn collectible visual cargo");
    }

    private static boolean delivered(Batch batch) {
        return count(batch.line().chest(batch.line().front().getOpposite()), batch.output()) == batch.logs() * 6;
    }

    private static int count(ChestBlockEntity chest, Item item) {
        int n = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            var stack = chest.getItem(slot);
            if (stack.is(item)) n += stack.getCount();
        }
        return n;
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError("tick=" + ticks + " " + description);
        checks++;
    }

    private static void finish(Throwable error) throws Exception {
        active = false;
        if (error != null) error.printStackTrace();
        Files.writeString(REPORT, error == null
                ? "PASS: four orientations, both lateral shafts, four species, stopped/reversed QKS, full chest and conservation ("
                        + checks + " assertions in " + ticks + " ticks)\n"
                : "FAIL: " + error + "\n");
        level.getServer().halt(false);
    }
}
