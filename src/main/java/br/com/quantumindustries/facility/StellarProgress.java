package br.com.quantumindustries.facility;

import br.com.quantumindustries.QuantumIndustries;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The visible structure is shared by the End. No inventory or player research is attached to it. */
public final class StellarProgress {
    public static final int FINISHED = 420;
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, QuantumIndustries.MODID);
    private static final Supplier<AttachmentType<Integer>> PROGRESS = ATTACHMENTS.register("stellar_construction",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.intRange(0, FINISHED).fieldOf("ticks"))
                    .sync(ByteBufCodecs.VAR_INT).build());
    private static final Supplier<AttachmentType<Boolean>> RESONANCE = ATTACHMENTS.register("stellar_resonance",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("active"))
                    .sync(ByteBufCodecs.BOOL).build());

    private StellarProgress() {}

    public static int read(Level level) {
        Integer value = level.getExistingDataOrNull(PROGRESS);
        return value == null ? 0 : value;
    }

    public static boolean resonant(Level level) {
        Boolean value = level.getExistingDataOrNull(RESONANCE);
        return Boolean.TRUE.equals(value);
    }

    static void publishResonance(ServerLevel level, boolean active) {
        if (level.dimension() != Level.END) return;
        if (resonant(level) != active) level.setData(RESONANCE, active);
    }

    static void publish(ServerLevel level, long clock, boolean running) {
        if (level.dimension() != Level.END || clock <= 0) return;
        int step = (int)Math.min(clock, FINISHED);
        // All arrival ticks fall on 1 mod 5. Moving machines publish at most four times per second.
        if (step < FINISHED && running && step % 5 != 1) return;
        if (step > read(level)) level.setData(PROGRESS, step);
    }
}
