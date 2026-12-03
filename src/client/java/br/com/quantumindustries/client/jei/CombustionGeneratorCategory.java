package br.com.quantumindustries.client.jei;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CombustionGeneratorModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

/** JEI category detailing solid, lava, and dual co-firing fuel profiles for the Combustion Generator. */
record CombustionGeneratorCategory(IGuiHelper gui) implements IRecipeCategory<CombustionGeneratorCategory.FuelProfile> {
    static final IRecipeType<FuelProfile> TYPE = IRecipeType.create(
            Identifier.fromNamespaceAndPath("quantumindustries", "combustion_generator"), FuelProfile.class);

    record FuelProfile(String key, List<ItemStack> itemInputs, boolean usesLavaFluid, int fePerTick, Component detail) {}

    private static final int WIDTH = 186;
    private static final int HEIGHT = 52;

    static List<FuelProfile> profiles() {
        List<ItemStack> woodFuels = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (stack.is(ItemTags.LOGS_THAT_BURN) || stack.is(ItemTags.PLANKS)) {
                woodFuels.add(stack);
            }
        }
        if (woodFuels.isEmpty()) {
            woodFuels = List.of(new ItemStack(Items.OAK_LOG), new ItemStack(Items.OAK_PLANKS));
        }

        int lavaTotalFe = CombustionGeneratorModel.LAVA_BUCKET_MB
                * CombustionGeneratorModel.LAVA_TICKS_PER_MB
                * CombustionGeneratorModel.LAVA_FE_PER_TICK;

        return List.of(
                solid("coal", List.of(new ItemStack(Items.COAL), new ItemStack(Items.CHARCOAL)), 1600),
                solid("coal_block", List.of(new ItemStack(Items.COAL_BLOCK)), 16000),
                solid("blaze_rod", List.of(new ItemStack(Items.BLAZE_ROD)), 2400),
                solid("wood", List.copyOf(woodFuels), 300),
                new FuelProfile(
                        "lava",
                        List.of(new ItemStack(Items.LAVA_BUCKET)),
                        true,
                        CombustionGeneratorModel.LAVA_FE_PER_TICK,
                        text("lava_stats",
                                CombustionGeneratorModel.LAVA_FE_PER_TICK,
                                CombustionGeneratorModel.LAVA_TICKS_PER_MB,
                                formatInt(lavaTotalFe))),
                new FuelProfile(
                        "dual",
                        List.of(new ItemStack(Items.COAL), new ItemStack(Items.CHARCOAL)),
                        true,
                        CombustionGeneratorModel.DUAL_FE_PER_TICK,
                        text("dual_stats", CombustionGeneratorModel.DUAL_FE_PER_TICK)));
    }

    private static FuelProfile solid(String key, List<ItemStack> inputs, int burnTicks) {
        int rate = CombustionGeneratorModel.SOLID_FE_PER_TICK;
        int seconds = burnTicks / 20;
        int totalFe = burnTicks * rate;
        return new FuelProfile(key, inputs, false, rate,
                text("solid_stats", rate, seconds, formatInt(totalFe)));
    }

    private static String formatInt(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("jei.quantumindustries.combustion." + key, args);
    }

    @Override public IRecipeType<FuelProfile> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("block.quantumindustries.combustion_generator"); }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return HEIGHT; }
    @Override public IDrawable getIcon() { return gui.createDrawableItemLike(ModBlocks.COMBUSTION_GENERATOR.get()); }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FuelProfile recipe, IFocusGroup focuses) {
        int nextX = 6;
        if (!recipe.itemInputs().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, nextX, 16).addItemStacks(recipe.itemInputs());
            nextX += 22;
        }
        if (recipe.usesLavaFluid()) {
            builder.addSlot(RecipeIngredientRole.INPUT, nextX, 16)
                    .add(Fluids.LAVA, CombustionGeneratorModel.LAVA_BUCKET_MB);
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, FuelProfile recipe, IFocusGroup focuses) {
        builder.addText(text("profile." + recipe.key()), WIDTH - 8, 10).setPosition(4, 2);
        builder.addDrawable(gui.getRecipeArrow()).setPosition(56, 17);
        builder.addText(text("rate", recipe.fePerTick()), WIDTH - 88, 10).setPosition(84, 20);
        builder.addText(recipe.detail(), WIDTH - 8, 12).setPosition(4, 38);
    }
}
