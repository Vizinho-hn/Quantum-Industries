package br.com.quantumindustries.orders;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import me.jddev0.ep.block.entity.AlloyFurnaceBlockEntity;
import me.jddev0.ep.block.entity.CompressorBlockEntity;
import me.jddev0.ep.block.entity.EnergizerBlockEntity;
import me.jddev0.ep.inventory.IEnergizedPowerItemStackHandler;
import me.jddev0.ep.recipe.AlloyFurnaceRecipe;
import me.jddev0.ep.recipe.CompressorRecipe;
import me.jddev0.ep.recipe.EnergizerRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeMap;

/** The device chooses its own recipe. Never start if that choice differs from the pinned route. */
final class PoweredFabrication {
    private PoweredFabrication() {}

    static void index(LineRecipe.Kind kind, RecipeMap map, Consumer<LineRecipe> add) {
        if (kind == LineRecipe.Kind.ALLOY) {
            for (var holder : map.byType(AlloyFurnaceRecipe.Type.INSTANCE)) {
                var recipe = holder.value();
                if (recipe.getOutput() == null || !recipe.getMaxOutputCounts()[1].isEmpty()
                        || recipe.getInputs().length > 3 || recipe.getTicks() <= 0) continue;
                var slots = Arrays.stream(recipe.getInputs()).map(i -> new LineRecipe.Slot(i.input(), i.count())).toList();
                add.accept(new LineRecipe(kind, holder, recipe.getOutput().create(), slots, 3, 1));
            }
        } else if (kind == LineRecipe.Kind.PRESS) {
            for (var holder : map.byType(CompressorRecipe.Type.INSTANCE)) {
                var recipe = holder.value();
                var part = recipe.getInput();
                if (recipe.getOutput() == null || part.count() < 1) continue;
                add.accept(new LineRecipe(kind, holder, recipe.getOutput().create(),
                        List.of(new LineRecipe.Slot(part.input(), part.count())), 1, 1));
            }
        } else if (kind == LineRecipe.Kind.ENERGIZE) {
            for (var holder : map.byType(EnergizerRecipe.Type.INSTANCE)) {
                var recipe = holder.value();
                if (recipe.getOutput() == null) continue;
                add.accept(new LineRecipe(kind, holder, recipe.getOutput().create(),
                        List.of(LineRecipe.Slot.one(recipe.getInput())), 1, 1));
            }
        }
    }

    private record Input(List<ItemStack> cells, int size) implements RecipeInput {
        @Override public ItemStack getItem(int i) { return i < cells.size() ? cells.get(i) : ItemStack.EMPTY; }
    }

    static List<ItemStack> products(ServerLevel level, LineRecipe path, List<ItemStack> cells) {
        var input = new Input(cells, path.width());
        Recipe<RecipeInput> recipe = switch (path.kind()) {
            case ALLOY -> (AlloyFurnaceRecipe) path.holder().value();
            case PRESS -> (CompressorRecipe) path.holder().value();
            case ENERGIZE -> (EnergizerRecipe) path.holder().value();
            default -> throw new IllegalArgumentException();
        };
        if (!recipe.matches(input, level) || level.recipeAccess().getRecipeFor(recipe.getType(), input, level)
                .map(h -> h.value() != recipe).orElse(true)) return List.of();
        return path.checked(recipe.assemble(input), List.of());
    }

    private static IEnergizedPowerItemStackHandler inventory(ServerLevel level, BlockPos pos) {
        var be = level.getBlockEntity(pos);
        if (be instanceof AlloyFurnaceBlockEntity furnace
                && furnace.getItemHandlerCapability(null) instanceof IEnergizedPowerItemStackHandler inv) return inv;
        if (be instanceof EnergizerBlockEntity energizer
                && energizer.getItemHandlerCapability(null) instanceof IEnergizedPowerItemStackHandler inv) return inv;
        if (be instanceof CompressorBlockEntity compressor
                && compressor.getItemHandlerCapability(null) instanceof IEnergizedPowerItemStackHandler inv) return inv;
        return null;
    }

    private static boolean clear(IEnergizedPowerItemStackHandler inv, boolean alloy) {
        if (inv == null || !inv.getStackInSlot(0).isEmpty()) return false;
        return !alloy || inv.getStackInSlot(1).isEmpty() && inv.getStackInSlot(2).isEmpty()
                && inv.getStackInSlot(5).isEmpty();
    }

    static boolean ready(ServerLevel level, BlockPos pos, LineRecipe path) {
        var inv = inventory(level, pos);
        boolean alloy = path.kind() == LineRecipe.Kind.ALLOY;
        return LineRecipe.Kind.device(level.getBlockState(pos)) == path.kind() && clear(inv, alloy)
                && inv.getStackInSlot(alloy ? 4 : 1).isEmpty();
    }

    // Reserve enough for the full burn, including recipes longer than one coal. Leftover fuel stays in slot 3.
    static List<ItemStack> feed(ServerLevel level, BlockPos pos, LineRecipe path, List<ItemStack> cells, LineStock stock) {
        var present = inventory(level, pos).getStackInSlot(3);
        var fuel = present.isEmpty() ? stock.fuel() : present;
        if (fuel.isEmpty()) return List.of();
        int burn = fuel.getBurnTime(null, level.fuelValues());
        if (burn <= 0) return List.of();
        int required = Math.ceilDiv(((AlloyFurnaceRecipe) path.holder().value()).getTicks(), burn);
        if (required <= present.getCount()) return cells;
        if (required > fuel.getMaxStackSize() || !OrderStock.plain(fuel)
                || !(fuel.is(net.minecraft.world.item.Items.COAL) || fuel.is(net.minecraft.world.item.Items.CHARCOAL)))
            return List.of();
        var feed = new ArrayList<>(cells);
        feed.add(fuel.copyWithCount(required - present.getCount()));
        return feed;
    }

    static boolean start(ServerLevel level, BlockPos pos, LineRecipe path, List<ItemStack> feed) {
        int count = path.slots().size();
        if (feed.size() < count || !ready(level, pos, path)) return false;
        var inv = inventory(level, pos);
        if (feed.size() > count) {
            var fuel = feed.get(count);
            var present = inv.getStackInSlot(3);
            if (!present.isEmpty() && !ItemStack.isSameItemSameComponents(present, fuel)) return false;
            inv.setStackInSlot(3, fuel.copyWithCount(fuel.getCount() + present.getCount()));
        }
        for (int i = 0; i < count; i++) inv.setStackInSlot(i, feed.get(i).copy());
        return true;
    }

    static ItemStack result(ServerLevel level, BlockPos pos, LineRecipe.Kind kind, ItemStack expected, boolean extract) {
        var inv = inventory(level, pos);
        boolean alloy = kind == LineRecipe.Kind.ALLOY;
        int slot = alloy ? 4 : 1;
        if (!clear(inv, alloy) || !ItemStack.matches(inv.getStackInSlot(slot), expected)) return ItemStack.EMPTY;
        return extract ? inv.extractItem(slot, expected.getCount()) : inv.getStackInSlot(slot).copy();
    }
}
