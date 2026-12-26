package br.com.quantumindustries.matter;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.material.AlloyCatalog;
import br.com.quantumindustries.material.CrushingCatalog;
import br.com.quantumindustries.material.FormingMaterials;
import br.com.quantumindustries.material.HeatTreatment;
import br.com.quantumindustries.production.Millwork;
import br.com.quantumindustries.production.PlantRecipe;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.recipe.GridSample;
import br.com.quantumindustries.recipe.ModRecipes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;

/**
 * Composition of every craftable item, derived from the recipes that make it. For each known process the
 * product never holds more than its ingredients, so taking an item apart and rebuilding it cannot gain matter.
 * Anything that depends on matter without a formula stays unknown and can neither be split nor assembled.
 */
public final class AtomicTable {
    /** One atom. Divisible by the usual batch sizes; every other division rounds down. */
    static final long ATOM = 65_536L * 42_525L;
    public static final int FE_PER_ATOM = 100, SPLIT_FE = 100;
    private static final int KINDS = ElementStock.SYMBOLS.size(), LATTICE = KINDS, PASSES = 64;
    private static final Set<String> SOURCES = Set.of("minecraft", QuantumIndustries.MODID);
    /** Atoms for a batch and the condensate that locks a diamond lattice. */
    public record Bill(Map<String, Integer> atoms, int reagent) {
        public Bill { atoms = Map.copyOf(atoms); }
        public int total() { return atoms.values().stream().mapToInt(Integer::intValue).sum(); }
        public int energy() { return total() * FE_PER_ATOM; }
    }
    private record Input(List<Item> options, int count) {}
    private record Process(Item output, int count, List<Input> inputs, Map<Item, Integer> returned, long[] extra) {}

    private static RecipeMap source;
    private static AtomicTable current;
    private final Map<Item, long[]> formulas = new HashMap<>();

    public static AtomicTable of(ServerLevel level) {
        var recipes = level.recipeAccess().recipeMap();
        if (source != recipes) {
            current = new AtomicTable(level, recipes);
            source = recipes;
        }
        return current;
    }

