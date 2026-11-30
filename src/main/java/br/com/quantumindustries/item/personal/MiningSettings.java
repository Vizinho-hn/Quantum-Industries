package br.com.quantumindustries.item.personal;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

final class MiningSettings {
    static boolean enabled(ItemStack stack, String key) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(key, false);
    }

    static int charge(ItemStack stack, int maximum) {
        int charge = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("qi_spring_charge", 0);
        return Math.clamp(charge, 0, maximum);
    }

    static void setEnabled(ItemStack stack, String key, boolean enabled) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(key, enabled));
    }

    static void setCharge(ItemStack stack, int charge) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("qi_spring_charge", charge));
    }

    private MiningSettings() {}
}

