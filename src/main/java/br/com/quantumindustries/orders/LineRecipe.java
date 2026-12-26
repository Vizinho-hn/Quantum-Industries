package br.com.quantumindustries.orders;

import br.com.quantumindustries.recipe.GridSample;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/** Recipe facts for wired production lines. No modpack-specific ids, output substitutions or virtual machines. */
record LineRecipe(Kind kind, RecipeHolder<?> holder, ItemStack product, List<Slot> slots, int width, int height) {
    enum Kind {
        GRID("quantumindustries:quantum_computer"), TABLE("extendedcrafting:ultimate_table"),
        ASSEMBLY("energizedpower:assembling_machine"), INFUSION("thaumaturge:infusion_matrix"),
        ALLOY("energizedpower:alloy_furnace"), PRESS("energizedpower:compressor"), ENERGIZE("energizedpower:energizer"),
        SMELT("minecraft:furnace"), FILL("energizedpower:fluid_transposer");

        private final Identifier id;
        Kind(String id) { this.id = Identifier.parse(id); }
        boolean fabrication() { return this == ALLOY || this == PRESS || this == ENERGIZE; }
        Item icon() { return BuiltInRegistries.ITEM.getValue(id); }
        static Kind device(BlockState state) {
            var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (ALLOY.id.equals(id)) return ALLOY;
            if (PRESS.id.equals(id)) return PRESS;
            if (ENERGIZE.id.equals(id)) return ENERGIZE;
            if (FILL.id.equals(id)) return FILL;
            if (SMELT.id.equals(id) || id.getNamespace().equals("ironfurnaces") && id.getPath().endsWith("_furnace")
                    || id.getNamespace().equals("energizedpower") && id.getPath().equals("powered_furnace")) return SMELT;
            if (TABLE.id.equals(id)) return TABLE;
            if (ASSEMBLY.id.equals(id)) return ASSEMBLY;
            if (INFUSION.id.equals(id)) return INFUSION;
            return null;
        }
    }
    record Slot(Ingredient ingredient, int count) {
        static Slot one(Ingredient ingredient) { return new Slot(ingredient, ingredient == null ? 0 : 1); }
    }

    static final String PREFIX = "line/";
    String key() { return PREFIX + holder.id().identifier(); }
    boolean physical() { return kind != Kind.GRID && kind != Kind.TABLE; }

    /** Verify the exact stack components against the current recipe, not just item ids. */
    List<ItemStack> products(ServerLevel level, List<ItemStack> cells) {
        if (level.recipeAccess().byKey(holder.id()).map(RecipeHolder::value).orElse(null) != holder.value()) return List.of();
        return switch (kind) {
            case GRID -> {
                var input = CraftingInput.of(width, height, cells);
                var recipe = (CraftingRecipe)holder.value();
                if (!recipe.matches(input, level)) yield List.of();
                yield checked(recipe.assemble(input), recipe.getRemainingItems(input));
            }
            case SMELT -> LineFurnace.products(level, this, cells);
            case ALLOY, PRESS, ENERGIZE -> PoweredFabrication.products(level, this, cells);
            case FILL -> PoweredProcessing.products(level, this, cells);
            case TABLE -> ExtendedTable.products(level, this, cells);
            case INFUSION -> InfusionAltar.products(level, this, cells);
            case ASSEMBLY -> EnergizedAssembler.products(level, this, cells);
        };
    }
    List<ItemStack> checked(ItemStack made, List<ItemStack> returns) {
        if (!ItemStack.matches(product, made)) return List.of();
        var result = new ArrayList<ItemStack>();
        result.add(made.copy());
        for (var stack : returns) if (!stack.isEmpty()) result.add(stack.copy());
        return result;
    }

    /** The expensive index is shared for a recipe reload. Grid recipes are added only for live lines. */
    static final class Book {
        private static Book current;
        private final RecipeMap map;
        private final Map<Item, List<LineRecipe>> routes = new HashMap<>();
        private final Map<Item, List<GridSample.Entry>> grids = new HashMap<>();
        private final EnumSet<Kind> indexed = EnumSet.noneOf(Kind.class);
        private Book(RecipeMap map) { this.map = map; }
        static Book of(ServerLevel level, WorkshopNetwork network) {
            var recipes = level.recipeAccess().recipeMap();
            if (current == null || current.map != recipes) current = new Book(recipes);
            for (var kind : network.workstations().values()) current.index(kind);
            return current;
        }
        private void index(Kind kind) {
            if (!indexed.add(kind) || kind != Kind.SMELT && !ModList.get().isLoaded(kind.id.getNamespace())) return;
            switch (kind) {
                case SMELT -> LineFurnace.index(map, this::add);
                case ALLOY, PRESS, ENERGIZE -> PoweredFabrication.index(kind, map, this::add);
                case FILL -> PoweredProcessing.index(map, this::add);
                case TABLE -> ExtendedTable.index(map, this::add);
                case ASSEMBLY -> EnergizedAssembler.index(map, this::add);
                case INFUSION -> InfusionAltar.index(map, this::add);
                case GRID -> {
                    for (var entry : GridSample.all(map))
                        grids.computeIfAbsent(entry.sample().output().getItem(), k -> new ArrayList<>()).add(entry);
                }
            }
        }
        private void add(LineRecipe recipe) {
            if (!OrderStock.plain(recipe.product) || recipe.slots.isEmpty() || recipe.slots.size() > 81
                    || recipe.key().length() > 240 || recipe.slots.stream().noneMatch(s -> s.count > 0)) return;
            routes.computeIfAbsent(recipe.product.getItem(), k -> new ArrayList<>()).add(recipe);
        }
        void catalog(WorkshopNetwork network, Consumer<Item> add) {
            routes.forEach((item, paths) -> {
                for (var recipe : paths)
                    if (network.workstations().containsValue(recipe.kind)) { add.accept(item); break; }
            });
        }
        List<LineRecipe> roots(WorkshopNetwork network, Item item) {
            return routes.getOrDefault(item, List.of()).stream()
                    .filter(r -> network.workstations().containsValue(r.kind)).sorted(Comparator.comparing(LineRecipe::key)).toList();
        }
        List<LineRecipe> making(Item item) {
            index(Kind.GRID);
            // A large pack can have tens of thousands of recipes. Expand only products we actually need.
            var entries = grids.remove(item);
            if (entries != null) for (var entry : entries) {
                var sample = entry.sample();
                var slots = sample.cells().stream().map(i -> Slot.one(i.orElse(null))).toList();
                add(new LineRecipe(Kind.GRID, entry.holder(), sample.output(), slots, sample.width(), sample.height()));
            }
            return routes.getOrDefault(item, List.of());
        }
    }
}
