package br.com.quantumindustries.research;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Per-player progress for atomic-level material characterization. */
public final class MaterialCharacterization {
    public static final String KEY = "quantum_material_characterization_v1";
    public static final String QUARTZ_ID = "quartz";
    private static final String QUARTZ_LEVEL = "quartz_level";
    private static final String QUARTZ_BLUEPRINT_ISSUED = "quartz_blueprint_issued";
    private static final String[] STAGE_STATUS = {"quartz_mk1_status", "quartz_mk2_status", "quartz_mk3_status"};

    private MaterialCharacterization() {}

    public static int level(Player player) {
        return player.getPersistentData().getCompound(KEY)
                .map(tag -> tag.getIntOr(QUARTZ_LEVEL, 0)).orElse(0);
    }

    public static String status(Player player) {
        return switch (level(player)) {
            case 0 -> "untested";
            case 1 -> "inconclusive";
            case 2 -> "identified";
            default -> "characterized";
        };
    }

    public static String stageStatus(Player player, int stage) {
        if (stage < 1 || stage > STAGE_STATUS.length) return "unknown";
        return player.getPersistentData().getCompound(KEY)
                .map(tag -> tag.getStringOr(STAGE_STATUS[stage - 1], "unknown")).orElse("unknown");
    }

    public static boolean hasBlueprint(Player player) {
        return player.getPersistentData().getCompound(KEY)
                .map(tag -> tag.getBoolean(QUARTZ_BLUEPRINT_ISSUED).orElse(false)).orElse(false);
    }

    /** Advances one validated step. Each step is committed by the menu after payment succeeds. */
    public static boolean advance(ServerPlayer player, int expectedLevel) {
        CompoundTag state = player.getPersistentData().getCompound(KEY).orElseGet(CompoundTag::new);
        if (expectedLevel < 0 || expectedLevel > 2 || state.getIntOr(QUARTZ_LEVEL, 0) != expectedLevel) return false;
        state.putInt(QUARTZ_LEVEL, expectedLevel + 1);
        state.putString(STAGE_STATUS[expectedLevel], switch (expectedLevel) {
            case 0 -> "inconclusive";
            case 1 -> "identified";
            default -> "characterized";
        });
        player.getPersistentData().put(KEY, state);
        return true;
    }

    public static boolean markBlueprintIssued(ServerPlayer player) {
        CompoundTag state = player.getPersistentData().getCompound(KEY).orElseGet(CompoundTag::new);
        if (state.getIntOr(QUARTZ_LEVEL, 0) < 3 || state.getBoolean(QUARTZ_BLUEPRINT_ISSUED).orElse(false)) return false;
        state.putBoolean(QUARTZ_BLUEPRINT_ISSUED, true);
        player.getPersistentData().put(KEY, state);
        return true;
    }

    public static MaterialBlueprint blueprint(String materialId) {
        return switch (materialId) {
            case "quartz" -> MaterialBlueprint.quartz();
            case "graphite" -> MaterialBlueprint.graphite();
            case "diamond" -> MaterialBlueprint.diamond();
            default -> null;
        };
    }
}
