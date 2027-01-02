package br.com.quantumindustries.client.jei;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.TerminalLink;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The plus button only names the recipe. The server finds the items and fills the grid. */
record TerminalRecipeTransfer(IRecipeTransferHandlerHelper helper)
        implements IRecipeTransferHandler<ComputerMenu, RecipeHolder<CraftingRecipe>> {
    @Override public Class<? extends ComputerMenu> getContainerClass() { return ComputerMenu.class; }
    @Override public Optional<MenuType<ComputerMenu>> getMenuType() { return Optional.of(ModMenuTypes.COMPUTER_MENU.get()); }
    @Override public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() { return RecipeTypes.CRAFTING; }
    @SuppressWarnings("removal")
    @Override public IRecipeTransferError transferRecipe(ComputerMenu menu, RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer) {
        if (menu.showingFaces || !menu.getCarried().isEmpty() || recipe.value().isSpecial()) return helper.createInternalError();
        if (doTransfer) ClientPacketDistributor.sendToServer(new TerminalLink.Request(menu.containerId,
                TerminalLink.Action.LAYOUT, Items.AIR, 0, menu.position, recipe.id().identifier().toString()));
        return null;
    }
}
