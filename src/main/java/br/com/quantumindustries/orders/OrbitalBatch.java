package br.com.quantumindustries.orders;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;

/**
 * A disposable breadth-first pass over the outstanding order. Counts propagate down the graph,
 * never one search node per unit. Only ready operations enter the normal physical dispatch queue.
 * No simulated outputs are spendable: the next pass sees what actually came back.
 */
final class OrbitalBatch {
    // '~' cannot begin a resource namespace, so pinned full routes can never become partial.
    static final String PREFIX = LineRecipe.PREFIX + "~";
    private static final int WINDOW = 64, MAX_NODES = 512, MAX_DEPTH = 24;
    private record Need(LineRecipe recipe, int units, Set<Item> ancestors) {}

    private final int serial;
    private final RecipeMap recipes;
    private final LineRecipe root;
    private final List<ItemStack> goods;
    private final List<ItemStack> initial;
    private final ArrayDeque<LineRecipe> deferred = new ArrayDeque<>();
    private boolean retry;
    private final ArrayDeque<Need> queue = new ArrayDeque<>();
    private final List<LinePlan.Task> ready = new ArrayList<>();
    private Item missing;
    private int deficit;
    private int nodes;

    static String route(LineRecipe recipe) { return PREFIX + recipe.holder().id().identifier(); }

    OrbitalBatch(ServerLevel level, QuantumComputer.Order order, LineRecipe root, LineStock stock) {
        serial = order.serial();
        recipes = level.recipeAccess().recipeMap();
        this.root = root;
        goods = stock.snapshot();
        initial = new ArrayList<>(goods);
        queue.add(new Need(root, order.remaining(), Set.of()));
    }

    boolean matches(ServerLevel level, QuantumComputer.Order order) {
        return serial == order.serial() && recipes == level.recipeAccess().recipeMap();
    }

    Item missing() { return missing == null ? root.product().getItem() : missing; }
    int deficit() { return Math.max(1, deficit); }

    boolean advance(ServerLevel level, WorkshopNetwork network) {
        long deadline = System.nanoTime() + 2_000_000L;
        if (retry) {
            // A blocked sibling can claim the very same ingots an independent recipe can use now.
            // Retry one real operation at a time, without expanding the tree or inventing stock.
            for (int i = 0; i < 12 && !deferred.isEmpty(); i++) {
                if (prepare(level, deferred.removeFirst())) return true;
                if (System.nanoTime() >= deadline) break;
            }
            return deferred.isEmpty();
        }
        var book = LineRecipe.Book.of(level, network);
        for (int i = 0; i < 12 && !queue.isEmpty() && ready.size() < WINDOW; i++) {
            expand(level, network, book, queue.removeFirst());
            if (++nodes >= MAX_NODES || System.nanoTime() >= deadline) break;
        }
        if (nodes < MAX_NODES && !queue.isEmpty() && ready.size() < WINDOW) return false;
        if (!ready.isEmpty() || deferred.isEmpty()) return true;
        goods.clear();
        goods.addAll(initial);
        retry = true;
        return false;
    }

    LinePlan.Pending pending(ServerLevel level) {
        return ready.isEmpty() ? null : new LinePlan.Pending(serial, level, new LinePlan.Plan(root, ready));
    }

    private void expand(ServerLevel level, WorkshopNetwork network, LineRecipe.Book book, Need need) {
        var path = need.recipe();
        var output = path.product();
        int batches = Math.ceilDiv(need.units(), output.getCount());
        while (batches > 0 && ready.size() < WINDOW && prepare(level, path)) batches--;
        if (batches == 0 || ready.size() == WINDOW || need.ancestors().size() >= MAX_DEPTH) return;

        if (path.kind() == LineRecipe.Kind.ASSEMBLY || path.kind().fabrication()) deferred.addLast(path);

        // Reserve existing siblings in the private snapshot, propagating only the shortfall.
        var ancestors = new HashSet<>(need.ancestors());
        ancestors.add(output.getItem());
        var counts = new LinkedHashMap<LineRecipe.Slot, Integer>();
        for (var slot : path.slots()) if (slot.ingredient() != null)
            counts.merge(slot, Math.clamp((long)batches * slot.count(), 1, Integer.MAX_VALUE),
                    (a,b) -> Math.clamp((long)a + b, 1, Integer.MAX_VALUE));
        for (var entry : counts.entrySet()) {
            var ingredient = entry.getKey().ingredient();
            int left = entry.getValue();
            for (int i = 0; left > 0 && i < goods.size(); i++) {
                var stack = goods.get(i);
                if (stack.isEmpty() || !ingredient.test(stack)) continue;
                int take = Math.min(left, stack.getCount());
                goods.set(i, stack.copyWithCount(stack.getCount() - take));
                left -= take;
            }
            if (left == 0 || ingredient.isCustom()) continue;
            var candidates = ingredient.items().limit(9).map(h -> h.value()).toList();
            if (candidates.isEmpty()) continue;
            Item item = candidates.getFirst();
            if (ancestors.contains(item)) continue;
            // For tags, only choose a unique producible machine output. Never recolour or unpack
            // an arbitrary member of a broad material family just to satisfy a tag.
            var next = candidates.size() == 1 ? producer(book, network, item, ancestors)
                    : material(book, network, candidates, ancestors);
            if (next != null && nodes + queue.size() < MAX_NODES)
                queue.addLast(new Need(next, left, ancestors));
            else if (missing == null) {
                missing = item;
                deficit = left;
            }
        }
    }

