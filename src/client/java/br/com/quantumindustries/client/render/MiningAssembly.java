package br.com.quantumindustries.client.render;

import br.com.quantumindustries.client.kinetic.QksCompiledModel.CompiledBone;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.production.MiningCycle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.resources.Identifier;

/** Geometry shared by the live renderer and the isolated cutaway in the Codex. Local front is north. */
public final class MiningAssembly {
    private MiningAssembly() {}

    @FunctionalInterface
    public interface Painter {
        void draw(Identifier atlas, CompiledBone bone, int light);
    }

    private static final Identifier DRUM = atlas("mining_winch");
    private static final Identifier BRIDGE = atlas("mine_bridge");
    private static final Identifier SKIP = atlas("mine_skip");
    static final double ROPE_TOP = 3 + 1.0 / 16;

    private static Identifier atlas(String id) {
        return Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/" + id + ".png");
    }

    public static void drive(PoseStack pose, Painter paint, int light, float angle, boolean raised, double payout) {
        var parts = QksModelCache.get("mining_winch");
        rotor(pose, paint, DRUM, parts.bone("drum"), light, Axis.XP, angle);
        pose.pushPose();
        if (raised) pose.translate(0, 1.5 / 16, 0);
        paint.draw(DRUM, parts.bone("semaphore"), light);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, -4 * payout / 16, 0);
        paint.draw(DRUM, parts.bone("depth_mark"), light);
        pose.popPose();
    }

    public static void hoist(PoseStack pose, Painter paint, int radius, MiningCycle.Pose head, boolean equipped,
            int deckLight, int headLight, int[] ropeLights) {
        pose.pushPose();
        pose.translate(0, 0, head.z());
        bridge(pose, paint, radius, head, deckLight);
        pose.translate(head.x(), head.y(), 0);
        skip(pose, paint, head, equipped, headLight, ropeLights);
        pose.popPose();
    }

    public static void locatePayload(PoseStack pose, MiningCycle.Pose head, double height) {
        var load = head.payload(height);
        pose.translate(head.x() + .5, head.y() + load.y() / 16, head.z() + load.z() / 16);
        pose.mulPose(Axis.XP.rotationDegrees((float) load.angle()));
    }

    private static void bridge(PoseStack pose, Painter paint, int radius, MiningCycle.Pose head, int deckLight) {
        var mesh = QksModelCache.get("mine_bridge");
        pose.pushPose();
        pose.translate(0, 3, 0);
        for (int x = -radius; x <= radius; x++) {
            boolean shoe = Math.abs(x) == radius;
            pose.pushPose();
            // The shoe is authored one block to the right of the repeated span.
            pose.translate(shoe ? x - 1 : x, 0, 0);
            paint.draw(BRIDGE, mesh.bone(shoe ? "bogie" : "girder"), deckLight);
            pose.popPose();
        }
        pose.translate(head.x(), 0, 0);
        paint.draw(BRIDGE, mesh.bone("traveller"), deckLight);
        double payout = MiningCycle.HOME - head.y();
        rotor(pose, paint, BRIDGE, mesh.bone("sheave"), deckLight, Axis.XP,
                (float) Math.toDegrees(payout / (2.0 / 16)));
        pose.popPose();
    }

    private static void skip(PoseStack pose, Painter paint, MiningCycle.Pose head, boolean equipped,
            int headLight, int[] ropeLights) {
        var mesh = QksModelCache.get("mine_skip");
        int i = 0;
        for (double y = 1; y < ROPE_TOP - head.y(); y++) {
            pose.pushPose();
            pose.translate(-1, y, 0);
            float length = (float) Math.min(1, ROPE_TOP - head.y() - y);
            if (length < 1) pose.scale(1, length, 1);
            paint.draw(SKIP, mesh.bone("lines"), ropeLights == null ? headLight : ropeLights[i++]);
            pose.popPose();
        }
        paint.draw(SKIP, mesh.bone("suspension"), headLight);
        if (equipped) rotor(pose, paint, SKIP, mesh.bone("cutter"), headLight, Axis.YP, (float) head.spin());
        rotor(pose, paint, SKIP, mesh.bone("bucket"), headLight, Axis.XP, (float) head.bucketAngle());
    }

    private static void rotor(PoseStack pose, Painter paint, Identifier atlas, CompiledBone bone,
            int light, Axis axis, float angle) {
        pose.pushPose();
        pose.translate(bone.pivotX(), bone.pivotY(), bone.pivotZ());
        pose.mulPose(axis.rotationDegrees(angle));
        pose.translate(-bone.pivotX(), -bone.pivotY(), -bone.pivotZ());
        paint.draw(atlas, bone, light);
        pose.popPose();
    }
}
