package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.client.render.BeamMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** A segmented detector on the existing service cross. The four Bragg rings are an optical projection. */
final class DiffractionRenderer {
    private static final Identifier SHEET = Identifier.fromNamespaceAndPath("quantumindustries",
            "textures/block/diffraction_detector.png");
    private static final int ICE = 0x64f8e2, GOLD = 0xffc260;
    private static final int[] FACETS = {0xae6deb, 0x8556c2, 0x563693, 0x7b55c4, 0xd6b9ff, 0xeedbff};
    private record Plate(Vec3 center, double radius, double usable, int divisions, Vec3[][] paths) {}
    private static final Plate[] PLATES = {plate(0), plate(1), plate(2)};

    private static Plate plate(int tier) {
        var center = new Vec3(.5, 2.48 + 1.80 * tier, 4.5 + 3 * tier);
        double radius = 2.5 + 1.90 * tier;
        double usable = radius - .52 - .06 * tier;
        int divisions = 48 + 24 * tier;
        var lines = QuartzPattern.REFERENCE.lines;
        Vec3[][] paths = new Vec3[lines.size()][divisions + 1];
        for (int i = 0; i < lines.size(); i++) {
            double r = usable * lines.get(i).radius() / QuartzPattern.RADIUS_MM;
            for (int j = 0; j <= divisions; j++) paths[i][j] = polar(center, r, Math.TAU * j / divisions);
        }
        return new Plate(center, radius, usable, divisions, paths);
    }

    private DiffractionRenderer() {}

    // The first pickup is at the console (-Z). The beam bends towards -X, then +Z, then +X.
    private static Vec3 polar(Vec3 center, double radius, double angle) {
        return center.add(-Math.sin(angle) * radius, 0, -Math.cos(angle) * radius);
    }

