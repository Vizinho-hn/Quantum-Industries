package br.com.quantumindustries.mechanical;

import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.client.codex.MiningDiorama;
import br.com.quantumindustries.client.render.MiningAssembly;
import br.com.quantumindustries.production.MiningCycle;
import br.com.quantumindustries.production.MiningCycle.Phase;
import br.com.quantumindustries.production.MiningFrame;
import br.com.quantumindustries.production.MiningRig;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumSet;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** No world or client. Run the same motion, indexing, masking and recovery code the winch uses. */
final class MiningCycleCheck {
    private MiningCycleCheck() {}

    static void verify() {
        for (int radius = 1; radius <= 3; radius++) {
            frame(radius);
            walk(radius, false);
            walk(radius, true);
        }
        interruptions();
        geometry();
        discharge();
        diorama();
        System.out.println("PASS: mining winch 3/5/7, 1128 unique targets, closed columns, stalls, recovery and pivots");
    }

    private static void frame(int r) {
        var rig = MiningRig.of(r);
        check(rig.span() == 2 * r + 1 && rig.depthLimit() == 12 * r, "bounds");
        check(rig.capacity() == new int[]{0, 12, 216, 900}[r], "excavation volume");
        check(rig.frame().size() == 12 + 2 * rig.span() + r - 1, "four uprights, two tracks and drive");
        for (var front : Direction.Plane.HORIZONTAL) {
            var origin = new BlockPos(-17, 80, 15);
            var frame = new MiningFrame(origin, front, rig);
            var occupied = new HashSet<BlockPos>();
            int drives = 0, posts = 0, tracks = 0, shafts = 0;
            for (var p : rig.frame()) {
                var pos = frame.at(p.x(), p.y(), p.z());
                check(occupied.add(pos) && !origin.equals(pos), "overlapping timberwork");
                if (p.part() != MiningRig.Part.SHAFT)
                    check(Math.abs(p.x()) == r && p.z() >= 0 && p.z() <= 2 * r, "rail alignment");
                switch (p.part()) {
                    case SHAFT -> {
                        check(p.x() < 0 && p.x() > -r && p.y() == 0 && p.z() == 0, "misaligned shaft");
                        shafts++;
                    }
                    case GEARBOX -> {
                        check(pos.equals(origin.relative(front.getCounterClockWise(), r)), "drive on drum axis");
                        drives++;
                    }
                    case TRESTLE -> {
                        check(p.y() >= 0 && p.y() < 3 && (p.z() == 0 || p.z() == 2 * r), "corner post");
                        posts++;
                    }
                    case RAIL -> {
                        check(p.y() == 3, "track height");
                        tracks++;
                    }
                }
            }
            check(drives == 1 && posts == 11 && tracks == 2 * rig.span() && shafts == r - 1, "material bill");
            for (int d = 1; d < r; d++)
                check(occupied.contains(origin.relative(front.getCounterClockWise(), d)), "missing shaft");
            var ground = new HashSet<BlockPos>();
            for (int i = 0; i < rig.capacity(); i++) {
                var cell = rig.cell(i);
                var pos = frame.target(cell);
                check(pos.equals(origin.relative(front.getClockWise(), cell.x())
                        .relative(front.getOpposite(), cell.z()).below(cell.depth())), "wrong quadrant");
                check(Math.abs(cell.x()) < r && cell.z() > 0 && cell.z() < 2 * r, "outside pit");
                check(cell.depth() >= 1 && cell.depth() <= rig.depthLimit(), "outside depth limit");
                check(ground.add(pos) && (cell.depth() == 1 || ground.contains(pos.above())), "unsafe or duplicate cut");
            }
        }
    }

