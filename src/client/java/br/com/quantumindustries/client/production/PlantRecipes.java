package br.com.quantumindustries.client.production;

import br.com.quantumindustries.production.PlantRecipe;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.recipe.ModRecipes;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PlantRecipes {
    private static List<PlantRecipe> recipes = List.of();
    private PlantRecipes() {}
    public static List<PlantRecipe> forStation(Station machine) {
        return recipes.stream().filter(r -> r.station() == machine).toList();
    }
    @SubscribeEvent public static void receive(RecipesReceivedEvent event) {
        if (!event.getRecipeTypes().contains(ModRecipes.PLANT_TYPE.get())) return;
        recipes = event.getRecipeMap().byType(ModRecipes.PLANT_TYPE.get()).stream()
                .sorted(Comparator.comparing(r -> r.id().identifier().toString()))
                .map(RecipeHolder::value).toList();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { recipes = List.of(); }
}
