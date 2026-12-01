package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.world.prospecting.ReserveIndex;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public final class ProspectingCompassItem extends Item {
    private static final String[] MINERALS = {"coal", "copper", "iron", "tin", "zinc"};
    private static final String LABEL = "item.quantumindustries.prospecting_compass.";
    private static final long PERIOD = 40;

    public ProspectingCompassItem(Properties properties) { super(properties.stacksTo(1)); }

    public static CompoundTag reading(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static int selected(CompoundTag data) {
        return Math.floorMod(data.getIntOr("mineral", 0), MINERALS.length);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer explorer) {
            var stack = player.getItemInHand(hand);
            if (explorer.getCooldowns().isOnCooldown(stack)) return InteractionResult.PASS;
            var data = reading(stack);
            if (explorer.isShiftKeyDown()) {
                data.putInt("mineral", (selected(data) + 1) % MINERALS.length);
                data.remove("bearing");
            }
            int strength = refresh(server, explorer, stack, data);
            explorer.sendOverlayMessage(Component.translatable(LABEL + "signal", mineral(data),
                    Component.translatable(LABEL + "strength." + strength)));
            explorer.getCooldowns().addCooldown(stack, 10);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (!(entity instanceof ServerPlayer player) || (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND)
                || Math.floorMod(level.getGameTime() + player.getId(), PERIOD) != 0) return;
        refresh(level, player, stack, reading(stack));
    }

    private static int refresh(ServerLevel level, ServerPlayer player, ItemStack stack, CompoundTag data) {
        var signal = ReserveIndex.survey(level, player.getX(), player.getZ(), MINERALS[selected(data)],
                br.com.quantumindustries.world.prospecting.ProspectingConfig.RANGE.get(), data.getIntOr("bearing", -1));
        if (signal.strength() == 0) data.remove("bearing");
        else data.putInt("bearing", signal.bearing());
        data.putInt("strength", signal.strength());
        CustomData.set(DataComponents.CUSTOM_DATA, stack, data);
        return signal.strength();
    }

    private static Component mineral(CompoundTag data) {
        return Component.translatable(LABEL + "mineral." + MINERALS[selected(data)]);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        var data = reading(stack);
        tooltip.accept(Component.translatable(LABEL + "selected", mineral(data)));
        tooltip.accept(Component.translatable(LABEL + "strength." + data.getIntOr("strength", 0)));
        tooltip.accept(Component.translatable(LABEL + "controls"));
    }
}
