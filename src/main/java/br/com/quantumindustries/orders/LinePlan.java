package br.com.quantumindustries.orders;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;

/** Bounded physical-stock search. A failed branch cannot spend a stack, change the world or create a receipt. */
final class LinePlan {
    record Task(LineRecipe path, List<ItemStack> cells, List<ItemStack> products, List<ItemStack> feed) {
        Task(LineRecipe path, List<ItemStack> cells, List<ItemStack> products) {
            this(path, cells, products, cells.stream().filter(s -> !s.isEmpty()).toList());
        }
        ItemStack output() { return products.getFirst(); }
    }
    /** Only hints about unstarted work. No inventory references, reserved resources or persisted output. */
    record Pending(int serial, RecipeMap recipes, LineRecipe root, List<Task> tasks) {
        Pending(int serial, ServerLevel level, Plan plan) {
            this(serial, level.recipeAccess().recipeMap(), plan.root, new ArrayList<>(plan.tasks));
        }
        boolean matches(ServerLevel level, QuantumComputer.Order order) {
            return serial == order.serial() && recipes == level.recipeAccess().recipeMap()
                    && (order.route().equals(root.key()) || order.route().equals(OrbitalBatch.route(root)))
                    && !tasks.isEmpty();
        }
    }
    record Plan(LineRecipe root, List<Task> tasks) {
        CascadeReport.Option option(int cost) {
            var ingredients = tasks.getLast().feed().stream().limit(9)
                    .map(item -> new CascadeReport.Part(item.getItem(), 0, item.getCount(), 0)).toList();
            return new CascadeReport.Option(root.key(), root.kind().icon(), root.product().getCount(),
                    cost * tasks.size(), ingredients, List.of());
        }
    }
    private static final int DEPTH = 16, VISITS = 640, STEPS = 256;
    private final ServerLevel level;
    private final WorkshopNetwork network;
    private final LineRecipe.Book book;
    private final List<Task> tasks = new ArrayList<>();
    private final Set<Item> pending = new HashSet<>();
    private int visits;
    private int failedLimit = VISITS;

    LinePlan quickSurvey() {
        failedLimit = 48;
        return this;
    }
    private Item gap;
    private int deepest;

    LinePlan(ServerLevel level, WorkshopNetwork network) {
        this.level = level;
        this.network = network;
        book = LineRecipe.Book.of(level, network);
    }

    Item missing() { return gap; }
    Plan plan(LineStock stock, Item product, int requested, String key) {
        for (var root : book.roots(network, product)) {
            if (!key.isEmpty() && !root.key().equals(key)) continue;
            tasks.clear();
            var goods = stock.snapshot();
            int count = Math.ceilDiv(requested, root.product().getCount());
            while (count > 0 && craft(root, goods, 0)) count--;
            if (count == 0) return new Plan(root, List.copyOf(tasks));
        }
        return null;
    }

    private boolean craft(LineRecipe recipe, List<ItemStack> goods, int depth) {
        if (++visits > VISITS || visits - tasks.size() > failedLimit || depth >= DEPTH || tasks.size() >= STEPS
                || recipe.kind() != LineRecipe.Kind.GRID && !network.workstations().containsValue(recipe.kind())) return false;
        var item = recipe.product().getItem();
        if (!pending.add(item)) return false;
        int mark = tasks.size();
        try {
            // Copy the list, not mutable stack contents. Consumption always replaces the list entry.
            var trial = new ArrayList<>(goods);
            var cells = new ArrayList<ItemStack>(recipe.slots().size());
            for (var slot : recipe.slots()) {
                if (slot.ingredient() == null) cells.add(ItemStack.EMPTY);
                else {
                    if (slot.count() <= 0 || slot.count() > 99) return false;
                    var part = take(slot, trial, depth + 1);
                    if (part.isEmpty()) return false;
                    cells.add(part);
                }
            }
            if (tasks.size() >= STEPS) return false;
            var products = recipe.products(level, cells);
            if (products.isEmpty()) return false;
            tasks.add(new Task(recipe, cells, products));
            goods.clear();
            for (var stack : trial) if (!stack.isEmpty()) goods.add(stack);
            goods.addAll(products);
            mark = -1;
            return true;
        } finally {
            if (mark >= 0) tasks.subList(mark, tasks.size()).clear();
            pending.remove(item);
        }
    }

    private ItemStack take(LineRecipe.Slot slot, List<ItemStack> goods, int depth) {
        var result = withdraw(slot, goods);
        if (!result.isEmpty() || visits >= VISITS) return result;
        var ingredient = slot.ingredient();
        if (ingredient.isCustom()) return ItemStack.EMPTY;
        var candidates = ingredient.items().limit(32).map(h -> h.value()).filter(i -> !pending.contains(i)).toList();
        for (var item : candidates) {
            var routes = book.making(item);
            if (routes.isEmpty()) continue;
            if (routes.size() > 1)
                routes = routes.stream().limit(32).sorted(Comparator.comparingInt(r -> missingParts(r, goods))).toList();
            for (var route : routes) {
                if (visits >= VISITS) break;
                int mark = tasks.size();
                var trial = new ArrayList<>(goods);
                for (int i = 0; i < slot.count() && craft(route, trial, depth); i++) {
                    result = withdraw(slot, trial);
                    if (!result.isEmpty()) {
                        goods.clear();
                        goods.addAll(trial);
                        return result;
                    }
                }
                tasks.subList(mark, tasks.size()).clear();
            }
        }
        if (depth >= deepest && !candidates.isEmpty()) {
            gap = candidates.getFirst();
            deepest = depth;
        }
        return ItemStack.EMPTY;
    }
    private static int missingParts(LineRecipe recipe, List<ItemStack> goods) {
        int missing = 0;
        for (var part : recipe.slots()) {
            if (part.ingredient() == null) continue;
            boolean found = false;
            for (var stack : goods) if (!stack.isEmpty() && part.ingredient().test(stack)) { found = true; break; }
            if (!found) missing++;
        }
        return missing;
    }
    /** A counted ingredient occupies one machine slot. Different components must never be coalesced. */
    static ItemStack withdraw(LineRecipe.Slot part, List<ItemStack> goods) {
        for (int i = 0; i < goods.size(); i++) {
            var entry = goods.get(i);
            if (entry.isEmpty() || part.count() > entry.getMaxStackSize() || !part.ingredient().test(entry)) continue;
            int total = entry.getCount();
            for (int j = i+1; total < part.count() && j < goods.size(); j++)
                if (ItemStack.isSameItemSameComponents(entry, goods.get(j))) total += goods.get(j).getCount();
            if (total < part.count()) continue;
            int left = part.count();
            for (int j = i; left > 0; j++) {
                var stack = goods.get(j);
                if (!ItemStack.isSameItemSameComponents(entry, stack)) continue;
                int n = Math.min(left, stack.getCount());
                goods.set(j, stack.copyWithCount(stack.getCount() - n));
                left -= n;
            }
            return entry.copyWithCount(part.count());
        }
        return ItemStack.EMPTY;
    }
}
