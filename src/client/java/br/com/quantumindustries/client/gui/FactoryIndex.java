package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactoryReport.Lot;
import br.com.quantumindustries.orders.FactoryReport.Node;
import br.com.quantumindustries.orders.FactoryReport.Role;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Client-only index. A lost endpoint keeps its last position, never its last balance or item counts. */
final class FactoryIndex {
    private static final java.util.regex.Pattern MARKS = java.util.regex.Pattern.compile("\\p{M}+");
    static String normalize(String s) {
        String lower = s.toLowerCase(Locale.ROOT).trim();
        for (int i = 0; i < lower.length(); i++)
            if (lower.charAt(i) > 127)
                return MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("").trim();
        return lower;
    }
    static final class Row {
        final ItemStack icon;
        final String name, key;
        final long[] counts = new long[Role.values().length];
        final List<Lot> lots = new ArrayList<>();
        long total;
        boolean variants;
        Row(Item item) {
            icon = new ItemStack(item);
            name = normalize(icon.getHoverName().getString());
            key = name + " " + BuiltInRegistries.ITEM.getKey(item);
        }
        void add(Lot lot) {
            counts[lot.role().ordinal()] += lot.amount();
            total += lot.amount();
            variants |= lot.variant();
            lots.add(lot);
        }
        long count(int filter) { return filter == 0 ? total : counts[filter - 1]; }
    }
    private final Map<BlockPos, Item> remembered = new LinkedHashMap<>();
    private final Map<Item, Row> groups = new LinkedHashMap<>();
    final List<Node> devices = new ArrayList<>();
    final List<Node> issues = new ArrayList<>();
    final List<Row> rows = new ArrayList<>();
    long count, ready, reserved, delivery, energy, capacity, nitrogen, water;
    int heat, online;
    FactoryReport current;

    void update(FactoryReport report) {
        current = report;
        groups.clear();
        devices.clear();
        issues.clear();
        count = ready = reserved = delivery = energy = capacity = nitrogen = water = heat = 0;
        Set<BlockPos> seen = new HashSet<>();
        for (var node : report.nodes()) {
            seen.add(node.pos());
            remembered.put(node.pos(), node.icon());
            energy += node.energy();
            capacity += node.capacity();
            nitrogen += node.coolant();
            water += node.water();
            heat = Math.max(heat, node.heat());
            if (node.warning()) issues.add(node);
            devices.add(node);
        }
        online = devices.size();
        while (remembered.size() > 512) remembered.remove(remembered.keySet().iterator().next());
        remembered.forEach((pos, icon) -> {
            if (seen.contains(pos)) return;
            var offline = new Node(pos, icon, FactoryReport.tr("offline"), 0, 0, 0, 0, 0, 0, 0, 0, true);
            devices.add(offline);
            issues.add(offline);
        });
        for (var lot : report.stock()) {
            groups.computeIfAbsent(lot.item(), Row::new).add(lot);
            count += lot.amount();
            switch (lot.role()) {
                case READY -> ready += lot.amount();
                case RESERVED -> reserved += lot.amount();
                case DELIVERY -> delivery += lot.amount();
                default -> {}
            }
        }
    }
    void filter(String query, int mode, boolean quantity) {
        String search = normalize(query);
        rows.clear();
        for (var r : groups.values())
            if (r.count(mode) > 0 && r.key.contains(search)) rows.add(r);
        Comparator<Row> sort = Comparator.comparing(r -> r.name);
        if (quantity) sort = Comparator.<Row>comparingLong(r -> r.count(mode)).reversed().thenComparing(sort);
        rows.sort(sort);
    }
}
