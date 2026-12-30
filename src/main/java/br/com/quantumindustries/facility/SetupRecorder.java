package br.com.quantumindustries.facility;

import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** Copy an operating point only. No locations, ownership, inventory or stored energy travel with it. */
public final class SetupRecorder extends Item {
    public SetupRecorder(Properties properties) { super(properties.stacksTo(1)); }

    private static Component msg(String key, Object... args) { return Facility.tr("recorder." + key, args); }
    private static CompoundTag read(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof Facility machine)
                || !(machine instanceof OperatingCurve.Instrument instrument)) return InteractionResult.PASS;
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer user) || !machine.canUse(user)) return InteractionResult.FAIL;
        var held = context.getItemInHand();
        var tag = read(held);
        if (user.isShiftKeyDown()) {
            tag.putString("station", machine.id());
            tag.putInt("setting", machine.mode());
            tag.putBoolean("cooling", instrument.coolingEnabled());
            CustomData.set(DataComponents.CUSTOM_DATA, held, tag);
            user.sendOverlayMessage(msg("saved", machine.statusTitle(), instrument.curve().reading()));
        } else {
            int mode = tag.getIntOr("setting", -1);
            if (!tag.getStringOr("station", "").equals(machine.id()) || mode < 0 || mode >= machine.settings()) {
                user.sendOverlayMessage(msg("match"));
                return InteractionResult.FAIL;
            }
            if (!machine.configure(user, mode)) return InteractionResult.FAIL;
            if (instrument.adjustableCooling() && tag.getBooleanOr("cooling", true) != instrument.coolingEnabled()
                    && !machine.configure(user, machine.settings())) return InteractionResult.FAIL;
            user.sendOverlayMessage(msg("applied", instrument.curve().reading(), instrument.curve().percent()));
        }
        return InteractionResult.SUCCESS;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                           Consumer<Component> lines, TooltipFlag flag) {
        var tag = read(stack);
        var type = tag.getStringOr("station", "");
        if (!type.isBlank()) lines.accept(msg("profile", Component.translatable("block.quantumindustries." + type),
                tag.getIntOr("setting", 0) + 1));
        lines.accept(msg("write"));
        lines.accept(msg("read"));
    }
}
