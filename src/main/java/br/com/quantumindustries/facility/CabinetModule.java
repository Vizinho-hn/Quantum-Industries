package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;

/** Cartridges that fit the computing cabinet, one of each. */
public enum CabinetModule {
    OVERCLOCK(ModItems.OVERCLOCK_CARTRIDGE), AUTARCHY(ModItems.AUTARCHY_CARTRIDGE), FACTORY(ModItems.FACTORY_DISK);

    private final Supplier<? extends Item> item;
    CabinetModule(Supplier<? extends Item> item) { this.item = item; }
    public Item item() { return item.get(); }
}
