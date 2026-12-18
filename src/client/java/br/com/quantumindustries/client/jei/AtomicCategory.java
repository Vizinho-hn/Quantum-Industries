package br.com.quantumindustries.client.jei;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicRecipe;
import java.math.BigDecimal;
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
import net.minecraft.world.level.block.Block;

record AtomicCategory(IGuiHelper gui, boolean synthesize) implements IRecipeCategory<AtomicRecipe> {
    static final IRecipeType<AtomicRecipe> SPLIT = type("matter_decomposer");
    static final IRecipeType<AtomicRecipe> BUILD = type("matter_assembler");
    private static IRecipeType<AtomicRecipe> type(String id) {
        return IRecipeType.create(Identifier.fromNamespaceAndPath("quantumindustries", id), AtomicRecipe.class);
    }
    private Block machine() { return synthesize ? ModBlocks.MATTER_ASSEMBLER.get() : ModBlocks.MATTER_DECOMPOSER.get(); }
    @Override public IRecipeType<AtomicRecipe> getRecipeType() { return synthesize ? BUILD : SPLIT; }
    @Override public Component getTitle() { return machine().getName(); }
    @Override public int getWidth() { return 184; }
    @Override public int getHeight() { return 58; }
    @Override public IDrawable getIcon() { return gui.createDrawableItemLike(machine()); }

    @Override public void setRecipe(IRecipeLayoutBuilder layout, AtomicRecipe recipe, IFocusGroup focus) {
        var material = recipe.material();
        if (synthesize) {
            layout.addSlot(RecipeIngredientRole.INPUT, 6, 19).setStandardSlotBackground().add(material.card())
                    .addRichTooltipCallback((slot, tip) -> tip.add(Component.translatable("jei.quantumindustries.atomic.keep")));
            var extra = material.reagent();
            if (!extra.isEmpty()) layout.addSlot(RecipeIngredientRole.INPUT, 33, 19).setStandardSlotBackground().add(extra);
            layout.addSlot(RecipeIngredientRole.OUTPUT, 158, 19).setStandardSlotBackground().add(material.sample());
        } else {
            layout.addSlot(RecipeIngredientRole.INPUT, 6, 19).setStandardSlotBackground().add(material.sample());
            var back = material.recovery();
            if (!back.isEmpty()) layout.addSlot(RecipeIngredientRole.OUTPUT, 158, 19).setStandardSlotBackground().add(back);
        }
    }
    @Override public void createRecipeExtras(IRecipeExtrasBuilder extras, AtomicRecipe recipe, IFocusGroup focus) {
        extras.addRecipeArrowWidget().setPosition(79, 19);
        extras.addText(Component.translatable("gui.quantumindustries.qui.plant.plan",
                BigDecimal.valueOf(recipe.ticks() * 5L, 2).stripTrailingZeros().toPlainString(), recipe.cost())
                .append("  •  " + recipe.power() + " FE/t"), 176, 11).setPosition(5, 3);
        extras.addText(Component.translatable("jei.quantumindustries.atomic." + (synthesize ? "consume" : "store"),
                recipe.material().formula()), 176, 12).setPosition(5, 43);
    }
}
