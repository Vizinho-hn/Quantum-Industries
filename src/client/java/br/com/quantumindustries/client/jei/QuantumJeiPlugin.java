package br.com.quantumindustries.client.jei;

import br.com.quantumindustries.client.MechanicalRecipeCache;
import br.com.quantumindustries.client.QuantumGuidebookScreen;
import br.com.quantumindustries.client.codex.CodexJeiBridge;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.client.production.PlantRecipes;
import br.com.quantumindustries.client.matter.MatterRecipes;
import br.com.quantumindustries.research.MaterialBlueprintItem;
import br.com.quantumindustries.research.MaterialBlueprint;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.material.AlloyCatalog;
import br.com.quantumindustries.material.CrushingCatalog;
import br.com.quantumindustries.material.FormingMaterials;
import br.com.quantumindustries.material.HeatTreatment;
import br.com.quantumindustries.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

/** Optional client-only recipe viewer; processing and research remain server-owned. */
@JeiPlugin
public final class QuantumJeiPlugin implements IModPlugin {
    private static final List<String> MACHINES = List.of("electric_sawmill", "mechanical_sawmill", "jaw_crusher",
            "bellows_alloy_kiln", "electric_alloy_smelter", "forming_bench",
            "electromechanical_press", "wire_drawing_bench", "bellows_brazier",
            "settling_vat", "manual_grain_mill", "stone_mill", "screw_press");

