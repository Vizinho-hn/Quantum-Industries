package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import static net.minecraft.core.Direction.*;

/** Both controllers accept the original vessel. An upgrade replaces the center and adds three modules behind the front windows. */
final class ReactorVessel {
    private ReactorVessel() {}

    static Blueprint plan(Facility machine, boolean thermal) {
        int tier = machine.tier();
        int r = tier + 3, mid = r - 1, top = 2 * mid;
        var b = new Blueprint.Builder(machine.getBlockPos(), machine.front(), r * 2 + 1, top + 1);
        var shell = ModBlocks.KILN_CASING.get();
        var band = ModBlocks.CONTAINMENT_BAND.get();
        var center = thermal ? ModBlocks.FUEL_CHANNEL.get() : ModBlocks.CONVERTER_CORE.get();
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        b.add(-r, 0, r, ModBlocks.WATER_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.FE_OUTLET.get(), EAST);
        for (int side : new int[]{-r, r}) for (int z : new int[]{1, 2 * r - 1}) {
            for (int y = 0; y < top - 1; y++) b.add(side, y, z, y % 2 == 0 ? band : shell);
            for (int y = top - 1; y <= top; y++) {
                if (y == top - 1 && (tier == 2 || z == 1)) b.add(side, y, z, ModBlocks.COOLING_FIN.get());
                else if (!thermal || y == top - 1 || tier == 2 || tier == 1 && z == 1)
                    b.extra(side, y, z, ModBlocks.COOLING_FIN.get());
            }
        }
        if (thermal) {
            b.add(-1, mid, 1, ModBlocks.STEAM_DRUM.get(), SOUTH);
            b.add(0, mid, 1, ModBlocks.TURBINE_STAGE.get(), SOUTH);
            b.add(1, mid, 1, ModBlocks.STEAM_RETURN.get(), SOUTH);
        }
        for (int x = -r; x <= r; x++) for (int dz = -r; dz <= r; dz++) {
            int ax = Math.abs(x), az = Math.abs(dz), edge = ax + az;
            if (edge > 2 * r - 2) continue;
            boolean wall = ax == r || az == r || edge == 2 * r - 2;
            int z = r + dz;
            for (int y = 0; y <= top; y++) {
                if (!b.free(x, y, z)) continue;
                if (y == 0 || y == top) b.add(x, y, z, wall && y == top || edge == 0 ? band : shell);
                else if (ax + az == 0) b.add(0, y, z, y == mid ? center : band);
                else if (!wall) b.air(x, y, z);
                else if ((ax == r || az == r) && Math.abs(y - mid) <= tier)
                    b.add(x, y, z, ModBlocks.PULSE_WINDOW.get(), az == r ? dz < 0 ? SOUTH : NORTH : x < 0 ? WEST : EAST);
                else b.add(x, y, z, edge == 2 * r - 2 || y == 1 ? band : shell);
            }
        }
        return b.build();
    }
}
