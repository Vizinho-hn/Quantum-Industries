package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.menu.FacilityMenu;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** One survey per visible tick. Use the server's bill order for stock, excluding air and upgrade sockets. */
final class ConstructionBill {
    static final class Row {
        final Block block;
        final ItemStack icon;
        final int total;
        int built, stocked;

        Row(Block block, int total) {
            this.block = block;
            this.icon = new ItemStack(block);
            this.total = total;
        }
        int needed() { return Math.max(0, total - built - stocked); }
    }
    private final LinkedHashMap<Block, Row> lookup = new LinkedHashMap<>();
    private Blueprint plan;
    private List<Row> rows;
    private long tick;
    private int needed;

    List<Row> rows() { return rows; }
    int needed() { return needed; }
    Row find(Block block) { return lookup.get(block); }

    void refresh(FacilityMenu menu, Level level) {
        var current = menu.machine().plan();
        if (current != plan) {
            plan = current;
            lookup.clear();
            plan.materials().forEach((block, total) -> lookup.put(block, new Row(block, total)));
            rows = List.copyOf(lookup.values());
            tick = Long.MIN_VALUE;
        }
        if (tick != level.getGameTime()) {
            tick = level.getGameTime();
            for (Row row : rows) row.built = 0;
            for (var cell : plan.cells()) {
                if (cell.optional()) continue;
                Row row = lookup.get(cell.block());
                if (row != null && cell.test(level) == Blueprint.Fault.OK) row.built++;
            }
        }
        needed = 0;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            row.stocked = menu.stocked(i);
            needed += row.needed();
        }
    }
}
