package br.com.quantumindustries.client.codex;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;

/** Optional runtime hook so QuantumGuidebookScreen can open JEI recipes without hard JEI imports. */
public final class CodexJeiBridge {
    private static volatile Predicate<ItemStack> recipeOpener;

    private static volatile Function<String, Runnable> processes;

    private CodexJeiBridge() {}

    public static void installProcesses(Function<String, Runnable> lookup) {
        processes = lookup;
    }

    public static Runnable process(String name) {
        var lookup = processes;
        return lookup == null ? null : lookup.apply(name);
    }

    public static void install(Predicate<ItemStack> opener) {
        recipeOpener = opener;
    }

    public static void clear() {
        recipeOpener = null;
        processes = null;
    }

    public static boolean showRecipe(ItemStack stack) {
        Predicate<ItemStack> opener = recipeOpener;
        if (opener == null || stack == null || stack.isEmpty()) return false;
        return opener.test(stack);
    }
}
