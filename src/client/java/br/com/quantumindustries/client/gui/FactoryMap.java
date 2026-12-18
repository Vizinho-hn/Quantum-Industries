package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactoryReport.Kind;
import br.com.quantumindustries.orders.FactoryReport.Link;
import br.com.quantumindustries.orders.FactoryReport.Node;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;
import static br.com.quantumindustries.orders.FactoryReport.tr;

/** Architectural plan of the server's breadth-first routes. No client chunk reads. */
final class FactoryMap {
    private static final int X = 195, Z = 141, LEFT = 16, RIGHT = 376, TOP = 72, BOTTOM = 211;
    private static final int GRID = 0xff18323b, TRACK = 0xff398794, HIGHLIGHT = 0xfff4be6d;
    private final Map<BlockPos, Link> links = new LinkedHashMap<>();
    private final Map<BlockPos, Node> devices = new LinkedHashMap<>();
    private final Map<Long, BlockPos> visible = new HashMap<>();
    private List<Integer> floors = List.of();
    private BlockPos root;
    private int minX, maxX, minZ, maxZ;
    private int scale = 1, zoom;
    private double cx, cz;

    void update(FactoryReport report) {
        root = report.origin();
        links.clear();
        devices.clear();
        for (var link : report.links()) links.put(link.pos(), link);
        for (var node : report.nodes()) devices.put(node.pos(), node);
        var heights = new TreeSet<Integer>();
        minX = maxX = root.getX();
        minZ = maxZ = root.getZ();
        var positions = new HashSet<>(links.keySet());
        positions.addAll(devices.keySet());
        for (var p : positions) {
            heights.add(p.getY());
            minX = Math.min(minX, p.getX());
            maxX = Math.max(maxX, p.getX());
            minZ = Math.min(minZ, p.getZ());
            maxZ = Math.max(maxZ, p.getZ());
        }
        floors = List.copyOf(heights);
        fit();
    }
    int pages() { return floors.size() > 1 ? 1 + floors.size() : 1; }
    private void fit() {
        int base = Math.max(1, Math.min(28, Math.min((RIGHT - LEFT - 22) / Math.max(1, maxX - minX),
                (BOTTOM - TOP - 22) / Math.max(1, maxZ - minZ))));
        if (zoom == 0) {
            cx = (minX + maxX) * .5;
            cz = (minZ + maxZ) * .5;
        }
        scale = Math.min(48, base << zoom);
    }
    private static boolean inside(double x, double z) {
        return x >= LEFT && x < RIGHT && z >= TOP && z < BOTTOM;
    }
    boolean zoom(double x, double z, double dy) {
        if (!inside(x, z)) return false;
        double anchorX = cx + (x - X) / scale, anchorZ = cz + (z - Z) / scale;
        int before = zoom;
        zoom = Math.clamp(zoom + (dy > 0 ? 1 : -1), 0, 6);
        if (scale >= 48 && dy > 0) zoom = before;
        fit();
        if (zoom > 0) {
            cx = anchorX - (x - X) / scale;
            cz = anchorZ - (z - Z) / scale;
        }
        return true;
    }
    private int x(BlockPos p) { return X + (int) Math.round((p.getX() - cx) * scale); }
    private int z(BlockPos p) { return Z + (int) Math.round((p.getZ() - cz) * scale); }
    private static long key(int x, int z) { return BlockPos.asLong(x, 0, z); }
    private BlockPos hover(double x, double z) {
        if (!inside(x, z)) return null;
        int bx = (int) Math.round(cx + (x - X) / scale);
        int bz = (int) Math.round(cz + (z - Z) / scale);
        var p = visible.get(key(bx, bz));
        return p != null && Math.abs(x(p) - x) <= 13 && Math.abs(z(p) - z) <= 13 ? p : null;
    }
    Node pick(double x, double z) { return devices.get(hover(x, z)); }
    private boolean onFloor(BlockPos pos, int slice) {
        return slice == 0 || pos.getY() == floors.get(slice - 1);
    }
    private static void rect(GuiGraphicsExtractor g, int ox, int oy, int x, int y, int xx, int yy, int color) {
        int x0 = Math.max(LEFT, x), y0 = Math.max(TOP, y);
        int x1 = Math.min(RIGHT, xx), y1 = Math.min(BOTTOM, yy);
        if (x0 < x1 && y0 < y1) g.fill(ox + x0, oy + y0, ox + x1, oy + y1, color);
    }
    void draw(FactoryScreen screen, GuiGraphicsExtractor g, int slice, int mx, int my, int ox, int oy) {
        screen.fitted(g, tr("map"), 17, 58, 206, .96f, ACCENT);
        screen.fitted(g, slice == 0 ? tr("all") : tr("level", floors.get(slice - 1)), 255, 58, 116, .96f, COLD);
        if (scale >= 7) {
            int x0 = X - (int) Math.round(cx * scale) - scale / 2;
            int z0 = Z - (int) Math.round(cz * scale) - scale / 2;
            for (int i = LEFT + Math.floorMod(x0 - LEFT, scale); i < RIGHT; i += scale)
                rect(g, ox, oy, i, TOP, i + 1, BOTTOM, GRID);
            for (int i = TOP + Math.floorMod(z0 - TOP, scale); i < BOTTOM; i += scale)
                rect(g, ox, oy, LEFT, i, RIGHT, i + 1, GRID);
        }
        visible.clear();
        for (var p : links.keySet()) if (onFloor(p, slice)) visible.put(key(p.getX(), p.getZ()), p);
        for (var p : devices.keySet()) if (onFloor(p, slice)) visible.put(key(p.getX(), p.getZ()), p);
        BlockPos hover = hover(mx, my);
        var path = new HashSet<BlockPos>();
        for (var p = hover; p != null && path.add(p) && links.containsKey(p); p = links.get(p).parent()) {}
        for (var link : links.values()) {
            var p = link.pos();
            var q = link.parent();
            if (!onFloor(p, slice) && !onFloor(q, slice)) continue;
            int color = path.contains(p) ? HIGHLIGHT : link.kind() == Kind.STORAGE ? GOOD : TRACK;
            int x1 = x(p), z1 = z(p), x2 = x(q), z2 = z(q);
            int radius = scale < 7 ? 0 : 1;
            if (link.kind() != Kind.LOCAL)
                rect(g, ox, oy, Math.min(x1, x2) - radius, Math.min(z1, z2) - radius,
                        Math.max(x1, x2) + radius + 1, Math.max(z1, z2) + radius + 1, color);
            if (onFloor(p, slice) && scale >= 7) {
                rect(g, ox, oy, x1 - 3, z1 - 3, x1 + 4, z1 + 4, link.kind() == Kind.READER ? COLD : color);
                rect(g, ox, oy, x1 - 1, z1 - 1, x1 + 2, z1 + 2, 0xff11212b);
            }
        }
        for (var entry : devices.entrySet()) {
            var p = entry.getKey();
            if (!p.equals(visible.get(key(p.getX(), p.getZ())))) continue;
            int x = x(p), y = z(p);
            int radius = Math.min(11, Math.max(1, (scale - 2) / 2));
            int hue = p.equals(hover) || p.equals(root) ? HIGHLIGHT : entry.getValue().warning() ? HOT : COLD;
            rect(g, ox, oy, x - radius, y - radius, x + radius + 1, y + radius + 1, hue);
            if (radius >= 9 && inside(x - 9, y - 9) && inside(x + 8, y + 8)) {
                rect(g, ox, oy, x - radius + 1, y - radius + 1, x + radius, y + radius, 0xff15262e);
                g.item(new ItemStack(entry.getValue().icon()), ox + x - 8, oy + y - 8);
            }
        }
        g.fill(ox + 16, oy + 215, ox + 374, oy + 216, TRACK);
        Component info = tr("path");
        if (hover != null) {
            var node = devices.get(hover);
            var label = node == null ? tr(links.get(hover).kind() == Kind.READER ? "marker" : "cable")
                    : new ItemStack(node.icon()).getHoverName();
            info = tr("at", label, hover.toShortString());
        }
        screen.fitted(g, info, 18, 225, 351, .95f, hover == null ? MUTED : TEXT);
    }
}
