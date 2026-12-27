package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.client.render.BeamMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Same articulated hull on both sides of the gateway. Its forward direction is local -Z. */
final class OrbitalBuilder {
    private OrbitalBuilder() {}

    static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t*t*(3-2*t);
    }

    record Flight(Vec3 center, double scale, double yaw, double pitch, double bank, double thrust) {}
    record Delivery(Vec3 target, double release, double grip) {}

    static void draw(PoseStack.Pose pose, VertexConsumer atlas, Flight flight, Delivery delivery, double time) {
        draw(pose, atlas, flight, delivery, time, true);
    }

    static void draw(PoseStack.Pose pose, VertexConsumer atlas, Flight flight, Delivery delivery, double time, boolean folded) {
        if (flight.scale < .005) return;
        var model = QksModelCache.get("orbital_builder");
        var paint = new VertexConsumerWrapper(atlas) {
            @Override public VertexConsumer setUv(float u, float v) {
                return super.setUv(.5f + u*.125f, .625f + v*.125f);
            }
        };
        PoseStack stack = new PoseStack();
        stack.last().pose().set(pose.pose());
        stack.last().normal().set(pose.normal());
        var rotation = new Quaternionf().rotationYXZ((float)flight.yaw, (float)flight.pitch, (float)flight.bank);
        var p = flight.center;
        float scale = (float)flight.scale;
        stack.pushPose();
        stack.translate(p.x,p.y,p.z);
        stack.mulPose(rotation);
        stack.scale(scale,scale,scale);
        stack.translate(-.5,-.5,-.5);
        double grip = delivery == null ? 0 : delivery.grip;
        for (String bone : model.rootBoneNames())
            part(model,bone,stack,paint,atlas,flight,grip,time);
        stack.popPose();

        // Move the folded module from the jaws to the actual mounting point, independently of the hull.
        double drop = delivery == null ? 0 : delivery.release;
        if (!folded || drop >= 1) return;
        Vector3f offset = rotation.transform(new Vector3f(0,-.355f,-.23f).mul(scale));
        Vec3 module = p.add(offset.x,offset.y,offset.z);
        if (delivery != null) module = module.lerp(delivery.target,drop);
        stack.translate(module.x,module.y,module.z);
        stack.mulPose(rotation);
        float size = scale*(float)(1-ease((drop-.76)/.24));
        if (size < .002) return;
        stack.scale(size,size,size);
        stack.translate(-.5,-.145,-.27);
        QksCompiledModel.submitBone(model.bone("payload"),stack.last(),paint,0xf000f0);
    }

    private static void part(QksCompiledModel model, String name, PoseStack stack, VertexConsumer paint,
                             VertexConsumer atlas, Flight flight, double grip, double time) {
        if (name.equals("payload")) return;
        var bone = model.bone(name);
        stack.pushPose();
        stack.translate(bone.pivotX(),bone.pivotY(),bone.pivotZ());
        int side = name.endsWith("_left") ? -1 : 1;
        boolean engine = name.startsWith("engine_");
        if (engine) {
            stack.mulPose(Axis.XP.rotation((float)(.18*(1-flight.thrust) + side*flight.bank*.42)));
        } else if (name.startsWith("arm_")) {
            stack.mulPose(Axis.XP.rotation((float)(-.32*grip)));
            stack.mulPose(Axis.YP.rotation((float)(-side*grip*.23)));
        } else if (name.startsWith("claw_")) {
            stack.mulPose(Axis.YP.rotation((float)(-side*grip*.4)));
        } else if (name.equals("optic")) {
            stack.mulPose(Axis.XP.rotation((float)(-.32*grip + .095*Math.sin(time*.18))));
        }
        stack.translate(-bone.pivotX(),-bone.pivotY(),-bone.pivotZ());
        QksCompiledModel.submitBone(bone,stack.last(),paint,0xf000f0);
        if (engine) {
            BeamMesh plume = new BeamMesh(stack.last(),StellarConstruction.solid(atlas));
            var nozzle = new Vec3(.5 + side*.6875,.5625,1.144);
            double length = .075 + flight.thrust*(.68+.09*Math.sin(time*.56+side));
            plume.beam(nozzle,nozzle.add(0,0,length),.048,0x4ec8ff,115);
            plume.beam(nozzle,nozzle.add(0,0,length*.62),.066,0x61faff,170);
            plume.beam(nozzle,nozzle.add(0,0,length*.31),.036,0xdcffff,246);
        }
        for (String child : model.childBoneNames(name))
            part(model,child,stack,paint,atlas,flight,grip,time);
        stack.popPose();
    }
}
