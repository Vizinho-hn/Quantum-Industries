package br.com.quantumindustries.matter;

import br.com.quantumindustries.recipe.ModRecipes;
import br.com.quantumindustries.research.MaterialBankContract;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Packs can tune the work or remove a route. Neither formula nor raw output can be forged by a rate file. */
public record AtomicRecipe(MatterMaterial material, boolean synthesize, int ticks, int power)
        implements Recipe<AtomicRecipe.Input> {
    public record Input(boolean synthesize, ItemStack stock) implements RecipeInput {
        @Override public int size() { return 1; }
        @Override public ItemStack getItem(int slot) {
            if (slot != 0) throw new IllegalArgumentException("Invalid input slot " + slot);
            return stock;
        }
    }

    public static final MapCodec<AtomicRecipe> CODEC = RecordCodecBuilder.<AtomicRecipe>mapCodec(instance -> instance.group(
            MatterMaterial.CODEC.fieldOf("material").forGetter(AtomicRecipe::material),
            Codec.BOOL.fieldOf("synthesize").forGetter(AtomicRecipe::synthesize),
            Codec.intRange(1, 12000).fieldOf("ticks").forGetter(AtomicRecipe::ticks),
            Codec.intRange(1, 64).fieldOf("power").forGetter(AtomicRecipe::power)
    ).apply(instance, AtomicRecipe::new)).validate(AtomicRecipe::validate);
    public static final StreamCodec<RegistryFriendlyByteBuf, AtomicRecipe> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

    public int cost() { return ticks * power; }
    private DataResult<AtomicRecipe> validate() {
        if (synthesize && (material.blueprint().isEmpty()
                || cost() < material.blueprint().get().proportionBasis() * MaterialBankContract.FE_PER_ATOM))
            return DataResult.error(() -> "Synthesis needs an approved raw blueprint and its minimum energy");
        return DataResult.success(this);
    }

    public record Library(Map<MatterMaterial, AtomicRecipe> recovery, Map<MatterMaterial, AtomicRecipe> synthesis) {
        public static final Library EMPTY = new Library(Map.of(), Map.of());
        public static Library read(RecipeMap recipes) {
            var split = new EnumMap<MatterMaterial, AtomicRecipe>(MatterMaterial.class);
            var form = new EnumMap<MatterMaterial, AtomicRecipe>(MatterMaterial.class);
            recipes.byType(ModRecipes.ATOMIC_TYPE.get()).stream()
                    .sorted(Comparator.comparing(h -> h.id().identifier())).map(RecipeHolder::value)
                    .forEach(r -> (r.synthesize ? form : split).putIfAbsent(r.material, r));
            return new Library(Map.copyOf(split), Map.copyOf(form));
        }
        public AtomicRecipe forSample(ItemStack input) {
            if (input.isEmpty()) return null;
            for (var entry : recovery.entrySet()) if (entry.getKey().isSample(input)) return entry.getValue();
            return null;
        }
    }

    @Override public boolean matches(Input input, Level level) {
        return input.synthesize == synthesize && (synthesize ? material.permits(input.stock) : material.isSample(input.stock));
    }
    // The result only exists after a successful ledger transaction. A recipe lookup is a quote.
    @Override public ItemStack assemble(Input input) { return ItemStack.EMPTY; }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return synthesize ? "matter_assembler" : "matter_decomposer"; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<AtomicRecipe> getSerializer() { return ModRecipes.ATOMIC.get(); }
    @Override public RecipeType<AtomicRecipe> getType() { return ModRecipes.ATOMIC_TYPE.get(); }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
