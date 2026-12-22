package br.com.quantumindustries.orders;

import br.com.quantumindustries.matter.AtomicTable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** Ordinary grid recipes the processor can run by itself. Indexed once per recipe reload and shared by every computer. */
final class CraftBook {
    /** Cells that accept the same ingredient. The planner fills the whole group with one item. */
    record Group(List<Item> options, int count) {}
    record Result(ItemStack output, List<ItemStack> returned) {}
    record Craft(CraftingRecipe recipe, int width, int height, int[] cells, List<Group> groups, ItemStack output) {
        /** Runs the real recipe on the chosen items. A mismatch makes the route unavailable, never a wrong product. */
        Result run(ServerLevel level, List<Item> chosen) {
            var grid = new ArrayList<ItemStack>(cells.length);
            for (int group : cells) grid.add(group < 0 ? ItemStack.EMPTY : new ItemStack(chosen.get(group)));
            var input = CraftingInput.of(width, height, grid);
            if (!recipe.matches(input, level)) return null;
            var made = recipe.assemble(input);
            if (!ItemStack.matches(made, output)) return null;
            var back = new ArrayList<ItemStack>();
            for (var left : recipe.getRemainingItems(input)) {
                if (left.isEmpty()) continue;
                if (!OrderStock.plain(left)) return null;
                back.add(left.copy());
            }
            return new Result(made.copy(), back);
        }
    }
    private static RecipeMap source;
    private static CraftBook current;
    private final Map<Item, List<Craft>> routes = new HashMap<>();

    static CraftBook of(ServerLevel level) {
        var recipes = level.recipeAccess().recipeMap();
        if (source != recipes) {
            current = new CraftBook(recipes);
            source = recipes;
        }
        return current;
    }
    List<Craft> making(Item item) { return routes.getOrDefault(item, List.of()); }
    Set<Item> products() { return routes.keySet(); }

    private CraftBook(RecipeMap recipes) {
        recipes.byType(RecipeType.CRAFTING).stream().sorted(Comparator.comparing(h -> h.id().identifier())).forEach(holder -> {
            CraftingRecipe recipe = holder.value();
            if (recipe.isSpecial()) return;
            int width, height;
            var parts = new ArrayList<Ingredient>();
            if (recipe instanceof ShapedRecipe shaped) {
                width = shaped.getWidth();
                height = shaped.getHeight();
                shaped.getIngredients().forEach(part -> parts.add(part.orElse(null)));
            } else if (recipe instanceof ShapelessRecipe) {
                parts.addAll(recipe.placementInfo().ingredients());
                width = parts.size();
                height = 1;
            } else return;
            var output = recipe.assemble(CraftingInput.EMPTY);
            if (parts.isEmpty() || !OrderStock.plain(output)) return;
            var distinct = new ArrayList<Ingredient>();
            var counts = new ArrayList<Integer>();
            var cells = new int[parts.size()];
            for (int i = 0; i < cells.length; i++) {
                var part = parts.get(i);
                cells[i] = part == null ? -1 : distinct.indexOf(part);
                if (part == null) continue;
                if (cells[i] < 0) {
                    cells[i] = distinct.size();
                    distinct.add(part);
                    counts.add(0);
                }
                counts.set(cells[i], counts.get(cells[i]) + 1);
            }
            var groups = new ArrayList<Group>();
            for (int i = 0; i < distinct.size(); i++) {
                var options = AtomicTable.options(distinct.get(i));
                if (options.isEmpty()) return;
                groups.add(new Group(options, counts.get(i)));
            }
            routes.computeIfAbsent(output.getItem(), ignored -> new ArrayList<>())
                    .add(new Craft(recipe, width, height, cells, groups, output.copy()));
            // The recipe named after the item is the usual one, so it comes before the alternatives.
            var list = routes.get(output.getItem());
            var usual = BuiltInRegistries.ITEM.getKey(output.getItem());
            if (holder.id().identifier().equals(usual)) list.addFirst(list.removeLast());
        });
    }
}
