package br.com.quantumindustries.research;

public final class MaterialPropertyEffectsCheck {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        check(MaterialPropertyEffects.hotWorkTicks(40) == 460, "copper thermal stability maps to 460 ticks");
        check(MaterialPropertyEffects.hotWorkTicks(70) == 580, "steel thermal stability maps to 580 ticks");
        check(MaterialPropertyEffects.hotWorkTicks(85) > MaterialPropertyEffects.hotWorkTicks(40),
                "more stable material remains workable longer");
        check(MaterialPropertyEffects.impactChargeCost(1.5f, 85) == 1, "stone costs one spring charge");
        check(MaterialPropertyEffects.impactChargeCost(50f, 85) == 8, "obsidian costs eight spring charges");
        check(MaterialPropertyEffects.impactChargeCost(50f, 50) > MaterialPropertyEffects.impactChargeCost(50f, 85),
                "harder tool steel spends less spring charge");
        check(MaterialPropertyEffects.impactSpeedMultiplier(12, 12) == 1.75f,
                "full impact-pickaxe charge gives the full boost");
        check(MaterialPropertyEffects.impactSpeedMultiplier(1, 12) == 1.0625f,
                "one impact-pickaxe charge gives a proportional boost");
        check(MaterialPropertyEffects.impactSpeedMultiplier(0, 12) == 1.0f,
                "empty impact-pickaxe charge gives no boost");
        check(MaterialPropertyEffects.impactChargeCost(Float.POSITIVE_INFINITY, 85) == 1,
                "unbreakable targets do not drain the spring");
        System.out.println("Material property effect checks passed");
    }
}