    private static void walk(int radius, boolean obstructed) {
        var cycle = new MiningCycle(radius);
        var rig = cycle.rig();
        var first = EnumSet.noneOf(Phase.class);
        var cuts = new HashSet<MiningRig.Cell>();
        int unloads = 0, attempted = 0;
        for (int tick = 0; cycle.phase() != Phase.DONE; tick++) {
            check(tick < 300_000, "winch stalled");
            var phase = cycle.phase();
            var cell = cycle.cell();
            int progress = cycle.signal(false);
            check(progress >= 0 && progress <= 13, "progress consumed alarm band");
            if (cycle.cursor() == rig.capacity() - 1) check(progress == 13, "last target signal");
            var before = cycle.pose(0);
            check((cycle.closed() & (1 << cell.column())) == 0 || cycle.returning(), "drilling a closed column");
            if (phase == Phase.UNLOAD) {
                unloads++;
                check(cycle.signal(true) == 14, "ready for output");
                check(cycle.load() == 0 && before.tilt() == 1, "chute not open");
                check(!cycle.drive(500, 1) && before.equals(cycle.pose(0)), "pushing through a blocked outlet");
                cycle = resume(cycle);
                cycle.emptied();
            } else {
                check(cycle.load() == 6 * radius + 2 * ((cell.depth() - 1) / 12), "load vs depth");
                boolean paid = cycle.drive(.58, 2.5);
                if (first.add(phase) || tick % 127 == 0) cycle = resume(cycle);
                if (!paid) continue;
                var end = cycle.pose(0);
                if (phase == Phase.OUT && obstructed && cell.column() == 1) {
                    cycle.closeColumn();  // Block placed in a previously open bore.
                } else if (phase == Phase.CUT) {
                    attempted++;
                    check(end.x() == cell.x() && end.z() == cell.z() && end.y() == cell.top(), "head off target");
                    if (obstructed && cell.column() == 0 && cell.depth() == 2) cycle.closeColumn();
                    else {
                        check(cuts.add(cell), "duplicate drop");
                        cycle.cut(true);
                    }
                } else cycle.completeMotion();
                var next = cycle.pose(0);
                check(Math.abs(next.x() - end.x()) + Math.abs(next.y() - end.y()) + Math.abs(next.z() - end.z())
                        + Math.abs(next.tilt() - end.tilt()) < 1e-8, "jump at " + phase);
            }
        }
        int expected = obstructed ? Math.max(0, rig.columns() - 2) * rig.depthLimit() + 1 : rig.capacity();
        check(cuts.size() == expected && attempted == expected + (obstructed ? 1 : 0), "column mask");
        check(cycle.load() == 0 && cycle.parked() && cycle.cursor() == rig.capacity(), "terminal state");
        check(cycle.signal(false) == 15, "completed mine signal");
        check(!resume(cycle).drive(200, 1), "finished winch restarted");
        if (!obstructed) check(unloads == rig.capacity() / radius, "trip capacity");
    }

    private static MiningCycle resume(MiningCycle c) {
        var restored = MiningCycle.restore(c.rig().radius(), c.cursor(), c.closed(), c.phase().name(), c.stroke());
        check(restored.phase() == c.phase() && restored.stroke() == c.stroke() && restored.pose(0).equals(c.pose(0))
                && restored.cursor() == c.cursor() && restored.closed() == c.closed(), "resume moved the head");
        return restored;
    }

    private static void interruptions() {
        var start = new MiningCycle(3);
        for (double work : new double[]{Double.NaN, Double.POSITIVE_INFINITY, 0, -10})
            check(!start.drive(work, 1) && start.parked(), "free work");
        expectBlocked(start::completeMotion);
        expectBlocked(start::emptied);
        expectBlocked(start::closeColumn);
        var soft = MiningCycle.restore(3, 0, 0, "CUT", 0);
        var hard = MiningCycle.restore(3, 0, 0, "CUT", 0);
        soft.drive(.1, 0);
        hard.drive(.1, 15);
        check(soft.stroke() > hard.stroke() && hard.stroke() > 0, "hardness ignored");
        hard.restartCut();
        check(hard.stroke() == 0, "changed block retained paid work");
        expectBlocked(() -> hard.cut(true));
        var broken = MiningCycle.restore(3, 0, 0, "CUT", 1);
        broken.cut(false);
        check(broken.phase() == Phase.LIFT && broken.load() > 0 && broken.cursor() == 0, "lost broken-tool load");
        while (!broken.parked()) {
            if (broken.phase() == Phase.UNLOAD) broken.emptied();
            else if (broken.drive(2, 1)) broken.completeMotion();
        }
        check(broken.cell().depth() == 2 && broken.cursor() == 1, "replacement must resume below last cut");
        var invalid = MiningCycle.restore(-4, -8, 4, "INVALID", Double.NaN);
        check(invalid.parked() && invalid.closed() == 0 && invalid.cursor() == 0, "bad state recovery");
    }

