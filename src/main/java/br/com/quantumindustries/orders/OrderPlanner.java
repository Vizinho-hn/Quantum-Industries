package br.com.quantumindustries.orders;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.AtomicTable;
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
    private static final int MAX_DEPTH = 16, MAX_BATCHES = 256, MAX_VISITS = 512, MAX_AUTARCHY_DEPTH = 4;
    static final int SURVEY_BATCHES = 4096;
    private static final int WIDE_VISITS = 1536, CHOICES = 4;
    private static final int LACKING = 1_000_000, ABSENT = 400_000;

    record Step(PlantBlockEntity station, RecipeHolder<PlantRecipe> recipe, AtomicBank bank,
                MatterMaterial material, QuantumBench bench, List<ItemStack> inputs, ItemStack output,
                List<ItemStack> returned, net.minecraft.resources.Identifier craftId,
                List<net.minecraft.resources.Identifier> cells) {
        Step(PlantBlockEntity station, RecipeHolder<PlantRecipe> recipe, AtomicBank bank,
             MatterMaterial material, QuantumBench bench, List<ItemStack> inputs, ItemStack output, List<ItemStack> returned) {
            this(station, recipe, bank, material, bench, inputs, output, returned, null, List.of());
        }
        BlockPos pos() { return station != null ? station.getBlockPos() : bench != null ? bench.pos() : bank.getBlockPos(); }
        Step multiply(int copies) {
            if (copies == 1) return this;
            return new Step(station, recipe, bank, material, bench, scaled(inputs, copies),
                    output.copyWithCount(output.getCount() * copies), scaled(returned, copies), craftId, cells);
        }
        boolean same(Step other) {
            return recipe == other.recipe && bank == other.bank && material == other.material
                    && (material != null || bank == null || output.is(other.output.getItem()))
                    && java.util.Objects.equals(craftId, other.craftId);
        }
        Step at(PlantBlockEntity other) {
            return new Step(other, recipe, bank, material, bench, inputs, output, returned, craftId, cells);
        }
        private static List<ItemStack> scaled(List<ItemStack> list, int copies) {
            return list.stream().map(item -> item.copyWithCount(item.getCount() * copies)).toList();
        }
        boolean submit(Commission ticket) {
            if (station != null) return station.begin(ticket, recipe, inputs.get(0), inputs.get(1));
            if (bench != null) {
                var products = new ArrayList<ItemStack>();
                products.add(output);
                products.addAll(returned);
                return bench.begin(ticket, inputs, products);
            }
            if (material != null) return bank.begin(ticket, material, inputs.getFirst());
            return bank.assemble(ticket, output.getItem(), output.getCount(), inputs.getFirst());
        }
        int power() { return station != null ? recipe.value().power() : 0; }
        Kind kind() { return station != null ? Kind.PLANT : bench != null ? Kind.CPU : Kind.BANK; }
    }
    enum Kind { PLANT, CPU, BANK, DISMANTLE }
    /** The first step may repeat for the whole request. The processor and the accelerated stations group it. */
    record Plan(Step next, int batches, int energy, QuantumComputer.StateCode reason, Item hint, int amount,
                int repeats, boolean fetch) {
        static Plan blocked(QuantumComputer.StateCode reason, Item item, int count) {
            return new Plan(null, 0, 0, reason, item, count, 0, false);
        }
        /** The rest of a grouped step, for another idle station of the same kind. */
        Plan share(PlantBlockEntity other, int rest) {
            return new Plan(next.at(other), batches, energy, reason, hint, amount, rest, false);
        }
        static Plan importItem(Item item, int count) {
            return new Plan(null, 0, 0, QuantumComputer.StateCode.MISSING, item, count, 0, true);
        }
    }
    /** One line of the forecast. A machine that is not connected has no position. */
    record Forecast(Kind kind, Item machine, BlockPos pos, ItemStack output, List<ItemStack> inputs, int batches) {}
    record Survey(List<Forecast> steps, Map<Item, Integer> drawn, Map<Item, Integer> fetched, Map<Item, Integer> lacking, int energy) {
        Item absent() {
            for (var step : steps) if (step.pos == null) return step.machine;
            return null;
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
        final Map<Item, Integer> assembled = new java.util.LinkedHashMap<>();
        final Map<Item, Integer> drawn = new HashMap<>(), fetched = new java.util.LinkedHashMap<>(),
                lacking = new java.util.LinkedHashMap<>();
        final List<Forecast> steps = new ArrayList<>();
        Step first;
        int batches, cost, repeats;
        Simulation(Map<Item, Integer> goods) { this.goods = goods; }
        Simulation(Simulation source) {
            goods = new HashMap<>(source.goods);
            source.balances.forEach((bank, map) -> balances.put(bank, new HashMap<>(map)));
            reagents.putAll(source.reagents);
            assembled.putAll(source.assembled);
            drawn.putAll(source.drawn);
            fetched.putAll(source.fetched);
            lacking.putAll(source.lacking);
            steps.addAll(source.steps);
            first = source.first;
            repeats = source.repeats;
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
            if (first == null) {
                first = step;
                repeats = count;
            }
            batches += count;
            cost += count * (unitCost + START_COST);
        }
    }

    private final QuantumComputer desk;
    OrderPlanner(QuantumComputer desk) { this.desk = desk; }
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

    boolean makes(ServerLevel level, Item item) {
        refresh(level);
        return routes.containsKey(item) || archived(item) || !CraftBook.of(level).making(item).isEmpty();
    }
    Set<Item> products(ServerLevel level) {
        refresh(level);
        var all = new HashSet<>(routes.keySet());
        for (var kind : MatterMaterial.ARCHIVE) all.add(kind.item());
        all.addAll(CraftBook.of(level).products());
        return all;
    }
    private static boolean archived(Item item) {
        for (var kind : MatterMaterial.ARCHIVE) if (kind.item() == item) return true;
        return false;
    }
    /**
     * Workstations come first. The processor's own grid is used when they cannot finish the item, so an order
     * for a gear still goes to the lathe while a chest or a machine casing is put together right here.
     */
    Plan plan(ServerLevel level, WorkshopNetwork network, Map<Item, Integer> goods, Map<Item, Long> remote,
              QuantumComputer.Order order, int wanted, boolean accelerated) {
        refresh(level);
        Item product = order.item();
        var search = new Search(level, network, accelerated, false, false, order, remote);
        var production = search.need(new Simulation(new HashMap<>(goods)), product, 1, 0);
        if (production != null && production.first != null) {
            var one = production.first;
            // Grouping an intermediate is safe only when the shelf can finish every unit it is made for.
            if (accelerated && one.bench == null && (one.bank == null || one.material != null)
                    && !one.output.is(product) && production.fetched.isEmpty())
                for (int lot = wanted; lot > 1; lot /= 2) {
                    var group = new Search(level, network, true, false, false, order, remote)
                            .need(new Simulation(new HashMap<>(goods)), product, lot, 0);
                    if (group != null && group.first != null && group.first.same(one)
                            && group.fetched.isEmpty()) return ready(group);
                }
            return ready(production);
        }
        var plain = search.problem == null ? Plan.blocked(QuantumComputer.StateCode.MISSING, product, 1) : search.problem;
        for (int lot = Math.clamp(wanted, 1, accelerated ? desk.parallelWidth() : QuantumBench.WIDTH); ; lot = 1) {
            production = new Search(level, network, accelerated, true, false, order, remote)
                    .need(new Simulation(new HashMap<>(goods)), product, lot, 0);
            if (production != null && production.first != null) return ready(production);
            if (lot == 1) break;
        }
        boolean station = routes.containsKey(product) || archived(product) || CraftBook.of(level).making(product).isEmpty();
        if (station && remote.isEmpty()) return plain;
        var forecast = survey(level, network, goods, remote, order, Math.max(1, wanted), accelerated, null);
        // Another storage holds what is missing. Ask for it before starting a longer route.
        if (forecast.lacking.isEmpty() && forecast.absent() == null) for (var gap : forecast.fetched.entrySet())
            return Plan.importItem(gap.getKey(), gap.getValue());
        if (station) return plain;
        for (var gap : forecast.lacking.entrySet())
            return Plan.blocked(QuantumComputer.StateCode.MISSING, gap.getKey(), gap.getValue());
        return forecast.absent() != null ? Plan.blocked(QuantumComputer.StateCode.MACHINE, forecast.absent(), 1)
                : Plan.blocked(QuantumComputer.StateCode.BUSY, product, 1);
    }
    private static Plan ready(Simulation production) {
        // ME stock is a forecast, never physical input. Stage it through the normal powered
        // extraction path, then replan from the inventory that actually arrived.
        for (var gap : production.fetched.entrySet())
            return Plan.importItem(gap.getKey(), gap.getValue());
        return new Plan(production.first, production.batches, production.cost, QuantumComputer.StateCode.RUNNING,
                production.first.output.getItem(), 0, production.repeats, false);
    }
    /** The whole cascade for display. Busy machines count as available and gaps are listed instead of stopping the search. */
    Survey survey(ServerLevel level, WorkshopNetwork network, Map<Item, Integer> goods, Map<Item, Long> remote,
                  QuantumComputer.Order order, int amount, boolean accelerated, List<CascadeReport.Option> options) {
        refresh(level);
        Item product = order.item();
        var state = new Simulation(new HashMap<>(goods));
        state.goods.remove(product);
        var search = new Search(level, network, accelerated, true, true, order, remote);
        search.options = options;
        search.shelf = goods;
        var result = search.need(state, product, amount, 0);
        if (result == null) return new Survey(List.of(), Map.of(), Map.of(), Map.of(product, amount), 0);
        var drawn = new java.util.LinkedHashMap<Item, Integer>();
        result.drawn.forEach((item, n) -> {
            int used = Math.min(n, goods.getOrDefault(item, 0));
            if (used > 0 && item != product) drawn.put(item, used);
        });
        int energy = result.cost;
        for (var step : result.steps) if (step.pos == null) energy -= ABSENT;
        return new Survey(result.steps, drawn, result.fetched, result.lacking, energy - LACKING * result.lacking.size());
    }

    private final class Search {
        private final ServerLevel level;
        private final WorkshopNetwork network;
        private final boolean accelerated, grid, survey, autarchy;
        private final int batchLimit, visitLimit;
        private final Set<Item> trail = new HashSet<>();
        private final Map<Item, Long> remote;
        private final QuantumComputer.Order order;
        private Map<Item, Integer> shelf = Map.of();
        private int visits, problemPriority = -1;
        private Plan problem;

        private final String route;
        private List<CascadeReport.Option> options;

        Search(ServerLevel level, WorkshopNetwork network, boolean accelerated, boolean grid, boolean survey,
               QuantumComputer.Order order, Map<Item, Long> remote) {
            this.order = order;
            this.route = order.route();
            this.remote = remote;
            this.level = level;
            this.network = network;
            this.accelerated = accelerated;
            this.grid = grid;
            this.survey = survey;
            this.autarchy = desk.autarchyReady() && order.mode() == QuantumComputer.Mode.CRAFT
                    && (route.isEmpty() || route.startsWith("mixed/"));
            batchLimit = survey ? SURVEY_BATCHES : MAX_BATCHES;
            visitLimit = grid ? WIDE_VISITS : MAX_VISITS;
        }
        // Pin only the requested product. Its components can still be produced recursively.
        private boolean allows(int depth, String key) {
            return depth > 0 || route.isEmpty() || route.equals(key) || route.equals("mixed/" + key);
        }

        private void offer(String key, Simulation state) {
            if (options == null || state == null || state.steps.isEmpty() || !state.lacking.isEmpty()
                    || options.size() >= 32 || key.length() > 240) return;
            boolean bank = false;
            for (var step : state.steps) {
                if (step.pos() == null) return;
                if (step.kind() == Kind.BANK) bank = true;
            }
            var last = state.steps.getLast();
            if (bank && last.kind() != Kind.BANK) key = "mixed/" + key;
            var inputs = last.inputs().stream().filter(stack -> !stack.isEmpty()).limit(9)
                    .map(stack -> new CascadeReport.Part(stack.getItem(), 0, stack.getCount() * last.batches(), 0)).toList();
            var sources = new ArrayList<CascadeReport.Supply>();
            var items = new java.util.LinkedHashSet<>(state.fetched.keySet());
            items.addAll(state.assembled.keySet());
            items.addAll(state.drawn.keySet());
            for (var item : items) {
                int local = Math.min(state.drawn.getOrDefault(item, 0), shelf.getOrDefault(item, 0));
                int fetched = state.fetched.getOrDefault(item, 0);
                int made = state.assembled.getOrDefault(item, 0);
                if (local + fetched + made > 0) sources.add(desk.sources(item, local, fetched, made));
            }
            if (sources.size() > 64) return;
            options.add(new CascadeReport.Option(key, last.machine(), last.output().getCount() * last.batches(),
                    state.cost - (START_COST - desk.dispatchCost()) * state.batches, inputs, sources));
        }

        /** Forecast only: note the gap and carry on, at a price that keeps complete routes ahead. */
        private Simulation gap(Simulation state, Item item, int amount) {
            if (!state.lacking.containsKey(item)) state.cost += LACKING;
            state.lacking.merge(item, amount, Integer::sum);
            return state;
        }
        private Simulation missing(int priority, QuantumComputer.StateCode code, Item item, int amount) {
            if (priority > problemPriority) {
                problemPriority = priority;
                problem = Plan.blocked(code, item, amount);
            }
            return null;
        }
        private int fromMe(Simulation state, Item item, int amount) {
            // As on the physical shelf, existing units of the requested product cannot count as new output
            // by going through a reversible recipe (nine diamonds -> block -> nine diamonds).
            if (item == order.item()) return 0;
            long available = remote.getOrDefault(item, 0L) - state.fetched.getOrDefault(item, 0);
            return (int) Math.clamp(available, 0, amount);
        }
        private Simulation need(Simulation state, ItemStack ingredient, int times, int depth) {
            return ingredient.isEmpty() ? state : need(state, ingredient.getItem(), ingredient.getCount() * times, depth);
        }
        private Simulation need(Simulation state, Item item, int count, int depth) {
            int left = state.consume(item, count);
            if (survey && left < count) state.drawn.merge(item, count - left, Integer::sum);
            if (left > 0 && depth > 0 && !remote.isEmpty()) {
                int have = fromMe(state, item, left);
                if (have > 0) state.fetched.merge(item, have, Integer::sum);
                left -= have;
            }
            if (left == 0) return state;
            if (++visits > visitLimit || depth > MAX_DEPTH || left > batchLimit * 64 || state.batches >= batchLimit)
                return survey ? gap(state, item, left) : missing(9, QuantumComputer.StateCode.COMPLEX, item, left);
            if (!trail.add(item)) return missing(8, QuantumComputer.StateCode.CYCLE, item, left);
            try {
                boolean allowBank = depth == 0 ? allows(0, "bank") : route.isEmpty() || route.startsWith("mixed/") || route.equals("bank");
                Simulation best = allowBank ? fromBank(state, item, left, depth) : null;
                if (depth == 0) offer("bank", best);
                var choices = routes.getOrDefault(item, List.of());
                boolean raw = archived(item);
                for (var route : choices) {
                    if (visits > visitLimit) break;
                    String key = "plant/" + route.recipe.id().identifier();
                    if (!allows(depth, key)) continue;
                    var recipe = route.recipe.value();
                    var station = recipe.station();
                    var machine = survey ? network.any(station) : network.ready(station);
                    if (machine == null && !survey) {
                        boolean present = network.has(station);
                        if (!raw || depth == 0 && present)
                            missing(present ? 5 : 3, present ? QuantumComputer.StateCode.BUSY : QuantumComputer.StateCode.MACHINE,
                                    station.block().asItem(), 1);
                        continue;
                    }
                    int times = Math.ceilDiv(left, route.yieldOf(item));
                    if (times > batchLimit - state.batches) continue;
                    var next = need(new Simulation(state), route.feed, times, depth + 1);
                    if (next != null) next = need(next, route.extra, times, depth + 1);
                    if (next == null || times > batchLimit - next.batches) continue;
                    var step = new Step(machine, route.recipe, null, null, null,
                            List.of(route.feed.copy(), route.extra.copy()), route.main.copy(), List.of());
                    // Quantum dispatch pays one extra pulse, then the machine runs for the shortened cycle.
                    int pulses = accelerated ? 1 + Math.ceilDiv(recipe.ticks(), desk.overclockReady()
                            ? Commission.OVERCLOCK_SPEED : Commission.SPEED) : recipe.ticks();
                    next.add(step, times, pulses * recipe.power());
                    if (survey) {
                        if (machine == null) next.cost += ABSENT;
                        next.steps.add(new Forecast(Kind.PLANT, station.block().asItem(),
                                machine == null ? null : machine.getBlockPos(), step.output, step.inputs, times));
                    }
                    next.credit(route.main, times);
                    next.credit(route.second, times);
                    if (next.consume(item, left) != 0) continue;
                    if (depth == 0) offer(key, next);
                    if (better(next, best)) best = next;
                }
                if (grid) best = craft(state, item, left, depth, best);
                if (survey && (best == null || best.cost >= state.cost + LACKING
                        && AtomicTable.of(level).raw(item))) return gap(new Simulation(state), item, left);
                if (best == null && (choices.isEmpty() || raw))
                    missing(2, QuantumComputer.StateCode.MISSING, item, left);
                return best;
            } finally { trail.remove(item); }
        }
        /** Between two incomplete routes, the usual recipe explains the gap better than the cheapest one. */
        private boolean better(Simulation next, Simulation best) {
            if (best == null) return true;
            if (!next.lacking.isEmpty()) return next.lacking.size() < best.lacking.size();
            return next.cost < best.cost || next.cost == best.cost && next.batches < best.batches;
        }
        private Simulation craft(Simulation state, Item item, int left, int depth, Simulation best) {
            var bench = survey ? desk.bench() : desk.availableBench();
            if (bench == null) return best;
            for (var craft : CraftBook.of(level).making(item)) {
                if (visits > visitLimit) break;
                String key = "grid/" + craft.key();
                if (!allows(depth, key)) continue;
                int times = Math.ceilDiv(left, craft.output().getCount());
                if (times > batchLimit - state.batches) continue;
                var next = new Simulation(state);
                var chosen = new ArrayList<Item>();
                for (var group : craft.groups()) {
                    next = choose(next, group, times, depth, chosen);
                    if (next == null) break;
                }
                if (next == null || times > batchLimit - next.batches) continue;
                var result = craft.run(level, chosen);
                if (result == null) continue;
                var inputs = new ArrayList<ItemStack>();
                var cellIds = new ArrayList<net.minecraft.resources.Identifier>(chosen.size());
                for (int i = 0; i < chosen.size(); i++) {
                    inputs.add(new ItemStack(chosen.get(i), craft.groups().get(i).count()));
                    cellIds.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(chosen.get(i)));
                }
                var craftId = net.minecraft.resources.Identifier.tryParse(craft.key());
                var step = new Step(null, null, null, null, bench, inputs, result.output(), result.returned(), craftId, cellIds);
                next.add(step, times, 0);
                if (survey) next.steps.add(new Forecast(Kind.CPU, ModBlocks.QUANTUM_COMPUTER.get().asItem(), bench.pos(),
                        result.output(), inputs, times));
                next.credit(result.output(), times);
                for (var back : result.returned()) next.credit(back, times);
                if (next.consume(item, left) != 0) continue;
                if (depth == 0) offer(key, next);
                if (better(next, best)) best = next;
            }
            return best;
        }
        /** One item fills the whole group. Whatever is already on the shelf wins over making something new. */
        private Simulation choose(Simulation state, CraftBook.Group group, int times, int depth, List<Item> chosen) {
            int amount = group.count() * times;
            Item most = null;
            int bestStock = 0, bestLocal = 0;
            for (var option : group.options()) {
                int local = state.goods.getOrDefault(option, 0);
                int me = fromMe(state, option, amount);
                int have = Math.min(amount, local + me);
                if (have > bestStock || have == bestStock && local > bestLocal) {
                    most = option;
                    bestStock = have;
                    bestLocal = local;
                }
            }
            if (bestStock == amount) {
                chosen.add(most);
                return need(state, most, amount, depth + 1);
            }
            Simulation best = null;
            Item pick = null;
            int tries = 0;
            var candidates = new java.util.LinkedHashSet<Item>();
            if (most != null) candidates.add(most);
            candidates.addAll(group.options());
            for (var option : candidates) {
                if (tries == CHOICES || visits > visitLimit) break;
                if (option != most && !survey && !routes.containsKey(option) && !archived(option)
                        && CraftBook.of(level).making(option).isEmpty()) continue;
                tries++;
                var next = need(new Simulation(state), option, amount, depth + 1);
                if (next == null || !better(next, best)) continue;
                best = next;
                pick = option;
                if (!survey) break;
            }
            if (best != null) chosen.add(pick);
            return best;
        }
        private Simulation fromBank(Simulation original, Item item, int left, int depth) {
            MatterMaterial material = null;
            for (var kind : MatterMaterial.ARCHIVE) if (kind.item() == item) { material = kind; break; }
            if (network.banks().isEmpty()) return null;
            if (material != null) {
                var archived = fromArchiveBank(original, material, item, left, depth);
                if (archived != null || !autarchy) return archived;
            }
            if (!autarchy || depth > MAX_AUTARCHY_DEPTH || !desk.knows(item)) return null;
            return fromAutarchyBank(original, item, left, depth);
        }
        private Simulation fromArchiveBank(Simulation original, MatterMaterial material, Item item, int left, int depth) {
            // A missing ME ingredient must not silently increase the approved atomic draw.
            if (depth > 0 && route.startsWith("mixed/")) {
                int remaining = order.bankLimit().getOrDefault(item, 0) - original.assembled.getOrDefault(item, 0);
                if (left > remaining) return missing(7, QuantumComputer.StateCode.MISSING, item, left - remaining);
            }
            if (left > batchLimit - original.batches) return survey ? null : missing(9, QuantumComputer.StateCode.COMPLEX, item, left);
            var state = new Simulation(original);
            for (var bank : network.banks()) {
                var rate = bank.library().synthesis().get(material);
                if (rate == null) continue;
                if (!bank.installed(material)) {
                    if (depth == 0) missing(3, QuantumComputer.StateCode.CARD, item, left);
                    continue;
                }
                if (survey && options == null ? !bank.attached(true) : !bank.canDispatch()) {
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
                        if (state == null || state.batches + available > batchLimit) return null;
                    }
                }
                var first = new Step(null, null, bank, material, null, List.of(local > 0 ? ItemStack.EMPTY : catalyst),
                        material.sample(), List.of());
                state.assembled.merge(item, available, Integer::sum);
                state.add(first, available, rate.cost());
                if (survey) state.steps.add(new Forecast(Kind.BANK, ModBlocks.ATOMIC_BANK.get().asItem(), bank.getBlockPos(),
                        first.output, first.inputs, available));
                left -= available;
                if (left == 0) return state;
            }
            return missing(2, QuantumComputer.StateCode.MISSING, item, left);
        }
        /** Reuses Mode.ATOMS / AtomicTable through AtomicBank.assemble when Autarchy is active. */
        private Simulation fromAutarchyBank(Simulation original, Item item, int left, int depth) {
            var table = AtomicTable.of(level);
            if (!table.known(item) || original.batches >= batchLimit) return null;
            if (depth > 0 && route.startsWith("mixed/")) {
                int remaining = order.bankLimit().getOrDefault(item, 0) - original.assembled.getOrDefault(item, 0);
                if (left > remaining) return missing(7, QuantumComputer.StateCode.MISSING, item, left - remaining);
            }
            int stackMax = new ItemStack(item).getMaxStackSize();
            var reagent = MatterMaterial.DIAMOND.reagent();
            var state = new Simulation(original);
            for (var bank : network.banks()) {
                if (survey && options == null ? !bank.attached(true) : !bank.canDispatch()) {
                    missing(4, QuantumComputer.StateCode.BUSY, ModBlocks.ATOMIC_BANK.get().asItem(), 1);
                    continue;
                }
                var currentStock = state.balances.computeIfAbsent(bank, b -> new HashMap<>(b.balances()));
                int batch = Math.min(left, stackMax);
                AtomicTable.Bill bill = null;
                int chosen = 0;
                for (int n = batch; n >= 1; n--) {
                    var candidate = table.cost(item, n);
                    if (candidate == null) break;
                    boolean fits = true;
                    for (var e : candidate.atoms().entrySet()) {
                        if (currentStock.getOrDefault(e.getKey(), 0) < e.getValue()) { fits = false; break; }
                    }
                    if (fits) { bill = candidate; chosen = n; break; }
                }
                if (chosen == 0 || bill == null) continue;
                var next = new Simulation(state);
                var nextStock = next.balances.computeIfAbsent(bank, b -> new HashMap<>(b.balances()));
                for (var e : bill.atoms().entrySet())
                    nextStock.put(e.getKey(), nextStock.get(e.getKey()) - e.getValue());
                var catalyst = ItemStack.EMPTY;
                if (bill.reagent() > 0) {
                    if (bill.reagent() > reagent.getMaxStackSize()) continue;
                    int inBank = next.reagents.computeIfAbsent(bank, b -> b.stack(AtomicBank.CATALYST).getCount());
                    if (inBank >= bill.reagent()) {
                        next.reagents.put(bank, inBank - bill.reagent());
                    } else if (inBank == 0) {
                        catalyst = reagent.copyWithCount(bill.reagent());
                        next = need(next, reagent.getItem(), bill.reagent(), depth + 1);
                        if (next == null || next.batches + 1 > batchLimit) continue;
                    } else {
                        continue;
                    }
                }
                var first = new Step(null, null, bank, null, null, List.of(catalyst),
                        new ItemStack(item, chosen), List.of());
                next.assembled.merge(item, chosen, Integer::sum);
                next.add(first, 1, AtomicBank.cycleEnergy(bill.energy()));
                if (survey) next.steps.add(new Forecast(Kind.BANK, ModBlocks.ATOMIC_BANK.get().asItem(), bank.getBlockPos(),
                        first.output, first.inputs, 1));
                state = next;
                left -= chosen;
                if (left == 0) return state;
            }
            return missing(2, QuantumComputer.StateCode.MISSING, item, left);
        }
    }
}
