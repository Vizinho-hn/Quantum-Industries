package br.com.quantumindustries.research;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.assay.AssayCatalog;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Shared reference properties. Physical values and game indices have separate units and sources. */
public final class MaterialPropertyCatalog {
    private MaterialPropertyCatalog() {}

    public record Properties(String id, double physicalResistivityMicroOhmMeter,
                             int gameConductivityIndex, int hardnessIndex,
                             int thermalStabilityIndex, String source) {
        public boolean hasPhysicalResistivity() { return Double.isFinite(physicalResistivityMicroOhmMeter); }
        public boolean hasGameConductivity() { return gameConductivityIndex >= 0; }
        public boolean hasHardness() { return hardnessIndex >= 0; }
        public boolean hasThermalStability() { return thermalStabilityIndex >= 0; }
    }

    private static final List<Properties> PROPERTIES = List.of(
            new Properties("copper", 0.0172, 100, 25, 40,
                    "Kanthal Cuprothal CL handbook, 20 °C, https://www.kanthal.com/globalassets/kanthal-global/downloads/thermocouple-handbook-2026-04-07.pdf#page=14"),
            new Properties("iron", Double.NaN, 17, 60, 60, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("gold", Double.NaN, 75, 15, 45, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("tin", Double.NaN, 15, 12, 25, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("zinc", Double.NaN, 28, 25, 30, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("lead", Double.NaN, 8, 8, 20, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("nickel", Double.NaN, 24, 55, 65, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("silver", Double.NaN, 100, 20, 40, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("bronze", Double.NaN, 15, 65, 65, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("brass", Double.NaN, 28, 45, 50, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("steel", Double.NaN, 10, 85, 70, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("invar", Double.NaN, 3, 55, 100, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("electrum", Double.NaN, 55, 25, 45, "Gameplay indices, relative scale from InstrumentalAnalysis"),
            new Properties("constantan", 0.490, 4, 50, 85,
                    "Kanthal Cuprothal CL handbook, 20 °C, https://www.kanthal.com/globalassets/kanthal-global/downloads/thermocouple-handbook-2026-04-07.pdf#page=14"),
            new Properties("aluminum", Double.NaN, -1, -1, -1, "Unknown physical reference value")
    );

    public static List<Properties> all() { return PROPERTIES; }

    public static Properties properties(AssayCatalog.Material material) {
        return material == null ? null : properties(material.id());
    }

    public static Properties properties(String id) {
        if (id == null) return null;
        return PROPERTIES.stream().filter(properties -> properties.id().equals(id)).findFirst().orElse(null);
    }

    /** Physical resistance in mΩ for a homogeneous wire with length in mm and area in mm². */
    public static int resistanceMilliOhms(String id, double lengthMm, double crossSectionMm2) {
        Properties profile = properties(id);
        if (profile == null || !profile.hasPhysicalResistivity() || !Double.isFinite(lengthMm) || lengthMm <= 0
                || !Double.isFinite(crossSectionMm2) || crossSectionMm2 <= 0) {
            throw new IllegalArgumentException("Material or wire geometry is unknown");
        }
        long rounded = Math.round(profile.physicalResistivityMicroOhmMeter() * lengthMm / crossSectionMm2);
        if (rounded > Integer.MAX_VALUE) throw new IllegalArgumentException("Wire resistance exceeds the solver range");
        return Math.max(1, (int) rounded);
    }

    public record CircuitReading(double voltageMv, double currentMa, double powerMilliWatt) {}

    /** Ideal fixed-voltage comparison. It reports load effect before source limits are applied. */
    public static CircuitReading fixedVoltage(String id, int voltageMv, double lengthMm, double areaMm2) {
        if (voltageMv < 0) throw new IllegalArgumentException("Invalid voltage");
        double resistanceOhm = resistanceMilliOhms(id, lengthMm, areaMm2) / 1000.0;
        double currentMa = voltageMv / resistanceOhm;
        return new CircuitReading(voltageMv, currentMa, voltageMv * currentMa / 1000.0);
    }

    /** Ideal fixed-current comparison, with the resulting terminal voltage and dissipated power. */
    public static CircuitReading fixedCurrent(String id, int currentMa, double lengthMm, double areaMm2) {
        if (currentMa < 0) throw new IllegalArgumentException("Invalid current");
        double resistanceOhm = resistanceMilliOhms(id, lengthMm, areaMm2) / 1000.0;
        double voltageMv = currentMa * resistanceOhm;
        return new CircuitReading(voltageMv, currentMa, voltageMv * currentMa / 1000.0);
    }

    /** Resolves the material forms the game already uses, including raw ore and dust variants. */
    public static Properties forStack(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.is(Items.COPPER_INGOT) || stack.is(Items.RAW_COPPER)) return properties("copper");
        if (stack.is(Items.IRON_INGOT) || stack.is(Items.RAW_IRON)) return properties("iron");
        if (stack.is(Items.GOLD_INGOT) || stack.is(Items.RAW_GOLD)) return properties("gold");
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) return null;
        if (stack.is(ModItems.COPPER_WIRE.get()) || stack.is(ModItems.COPPER_COIL.get())
                || stack.is(ModItems.COPPER_SHEET.get())) return properties("copper");
        if (stack.is(ModItems.CONSTANTAN_WIRE.get()) || stack.is(ModItems.CONSTANTAN_COIL.get())) {
            return properties("constantan");
        }
        if (stack.is(ModItems.GOLD_WIRE.get())) return properties("gold");
        if (stack.is(ModItems.ELECTRUM_WIRE.get())) return properties("electrum");
        if (stack.is(ModItems.ALUMINUM_HEATSINK.get())) return properties("aluminum");
        for (Properties profile : PROPERTIES) {
            var ingot = ModItems.INGOTS.get(profile.id());
            var alloy = ModItems.ALLOY_INGOTS.get(profile.id());
            var dust = ModItems.METAL_DUSTS.get(profile.id());
            var raw = ModItems.RAW_MATERIALS.get(profile.id());
            var sheet = ModItems.ALLOY_SHEETS.get(profile.id());
            if ((ingot != null && stack.is(ingot.get())) || (alloy != null && stack.is(alloy.get()))
                    || (dust != null && stack.is(dust.get())) || (raw != null && stack.is(raw.get()))
                    || (sheet != null && stack.is(sheet.get()))) return profile;
        }
        return null;
    }
}
