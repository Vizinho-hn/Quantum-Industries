package br.com.quantumindustries.client.jei;

import br.com.quantumindustries.production.PlantRecipe;
import br.com.quantumindustries.production.Station;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;

/** Uses exactly the batches sent by the server, including dimension and byproducts. */
record PlantCategory(IGuiHelper gui, Station station) implements IRecipeCategory<PlantRecipe> {
    private static final Map<Station, IRecipeType<PlantRecipe>> TYPES = new EnumMap<>(Station.class);
    static {
        for (var machine : Station.values()) TYPES.put(machine, IRecipeType.create(machine.key(), PlantRecipe.class));
    }

    static IRecipeType<PlantRecipe> type(Station station) { return TYPES.get(station); }
    static IRecipeType<?> byName(String name) {
        for (var machine : Station.values()) if (machine.getSerializedName().equals(name)) return type(machine);
        return null;
    }
    @Override public IRecipeType<PlantRecipe> getRecipeType() { return type(station); }
    @Override public Component getTitle() { return station.block().getName(); }
    @Override public int getWidth() { return 184; }
    @Override public int getHeight() { return 57; }
    @Override public IDrawable getIcon() { return gui.createDrawableItemLike(station.block()); }

    @Override public void setRecipe(IRecipeLayoutBuilder layout, PlantRecipe batch, IFocusGroup focuses) {
        for (int i = 0; i < 4; i++) {
            var item = batch.stack(i);
            if (!item.isEmpty()) layout.addSlot(i < 2 ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT,
                    (i < 2 ? 6 : 133) + i % 2 * 25, 19).setStandardSlotBackground().add(item);
        }
    }

    @Override public void createRecipeExtras(IRecipeExtrasBuilder extras, PlantRecipe batch, IFocusGroup focuses) {
        extras.addRecipeArrowWidget().setPosition(79, 19);
        var seconds = BigDecimal.valueOf(batch.ticks() * 5L, 2).stripTrailingZeros().toPlainString();
        extras.addText(Component.translatable("gui.quantumindustries.qui.plant.plan",
                seconds, batch.ticks() * batch.power()).append("  •  " + batch.power() + " FE/t"), 176, 11).setPosition(5, 3);
        var hint = Component.translatable("gui.quantumindustries.qui.plant.hint." + station.getSerializedName());
        if (batch.dimension().isPresent()) {
            var id = batch.dimension().get();
            hint.append("  •  ").append(Component.translatableWithFallback(
                    "gui.quantumindustries.plant.dimension." + id.getPath(), id.toString()));
        }
        if (batch.controller()) hint = Component.translatable("gui.quantumindustries.qui.plant.controller");
        extras.addText(hint, 176, 11).setPosition(5, 43);
    }
}
