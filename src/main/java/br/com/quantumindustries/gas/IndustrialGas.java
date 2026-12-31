package br.com.quantumindustries.gas;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Gas identity is separate from NeoForge liquid resources. */
public enum IndustrialGas {
    STEAM("steam", 100, 400),
    NITROGEN("nitrogen", -196, 320),
    OXYGEN("oxygen", 20, 300),
    HYDROGEN("hydrogen", 20, 340);

    public final Identifier id;
    public final int temperatureC;
    public final int nominalKpa;

    IndustrialGas(String path, int temperatureC, int nominalKpa) {
        this.id = Identifier.fromNamespaceAndPath("quantumindustries", path);
        this.temperatureC = temperatureC;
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

    public static IndustrialGas byId(String id) {
        for (var gas : values()) if (gas.id.toString().equals(id)) return gas;
        return null;
    }
}
