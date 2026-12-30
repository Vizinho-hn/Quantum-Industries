package br.com.quantumindustries.orders;

import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Stable order identifiers. A save never depends on the current order of menu entries. */
public enum RequestPart {
    BRONZE_GEAR, IRON_GEAR, COPPER_IMPELLER, POLISHED_LENS, BRONZE_INGOT, BRASS_INGOT,
    ELECTRUM_INGOT, CONSTANTAN_INGOT, INVAR_INGOT,
    SILICON_WAFER, COOLED_WAFER, ETCHED_PROCESSOR, CINDER_PRISM, PHASE_CHIP, PHASE_ROTOR, STELLAR_COMPASS,
    FILTERED_AIR, COMPRESSED_AIR, LIQUID_AIR, NITROGEN_CYLINDER, OXYGEN_CYLINDER,
    CINDER_CRYSTAL, ECHO_CONDENSATE,
    COPPER_INGOT(true), TIN_INGOT, IRON_INGOT(true), QUARTZ(true), GRAPHITE_DUST, DIAMOND(true),
    TRANSMISSION_DRIVE, CERAMIC_SLUG, ALLOY_SLEEVE, GRAPHENE_FOIL, NANITE_SEED;

    public static final java.util.List<RequestPart> ALL = java.util.List.of(values());
    private final Identifier key;
    RequestPart() { this(false); }
    RequestPart(boolean vanilla) {
        key = Identifier.fromNamespaceAndPath(vanilla ? "minecraft" : "quantumindustries", name().toLowerCase(Locale.ROOT));
    }
    public String id() { return key.toString(); }
    public Item item() { return BuiltInRegistries.ITEM.getValue(key); }
    public ItemStack icon() { return new ItemStack(item()); }
    public static RequestPart of(Item item) {
        if (item != net.minecraft.world.item.Items.AIR) for (var part : ALL) if (part.item() == item) return part;
        return null;
    }
    public static RequestPart read(String key) {
        for (var part : ALL) if (part.id().equals(key)) return part;
        return null;
    }
}
