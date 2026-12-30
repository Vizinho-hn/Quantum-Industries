package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.Direction;

import static net.minecraft.core.Direction.*;

/** The two plane rings and the vertical ribs leave one continuous toroidal plasma channel. */
final class Torus {
    private Torus() {}

    static Blueprint plan(FusionPlant m) {
        int tier = m.tier(), r = 5 + tier * 2, radius = r - 2, mid = 2 + tier, top = 2 * mid;
        var b = new Blueprint.Builder(m.getBlockPos(), m.front(), 2 * r + 1, top + 1);
        var shell = ModBlocks.PLASMA_WALL.get();
        var winding = ModBlocks.TOROIDAL_COIL.get();
        var band = ModBlocks.CONTAINMENT_BAND.get();
        var pole = ModBlocks.TOKAMAK_SOLENOID.get();
        b.section(1);
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(-1, 0, 2 * r, ModBlocks.MATERIAL_OUTLET.get(), NORTH);
        b.section(2);
        b.add(1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 2 * r, ModBlocks.MATERIAL_OUTLET.get(), NORTH);
        b.section(3);
        b.add(-2, 0, 0, ModBlocks.FE_INLET.get(), SOUTH);
        b.add(2, 0, 0, ModBlocks.CRYOGENIC_INLET.get(), SOUTH);
        for (int side : new int[]{-1, 1}) {
            for (int k = 0; k < m.outlets() / 2; k++) {
                int dz = 2 * k + 1 - m.outlets() / 2;
                var face = side < 0 ? WEST : EAST;
                b.add(side * r, 0, r + dz, ModBlocks.FE_OUTLET.get(), face);
                b.add(side * r, 1, r + dz, ModBlocks.PARTICLE_CONVERTER.get(), face);
            }
            for (int i = 0; i <= tier; i++) {
                b.add(side * (1 + i), 1, 2 * r, ModBlocks.COOLING_FIN.get());
                b.extra(side * (1 + i), 2, 2 * r, ModBlocks.COOLING_FIN.get());
            }
        }
        b.section(0);
        for (int x = -r; x <= r; x++) for (int dz = -r; dz <= r; dz++) {
            int ax = Math.abs(x), az = Math.abs(dz), z = dz + r;
            double distance = Math.hypot(x, dz);
            double offset = Math.abs(distance - radius);
            Direction face = ax > az ? x < 0 ? WEST : EAST : dz < 0 ? SOUTH : NORTH;
            boolean axis = x == 0 || dz == 0;
            // A pair of stepped arches per face, each with its own inner and outer leg.
            int u = Math.max(ax, az), v = Math.min(ax, az);
            int inner = radius - 2, outer = r - 1;
            int root = Math.max(1, tier), tip = tier + 2;
            boolean leg = u == outer && v == tip || u == inner && v == root;
            boolean shoulder = u >= inner && u <= outer && v >= root && v <= tip
                    && Math.abs((u - inner) * (tip - root) - (v - root) * (outer - inner)) <= 2;
            boolean footing = offset < 1.8 || axis || distance < 1.5 || shoulder
                    || u == r && v <= Math.max(2, tier + 1);
            if (b.free(x, 0, z) && footing) b.add(x, 0, z, shoulder ? winding : shell);
            if (distance < .1 || tier >= 1 && axis && distance == 1 || tier == 2 && distance < 1.5) {
                for (int y = 1; y <= top; y++) b.add(x, y, z, y == top ? band : pole, face);
                continue;
            }
            if (shoulder) b.add(x, top, z, winding, face);
            else if (Math.abs(distance - (radius - 1)) < .65 || axis && distance < radius)
                b.add(x, top, z, band);
            for (int y = 1; y < top; y++) {
                if (!b.free(x, y, z)) continue;
                if (leg) {
                    b.add(x, y, z, y == mid ? ModBlocks.BEAM_MONITOR.get()
                            : y == 1 || y == top - 1 ? band : winding, face);
                } else if (offset <= 1.04) {
                    b.air(x, y, z);
                } else if (offset < 1.8 && (y == 1 || y == top - 1 && shoulder)) {
                    b.add(x, y, z, shell);
                }
            }
        }
        return b.build();
    }
}
