package br.com.quantumindustries.orders;

import com.blakebr0.extendedcrafting.api.TableCraftingInput;
import com.blakebr0.extendedcrafting.crafting.recipe.ShapedTableRecipe;
import com.blakebr0.extendedcrafting.init.ModRecipeTypes;
import com.blakebr0.extendedcrafting.tileentity.UltimateTableTileEntity;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;

/** Loaded only when Extended Crafting is present. The wired table must be free and support the recipe tier. */
final class ExtendedTable {
    static void index(RecipeMap map, Consumer<LineRecipe> add) {
        for (var holder : map.byType(ModRecipeTypes.TABLE.get())) {
            if (!(holder.value() instanceof ShapedTableRecipe recipe) || recipe.getTier() != 4) continue;
            var slots = recipe.getPositionedIngredients().stream().map(p -> LineRecipe.Slot.one(p.orElse(null))).toList();
            var result = recipe.assemble(TableCraftingInput.empty(4));
            add.accept(new LineRecipe(LineRecipe.Kind.TABLE, holder, result, slots, recipe.getWidth(), recipe.getHeight()));
        }
    }
    static boolean ready(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof UltimateTableTileEntity table
                && table.getInventory().getStacks().stream().allMatch(ItemStack::isEmpty);
    }
    static List<ItemStack> products(ServerLevel level, LineRecipe path, List<ItemStack> cells) {
        var input = TableCraftingInput.of(path.width(), path.height(), cells, 4);
        var recipe = (ShapedTableRecipe)path.holder().value();
        if (!recipe.matches(input, level)) return List.of();
        return path.checked(recipe.assemble(input), recipe.getRemainingItems(input));
    }
}
