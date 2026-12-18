package br.com.quantumindustries.client.matter;

import br.com.quantumindustries.matter.AtomicRecipe;
import br.com.quantumindustries.recipe.ModRecipes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MatterRecipes {
    private static AtomicRecipe.Library rates = AtomicRecipe.Library.EMPTY;
    private MatterRecipes() {}
    public static AtomicRecipe.Library rates() { return rates; }
    @SubscribeEvent public static void receive(RecipesReceivedEvent event) {
        if (event.getRecipeTypes().contains(ModRecipes.ATOMIC_TYPE.get()))
            rates = AtomicRecipe.Library.read(event.getRecipeMap());
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { rates = AtomicRecipe.Library.EMPTY; }
}
