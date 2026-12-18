package br.com.quantumindustries.matter;

import net.minecraft.world.item.ItemStack;

/** Seed the disposable showcase with a sealed cell without adding a creative-bank bypass to the mod. */
public final class BankSample {
    public static ItemStack inventory(int... counts) {
        var stock = new ElementStock();
        for (int i = 0; i < counts.length; i++) stock.restore(ElementStock.SYMBOLS.get(i), counts[i]);
        return ElementCellItem.sealed(stock);
    }
}
