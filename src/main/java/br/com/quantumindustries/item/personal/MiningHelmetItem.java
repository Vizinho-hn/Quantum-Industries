package br.com.quantumindustries.item.personal;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public final class MiningHelmetItem extends Item {
    public MiningHelmetItem(Properties properties) { super(properties); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return super.use(level, player, hand);
        if (player instanceof net.minecraft.server.level.ServerPlayer server) {
            ItemStack stack = player.getItemInHand(hand);
            boolean enabled = !enabled(stack);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putBoolean("lamp", enabled));
            server.sendOverlayMessage(Component.translatable("message.quantumindustries.personal.lamp_" + (enabled ? "on" : "off")));
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean enabled(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr("lamp", true);
    }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (slot != EquipmentSlot.HEAD || !(entity instanceof Player player) || player.tickCount % 20 != 0 || !enabled(stack)) return;
        var effect = player.getEffect(MobEffects.NIGHT_VISION);
        if (effect == null || effect.getDuration() < 220 && effect.getAmplifier() == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
        }
    }
}
