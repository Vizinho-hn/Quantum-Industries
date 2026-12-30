package br.com.quantumindustries.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplay;

/** A grid and advertised output for indexing. Never call a modded recipe with a fictitious empty input. */
public record GridSample(int width, int height, List<Optional<Ingredient>> cells, ItemStack output) {
    public record Entry(RecipeHolder<CraftingRecipe> holder, GridSample sample) {}
    private static RecipeMap source;
    private static List<Entry> entries;

    /** The server shares one read-only list between the bank, terminal and production lines until /reload. */
    public static List<Entry> all(RecipeMap recipes) {
        if (source != recipes) {
            var list = new ArrayList<Entry>();
            for (var holder : recipes.byType(RecipeType.CRAFTING)) {
                try {
                    var sample = of(holder.value());
                    if (sample != null) list.add(new Entry(holder, sample));
                } catch (RuntimeException ex) {
                    // A broken optional display must not stop the server from loading the world.
                    br.com.quantumindustries.QuantumIndustries.LOGGER.warn(
                            "Skipping unsupported grid display for {}", holder.id().identifier(), ex);
                }
            }
            entries = List.copyOf(list);
            source = recipes;
        }
        return entries;
    }

    public static GridSample of(CraftingRecipe recipe) {
        if (recipe.isSpecial()) return null;
        int width, height;
        var cells = new ArrayList<Optional<Ingredient>>();
        if (recipe instanceof ShapedRecipe shaped) {
            width = shaped.getWidth();
            height = shaped.getHeight();
            if (width < 1 || height < 1 || width > 3 || height > 3) return null;
            cells.addAll(shaped.getIngredients());
            if (cells.size() != width * height) return null;
        } else if (recipe instanceof ShapelessRecipe) {
            var ingredients = recipe.placementInfo().ingredients();
            if (ingredients.isEmpty() || ingredients.size() > 9) return null;
            width = ingredients.size() == 4 ? 2 : Math.min(3, ingredients.size());
            height = Math.ceilDiv(ingredients.size(), width);
            for (var part : ingredients) cells.add(Optional.of(part));
            while (cells.size() < width * height) cells.add(Optional.empty());
        } else return null;

        var displays = recipe.display();
        if (displays.isEmpty() || !(displays.getFirst().result() instanceof SlotDisplay.ItemStackSlotDisplay result))
            return null;
        return new GridSample(width, height, List.copyOf(cells), result.stack().create());
    }
}
