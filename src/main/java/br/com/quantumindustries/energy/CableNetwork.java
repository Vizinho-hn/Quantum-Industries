package br.com.quantumindustries.energy;

import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.IndustrialCircuitSwitchBlock;
import br.com.quantumindustries.block.entity.CopperCableBlockEntity;
import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.energy.qes.ElectricalMath;
import br.com.quantumindustries.energy.qes.ElectricalNetworkState.NetworkStatus;
import br.com.quantumindustries.energy.qes.ElectricalSolver;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.MachineFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

/** Loaded-only FE bridge. A cable is a passive conductor with no energy buffer. */
public final class CableNetwork {
    private static final int MAX_NODES = 128;
    private static final int MAX_CACHED_SOURCES_PER_LEVEL = 256;
    public static final int BARE_RESISTANCE_MOHM = 3_500;
    public static final int INSULATED_RESISTANCE_MOHM = 200;

    private static volatile boolean discoveryCacheEnabled = Boolean.parseBoolean(
            System.getProperty("quantumindustries.cableDiscoveryCache", "true"));
    private static final Object CACHE_LOCK = new Object();
    private static final Map<ServerLevel, LevelCache> LEVEL_CACHES = new IdentityHashMap<>();

    private record Segment(CopperCableBlockEntity cable, int resistanceMOhm, List<BlockPos> outgoing) {}
    private record Topology(List<BlockPos> inputs, Map<BlockPos, Segment> segments,
                            Map<BlockPos, List<BlockPos>> destinations) {}
    private record ChunkCheck(BlockPos samplePos, boolean expectedLoaded) {}
    private record CableCheck(BlockPos pos, CopperCableBlockEntity cable, boolean insulated,
                              boolean isSwitch, boolean switchClosed, Direction.Axis switchAxis,
                              int outMask, int inMask) {}
    private record TerminalFace(BlockPos cablePos, Direction side, BlockPos neighborPos) {}
    private record BlockedCableFace(BlockPos cablePos, Direction side, BlockPos neighborPos) {}
    private record CachedAdjacency(long revision, List<BlockPos> inputs, Map<BlockPos, Segment> segments,
                                   List<ChunkCheck> chunkChecks, List<CableCheck> cableChecks,
                                   List<TerminalFace> terminalFaces, List<BlockedCableFace> blockedCableFaces) {}

    private static final class LevelCache {
        long revision;
        final Map<BlockPos, CachedAdjacency> bySource = new HashMap<>();
    }

    private CableNetwork() {}

    static boolean isDiscoveryCacheEnabled() { return discoveryCacheEnabled; }

    static void setDiscoveryCacheEnabled(boolean enabled) {
        discoveryCacheEnabled = enabled;
        clearCacheForTests();
    }

    static void clearCacheForTests() {
        synchronized (CACHE_LOCK) {
            LEVEL_CACHES.clear();
        }
    }

    public static void invalidate(ServerLevel level) {
        if (level == null) return;
        synchronized (CACHE_LOCK) {
            LevelCache cache = LEVEL_CACHES.get(level);
            if (cache != null) {
                cache.revision++;
                cache.bySource.clear();
            }
        }
    }

    @EventBusSubscriber(modid = "quantumindustries")
    public static final class CacheEvents {
        private CacheEvents() {}

        @SubscribeEvent
        public static void onChunkLoad(ChunkEvent.Load event) {
            if (event.getLevel() instanceof ServerLevel server) invalidate(server);
        }

        @SubscribeEvent
        public static void onChunkUnload(ChunkEvent.Unload event) {
            if (event.getLevel() instanceof ServerLevel server) invalidate(server);
        }

        @SubscribeEvent
        public static void onLevelUnload(LevelEvent.Unload event) {
            if (event.getLevel() instanceof ServerLevel server) {
                synchronized (CACHE_LOCK) {
                    LEVEL_CACHES.remove(server);
                }
            }
        }
    }

    public static int transfer(ServerLevel level, BlockPos source, IntSupplier stored,
                                IntUnaryOperator extract, int senderLimit) {
        return transfer(level, source, stored, extract, senderLimit, target -> true);
    }

