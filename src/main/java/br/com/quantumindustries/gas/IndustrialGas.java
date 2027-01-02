package br.com.quantumindustries.gas;

import br.com.quantumindustries.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Gas identity is separate from NeoForge liquid resources. */
public enum IndustrialGas {
    STEAM("steam", 100, 0xFFE6EEF2, 400),
    NITROGEN("nitrogen", -196, 0xFF7CA7D6, 320),
    OXYGEN("oxygen", 20, 0xFF66C7C4, 300),
    DEUTERIUM("deuterium", 20, 0xFFE0B45A, 320),
    HELIUM3("helium3", 20, 0xFFA28AD6, 320),
    HELIUM4("helium4", 20, 0xFF9AC2A8, 320),
    AIR("air", 20, 0xFFC5E3ED, 300),
    HYDROGEN("hydrogen", 20, 0xFFE8C8A0, 340);

    public static final int CYLINDER_VOLUME = 1000;

    public final Identifier id;
    public final int temperatureC;
    public final int color;
    public final int nominalKpa;

    IndustrialGas(String path, int temperatureC, int color, int nominalKpa) {
        this.id = Identifier.fromNamespaceAndPath("quantumindustries", path);
        this.temperatureC = temperatureC;
        this.color = color;
        this.nominalKpa = nominalKpa;
    }

    public Component displayName() {
        return Component.translatable("gas.quantumindustries." + id.getPath());
    }

    /** Gameplay pressure, calibrated to 400 kPa at 100 C for steam and nominalKpa for industrial gases. */
    public int pressureKpa(int amount, int capacity) {
        if (this == STEAM) {
            return (int) Math.round((amount / (double) capacity) * 400.0
                    * (temperatureC + 273.15) / 373.15);
        }
        return (int) Math.round((amount / (double) capacity) * nominalKpa);
    }

    /** Tint used behind the glass sight of a gas duct. Higher pressure looks brighter. */
    public int pipeColor(int amount, int capacity) {
        if (this == STEAM) {
            int tone = 190 + 63 * amount / Math.max(1, capacity);
            return 0xff000000 | (tone - 4) << 16 | tone << 8 | (tone + 2);
        }
        float ratio = Math.clamp(amount / (float) Math.max(1, capacity), 0f, 1f);
        float scale = 0.78f + 0.22f * ratio;
        int r = Math.min(255, Math.round(((color >> 16) & 0xff) * scale));
        int g = Math.min(255, Math.round(((color >> 8) & 0xff) * scale));
        int b = Math.min(255, Math.round((color & 0xff) * scale));
        return 0xff000000 | (r << 16) | (g << 8) | b;
    }

    /** Returns the filled cylinder item for this gas, or null for steam. */
    public Item cylinderItem() {
        return switch (this) {
            case STEAM -> null;
            case NITROGEN -> ModItems.NITROGEN_CYLINDER.get();
            case OXYGEN -> ModItems.OXYGEN_CYLINDER.get();
            case DEUTERIUM -> ModItems.DEUTERIUM_CYLINDER.get();
            case HELIUM3 -> ModItems.HELIUM3_CYLINDER.get();
            case HELIUM4 -> ModItems.HELIUM4_CYLINDER.get();
            case AIR -> ModItems.COMPRESSED_AIR.get();
            case HYDROGEN -> null;
        };
    }

    public static IndustrialGas fromCylinder(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.is(ModItems.NITROGEN_CYLINDER.get())) return NITROGEN;
        if (stack.is(ModItems.OXYGEN_CYLINDER.get())) return OXYGEN;
        if (stack.is(ModItems.DEUTERIUM_CYLINDER.get())) return DEUTERIUM;
        if (stack.is(ModItems.HELIUM3_CYLINDER.get())) return HELIUM3;
        if (stack.is(ModItems.HELIUM4_CYLINDER.get())) return HELIUM4;
        if (stack.is(ModItems.COMPRESSED_AIR.get())) return AIR;
        return null;
    }

    public static IndustrialGas byId(String id) {
        for (var gas : values()) if (gas.id.toString().equals(id)) return gas;
        return null;
    }
}
