package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.facility.Facility;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import static br.com.quantumindustries.client.facility.OrbitalBuilder.ease;

/** Local assembly uses the stellar hull, but carries the planned block itself. Coordinates are world-relative. */
final class ConstructionRenderer {
    private ConstructionRenderer() {}
    record Lift(OrbitalBuilder.Flight hull, OrbitalBuilder.Delivery delivery, ItemStackRenderState item,
                Vec3 cargo, float scale, float yaw, double weld) {}

    static void extract(Facility core, FacilityRenderer.Frame frame, ItemModelResolver items, float partial) {
        var crew = core.crew();
        double t = crew.fraction(partial);
        for (int i = 0; i < crew.size(); i++) {
            var part = crew.target(i);
            if (part == null) continue;
            var last = crew.origin(i);
            var target = Vec3.atCenterOf(part.pos().subtract(core.getBlockPos()));
            var start = last == null ? new Vec3(.5, .25, .5).add(Vec3.atLowerCornerOf(core.front().getUnitVec3i()).scale(1.3))
                    : Vec3.atCenterOf(last.pos().subtract(core.getBlockPos()));
            // Separate the four approach paths vertically and keep each craft on its own side of the joint.
            double yaw = -Math.toRadians(crew.approach(i).toYRot());
            double step = Math.clamp((t - .028 * i) / .62, 0, 1);
            double curve = Math.sin(step * Math.PI);
            double rise = 1.24 + .14 * (i % 2) + Math.sin(frame.time * .24 + i) * .045;
            double span = Math.min(1.7, start.distanceTo(target) * .14);
            var center = start.lerp(target, ease(step)).add(.6 * Math.sin(yaw),
                    rise + curve * (.42 + span + .16 * i), .6 * Math.cos(yaw));
            double pitch = -.14 * curve, bank = (i % 2 == 0 ? .15 : -.15) * curve;
            double release = ease((t - .60) / .36);
            double scale = (crew.capacity() == 2 ? .56 : .62) * (last == null ? ease(t / .19) : 1);
            var hull = new OrbitalBuilder.Flight(center, scale, yaw, pitch, bank, .23 + .61 * curve);
            var delivery = new OrbitalBuilder.Delivery(target, release, ease(t / .12) * (1 - release));
            var cargo = center.add(new Vec3(0, -.55, -.31).scale(scale).zRot((float) bank)
                    .xRot((float) pitch).yRot((float) yaw)).lerp(target, release);
            var item = new ItemStackRenderState();
            items.updateForTopItem(item, new ItemStack(part.block()), ItemDisplayContext.FIXED, core.getLevel(), null, i);
            float angle = part.face() == null ? 0 : 180 - part.face().toYRot();
            frame.lifts.add(new Lift(hull, delivery, item, cargo, (float) (.68 * scale * ease(t / .14) + (1 - .68 * scale) * release),
                    angle, ease((t - .66) / .18)));
        }
    }

    static void submit(FacilityRenderer.Frame frame, PoseStack pose, SubmitNodeCollector collector) {
        for (Lift lift : frame.lifts) {
            if (lift.scale < .005) continue;
            pose.pushPose();
            pose.translate(lift.cargo.x, lift.cargo.y, lift.cargo.z);
            pose.mulPose(Axis.YP.rotationDegrees(lift.yaw));
            pose.scale(lift.scale, lift.scale, lift.scale);
            lift.item.submit(pose, collector, 0xf000f0, 655360, 0);
            pose.popPose();
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MatrioshkaSky.ATLAS), (matrix, out) -> {
            var mesh = new BeamMesh(matrix, StellarConstruction.solid(out));
            for (Lift lift : frame.lifts) {
                var hull = lift.hull;
                OrbitalBuilder.draw(matrix, out, hull, lift.delivery, frame.time, false);
                if (lift.weld < .02) continue;
                for (int side = -1; side <= 1; side += 2) {
                    var tip = hull.center().add(new Vec3(.32 * side, -.25, -.62).scale(hull.scale()).yRot((float) hull.yaw()));
                    var joint = lift.delivery.target().add(new Vec3(.34 * side, .50, .35).yRot((float) hull.yaw()));
                    mesh.beam(tip, joint, .027, 0x49bfee, (int) (125 * lift.weld));
                    mesh.beam(tip, joint, .009, 0xd3ffff, (int) (255 * lift.weld));
                    mesh.sparkle(joint, (.078 + .03 * Math.sin(frame.time * 1.6 + side)) * lift.weld, 0xffca56);
                }
            }
        });
    }
}
