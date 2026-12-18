package br.com.quantumindustries.orders;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.PlantRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;

/**
 * Plans the next deliverable from a snapshot. The first step only is dispatched, then the actual
 * inventories are read again. Missing dependencies never consume a partial bill of materials.
 */
final class OrderPlanner {
    static final int START_COST = 40;
    private static final int MAX_DEPTH = 16, MAX_BATCHES = 256, MAX_VISITS = 512;

    record Step(PlantBlockEntity station, RecipeHolder<PlantRecipe> recipe, AtomicBank bank,
                MatterMaterial material, List<ItemStack> inputs, ItemStack output) {
        BlockPos pos() { return station != null ? station.getBlockPos() : bank.getBlockPos(); }
        boolean submit(Commission ticket) {
            if (station != null) return station.begin(ticket, recipe, inputs.get(0), inputs.get(1));
            return bank.begin(ticket, material, inputs.getFirst());
        }
    }
    record Plan(Step next, int batches, int energy, QuantumComputer.StateCode reason, Item hint, int amount) {
        static Plan blocked(QuantumComputer.StateCode reason, Item item, int count) {
            return new Plan(null, 0, 0, reason, item, count);
        }
    }
    private record Route(RecipeHolder<PlantRecipe> recipe, ItemStack feed, ItemStack extra, ItemStack main, ItemStack second) {
        static Route of(RecipeHolder<PlantRecipe> recipe) {
            var r = recipe.value();
            return new Route(recipe, r.stack(0), r.stack(1), r.stack(2), r.stack(3));
        }
        int yieldOf(Item item) {
            return (main.is(item) ? main.getCount() : 0) + (second.is(item) ? second.getCount() : 0);
        }
        boolean usable() {
            return OrderStock.plain(feed) && OrderStock.plain(main)
                    && (extra.isEmpty() || OrderStock.plain(extra)) && (second.isEmpty() || OrderStock.plain(second));
        }
    }
    private static final class Simulation {
        final Map<Item, Integer> goods;
        final Map<AtomicBank, Map<String, Integer>> balances = new HashMap<>();
        final Map<AtomicBank, Integer> reagents = new HashMap<>();
        Step first;
        int batches, cost;
        Simulation(Map<Item, Integer> goods) { this.goods = goods; }
        Simulation(Simulation source) {
            goods = new HashMap<>(source.goods);
            source.balances.forEach((bank, map) -> balances.put(bank, new HashMap<>(map)));
            reagents.putAll(source.reagents);
            first = source.first;
            batches = source.batches;
            cost = source.cost;
        }
        int consume(Item item, int amount) {
            int have = goods.getOrDefault(item, 0);
            int count = Math.min(amount, have);
            goods.put(item, have - count);
            return amount - count;
        }
        void credit(ItemStack result, int count) {
            if (!result.isEmpty()) goods.merge(result.getItem(), result.getCount() * count, Integer::sum);
        }
        void add(Step step, int count, int unitCost) {
            if (first == null) first = step;
            batches += count;
            cost += count * (unitCost + START_COST);
        }
    }

    private RecipeMap source;
    private final Map<Item, List<Route>> routes = new HashMap<>();

    private void refresh(ServerLevel level) {
        if (source == level.recipeAccess().recipeMap()) return;
        routes.clear();
        source = level.recipeAccess().recipeMap();
        PlantRecipe.all(level).stream().sorted(Comparator.comparing(h -> h.id().identifier()))
                .filter(h -> h.value().available(level)).map(Route::of).filter(Route::usable).forEach(route -> {
                    routes.computeIfAbsent(route.main.getItem(), ignored -> new ArrayList<>()).add(route);
                    // A gas cylinder may be the other product of a real separation batch. Never
                    // split air just to reclaim a container, which could form a recipe loop.
                    if (route.second.is(br.com.quantumindustries.ModItems.OXYGEN_CYLINDER.get()))
                        routes.computeIfAbsent(route.second.getItem(), ignored -> new ArrayList<>()).add(route);
                });
    }

    Plan plan(ServerLevel level, WorkshopNetwork network, Map<Item, Integer> goods, Item product) {
        refresh(level);
        var search = new Search(network);
        var production = search.need(new Simulation(goods), product, 1, 0);
        if (production == null || production.first == null)
            return search.problem == null ? Plan.blocked(QuantumComputer.StateCode.MISSING, product, 1) : search.problem;
        return new Plan(production.first, production.batches, production.cost,
                QuantumComputer.StateCode.RUNNING, production.first.output.getItem(), 0);
    }

    private final class Search {
        private final WorkshopNetwork network;
        private final Set<Item> trail = new HashSet<>();
        private int visits, problemPriority = -1;
        private Plan problem;

