package br.com.quantumindustries.client.render;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.NaniteSwarm.Mode;
import br.com.quantumindustries.item.personal.QuantumArmor;
import br.com.quantumindustries.item.personal.SuitAdaptation;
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
    private static final ContextKey<Flight> FLIGHT = new ContextKey<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_flight"));
    private record Flight(float time, boolean thrust) {}
    private record Deployment(Mode mode, int count, float start, float recall) {}
    private record Swarm(Deployment flight, float time, float shield, int guard) {}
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
                state.setRenderData(FLIGHT, null);
                NanoSuitModel.clear(state);
                if (avatar.isInvisible() || avatar.isSpectator() || !QuantumArmor.complete(avatar)) {
                    FLIGHTS.remove(avatar);
                    SuitLook.forget(avatar);
                    return;
                }
                NanoSuitModel.fit(avatar, state);
                var lift = SuitAdaptation.lift(avatar.getItemBySlot(EquipmentSlot.CHEST));
                if (lift != SuitAdaptation.Lift.NONE) state.setRenderData(FLIGHT,
                        new Flight(avatar.tickCount + state.partialTick, lift == SuitAdaptation.Lift.THRUST));
                if (NanoSuitModel.look(state).to() == SuitLook.HIDDEN) {
                    // Only the side being hit is covered.
                    FLIGHTS.remove(avatar);
                    var plate = avatar.getItemBySlot(EquipmentSlot.CHEST);
                    var info = NaniteSwarm.read(plate);
                    float time = avatar.tickCount + state.partialTick;
                    float elapsed = avatar.level().getGameTime() - info.started() + state.partialTick;
                    if (elapsed >= 0 && elapsed < 18 && info.effect() == Mode.BARRIER) state.setRenderData(KEY,
                            new Swarm(new Deployment(Mode.OFF, 0, time, Float.POSITIVE_INFINITY), time, elapsed, SuitAdaptation.guard(plate)));
                    return;
                }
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
                        pulse && mode == Mode.BARRIER ? elapsed : -1, 0));
            }
        });
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        if (state.isInvisible || state.isSpectator) return;
        var flight = state.getRenderData(FLIGHT);
        if (flight != null) fly(pose, collector, state, flight);
        var swarm = state.getRenderData(KEY);
        if (swarm == null) return;
        var model = getParentModel();
        float offset = state.skin.model() == PlayerModelType.SLIM ? .5f : 1;
        var right = wrist(model.rightArm, -offset);
        var left = wrist(model.leftArm, offset);
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY), (matrix, out) -> {
            var mesh = new BeamMesh(matrix, out);
            emit(mesh, right, -1, swarm);
            emit(mesh, left, 1, swarm);
            if (swarm.shield >= 0) shield(mesh, swarm.shield, swarm.guard);
        });
    }

    private void fly(PoseStack pose, SubmitNodeCollector collector, AvatarRenderState state, Flight flight) {
        var model = getParentModel();
        float hand = state.skin.model() == PlayerModelType.SLIM ? .5f : 1;
        var core = nozzle(model.body, 0, 4, 4.6f, 0, 0, 1);
        var jets = new Port[]{nozzle(model.rightLeg, 0, 12.2f, 0, 0, 1, 0), nozzle(model.leftLeg, 0, 12.2f, 0, 0, 1, 0),
                nozzle(model.rightArm, -hand, 10.2f, 0, 0, 1, 0), nozzle(model.leftArm, hand, 10.2f, 0, 0, 1, 0)};
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY), (matrix, out) -> {
            var mesh = new BeamMesh(matrix, out);
            field(mesh, core, flight);
            if (flight.thrust) for (int i=0; i<4; i++) jet(mesh, jets[i], i < 2 ? 1 : .6, flight.time + i*3.7);
        });
    }
    private static Port nozzle(ModelPart part, float x, float y, float z, float nx, float ny, float nz) {
        var local = new PoseStack();
        part.translateAndRotate(local);
        var transform = local.last().pose();
        var center = transform.transformPosition(new Vector3f(x, y, z).div(16));
        var normal = transform.transformDirection(new Vector3f(nx, ny, nz)).normalize();
        return new Port(new Vec3(center.x, center.y, center.z), new Vec3(normal.x, normal.y, normal.z));
    }
    /** A broken halo turns behind the core, and ripples of the field sink below the feet. */
    private static void field(BeamMesh mesh, Port core, Flight flight) {
        float time = flight.time;
        var side = core.normal.cross(new Vec3(0, 1, 0)).normalize();
        var up = side.cross(core.normal);
        for (int ring=0; ring<2; ring++) {
            double radius = ring == 0 ? .47 : .58, spin = time * (ring == 0 ? .045 : -.03);
            int parts = 24;
            for (int i=0; i<parts; i++) {
                if (i % (ring == 0 ? 8 : 6) > (ring == 0 ? 5 : 2)) continue;
                double a = Math.TAU*i/parts + spin, b = a + Math.TAU/parts;
                mesh.beam(core.center.add(side.scale(radius*Math.cos(a))).add(up.scale(radius*Math.sin(a))),
                        core.center.add(side.scale(radius*Math.cos(b))).add(up.scale(radius*Math.sin(b))),
                        ring == 0 ? .022 : .012, ring == 0 ? 0xffcf62 : 0x56e8ff, 235);
            }
        }
        if (flight.thrust) return;
        for (int i=0; i<3; i++) {
            double phase = (time/26 + i/3.0) % 1, radius = .22 + .34*phase, y = 1.56 + .5*phase;
            int alpha = (int)(210*Math.sin(Math.PI*phase));
            if (alpha < 8) continue;
            for (int k=0; k<16; k++) {
                double a = Math.TAU*k/16, b = Math.TAU*(k+1)/16;
                mesh.beam(new Vec3(radius*Math.cos(a), y, radius*Math.sin(a)), new Vec3(radius*Math.cos(b), y, radius*Math.sin(b)),
                        .013, 0x56e8ff, alpha);
            }
        }
    }
    private static void jet(BeamMesh mesh, Port port, double size, double time) {
        double length = size * (1.05 + .1*Math.sin(time*2.3) + .07*Math.sin(time*5.1));
        // Nested tongues, each made of shorter and thinner pieces towards the tip.
        int parts = 6;
        for (int i=0; i<parts; i++) {
            double fade = 1 - i/(double)parts;
            var from = port.center.add(port.normal.scale(length*i/parts));
            var to = port.center.add(port.normal.scale(length*(i+1)/parts));
            mesh.beam(from, to, size*.17*fade, 0x0f6bff, (int)(190*fade));
            if (i < 4) mesh.beam(from, to, size*.1*fade, 0x37d5ff, (int)(245*fade));
            if (i < 3) mesh.beam(from, to, size*.05*fade, 0xffffff, 255);
        }
        mesh.sparkle(port.center, .16*size, 0xbdf7ff);
    }

    // The stitch is 10.625 pixels from the top of the arm, 8.625 below its pivot.
    // Snapshot both vectors now, before the renderer reuses its player model for another avatar.
    private static Port wrist(ModelPart arm, float offset) {
        var local = new PoseStack();
        arm.translateAndRotate(local);
        var transform = local.last().pose();
        var center = transform.transformPosition(new Vector3f(offset, 8.625f, -2.62f).div(16));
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

    /** Hexagonal cells wrapped around the wearer. They open from the front and fade together. */
    private static void shield(BeamMesh mesh, float elapsed, int guard) {
        // Model space points down, with the front at negative Z and the right hand at negative X.
        double bearing = Math.toRadians((guard - 1) * 45 - 180);
        var aim = guard == 0 ? null : guard == 9 ? new Vec3(0, 1, 0) : guard == 10 ? new Vec3(0, -1, 0)
                : new Vec3(-Math.sin(bearing), 0, -Math.cos(bearing));
        double fade = Math.sin(Math.PI * Math.min(1, (elapsed+1) / 18));
        int columns = 12;
        double size = Math.TAU / columns / Math.sqrt(3);
        for (int row=-3; row<=3; row++) for (int i=0; i<columns; i++) {
            double across = Math.TAU * (i + (row & 1) * .5) / columns, up = row * size * 1.5;
            double turn = Math.abs(Math.IEEEremainder(across, Math.TAU));
            double s = fade * ease((elapsed+1) / 3 - (aim == null ? turn * .55 : 0));
            if (aim != null) {
                double tilt = Math.clamp(up * .8, -1.5, 1.5);
                var cell = new Vec3(Math.sin(across)*Math.cos(tilt), -Math.sin(tilt), -Math.cos(across)*Math.cos(tilt));
                s *= ease((cell.dot(aim) - .45) / .3);
            }
            if (s < .02) continue;
            for (int side=0; side<6; side++) {
                // Neighbors share edges, so each cell only draws three of them.
                if (side > 2 && row > -3) continue;
                mesh.beam(dome(across, up, size, side), dome(across, up, size, side+1), .017*s, 0x56e8ff, (int)(235*s));
            }
            if ((row + i) % 3 == 0) mesh.sparkle(dome(across, up, 0, 0), .07*s, 0xd2ffff);
        }
    }
    // An egg around the body. Model space points down and the front is negative Z.
    private static Vec3 dome(double across, double up, double size, int corner) {
        double a = Math.PI / 3 * corner + Math.PI / 6;
        double turn = across + size * Math.cos(a), tilt = Math.clamp((up + size * Math.sin(a)) * .8, -1.5, 1.5);
        return new Vec3(.86*Math.sin(turn)*Math.cos(tilt), .5-1.22*Math.sin(tilt), -.86*Math.cos(turn)*Math.cos(tilt));
    }
}
