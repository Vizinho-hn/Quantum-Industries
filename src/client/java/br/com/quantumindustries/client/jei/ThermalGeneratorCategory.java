package br.com.quantumindustries.client.jei;

import java.util.List;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Fuel profiles supported by the Thermal Generator. */
record ThermalGeneratorCategory(IGuiHelper gui) implements IRecipeCategory<ThermalGeneratorCategory.FuelProfile> {
    static final IRecipeType<FuelProfile> TYPE = IRecipeType.create(
            Identifier.fromNamespaceAndPath("quantumindustries", "thermal_generator_fuels"), FuelProfile.class);

    record FuelProfile(String key, List<Item> inputs, Item output, int heatTu, int ticks) {}

    static List<FuelProfile> profiles() {
        return List.of(
                new FuelProfile("coal", List.of(Items.COAL, Items.CHARCOAL), null,
                        ThermalGeneratorBlockEntity.COAL_TICKS * ThermalGeneratorBlockEntity.COAL_TU_PER_TICK,
                        ThermalGeneratorBlockEntity.COAL_TICKS),
                new FuelProfile("lava", List.of(Items.LAVA_BUCKET), Items.BUCKET,
                        ThermalGeneratorBlockEntity.BUCKET_MB * ThermalGeneratorBlockEntity.LAVA_TU_PER_MB,
                        ThermalGeneratorBlockEntity.BUCKET_MB * ThermalGeneratorBlockEntity.LAVA_TICKS_PER_MB));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("jei.quantumindustries.thermal." + key, args);
    }

    @Override public IRecipeType<FuelProfile> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("block.quantumindustries.thermal_generator"); }
    @Override public int getWidth() { return 176; }
    @Override public int getHeight() { return 58; }
    @Override public IDrawable getIcon() { return gui.createDrawableItemLike(ModItems.THERMAL_GENERATOR.get()); }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, FuelProfile recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 3, 21).addItemStacks(recipe.inputs().stream()
                .map(item -> new net.minecraft.world.item.ItemStack(item)).toList());
        if (recipe.output() != null) builder.addSlot(RecipeIngredientRole.OUTPUT, 151, 21).add(recipe.output())
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(text("bucket")));
    }

    @Override public void createRecipeExtras(IRecipeExtrasBuilder builder, FuelProfile recipe, IFocusGroup focuses) {
        builder.addText(text("profile." + recipe.key()), 168, 12).setPosition(4, 2);
        if (recipe.output() != null) builder.addDrawable(gui.getRecipeArrow()).setPosition(82, 22);
        builder.addText(text("heat_profile", recipe.heatTu(), recipe.ticks() / 20), 142, 20).setPosition(27, 19);
        builder.addText(text("conversion_profile"), 168, 12).setPosition(4, 44);
    }
}
