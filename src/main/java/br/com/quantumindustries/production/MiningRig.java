package br.com.quantumindustries.production;

import java.util.ArrayList;
import java.util.List;

/** Coordinates in the winch's frame. Positive Z points away from the operator, into the pit. */
public final class MiningRig {
    public enum Part { GEARBOX, TRESTLE, RAIL, SHAFT }
    public record Mount(int x, int y, int z, Part part) {}
    public record Cell(int x, int z, int depth, int column) {
        public int distance() { return Math.abs(x) + z; }
        public int top() { return 1 - depth; }
    }

    private static final MiningRig[] SIZES = {new MiningRig(1), new MiningRig(2), new MiningRig(3)};
    private final int radius, width;
    private final List<Mount> frame;
    private final List<Cell> cuts;

    public static MiningRig of(int radius) { return SIZES[Math.clamp(radius, 1, 3) - 1]; }
    public int radius() { return radius; }
    public int span() { return width + 2; }
    public int depthLimit() { return 12 * radius; }
    public int columns() { return width * width; }
    public int capacity() { return cuts.size(); }
    public List<Mount> frame() { return frame; }
    public Cell cell(int index) { return cuts.get(index); }

    private MiningRig(int radius) {
        this.radius = radius;
        width = 2 * radius - 1;
        var parts = new ArrayList<Mount>();
        for (int side : new int[]{-radius, radius}) {
            for (int z : new int[]{0, 2 * radius})
                for (int y = 0; y < 3; y++) {
                    // Both sockets would otherwise be blocked by the front feet on the 3×3 tower.
                    var part = side < 0 && z == 0 && y == 0 ? Part.GEARBOX : Part.TRESTLE;
                    parts.add(new Mount(side, y, z, part));
                }
        }
        for (int side : new int[]{-radius, radius})
            for (int z = 0; z < span(); z++) parts.add(new Mount(side, 3, z, Part.RAIL));
        for (int x = 1 - radius; x < 0; x++) parts.add(new Mount(x, 0, 0, Part.SHAFT));
        frame = List.copyOf(parts);

        // A wider carriage takes more consecutive bites before returning to the discharge chute.
        var path = new ArrayList<Cell>();
        for (int layer = 1; layer <= depthLimit(); layer += radius) {
            for (int row = 0; row < width; row++) {
                for (int col = 0; col < width; col++) {
                    int x = (col + 1 - radius) * (row % 2 == 0 ? 1 : -1);
                    for (int bite = 0; bite < radius; bite++)
                        path.add(new Cell(x, row + 1, layer + bite, row * width + col));
                }
            }
        }
        cuts = List.copyOf(path);
    }
}
