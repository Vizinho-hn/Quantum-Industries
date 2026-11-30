package br.com.quantumindustries.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

final class PersonalToolModes {
    private PersonalToolModes() {}

    static boolean enabled(ItemStack stack, String key) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(key, false);
    }

    static void toggle(ServerPlayer player, ItemStack stack, String key, String off, String on) {
        boolean enabled = !enabled(stack, key);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putBoolean(key, enabled));
        feedback(player, enabled ? on : off);
    }

    static void feedback(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable("message.quantumindustries.personal." + key));
    }
}
