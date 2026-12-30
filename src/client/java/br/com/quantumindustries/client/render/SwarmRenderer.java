package br.com.quantumindustries.client.render;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.NaniteSwarm.Mode;
import br.com.quantumindustries.item.personal.QuantumArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class SwarmRenderer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier RAY = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "textures/block/origin_ray.png");
    private static final ContextKey<Swarm> KEY = new ContextKey<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "nanites"));
    private static final WeakHashMap<Avatar, Deployment> FLIGHTS = new WeakHashMap<>();
    private static final float RETURN_TICKS = 7;
    private record Deployment(Mode mode, int count, float start, float recall) {}
    private record Swarm(Deployment flight, float time, float shield) {}
    private record Port(Vec3 center, Vec3 normal) {}

    private SwarmRenderer(AvatarRenderer<?> parent) { super(parent); }

    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var type : event.getSkins()) {
            var player = event.getPlayerRenderer(type);
            var mannequin = event.getMannequinRenderer(type);
            if (player != null) player.addLayer(new SwarmRenderer(player));
            if (mannequin != null) mannequin.addLayer(new SwarmRenderer(mannequin));
        }
    }

    @SubscribeEvent public static void extract(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                state.setRenderData(KEY, null);
                if (avatar.isInvisible() || avatar.isSpectator() || !QuantumArmor.complete(avatar)) {
                    FLIGHTS.remove(avatar);
                    return;
                }
                NanoSuitModel.fit(state);
                if (avatar.isSwimming() || avatar.isFallFlying() || avatar.isSleeping()) {
                    FLIGHTS.remove(avatar);
                    return;
                }
                var info = NaniteSwarm.read(avatar.getItemBySlot(EquipmentSlot.CHEST));
                long now = avatar.level().getGameTime();
                float time = avatar.tickCount + state.partialTick;
                float elapsed = now - info.started() + state.partialTick;
                boolean pulse = elapsed >= 0 && elapsed < 18;
                var mode = info.units() > 0 || pulse ? info.display(now) : Mode.OFF;
                int count = 2 + Math.ceilDiv(info.units(), 64);
                var flight = FLIGHTS.get(avatar);
                // Finish the old flight at the wrist before starting another program, including standby.
                if (flight != null && time >= flight.recall + RETURN_TICKS) {
                    FLIGHTS.remove(avatar);
                    flight = null;
                }
                if (flight == null && mode != Mode.OFF) {
                    flight = new Deployment(mode, count, time, Float.POSITIVE_INFINITY);
                    FLIGHTS.put(avatar, flight);
                } else if (flight != null && !Float.isFinite(flight.recall)
                        && (mode != flight.mode || count != flight.count)) {
                    flight = new Deployment(flight.mode, flight.count, flight.start, time);
                    FLIGHTS.put(avatar, flight);
                }
                if (flight != null) state.setRenderData(KEY, new Swarm(flight, time,
                        pulse && mode == Mode.BARRIER ? elapsed : -1));
            }
        });
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        var swarm = state.getRenderData(KEY);
        if (swarm == null || state.isInvisible || state.isSpectator) return;
        var model = getParentModel();
        float offset = state.skin.model() == PlayerModelType.SLIM ? .5f : 1;
        var right = wrist(model.rightArm, -offset);
        var left = wrist(model.leftArm, offset);
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY), (matrix, out) -> {
            var mesh = new BeamMesh(matrix, out);
            emit(mesh, right, -1, swarm);
            emit(mesh, left, 1, swarm);
            if (swarm.shield >= 0) shield(mesh, swarm.shield);
        });
    }

    // The stitch is 10.625 pixels from the top of the arm, 8.625 below its pivot.
    // Snapshot both vectors now, before the renderer reuses its player model for another avatar.
    private static Port wrist(ModelPart arm, float offset) {
        var local = new PoseStack();
        arm.translateAndRotate(local);
        var transform = local.last().pose();
        var center = transform.transformPosition(new Vector3f(offset, 8.625f, -2.02f).div(16));
        var normal = transform.transformDirection(new Vector3f(0, 0, -1)).normalize();
        return new Port(new Vec3(center.x, center.y, center.z), new Vec3(normal.x, normal.y, normal.z));
    }

    private static double ease(double u) {
        double v = Math.clamp(u, 0, 1);
        return v*v*(3-2*v);
    }

    private static void emit(BeamMesh mesh, Port port, int side, Swarm swarm) {
        var flight = swarm.flight;
        int ink = switch (flight.mode) {
            case BARRIER -> 0x56e8ff;
            case VEIN -> 0xffbe60;
            case REPAIR -> 0x72ffad;
            default -> 0x50e3d9;
        };
        double age = Math.min(swarm.time, flight.recall) - flight.start;
        double returning = ease((swarm.time - flight.recall) / RETURN_TICKS);
        for (int i=0; i<flight.count; i++) {
            double tick = age - i*6 - (side>0 ? 3 : 0);
            if (tick < 0) continue;
            double phase = (tick % 42) / 42;
            double rise = ease(phase / .23) * ease((1-phase) / .26) * (1-returning);
            if (rise < .001) continue;
            double a = Math.TAU * phase;
            Vec3 target = switch (flight.mode) {
                case VEIN -> new Vec3(side*(.40+.13*Math.sin(a)), .49+.12*Math.cos(a), -.32-.79*Math.sin(a*.5));
                case BARRIER -> new Vec3(side*.73*Math.cos(a), 1.42-1.38*phase, -.62*Math.sin(a));
                case REPAIR -> new Vec3(side*.55*Math.cos(a*2), 1.42-1.36*phase, -.41*Math.sin(a*2));
                default -> new Vec3(side*(.59+.12*Math.sin(a)), .81-.69*phase, -.16-.14*Math.sin(a));
            };
            // Lift perpendicular to the animated sleeve, arc outward, then land on that same moving stitch.
            Vec3 pos = port.center.lerp(target, rise).add(port.normal.scale(.46*rise*(1-rise)));
            double size = .032 * Math.sqrt(rise);
            double near = 1-ease(port.center.distanceTo(pos)/.16);
            if (near > 0) {
                mesh.beam(port.center, pos, .006*near, ink, (int)(165*near));
                mesh.sparkle(port.center, .036*near, ink);
            }
            Vec3 wing = new Vec3(size*Math.cos(a*2), size*.48*Math.sin(a*2), size*Math.sin(a*2));
            mesh.beam(pos.subtract(wing), pos.add(wing), size*.48, ink, 250);
            mesh.beam(pos.add(0,-size*.54,0), pos.add(0,size*.54,0), size*.49, 0xe1fffd, 255);
        }
    }

    private static void shield(BeamMesh mesh, float elapsed) {
        double s = Math.sin(Math.PI * elapsed / 18);
        for (int row=0; row<3; row++) {
            double y = 1.15-row*.57;
            var prev = new Vec3(.76, y, 0);
            for (int j=1; j<=12; j++) {
                double theta = Math.TAU*j/12;
                var next = new Vec3(.76*Math.cos(theta), y, .76*Math.sin(theta));
                mesh.beam(prev, next, .018*s, 0x56e8ff, 228);
                if (row != 2) mesh.beam(next, next.add(0,-.57,0), .011*s, 0x56e8ff, 187);
                if (j%2==0) mesh.sparkle(next, .064*s, 0xd2ffff);
                prev = next;
            }
        }
    }
}
