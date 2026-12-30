package br.com.quantumindustries.orders;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What this computer really spent and waited for. It never estimates and never reads other machines. */
final class UsageLedger {
    private static final int LIMIT = 96;
    static final class Flow { long used, made, missed; }
    static final class Work { long energy, batches, ticks; }
    final Map<Item, Flow> items = new LinkedHashMap<>();
    final Map<Item, Work> stations = new LinkedHashMap<>();
    final long[] waits = new long[QuantumComputer.StateCode.values().length];
    long ticks;

    Flow flow(Item item) {
        if (!items.containsKey(item) && items.size() >= LIMIT)
            items.entrySet().stream().min(Comparator.comparingLong(e -> e.getValue().used + e.getValue().made + e.getValue().missed))
                    .map(Map.Entry::getKey).ifPresent(items::remove);
        return items.computeIfAbsent(item, ignored -> new Flow());
    }
    void work(Item station, long energy, int batches, long ticks) {
        var entry = stations.computeIfAbsent(station, ignored -> new Work());
        entry.energy += energy;
        entry.batches += batches;
        entry.ticks += ticks;
    }
    void clear() {
        items.clear();
        stations.clear();
        java.util.Arrays.fill(waits, 0);
        ticks = 0;
    }
    void save(ValueOutput out) {
        out.putLong("ticks", ticks);
        for (var code : QuantumComputer.StateCode.values())
            if (waits[code.ordinal()] > 0) out.putLong("wait_" + code.name().toLowerCase(java.util.Locale.ROOT), waits[code.ordinal()]);
        var flows = out.childrenList("items");
        items.forEach((item, flow) -> {
            var entry = flows.addChild();
            entry.store("id", Identifier.CODEC, BuiltInRegistries.ITEM.getKey(item));
            entry.putLong("used", flow.used);
            entry.putLong("made", flow.made);
            entry.putLong("missed", flow.missed);
        });
        var works = out.childrenList("stations");
        stations.forEach((item, work) -> {
            var entry = works.addChild();
            entry.store("id", Identifier.CODEC, BuiltInRegistries.ITEM.getKey(item));
            entry.putLong("energy", work.energy);
            entry.putLong("batches", work.batches);
            entry.putLong("ticks", work.ticks);
        });
    }
    private static Item item(ValueInput in) {
        return in.read("id", Identifier.CODEC).map(BuiltInRegistries.ITEM::getValue).orElse(Items.AIR);
    }
    void load(ValueInput in) {
        clear();
        ticks = Math.max(0, in.getLongOr("ticks", 0));
        for (var code : QuantumComputer.StateCode.values())
            waits[code.ordinal()] = Math.max(0, in.getLongOr("wait_" + code.name().toLowerCase(java.util.Locale.ROOT), 0));
        for (var entry : in.childrenListOrEmpty("items")) {
            var item = item(entry);
            if (item == Items.AIR || items.size() >= LIMIT) continue;
            var flow = flow(item);
            flow.used = Math.max(0, entry.getLongOr("used", 0));
            flow.made = Math.max(0, entry.getLongOr("made", 0));
            flow.missed = Math.max(0, entry.getLongOr("missed", 0));
        }
        for (var entry : in.childrenListOrEmpty("stations")) {
            var item = item(entry);
            if (item != Items.AIR && stations.size() < LIMIT) work(item, Math.max(0, entry.getLongOr("energy", 0)),
                    Math.max(0, (int) entry.getLongOr("batches", 0)), Math.max(0, entry.getLongOr("ticks", 0)));
        }
    }
}
