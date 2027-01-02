package br.com.quantumindustries.orders;

import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.CabinetModule;
import br.com.quantumindustries.production.PlantRecipe;
import br.com.quantumindustries.recipe.ModRecipes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Runs a single validated workshop recipe recorded on the Cabinet's factory disk using pure server math.
 * Nothing is debited or delivered until the full batch duration finishes and every invariant is re-checked.
 */
public final class FactoryDiskRunner {
    public static final String DATA_KEY = "factory_line";
    private static final int RATE_WINDOW_TICKS = 200;
    private static final int RATE_SAMPLES = 8;

    public enum Kind {
        PLANT("plant"),
        GRID("grid");

        private final String id;
        Kind(String id) { this.id = id; }
        String id() { return id; }
        static Kind byId(String id) {
            for (var value : values()) if (value.id.equals(id)) return value;
            return null;
        }
    }

    public record Line(Kind kind, Identifier recipeId, int batches, List<ItemStack> inputs,
                       List<ItemStack> outputs, List<Identifier> cells, long energy, int cooling, int duration) {
        public Line {
            inputs = copyPlain(inputs);
            outputs = copyPlain(outputs);
            cells = List.copyOf(cells);
        }
        int outputTotal() {
            int sum = 0;
            for (var stack : outputs) sum += stack.getCount();
            return sum;
        }
        boolean matchesIdentity(Kind kind, Identifier id, int batches) {
            return this.kind == kind && this.recipeId.equals(id) && this.batches == batches;
        }
        boolean uses(Item item) {
            for (var stack : inputs) if (stack.is(item)) return true;
            return false;
        }
    }

    private record RateSample(long gameTime, int items, int duration) {}

    private int progress;
    private Identifier activeRecipe;
    private Kind activeKind;
    private int activeBatches;
    private int activeCooling;
    private boolean running;
    private long lastCompletedTick = Long.MIN_VALUE;
    /** The recipe book is only searched when the disk or the recipes change, or once a second. */
    private static final int CHECK_TICKS = 20;
    private CustomData checkedData;
    private Object checkedRecipes;
    private long checkAgain;
    private Line checkedLine;
    private final ArrayDeque<RateSample> samples = new ArrayDeque<>(RATE_SAMPLES);

    int progress() { return progress; }
    boolean running() { return running; }
    int heatLoad() { return running ? activeCooling : 0; }
    boolean uses(Item item, Cabinet cabinet) {
        if (cabinet == null) return false;
        var line = readLine(cabinet.module(CabinetModule.FACTORY));
        return line != null && line.uses(item);
    }

    float rate(ServerLevel level) {
        if (samples.isEmpty()) return 0f;
        long now = level.getGameTime();
        if (!running && (lastCompletedTick == Long.MIN_VALUE || now - lastCompletedTick > 2)) return 0f;
        long window = RATE_WINDOW_TICKS;
        while (!samples.isEmpty() && now - samples.peekFirst().gameTime > Math.max(window, samples.peekFirst().duration * 2L)) {
            samples.removeFirst();
        }
        if (samples.isEmpty()) return 0f;
        int items = 0, ticks = 0;
        for (var sample : samples) {
            items += sample.items;
            ticks += sample.duration;
        }
        return ticks <= 0 ? 0f : (float) items * 20f / ticks;
    }

    void suspend() {
        running = false;
    }

    void reset() {
        progress = 0;
        activeRecipe = null;
        activeKind = null;
        activeBatches = 0;
        activeCooling = 0;
        running = false;
    }

    void clearSamples() {
        samples.clear();
        lastCompletedTick = Long.MIN_VALUE;
    }

    public static boolean hasLine(ItemStack disk) {
        return !disk.isEmpty()
                && disk.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().contains(DATA_KEY);
    }

    public static ItemStack writeLine(ItemStack disk, Line line) {
        if (disk.isEmpty() || line == null || hasLine(disk)) return disk;
        var copy = disk.copy();
        var payload = toTag(line);
        CustomData.update(DataComponents.CUSTOM_DATA, copy, tag -> tag.put(DATA_KEY, payload));
        return copy;
    }