    public static int transfer(ServerLevel level, BlockPos source, IntSupplier stored,
                                IntUnaryOperator extract, int senderLimit,
                                Predicate<EnergyInspectable> acceptsTarget) {
        int remaining = Math.min(senderLimit, stored.getAsInt());
        if (remaining <= 0) return 0;
        Topology topology = discoveryCacheEnabled
                ? discoverCached(level, source, acceptsTarget)
                : discover(level, source, acceptsTarget);
        if (topology == null || topology.destinations().isEmpty()) return 0;
        List<BlockPos> destinations = List.copyOf(topology.destinations().keySet());
        long time = level.getGameTime();
        int index = Math.floorMod(time, destinations.size());
        int delivered = 0;
        for (int i = 0; i < destinations.size() && remaining > 0; i++) {
            BlockPos destination = destinations.get((index + i) % destinations.size());
            if (!level.hasChunkAt(destination)
                    || !(level.getBlockEntity(destination) instanceof EnergyInspectable target)) continue;
            List<BlockPos> terminals = topology.destinations().get(destination);
            // A full route can make an alternative parallel path usable for the same receiver.
            for (int attempt = 0; attempt < MAX_NODES && remaining > 0; attempt++) {
                int demand = target.capacity() - target.energy();
                if (demand <= 0) break;
                List<Segment> route = routeTo(topology, terminals, time);
                if (route.isEmpty()) break;
                int budget = remaining;
                int resistance = 0;
                for (Segment segment : route) {
                    budget = Math.min(budget, segment.cable().availableThisTick(time));
                    resistance += segment.resistanceMOhm();
                }
                var quote = ElectricalSolver.quoteFeTransfer(budget, demand, resistance);
                int offer = quote.offered();
                if (offer <= 0) break;

                // Server-thread callers guarantee the offered budget can be extracted once.
                int accepted = target.receiveEnergy(offer);
                if (accepted == 0) break;
                var transfer = quote.accepted(accepted);
                int loss = transfer.loss();
                int taken = extract.applyAsInt(accepted + loss);
                if (taken != accepted + loss) {
                    throw new IllegalStateException("Energy source violated extraction contract");
                }
                remaining -= taken;
                delivered += transfer.delivered();
                recordRoute(route, transfer, time);
                if (accepted < offer || taken < budget) break;
            }
        }
        return delivered;
    }

