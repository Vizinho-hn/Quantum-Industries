package br.com.quantumindustries.client.jei;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.fluid.Biofuel;
import java.util.List;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;

import static br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity.*;

/** The intermediate is a fluid, not a bucket. JEI can follow it between both operations. */
record BiofuelCategory(IGuiHelper gui, boolean generator) implements IRecipeCategory<BiofuelCategory.Batch> {
    record Batch(List<ItemStack> scraps) {}
    static final IRecipeType<Batch> VAT = type("biomass_vat");
    static final IRecipeType<Batch> ENGINE = type("biofuel_generator");

    private static IRecipeType<Batch> type(String name) {
        return IRecipeType.create(Identifier.fromNamespaceAndPath("quantumindustries", name), Batch.class);
    }

    @Override public IRecipeType<Batch> getRecipeType() { return generator ? ENGINE : VAT; }
    @Override public Component getTitle() {
        return Component.translatable(generator ? "block.quantumindustries.biofuel_generator" : "block.quantumindustries.biomass_vat");
    }
    @Override public int getWidth() { return 184; }
    @Override public int getHeight() { return 56; }
    @Override public IDrawable getIcon() {
        return gui.createDrawableItemLike(generator ? ModItems.BIOFUEL_GENERATOR.get() : ModItems.BIOMASS_VAT.get());
    }

    private static Component text(String key, Object... values) {
        return Component.translatable("jei.quantumindustries.biofuel." + key, values);
    }

    @Override public void setRecipe(IRecipeLayoutBuilder layout, Batch batch, IFocusGroup focuses) {
        if (generator) {
            layout.addSlot(RecipeIngredientRole.INPUT, 6, 19).setStandardSlotBackground()
                    .add(Biofuel.SOURCE.get(), BATCH_MB);
        } else {
            layout.addSlot(RecipeIngredientRole.INPUT, 6, 19).setStandardSlotBackground().addItemStacks(batch.scraps());
            layout.addSlot(RecipeIngredientRole.INPUT, 31, 19).setStandardSlotBackground()
                    .add(Fluids.WATER, BATCH_MB).addRichTooltipCallback((slot, tip) -> tip.add(text("water")));
            layout.addSlot(RecipeIngredientRole.OUTPUT, 133, 19).setStandardSlotBackground()
                    .add(Biofuel.SOURCE.get(), BATCH_MB).addRichTooltipCallback((slot, tip) -> tip.add(text("pipe")));
            layout.addSlot(RecipeIngredientRole.OUTPUT, 158, 19).setStandardSlotBackground().add(ModItems.ORGANIC_RESIDUE.get());
        }
    }

    @Override public void createRecipeExtras(IRecipeExtrasBuilder extras, Batch batch, IFocusGroup focuses) {
        extras.addRecipeArrowWidget().setPosition(79, 19);
        if (generator) {
            extras.addText(text("rate", FE_PER_MB, FE_PER_MB), 176, 11).setPosition(5, 3);
            extras.addText(Component.literal(BATCH_MB + " mB"), 48, 11).setPosition(27, 23);
            extras.addText(Component.literal(BATCH_MB * FE_PER_MB + " FE"), 65, 11).setPosition(116, 23);
            extras.addText(text("port", TRANSFER), 176, 11).setPosition(5, 43);
        } else {
            extras.addText(text("batch", BATCH_TICKS / 20), 176, 11).setPosition(5, 3);
            extras.addText(Component.literal(BATCH_MB + " mB"), 70, 11).setPosition(15, 43);
            extras.addText(Component.literal(BATCH_MB + " mB"), 70, 11).setPosition(119, 43);
        }
    }
}
