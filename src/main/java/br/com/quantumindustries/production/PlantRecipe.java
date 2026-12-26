package br.com.quantumindustries.production;

import br.com.quantumindustries.recipe.ModRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collection;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** Data pack processing, including the atmosphere profile for each supported dimension. */
public record PlantRecipe(Station station, ItemStackTemplate feed, Optional<ItemStackTemplate> additive,
        ItemStackTemplate result, Optional<ItemStackTemplate> residue, int ticks, int power,
        Optional<Identifier> dimension, boolean controller) implements Recipe<PlantRecipe.Batch> {

    public record Batch(Station machine, ItemStack first, ItemStack second) implements RecipeInput {
        @Override public int size() { return 2; }
        @Override public ItemStack getItem(int i) {
            return switch (i) {
                case 0 -> first;
                case 1 -> second;
                default -> throw new IndexOutOfBoundsException(i);
            };
        }
    }

    public static final MapCodec<PlantRecipe> CODEC = RecordCodecBuilder.<PlantRecipe>mapCodec(instance -> instance.group(
            Station.CODEC.fieldOf("station").forGetter(PlantRecipe::station),
            ItemStackTemplate.CODEC.fieldOf("feed").forGetter(PlantRecipe::feed),
            ItemStackTemplate.CODEC.optionalFieldOf("additive").forGetter(PlantRecipe::additive),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(PlantRecipe::result),
            ItemStackTemplate.CODEC.optionalFieldOf("residue").forGetter(PlantRecipe::residue),
            Codec.intRange(1, 12000).fieldOf("ticks").forGetter(PlantRecipe::ticks),
            Codec.intRange(1, 64).fieldOf("power").forGetter(PlantRecipe::power),
            Identifier.CODEC.optionalFieldOf("dimension").forGetter(PlantRecipe::dimension),
            Codec.BOOL.optionalFieldOf("controller", false).forGetter(PlantRecipe::controller)
    ).apply(instance, PlantRecipe::new)).validate(PlantRecipe::validate);

    public static final StreamCodec<RegistryFriendlyByteBuf, PlantRecipe> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

    private DataResult<PlantRecipe> validate() {
        if (station == Station.ATMOSPHERIC_COLLECTOR && dimension.isEmpty())
            return DataResult.error(() -> "Atmospheric collection needs an explicit dimension");
        if (additive.isPresent() && additive.get().item().equals(feed.item()))
            return DataResult.error(() -> "Combine identical inputs into one counted feed");
        for (ItemStackTemplate stack : new ItemStackTemplate[]{feed, additive.orElse(null), result, residue.orElse(null)}) {
            if (stack != null && (stack.count() <= 0 || stack.count() > 64))
                return DataResult.error(() -> "Each stack must contain between 1 and 64 units");
        }
        return DataResult.success(this);
    }

    public static Collection<RecipeHolder<PlantRecipe>> all(ServerLevel server) {
        return server.recipeAccess().recipeMap().byType(ModRecipes.PLANT_TYPE.get());
    }

    public boolean available(Level level) {
        return dimension.isEmpty() || dimension.get().equals(level.dimension().identifier());
    }

    public ItemStack stack(int slot) {
        return switch (slot) {
            case 0 -> feed.create();
            case 1 -> additive.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
            case 2 -> result.create();
            case 3 -> residue.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
            default -> throw new IndexOutOfBoundsException(slot);
        };
    }

    /** Components are part of the recipe. A named, filled or upgraded item is never silently destroyed. */
    public boolean accepts(int lane, ItemStack offered) {
        if (offered.isEmpty() || lane < 0 || lane > 1) return false;
        var part = lane == 0 ? feed : additive.orElse(null);
        return part != null && offered.is(part.item()) && ItemStack.isSameItemSameComponents(offered, part.create());
    }

    public boolean compatible(ItemStack first, ItemStack second) {
        return (first.isEmpty() || accepts(0, first)) && (second.isEmpty() || accepts(1, second));
    }

    /** Every input, product and byproduct must fit its own physical slot. */
    public int batchLimit(int requested) {
        for (int i = 0; i < 4; i++) {
            var part = stack(i);
            if (!part.isEmpty()) requested = Math.min(requested, part.getMaxStackSize() / part.getCount());
        }
        return requested;
    }

    public boolean exactInputs(ItemStack first, ItemStack second, int copies) {
        return compatible(first, second) && first.getCount() == feed.count() * copies
                && second.getCount() == additive.map(ItemStackTemplate::count).orElse(0) * copies;
    }

    public boolean ready(ItemStack first, ItemStack second) {
        return first.getCount() >= feed.count() && second.getCount() >= additive.map(ItemStackTemplate::count).orElse(0)
                && compatible(first, second);
    }

    @Override public boolean matches(Batch batch, Level level) {
        return !controller && batch.machine == station && available(level) && ready(batch.first, batch.second);
    }
    @Override public ItemStack assemble(Batch input) { return result.create(); }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return station.key().toString(); }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<PlantRecipe> getSerializer() { return ModRecipes.PLANT.get(); }
    @Override public RecipeType<PlantRecipe> getType() { return ModRecipes.PLANT_TYPE.get(); }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
