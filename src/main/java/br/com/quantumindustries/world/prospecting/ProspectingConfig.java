package br.com.quantumindustries.world.prospecting;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ProspectingConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue RANGE;
    static {
        var builder = new ModConfigSpec.Builder();
        RANGE = builder.comment("Horizontal survey radius in blocks. Only loaded chunks are queried.")
                .defineInRange("range", 128, 16, 256);
        SPEC = builder.build();
    }
    private ProspectingConfig() {}
}
