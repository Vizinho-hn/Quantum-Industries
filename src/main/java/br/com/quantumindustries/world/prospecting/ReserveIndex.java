package br.com.quantumindustries.world.prospecting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/** The dimension and spatial bucket are implicit in the owning chunk. Only original positions are recorded. */
public record ReserveIndex(List<Deposit> deposits) {
    public static final MapCodec<ReserveIndex> CODEC = Deposit.CODEC.listOf().fieldOf("deposits")
            .xmap(ReserveIndex::new, ReserveIndex::deposits);
    public record Deposit(String mineral, BlockPos origin, List<BlockPos> remaining) {
        private static final Codec<Deposit> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("mineral").forGetter(Deposit::mineral),
                BlockPos.CODEC.fieldOf("origin").forGetter(Deposit::origin),
                BlockPos.CODEC.listOf().fieldOf("remaining").forGetter(Deposit::remaining)
        ).apply(i, Deposit::new));
    }

    public static ReserveIndex empty() { return new ReserveIndex(List.of()); }

    public ReserveIndex add(String mineral, List<BlockPos> positions) {
        if (positions.isEmpty()) return this;
        var origin = positions.getFirst();
        if (deposits.stream().anyMatch(d -> d.mineral().equals(mineral) && d.origin().equals(origin))) return this;
        var updated = new ArrayList<>(deposits);
        updated.add(new Deposit(mineral, origin, List.copyOf(positions)));
        return new ReserveIndex(List.copyOf(updated));
    }

    public ReserveIndex remove(BlockPos position) {
        for (int i = 0; i < deposits.size(); i++) {
            var d = deposits.get(i);
            if (!d.remaining().contains(position)) continue;
            var remaining = new ArrayList<>(d.remaining());
            remaining.remove(position);
            var updated = new ArrayList<>(deposits);
            updated.set(i, new Deposit(d.mineral(), d.origin(), List.copyOf(remaining)));
            return new ReserveIndex(List.copyOf(updated));
        }
        return this;
    }

    public record Signal(int bearing, int strength) {
        public static final Signal NONE = new Signal(0, 0);
    }

    public static Signal survey(ServerLevel level, double x, double z, String mineral, int range) {
        double best = (double) range * range;
        BlockPos nearest = null;
        int minX = Mth.floor(x - range) >> 4, maxX = Mth.floor(x + range) >> 4;
        int minZ = Mth.floor(z - range) >> 4, maxZ = Mth.floor(z + range) >> 4;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                var index = chunk.getExistingDataOrNull(ReserveFeature.INDEX.get());
                if (index == null) continue;
                for (var deposit : index.deposits()) {
                    if (!deposit.mineral().equals(mineral) || deposit.remaining().isEmpty()) continue;
                    var origin = deposit.origin();
                    double dx = origin.getX() + .5 - x, dz = origin.getZ() + .5 - z;
                    double distance = dx * dx + dz * dz;
                    if (distance <= best && (nearest == null || distance < best)) {
                        nearest = origin;
                        best = distance;
                    }
                }
            }
        }
        if (nearest == null) return Signal.NONE;
        double yaw = Math.toDegrees(Math.atan2(x - nearest.getX() - .5, nearest.getZ() + .5 - z));
        int bearing = Math.floorMod((int) Math.round(yaw / 22.5), 16);
        return new Signal(bearing, Math.max(1, 4 - (int) (4 * Math.sqrt(best) / range)));
    }
}
