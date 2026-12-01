package br.com.quantumindustries.engineering;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/** Reads the current RecipeManager so reloads cannot leave a stale index. */
public final class TechnologyRecipes {
    private TechnologyRecipes() {}

    public static List<RecipeDisplay> find(ServerLevel level, Identifier product) {
        var item = BuiltInRegistries.ITEM.getOptional(product).orElse(null);
        if (item == null) return List.of();
        var context = SlotDisplayContext.fromLevel(level);
        return level.getServer().getRecipeManager().getRecipes().stream()
                .flatMap(holder -> holder.value().display().stream())
                .filter(display -> (display instanceof ShapedCraftingRecipeDisplay
                        || display instanceof ShapelessCraftingRecipeDisplay || display instanceof FurnaceRecipeDisplay)
                        && display.isEnabled(level.enabledFeatures()))
                .filter(display -> display.result().resolveForStacks(context).stream().anyMatch(stack -> stack.is(item)))
                .distinct().limit(EngineeringProtocol.RecipePreview.MAX_DISPLAYS).toList();
    }
}