    record Process(List<List<ItemStack>> inputs, ItemStack output) {}

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("quantumindustries", path); }
    private static Item machine(String name) { return BuiltInRegistries.ITEM.getValue(id(name)); }
    private static IRecipeType<Process> type(String name) { return IRecipeType.create(id(name), Process.class); }

    @Override public Identifier getPluginUid() { return id("jei"); }

    @Override public void registerRecipeTransferHandlers(mezz.jei.api.registration.IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new TerminalRecipeTransfer(registration.getTransferHelper()),
                mezz.jei.api.constants.RecipeTypes.CRAFTING);
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiScreenHandler(br.com.quantumindustries.client.engineering.EngineeringScreen.class, screen -> null);
        registration.addGuiContainerHandler(br.com.quantumindustries.client.engineering.EngineeringScreen.class,
                new IGuiContainerHandler<>() {
                    @Override public List<Rect2i> getGuiExtraAreas(br.com.quantumindustries.client.engineering.EngineeringScreen screen) {
                        return List.of(new Rect2i(0, 0, screen.width, screen.height));
                    }
                });
        registration.addGenericGuiContainerHandler(br.com.quantumindustries.client.gui.VisorScreen.class,
                new IGuiContainerHandler<br.com.quantumindustries.client.gui.VisorScreen<?>>() {
                    @Override public List<Rect2i> getGuiExtraAreas(br.com.quantumindustries.client.gui.VisorScreen<?> screen) { return screen.tabArea(); }
                });
        registration.addGenericGuiContainerHandler(br.com.quantumindustries.client.gui.PanelScreen.class,
                new IGuiContainerHandler<br.com.quantumindustries.client.gui.PanelScreen<?>>() {
                    @Override public List<Rect2i> getGuiExtraAreas(br.com.quantumindustries.client.gui.PanelScreen<?> screen) { return screen.tabArea(); }
                });
        registration.addGuiContainerHandler(br.com.quantumindustries.client.gui.ComputerScreen.class,
                new IGuiContainerHandler<>() {
                    @Override public List<Rect2i> getGuiExtraAreas(br.com.quantumindustries.client.gui.ComputerScreen screen) { return List.of(screen.occupied()); }
                });
        // Hide JEI overlays (ingredient list, bookmarks, and corner buttons) specifically on Quantum Codex.
        registration.addGuiScreenHandler(QuantumGuidebookScreen.class, screen -> null);
        registration.addGuiContainerHandler(QuantumGuidebookScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(QuantumGuidebookScreen screen) {
                return List.of(new Rect2i(0, 0, screen.width, screen.height));
            }
        });
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        CodexJeiBridge.installProcesses(name -> {
            IRecipeType<?> category = switch (name) {
                case "matter_decomposer" -> AtomicCategory.SPLIT;
                case "matter_assembler" -> AtomicCategory.BUILD;
                case "atomic_bank" -> AtomicCategory.BUILD;
                case "biomass_vat" -> BiofuelCategory.VAT;
                case "biofuel_generator" -> BiofuelCategory.ENGINE;
                case "thermal_generator" -> ThermalGeneratorCategory.TYPE;
                case "combustion_generator" -> CombustionGeneratorCategory.TYPE;
                case "thermoelectric_generator" -> ThermoelectricCategory.TYPE;
                case "electric_furnace" -> RecipeTypes.SMELTING;
                default -> MACHINES.contains(name) ? type(name) : PlantCategory.byName(name);
            };
            return category == null ? null : () -> runtime.getRecipesGui().showTypes(List.of(category));
        });
        CodexJeiBridge.install(stack -> {
            var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack);
            runtime.getRecipesGui().show(focus);
            return true;
        });
    }

    @Override public void onRuntimeUnavailable() {
        CodexJeiBridge.clear();
    }

    @Override public void registerItemSubtypes(mezz.jei.api.registration.ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(ModItems.MATERIAL_BLUEPRINT.get(), (card, context) ->
                MaterialBlueprintItem.read(card).map(MaterialBlueprint::materialId).orElse(null));
    }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new AtomicCategory(gui, false), new AtomicCategory(gui, true));
        for (var station : Station.values())
            registration.addRecipeCategories(new PlantCategory(registration.getJeiHelpers().getGuiHelper(), station));
        registration.addRecipeCategories(new BiofuelCategory(registration.getJeiHelpers().getGuiHelper(), false),
                new BiofuelCategory(registration.getJeiHelpers().getGuiHelper(), true));
        registration.addRecipeCategories(new ThermoelectricCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new CombustionGeneratorCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new ThermalGeneratorCategory(registration.getJeiHelpers().getGuiHelper()));
        for (String name : MACHINES) {
            registration.addRecipeCategories(new Category(name, registration.getJeiHelpers().getGuiHelper()));
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(AtomicCategory.SPLIT, ModBlocks.MATTER_DECOMPOSER.get());
        registration.addCraftingStation(AtomicCategory.SPLIT, ModBlocks.ATOMIC_BANK.get());
        registration.addCraftingStation(AtomicCategory.BUILD, ModBlocks.MATTER_ASSEMBLER.get());
        registration.addCraftingStation(AtomicCategory.BUILD, ModBlocks.ATOMIC_BANK.get());
        for (var station : Station.values())
            registration.addCraftingStation(PlantCategory.type(station), station.block());
        registration.addCraftingStation(BiofuelCategory.VAT, ModItems.BIOMASS_VAT.get());
        registration.addCraftingStation(BiofuelCategory.ENGINE, ModItems.BIOFUEL_GENERATOR.get());
        registration.addCraftingStation(ThermoelectricCategory.TYPE, ModItems.THERMOELECTRIC_GENERATOR.get());
        registration.addCraftingStation(CombustionGeneratorCategory.TYPE, ModBlocks.COMBUSTION_GENERATOR.get());
        registration.addCraftingStation(ThermalGeneratorCategory.TYPE, ModItems.THERMAL_GENERATOR.get());
        registration.addCraftingStation(RecipeTypes.SMELTING, ModBlocks.ELECTRIC_FURNACE.get());
        for (String name : MACHINES) registration.addCraftingStation(type(name), machine(name));
    }

    private static List<ItemStack> alternatives(List<Supplier<Item>> items, int count) {
        return items.stream().map(item -> new ItemStack(item.get(), count)).toList();
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        var rates = MatterRecipes.rates();
        registration.addRecipes(AtomicCategory.SPLIT, List.copyOf(rates.recovery().values()));
        registration.addRecipes(AtomicCategory.BUILD, List.copyOf(rates.synthesis().values()));
        for (var station : Station.values())
            registration.addRecipes(PlantCategory.type(station), PlantRecipes.forStation(station));
        registration.addRecipes(ThermoelectricCategory.TYPE, List.of(ThermoelectricCategory.Table.INSTANCE));
        registration.addRecipes(CombustionGeneratorCategory.TYPE, CombustionGeneratorCategory.profiles());
        registration.addRecipes(ThermalGeneratorCategory.TYPE, ThermalGeneratorCategory.profiles());
        registration.addRecipes(type("mechanical_sawmill"), MechanicalRecipeCache.all().stream()
                .map(recipe -> new Process(List.of(recipe.inputs().stream().map(ItemStack::new).toList()), recipe.result()))
                .toList());
        registration.addRecipes(type("electric_sawmill"), MechanicalRecipeCache.all().stream()
                .map(recipe -> new Process(List.of(recipe.inputs().stream().map(ItemStack::new).toList()), recipe.result().copyWithCount(ElectricSawmillBlockEntity.YIELD))).toList());
        for (String name : List.of("bellows_alloy_kiln", "electric_alloy_smelter")) {
            registration.addRecipes(type(name), AlloyCatalog.RECIPES.stream()
                    .map(recipe -> new Process(List.of(alternatives(recipe.inputsA(), recipe.countA()),
                            alternatives(recipe.inputsB(), recipe.countB())), recipe.assemble())).toList());
        }
        List<Process> crushing = new ArrayList<>(), forming = new ArrayList<>(), press = new ArrayList<>(), drawing = new ArrayList<>();
        List<Process> heating = new ArrayList<>();
        List<ItemStack> millPlanks = new ArrayList<>();
        List<ItemStack> scraps = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack input = new ItemStack(item);
            if (BiofuelMachineBlockEntity.acceptsBiomass(input)) scraps.add(input);
            add(crushing, input, CrushingCatalog.resultFor(input));
            add(drawing, input, WireDrawingBenchBlockEntity.resultForSheet(input));
            add(forming, input, FormingMaterials.manualResult(input));
            add(press, input, FormingMaterials.pressResult(input));
            if (input.is(net.minecraft.tags.ItemTags.PLANKS)) millPlanks.add(input);
            if (HeatTreatment.isHeated(input)) add(heating, HeatTreatment.cooled(input), input);
        }
        registration.addRecipes(BiofuelCategory.VAT, List.of(new BiofuelCategory.Batch(List.copyOf(scraps))));
        registration.addRecipes(BiofuelCategory.ENGINE, List.of(new BiofuelCategory.Batch(List.of())));
        registration.addRecipes(type("jaw_crusher"), crushing);
        registration.addRecipes(type("forming_bench"), forming);
        registration.addRecipes(type("electromechanical_press"), press);
        registration.addRecipes(type("wire_drawing_bench"), drawing);
        registration.addRecipes(type("bellows_brazier"), heating);
        List<Process> milling = new ArrayList<>();
        milling.add(new Process(List.of(List.of(new ItemStack(Items.WHEAT))), new ItemStack(ModItems.FLOUR.get())));
        if (!millPlanks.isEmpty()) {
            milling.add(new Process(List.of(millPlanks), new ItemStack(ModItems.WOOD_PULP.get())));
        }
        milling.add(new Process(List.of(List.of(new ItemStack(Items.BAMBOO))), new ItemStack(ModItems.WOOD_PULP.get())));
        if (ModItems.CHEMICAL_PRODUCTS.containsKey("graphite")) {
            milling.add(new Process(
                    List.of(List.of(new ItemStack(Items.COAL), new ItemStack(Items.CHARCOAL))),
                    new ItemStack(ModItems.CHEMICAL_PRODUCTS.get("graphite").get())));
        }
        registration.addRecipes(type("manual_grain_mill"), milling);
        for (String name : List.of("stone_mill", "screw_press")) {
            registration.addRecipes(type(name), br.com.quantumindustries.production.Millwork.BATCHES.stream()
                    .filter(batch -> batch.press() == name.equals("screw_press"))
                    .map(batch -> new Process(List.of(List.of(new ItemStack(batch.input(), batch.amount()))),
                            batch.result())).toList());
        }
        registration.addRecipes(type("settling_vat"), List.of(
                settling(Items.LAPIS_LAZULI, ModItems.GALVANIC_ELECTROLYTE.get()),
                settling(ModItems.CHEMICAL_PRODUCTS.get("sulfur").get(), ModItems.GALVANIC_ELECTROLYTE.get()),
                settling(ModItems.CHEMICAL_PRODUCTS.get("halite").get(), ModItems.HYDROCHLORIC_ACID.get())));
    }

    private static Process settling(Item reagent, Item result) {
        return new Process(List.of(List.of(new ItemStack(reagent)), List.of(new ItemStack(Items.GLASS_BOTTLE))),
                new ItemStack(result));
    }

    private static void add(List<Process> recipes, ItemStack input, ItemStack output) {
        if (!output.isEmpty()) recipes.add(new Process(List.of(List.of(input)), output));
    }

    private record Category(String name, IGuiHelper gui) implements IRecipeCategory<Process> {
        @Override public IRecipeType<Process> getRecipeType() { return type(name); }
        @Override public Component getTitle() { return Component.translatable("block.quantumindustries." + name); }
        @Override public int getWidth() { return 156; }
        @Override public int getHeight() { return name.equals("electric_sawmill")?48:38; }
        @Override public IDrawable getIcon() { return gui.createDrawableItemLike(machine(name)); }
        @Override public void createRecipeExtras(mezz.jei.api.gui.widgets.IRecipeExtrasBuilder builder,
                Process recipe, IFocusGroup focuses) {
            builder.addRecipeArrowWidget().setPosition(77, 10);
            if (name.equals("electric_sawmill")) {
                int seconds = ElectricSawmillBlockEntity.WORK_TICKS / 20;
                int totalFe = ElectricSawmillBlockEntity.WORK_TICKS * ElectricSawmillBlockEntity.FE_PER_TICK;
                builder.addText(
                        Component.translatable("jei.quantumindustries.electric_sawmill.energy",
                                seconds, totalFe, ElectricSawmillBlockEntity.FE_PER_TICK),
                        146, 10).setPosition(5, 32);
            }
        }
        @Override public void setRecipe(IRecipeLayoutBuilder builder, Process recipe, IFocusGroup focuses) {
            for (int i = 0; i < recipe.inputs().size(); i++) {
                builder.addSlot(RecipeIngredientRole.INPUT, 5 + i * 24, 10).addItemStacks(recipe.inputs().get(i));
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 107, 10).add(recipe.output());
            if (name.equals("electric_sawmill")) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 131, 10).add(ModItems.WOOD_PULP.get());
            }
            if (name.equals("settling_vat")) {
                builder.addSlot(RecipeIngredientRole.INPUT, 53, 10).add(Fluids.WATER, 1000);
                builder.addSlot(RecipeIngredientRole.OUTPUT, 131, 10).add(ModItems.PIGMENT_SEDIMENT.get());
            }
            if (name.equals("forming_bench")) {
                builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, 53, 10)
                        .add(machine("manual_hammer"));
            }
        }
    }
}