    // Project the largest cargo envelope into each bone's own frame, using the actual compiled cubes.
    private static void discharge() {
        var mesh = QksModelCache.get("mine_skip");
        for (String name : new String[]{"cutter", "bucket", "suspension"}) {
            var data = mesh.bone(name).quads();
            int stride = br.com.quantumindustries.client.kinetic.QksCompiledModel.FLOATS_PER_VERTEX;
            for (int cube = 0; cube < data.length; cube += 24 * stride) {
                double[] min = {100, 100, 100}, max = {-100, -100, -100};
                for (int v = cube; v < cube + 24 * stride; v += stride)
                    for (int axis = 0; axis < 3; axis++) {
                        min[axis] = Math.min(min[axis], data[v + axis] * 16);
                        max[axis] = Math.max(max[axis], data[v + axis] * 16);
                    }
                if (min[0] >= 10.4 || max[0] <= 5.6) continue;
                for (int step = 0; step <= 1000; step++) {
                    var head = MiningCycle.restore(1, 0, 0, "TIP", step / 1000.0).pose(0);
                    double turn = name.equals("bucket") ? -Math.toRadians(head.bucketAngle()) : 0;
                    for (double height : new double[]{1, 3.8, 4.8}) {
                        var piece = head.payload(height);
                        double y = piece.y() - 11.5, z = piece.z() - 8;
                        double cy = 11.5 + y * Math.cos(turn) - z * Math.sin(turn);
                        double cz = 8 + y * Math.sin(turn) + z * Math.cos(turn);
                        double a = turn + Math.toRadians(piece.angle());
                        double dy = height / 2 * Math.abs(Math.cos(a)) + 1.9 * Math.abs(Math.sin(a));
                        double dz = height / 2 * Math.abs(Math.sin(a)) + 1.9 * Math.abs(Math.cos(a));
                        if (cy + dy > min[1] && cy - dy < max[1] && cz + dz > min[2] && cz - dz < max[2])
                            throw new AssertionError("cargo hits " + name + "/" + cube / (24 * stride) + " at " + step);
                        if (step == 1000) {
                            check(Math.abs(piece.y() + head.y() * 16 - height / 2 - 14.53) < 1e-8, "floating stock");
                            check(Math.abs(piece.z() + head.z() * 16 - 3.5) < 1e-8, "missed tray");
                        }
                    }
                }
            }
        }
    }

    private static void diorama() {
        var visited = EnumSet.noneOf(Phase.class);
        var pose = new PoseStack();
        var counts = new java.util.HashMap<String, Integer>();
        MiningAssembly.Painter paint = (texture, bone, light) -> {
            check(pose.last().pose().isFinite() && pose.last().normal().isFinite(), "invalid transform");
            counts.merge(bone.name(), 1, Integer::sum);
        };
        for (int step = 0; step < 1000; step++) {
            var scene = MiningDiorama.at(step / 1000f);
            visited.add(scene.phase());
            check(!(scene.hasOre() && scene.loaded()), "duplicated ore in Codex");
            check(scene.phase() == Phase.RESET || scene.hasOre() || scene.loaded(), "missing ore in Codex");
            if (scene.phase() == Phase.CUT) check(scene.hasOre(), "ore left the pit before cutting");
            if (scene.phase() == Phase.LIFT) check(scene.loaded(), "empty trip in Codex");
            counts.clear();
            var head = scene.head();
            MiningAssembly.drive(pose, paint, 0, step, scene.phase() == Phase.UNLOAD, head.payout(12));
            MiningAssembly.hoist(pose, paint, 1, head, true, 0, 0, null);
            if (scene.loaded()) {
                pose.pushPose();
                MiningAssembly.locatePayload(pose, head, 4.8);
                check(pose.last().pose().isFinite(), "invalid payload");
                pose.popPose();
            }
            check(pose.isEmpty() && counts.get("drum") == 1 && counts.get("girder") == 1
                    && counts.get("bogie") == 2 && counts.get("cutter") == 1, "incomplete Codex trip");
        }
        check(visited.equals(EnumSet.of(Phase.OUT, Phase.LOWER, Phase.CUT, Phase.LIFT, Phase.BACK,
                Phase.TIP, Phase.UNLOAD, Phase.RESET)), "incomplete Codex timeline");
        var deep = MiningCycle.restore(3, 899, 0, "CUT", .4).pose(0);
        counts.clear();
        MiningAssembly.hoist(pose, paint, 3, deep, true, 0, 0, new int[40]);
        check(counts.get("girder") == 5 && counts.get("lines") == 38 && deep.payout(36) == 1,
                "deep cable or gauge");
    }

    private static void geometry() {
        pivot("mining_winch", "drum", .5, .5);
        pivot("mine_bridge", "sheave", .5, 3.5 / 16);
        pivot("mine_bridge", "bogie", 1.5, .5);
        pivot("mine_skip", "bucket", .5, 11.5 / 16);
        pivot("mine_skip", "cutter", .5, 0);
        pivot("mine_skip", "lines", 1.5, .5);
    }

    private static void pivot(String model, String name, double x, double y) {
        var bone = QksModelCache.get(model).bone(name);
        check(bone != null && bone.quads().length > 0 && bone.pivotX() == x && bone.pivotZ() == .5
                && bone.pivotY() == y, model + " / " + name);
    }

    private static void expectBlocked(Runnable action) {
        try { action.run(); } catch (IllegalStateException expected) { return; }
        throw new AssertionError("mining winch accepted an unpaid transition");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError("Mining winch: " + message);
    }
}
