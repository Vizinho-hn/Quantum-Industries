package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;

/** Read back the real widget after input. The test projects an actual block centre independently of the picking ray. */
public final class BlueprintProbe {
    private BlueprintProbe() {}
    public record Point(double x, double y, Blueprint.Cell expected) {}

    private static BlueprintLens widget(Minecraft game) {
        for (var child : game.screen.children()) if (child instanceof BlueprintLens view && view.visible) return view;
        throw new AssertionError("Missing blueprint widget");
    }

    public static Blueprint.Cell selected(Minecraft game) { return widget(game).selected(); }
    public static boolean textured(Minecraft game) { return widget(game).textured(); }
    public static int zoom(Minecraft game) { return widget(game).zoom(); }
    public static Point center(Minecraft game) {
        var view = widget(game);
        return new Point(view.getX() + view.getWidth() * .5, view.pictureY() + view.pictureHeight() * .5, view.selected());
    }
    public static Point guide(Minecraft game) {
        var view = widget(game);
        return new Point(view.getX() + 60, view.getY() + 8, null);
    }
    public static Point tool(Minecraft game, boolean zoom) {
        var view = widget(game);
        return new Point(zoom ? view.getRight() - 11 : view.getX() + 11, view.getY() + 8, null);
    }
    public static boolean single(Minecraft game) { return widget(game).single(); }

    public static void verifyFloors(Facility core) {
        var map = AssemblyMap.fit(core, 76, 118, 124, 31);
        int i = 0;
        for (int y = 0; y < core.plan().height(); y++) {
            for (var cell : map.layer(y)) {
                if (cell.layer() != y || core.plan().cells().get(i++) != cell)
                    throw new AssertionError("Wrong layer for " + cell);
            }
        }
        if (i != core.plan().cells().size()) throw new AssertionError("Missing floor cells");
    }

    /** Use the outermost footprint, independently of the grid hit test. */
    public static Point floor(Minecraft game, Facility core) {
        boolean reactor = game.screen instanceof ReactorScreen;
        int cx = (game.screen.width - (reactor ? VisorScreen.W : QuiMachineScreen.W)) / 2 + (reactor ? 59 : 76);
        int cy = (game.screen.height - (reactor ? 188 : QuiMachineScreen.H)) / 2 + (reactor ? 70 : 118);
        var cells = core.plan().cells();
        var positions = java.util.stream.Stream.concat(java.util.stream.Stream.of(core.getBlockPos()),
                cells.stream().map(Blueprint.Cell::pos)).toList();
        var xs = positions.stream().mapToInt(p -> p.getX()).summaryStatistics();
        var zs = positions.stream().mapToInt(p -> p.getZ()).summaryStatistics();
        int width = xs.getMax() - xs.getMin() + 1, depth = zs.getMax() - zs.getMin() + 1;
        int step = Math.min(reactor ? 17 : 31, (reactor ? 88 : 124) / Math.max(width, depth));
        var target = cells.stream().filter(c -> c.layer() == core.layer() && c.block() != Blocks.AIR)
                .max(java.util.Comparator.comparingDouble(c -> c.pos().distSqr(core.getBlockPos()))).orElseThrow();
        return new Point(cx - width * step / 2 + (target.pos().getX() - xs.getMin() + .5) * step,
                cy - depth * step / 2 + (target.pos().getZ() - zs.getMin() + .5) * step, target);
    }

    public static Point aim(Minecraft game, Facility core) {
        var view = widget(game);
        if (!view.single()) throw new AssertionError("Single floor mode not active");
        var base = core.getBlockPos();
        var cells = core.plan().cells();
        int x0 = base.getX(), z0 = base.getZ(), x1 = x0, z1 = z0;
        for (var cell : cells) {
            x0 = Math.min(x0, cell.pos().getX());
            x1 = Math.max(x1, cell.pos().getX());
            z0 = Math.min(z0, cell.pos().getZ());
            z1 = Math.max(z1, cell.pos().getZ());
        }
        double x = .5 * (x0 + x1), z = .5 * (z0 + z1);
        double radius = .75 + Math.hypot(base.getX() - x, base.getZ() - z);
        Blueprint.Cell target = null;
        for (var cell : cells) {
            if (cell.layer() != view.cut()) continue;
            radius = Math.max(radius, .75 + Math.hypot(cell.pos().getX() - x, cell.pos().getZ() - z));
            if (target == null && cell.block() != Blocks.AIR && !cell.optional()) target = cell;
        }
        if (target == null) throw new AssertionError("No required parts on level " + view.cut());
        double yaw = Math.toRadians(core.front().toYRot() - 32), tilt = Math.toRadians(54);
        double dx = target.pos().getX() - x, dz = target.pos().getZ() - z;
        double fit = .48 * Math.min(view.getWidth() / radius, view.pictureHeight() / (radius * Math.sin(tilt) + .6 * Math.cos(tilt)));
        double u = fit * (dx * Math.cos(yaw) + dz * Math.sin(yaw));
        double v = fit * (dz * Math.cos(yaw) - dx * Math.sin(yaw)) * Math.sin(tilt);
        return new Point(view.getX() + .5 * view.getWidth() + u, view.pictureY() + .5 * view.pictureHeight() + v, target);
    }
}
