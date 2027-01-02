package br.com.quantumindustries.facility.stellar;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.OrbitalPowerSnapshot;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.ElementStock;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Converts surplus orbital flux into atoms without searching or loading chunks. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class StellarSynthesizer {
    private static final long CYCLE_TICKS = 20;
    private static final long BASE_COST = 40;
    private static final long PREMIUM_COST = 160;
    private static final int MAX_ATOMS_PER_CYCLE = 64;
    private static final List<String> BASE_ELEMENTS = List.of("Fe", "Cu", "C", "Si", "Al");
    private static final List<String> PREMIUM_ELEMENTS = List.of("Ti", "Co", "U", "Pt");
    private static final Map<ServerLevel, Map<Long, List<WeakReference<AtomicBank>>>> BANKS = new java.util.WeakHashMap<>();
    private static final Map<ServerLevel, Map<UUID, Rate>> RATES = new java.util.WeakHashMap<>();

    private StellarSynthesizer() {}

    private static final class Rate {
        private long second;
        private int atoms;
        private int published;
    }

    /** Atoms credited to this owner over the last second. */
    public static int rate(ServerLevel level, UUID owner) {
        var values = RATES.get(level);
        if (values == null || owner == null) return 0;
        var rate = values.get(owner);
        return rate == null || level.getGameTime() / CYCLE_TICKS != rate.second ? 0 : rate.published;
    }

    private static void remember(ServerLevel level, LevelChunk chunk) {
        for (var entity : chunk.getBlockEntities().values()) if (entity instanceof AtomicBank bank) register(bank);
    }

    public static void register(AtomicBank bank) {
        if (!(bank.getLevel() instanceof ServerLevel level) || bank.isRemoved()) return;
        var banks = BANKS.computeIfAbsent(level, ignored -> new HashMap<>())
                .computeIfAbsent(ChunkPos.pack(bank.getBlockPos()), ignored -> new ArrayList<>());
        if (banks.stream().noneMatch(reference -> reference.get() == bank)) banks.add(new WeakReference<>(bank));
    }

    public static void unregister(AtomicBank bank) {
        if (!(bank.getLevel() instanceof ServerLevel level)) return;
        var chunks = BANKS.get(level);
        if (chunks == null) return;
        long key = ChunkPos.pack(bank.getBlockPos());
        var banks = chunks.get(key);
        if (banks != null) {
            banks.removeIf(reference -> reference.get() == null || reference.get() == bank);
            if (banks.isEmpty()) chunks.remove(key);
        }
    }

    @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) remember(level, chunk);
    }

    @SubscribeEvent public static void chunkUnloaded(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var chunks = BANKS.get(level);
            if (chunks != null) chunks.remove(event.getChunk().getPos().pack());
        }
    }

    @SubscribeEvent public static void serverStopped(ServerStoppedEvent event) {
        BANKS.clear();
        RATES.clear();
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) {
        long now = event.getServer().overworld().getGameTime();
        if (now % CYCLE_TICKS != 0) return;
        for (var level : event.getServer().getAllLevels()) synthesize(level, level.getGameTime());
    }

    private static void synthesize(ServerLevel level, long now) {
        var byChunk = BANKS.get(level);
        if (byChunk == null || byChunk.isEmpty()) return;
        var owned = new HashMap<UUID, List<AtomicBank>>();
        byChunk.values().removeIf(List::isEmpty);
        for (var references : byChunk.values()) references.removeIf(reference -> {
            var bank = reference.get();
            if (bank == null || bank.isRemoved() || bank.getLevel() != level || !level.hasChunkAt(bank.getBlockPos())) return true;
            UUID owner = bank.stellarOwner();
            if (owner != null) owned.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(bank);
            return false;
        });
        var rates = RATES.computeIfAbsent(level, ignored -> new HashMap<>());
        for (var entry : owned.entrySet()) {
            UUID owner = entry.getKey();
            var power = OrbitalPowerSnapshot.best(level, owner);
            if (!power.online() || !power.resonant() || power.flux() <= OrbitalPowerSnapshot.FLUX_RESERVE) continue;
            var rate = rates.computeIfAbsent(owner, ignored -> new Rate());
            if (rate.second != now / CYCLE_TICKS) {
                rate.second = now / CYCLE_TICKS;
                rate.atoms = 0;
            }
            for (int made = 0; made < MAX_ATOMS_PER_CYCLE; made++) {
                AtomicBank target = null;
                String chosen = null;
                int lowest = Integer.MAX_VALUE;
                var elements = new ArrayList<String>(BASE_ELEMENTS);
                if (power.flux() > OrbitalPowerSnapshot.FLUX_CAPACITY * 3 / 4) elements.addAll(PREMIUM_ELEMENTS);
                for (var bank : entry.getValue()) for (String symbol : elements) {
                    if (!ElementStock.SYMBOLS.contains(symbol) || bank.balance(ElementStock.SYMBOLS.indexOf(symbol)) >= ElementStock.LIMIT) continue;
                    int stock = bank.balance(ElementStock.SYMBOLS.indexOf(symbol));
                    if (stock < lowest) { target = bank; chosen = symbol; lowest = stock; }
                }
                if (target == null) break;
                long cost = PREMIUM_ELEMENTS.contains(chosen) ? PREMIUM_COST : BASE_COST;
                if (power.flux() - cost < OrbitalPowerSnapshot.FLUX_RESERVE) break;
                if (!OrbitalPowerSnapshot.drawFlux(level, power.link(), owner, cost)) break;
                if (!target.creditStellarAtoms(chosen)) break;
                power = new OrbitalPowerSnapshot(power.link(), power.online(), power.resonant(), power.sectors(), power.lanes(),
                        power.flux() - cost, power.nitrogen());
                rate.atoms++;
            }
            rate.published = rate.atoms;
        }
    }
}
