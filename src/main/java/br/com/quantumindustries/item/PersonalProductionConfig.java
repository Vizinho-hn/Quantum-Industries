package br.com.quantumindustries.item;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class PersonalProductionConfig {
    public static final ModConfigSpec SPEC;
    static final ModConfigSpec.IntValue SAW_LOG_LIMIT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        SAW_LOG_LIMIT = builder.comment("Maximum connected logs processed per portable saw operation.")
                .defineInRange("portableSawLogLimit", 32, 1, 64);
        SPEC = builder.build();
    }

    private PersonalProductionConfig() {}
}
