package br.com.quantumindustries.origin;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class StellarCompassItem extends Item {
    public StellarCompassItem(Properties properties) { super(properties); }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer user
                && !user.getCooldowns().isOnCooldown(context.getItemInHand())) {
            var pos = context.getClickedPos();
            boolean built = level.getBlockState(pos).getBlock() instanceof ObservatoryBlock;
            SkyArray.mark(level, built ? pos : pos.relative(context.getClickedFace()), user);
            user.getCooldowns().addCooldown(context.getItemInHand(), 12);
        }
        return InteractionResult.SUCCESS;
    }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer user)
            user.sendOverlayMessage(ObservatoryBlock.tr("compass"));
        return InteractionResult.SUCCESS;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(ObservatoryBlock.tr("compass"));
        tooltip.accept(ObservatoryBlock.tr("tool"));
    }
}
