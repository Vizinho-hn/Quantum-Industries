package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

import static net.minecraft.core.Direction.*;

/** Local +Z points away from the operator. Each card provides one independent path through three orbits. */
public final class OrbitalStructure {
    public static final int SIZE = 31, HEIGHT = 19;
    private static final int[] RADII = {4, 8, 15};
    private static final Direction[] FACES = {SOUTH, EAST, NORTH, WEST};

    private OrbitalStructure() {}
    public static int radius(int band) { return RADII[band]; }
    public static int level(int band) { return 4 + 6 * band; }
    public static int section(int band, int card) { return 1 + 4 * band + card; }
    public static Direction face(Direction front, int card) {
        return switch (card) {
            case 0 -> front;
            case 1 -> front.getCounterClockWise();
            case 2 -> front.getOpposite();
            case 3 -> front.getClockWise();
            default -> throw new IllegalArgumentException("Invalid orbital sector");
        };
    }

    public static BlockPos node(BlockPos base, Direction front, int band, int card) {
        return base.above(level(band)).relative(face(front, card), radius(band));
    }

    static Blueprint plan(BlockPos base, Direction front) {
        var b = new Blueprint.Builder(base, front, SIZE, SIZE, HEIGHT, SIZE / 2);
        var truss = ModBlocks.ORBITAL_TRUSS.get();
        var bus = ModBlocks.LIGHT_BUS.get();
        // The recessed console stays reachable from the front of the 5 × 5 plinth.
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (z < 0 && Math.abs(x) < 2 || !b.free(x, 0, z)) continue;
            b.add(x, 0, z, Math.abs(x) == 2 && Math.abs(z) == 2 ? ModBlocks.INVAR_FRAME.get() : truss);
            if (Math.abs(x) == 2 && Math.abs(z) == 2)
                for (int y = 1; y <= 4; y++) b.add(x, y, z, truss);
        }
        for (int y = 1; y < HEIGHT; y++)
            b.add(0, y, 0, y == 2 ? ModBlocks.COORDINATOR_CORE.get() : bus);

        for (int band = 0; band < 3; band++) {
            int y = level(band), r = radius(band);
            var rail = band == 0 ? bus : band == 1 ? ModBlocks.HEAT_LOOP.get() : truss;
            for (int card = 0; card < 4; card++) {
                arc(b, band, card, rail);
                b.section(section(band, card));
                for (int d = 1; d < r; d++) place(b, card, 0, y, -d, rail, null);
                if (band == 0) {
                    place(b, card, 0, y + 1, -r, ModBlocks.MEMORY_RACK.get(), FACES[card]);
                } else if (band == 1) {
                    stairs(b, card, 4, 3, 6, truss);
                    for (int x = -2; x <= 2; x++)
                        place(b, card, x, y + 1, -r, x == 0 ? rail : ModBlocks.RADIATOR_VANE.get(), FACES[card]);
                    b.extra(rx(card, 0, -r), y + 2, rz(card, 0, -r), ModBlocks.COOLING_FIN.get());
                } else {
                    stairs(b, card, 10, 6, 11, truss);
                    place(b, card, 0, y + 1, -r, ModBlocks.FE_INLET.get(), FACES[card]);
                    for (int x = -4; x <= 4; x++) {
                        if (x == 0) continue;
                        place(b, card, x, y + 1, -r, ModBlocks.COLLECTOR_WING.get(), FACES[card]);
                        if (Math.abs(x) > 1) {
                            place(b, card, x, y + 2, -r, ModBlocks.COLLECTOR_WING.get(), FACES[card]);
                            place(b, card, x, y + 1, 1 - r, truss, null);
                        }
                    }
                }
            }
        }
        return b.build();
    }

    // Trace a four-connected circle. Each quadrant takes exactly 2r steps, with no diagonal gaps.
    private static void arc(Blueprint.Builder b, int band, int card, Block rail) {
        int r = radius(band), y = level(band), x = 0, z = -r;
        for (int i = 0; i < 2 * r; i++) {
            int group = i < r ? card : (card + 1) % 4;
            b.section(section(band, group));
            int offset = i < r ? i : i - 2 * r;
            Block part = rail;
            if (offset == 0) part = switch (band) {
                case 0 -> ModBlocks.ORBITAL_PROCESSOR.get();
                case 1 -> ModBlocks.ORBITAL_RADIATOR.get();
                default -> ModBlocks.ORBITAL_RECEIVER.get();
            };
            if (band == 1 && offset == -1) part = ModBlocks.CRYOGENIC_INLET.get();
            if (band == 1 && offset == 1) part = ModBlocks.COOLANT_RETURN.get();
            place(b, card, x, y, z, part, part == rail ? null : FACES[group]);
            int dx = Math.abs((x + 1) * (x + 1) + z * z - r * r);
            int dz = Math.abs(x * x + (z + 1) * (z + 1) - r * r);
            if (x < r && dx < dz) x++;
            else z++;
        }
    }

    private static void stairs(Blueprint.Builder b, int card, int floor, int start, int end, Block truss) {
        int x = start, z = -start;
        for (int i = 1; i <= 5; i++) {
            int target = start + (end - start) * i / 5;
            place(b, card, x, floor + i, z, truss, null);
            while (x < target) place(b, card, ++x, floor + i, z, truss, null);
            while (-z < target) place(b, card, x, floor + i, --z, truss, null);
        }
    }
    private static int rx(int card, int x, int z) {
        return switch (card) { case 0 -> x; case 1 -> -z; case 2 -> -x; default -> z; };
    }
    private static int rz(int card, int x, int z) { return rx(card, z, -x); }
    private static void place(Blueprint.Builder b, int card, int x, int y, int z, Block block, Direction face) {
        b.add(rx(card, x, z), y, rz(card, x, z), block, face);
    }
}
