package br.com.quantumindustries.production;

import br.com.quantumindustries.logistics.ConnectionMode;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/** Item exchange for production machines. A preview or a capacity query never takes ownership. */
public interface ProductionPort {
    ConnectionMode itemMode(Direction face);
    boolean canSupply(ItemStack stack);
    boolean supply(ItemStack stack);
    ItemStack product();
    ItemStack takeProduct(int limit);

    default ItemStack takeMatching(int limit, Predicate<ItemStack> accepted) {
        ItemStack stack = product();
        if (limit < 1 || stack.isEmpty() || !accepted.test(stack.copyWithCount(Math.min(limit, stack.getCount()))))
            return ItemStack.EMPTY;
        return takeProduct(limit);
    }
}