    private boolean prepare(ServerLevel level, LineRecipe path) {
        var trial = new ArrayList<>(goods);
        var cells = new ArrayList<ItemStack>(path.slots().size());
        for (var slot : path.slots()) {
            if (slot.ingredient() == null) cells.add(ItemStack.EMPTY);
            else {
                var stack = LinePlan.withdraw(slot, trial);
                if (stack.isEmpty()) return false;
                cells.add(stack);
            }
        }
        var products = path.products(level, cells);
        if (products.isEmpty()) return false;
        ready.add(new LinePlan.Task(path, cells, products));
        goods.clear();
        goods.addAll(trial);
        return true;
    }

    private LineRecipe material(LineRecipe.Book book, WorkshopNetwork network, List<Item> items, Set<Item> ancestors) {
        if (items.size() > 8) return null;
        LineRecipe available = null, machine = null;
        boolean ambiguous = false;
        for (var item : items) {
            if (ancestors.contains(item)) continue;
            var candidate = producer(book, network, item, ancestors);
            if (candidate == null || !candidate.physical() || candidate.kind() == LineRecipe.Kind.INFUSION) continue;
            if (machine != null) ambiguous = true;
            machine = candidate;
            if (candidate.slots().size() == 1 && goods.stream().anyMatch(stack -> !stack.isEmpty()
                    && candidate.slots().getFirst().ingredient().test(stack))) {
                if (available != null) return null;
                available = candidate;
            }
        }
        return available != null ? available : ambiguous ? null : machine;
    }

    // Prefer a named production recipe over recolouring or unpacking a compressed version.
    private LineRecipe producer(LineRecipe.Book book, WorkshopNetwork network, Item item, Set<Item> ancestors) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
        LineRecipe only = null;
        LineRecipe direct = null;
        LineRecipe heat = null;
        LineRecipe machine = null;
        LineRecipe named = null;
        int alternatives = 0;
        for (var path : book.making(item)) {
            if (path.kind() != LineRecipe.Kind.GRID && !network.workstations().containsValue(path.kind())) continue;
            if (path.slots().stream().anyMatch(s -> s.ingredient() != null && !s.ingredient().isCustom() &&
                    s.ingredient().items().limit(32).anyMatch(h -> ancestors.contains(h.value()) || h.value() == item))) continue;
            if (path.kind() == LineRecipe.Kind.FILL) return path;
            if (path.kind() == LineRecipe.Kind.SMELT) heat = path;
            var key = path.holder().id().identifier();
            if (key.getPath().equals("compress/" + id.getPath())) return path;
            if (key.equals(id)) named = path;
            if (path.kind().fabrication() || path.kind() == LineRecipe.Kind.ASSEMBLY) machine = path;
            // Prefer an available direct ingredient (e.g. flower to dye) to speculative conversions.
            if (path.slots().size() == 1 && path.slots().getFirst().ingredient() != null
                    && goods.stream().anyMatch(stack -> !stack.isEmpty() && path.slots().getFirst().ingredient().test(stack))
                    && (direct == null || key.compareTo(direct.holder().id().identifier()) < 0)) direct = path;
            if (++alternatives == 1) only = path;
        }
        if (direct != null && direct.kind() == LineRecipe.Kind.SMELT) return direct;
        if (named != null) return named;
        if (direct != null) return direct;
        if (machine != null) return machine;
        return heat != null ? heat : alternatives == 1 ? only : null;
    }
}
