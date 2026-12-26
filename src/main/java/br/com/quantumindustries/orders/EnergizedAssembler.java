package br.com.quantumindustries.orders;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import me.jddev0.ep.block.entity.AssemblingMachineBlockEntity;
import me.jddev0.ep.inventory.IEnergizedPowerItemStackHandler;
import me.jddev0.ep.recipe.AssemblingMachineRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeMap;

/** Only feeds slots and removes a finished, verified result. Energized Power owns progress and FE. */
final class EnergizedAssembler {
    private record Input(List<ItemStack> items) implements RecipeInput {
        @Override public int size() { return 4; }
        @Override public ItemStack getItem(int slot) { return slot < items.size() ? items.get(slot) : ItemStack.EMPTY; }
    }
    static void index(RecipeMap map, Consumer<LineRecipe> add) {
        for (var holder : map.byType(AssemblingMachineRecipe.Type.INSTANCE)) {
            var recipe = holder.value();
            if (recipe.getOutput() == null || recipe.getInputs().length > 4) continue;
            var slots = Arrays.stream(recipe.getInputs()).map(i -> new LineRecipe.Slot(i.input(), i.count())).toList();
            add.accept(new LineRecipe(LineRecipe.Kind.ASSEMBLY, holder, recipe.getOutput().create(), slots, 4, 1));
        }
    }
    static List<ItemStack> products(ServerLevel level, LineRecipe path, List<ItemStack> cells) {
        var input = new Input(cells);
        var recipe = (AssemblingMachineRecipe)path.holder().value();
        if (!recipe.matches(input, level) || level.recipeAccess().getRecipeFor(AssemblingMachineRecipe.Type.INSTANCE,
                input, level).map(h -> h.value() != recipe).orElse(true)) return List.of();
        return path.checked(recipe.assemble(input), List.of());
    }
    private static IEnergizedPowerItemStackHandler inventory(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof AssemblingMachineBlockEntity machine
                && machine.getItemHandlerCapability(null) instanceof IEnergizedPowerItemStackHandler inv) return inv;
        return null;
    }
    private static boolean empty(IEnergizedPowerItemStackHandler inv) {
        if (inv == null) return false;
        for (int i = 0; i <= 4; i++) if (!inv.getStackInSlot(i).isEmpty()) return false;
        return true;
    }
    static boolean ready(ServerLevel level, BlockPos pos) { return empty(inventory(level, pos)); }
    static boolean start(ServerLevel level, BlockPos pos, List<ItemStack> feed) {
        var inv = inventory(level, pos);
        if (!empty(inv)) return false;
        for (int i = 0; i < feed.size(); i++) inv.setStackInSlot(i, feed.get(i).copy());
        return true;
    }
    static ItemStack result(ServerLevel level, BlockPos pos, ItemStack expected, boolean extract) {
        var inv = inventory(level, pos);
        if (inv == null) return ItemStack.EMPTY;
        for (int i = 0; i < 4; i++) if (!inv.getStackInSlot(i).isEmpty()) return ItemStack.EMPTY;
        var result = inv.getStackInSlot(4);
        if (!ItemStack.matches(result, expected)) return ItemStack.EMPTY;
        return extract ? inv.extractItem(4, expected.getCount()) : result.copy();
    }
}
