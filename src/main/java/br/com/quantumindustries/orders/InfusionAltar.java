package br.com.quantumindustries.orders;

import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipeMatcher;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import com.leclowndu93150.thaumaturge.registry.TTRecipeTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;

/** The matrix enforces research, drains essentia, checks stability and consumes all offerings itself. */
final class InfusionAltar {
    static void index(RecipeMap map, Consumer<LineRecipe> add) {
        for (var holder : map.byType(TTRecipeTypes.INFUSION.get())) {
            var recipe = holder.value();
            if (recipe.components().size() > 8 || recipe.components().isEmpty()) continue;
            var slots = new ArrayList<LineRecipe.Slot>();
            slots.add(LineRecipe.Slot.one(recipe.catalyst()));
            recipe.components().forEach(i -> slots.add(LineRecipe.Slot.one(i)));
            add.accept(new LineRecipe(LineRecipe.Kind.INFUSION, holder, recipe.resultItem(), slots, 0, 0));
        }
    }
    private static InfusionInput input(List<ItemStack> cells) {
        return new InfusionInput(cells.getFirst(), cells.subList(1, cells.size()));
    }
    static List<ItemStack> products(ServerLevel level, LineRecipe path, List<ItemStack> cells) {
        var recipe = (InfusionRecipe)path.holder().value();
        var input = input(cells);
        if (!recipe.matches(input, level)) return List.of();
        return path.checked(recipe.assemble(input), List.of());
    }
    private static BlockEntityPedestal pedestal(ServerLevel level, ServerPlayer owner, BlockPos pos) {
        return level.hasChunkAt(pos) && level.mayInteract(owner, pos)
                && level.getBlockEntity(pos) instanceof BlockEntityPedestal p ? p : null;
    }
    static boolean start(ServerLevel level, ServerPlayer owner, BlockPos pos, LineRecipe path, List<ItemStack> feed) {
        if (!(level.getBlockEntity(pos) instanceof BlockEntityInfusionMatrix matrix)
                || !matrix.isActive() || matrix.isCrafting() || matrix.stability() < 20) return false;
        var match = InfusionRecipeMatcher.find(level, owner, input(feed));
        if (match == null || match.locked() || match.recipe() != path.holder().value()) return false;
        var table = pedestal(level, owner, pos.below(2));
        if (table == null || !table.getItem().isEmpty() || !MatrixEnvironment.validLocation(level, pos)) return false;
        var places = new ArrayList<BlockEntityPedestal>();
        places.add(table);
        for (var offset : MatrixEnvironment.survey(level, pos).pedestals()) {
            var support = pedestal(level, owner, offset);
            if (support == null || !support.getItem().isEmpty() || places.contains(support)) return false;
            places.add(support);
        }
        if (places.size() < feed.size()) return false;
        int staged = 0;
        boolean accepted = false;
        try {
            for (; staged < feed.size(); staged++) places.get(staged).setItem(feed.get(staged).copy());
            accepted = matrix.tryStartCraft(level, owner);
            return accepted;
        } finally {
            if (!accepted) for (int i = 0; i < staged; i++) places.get(i).clearContent();
        }
    }
    static ItemStack result(ServerLevel level, ServerPlayer owner, BlockPos pos, ItemStack expected, boolean extract) {
        if (!(level.getBlockEntity(pos) instanceof BlockEntityInfusionMatrix matrix) || matrix.isCrafting()) return ItemStack.EMPTY;
        var table = pedestal(level, owner, pos.below(2));
        if (table == null || !ItemStack.matches(table.getItem(), expected)) return ItemStack.EMPTY;
        var actual = table.getItem().copy();
        if (extract) table.clearContent();
        return actual;
    }
}
