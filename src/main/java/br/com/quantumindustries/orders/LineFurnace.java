package br.com.quantumindustries.orders;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** Vanilla and Iron Furnaces share the input, fuel and result slots in normal smelting mode. */
final class LineFurnace {
    private LineFurnace() {}

    static void index(RecipeMap map, Consumer<LineRecipe> add) {
        for (var holder : map.byType(RecipeType.SMELTING)) {
            var recipe = holder.value();
            var input = recipe.input();
            if (input.isCustom()) continue;
            var sample = input.items().findFirst();
            if (sample.isEmpty()) continue;
            var made = recipe.assemble(new SingleRecipeInput(new ItemStack(sample.get())));
            if (!made.isEmpty()) add.accept(new LineRecipe(LineRecipe.Kind.SMELT, holder, made,
                    List.of(LineRecipe.Slot.one(input)), 1, 1));
        }
    }

    static List<ItemStack> products(ServerLevel level, LineRecipe path, List<ItemStack> cells) {
        var input = new SingleRecipeInput(cells.getFirst());
        var selected = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level);
        if (selected.isEmpty() || !selected.get().id().equals(path.holder().id())) return List.of();
        return path.checked(selected.get().value().assemble(input), List.of());
    }

    private static boolean powered(ServerLevel level, BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getNamespace().equals("energizedpower");
    }

    private static Container inventory(ServerLevel level, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        if (entity instanceof FurnaceBlockEntity furnace) return furnace.isLocked() ? null : furnace;
        if (entity instanceof Container inv && inv.getContainerSize() >= 6
                && BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).getNamespace().equals("ironfurnaces")
                && inv.getItem(3).isEmpty() && inv.getItem(4).isEmpty() && inv.getItem(5).isEmpty()) return inv;
        return null;
    }

    static boolean ready(ServerLevel level, BlockPos pos, ItemStack item, LineStock stock) {
        if (powered(level, pos)) return PoweredProcessing.emptyFurnace(level, pos);
        var inv = inventory(level, pos);
        if (inv == null || !inv.getItem(0).isEmpty() || !inv.getItem(2).isEmpty() || !inv.canPlaceItem(0, item))
            return false;
        var fuel = inv.getItem(1);
        return fuel.isEmpty() ? !stock.fuel().isEmpty() || level.getBlockState(pos)
                .getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, false)
                : inv.canPlaceItem(1, fuel);
    }

    static List<ItemStack> feed(ServerLevel level, BlockPos pos, List<ItemStack> input, LineStock stock) {
        if (powered(level, pos)) return input;
        var inv = inventory(level, pos);
        var fuel = stock.fuel();
        if (inv == null || !inv.getItem(1).isEmpty() || fuel.isEmpty()) return input;
        return List.of(input.getFirst(), fuel);
    }

    static boolean start(ServerLevel level, BlockPos pos, List<ItemStack> feed) {
        if (powered(level, pos)) return PoweredProcessing.startFurnace(level, pos, feed.getFirst());
        var inv = inventory(level, pos);
        if (inv == null || !inv.getItem(0).isEmpty() || !inv.getItem(2).isEmpty()
                || !inv.canPlaceItem(0, feed.getFirst())) return false;
        if (feed.size() == 2) {
            if (!inv.getItem(1).isEmpty() || !inv.canPlaceItem(1, feed.get(1))) return false;
            inv.setItem(1, feed.get(1).copy());
        }
        inv.setItem(0, feed.getFirst().copy());
        inv.setChanged();
        return true;
    }

    static ItemStack result(ServerLevel level, BlockPos pos, ItemStack expected, boolean extract) {
        if (powered(level, pos)) return PoweredProcessing.result(level, pos, expected, extract);
        var inv = inventory(level, pos);
        if (inv == null || !inv.getItem(0).isEmpty() || !ItemStack.matches(inv.getItem(2), expected))
            return ItemStack.EMPTY;
        if (!extract) return inv.getItem(2).copy();
        var product = inv.removeItem(2, expected.getCount());
        inv.setChanged();
        return product;
    }
}
