package br.com.quantumindustries.item.personal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.Equippable;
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
            toggle(server, player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }

    public static void toggle(net.minecraft.server.level.ServerPlayer player, ItemStack stack) {
        boolean enabled = !enabled(stack);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putBoolean("lamp", enabled));
        updateAppearance(stack);
        player.sendOverlayMessage(Component.translatable("message.quantumindustries.personal.lamp_" + (enabled ? "on" : "off")));
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.LEVER_CLICK,
                net.minecraft.sounds.SoundSource.PLAYERS, .25f, enabled ? 1.2f : .8f);
    }

    private static boolean enabled(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr("lamp", true);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                          Consumer<Component> output, TooltipFlag flag) {
        output.accept(Component.translatable("message.quantumindustries.personal.lamp_" + (enabled(stack) ? "on" : "off")));
        output.accept(Component.translatable("item.quantumindustries.mining_helmet.tooltip"));
    }

    private static void updateAppearance(ItemStack stack) {
        var equipment = stack.get(DataComponents.EQUIPPABLE);
        if (equipment != null && equipment.assetId().filter(key ->
                key.identifier().equals(Identifier.fromNamespaceAndPath("quantumindustries", "mining_helmet"))).isPresent()) {
            stack.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).build());
        }
        var model = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
        boolean off = !enabled(stack);
        if (Boolean.TRUE.equals(model.getBoolean(0)) == off) return;
        var flags = new ArrayList<>(model.flags());
        if (flags.isEmpty()) flags.add(off);
        else flags.set(0, off);
        stack.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(model.floats(), List.copyOf(flags), model.strings(), model.colors()));
    }

    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (!(entity instanceof Player player) || player.tickCount % 20 != 0) return;
        updateAppearance(stack);
        if (slot != EquipmentSlot.HEAD || !enabled(stack)) return;
        var effect = player.getEffect(MobEffects.NIGHT_VISION);
        if (effect == null || effect.getDuration() < 220 && effect.getAmplifier() == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
        }
    }
}
