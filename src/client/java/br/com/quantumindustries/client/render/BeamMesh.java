package br.com.quantumindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** Narrow crossed ribbons in world space. The display uses no entities, world edits or per-particle packets. */
public class BeamMesh {
    protected static final int GOLD = 0xFFCB65, ICE = 0x83FFED, WHITE = 0xFFEECF;
    private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);
    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    public BeamMesh(PoseStack.Pose pose, VertexConsumer out) {
        this.pose = pose;
        this.out = out;
    }
    public final void sparkle(Vec3 center, double size, int color) {
        if (size < .002) return;
        Vec3 up = Y.scale(size), side = X.scale(size * .76), deep = Z.scale(size * .76);
        beam(center.subtract(up), center.add(up), size * .18, color, 230);
        beam(center.subtract(side), center.add(side), size * .17, color, 235);
        beam(center.subtract(deep), center.add(deep), size * .17, WHITE, 240);
    }
    public final void beam(Vec3 start, Vec3 end, double size, int rgb, int alpha) {
        Vec3 delta = end.subtract(start);
        if (delta.lengthSqr() < 1.0e-7) return;
        Vec3 normal = delta.normalize();
        Vec3 perpendicular = normal.cross(Math.abs(normal.y) < .95 ? Y : X).normalize().scale(size);
        int tint = (alpha << 24) | rgb;
        strip(start, end, perpendicular, tint);
        strip(start, end, normal.cross(perpendicular), tint);
    }
    /** A flat rectangle of a single colour, sampled from the solid middle of the ray texture. */
    public final void panel(Vec3 corner, Vec3 across, Vec3 up, int rgb, int alpha) {
        int tint = alpha << 24 | rgb;
        point(corner, tint);
        point(corner.add(across), tint);
        point(corner.add(across).add(up), tint);
        point(corner.add(up), tint);
    }
    /** The same rectangle facing the other way. The game darkens the back of a face. */
    public final void reverse(Vec3 corner, Vec3 across, Vec3 up, int rgb, int alpha) {
        panel(corner.add(across), across.scale(-1), up, rgb, alpha);
    }
    private void point(Vec3 p, int color) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(.5f, .5f)
                .setOverlay(655360).setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }
    private void strip(Vec3 a, Vec3 b, Vec3 w, int argb) {
        vertex(a, w, -1, 0, 0, argb);
        vertex(a, w,  1, 1, 0, argb);
        vertex(b, w,  1, 1, 1, argb);
        vertex(b, w, -1, 0, 1, argb);
    }
    private void vertex(Vec3 p, Vec3 w, int side, float u, float v, int color) {
        out.addVertex(pose, (float) (p.x + side * w.x), (float) (p.y + side * w.y), (float) (p.z + side * w.z))
                .setColor(color).setUv(u, v).setOverlay(655360).setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }
}
