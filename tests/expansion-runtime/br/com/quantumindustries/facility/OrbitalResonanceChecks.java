package br.com.quantumindustries.facility;

import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;

import static br.com.quantumindustries.facility.HatchBlock.Type.FE_INLET;
import static br.com.quantumindustries.facility.OrbitalStructure.section;

/** Package-level access for the orbital resonance runtime scene without adding test hooks to production code. */
public final class OrbitalResonanceChecks {
    private OrbitalResonanceChecks() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static OrbitalPowerSnapshot power(MatrioshkaBrain brain) { return brain.power(); }

    public static boolean drawFlux(MatrioshkaBrain brain, long amount) { return brain.drawFlux(amount); }

    public static boolean pulse(MatrioshkaBrain brain) { return brain.pulse(); }

    public static int remoteCapacity(MatrioshkaBrain brain) { return brain.remoteCapacity(); }

    public static boolean dispatchRemote(MatrioshkaBrain brain, BooleanSupplier submit) {
        return brain.dispatchRemote(submit);
    }

    public static void fillAccumulators(Blueprint.Survey survey) {
        for (int i = 0; i < 4; i++) {
            var battery = survey.port(section(2, i), FE_INLET);
            battery.collect(battery.capacity() - battery.energy());
        }
    }

    public static void reloadTag(ServerLevel level, MatrioshkaBrain brain, java.util.function.Consumer<CompoundTag> edit) {
        var tag = brain.saveCustomOnly(level.registryAccess());
        edit.accept(tag);
        brain.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        brain.refresh(level);
    }

    public static void setFlux(ServerLevel level, MatrioshkaBrain brain, long value) {
        reloadTag(level, brain, tag -> tag.putLong("flux", value));
    }

    public static void setLastReroute(ServerLevel level, MatrioshkaBrain brain, long value) {
        reloadTag(level, brain, tag -> tag.putLong("last_reroute", value));
    }

    public static long lastReroute(ServerLevel level, MatrioshkaBrain brain) {
        return brain.saveCustomOnly(level.registryAccess()).getLongOr("last_reroute", -1L);
    }

    public static void verifyLanesAndLegacy(ServerLevel end, MatrioshkaBrain brain, Blueprint.Survey survey,
                                            ServerPlayer user) {
        fillAccumulators(survey);
        brain.refresh(end);
        check(brain.resonant() && brain.cold(), "must be resonant and cold before lane check");
        check(brain.remoteCapacity() == 16, "expected 16 cold lanes, got " + brain.remoteCapacity());

        long cost0 = brain.cost(), used0 = brain.used();
        check(!brain.dispatchRemote(() -> false), "rejected submit must fail");
        check(brain.cost() == cost0 && brain.used() == used0, "rejected submit must not charge");

        for (int i = 0; i < 16; i++)
            check(brain.dispatchRemote(() -> true), "cold lane " + i + " should succeed");
        check(!brain.dispatchRemote(() -> true), "17th cold lane in window must fail");
        check(brain.cost() - cost0 == 16L * OrbitalGrid.POWER, "16 lanes FE cost");
        check(brain.used() - used0 == 16L * 2L, "16 lanes N2 cost in resonance");

        // Legacy remote_mask migration with cold(): bits 0 and 2 => count 1 each => 3+4+3+4 = 14 remaining.
        long now = end.getGameTime();
        reloadTag(end, brain, tag -> {
            tag.remove("remote_lanes");
            tag.putInt("remote_mask", 0b0101);
            tag.putLong("remote_until", now + MatrioshkaBrain.STEP);
        });
        fillAccumulators(survey);
        int coldLeft = 0;
        while (coldLeft < 32 && brain.dispatchRemote(() -> true)) coldLeft++;
        check(coldLeft == 14, "legacy remote_mask with cold should leave 14 lanes, got " + coldLeft);

        // Disable active cooling => non-cold: remoteCapacity == 4, nitrogen == 6, legacy mask leaves 2 lanes.
        check(brain.configure(user, 3), "disable active cooling");
        brain.refresh(end);
        check(!brain.cold() && !brain.resonant(), "cooling off breaks resonance");
        check(brain.nitrogen() == 6, "non-cold nitrogen must be 6");
        check(brain.remoteCapacity() == 4, "non-cold remoteCapacity must be 4, got " + brain.remoteCapacity());
        reloadTag(end, brain, tag -> {
            tag.remove("remote_lanes");
            tag.putInt("remote_mask", 0b0101);
            tag.putLong("remote_until", now + MatrioshkaBrain.STEP);
        });
        int warmLeft = 0;
        while (warmLeft < 16 && brain.dispatchRemote(() -> true)) warmLeft++;
        check(warmLeft == 2, "legacy remote_mask without cold should leave 2 lanes, got " + warmLeft);

        // Restore cooling and verify pulse() charges one node (120 FE, 2 mB) without double harvest.
        check(brain.configure(user, 3), "enable active cooling");
        brain.refresh(end);
        check(brain.resonant(), "back in resonance");
        fillAccumulators(survey);
        long pCost = brain.cost(), pUsed = brain.used(), pCap = brain.captured(), pFlux = brain.power().flux();
        check(brain.pulse(), "pulse should succeed");
        check(brain.cost() - pCost == OrbitalGrid.POWER && brain.used() - pUsed == 2L, "pulse single node debit");
        check(brain.captured() == pCap && brain.power().flux() == pFlux, "pulse must not harvest");
    }

    public static void verifyClockRollback(ServerLevel end, MatrioshkaBrain brain) {
        long now = end.getGameTime();
        setLastReroute(end, brain, now + 500);
        check(!brain.resonant(), "future last_reroute must block resonance");
        brain.sample();
        long clamped = lastReroute(end, brain);
        check(clamped == now, "clock rollback must clamp last_reroute to now, got " + clamped);
    }
}
