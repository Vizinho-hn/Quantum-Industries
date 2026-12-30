package br.com.quantumindustries.item.personal;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public final class NaniteCapsule extends Item {
    public NaniteCapsule(Properties properties) { super(properties); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer user && !NaniteSwarm.load(user, hand)) return InteractionResult.FAIL;
        return InteractionResult.SUCCESS;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                          Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(NaniteSwarm.tr("install", NaniteSwarm.DOSE, NaniteSwarm.CAPACITY));
        lines.accept(NaniteSwarm.tr("controls", Component.keybind("key.quantumindustries.swarm")));
    }
}
