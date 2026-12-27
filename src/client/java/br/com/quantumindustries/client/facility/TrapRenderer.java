package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.facility.PositronTrap;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Schematic vacuum display. Annihilation lights travel towards the two opposing readout heads. */
final class TrapRenderer {
    private TrapRenderer() {}
    private static final Identifier COIL = Identifier.fromNamespaceAndPath("quantumindustries",
            "textures/block/penning_coil.png");
    private static final Identifier HEAD = Identifier.fromNamespaceAndPath("quantumindustries",
            "textures/block/coincidence_head.png");

    private static final Identifier FRAME = Identifier.fromNamespaceAndPath("quantumindustries",
            "textures/block/penning_frame.png");

    static void submit(FacilityRenderer.Frame f, PoseStack pose, SubmitNodeCollector collector) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(COIL),
                (matrix, out) -> windings(matrix, out, f));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(HEAD),
                (matrix, out) -> pickups(matrix, out, f));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(FRAME),
                (matrix, out) -> frame(matrix, out, f));
    }

    private static PoseStack local(PoseStack.Pose pose, int radius) {
        var stack = new PoseStack();
        stack.last().pose().set(pose.pose());
        stack.last().normal().set(pose.normal());
        stack.translate(.5, 0, radius + .5);
        return stack;
    }

    private static int reserveTint(int reserve) {
        return reserve < 55 ? 0xff864b : reserve < 96 ? 0xffce75 : 0x66ffdc;
    }

    private static void windings(PoseStack.Pose pose, VertexConsumer out, FacilityRenderer.Frame f) {
        int r = 2 + f.tier;
        var display = PenningDisplay.of(f.tier);
        var stack = local(pose, r);
        var model = QksModelCache.get("penning_coil");
        var yoke = model.bone("yoke");
        var trace = model.bone("pilot");
        var stay = model.bone("stay");
        int color = reserveTint(f.reserve);
        for (int end = 0; end < 2; end++) {
            int layer = end == 0 ? 1 : 2 * r - 1;
            int lit = f.confined > 0 ? display.illuminated(layer, f.reserve, PositronTrap.AUTONOMY) : 0;
            for (int i = 0; i < display.sectors(); i++) {
                if (display.open(layer, i)) continue;
                stack.pushPose();
                stack.translate(0, layer, 0);
                stack.mulPose(Axis.YP.rotation((float) (i * Math.TAU / display.sectors())));
                if (i % (display.sectors() / 4) == 0) {
                    stack.pushPose();
                    stack.translate(0, 0, 1.475);
                    stack.scale(1, 1, (float) ((display.inside() - 1.475) * 16 / 5));
                    stack.translate(-.5, 0, 0);
                    QksCompiledModel.submitBone(stay, stack.last(), out, f.lightCoords);
                    stack.popPose();
                }
                stack.translate(0, 0, display.radius());
                stack.scale(display.chord(layer, i), 1, display.depth());
                stack.translate(-.5, 0, -.5);
                QksCompiledModel.submitBone(yoke, stack.last(), out, f.lightCoords);
                boolean on = lit-- > 0;
                QksCompiledModel.submitBone(trace, stack.last(), out, on ? 0xf000f0 : f.lightCoords,
                        on ? 0xff000000 | color : 0xff24384a);
                stack.popPose();
            }
        }
    }

    private static void frame(PoseStack.Pose pose, VertexConsumer out, FacilityRenderer.Frame f) {
        int r = 2 + f.tier;
        var stack = local(pose, r);
        var model = QksModelCache.get("penning_frame");
        var skirt = model.bone("skirt");
        var cleat = model.bone("cleat");
        var gauge = model.bone("gauge");
        int marks = f.confined == 0 ? 0 : Math.ceilDiv(5 * f.reserve, PositronTrap.AUTONOMY);
        for (int side = 0; side < 4; side++) {
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(90 * side));
            stack.translate(0, 0, r + .48);
            for (int x = -r; x <= r; x++) {
                boolean corner = Math.abs(x) == r;
                // Leave the console, both item ports and the lateral utility ports uncovered.
                boolean port = side == 2 && Math.abs(x) <= 1 || side % 2 == 1 && x == 0;
                for (int y = port ? 2 * r : 0; y <= 2 * r; y += 2 * r) {
                    stack.pushPose();
                    stack.translate(x - .5, y, corner ? -3 / 16f : 0);
                    QksCompiledModel.submitBone(corner ? cleat : skirt, stack.last(), out, f.lightCoords);
                    stack.popPose();
                }
            }
            stack.translate(-.5, 2 * r, -4 / 16f);
            QksCompiledModel.submitBone(model.bone("bezel"), stack.last(), out, f.lightCoords);
            for (int i = 0; i < 5; i++) {
                stack.pushPose();
                stack.translate((i - 2) * 2.5 / 16, 0, 0);
                boolean lit = i < marks;
                QksCompiledModel.submitBone(gauge, stack.last(), out, lit ? 0xf000f0 : f.lightCoords,
                        lit ? 0xff000000 | reserveTint(f.reserve) : 0xff3b586b);
                stack.popPose();
            }
            stack.popPose();
        }
    }

    private static void pickups(PoseStack.Pose pose, VertexConsumer out, FacilityRenderer.Frame f) {
        int r = 2 + f.tier;
        var stack = local(pose, r);
        var model = QksModelCache.get("coincidence_head");
        var spine = model.bone("spine");
        float height = (2f * r - 1) / r;
        // Two adjacent faces per post. All four port faces and the back of the beamline remain accessible.
        for (int side = 0; side < 4; side++) {
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(90 * side));
            for (int x = -r; x <= r; x += 2 * r) {
                for (int section = 0; section < r; section++) {
                    stack.pushPose();
                    stack.translate(x, 1 + section * height, r + .46);
                    stack.scale(1.15f, height, 1);
                    stack.translate(-.5, 0, 0);
                    QksCompiledModel.submitBone(spine, stack.last(), out, f.lightCoords);
                    stack.popPose();
                }
            }
            stack.popPose();
        }

        boolean received = PenningDisplay.coincidence(f.sinceFlash) && f.sinceFlash >= 4;
        float size = PenningDisplay.of(f.tier).pickup();
        for (int side = -1; side <= 1; side += 2) {
            stack.pushPose();
            stack.translate(side * 1.5, r + .5, 0);
            stack.mulPose(Axis.YP.rotationDegrees(90 * side));
            stack.scale(size, size, size);
            stack.translate(-.5, -.5, -3 / 16f);
            QksCompiledModel.submitBone(model.bone("pickup"), stack.last(), out, f.lightCoords);
            QksCompiledModel.submitBone(model.bone("crystal"), stack.last(), out, received ? 0xf000f0 : f.lightCoords);
            stack.popPose();
        }
    }

    static void draw(BeamMesh mesh, FacilityRenderer.Frame f) {
        int r = 2 + f.tier;
        var center = new Vec3(.5, r + .5, r + .5);
        float time = f.time;
        int color = reserveTint(f.reserve);
        if (f.confined > 0) {
            if (f.sinceInjection < 14) {
                var target = center.add(0, -1, r);
                mesh.beam(target, center.add(0, -1, 0), .086, color, 230);
                mesh.sparkle(target, .33, 0xffc65c);
            }
            for (int i = 0; i < f.confined; i++) {
                double offset = i * Math.TAU / f.confined;
                double turn = time * Math.TAU / 24 + offset;
                double wave = time * Math.TAU / 60 + offset;
                var pt = center.add(.30 * Math.cos(turn), (r - 1.43) * Math.sin(wave), .30 * Math.sin(turn));
                mesh.beam(pt.add(0, -.06, 0), pt.add(0, .06, 0), .065, 0xf0fffb, 250);
                mesh.sparkle(pt, .25, color);
                for (int k = 1; k <= 8; k++) {
                    turn -= .21;
                    wave -= .084;
                    var last = center.add(.30 * Math.cos(turn), (r - 1.43) * Math.sin(wave), .30 * Math.sin(turn));
                    mesh.beam(pt, last, .055 - k * .004, color, 255 - k * 17);
                    pt = last;
                }
            }
            for (int side : new int[]{-1, 1}) {
                var electrode = center.add(0, side * (r - 1.08), 0);
                FacilityRenderer.ring(mesh, electrode, .37, color, .04);
                mesh.beam(electrode, center, .014, color, 129);
            }
        }
        if (PenningDisplay.coincidence(f.sinceFlash)) {
            // A single coincident pulse per completed batch, stretched in time for readability.
            double travel = Math.min(1, f.sinceFlash / 4.);
            double fade = Math.min(1, (14 - f.sinceFlash) / 10.);
            mesh.sparkle(center, .40 * fade, 0xfffddb);
            double seat = PenningDisplay.of(f.tier).seat() + .04;
            for (int side = -1; side <= 1; side += 2) {
                var detector = center.add(side * seat * travel, 0, 0);
                if (travel > .001) mesh.beam(center, detector, .052, 0xffebaa, (int) (230 * fade));
                mesh.sparkle(detector, .29 * fade, 0xffd481);
            }
        }
    }
}
