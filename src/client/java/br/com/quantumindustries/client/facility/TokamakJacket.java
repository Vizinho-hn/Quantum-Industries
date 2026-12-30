package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.FusionPlant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** The copper follows the actual pairs of toroidal field supports. The strips on the horizontal
 * hoops indicate field strength. Their color distinguishes generation from standby.
 * The cache retains only geometry shared by the four rotations of each tier. */
final class TokamakJacket {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
            "textures/block/tokamak_jacket.png");
    private static final TokamakJacket[] SIZES = new TokamakJacket[PlasmaTorus.SIZES.length];
    private record Run(float r, float y, float pitch, float length, float width) {}
    private record Hoop(float r, float y, float width, float depth, int sectors, boolean indicator) {}
    private final int radius;
    private final float outside, midline, width;
    private final float[] azimuth;
    private final Run[] runs;
    private final Hoop[] hoops;

    static TokamakJacket of(FusionPlant reactor) {
        int tier = reactor.tier();
        if (SIZES[tier] == null) SIZES[tier] = new TokamakJacket(reactor);
        return SIZES[tier];
    }

    private TokamakJacket(FusionPlant plant) {
        int tier = plant.tier();
        var plan = plant.plan();
        radius = plan.width() / 2;
        var center = plant.getBlockPos().relative(plant.front().getOpposite(), radius);
        var angles = new ArrayList<Float>();
        double inner = radius, outer = 0;
        for (var cell : plan.cells()) {
            if (cell.block() != ModBlocks.BEAM_MONITOR.get()) continue;
            var p = cell.pos().subtract(center);
            double d = Math.hypot(p.getX(), p.getZ());
            if (d < radius - 2) inner = Math.min(inner, d);
            else {
                outer = Math.max(outer, d);
                angles.add((float) Math.atan2(p.getX(), p.getZ()));
            }
        }
        azimuth = new float[angles.size()];
        for (int i = 0; i < azimuth.length; i++) azimuth[i] = angles.get(i);
        double middle = plan.height() * .5, height = plan.height() + .39;
        midline = (float)middle;
        outside = (float)(outer + .84);
        double inside = inner - .64;
        double knee = .66 + tier * .075;
        width = 1.08f + tier * .122f;
        var pieces = new ArrayList<Run>();
        // Split the winding at the diagnostic port. Its original window stays visible.
        span(pieces, outside - knee, .39, outside, .39 + knee, width);
        span(pieces, outside, .39 + knee, outside, middle - .44, width);
        span(pieces, outside, middle + .44, outside, height - knee, width);
        span(pieces, outside, height - knee, outside - knee, height, width);
        span(pieces, outside - knee, height, inside + knee, height, width);
        if (tier != 0) {
            span(pieces, inside + knee, height, inside, height - knee, width * .83);
            span(pieces, inside, height - knee, inside, .78, width * .83);
        }
        runs = pieces.toArray(Run[]::new);
        int n = 24 + tier * 8;
        hoops = new Hoop[] {
                hoop(outer + .08, tier == 0 ? 1.39 : 2.23, n, .5, false),
                hoop(outer - .05, height - 1.49, n, .47, true),
                hoop(radius - 3, plan.height() + .16, n - 8, .50, false),
                hoop(.78 + .66 * tier, plan.height() + .21, 8 + tier * 4, .39, true)
        };
    }

    private static Hoop hoop(double r, double y, int n, double depth, boolean indicator) {
        return new Hoop((float) r, (float) y, (float)(2 * (r + depth * .37) * Math.tan(Math.PI / n)),
                (float) depth, n, indicator);
    }

    private static void span(ArrayList<Run> pieces, double r0, double y0, double r1, double y1, double width) {
        double dr = r1 - r0, dy = y1 - y0;
        double length = Math.hypot(dr, dy);
        if (length < .1) return;
        pieces.add(new Run((float)((r0 + r1) * .5), (float)((y0 + y1) * .5),
                (float)Math.atan2(dr, dy), (float)(length + .08), (float)width));
    }

    void submit(PoseStack pose, SubmitNodeCollector collector, int light, FusionRenderer.State state) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ATLAS),
                (matrix, out) -> draw(matrix, out, light, state));
    }

    private void draw(PoseStack.Pose pose, VertexConsumer out, int light, FusionRenderer.State state) {
        var model = QksModelCache.get("tokamak_jacket");
        var winding = model.bone("winding");
        var shoe = model.bone("shoe");
        var strip = model.bone("indicator");
        var window = model.bone("window");
        var stack = new PoseStack();
        stack.last().pose().set(pose.pose());
        stack.last().normal().set(pose.normal());
        stack.translate(.5, 0, radius + .5);
        for (float angle : azimuth) {
            stack.pushPose();
            stack.mulPose(Axis.YP.rotation(angle));
            stack.pushPose();
            stack.translate(0, midline, outside);
            stack.scale(width + .10f, 1.10f, 2.02f);
            stack.translate(-.5, -.5, -14.0 / 16);
            QksCompiledModel.submitBone(window, stack.last(), out, light);
            stack.popPose();
            for (var run : runs) {
                stack.pushPose();
                stack.translate(0, run.y, run.r);
                stack.mulPose(Axis.XP.rotation(run.pitch));
                stack.scale(run.width, run.length, 1.18f);
                stack.translate(-.5, -.5, -2.75 / 16);
                QksCompiledModel.submitBone(winding, stack.last(), out, light);
                stack.popPose();
                if (run.length > 1.45) {
                    stack.pushPose();
                    stack.translate(0, run.y, run.r);
                    stack.mulPose(Axis.XP.rotation(run.pitch));
                    stack.scale(run.width + .10f, 1.21f, 1.93f);
                    stack.translate(-.5, -.5, -.5);
                    QksCompiledModel.submitBone(shoe, stack.last(), out, light);
                    stack.popPose();
                }
            }
            stack.popPose();
        }
        for (var hoop : hoops) {
            var part = model.bone(hoop.indicator ? "band" : "flange");
            int count = Math.round(state.field() * hoop.sectors);
            for (int i = 0; i < hoop.sectors; i++) {
                stack.pushPose();
                stack.mulPose(Axis.YP.rotation((float) ((i + .5) * Math.TAU / hoop.sectors)));
                stack.translate(0, hoop.y, hoop.r);
                stack.scale(hoop.width, 1.35f, hoop.depth * 16 / 6);
                stack.translate(-.5, -(hoop.indicator ? 13.25 : 2.75) / 16, -9.0 / 16);
                QksCompiledModel.submitBone(part, stack.last(), out, light);
                if (hoop.indicator) {
                    boolean lit = i < count;
                    int color = state.field() < 1 ? 0xffffb15a : state.output() > 0 ? 0xff7bffec : 0xff86bffb;
                    QksCompiledModel.submitBone(strip, stack.last(), out, lit ? 0xf000f0 : light, lit ? color : 0xff34475a);
                }
                stack.popPose();
            }
        }
    }
}