    public boolean known(Item item) { return formulas.containsKey(item); }
    /** What the assembler charges. Fractions of an atom are always paid in full. */
    public Bill cost(Item item, int count) {
        var formula = formulas.get(item);
        if (formula == null || count < 1) return null;
        var atoms = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < KINDS; i++) {
            int n = Math.toIntExact(Math.ceilDiv(formula[i] * count, ATOM));
            if (n > 0) atoms.put(ElementStock.SYMBOLS.get(i), n);
        }
        return atoms.isEmpty() ? null : new Bill(atoms, Math.toIntExact(Math.ceilDiv(formula[LATTICE] * count, ATOM)));
    }
    /** A terminal order can require multiple assembler cycles for items with a small stack limit. */
    public Bill orderCost(Item item, int count) {
        if (count < 1 || count > 64) return null;
        int limit = new ItemStack(item).getMaxStackSize();
        if (count <= limit) return cost(item, count);
        var atoms = new LinkedHashMap<String, Integer>();
        int reagent = 0;
        for (int left = count; left > 0; left -= limit) {
            var bill = cost(item, Math.min(left, limit));
            if (bill == null) return null;
            bill.atoms().forEach((symbol, units) -> atoms.merge(symbol, units, Integer::sum));
            reagent += bill.reagent();
        }
        return new Bill(atoms, reagent);
    }

    /** What the decomposer returns. Fractions are lost, so a full batch is worth waiting for. */
    public Map<String, Integer> split(Item item, int count) {
        var formula = formulas.get(item);
        var atoms = new LinkedHashMap<String, Integer>();
        if (formula != null) for (int i = 0; i < KINDS; i++) {
            int n = Math.toIntExact(formula[i] * count / ATOM);
            if (n > 0) atoms.put(ElementStock.SYMBOLS.get(i), n);
        }
        return atoms;
    }
    /** Smallest batch that comes apart without losing a fraction, or a full stack. */
    public int batch(Item item) {
        var formula = formulas.get(item);
        int limit = Math.min(64, new ItemStack(item).getMaxStackSize());
        if (formula != null) for (int n = 1; n < limit; n++) {
            boolean whole = true;
            for (int i = 0; i < KINDS && whole; i++) whole = formula[i] * n % ATOM == 0;
            if (whole) return n;
        }
        return limit;
    }

    private final Map<Item, long[]> bases = new HashMap<>();
    private void base(Item item, Object... parts) {
        if (item == Items.AIR) return;
        bases.put(item, atoms(parts));
    }
    private static long[] atoms(Object... parts) {
        var formula = new long[KINDS + 1];
        for (int i = 0; i < parts.length; i += 2) formula[ElementStock.SYMBOLS.indexOf((String) parts[i])] = (int) parts[i + 1] * ATOM;
        return formula;
    }
    private static final Map<String, String> METALS = Map.ofEntries(Map.entry("tin", "Sn"), Map.entry("zinc", "Zn"),
            Map.entry("lead", "Pb"), Map.entry("nickel", "Ni"), Map.entry("silver", "Ag"), Map.entry("aluminum", "Al"),
            Map.entry("uranium", "U"), Map.entry("osmium", "Os"), Map.entry("platinum", "Pt"), Map.entry("tungsten", "W"),
            Map.entry("titanium", "Ti"), Map.entry("cobalt", "Co"));
    private void bases() {
        base(Items.COPPER_INGOT, "Cu", 1);
        base(Items.IRON_INGOT, "Fe", 1);
        base(Items.GOLD_INGOT, "Au", 1);
        METALS.forEach((metal, symbol) -> {
            if (ModItems.INGOTS.containsKey(metal)) base(ModItems.INGOTS.get(metal).get(), symbol, 1);
        });
        for (var material : MatterMaterial.values()) {
            if (material == MatterMaterial.OXYGEN) continue;
            var formula = new long[KINDS + 1];
            material.units().forEach((symbol, n) -> formula[ElementStock.SYMBOLS.indexOf(symbol)] = n * ATOM);
            if (!material.reagent().isEmpty()) formula[LATTICE] = ATOM;
            bases.put(material.item(), formula);
        }
        base(Items.COAL, "C", 2);
        base(Items.CHARCOAL, "C", 1);
        base(Items.REDSTONE, "Rs", 1);
        base(Items.LAPIS_LAZULI, "Lz", 1);
        for (var rock : List.of(Items.AMETHYST_SHARD, Items.SAND, Items.RED_SAND, Items.GRAVEL, Items.DIRT, Items.FLINT,
                Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.BLACKSTONE, Items.BASALT, Items.TUFF, Items.OBSIDIAN))
            base(rock, "Si", 1, "O", 2);
        base(Items.CLAY_BALL, "Si", 1, "O", 2, "H", 1);
        base(Items.CALCITE, "Ca", 1, "C", 1, "O", 3);
        base(Items.SNOWBALL, "H", 2, "O", 1);
        base(Items.ICE, "H", 2, "O", 1);
        base(Items.BONE, "Ca", 4);
        base(Items.GUNPOWDER, "S", 1, "N", 1, "C", 1);
        base(Items.STRING, "C", 1, "H", 1, "O", 1, "N", 1);
        base(Items.FEATHER, "C", 1, "H", 1, "O", 1, "N", 1);
        base(Items.LEATHER, "C", 2, "H", 2, "O", 1, "N", 1);
        if (ModItems.CHEMICAL_PRODUCTS.containsKey("sulfur")) base(ModItems.CHEMICAL_PRODUCTS.get("sulfur").get(), "S", 1);
        for (var plant : List.of(Items.BAMBOO, Items.WHEAT, Items.SUGAR_CANE, Items.CACTUS, Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS,
                Items.MELON_SEEDS, Items.BEETROOT_SEEDS, Items.SUNFLOWER, Items.APPLE, Items.POTATO, Items.CARROT, Items.BEETROOT,
                Items.KELP, Items.PUMPKIN, Items.MELON_SLICE, Items.SLIME_BALL, Items.VINE))
            base(plant, "C", 1, "H", 2, "O", 1);
        // A sawing residue. Without atoms of its own, a log is worth exactly the planks it gives.
        base(ModItems.WOOD_PULP.get());
        for (Holder<Item> log : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.LOGS)) base(log.value(), "C", 1, "H", 2, "O", 1);
    }
    /** Raw stock is never a product to be pieced together from its own blocks or nuggets. */
    public boolean raw(Item item) { return bases.containsKey(item); }

    private AtomicTable(ServerLevel level, RecipeMap recipes) {
        bases();
        var processes = processes(level, recipes);
        bases.forEach((item, formula) -> formulas.put(item, formula.clone()));
        boolean changed = true;
        for (int pass = 0; changed && pass < PASSES; pass++) {
            changed = false;
            for (var process : processes) changed |= relax(process);
        }
        // A cycle that keeps shrinking would be a duplication route. Leave those items without a formula.
        while (changed) {
            changed = false;
            for (var process : processes) if (formulas.containsKey(process.output) && relax(process)) {
                formulas.remove(process.output);
                changed = true;
            }
            processes.removeIf(p -> !formulas.containsKey(p.output) && !bases.containsKey(p.output));
        }
        formulas.values().removeIf(formula -> {
            for (int i = 0; i < KINDS; i++) if (formula[i] > 0) return false;
            return true;
        });
    }
    private boolean relax(Process process) {
        var total = process.extra == null ? new long[KINDS + 1] : process.extra.clone();
        for (var input : process.inputs) {
            long[] least = null;
            for (var option : input.options) {
                var formula = formulas.get(option);
                if (formula == null) continue;
                if (least == null) least = formula.clone();
                else for (int i = 0; i <= KINDS; i++) least[i] = Math.min(least[i], formula[i]);
            }
            if (least == null) return false;
            for (int i = 0; i <= KINDS; i++) total[i] += least[i] * input.count;
        }
        process.returned.forEach((item, count) -> {
            var formula = formulas.get(item);
            if (formula != null) for (int i = 0; i <= KINDS; i++) total[i] = Math.max(0, total[i] - formula[i] * count);
        });
        for (int i = 0; i <= KINDS; i++) total[i] /= process.count;
        var old = formulas.get(process.output);
        if (old == null) {
            formulas.put(process.output, total);
            return true;
        }
        boolean lower = false;
        for (int i = 0; i <= KINDS; i++) if (total[i] < old[i]) {
            old[i] = total[i];
            lower = true;
        }
        return lower;
    }

    private static Input one(ItemStack stack) { return new Input(List.of(stack.getItem()), stack.getCount()); }
    private static boolean plain(ItemStack stack) {
        return !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, new ItemStack(stack.getItem()));
    }
    private static void add(List<Process> list, ItemStack output, List<Input> inputs, ItemStack... returned) {
        if (!plain(output) || !SOURCES.contains(BuiltInRegistries.ITEM.getKey(output.getItem()).getNamespace())
                || inputs.stream().anyMatch(input -> input.options.isEmpty())) return;
        var back = new HashMap<Item, Integer>();
        for (var stack : returned) if (!stack.isEmpty()) back.merge(stack.getItem(), stack.getCount(), Integer::sum);
        list.add(new Process(output.getItem(), output.getCount(), inputs, back, null));
    }
    public static List<Item> options(Ingredient ingredient) {
        return ingredient.isCustom() ? List.of() : ingredient.items().map(Holder::value).toList();
    }
    private static ItemStack remainder(Item item) {
        var left = item.getCraftingRemainder();
        return left == null ? ItemStack.EMPTY : left.create();
    }

    private static List<Process> processes(ServerLevel level, RecipeMap recipes) {
        var list = new ArrayList<Process>();
        for (var entry : GridSample.all(recipes)) {
            var sample = entry.sample();
            if (!SOURCES.contains(BuiltInRegistries.ITEM.getKey(sample.output().getItem()).getNamespace())) continue;
            var inputs = sample.cells().stream().flatMap(java.util.Optional::stream)
                    .map(part -> new Input(options(part), 1)).toList();
            if (inputs.isEmpty() || inputs.stream().anyMatch(input -> input.options.isEmpty())) continue;
            var left = inputs.stream().map(input -> remainder(input.options.getFirst())).toArray(ItemStack[]::new);
            add(list, sample.output(), inputs, left);
        }
        for (var type : List.of(RecipeType.SMELTING, RecipeType.BLASTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING,
                RecipeType.STONECUTTING)) single(list, recipes, type);
        for (var holder : PlantRecipe.all(level)) {
            var recipe = holder.value();
            // Air is drawn from the world, so a collector has no complete bill of materials.
            if (recipe.station() == Station.ATMOSPHERIC_COLLECTOR) continue;
            var inputs = new ArrayList<Input>();
            for (int i = 0; i < 2; i++) if (!recipe.stack(i).isEmpty()) inputs.add(one(recipe.stack(i)));
            add(list, recipe.stack(2), inputs, recipe.stack(3));
        }
        var pulp = new ItemStack(ModItems.WOOD_PULP.get());
        for (var holder : recipes.byType(ModRecipes.MECHANICAL_PROCESSING_TYPE.get())) {
            var recipe = holder.value();
            for (var log : recipe.inputs()) {
                add(list, recipe.result(), List.of(new Input(List.of(log), 1)));
                add(list, recipe.result().copyWithCount(ElectricSawmillBlockEntity.YIELD), List.of(new Input(List.of(log), 1)), pulp);
            }
        }
        for (var alloy : AlloyCatalog.RECIPES) add(list, alloy.assemble(), List.of(
                new Input(alloy.inputsA().stream().map(java.util.function.Supplier::get).toList(), alloy.countA()),
                new Input(alloy.inputsB().stream().map(java.util.function.Supplier::get).toList(), alloy.countB())));
        for (var batch : Millwork.BATCHES)
            add(list, batch.result(), List.of(new Input(List.of(batch.input().asItem()), batch.amount())));
        var graphite = ModItems.CHEMICAL_PRODUCTS.get("graphite").get();
        for (var coal : List.of(Items.COAL, Items.CHARCOAL)) add(list, new ItemStack(graphite), List.of(new Input(List.of(coal), 1)));
        var bottle = new Input(List.of(Items.GLASS_BOTTLE), 1);
        for (var reagent : List.of(Items.LAPIS_LAZULI, ModItems.CHEMICAL_PRODUCTS.get("sulfur").get()))
            add(list, new ItemStack(ModItems.GALVANIC_ELECTROLYTE.get()), List.of(new Input(List.of(reagent), 1), bottle));
        for (var item : BuiltInRegistries.ITEM) {
            var stack = new ItemStack(item);
            if (stack.isEmpty()) continue;
            var input = List.of(one(stack));
            add(list, CrushingCatalog.resultFor(stack), input);
            add(list, WireDrawingBenchBlockEntity.resultForSheet(stack), input);
            add(list, FormingMaterials.manualResult(stack), input);
            add(list, FormingMaterials.pressResult(stack), input);
            if (stack.is(ItemTags.PLANKS) || stack.is(Items.BAMBOO)) add(list, pulp, input);
            if (HeatTreatment.isHeated(stack)) {
                add(list, HeatTreatment.cooled(stack), input);
                add(list, stack, List.of(one(HeatTreatment.cooled(stack))));
            }
        }
        // Filled cylinders are the shell plus the gas they carry.
        var shell = List.of(new Input(List.of(ModItems.EMPTY_CYLINDER.get()), 1));
        list.add(new Process(ModItems.OXYGEN_CYLINDER.get(), 1, shell, Map.of(), atoms("O", 2)));
        list.add(new Process(ModItems.NITROGEN_CYLINDER.get(), 1, shell, Map.of(), atoms("N", 2)));
        return list;
    }
    private static <T extends SingleItemRecipe> void single(List<Process> list, RecipeMap recipes, RecipeType<T> type) {
        for (var holder : recipes.byType(type)) {
            var recipe = holder.value();
            var options = options(recipe.input());
            if (!options.isEmpty()) add(list, recipe.assemble(new SingleRecipeInput(new ItemStack(options.getFirst()))),
                    List.of(new Input(options, 1)));
        }
    }
}
