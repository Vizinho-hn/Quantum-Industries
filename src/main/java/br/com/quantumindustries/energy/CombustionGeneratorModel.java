package br.com.quantumindustries.energy;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Deterministic thermal/electrical model for the Era II Combustion Generator.
 * Supports solid furnace fuels (12 FE/t), molten lava (16 FE/t, 1 mB per 2 ticks),
 * and dual-fuel co-firing (24 FE/t) with realistic warm-up/cool-down curves.
 */
public final class CombustionGeneratorModel {
    public static final int CAPACITY = 2400;
    public static final int TRANSFER = 32;
    public static final int LAVA_CAPACITY = 4000;
    public static final int LAVA_BUCKET_MB = 1000;

    public static final int SOLID_FE_PER_TICK = 12;
    public static final int LAVA_FE_PER_TICK = 16;
    public static final int DUAL_FE_PER_TICK = 24;
    public static final int LAVA_TICKS_PER_MB = 2;

    public static final int AMBIENT_C = 20;
    public static final int SOLID_TARGET_C = 640;
    public static final int LAVA_TARGET_C = 860;
    public static final int DUAL_TARGET_C = 935;
    public static final int MAX_TEMP_C = 980;

    public static final int SOLID_EFFICIENCY_BP = 8650;
    public static final int LAVA_EFFICIENCY_BP = 9250;
    public static final int DUAL_EFFICIENCY_BP = 9680;

    private CombustionGeneratorModel() {}

    /** Burn duration in ticks for accepted solid fuels; returns 0 if not a solid fuel. */
    public static int solidBurnTicks(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.is(Items.COAL_BLOCK)) return 16000;
        if (stack.is(Items.BLAZE_ROD)) return 2400;
        if (stack.is(Items.DRIED_KELP_BLOCK)) return 4000;
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(ItemTags.COALS)) return 1600;
        if (stack.is(ItemTags.LOGS_THAT_BURN) || stack.is(ItemTags.PLANKS)) return 300;
        if (stack.is(ItemTags.WOODEN_SLABS)) return 150;
        if (stack.is(Items.BAMBOO_BLOCK) || stack.is(Items.STRIPPED_BAMBOO_BLOCK)) return 300;
        if (stack.is(Items.STICK) || stack.is(Items.BAMBOO) || stack.is(ItemTags.SAPLINGS)) return 100;
        return 0;
    }

    public static boolean isSolidFuel(ItemStack stack) {
        return solidBurnTicks(stack) > 0;
    }

    public static boolean isLavaContainer(ItemStack stack) {
        return !stack.isEmpty() && stack.is(Items.LAVA_BUCKET);
    }

    public static int generationPerTick(boolean solidActive, boolean lavaActive) {
        if (solidActive && lavaActive) return DUAL_FE_PER_TICK;
        if (lavaActive) return LAVA_FE_PER_TICK;
        if (solidActive) return SOLID_FE_PER_TICK;
        return 0;
    }

    public static int targetTemperatureC(boolean solidActive, boolean lavaActive, int ambientC) {
        if (solidActive && lavaActive) return DUAL_TARGET_C;
        if (lavaActive) return LAVA_TARGET_C;
        if (solidActive) return SOLID_TARGET_C;
        return Math.max(AMBIENT_C, ambientC);
    }

    public static int stepTemperatureC(int currentC, int targetC) {
        if (currentC == targetC) return currentC;
        if (currentC < targetC) {
            int delta = Math.max(2, (targetC - currentC) / 18);
            return Math.min(targetC, currentC + delta);
        }
        int delta = Math.max(1, (currentC - targetC) / 28);
        return Math.max(targetC, currentC - delta);
    }

    /** Efficiency in basis points (0..10000), scaled smoothly as chamber approaches operating temp. */
    public static int efficiencyBasisPoints(boolean solidActive, boolean lavaActive, int tempC) {
        if (!solidActive && !lavaActive) return 0;
        int peak = solidActive && lavaActive ? DUAL_EFFICIENCY_BP
                : lavaActive ? LAVA_EFFICIENCY_BP : SOLID_EFFICIENCY_BP;
        int target = targetTemperatureC(solidActive, lavaActive, AMBIENT_C);
        int span = Math.max(1, target - AMBIENT_C);
        double warmup = Math.clamp((double) (tempC - AMBIENT_C) / span, 0.0, 1.0);
        // 75% base efficiency immediately on ignition, ramping to full peak at operating temperature.
        return Math.clamp((int) Math.round(peak * (0.75 + 0.25 * warmup)), 0, 10000);
    }

    /** Nominal thermal input (TU/t) corresponding to current generation and efficiency. */
    public static int thermalInputTu(int generatedFe, int efficiencyBp) {
        if (generatedFe <= 0 || efficiencyBp <= 0) return 0;
        return Math.max(generatedFe, (int) Math.round(generatedFe * 10000.0 / efficiencyBp));
    }
}