        Search(WorkshopNetwork network) { this.network = network; }
        private Simulation missing(int priority, QuantumComputer.StateCode code, Item item, int amount) {
            if (priority > problemPriority) {
                problemPriority = priority;
                problem = Plan.blocked(code, item, amount);
            }
            return null;
        }
        private Simulation need(Simulation state, ItemStack ingredient, int times, int depth) {
            return ingredient.isEmpty() ? state : need(state, ingredient.getItem(), ingredient.getCount() * times, depth);
        }
        private Simulation need(Simulation state, Item item, int count, int depth) {
            int left = state.consume(item, count);
            if (left == 0) return state;
            if (++visits > MAX_VISITS || depth > MAX_DEPTH || left > MAX_BATCHES * 64 || state.batches >= MAX_BATCHES)
                return missing(9, QuantumComputer.StateCode.COMPLEX, item, left);
            if (!trail.add(item)) return missing(8, QuantumComputer.StateCode.CYCLE, item, left);
            try {
                Simulation best = fromBank(state, item, left, depth);
                var choices = routes.getOrDefault(item, List.of());
                boolean raw = false;
                for (var kind : MatterMaterial.ARCHIVE) if (kind.item() == item) { raw = true; break; }
                for (var route : choices) {
                    if (visits > MAX_VISITS) break;
                    var recipe = route.recipe.value();
                    var station = recipe.station();
                    var machine = network.ready(station);
                    if (machine == null) {
                        boolean present = network.has(station);
                        if (!raw || depth == 0 && present)
                            missing(present ? 5 : 3, present ? QuantumComputer.StateCode.BUSY : QuantumComputer.StateCode.MACHINE,
                                    station.block().asItem(), 1);
                        continue;
                    }
                    int times = Math.ceilDiv(left, route.yieldOf(item));
                    if (times > MAX_BATCHES - state.batches) continue;
                    var next = need(new Simulation(state), route.feed, times, depth + 1);
                    if (next != null) next = need(next, route.extra, times, depth + 1);
                    if (next == null || times > MAX_BATCHES - next.batches) continue;
                    var step = new Step(machine, route.recipe, null, null,
                            List.of(route.feed.copy(), route.extra.copy()), route.main.copy());
                    next.add(step, times, recipe.ticks() * recipe.power());
                    next.credit(route.main, times);
                    next.credit(route.second, times);
                    if (next.consume(item, left) != 0) continue;
                    if (best == null || next.cost < best.cost || next.cost == best.cost && next.batches < best.batches)
                        best = next;
                }
                if (best == null && (choices.isEmpty() || raw))
                    missing(2, QuantumComputer.StateCode.MISSING, item, left);
                return best;
            } finally { trail.remove(item); }
        }
        private Simulation fromBank(Simulation original, Item item, int left, int depth) {
            MatterMaterial material = null;
            for (var kind : MatterMaterial.ARCHIVE) if (kind.item() == item) { material = kind; break; }
            if (material == null || network.banks().isEmpty()) return null;
            if (left > MAX_BATCHES - original.batches) return missing(9, QuantumComputer.StateCode.COMPLEX, item, left);
            var state = new Simulation(original);
            for (var bank : network.banks()) {
                var rate = bank.library().synthesis().get(material);
                if (rate == null) continue;
                if (!bank.installed(material)) {
                    if (depth == 0) missing(3, QuantumComputer.StateCode.CARD, item, left);
                    continue;
                }
                if (!bank.canDispatch()) {
                    missing(4, QuantumComputer.StateCode.BUSY, ModBlocks.ATOMIC_BANK.get().asItem(), 1);
                    continue;
                }
                var stock = state.balances.computeIfAbsent(bank, b -> new HashMap<>(b.balances()));
                int available = left;
                for (var e : material.units().entrySet())
                    available = Math.min(available, stock.getOrDefault(e.getKey(), 0) / e.getValue());
                if (available == 0) continue;
                for (var e : material.units().entrySet())
                    stock.put(e.getKey(), stock.get(e.getKey()) - available * e.getValue());
                var catalyst = material.reagent();
                int local = 0;
                if (!catalyst.isEmpty()) {
                    int inBank = state.reagents.computeIfAbsent(bank, b -> b.stack(AtomicBank.CATALYST).getCount());
                    local = Math.min(inBank, available);
                    state.reagents.put(bank, inBank - local);
                    if (available > local) {
                        state = need(state, catalyst, available - local, depth + 1);
                        if (state == null || state.batches + available > MAX_BATCHES) return null;
                    }
                }
                var first = new Step(null, null, bank, material, List.of(local > 0 ? ItemStack.EMPTY : catalyst), material.sample());
                state.add(first, available, rate.cost());
                left -= available;
                if (left == 0) return state;
            }
            return missing(2, QuantumComputer.StateCode.MISSING, item, left);
        }
    }
}