    public static ItemStack clearLine(ItemStack disk) {
        if (disk.isEmpty() || !hasLine(disk)) return disk;
        var copy = disk.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, copy, tag -> tag.remove(DATA_KEY));
        return copy;
    }

    public static Line readLine(ItemStack disk) {
        if (disk.isEmpty()) return null;
        var root = disk.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var tag = root.getCompound(DATA_KEY).orElse(null);
        if (tag == null) return null;
        var kind = Kind.byId(tag.getStringOr("kind", ""));
        var idText = tag.getStringOr("recipe", "");
        var recipeId = idText.isEmpty() ? null : Identifier.tryParse(idText);
        int batches = tag.getIntOr("batches", 0);
        long energy = tag.getLongOr("fe", -1L);
        int cooling = tag.getIntOr("cooling", -1);
        int duration = tag.getIntOr("duration", 0);
        if (kind == null || recipeId == null || batches < 1 || energy < 0 || cooling < 0 || duration < 1) return null;
        var inputs = readStacks(tag.getListOrEmpty("inputs"));
        var outputs = readStacks(tag.getListOrEmpty("outputs"));
        if (inputs == null || outputs == null || inputs.isEmpty() || outputs.isEmpty()) return null;
        var cells = new ArrayList<Identifier>();
        for (var entry : tag.getListOrEmpty("cells")) {
            var id = Identifier.tryParse(entry.asString().orElse(""));
            if (id == null) return null;
            cells.add(id);
        }
        return new Line(kind, recipeId, batches, inputs, outputs, cells, energy, cooling, duration);
    }

    private static CompoundTag toTag(Line line) {
        var tag = new CompoundTag();
        tag.putString("kind", line.kind.id());
        tag.putString("recipe", line.recipeId.toString());
        tag.putInt("batches", line.batches);
        tag.put("inputs", writeStacks(line.inputs));
        tag.put("outputs", writeStacks(line.outputs));
        if (!line.cells.isEmpty()) {
            var list = new ListTag();
            for (var cell : line.cells) list.add(StringTag.valueOf(cell.toString()));
            tag.put("cells", list);
        }
        tag.putLong("fe", line.energy);
        tag.putInt("cooling", line.cooling);
        tag.putInt("duration", line.duration);
        return tag;
    }

    private static ListTag writeStacks(List<ItemStack> stacks) {
        var list = new ListTag();
        for (var stack : stacks) {
            if (stack.isEmpty()) continue;
            var entry = new CompoundTag();
            entry.putString("id", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            entry.putInt("count", stack.getCount());
            list.add(entry);
        }
        return list;
    }

    private static List<ItemStack> readStacks(ListTag list) {
        var result = new ArrayList<ItemStack>(list.size());
        for (Tag raw : list) {
            var entry = raw.asCompound().orElse(null);
            if (entry == null) return null;
            var id = Identifier.tryParse(entry.getStringOr("id", ""));
            int count = entry.getIntOr("count", 0);
            if (id == null || count < 1) return null;
            var item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) return null;
            var stack = new ItemStack(item, count);
            if (!OrderStock.plain(stack)) return null;
            result.add(stack);
        }
        return result;
    }

    private static List<ItemStack> copyPlain(List<ItemStack> stacks) {
        var merged = new HashMap<Item, Integer>();
        for (var stack : stacks) {
            if (stack.isEmpty() || !OrderStock.plain(stack)) continue;
            merged.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        var result = new ArrayList<ItemStack>(merged.size());
        merged.entrySet().stream()
                .sorted(java.util.Comparator.comparing(e -> BuiltInRegistries.ITEM.getKey(e.getKey()).toString()))
                .forEach(e -> result.add(new ItemStack(e.getKey(), e.getValue())));
        return List.copyOf(result);
    }

    /** The recorded line, or null when the disk no longer matches a real recipe. */
    private Line validLine(ServerLevel level, ItemStack disk, boolean force) {
        var data = disk.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        Object recipes = level.recipeAccess().recipeMap();
        long now = level.getGameTime();
        if (force || recipes != checkedRecipes || now >= checkAgain || !data.equals(checkedData)) {
            var line = readLine(disk);
            checkedLine = line != null && recipeValid(level, line) ? line : null;
            checkedData = data;
            checkedRecipes = recipes;
            checkAgain = now + CHECK_TICKS;
        }
        return checkedLine;
    }

    static boolean recipeValid(ServerLevel level, Line line) {
        if (line == null || line.batches < 1 || line.inputs.isEmpty() || line.outputs.isEmpty()) return false;
        if (line.kind == Kind.PLANT) return plantValid(level, line);
        return gridValid(level, line);
    }

    private static boolean plantValid(ServerLevel level, Line line) {
        RecipeHolder<PlantRecipe> found = null;
        for (var holder : level.recipeAccess().recipeMap().byType(ModRecipes.PLANT_TYPE.get())) {
            if (holder.id().identifier().equals(line.recipeId)) {
                found = holder;
                break;
            }
        }
        if (found == null) return false;
        var recipe = found.value();
        if (!recipe.available(level)) return false;
        var expectedIn = new HashMap<Item, Integer>();
        for (int slot = 0; slot < 2; slot++) {
            var stack = recipe.stack(slot);
            if (stack.isEmpty()) continue;
            if (!OrderStock.plain(stack)) return false;
            expectedIn.merge(stack.getItem(), stack.getCount() * line.batches, Integer::sum);
        }
        var expectedOut = new HashMap<Item, Integer>();
        for (int slot = 2; slot < 4; slot++) {
            var stack = recipe.stack(slot);
            if (stack.isEmpty()) continue;
            if (!OrderStock.plain(stack)) return false;
            expectedOut.merge(stack.getItem(), stack.getCount() * line.batches, Integer::sum);
        }
        return sameCounts(expectedIn, line.inputs) && sameCounts(expectedOut, line.outputs);
    }

    private static boolean gridValid(ServerLevel level, Line line) {
        var key = line.recipeId.toString();
        CraftBook.Craft match = null;
        for (var list : CraftBook.of(level).products()) {
            for (var craft : CraftBook.of(level).making(list)) {
                if (craft.key().equals(key)) {
                    match = craft;
                    break;
                }
            }
            if (match != null) break;
        }
        if (match == null || line.cells.size() != match.groups().size()) return false;
        var chosen = new ArrayList<Item>(line.cells.size());
        for (var id : line.cells) {
            var item = BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) return false;
            chosen.add(item);
        }
        var result = match.run(level, chosen);
        if (result == null || !OrderStock.plain(result.output())) return false;
        var expectedIn = new HashMap<Item, Integer>();
        for (int i = 0; i < chosen.size(); i++)
            expectedIn.merge(chosen.get(i), match.groups().get(i).count() * line.batches, Integer::sum);
        var expectedOut = new HashMap<Item, Integer>();
        expectedOut.merge(result.output().getItem(), result.output().getCount() * line.batches, Integer::sum);
        for (var back : result.returned()) {
            if (!OrderStock.plain(back)) return false;
            expectedOut.merge(back.getItem(), back.getCount() * line.batches, Integer::sum);
        }
        return sameCounts(expectedIn, line.inputs) && sameCounts(expectedOut, line.outputs);
    }

    private static boolean sameCounts(Map<Item, Integer> expected, List<ItemStack> recorded) {
        var actual = new HashMap<Item, Integer>();
        for (var stack : recorded) {
            if (stack.isEmpty() || !OrderStock.plain(stack)) return false;
            actual.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return expected.equals(actual);
    }

    private static ItemStack[] withdrawWithReserves(OrderStock goods, List<ItemStack> inputs, Map<Item, Integer> reserves) {
        var after = goods.afterWithdrawal(inputs);
        if (after == null) return null;
        for (var need : inputs) {
            if (need.isEmpty()) continue;
            int minKeep = reserves.getOrDefault(need.getItem(), 0);
            if (minKeep <= 0) continue;
            int leftInShelf = 0;
            for (var stack : after) if (stack.is(need.getItem()) && OrderStock.plain(stack)) leftInShelf += stack.getCount();
            int inOutput = goods.count(need.getItem(), true);
            if (leftInShelf + inOutput < minKeep) return null;
        }
        return after;
    }

    private static ItemStack[] depositOutputs(OrderStock goods, List<ItemStack> outputs) {
        var copy = new ItemStack[OrderStock.OUTPUTS];
        for (int i = 0; i < OrderStock.OUTPUTS; i++) copy[i] = goods.getItem(OrderStock.INPUTS + i).copy();
        for (var entry : outputs) {
            int left = entry.getCount();
            if (entry.isEmpty()) continue;
            for (int pass = 0; pass < 2 && left > 0; pass++) {
                for (int i = 0; i < OrderStock.OUTPUTS && left > 0; i++) {
                    boolean vacant = copy[i].isEmpty();
                    if ((pass == 1) != vacant || !vacant && !ItemStack.isSameItemSameComponents(copy[i], entry)) continue;
                    int amount = Math.min(left, entry.getMaxStackSize() - copy[i].getCount());
                    if (amount <= 0) continue;
                    if (vacant) copy[i] = entry.copyWithCount(amount);
                    else copy[i].grow(amount);
                    left -= amount;
                }
            }
            if (left > 0) return null;
        }
        return copy;
    }

    void tick(ServerLevel level, QuantumComputer cpu, Cabinet cabinet, OrderStock goods) {
        if (cabinet == null || !cabinet.permits(cpu)) {
            suspend();
            return;
        }
        var disk = cabinet.module(CabinetModule.FACTORY);
        var line = disk.isEmpty() ? null : validLine(level, disk, false);
        if (line == null) {
            reset();
            clearSamples();
            return;
        }
        if (activeRecipe != null && !line.matchesIdentity(activeKind, activeRecipe, activeBatches)) {
            reset();
            clearSamples();
        }
        if (cpu.diskBlockedByOrders()) {
            suspend();
            return;
        }
        if (line.energy > Integer.MAX_VALUE || cpu.energy() < line.energy) {
            suspend();
            return;
        }
        var reserves = cpu.reserves();
        var afterIn = withdrawWithReserves(goods, line.inputs, reserves);
        var afterOut = depositOutputs(goods, line.outputs);
        if (afterIn == null || afterOut == null) {
            suspend();
            return;
        }
        activeRecipe = line.recipeId;
        activeKind = line.kind;
        activeBatches = line.batches;
        activeCooling = line.cooling;
        running = true;
        if (++progress < line.duration) {
            cpu.setChanged();
            return;
        }
        // Re-check the recipe, then commit inputs, outputs and FE in one atomic server step.
        if (validLine(level, disk, true) == null) {
            reset();
            clearSamples();
            return;
        }
        if (!cpu.spendDiskEnergy((int) line.energy)) {
            progress = line.duration - 1;
            suspend();
            return;
        }
        for (int i = 0; i < OrderStock.INPUTS; i++)
            goods.getItems().set(i, afterIn[i].isEmpty() ? ItemStack.EMPTY : afterIn[i]);
        for (int i = 0; i < OrderStock.OUTPUTS; i++)
            goods.getItems().set(OrderStock.INPUTS + i, afterOut[i].isEmpty() ? ItemStack.EMPTY : afterOut[i]);
        goods.setChanged();
        lastCompletedTick = level.getGameTime();
        if (samples.size() == RATE_SAMPLES) samples.removeFirst();
        samples.addLast(new RateSample(lastCompletedTick, line.outputTotal(), line.duration));
        progress = 0;
        cpu.setChanged();
    }

    void save(ValueOutput out) {
        if (progress <= 0 || activeRecipe == null || activeKind == null || activeBatches < 1) return;
        var tag = out.child(DATA_KEY);
        tag.putInt("progress", progress);
        tag.putString("recipe", activeRecipe.toString());
        tag.putString("kind", activeKind.id());
        tag.putInt("batches", activeBatches);
    }

    void load(ValueInput in) {
        reset();
        clearSamples();
        var tag = in.child(DATA_KEY).orElse(null);
        if (tag == null) return;
        int savedProgress = Math.max(0, tag.getIntOr("progress", 0));
        var recipe = Identifier.tryParse(tag.getStringOr("recipe", ""));
        var kind = Kind.byId(tag.getStringOr("kind", ""));
        int batches = tag.getIntOr("batches", 0);
        if (savedProgress > 0 && recipe != null && kind != null && batches >= 1) {
            progress = savedProgress;
            activeRecipe = recipe;
            activeKind = kind;
            activeBatches = batches;
        }
    }
}
