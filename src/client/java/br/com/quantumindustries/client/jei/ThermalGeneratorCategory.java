package br.com.quantumindustries.client.jei;

import java.util.List;
import br.com.quantumindustries.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

/** Fuel values and container return for the Thermal Generator. */
record ThermalGeneratorCategory(IGuiHelper gui) implements IRecipeCategory<ThermalGeneratorCategory.Table> {
    enum Table { INSTANCE }

    static final IRecipeType<Table> TYPE = IRecipeType.create(
            Identifier.fromNamespaceAndPath("quantumindustries", "thermal_generator_fuels"), Table.class);

    private static Component text(String key, Object... args) {
        return Component.translatable("jei.quantumindustries.thermal." + key, args);
    }

    @Override public IRecipeType<Table> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("block.quantumindustries.thermal_generator"); }
    @Override public int getWidth() { return 176; }
    @Override public int getHeight() { return 82; }
    @Override public IDrawable getIcon() { return gui.createDrawableItemLike(ModItems.THERMAL_GENERATOR.get()); }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, Table recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 3, 17).add(Items.COAL);
        builder.addSlot(RecipeIngredientRole.INPUT, 3, 41).add(Items.LAVA_BUCKET);
        builder.addSlot(RecipeIngredientRole.OUTPUT, 151, 41).add(Items.BUCKET)
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(text("bucket")));
    }

    @Override public void createRecipeExtras(IRecipeExtrasBuilder builder, Table recipe, IFocusGroup focuses) {
        builder.addText(text("coal"), 120, 20).setPosition(26, 19);
        builder.addText(text("lava"), 120, 20).setPosition(26, 43);
        builder.addText(text("rules"), 170, 24).setPosition(3, 63);
    }
}