    static void submit(FacilityRenderer.Frame f, PoseStack pose, SubmitNodeCollector collector) {
        Plate plate = PLATES[f.tier];
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SHEET),
                (matrix, out) -> instrument(matrix, out, f, plate.center, plate.radius));
        if (f.detector) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MatrioshkaSky.ATLAS),
                (matrix, out) -> image(matrix, StellarConstruction.solid(out), f, plate));
    }

    private static void instrument(PoseStack.Pose pose, VertexConsumer out, FacilityRenderer.Frame f,
                                   Vec3 center, double radius) {
        var model = QksModelCache.get("diffraction_detector");
        var track = model.bone("girder");
        var stack = new PoseStack();
        stack.last().pose().set(pose.pose());
        stack.last().normal().set(pose.normal());
        int count = 12 + f.tier * 8;
        double arc = Math.TAU / count;
        float chord = (float) (2 * radius * Math.tan(arc * .5));
        float depth = .89f + .13f * f.tier;
        float width = (float) (2 * (radius - depth * .39) * Math.tan(arc * .5));
        int light = f.detector ? 0xf000f0 : f.lightCoords;
        double base = center.y - .41;
        for (int i = 0; i < count; i++) {
            double angle = (i + .5) * arc;
            var seat = polar(center, radius, angle);
            stack.pushPose();
            stack.translate(seat.x, base, seat.z);
            stack.mulPose(Axis.YP.rotation((float) (angle + Math.PI)));
            // A continuous polygonal rail carries the slightly narrower removable cartridges.
            stack.pushPose();
            stack.scale(chord + .018f, 2.6f, 1);
            stack.translate(-.5, 0, -.5);
            QksCompiledModel.submitBone(track, stack.last(), out, light);
            stack.popPose();
            boolean latched = f.detector && f.step / 1000 > i * 4 / count;
            double proximity = Math.abs(i + .5 - f.fraction * count);
            double lift = f.active ? OrbitalBuilder.ease(1 - proximity / 1.6) : 0;
            stack.translate(0, .1075, 0);
            stack.scale(width, .88f, depth);
            stack.translate(-.5, 0, -.5);
            QksCompiledModel.submitBone(model.bone("sensor"), stack.last(), out, light,
                    f.detector && !latched ? 0xffc1c4de : 0xffffffff);
            stack.translate(0, .14 * lift, 0);
            QksCompiledModel.submitBone(model.bone("clasp"), stack.last(), out, light,
                    latched ? 0xffffe3ac : 0xffffffff);
            stack.popPose();
        }
        // The four paired columns land on the Invar cross, clear of the optional cooling fins.
        int sections = 1 + f.tier;
        double height = (base - 1) / sections;
        for (int side = 0; side < 4; side++) {
            stack.pushPose();
            stack.translate(center.x, 1, center.z);
            stack.mulPose(Axis.YP.rotationDegrees(side * 90));
            stack.translate(0, 0, -radius);
            for (int s = 0; s < sections; s++) {
                for (int sign = -1; sign <= 1; sign += 2) {
                    stack.pushPose();
                    stack.translate(.19 * sign, (s + .5) * height, 0);
                    stack.mulPose(Axis.ZP.rotationDegrees(90));
                    stack.scale((float)height, 2.5f, 1);
                    stack.translate(-.5, -1.0 / 32, -.5);
                    QksCompiledModel.submitBone(track, stack.last(), out, light);
                    stack.popPose();
                }
            }
            stack.popPose();
        }
    }

    private static void image(PoseStack.Pose pose, VertexConsumer out, FacilityRenderer.Frame f,
                              Plate plate) {
        var center = plate.center;
        double radius = plate.radius;
        var mesh = new BeamMesh(pose, out);
        var source = new Vec3(center.x, 2 + f.tier, center.z);
        double height = center.y - source.y;
        double angle = f.fraction * Math.TAU;
        double scale = .32 + .25 * f.tier;
        var sample = source.add(0, height * .53, 0);
        crystal(pose, out, sample, scale, f.motion * Math.TAU / 180);
        if (f.active) {
            mesh.beam(source, sample, .086, GOLD, 246);
            mesh.sparkle(sample.add(0, scale * .78, 0), scale * .58, 0xfff3d0);
        }
        double usable = plate.usable;
        int divisions = plate.divisions;
        // The transparent annulus separates the coloured lines from a bright factory floor.
        var glass = center.add(0, -.06, 0);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.TAU / 48, b = (i + 1) * Math.TAU / 48;
            pane(pose, out, polar(glass, usable, a), polar(glass, usable, b),
                    polar(glass, usable * .16, b), polar(glass, usable * .16, a));
            boolean cardinal = i % 12 == 0;
            mesh.beam(polar(center, usable * (cardinal ? .90 : .96), a), polar(center, usable, a),
                    cardinal ? .027 : .015, cardinal ? 0xffcc80 : 0x93b6e5, cardinal ? 230 : 160);
        }
        int done = f.step / 1000 * (divisions / 4);
        double sweep = f.fraction * divisions;
        for (int n = 0; n < plate.paths.length; n++) {
            var line = QuartzPattern.REFERENCE.lines.get(n);
            double r = usable * line.radius() / QuartzPattern.RADIUS_MM;
            double stroke = .023 + .015 * f.tier;
            var path = plate.paths[n];
            for (int i = 1; i <= divisions; i++) {
                var previous = path[i - 1];
                var next = path[i];
                if (i <= done) {
                    mesh.beam(previous, next, stroke, line.rgb(), 226);
                } else if (i <= sweep) {
                    mesh.beam(previous, next, stroke, GOLD, 190);
                } else if (i % 2 == 0) {
                    mesh.beam(previous, next, stroke * .53, line.rgb(), 120);
                }
            }
            if (f.active) {
                var front = polar(center, r, angle);
                mesh.beam(sample, front, stroke * .74, line.rgb(), 204);
                mesh.sparkle(front, 4.2 * stroke, 0xffffdb);
            }
        }
        // Latch the indicator strip only after the server confirms the whole quadrant.
        int sensors = 12 + f.tier * 8;
        double arc = Math.TAU / sensors;
        var led = center.add(0, .33, 0);
        for (int i = 0; i < sensors; i++) {
            boolean marked = i * 4 / sensors < f.step / 1000;
            if (!marked && (!f.active || Math.abs(f.fraction * sensors - i - .5) > .86)) continue;
            double r = radius - .16;
            mesh.beam(polar(led, r, (i + .19) * arc), polar(led, r, (i + .81) * arc),
                    .043, marked ? ICE : GOLD, 238);
        }
        if (f.active) {
            var head = polar(center, usable, angle);
            mesh.beam(center, head, .018, GOLD, 194);
            mesh.sparkle(head, .20 + .04 * Math.sin(f.motion * .24), GOLD);
        }
    }

    private static void pane(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        paneVertex(pose, out, a, 0x8c0c203a);
        paneVertex(pose, out, b, 0x8c0c203a);
        paneVertex(pose, out, c, 0x550e122c);
        paneVertex(pose, out, d, 0x550e122c);
    }

    private static void paneVertex(PoseStack.Pose pose, VertexConsumer out, Vec3 point, int ink) {
        out.addVertex(pose, (float)point.x, (float)point.y, (float)point.z).setColor(ink)
                .setUv(.5f, .5f).setOverlay(655360).setLight(0xf000f0).setNormal(pose, 0, 1, 0);
    }

    private static void crystal(PoseStack.Pose pose, VertexConsumer out, Vec3 sample, double size, double spin) {
        var tip = sample.add(0, size * .78, 0);
        var root = sample.add(0, -size * .72, 0);
        var bottom = sample.add(0, -size * .35, 0);
        var top = sample.add(0, size * .31, 0);
        for (int i = 0; i < 6; i++) {
            double a = spin + i * Math.TAU / 6, b = spin + (i + 1) * Math.TAU / 6;
            var p = polar(bottom, size * .43, a);
            var q = polar(bottom, size * .43, b);
            var r = polar(top, size * .43, b);
            var s = polar(top, size * .43, a);
            StellarConstruction.quad(pose, out, p, q, r, s, FACETS[i]);
            StellarConstruction.quad(pose, out, s, r, tip, tip, FACETS[(i + 2) % 6]);
            StellarConstruction.quad(pose, out, q, p, root, root, FACETS[(i + 4) % 6]);
        }
    }
}