    private static Topology discover(ServerLevel level, BlockPos source, Predicate<EnergyInspectable> acceptsTarget) {
        var inputs = new ArrayList<BlockPos>();
        var segments = new HashMap<BlockPos, Segment>();
        var destinations = new LinkedHashMap<BlockPos, List<BlockPos>>();
        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        var sourceState = level.getBlockState(source);
        for (Direction side : Direction.values()) {
            if (!EnergyPorts.connects(sourceState, side)
                    || !ConfigurableConduit.modeAt(level, source, side, MachineFaces.Medium.ENERGY).allowsOutput()) continue;
            BlockPos next = source.relative(side);
            if (!level.hasChunkAt(next) || !(level.getBlockEntity(next) instanceof CopperCableBlockEntity)
                    || !ConfigurableConduit.modeAt(level, next, side.getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()) continue;
            inputs.add(next);
            if (visited.add(next)) queue.addLast(next);
        }
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (!(level.getBlockState(pos).getBlock() instanceof CopperCableBlock cable)
                    || !(level.getBlockEntity(pos) instanceof CopperCableBlockEntity cableEntity)) continue;
            var outgoing = new ArrayList<BlockPos>();
            for (Direction side : Direction.values()) {
                if (!ConfigurableConduit.modeAt(level, pos, side, MachineFaces.Medium.ENERGY).allowsOutput()) continue;
                BlockPos next = pos.relative(side);
                if (next.equals(source) || !level.hasChunkAt(next)
                        || !ConfigurableConduit.modeAt(level, next, side.getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()) continue;
                if (level.getBlockEntity(next) instanceof CopperCableBlockEntity) {
                    outgoing.add(next);
                    if (visited.add(next)) {
                        if (visited.size() > MAX_NODES) return null;
                        queue.addLast(next);
                    }
                } else if (level.getBlockEntity(next) instanceof EnergyInspectable target
                        && EnergyPorts.connects(level.getBlockState(next), side.getOpposite())
                        && acceptsTarget.test(target) && target.capacity() > target.energy()) {
                    destinations.computeIfAbsent(next, key -> new ArrayList<>()).add(pos);
                }
            }
            int resistance = cable.insulated() ? INSULATED_RESISTANCE_MOHM : BARE_RESISTANCE_MOHM;
            segments.put(pos, new Segment(cableEntity, resistance, List.copyOf(outgoing)));
        }
        return new Topology(List.copyOf(inputs), segments, destinations);
    }

    private static Topology discoverCached(ServerLevel level, BlockPos source, Predicate<EnergyInspectable> acceptsTarget) {
        BlockPos key = source.immutable();
        long revision;
        CachedAdjacency cached;
        synchronized (CACHE_LOCK) {
            LevelCache levelCache = LEVEL_CACHES.computeIfAbsent(level, ignored -> new LevelCache());
            revision = levelCache.revision;
            cached = levelCache.bySource.get(key);
        }
        if (cached != null && cached.revision() == revision) {
            Topology hit = resolveFromCache(level, key, acceptsTarget, cached);
            if (hit != null) return hit;
        }
        BuildResult built = buildCachedTopology(level, key, acceptsTarget, revision);
        if (built == null) {
            synchronized (CACHE_LOCK) {
                LevelCache levelCache = LEVEL_CACHES.get(level);
                if (levelCache != null) levelCache.bySource.remove(key);
            }
            return null;
        }
        synchronized (CACHE_LOCK) {
            LevelCache levelCache = LEVEL_CACHES.computeIfAbsent(level, ignored -> new LevelCache());
            if (levelCache.revision == revision) {
                if (levelCache.bySource.size() >= MAX_CACHED_SOURCES_PER_LEVEL && !levelCache.bySource.containsKey(key)) {
                    levelCache.bySource.clear();
                }
                levelCache.bySource.put(key, built.cached());
            }
        }
        return built.topology();
    }

    private record BuildResult(Topology topology, CachedAdjacency cached) {}

    private static BuildResult buildCachedTopology(ServerLevel level, BlockPos source,
                                                   Predicate<EnergyInspectable> acceptsTarget, long revision) {
        var inputs = new ArrayList<BlockPos>();
        var segments = new HashMap<BlockPos, Segment>();
        var destinations = new LinkedHashMap<BlockPos, List<BlockPos>>();
        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        var seenChunks = new HashSet<Long>();
        var chunkChecks = new ArrayList<ChunkCheck>();
        var cableChecks = new ArrayList<CableCheck>();
        var terminalFaces = new ArrayList<TerminalFace>();
        var blockedCableFaces = new ArrayList<BlockedCableFace>();

        recordChunkCheck(level, source, seenChunks, chunkChecks);
        var sourceState = level.getBlockState(source);
        for (Direction side : Direction.values()) {
            if (!EnergyPorts.connects(sourceState, side)
                    || !ConfigurableConduit.modeAt(level, source, side, MachineFaces.Medium.ENERGY).allowsOutput()) continue;
            BlockPos next = source.relative(side).immutable();
            boolean loaded = recordChunkCheck(level, next, seenChunks, chunkChecks);
            if (!loaded || !(level.getBlockEntity(next) instanceof CopperCableBlockEntity)
                    || !ConfigurableConduit.modeAt(level, next, side.getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()) continue;
            inputs.add(next);
            if (visited.add(next)) queue.addLast(next);
        }
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            BlockState cableState = level.getBlockState(pos);
            if (!(cableState.getBlock() instanceof CopperCableBlock cable)
                    || !(level.getBlockEntity(pos) instanceof CopperCableBlockEntity cableEntity)) continue;
            var outgoing = new ArrayList<BlockPos>();
            int outMask = 0;
            int inMask = 0;
            for (Direction side : Direction.values()) {
                var mode = ConfigurableConduit.modeAt(level, pos, side, MachineFaces.Medium.ENERGY);
                if (mode.allowsInput()) inMask |= 1 << side.ordinal();
                if (!mode.allowsOutput()) continue;
                outMask |= 1 << side.ordinal();
                BlockPos next = pos.relative(side).immutable();
                if (next.equals(source)) continue;
                boolean loaded = recordChunkCheck(level, next, seenChunks, chunkChecks);
                if (!loaded) continue;
                BlockEntity nextEntity = level.getBlockEntity(next);
                if (nextEntity instanceof CopperCableBlockEntity) {
                    if (!ConfigurableConduit.modeAt(level, next, side.getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()) {
                        blockedCableFaces.add(new BlockedCableFace(pos, side, next));
                        continue;
                    }
                    outgoing.add(next);
                    if (visited.add(next)) {
                        if (visited.size() > MAX_NODES) return null;
                        queue.addLast(next);
                    }
                } else {
                    terminalFaces.add(new TerminalFace(pos, side, next));
                    if (nextEntity instanceof EnergyInspectable target
                            && ConfigurableConduit.modeAt(level, next, side.getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()
                            && EnergyPorts.connects(level.getBlockState(next), side.getOpposite())
                            && acceptsTarget.test(target) && target.capacity() > target.energy()) {
                        destinations.computeIfAbsent(next, key -> new ArrayList<>()).add(pos);
                    }
                }
            }
            boolean isSwitch = cable instanceof IndustrialCircuitSwitchBlock;
            boolean switchClosed = isSwitch && cableState.getValue(IndustrialCircuitSwitchBlock.CLOSED);
            Direction.Axis switchAxis = isSwitch
                    ? cableState.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()
                    : Direction.Axis.Y;
            cableChecks.add(new CableCheck(pos, cableEntity, cable.insulated(), isSwitch, switchClosed,
                    switchAxis, outMask, inMask));
            int resistance = cable.insulated() ? INSULATED_RESISTANCE_MOHM : BARE_RESISTANCE_MOHM;
            segments.put(pos, new Segment(cableEntity, resistance, List.copyOf(outgoing)));
        }
        List<BlockPos> immutableInputs = List.copyOf(inputs);
        return new BuildResult(
                new Topology(immutableInputs, segments, destinations),
                new CachedAdjacency(revision, immutableInputs, Map.copyOf(segments), List.copyOf(chunkChecks),
                        List.copyOf(cableChecks), List.copyOf(terminalFaces), List.copyOf(blockedCableFaces)));
    }

    private static Topology resolveFromCache(ServerLevel level, BlockPos source,
                                             Predicate<EnergyInspectable> acceptsTarget, CachedAdjacency cached) {
        for (ChunkCheck check : cached.chunkChecks()) {
            if (level.hasChunkAt(check.samplePos()) != check.expectedLoaded()) return null;
        }
        var currentInputs = new ArrayList<BlockPos>(cached.inputs().size());
        var sourceState = level.getBlockState(source);
        for (Direction side : Direction.values()) {
            if (!EnergyPorts.connects(sourceState, side)
                    || !ConfigurableConduit.modeAt(level, source, side, MachineFaces.Medium.ENERGY).allowsOutput()) continue;
            BlockPos next = source.relative(side);
            if (!level.hasChunkAt(next) || !(level.getBlockEntity(next) instanceof CopperCableBlockEntity)
                    || !ConfigurableConduit.modeAt(level, next, side.getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()) continue;
            currentInputs.add(next);
        }
        if (!currentInputs.equals(cached.inputs())) return null;

        for (CableCheck check : cached.cableChecks()) {
            CopperCableBlockEntity cable = check.cable();
            if (cable.isRemoved() || level.getBlockEntity(check.pos()) != cable) return null;
            BlockState state = level.getBlockState(check.pos());
            if (!(state.getBlock() instanceof CopperCableBlock block) || block.insulated() != check.insulated()) {
                return null;
            }
            boolean isSwitch = block instanceof IndustrialCircuitSwitchBlock;
            if (isSwitch != check.isSwitch()) return null;
            if (isSwitch) {
                if (state.getValue(IndustrialCircuitSwitchBlock.CLOSED) != check.switchClosed()
                        || state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() != check.switchAxis()) {
                    return null;
                }
                for (Direction side : Direction.values()) {
                    boolean allows = IndustrialCircuitSwitchBlock.permits(state, side);
                    int bit = 1 << side.ordinal();
                    if (allows != ((check.outMask() & bit) != 0) || allows != ((check.inMask() & bit) != 0)) {
                        return null;
                    }
                }
            } else {
                for (Direction side : Direction.values()) {
                    var mode = cable.connectionMode(side);
                    int bit = 1 << side.ordinal();
                    if (mode.allowsOutput() != ((check.outMask() & bit) != 0)
                            || mode.allowsInput() != ((check.inMask() & bit) != 0)) {
                        return null;
                    }
                }
            }
        }
        for (BlockedCableFace face : cached.blockedCableFaces()) {
            if (level.getBlockEntity(face.neighborPos()) instanceof CopperCableBlockEntity
                    && ConfigurableConduit.modeAt(level, face.neighborPos(), face.side().getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()) {
                return null;
            }
        }
        var destinations = new LinkedHashMap<BlockPos, List<BlockPos>>();
        for (TerminalFace face : cached.terminalFaces()) {
            BlockPos next = face.neighborPos();
            BlockEntity entity = level.getBlockEntity(next);
            if (entity == null) continue;
            if (entity instanceof CopperCableBlockEntity) return null;
            if (entity instanceof EnergyInspectable target
                    && ConfigurableConduit.modeAt(level, next, face.side().getOpposite(), MachineFaces.Medium.ENERGY).allowsInput()
                    && EnergyPorts.connects(level.getBlockState(next), face.side().getOpposite())
                    && acceptsTarget.test(target) && target.capacity() > target.energy()) {
                destinations.computeIfAbsent(next, key -> new ArrayList<>()).add(face.cablePos());
            }
        }
        return new Topology(cached.inputs(), cached.segments(), destinations);
    }

    private static boolean recordChunkCheck(ServerLevel level, BlockPos pos, HashSet<Long> seenChunks,
                                            List<ChunkCheck> chunkChecks) {
        boolean loaded = level.hasChunkAt(pos);
        long packed = ChunkPos.pack(pos);
        if (seenChunks.add(packed)) {
            chunkChecks.add(new ChunkCheck(pos.immutable(), loaded));
        }
        return loaded;
    }

    private static List<Segment> routeTo(Topology topology, List<BlockPos> terminals, long time) {
        var queue = new ArrayDeque<BlockPos>();
        var previous = new HashMap<BlockPos, BlockPos>();
        for (BlockPos input : topology.inputs()) {
            if (!usable(topology, input, time)) continue;
            queue.addLast(input);
            previous.put(input, null);
        }
        while (!queue.isEmpty()) {
            BlockPos current = queue.removeFirst();
            if (terminals.contains(current)) {
                var route = new ArrayList<Segment>();
                for (BlockPos pos = current; pos != null; pos = previous.get(pos)) {
                    route.add(topology.segments().get(pos));
                }
                return route.reversed();
            }
            for (BlockPos next : topology.segments().get(current).outgoing()) {
                if (previous.containsKey(next) || !usable(topology, next, time)) continue;
                previous.put(next, current);
                queue.addLast(next);
            }
        }
        return List.of();
    }

    private static boolean usable(Topology topology, BlockPos pos, long time) {
        Segment segment = topology.segments().get(pos);
        return segment != null && !segment.cable().isRemoved() && segment.cable().availableThisTick(time) > 0;
    }

    private static void recordRoute(List<Segment> route, ElectricalSolver.FeTransfer transfer, long time) {
        double current = transfer.currentMa();
        double potential = ElectricalSolver.feSourceTerminalVoltageMv(current);
        int cumulativeResistance = 0;
        int cumulativeLoss = 0;
        for (int i = 0; i < route.size(); i++) {
            Segment segment = route.get(i);
            CopperCableBlockEntity cable = segment.cable();
            boolean first = i == 0;
            boolean last = i == route.size() - 1;
            NetworkStatus status = transfer.extracted() == cable.availableThisTick(time)
                    ? NetworkStatus.CURRENT_LIMITED : transfer.status();
            cable.recordQesTelemetry((int) Math.round(potential), (int) Math.round(current),
                    segment.resistanceMOhm(), status);
            cumulativeResistance += segment.resistanceMOhm();
            int lossThroughSegment = transfer.lossThrough(cumulativeResistance);
            cable.recordTransfer(transfer.extracted(), lossThroughSegment - cumulativeLoss, time,
                    first ? transfer.extracted() : 0, last ? transfer.delivered() : 0);
            cumulativeLoss = lossThroughSegment;
            potential -= ElectricalMath.voltageDropMv(current, segment.resistanceMOhm());
        }
    }
}
