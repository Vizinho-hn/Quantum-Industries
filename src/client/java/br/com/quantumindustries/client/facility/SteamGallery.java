package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.facility.FissionPlant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Service fittings for the three fission vessels. The pipes occupy the setbacks between the window
 * walls and the cooling banks. The dial reads the same game efficiency as the console. */
final class SteamGallery {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
            "textures/block/steam_gallery.png");
    private static final int FULL_LIGHT = 0xf000f0;
    private static final int WHITE = 0xffffffff;

    // Centres and sizes in the unscaled 16-unit Blockbench kit. The hand pivots at the base.
    private enum Part {
        PIPE("pipe", 3.5, 8, 3.5, 7, 16, 7),
        COLLAR("collar", 12, 2, 4, 8, 4, 8),
        CROWN("crown", 12, 6, 3.5, 8, 4, 7),
        HEADER("header", 8, 3, 11, 16, 6, 4),
        SILL("sill", 8, 8, 11, 16, 4, 4),
        DIAL("dial", 12, 12, 2.5, 8, 8, 3),
        HAND("needle", 8.25, 10, 10.25, .5, 2.5, .5),
        LAMP("signal", 3, 10.75, 9.5, 6, 1.5, 1),
        HATCH("hatch", 12.5, 11, 12.5, 7, 2, 7),
        LOCK("lock", 2.5, 14, 10.5, 3, 4, 3);

        final String bone;
        final double x, y, z;
        final float sx, sy, sz;
        Part(String bone, double x, double y, double z, double w, double h, double d) {
            this.bone = bone;
            this.x = -x / 16;
            this.y = -y / 16;
            this.z = -z / 16;
            sx = (float)(16 / w);
            sy = (float)(16 / h);
            sz = (float)(16 / d);
        }
    }

    record Reading(int radius, int height, int efficiency, boolean running, boolean trip) {
        static Reading of(FissionPlant plant) {
            return new Reading(plant.plan().width() / 2, plant.plan().height(), plant.efficiency(),
                    plant.running(), plant.needsReset());
        }

        void submit(PoseStack pose, SubmitNodeCollector collector, int light, float time, float motion) {
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ATLAS),
                    (matrix, out) -> new SteamGallery(matrix, out, light).draw(this, time, motion));
        }
    }

    private final QksCompiledModel model = QksModelCache.get("steam_gallery");
    private final PoseStack stack = new PoseStack();
    private final VertexConsumer out;
    private final int light;

    private SteamGallery(PoseStack.Pose pose, VertexConsumer out, int light) {
        this.out = out;
        this.light = light;
        stack.last().pose().set(pose.pose());
        stack.last().normal().set(pose.normal());
    }

    private void place(Part part, double x, double y, double z, double w, double h, double d) {
        place(part, x, y, z, w, h, d, light, WHITE);
    }

    private void place(Part part, double x, double y, double z, double w, double h, double d, int brightness, int color) {
        stack.pushPose();
        stack.translate(x, y, z);
        stack.scale((float)w * part.sx, (float)h * part.sy, (float)d * part.sz);
        stack.translate(part.x, part.y, part.z);
        QksCompiledModel.submitBone(model.bone(part.bone), stack.last(), out, brightness, color);
        stack.popPose();
    }

    private void draw(Reading state, float time, float motion) {
        int r = state.radius, h = state.height;
        double lid = r * .58;
        stack.translate(.5, 0, r + .5);
        for (int side = 0; side < 4; side++) {
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(90 * side));
            for (int x = 2 - r; x <= r - 2; x++) {
                place(Part.HEADER, x, h - 1.04, r + .60, .99, .81, .34);
                place(Part.SILL, x, 1.65, r + .59, .99, .32, .27);
            }
            if (side % 2 == 0) {
                instrument(state, time);
                riser(1 - r, h, r, lid, state.running, motion);
                riser(r - 1, h, r, lid, state.running, motion);
            }
            stack.popPose();
        }
        bearing(state);
        roof(r, h, lid);
    }

    private void instrument(Reading state, float time) {
        double y = state.height - 1.1, z = state.radius + .81;
        int signal = state.trip ? Math.sin(time * Math.TAU / 24) > 0 ? 0xffff3d23 : 0xffa72d1a
                : state.running ? 0xff6cffe6 : 0xff495560;
        int brightness = state.running || state.trip ? FULL_LIGHT : light;
        place(Part.DIAL, 0, y, z, 1.52, 1.52, .33, FULL_LIGHT, WHITE);
        for (int side = -1; side <= 1; side += 2)
            place(Part.LAMP, side * 1.11, y, z, .56, .23, .15, brightness, signal);
        stack.pushPose();
        stack.translate(0, y - .19, z + .20);
        double level = state.running ? Math.clamp(state.efficiency, 0, 100) / 100.0 : 0;
        stack.mulPose(Axis.ZP.rotationDegrees((float)(63 - 126 * level)));
        place(Part.HAND, 0, 0, 0, .091, .50, .062, FULL_LIGHT, 0xffac321b);
        stack.popPose();
    }

    /** The original turbine turns in front of its block, just behind the centre pane. */
    private void bearing(Reading state) {
        stack.pushPose();
        stack.translate(0, state.height * .5, .39 - state.radius);
        for (int i = 0; i < 12; i++) {
            stack.pushPose();
            stack.mulPose(Axis.ZP.rotationDegrees(i * 30));
            place(Part.CROWN, 0, .398, 0, .23, .088, .17, FULL_LIGHT, WHITE);
            if (i % 3 == 0) place(Part.LOCK, 0, .402, -.089, .047, .044, .04, FULL_LIGHT, WHITE);
            stack.popPose();
        }
        stack.popPose();
    }

    private void riser(int x, int height, int radius, double lid, boolean running, float motion) {
        double z = radius - .03;
        // Foot castings join the two walls in the recessed corner.
        place(Part.COLLAR, x, .17, z, .97, .34, 1.04);
        place(Part.COLLAR, x, .47, z, .76, .27, .87);
        double line = height - .5;
        place(Part.PIPE, x, .74 + line / 2, z, .69, line, .69);
        place(Part.COLLAR, x, .78, z, .84, .44, .84);
        place(Part.COLLAR, x, (height + 1) * .5, z, .78, .32, .78);
        place(Part.COLLAR, x, height - 1.07, z, .84, .38, .84);
        // The hot and cold indications follow the turbine clock. Neither moves during a trip.
        double travel = (height - 2.5) * .5;
        for (int j = 0; j < 2; j++) {
            double y = 1.06 + j * (travel + .19);
            double length = travel - .18;
            place(Part.LAMP, x, y + length / 2, z + .358, .135, length, .037, light, 0xff243240);
            if (running) {
                double t = (motion % 30) / 30.0;
                double offset = .085 + (x > 0 ? 1 - t : t) * (length - .17);
                place(Part.LAMP, x, y + offset, z + .388, .092, .17, .027, FULL_LIGHT,
                        x > 0 ? 0xff84e9ff : 0xffffb047);
            }
        }
        place(Part.COLLAR, x, height + .23, z, .81, .62, .81);
        double length = Math.hypot(x, z) - lid;
        stack.pushPose();
        stack.mulPose(Axis.YP.rotation((float)Math.atan2(x, z)));
        stack.translate(0, height + .23, lid + length / 2);
        stack.mulPose(Axis.XP.rotationDegrees(90));
        place(Part.PIPE, 0, 0, 0, .46, length, .46);
        place(Part.COLLAR, 0, 0, 0, .54, .27, .54);
        stack.popPose();
    }

    private void roof(int radius, int height, double lid) {
        double span = lid * 1.63;
        place(Part.HATCH, 0, height + .12, 0, span, .29, span);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(45));
        place(Part.HATCH, 0, height + .16, 0, span, .31, span);
        stack.popPose();
        int count = 4 * radius;
        double length = 2 * (lid + .21) * Math.tan(Math.PI / count);
        for (int i = 0; i < count; i++) {
            stack.pushPose();
            stack.mulPose(Axis.YP.rotation((float)(Math.TAU * i / count)));
            place(Part.CROWN, 0, height + .2, lid, length, .44, .61);
            if (i % 2 == 0) place(Part.LOCK, 0, height + .5, lid, .22, .19, .22);
            stack.popPose();
        }
        for (int i = 0; i < 4; i++) {
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(90 * i));
            place(Part.CROWN, 0, height + .34, lid * .61, .35, .145, lid * .56);
            place(Part.LOCK, 0, height + .445, lid * .65, .2, .17, .22);
            stack.popPose();
        }
        place(Part.HATCH, 0, height + .41, 0, lid * .72, .22, lid * .72);
        place(Part.COLLAR, 0, height + .55, 0, lid * .44, .13, lid * .44);
        place(Part.LOCK, 0, height + .66, 0, lid * .25, .19, lid * .25);
    }
}
