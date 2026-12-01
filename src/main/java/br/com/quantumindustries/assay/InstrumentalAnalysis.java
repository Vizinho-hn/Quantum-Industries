package br.com.quantumindustries.assay;

import br.com.quantumindustries.research.MaterialPropertyCatalog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Instrumental reference profiles. Relative gameplay indices, not physical measurements. */
public final class InstrumentalAnalysis {
    public static final String KEY = "quantum_instrumental_v1";
    private InstrumentalAnalysis() {}

    public record Profile(String id, int conductivity, int hardness, int thermalStability) {}
    private static final Profile[] PROFILES = MaterialPropertyCatalog.all().stream()
            .filter(MaterialPropertyCatalog.Properties::hasGameConductivity)
            .map(properties -> new Profile(properties.id(), properties.gameConductivityIndex(),
                    properties.hardnessIndex(), properties.thermalStabilityIndex()))
            .toArray(Profile[]::new);

    public static Profile profile(ItemStack stack) {
        var properties = MaterialPropertyCatalog.forStack(stack);
        return properties == null || !properties.hasGameConductivity() ? null : profile(properties.id());
    }

    public static Profile profile(String id) {
        if (id == null) return null;
        for (Profile profile : PROFILES) if (profile.id().equals(id)) return profile;
        return null;
    }

    public static java.util.List<Profile> profiles() { return java.util.List.of(PROFILES); }

    public static boolean known(net.minecraft.world.entity.player.Player player, String id) {
        return player.getPersistentData().getCompound(KEY)
                .map(tag -> tag.getBoolean(id).orElse(false)).orElse(false);
    }

    public static boolean known(net.minecraft.world.entity.player.Player player, Profile profile) {
        return player.getPersistentData().getCompound(KEY)
                .map(tag -> tag.getBoolean(profile.id()).orElse(false)).orElse(false);
    }

    /** Server-side record, called only after the interaction validates sample and payment. */
    public static boolean record(ServerPlayer player, Profile profile) {
        if (known(player, profile)) return false;
        CompoundTag records = player.getPersistentData().getCompound(KEY).orElseGet(CompoundTag::new);
        records.putBoolean(profile.id(), true);
        player.getPersistentData().put(KEY, records);
        return true;
    }

    /** First characterization requires paper in the off hand; later consultation is free. */
    public static void analyze(ServerPlayer player, ItemStack sample, Profile profile) {
        if (!known(player, profile)) {
            ItemStack paper = player.getOffhandItem();
            if (!paper.is(Items.PAPER)) {
                player.sendOverlayMessage(Component.translatable("message.quantumindustries.instrumental.paper"));
                return;
            }
            if (!player.getAbilities().instabuild) paper.shrink(1);
            record(player, profile);
        }
        player.sendOverlayMessage(Component.translatable("message.quantumindustries.instrumental.result",
                sample.getHoverName(), profile.conductivity(), profile.hardness(), profile.thermalStability()));
    }
}
