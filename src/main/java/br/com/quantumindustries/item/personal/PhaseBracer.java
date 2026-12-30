package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.relay.ArrivalArchive;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.item.personal.PhaseDrive.tr;

/** A reusable intermediate step between an enderin vial and the orbital suit. */
public final class PhaseBracer extends Item {
    public PhaseBracer(Properties properties) { super(properties.stacksTo(1)); }

    @Override public InteractionResult useOn(UseOnContext context) {
        var pos = context.getClickedPos();
        if (!context.getLevel().getBlockState(pos).is(Blocks.LODESTONE)) return InteractionResult.PASS;
        if (!(context.getPlayer() instanceof ServerPlayer player)
                || !(context.getLevel() instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        var held = context.getItemInHand();
        if (!held.is(this) || !PhaseDrive.available(player) || player.level() != server
                || player.distanceToSqr(pos.getCenter()) > 64 || !server.getWorldBorder().isWithinBounds(pos)
                || !server.mayInteract(player, pos)) return InteractionResult.FAIL;
        var tag = PhaseDrive.tag(held);
        tag.putString("operator", player.getUUID().toString());
        tag.putString("world", ArrivalArchive.get(server).first().world().toString());
        tag.putString("dimension", server.dimension().identifier().toString());
        tag.putLong("lodestone", pos.asLong());
        CustomData.set(DataComponents.CUSTOM_DATA, held, tag);
        player.sendOverlayMessage(tr("stone", pos.toShortString()));
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer operator) {
            if (!PhaseDrive.available(operator)) return InteractionResult.FAIL;
            var other = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
            if (player.isShiftKeyDown() && other.is(ModItems.ENDERIN_VIAL.get()))
                PhaseDrive.refill(operator, player.getItemInHand(hand), other);
            else PhaseDrive.jump(operator, operator.isShiftKeyDown());
        }
        return InteractionResult.SUCCESS;
    }
    @Override public boolean isBarVisible(ItemStack stack) { return PhaseDrive.charge(stack) < PhaseDrive.BRACER; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * PhaseDrive.charge(stack) / PhaseDrive.BRACER); }
    @Override public int getBarColor(ItemStack stack) { return 0x58e9dc; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                           Consumer<Component> lines, TooltipFlag flag) {
        PhaseDrive.describe(stack, lines);
        var tag = PhaseDrive.tag(stack);
        if (tag.contains("lodestone")) lines.accept(tr("stone", BlockPos.of(tag.getLongOr("lodestone", 0)).toShortString()));
        lines.accept(tr("guide"));
        lines.accept(tr("refill"));
    }
}
