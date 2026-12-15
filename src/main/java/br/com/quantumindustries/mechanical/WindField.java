package br.com.quantumindustries.mechanical;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/** Deterministic weather field. Nearby locations follow the same prevailing wind and moving gusts. */
public final class WindField {
    public record Sample(double speed, float fromDegrees, double gust) {}

    private WindField() {}

    public static Sample sample(ServerLevel level, BlockPos pos) {
        long dimensionSeed = level.getSeed() ^ level.dimension().identifier().hashCode();
        return sample(dimensionSeed, pos.getX(), pos.getZ(), level.getGameTime(),
                level.isThundering() ? 1.6 : level.isRaining() ? .8 : 0);
    }

    public static Sample sample(long seed, int x, int z, long tick, double weatherBoost) {
        double offset = (seed & 0xffffL) * (Math.TAU / 65536);
        double region = x * .012 + z * .009;
        double steady = 5.6 + 1.1 * Math.sin(phase(tick, 870) + offset + region)
                + .55 * Math.sin(phase(tick, 510) - offset + region);
        double crest = Math.cos(phase(tick, 330) + offset - x * .028 + z * .019);
        double pulse = Math.max(0, (crest - .2) / .8);
        double gust = 4.2 * pulse * pulse * (3 - 2 * pulse);
        float bearing = Mth.wrapDegrees((float) Math.toDegrees(offset)
                + 48 * (float) Math.sin(phase(tick, 530) + region)
                + 18 * (float) Math.sin(phase(tick, 910) + offset - region));
        return new Sample(steady + weatherBoost + gust, bearing, gust);
    }

    private static double phase(long tick, int period) {
        return Math.floorMod(tick, period) * Math.TAU / period;
    }
}
