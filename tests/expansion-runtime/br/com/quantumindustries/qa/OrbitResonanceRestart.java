package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.OrbitalGrid;
import br.com.quantumindustries.facility.OrbitalPowerSnapshot;
import br.com.quantumindustries.facility.OrbitalResonanceChecks;
import br.com.quantumindustries.facility.StellarProgress;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import static br.com.quantumindustries.facility.HatchBlock.Type.MATERIAL_INLET;
import static br.com.quantumindustries.facility.HatchBlock.Type.MATERIAL_OUTLET;

/** Self-contained scene for Matrioshka resonance 4/4, flux capping, 16 cold lanes and legacy remote_mask migration. */
@EventBusSubscriber(modid = "quantumindustries")
public final class OrbitResonanceRestart extends OrbitRig {
    private static OrbitResonanceRestart active;
    private int phase, since, added, batchStart = -1;
    private long costBefore, usedBefore, fluxBefore, capturedBefore, rollbackStart;

    OrbitResonanceRestart(ServerLevel level) { super(level); }

    @SubscribeEvent public static void onStart(ServerStartedEvent event) throws Exception {
        if (!"orbit_resonance".equals(System.getProperty("quantumindustries.expansion", ""))) return;
        var level = event.getServer().overworld();
        active = new OrbitResonanceRestart(level);
        try {
            level.setChunkForced(0, 0, true);
            active.start();
        } catch (Throwable failure) { active.complete(failure); }
    }

    @SubscribeEvent public static void onTick(ServerTickEvent.Post event) throws Exception {
        if (active == null) return;
        try {
            if (++active.ticks > active.timeout())
                throw new AssertionError("No completion after " + active.timeout() + " ticks (phase " + active.phase + ")");
            if (active.tick()) active.complete(null);
        } catch (Throwable failure) { active.complete(failure); }
    }

    private void complete(Throwable error) throws Exception {
        active = null;
        String label = getClass().getSimpleName() + (resumed ? " after restart" : " before restart");
        String result = (error == null ? "PASS " + label + " in " + ticks + " ticks"
                : "FAIL " + label + " " + error) + "\n";
        Files.writeString(Path.of("../result-" + resumed + ".txt"), result);
        if (error != null) error.printStackTrace();
        level.getServer().halt(false);
    }

