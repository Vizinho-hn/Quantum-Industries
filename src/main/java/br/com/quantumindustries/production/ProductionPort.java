package br.com.quantumindustries.production;

import br.com.quantumindustries.logistics.ConnectionMode;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/** Item exchange for production machines. A preview or a capacity query never takes ownership. */
public interface ProductionPort {
    ConnectionMode itemMode(Direction face);
    boolean canSupply(ItemStack stack);
    boolean supply(ItemStack stack);
    ItemStack product();
    ItemStack takeProduct(int limit);
}
