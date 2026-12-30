package br.com.quantumindustries.item;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

public final class WorkshopBlockItem extends BlockItem {
    private final String key;
    public WorkshopBlockItem(Block block, String id, Properties properties) {
        super(block, properties);
        key = "tooltip.quantumindustries." + id;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable(key + ".use"));
        tooltip.accept(Component.translatable(key + ".shift"));
        super.appendHoverText(stack, context, display, tooltip, flag);
    }
}
