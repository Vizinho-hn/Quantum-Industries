package br.com.quantumindustries.orders;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/** The controller either takes all cargo or leaves it on site. A reservation never copies the inputs. */
public interface WorkCell {
    Commission commission();
    default boolean reservedForDesk() { return commission() != null; }
    boolean completed();
    List<ItemStack> cargo();
    void release(Commission ticket, boolean transferred);
}
