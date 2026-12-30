package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.facility.AssemblyGuide;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.client.gui.VisorScreen.tr;

/** North-up grid shared by rendering and pointer input on both assembly screens. */
record AssemblyMap(Blueprint plan, List<List<Blueprint.Cell>> floors, int x0, int z0, int left, int top, int step) {
    static AssemblyMap fit(Facility core, int cx, int cy, int span, int maxStep) {
        int minX = core.getBlockPos().getX(), maxX = minX;
        int minZ = core.getBlockPos().getZ(), maxZ = minZ;
        var plan = core.plan();
        // Index only the geometry. A newly installed block must still update its colour immediately.
        List<List<Blueprint.Cell>> floors = new ArrayList<>(plan.height());
        for (int i = 0; i < plan.height(); i++) floors.add(new ArrayList<>());
        for (var cell : plan.cells()) {
            floors.get(cell.layer()).add(cell);
            minX = Math.min(minX, cell.pos().getX());
            maxX = Math.max(maxX, cell.pos().getX());
            minZ = Math.min(minZ, cell.pos().getZ());
            maxZ = Math.max(maxZ, cell.pos().getZ());
        }
        int width = maxX - minX + 1, depth = maxZ - minZ + 1;
        int step = Math.clamp(span / Math.max(width, depth), 1, maxStep);
        return new AssemblyMap(plan, floors, minX, minZ, cx - step * width / 2, cy - step * depth / 2, step);
    }

    List<Blueprint.Cell> layer(int index) { return floors.get(index); }
    int x(BlockPos p) { return left + (p.getX() - x0) * step; }
    int y(BlockPos p) { return top + (p.getZ() - z0) * step; }

    boolean click(Facility core, double mx, double my) {
        for (var cell : layer(core.layer())) {
            double dx = mx - x(cell.pos()), dy = my - y(cell.pos());
            if (dx >= 0 && dx < step && dy >= 0 && dy < step) {
                AssemblyGuide.toggle(core, cell);
                return true;
            }
        }
        return false;
    }

    static Component name(Blueprint.Cell cell) {
        return cell.block() == Blocks.AIR ? tr("model.clear") : cell.block().getName();
    }

    static Component hint(Facility core, Blueprint.Cell cell) {
        return tr(cell.equals(AssemblyGuide.target(core)) ? "model.removeHint" : "model.markHint");
    }

    void annotate(GuiGraphicsExtractor g, Facility core, Blueprint.Cell cell, int x, int y) {
        int w = step - 1;
        if (cell.block() == Blocks.AIR && w >= 4) {
            for (int j = 1; j < w - 1; j++) {
                for (int i = 1 + (j % 4); i < w - 1; i += 4) g.fill(x + i, y + j, x + i + 1, y + j + 1, 0x90dca594);
            }
        }
        if (cell.face() != null && step >= 7) {
            int dx = cell.face().getStepX(), dz = cell.face().getStepZ();
            int cx = x + w / 2 + dx * (w / 2 - 1), cy = y + w / 2 + dz * (w / 2 - 1);
            for (int i = 0; i < (step > 15 ? 3 : 2); i++) {
                int a = cx - i * dx, b = cy - i * dz;
                g.fill(a - i * Math.abs(dz), b - i * Math.abs(dx),
                        a + i * Math.abs(dz) + 1, b + i * Math.abs(dx) + 1, 0xffe6fcfa);
            }
        }
        if (!cell.equals(AssemblyGuide.target(core))) return;
        int edge = w >= 11 ? 2 : 1;
        g.fill(x, y, x + w, y + edge, 0xff67efff);
        g.fill(x, y + w - edge, x + w, y + w, 0xff67efff);
        g.fill(x, y, x + edge, y + w, 0xff67efff);
        g.fill(x + w - edge, y, x + w, y + w, 0xff67efff);
    }
}
