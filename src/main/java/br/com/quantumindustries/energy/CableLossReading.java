package br.com.quantumindustries.energy;

import net.minecraft.core.BlockPos;

/** Segment loss in FE over the window ending at the inclusive world tick. */
public record CableLossReading(BlockPos pos, long endTick, int lossFe) {
    public CableLossReading {
        pos = pos.immutable();
        if (endTick < 0 || endTick % CableTelemetryWindow.TICKS != CableTelemetryWindow.TICKS - 1 || lossFe < 0) {
            throw new IllegalArgumentException("Invalid completed cable loss reading");
        }
    }

    public static CableLossReading completed(BlockPos pos, long time, CableTelemetryWindow.Sample sample) {
        long endTick = CableTelemetryWindow.completedEndTick(time);
        return endTick < 0 ? null : new CableLossReading(pos, endTick, sample.loss());
    }
}
