package br.com.quantumindustries.radiation;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Persistent chunk-level radioactive contamination (mSv/h) that decays over several minutes. */
public final class RadiationData extends SavedData {
    private static final double DECAY_PER_SEC = 0.9965; // ~3.3 min half-life
    private static final double MIN_KEEP = 0.1;
    private static final double MAX_CHUNK_RATE = 500.0;
    private final Map<String, Double> chunks;

    private static final Codec<RadiationData> CODEC = Codec.unboundedMap(Codec.STRING, Codec.DOUBLE)
            .xmap(RadiationData::new, d -> d.chunks);
    public static final SavedDataType<RadiationData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("quantumindustries", "radiation_data"),
            () -> new RadiationData(Map.of()), CODEC);

    private RadiationData(Map<String, Double> raw) {
        this.chunks = new HashMap<>(raw);
    }

    public static RadiationData of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private static String key(ServerLevel level, int cx, int cz) {
        return level.dimension().identifier() + ":" + cx + ":" + cz;
    }

    public double rateAt(ServerLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        return chunks.getOrDefault(key(level, cx, cz), 0.0);
    }

    public void add(ServerLevel level, BlockPos pos, double mSvPerHour, boolean spill) {
        if (mSvPerHour <= 0.0) return;
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        addChunk(level, cx, cz, mSvPerHour);
        if (spill && mSvPerHour >= 10.0) {
            double side = mSvPerHour * 0.25;
            addChunk(level, cx + 1, cz, side);
            addChunk(level, cx - 1, cz, side);
            addChunk(level, cx, cz + 1, side);
            addChunk(level, cx, cz - 1, side);
        }
    }

    private void addChunk(ServerLevel level, int cx, int cz, double amount) {
        String k = key(level, cx, cz);
        double next = Math.min(MAX_CHUNK_RATE, chunks.getOrDefault(k, 0.0) + amount);
        chunks.put(k, next);
        setDirty();
    }

    public void tickSecond() {
        if (chunks.isEmpty()) return;
        Iterator<Map.Entry<String, Double>> it = chunks.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            double next = entry.getValue() * DECAY_PER_SEC;
            if (next < MIN_KEEP) it.remove();
            else entry.setValue(next);
        }
        setDirty();
    }
}
