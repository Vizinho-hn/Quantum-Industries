package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The refrigerator is hung from the ceiling in this order. */
public enum CabinetPart {
    MOUNT, STAGES, RISERS, COIL, CHIP;

    public static final int COUNT = values().length;

    public Item item() {
        return switch (this) {
            case MOUNT -> ModItems.CRYOSTAT_MOUNT.get();
            case STAGES -> ModItems.CRYOSTAT_STAGES.get();
            case RISERS -> ModItems.NITROGEN_RISERS.get();
            case COIL -> ModItems.CRYOSTAT_COIL.get();
            case CHIP -> ModItems.QUANTUM_CHIP.get();
        };
    }

    public static CabinetPart of(ItemStack stack) {
        for (var part : values()) if (stack.is(part.item())) return part;
        return stack.is(ModItems.SUPERCONDUCTING_COIL.get()) ? COIL : null;
    }

    public Component title() { return new ItemStack(item()).getHoverName(); }
    public String id() { return name().toLowerCase(Locale.ROOT); }
}
