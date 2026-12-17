package br.com.quantumindustries.production;

import br.com.quantumindustries.ModItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The same batches are used by the mill, automation and the recipe viewer. */
public record Millwork(boolean press, ItemLike input, int amount, ItemLike output, int yield) {
    public static final List<Millwork> BATCHES = List.of(
            new Millwork(false, Items.WHEAT, 1, ModItems.FLOUR, 2),
            new Millwork(false, Items.BONE, 1, Items.BONE_MEAL, 4),
            new Millwork(false, Items.QUARTZ, 1, ModItems.QUARTZ_GRIT, 1),
            new Millwork(false, Items.PUMPKIN_SEEDS, 1, ModItems.OILSEED_MEAL, 1),
            new Millwork(false, Items.MELON_SEEDS, 1, ModItems.OILSEED_MEAL, 1),
            new Millwork(false, Items.SUNFLOWER, 1, ModItems.OILSEED_MEAL, 2),
            new Millwork(true, ModItems.OILSEED_MEAL, 3, ModItems.PLANT_GREASE, 1),
            new Millwork(true, ModItems.WOOD_PULP, 2, ModItems.FIBER_FILTER, 1),
            new Millwork(true, Items.PAPER, 3, ModItems.FIBER_FILTER, 1),
            new Millwork(true, Items.SUGAR_CANE, 3, Items.PAPER, 4));

    public static Millwork find(boolean press, ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (var batch : BATCHES)
            if (batch.press == press && stack.is(batch.input.asItem())) return batch;
        return null;
    }

    public ItemStack result() { return new ItemStack(output, yield); }
}
