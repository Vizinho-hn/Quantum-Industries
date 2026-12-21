package br.com.quantumindustries.client.render;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.NaniteSwarm.Mode;
import br.com.quantumindustries.item.personal.QuantumArmor;
import com.mojang.math.Axis;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class SwarmRenderer {
    private static final Identifier RAY = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "textures/block/origin_ray.png");
    private static final ContextKey<Swarm> KEY = new ContextKey<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "nanites"));
    private record Swarm(Mode mode, int count, long elapsed, boolean crouching) {}
    private SwarmRenderer() {}

    @SubscribeEvent public static void extract(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                state.setRenderData(KEY, null);
                if (avatar.isInvisible() || avatar.isSpectator() || !QuantumArmor.complete(avatar)
                        || avatar.isSwimming() || avatar.isFallFlying() || avatar.isSleeping()) return;
                var info = NaniteSwarm.read(avatar.getItemBySlot(EquipmentSlot.CHEST));
                long now = avatar.level().getGameTime();
                var mode = info.display(now);
                if (mode != Mode.OFF && (info.units() > 0 || now >= info.started() && now - info.started() < 18))
                    state.setRenderData(KEY, new Swarm(mode, Math.ceilDiv(info.units(), 64), now - info.started(), avatar.isCrouching()));
            }
        });
    }

    @SubscribeEvent public static void draw(RenderPlayerEvent.Post<?> event) {
        var state = event.getRenderState();
        var swarm = state.getRenderData(KEY);
        if (swarm == null || state.isInvisible || state.isSpectator) return;
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));
        if (swarm.crouching()) pose.translate(0, -.21, 0);
        float t = state.ageInTicks;
        event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> animate(new BeamMesh(matrix, out), swarm, t));
        pose.popPose();
    }

    private static void animate(BeamMesh mesh, Swarm swarm, float t) {
        int ink = switch (swarm.mode) {
            case BARRIER -> 0x56e8ff;
            case VEIN -> 0xffbe60;
            case REPAIR -> 0x72ffad;
            default -> 0xc593ff;
        };
        boolean pulse = swarm.elapsed >= 0 && swarm.elapsed < 18;
        if (pulse && swarm.mode == Mode.BARRIER) {
            double s = Math.sin(Math.PI * (swarm.elapsed + .5) / 18);
            for (int row = 0; row < 3; row++) {
                var prev = new Vec3(.76, .35 + row * .57, 0);
                for (int j = 1; j <= 12; j++) {
                    double theta = Math.TAU * j / 12;
                    var next = new Vec3(.76 * Math.cos(theta), .35 + row * .57, .76 * Math.sin(theta));
                    mesh.beam(prev, next, .018 * s, ink, 228);
                    if (row != 2) mesh.beam(prev, next.add(0, .57, 0), .011 * s, ink, 187);
                    if (j % 2 == 0) mesh.sparkle(next, .064 * s, 0xd2ffff);
                    prev = next;
                }
            }
        }
        int n = swarm.count + 2;
        for (int side : new int[]{-1, 1}) {
            var root = new Vec3(side * .37, 1.35, -.05);
            for (int j = 0; j < n; j++) {
                double a = .10 * t + j * Math.TAU / n;
                var pos = switch (swarm.mode) {
                    case VEIN -> new Vec3(side * (.42 + .14 * Math.sin(a)), .82 + .2 * Math.cos(a),
                            .14 + .14 * j + (pulse ? .27 : 0));
                    case BARRIER -> new Vec3(side * .69 * Math.cos(a * .6), .47 + 1.16 * j / (n - 1),
                            .69 * Math.sin(a * .6));
                    case REPAIR -> new Vec3(side * .46 * Math.cos(a), .87 + .65 * Math.sin(a + t * .014),
                            side * .41 * Math.sin(a));
                    default -> new Vec3(side * (.51 + j * .093), 1.33 + .082 * j + .082 * Math.sin(a),
                            -.15 - .07 * j + .053 * Math.cos(a));
                };
                if (swarm.mode == Mode.AUTO || swarm.mode == Mode.VEIN)
                    mesh.beam(root, pos, .009, ink, 165);
                // A graphite rim separates the lights from bright blocks and machinery.
                double span = j == n - 1 ? .067 : .048;
                var tip = new Vec3(span, 0, 0);
                mesh.beam(pos.subtract(tip), pos.add(tip), span, 0x101b31, 255);
                mesh.beam(pos.add(0, -.031, 0), pos.add(0, .031, 0), span + .008, ink, 255);
                mesh.sparkle(pos, .072 + Math.sin(a) * .016, 0xfff4dc);
                root = pos;
            }
        }
    }
}
