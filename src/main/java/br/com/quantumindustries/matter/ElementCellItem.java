package br.com.quantumindustries.matter;

import br.com.quantumindustries.ModItems;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

/** A sealed, non-stackable snapshot of recovered material for moving the bank. */
public final class ElementCellItem extends Item {
    public ElementCellItem(Properties properties) { super(properties.stacksTo(1)); }

    static ItemStack sealed(ElementStock stock) {
        CompoundTag entries = new CompoundTag();
        for (String key : ElementStock.SYMBOLS) {
            int n = stock.get(key);
            if (n > 0) entries.putInt(key, n);
        }
        if (entries.isEmpty()) return ItemStack.EMPTY;
        CompoundTag tag = new CompoundTag();
        tag.put("elements_v1", entries);
        var result = new ItemStack(ModItems.ELEMENT_CELL.get());
        CustomData.set(DataComponents.CUSTOM_DATA, result, tag);
        return result;
    }

    static Map<String, Integer> contents(ItemStack stack) {
        if (!stack.is(ModItems.ELEMENT_CELL.get()) || stack.getCount() != 1) return Map.of();
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var entries = tag.getCompound("elements_v1").orElse(null);
        if (entries == null) return Map.of();
        var counts = new LinkedHashMap<String, Integer>();
        for (String key : entries.keySet()) {
            int amount = entries.getIntOr(key, 0);
            if (!ElementStock.SYMBOLS.contains(key) || amount < 1 || amount > ElementStock.LIMIT) return Map.of();
            counts.put(key, amount);
        }
        return Map.copyOf(counts);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        var elements = contents(stack);
        for (String key : ElementStock.SYMBOLS)
            if (elements.containsKey(key)) tooltip.accept(Component.literal(key + " × " + elements.get(key)));
        tooltip.accept(Component.translatable("gui.quantumindustries.bank." + (elements.isEmpty() ? "invalid" : "restore")));
    }
}
