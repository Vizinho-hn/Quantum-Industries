package br.com.quantumindustries.item;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.energy.PortableCharging;
import br.com.quantumindustries.energy.VoltaicCharge;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class VoltaicPileItem extends BlockItem {
    private static final String TEXT = "tooltip.quantumindustries.voltaic_pile.";

    public VoltaicPileItem(Block block, Properties properties) {
        super(block, properties.stacksTo(1));
    }

    public static int storedEnergy(ItemStack stack) {
        return VoltaicCharge.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getIntOr(VoltaicCharge.STORAGE_KEY, 0));
    }

    public static ItemStack withEnergy(int energy) {
        if (energy <= 0) return new ItemStack(ModItems.DEPLETED_VOLTAIC_PILE.get());
        var stack = new ItemStack(ModItems.VOLTAIC_PILE.get());
        setEnergy(stack, energy);
        return stack;
    }

    public static DataComponentPatch fullChargeComponents() {
        var tag = new CompoundTag();
        tag.putInt(VoltaicCharge.STORAGE_KEY, VoltaicCharge.CAPACITY);
        return DataComponentPatch.builder()
                .set(DataComponents.CUSTOM_DATA, CustomData.of(tag))
                .set(DataComponents.CUSTOM_MODEL_DATA, chargeModel(VoltaicCharge.CAPACITY))
                .build();
    }

    private static void setEnergy(ItemStack stack, int energy) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putInt(VoltaicCharge.STORAGE_KEY, VoltaicCharge.clamp(energy)));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, chargeModel(energy));
    }

    private static CustomModelData chargeModel(int energy) {
        return new CustomModelData(List.of((float) VoltaicCharge.stage(energy)), List.of(), List.of(), List.of());
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return player.isShiftKeyDown() ? charge(player, hand) : super.use(level, player, hand);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) return charge(player, context.getHand());
        return super.useOn(context);
    }

    private InteractionResult charge(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        var stack = player.getItemInHand(hand);
        int energy = storedEnergy(stack);
        if (energy == 0) {
            replaceSpent(player, hand, stack);
            serverPlayer.sendOverlayMessage(Component.translatable(TEXT + "depleted"));
            return InteractionResult.SUCCESS;
        }

        var result = PortableCharging.charge(serverPlayer, energy);
        if (result.energy() > 0) {
            int remaining = energy - result.energy();
            if (remaining == 0) replaceSpent(player, hand, stack);
            else setEnergy(stack, remaining);
            player.getInventory().setChanged();
            player.playSound(SoundEvents.COPPER_BULB_TURN_ON, 0.45F, 1.1F);
            serverPlayer.sendOverlayMessage(Component.translatable(
                    TEXT + (remaining == 0 ? "transferred_depleted" : "transferred"),
                    result.energy(), result.equipment()));
        } else {
            String message = !result.compatible() ? "no_equipment" : result.needsEnergy() ? "blocked" : "full";
            serverPlayer.sendOverlayMessage(Component.translatable(TEXT + message));
        }
        return InteractionResult.SUCCESS;
    }

    private static void replaceSpent(Player player, InteractionHand hand, ItemStack stack) {
        // Pre-update stacks may still contain multiple empty units.
        if (stack.getCount() == 1) player.setItemInHand(hand, withEnergy(0));
        else {
            stack.shrink(1);
            player.getInventory().placeItemBackInInventory(withEnergy(0));
        }
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }

    @Override public int getBarWidth(ItemStack stack) {
        return Math.round(13F * storedEnergy(stack) / VoltaicCharge.CAPACITY);
    }

    @Override public int getBarColor(ItemStack stack) {
        return storedEnergy(stack) > VoltaicCharge.CAPACITY / 2 ? 0x75B378 : 0xD69B58;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        int energy = storedEnergy(stack);
        tooltip.accept(Component.translatable(TEXT + "era"));
        tooltip.accept(Component.translatable(TEXT + "energy", energy, VoltaicCharge.CAPACITY, VoltaicCharge.percent(energy)));
        tooltip.accept(Component.translatable(TEXT + "primary"));
        tooltip.accept(Component.translatable(TEXT + "place"));
        tooltip.accept(Component.translatable(TEXT + "charge"));
        tooltip.accept(Component.translatable(TEXT + "science"));
        super.appendHoverText(stack, context, display, tooltip, flag);
    }
}