    private static String key(net.minecraft.network.chat.Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    @Override protected int timeout() { return 1800; }

    @Override protected void start() { bootEnd("Resonance"); }

    @Override protected boolean tick() throws Exception {
        if (phase == 0) {
            if (!sectorsLoaded() || ticks < 12) return false;
            if (resumed) {
                survey = brain.plan().scan(end, user.getUUID());
                if (!brain.authorized()) return false;
                long savedFlux = Long.parseLong(Files.readString(Path.of("../resonance-flux.txt")).trim());
                check(brain.commissioned() && brain.reroutes() >= 1, "commission and reroute history");
                check(brain.boards() == 16, "boards preserved across restart: " + brain.boards());
                check(OrbitalResonanceChecks.power(brain).flux() == savedFlux,
                        "flux preserved across restart: " + OrbitalResonanceChecks.power(brain).flux() + " != " + savedFlux);
                check(!brain.resonant(), "cooldown must persist across restart");
                OrbitalResonanceChecks.verifyClockRollback(end, brain);
                rollbackStart = end.getGameTime();
                phase = 20;
                return false;
            }
            form(player("Station"));
            check(brain.configure(user, 2), "request 4 nodes");
            check(brain.configure(user, 3), "enable active cooling");
            fins(brain);
            check(brain.command(user, Facility.Action.START), "start brain");
            phase = 1;
        } else if (phase == 1) {
            added += charge(512);
            if (added < 32768) return false;
            check(brain.resonant(), "4/4 cooled brain must be resonant");
            check(brain.nitrogen() == 2, "resonant nitrogen must be 2 mB");
            check(StellarProgress.resonant(end), "StellarProgress must publish resonance");
            check("gui.quantumindustries.facility.orbit.resonant".equals(key(brain.line(4))),
                    "line(4) must show resonance: " + key(brain.line(4)));
            costBefore = brain.cost();
            usedBefore = brain.used();
            check(survey.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CHARACTERIZED_CHIP.get())), "supply char chip");
            batchStart = -1;
            phase = 2;
        } else if (phase == 2) {
            if (batchStart < 0 && !brain.workInProgress().getFirst().isEmpty()) {
                batchStart = ticks;
                check("gui.quantumindustries.facility.orbit.live_resonant".equals(key(brain.statusDetail())),
                        "statusDetail while running resonant: " + key(brain.statusDetail()));
            }
            if (brain.cycles() < 1) return false;
            int elapsed = ticks - batchStart;
            System.out.println("MEASURED_RESONANT_BATCH_TICKS=" + elapsed);
            check(elapsed >= 30 && elapsed <= 50, "expected 4-pulse resonant batch (~30-40 ticks), got " + elapsed);
            check(brain.boards() == 8, "resonant characterized_chip must yield 8 boards, got " + brain.boards());
            check(survey.port(MATERIAL_OUTLET).takeProduct(64).getCount() == 8, "outlet must hold 8 boards");
            check(brain.cost() - costBefore == 4L * 4L * OrbitalGrid.POWER, "4 pulses * 4 nodes * 120 FE");
            check(brain.used() - usedBefore == 4L * 4L * 2L, "4 pulses * 4 nodes * 2 mB N2");
            check(brain.grid().totalFE() + brain.cost() == brain.captured() + 32768, "FE conserved");
            check(brain.grid().totalGas() + brain.used() == 16000, "N2 conserved");
            check(survey.port(MATERIAL_INLET).supply(new ItemStack(ModItems.PHASE_CHIP.get())), "supply phase chip");
            phase = 3;
        } else if (phase == 3 && brain.cycles() == 2) {
            check(brain.boards() == 10, "resonant phase_chip must yield 2 boards, got " + brain.boards());
            check(survey.port(MATERIAL_OUTLET).takeProduct(64).getCount() == 2, "outlet must hold 2 boards");
            // Fill outlet with 63 boards so a resonant phase_chip (needs 2) must wait without losing chip or charging.
            check(survey.port(MATERIAL_OUTLET).takeProduct(64).isEmpty(), "outlet empty");
            OrbitalResonanceChecks.fillAccumulators(survey);
            var outlet = survey.port(MATERIAL_OUTLET);
            var tag = outlet.saveCustomOnly(end.registryAccess());
            var outTag = ItemStack.CODEC.encodeStart(
                    end.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),
                    new ItemStack(ModItems.ORBITAL_BOARD.get(), 63)).getOrThrow();
            tag.put("out", outTag);
            outlet.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                    net.minecraft.util.ProblemReporter.DISCARDING, end.registryAccess(), tag));
            check(outlet.product().getCount() == 63, "seeded 63 boards in outlet");
            check(survey.port(MATERIAL_INLET).supply(new ItemStack(ModItems.PHASE_CHIP.get())), "supply blocked chip");
            costBefore = brain.cost();
            usedBefore = brain.used();
            since = ticks;
            phase = 4;
        } else if (phase == 4 && ticks - since > 30) {
            check(brain.condition() == Facility.Condition.OUTPUT, "must wait in OUTPUT: " + brain.condition());
            check(brain.cost() == costBefore && brain.used() == usedBefore, "must not charge while output full");
            check(!survey.port(MATERIAL_INLET).stock().isEmpty() || !brain.workInProgress().getFirst().isEmpty(),
                    "chip must not be lost");
            survey.port(MATERIAL_OUTLET).takeProduct(64);
            phase = 5;
        } else if (phase == 5 && brain.cycles() == 3) {
            check(brain.boards() == 12, "blocked phase_chip finishes with 2 boards: " + brain.boards());
            check(survey.port(MATERIAL_OUTLET).takeProduct(64).getCount() == 2, "outlet 2 boards");
            OrbitalResonanceChecks.fillAccumulators(survey);
            fluxBefore = OrbitalResonanceChecks.power(brain).flux();
            capturedBefore = brain.captured();
            since = ticks;
            phase = 6;
        } else if (phase == 6 && OrbitalResonanceChecks.power(brain).flux() > fluxBefore) {
            long gained = OrbitalResonanceChecks.power(brain).flux() - fluxBefore;
            check(gained >= 160 && gained % 160 == 0, "expected +160 flux per pulse without chip, got " + gained);
            check(brain.captured() == capturedBefore, "captured must not include rejected overflow");
            OrbitalResonanceChecks.fillAccumulators(survey);
            OrbitalResonanceChecks.setFlux(end, brain, OrbitalPowerSnapshot.FLUX_CAPACITY - 100);
            since = ticks;
            phase = 65;
        } else if (phase == 65 && ticks - since >= 25) {
            check(OrbitalResonanceChecks.power(brain).flux() == OrbitalPowerSnapshot.FLUX_CAPACITY,
                    "flux must stop at FLUX_CAPACITY");
            check(OrbitalResonanceChecks.drawFlux(brain, OrbitalPowerSnapshot.FLUX_CAPACITY), "draw full flux");
            check(OrbitalResonanceChecks.power(brain).flux() == 0, "flux drained");
            check(!OrbitalResonanceChecks.drawFlux(brain, 1), "draw empty flux must fail");
            OrbitalResonanceChecks.verifyLanesAndLegacy(end, brain, survey, user);
            OrbitalResonanceChecks.setFlux(end, brain, 12345L);
            OrbitalResonanceChecks.fillAccumulators(survey);
            check(survey.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CHARACTERIZED_CHIP.get())),
                    "supply chip to interrupt");
            phase = 7;
        } else if (phase == 7 && !brain.workInProgress().getFirst().isEmpty()
                && brain.progress() >= 2400 && brain.progress() < brain.duration()) {
            signal(0, true);
            phase = 8;
        } else if (phase == 8 && brain.activeMask() == 14) {
            check(!brain.resonant(), "reroute must exit resonance");
            check(brain.nitrogen() == 10, "cooled non-resonant nitrogen must be 10 mB");
            check(brain.reroutes() >= 1, "reroutes counter incremented");
            check(!StellarProgress.resonant(end), "StellarProgress must clear resonance");
            signal(0, false);
            phase = 9;
        } else if (phase == 9 && brain.grid().routes() == 15) {
            check(!brain.resonant(), "restored sector must still wait 200 ticks before resonating");
            phase = 10;
        } else if (phase == 10 && brain.cycles() == 4) {
            check(brain.boards() == 16, "chip finishing outside resonance must yield 4, got " + brain.boards());
            check(survey.port(MATERIAL_OUTLET).takeProduct(64).getCount() == 4, "outlet 4 boards");
            check(!brain.resonant(), "still inside 200-tick cooldown after chip completes");
            OrbitalResonanceChecks.setFlux(end, brain, 12345L);
            Files.writeString(Path.of("../resonance-flux.txt"), Long.toString(12345L));
            return true;
        } else if (phase == 20 && brain.resonant()) {
            long waited = end.getGameTime() - rollbackStart;
            check(waited >= MatrioshkaBrain.RESONANCE_STABLE_TICKS,
                    "must wait 200 ticks after clock rollback, waited " + waited);
            check(brain.reroutes() >= 1, "historical reroutes counter must not block resonance");
            check(brain.nitrogen() == 2, "resonant nitrogen restored to 2 mB");
            check(StellarProgress.resonant(end), "StellarProgress republished resonance");
            check("gui.quantumindustries.facility.orbit.resonant".equals(key(brain.line(4))),
                    "line(4) shows resonance after reload");
            return true;
        }
        return false;
    }
}
