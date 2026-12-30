package br.com.quantumindustries.qa;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import static br.com.quantumindustries.qa.FactoryScene.place;

/** Optional preview world scenery. Nothing here is added to normal world generation. */
final class FactoryHall {
    private final ServerLevel level;
    private final BlockPos center;

    FactoryHall(ServerLevel level, BlockPos center) { this.level = level; this.center = center; }
    private void put(int x, int y, int z, Block block) { place(level, center.offset(x, y, z), block); }

    void build(int width, int depth) {
        for (int x = -width; x <= width; x++) for (int z = -depth; z <= depth + 14; z++) {
            int edge = Math.min(width - Math.abs(x), depth - Math.abs(z));
            int a = Math.abs(x), b = Math.abs(z);
            Block floor = (a + b) % 7 < 2 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE;
            if (a % 6 == 3 || b % 6 == 3) floor = Blocks.POLISHED_ANDESITE;
            if (edge < 4) floor = (a + b) % 4 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES;
            if (edge == 3) floor = (a + b) % 10 == 0 ? Blocks.SEA_LANTERN : Blocks.WAXED_OXIDIZED_CUT_COPPER;
            put(x, -1, z, floor);
        }
        for (int x = -width; x <= width; x++) wall(x, -depth, 0, 1, x);
        for (int side : new int[]{-1, 1}) for (int z = -depth + 1; z <= depth + 12; z++)
            wall(side * width, z, -side, 0, z);
        for (int i = -width + 4; i < width; i += 8) {
            put(i, 0, -depth + 2, Blocks.BARREL);
            put(i + 1, 0, -depth + 2, Blocks.CRAFTING_TABLE);
            put(i, 1, -depth + 2, Blocks.LANTERN);
        }
    }
    private void wall(int x, int z, int dx, int dz, int t) {
        int i = Math.floorMod(t, 8);
        for (int y = 0; y < 16; y++) {
            Block block = switch (y) {
                case 0, 1 -> Blocks.DEEPSLATE_BRICKS;
                case 2, 13 -> Blocks.WAXED_WEATHERED_CUT_COPPER;
                case 3, 4, 5 -> Blocks.STONE_BRICKS;
                case 7, 8, 9, 10, 11, 12 -> i < 2 || i == 5 || y == 10 ? Blocks.GRAY_CONCRETE :
                        (i == 4 || i == 6) && y == 8 ? Blocks.SEA_LANTERN : Blocks.LIGHT_BLUE_STAINED_GLASS;
                default -> Blocks.POLISHED_DEEPSLATE;
            };
            put(x, y, z, block);
            if (i == 0) put(x + dx, y, z + dz, y % 5 == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_BASALT);
        }
        for (int step = 1; step <= 3; step++) put(x + step * dx, 5, z + step * dz, Blocks.WAXED_COPPER_GRATE);
        put(x + 3 * dx, 6, z + 3 * dz, Blocks.IRON_BARS);
        if (i == 0) {
            put(x + 3 * dx, 4, z + 3 * dz, Blocks.OCHRE_FROGLIGHT);
            for (int d = 2; d <= 7; d++)
                put(x + dx * d, Math.min(14, 9 + d), z + dz * d, Blocks.POLISHED_DEEPSLATE);
        }
    }
    void sector(int x, int z, int r) {
        for (int i = -r - 2; i <= r + 2; i++) for (int j = -r - 2; j <= r + 2; j++) {
            int d = Math.max(Math.abs(i), Math.abs(j));
            int line = Math.abs(i) + Math.abs(j);
            if (d == r + 2) put(x + i, -1, z + j, line >= 2 * r
                    ? (line % 2 == 0 ? Blocks.YELLOW_CONCRETE : Blocks.BLACK_CONCRETE)
                    : line % 7 == 0 ? Blocks.SEA_LANTERN : Blocks.WHITE_CONCRETE);
            if (d == r) put(x + i, -1, z + j, Blocks.POLISHED_DEEPSLATE);
        }
    }
}
