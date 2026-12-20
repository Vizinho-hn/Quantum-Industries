package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

/** An optical lot identifies panels collected together. It gives no permissions on a station. */
public final class OrbitalPanel extends Item {
    public OrbitalPanel(Properties properties) { super(properties); }

    public static int lot(ItemStack panel) {
        if (!panel.is(ModItems.CALIBRATED_PANEL.get())) return 0;
        return Math.max(0, panel.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getIntOr("optical_lot", 0));
    }

    static ItemStack stamp(int number, int count) {
        var stack = new ItemStack(ModItems.CALIBRATED_PANEL.get(), count);
        var tag = new CompoundTag();
        tag.putInt("optical_lot", number);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        return stack;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                           Consumer<Component> lines, TooltipFlag flag) {
        if (lot(stack) > 0) lines.accept(Facility.tr("optics.lot", lot(stack)));
        lines.accept(Facility.tr("optics.use"));
    }
}
