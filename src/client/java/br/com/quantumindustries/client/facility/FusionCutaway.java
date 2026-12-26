package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.FusionPlant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;

/** A section through the vessel. Bake the actual winding, solenoid and probe positions once per size.
 * The support wall and top cover are removed and the vertical scale compressed to expose the plasma. */
final class FusionCutaway {
    private static final FusionCutaway[] FRAMES = new FusionCutaway[PlasmaTorus.SIZES.length];
    private static final float RISE = .55f;
    private final Face[] faces;
    final float radius, height;

    static FusionCutaway of(FusionPlant plant) {
        int tier = plant.tier();
        if (FRAMES[tier] == null) FRAMES[tier] = new FusionCutaway(plant);
        return FRAMES[tier];
    }

    private FusionCutaway(FusionPlant plant) {
        var plan = plant.plan();
        int middle = plan.height() / 2;
        var origin = plant.getBlockPos().relative(plant.front().getOpposite(), plan.width() / 2).above(middle);
        var geometry = new ArrayList<Face>();
        float reach = 0;
        for (var cell : plan.cells()) {
            var block = cell.block();
            var p = cell.pos().subtract(origin);
            int x = p.getX(), z = p.getZ(), y = p.getY();
            boolean pole = block == ModBlocks.TOKAMAK_SOLENOID.get();
            boolean coil = block == ModBlocks.TOROIDAL_COIL.get();
            boolean probe = block == ModBlocks.BEAM_MONITOR.get();
            boolean band = block == ModBlocks.CONTAINMENT_BAND.get() && y < middle;
            if (!pole && !coil && !probe && !band) continue;
            reach = Math.max(reach, (float) Math.hypot(x, z));
            var at = new Vec3(x, y * RISE, z);
            double width = pole ? .45 : Math.abs(y) == middle ? .42 : .29;
            if (coil || pole) {
                brick(geometry, at, width, .21, pole ? 0xe8853d : 0xffb662, 0xb85728, 0x87371e);
                brick(geometry, at.add(0, .23, 0), width * .80, .04, 0x475975, 0x3a4358, 0x242f46);
            } else {
                brick(geometry, at, width, .26, 0x64849c, 0x394e64, 0x253043);
                if (probe) brick(geometry, at, width + .02, .09, 0x9ff5fb, 0x61cedf, 0x3999ba);
            }
        }
        faces = geometry.toArray(Face[]::new);
        radius = reach + .83f;
        height = middle * RISE + .38f;
    }

    private static void brick(ArrayList<Face> faces, Vec3 at, double w, double h, int top, int front, int side) {
        var a = at.add(-w, -h, -w);
        var b = at.add( w, -h, -w);
        var c = at.add( w, -h,  w);
        var d = at.add(-w, -h,  w);
        var e = at.add(-w,  h, -w);
        var f = at.add( w,  h, -w);
        var g = at.add( w,  h,  w);
        var k = at.add(-w,  h,  w);
        faces.add(new Face(k, g, f, e, top));
        faces.add(new Face(a, b, c, d, side));
        faces.add(new Face(b, a, e, f, front));
        faces.add(new Face(d, c, g, k, front));
        faces.add(new Face(c, b, f, g, side));
        faces.add(new Face(a, d, k, e, side));
    }

    private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {}

    void draw(PoseStack.Pose pose, VertexConsumer out) {
        for (var face : faces) StellarConstruction.quad(pose, out, face.a, face.b, face.c, face.d, face.rgb);
    }
}
