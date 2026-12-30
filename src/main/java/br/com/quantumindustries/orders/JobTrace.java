package br.com.quantumindustries.orders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What one order has done so far. Live view only: after a restart the cascade shows the remaining work. */
final class JobTrace {
    record Key(OrderPlanner.Kind kind, Item machine, Item output) {}
    static final class Line {
        BlockPos pos;
        List<ItemStack> inputs = List.of();
        int made;
        final Map<UUID, Integer> active = new HashMap<>();
        int running() { return active.values().stream().mapToInt(Integer::intValue).sum(); }
    }
    QuantumComputer.Order order;
    boolean closed, cancelled;
    final Map<Key, Line> lines = new LinkedHashMap<>();
    private final Map<Item, Integer> used = new LinkedHashMap<>(), made = new HashMap<>();

    JobTrace(QuantumComputer.Order order) { this.order = order; }
    void start(UUID ticket, Key key, BlockPos pos, List<ItemStack> unit, List<ItemStack> consumed, int amount) {
        var line = lines.computeIfAbsent(key, ignored -> new Line());
        line.pos = pos;
        // The machine shrinks the very stacks it received, so the record keeps its own.
        line.inputs = unit.stream().map(ItemStack::copy).toList();
        line.active.put(ticket, amount);
        for (var stack : consumed) if (!stack.isEmpty()) used.merge(stack.getItem(), stack.getCount(), Integer::sum);
    }
    Item finish(UUID ticket, List<ItemStack> cargo, boolean success) {
        Item product = null;
        for (var entry : lines.entrySet()) {
            var line = entry.getValue();
            var amount = line.active.remove(ticket);
            if (amount != null && success) {
                line.made += amount;
                product = entry.getKey().output();
            }
        }
        for (var stack : cargo) made.merge(stack.getItem(), stack.getCount(), Integer::sum);
        return product;
    }
    /** Taken from the shelf and not made by this order. */
    Map<Item, Integer> drawn() {
        var net = new LinkedHashMap<Item, Integer>();
        used.forEach((item, n) -> {
            int left = n - made.getOrDefault(item, 0);
            if (left > 0) net.put(item, left);
        });
        return net;
    }
    List<Map.Entry<Key, Line>> running() {
        var list = new ArrayList<Map.Entry<Key, Line>>();
        for (var entry : lines.entrySet()) if (!entry.getValue().active.isEmpty()) list.add(entry);
        return list;
    }
}
