package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.client.kinetic.ClientKineticTracker;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="quantumindustries",value=Dist.CLIENT)
public final class MechanicalConveyorRenderer implements BlockEntityRenderer<MechanicalConveyorBlockEntity,MechanicalConveyorRenderer.State> {
    private static final Identifier LEATHER = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/mechanical_conveyor_leather.png");
    // The texture holds two copies of one block of leather, so the UV window never splits the mesh.
    private static final float UV_LENGTH = .5f;
    /** Half the width of the leather, and the plane of its end above each drum. */
    private static final float HALF_WIDTH = 6 / 16f, END = .5f - .48f / 16;
    private static final float ROLLER_LOW = 6 / 16f, ROLLER_HIGH = 11 / 16f;
    private static final float SURFACE_HEIGHT = MechanicalConveyorBlock.SURFACE_Y / 16f;
    private static final float BELT_HEIGHT = SURFACE_HEIGHT + .001f;
    public static final float ITEM_SCALE = .42f;
    private final ItemModelResolver models;
    private final Map<MechanicalConveyorBlockEntity, CargoMotion> cargoMotions = new WeakHashMap<>();

    private static final class CargoMotion {
        ItemStack stack = ItemStack.EMPTY;
        double from, target, lastSample, startTick, lastSeen;
        boolean empty = true;

        double sample(ItemStack next, double authoritative, double time, double omega, double entry) {
            lastSeen = time;
            if (empty || !ItemStack.isSameItemSameComponents(stack, next)) {
                empty = false;
                stack = next.copyWithCount(1);
                from = entry;
                lastSample = authoritative;
                // Begin moving on the entry packet, before the next periodic position arrives.
                double tickStep = Math.clamp(omega * .12 / 20, -.20, .20);
                target = Math.clamp(authoritative + tickStep * 3, 0, 1);
                startTick = time;
            } else if (authoritative != lastSample || (Math.abs(omega) <= 1e-3 && target != authoritative)) {
                from = position(time);
                double step = authoritative - lastSample;
                target = Math.clamp(authoritative + (step * omega > 0 ? step : 0), 0, 1);
                lastSample = authoritative;
                startTick = time;
            }
            return position(time);
        }

        private double position(double time) {
            // Match the normal three tick cargo update interval, with a short continuation from the preceding cell on handoff.
            double alpha = Math.clamp((time - startTick) / 3, 0, 1);
            return from + (target - from) * alpha;
        }
    }
    public MechanicalConveyorRenderer(BlockEntityRendererProvider.Context context) { models=context.itemModelResolver(); }
    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        Direction facing = Direction.NORTH;
        double fraction;
        float leatherOffset, turns;
        boolean flat;
        double supportOffset;
        boolean frontExposed, backExposed, ramp;
        int previousGrade;
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.MECHANICAL_CONVEYOR_ENTITY.get(),MechanicalConveyorRenderer::new);
    }
    @Override public AABB getRenderBoundingBox(MechanicalConveyorBlockEntity belt) {
        return new AABB(belt.getBlockPos()).inflate(.25, .25, .25).expandTowards(0, ITEM_SCALE, 0);
    }
    @Override public State createRenderState() { return new State(); }
    @Override public void extractRenderState(MechanicalConveyorBlockEntity belt,State state,float partialTick,Vec3 camera,ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(belt,state,partialTick,camera,overlay);
        ClientKineticTracker.applyPending(belt);
        state.item.clear();
        state.facing = belt.facing();
        var level = belt.getLevel();
        state.leatherOffset = 0;
        if (level == null) return;
        // Each revolution moves the leather 0.75 blocks, close to the cargo travel of 0.12 blocks per radian.
        double time = level.getGameTime() + partialTick;
        double turns = belt.interpolatedAngleRadians(time) / (2 * Math.PI);
        double phase = -.75 * turns;
        state.leatherOffset = (float) (phase - Math.floor(phase)) * UV_LENGTH;
        state.turns = (float) (turns - Math.floor(turns));
        state.ramp = MechanicalConveyorBlock.isRamp(belt.getBlockState());
        state.previousGrade = 0;
        state.frontExposed = exposed(belt, state.facing);
        state.backExposed = exposed(belt, state.facing.getOpposite());
        var packet = belt.packet();
        if (packet.isEmpty()) {
            var motion = cargoMotions.get(belt);
            if (motion != null) motion.empty = true;
            return;
        }
        var motion = cargoMotions.computeIfAbsent(belt, ignored -> new CargoMotion());
        double fraction = belt.fraction();
        double omega = belt.angularVelocity();
        double entry = motion.empty ? handoffEntry(belt, packet, fraction, time, omega) : fraction;
        if (omega != 0) {
            Direction inlet = omega > 0 ? state.facing.getOpposite() : state.facing;
            BlockPos prior = MechanicalConveyorBlock.connectedBelt(level, belt.getBlockPos(), belt.getBlockState(), inlet);
            if (prior != null && level.getBlockEntity(prior) instanceof MechanicalConveyorBlockEntity previous
                    && MechanicalConveyorBlock.isRamp(previous.getBlockState()))
                state.previousGrade = previous.facing() == state.facing ? 1 : -1;
        }
        state.fraction = motion.sample(packet, fraction, time, omega, entry);
        models.updateForTopItem(state.item, packet.copyWithCount(1), ItemDisplayContext.FIXED, level, null, 0);
        var bounds = state.item.getModelBoundingBox();
        // Generated sprites are thin along Z. Use the transformed bounds to seat both kinds of model.
        state.flat = !state.item.isEmpty() && !state.item.usesBlockLight()
                && bounds.getZsize() <= Math.min(bounds.getXsize(), bounds.getYsize()) * .25;
        state.supportOffset = state.flat ? -bounds.minZ : -bounds.minY;
    }
    @Override public void submit(State state,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(LEATHER), (transform, consumer) -> {
            float start = state.leatherOffset;
            // The leather bends down over the last pixel of a free end.
            float from = !state.ramp && state.backExposed ? 1 / 16f : 0;
            float to = !state.ramp && state.frontExposed ? 15 / 16f : 1;
            leatherVertex(consumer, transform, state, from, -1, 0, start + from * UV_LENGTH);
            leatherVertex(consumer, transform, state, from, 1, 1, start + from * UV_LENGTH);
            leatherVertex(consumer, transform, state, to, 1, 1, start + to * UV_LENGTH);
            leatherVertex(consumer, transform, state, to, -1, 0, start + to * UV_LENGTH);
        });
        submitDrums(state, pose, collector);
        if (!state.ramp && (state.frontExposed || state.backExposed)) submitRollers(state, pose, collector);
        if (state.item.isEmpty()) return;
        pose.pushPose();
        double travel=state.fraction-.5;
        pose.translate(.5+state.facing.getStepX()*travel,cargoHeight(state) + .002 + state.supportOffset * ITEM_SCALE,.5+state.facing.getStepZ()*travel);
        pose.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
        if (state.flat) {
            pose.mulPose(Axis.YP.rotationDegrees(switch (state.facing) {
                case EAST -> -90; case SOUTH -> 180; case WEST -> 90; default -> 0;
            }));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
        }
        state.item.submit(pose,collector,state.lightCoords,OverlayTexture.NO_OVERLAY,0);
        pose.popPose();
    }
    private static void submitDrums(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        pose.translate(-.5, 0, -.5);
        if (!state.ramp) ProcessAssembly.CONVEYOR.submit(pose, state.turns, collector, state.lightCoords);
        else for (float along : new float[] { 5.17f, 16.5f }) {
            // The ramp keeps the heights of the level belt, seen at 45 degrees.
            float size = (float) Math.sqrt(.5);
            pose.pushPose();
            pose.translate(.5, 4 / 16f, .5);
            pose.mulPose(Axis.XP.rotationDegrees(45));
            pose.translate(0, -4 * size / 16, (along - 8) / 16);
            pose.scale(1, size, size);
            pose.translate(-.5, -.5, -.5);
            ProcessAssembly.CONVEYOR.submit(pose, state.turns, collector, state.lightCoords);
            pose.popPose();
        }
        pose.popPose();
    }

    private double handoffEntry(MechanicalConveyorBlockEntity belt, ItemStack packet,
            double fraction, double time, double omega) {
        if (Math.abs(omega) <= 1e-3) return fraction;
        boolean forward = omega > 0;
        if ((forward ? fraction : 1 - fraction) > .20) return fraction;
        Direction travel = forward ? belt.facing() : belt.facing().getOpposite();
        var level = belt.getLevel();
        if (level == null) return fraction;
        BlockPos priorPos = MechanicalConveyorBlock.connectedBelt(level, belt.getBlockPos(),
                belt.getBlockState(), travel.getOpposite());
        if (priorPos == null || !(level.getBlockEntity(priorPos) instanceof MechanicalConveyorBlockEntity previous)
                || !previous.packet().isEmpty()) return fraction;
        var prior = cargoMotions.get(previous);
        if (prior == null || time - prior.lastSeen > 3
                || !ItemStack.isSameItemSameComponents(prior.stack, packet)) return fraction;
        double position = prior.position(prior.lastSeen);
        double remaining = previous.facing() == travel ? 1 - position : position;
        if (remaining < 0 || remaining > .25) return fraction;
        // Start at the last drawn position in world space and cross the join in this interpolation.
        return forward ? -remaining : 1 + remaining;
    }

    private static double cargoHeight(State state) {
        double inCell = Math.clamp(state.fraction, 0, 1);
        return BELT_HEIGHT + (state.ramp ? inCell - 1 : 0)
                + (state.fraction - inCell) * state.previousGrade;
    }

    private static boolean exposed(MechanicalConveyorBlockEntity belt, Direction end) {
        var level = belt.getLevel();
        return level == null || MechanicalConveyorBlock.connectedBelt(level, belt.getBlockPos(),
                belt.getBlockState(), end) == null;
    }

    private static void submitRollers(State state, PoseStack pose, SubmitNodeCollector collector) {
        // Scroll the exposed leather on each end drum. The center run stays uninterrupted.
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(LEATHER), (transform, consumer) -> {
            if (state.frontExposed) rollerFace(consumer, transform, state, true);
            if (state.backExposed) rollerFace(consumer, transform, state, false);
        });
    }

    private static void rollerFace(VertexConsumer consumer, PoseStack.Pose transform, State state, boolean front) {
        float phase = state.leatherOffset;
        float drop = (ROLLER_HIGH - ROLLER_LOW) * UV_LENGTH;
        float top = phase + (front ? UV_LENGTH - drop : drop);
        float bottom = phase + (front ? UV_LENGTH : 0);
        int side = front ? -1 : 1;
        rollerVertex(consumer, transform, state, front, -side, ROLLER_LOW, 0, bottom);
        rollerVertex(consumer, transform, state, front, side, ROLLER_LOW, 1, bottom);
        rollerVertex(consumer, transform, state, front, side, ROLLER_HIGH, 1, top);
        rollerVertex(consumer, transform, state, front, -side, ROLLER_HIGH, 0, top);
    }

    private static void rollerVertex(VertexConsumer consumer, PoseStack.Pose transform, State state,
            boolean front, int side, float y, float u, float v) {
        Direction normal = front ? state.facing : state.facing.getOpposite();
        Direction cross = state.facing.getClockWise();
        float width = side * HALF_WIDTH;
        float length = END;
        float x = .5f + normal.getStepX() * length + cross.getStepX() * width;
        float z = .5f + normal.getStepZ() * length + cross.getStepZ() * width;
        consumer.addVertex(transform, x, y, z).setColor(0xFFFFFFFF)
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords)
                .setNormal(transform, normal.getStepX(), 0, normal.getStepZ());
    }

    private static void leatherVertex(VertexConsumer consumer, PoseStack.Pose transform, State state,
            float travel, int side, float u, float v) {
        Direction cross = state.facing.getClockWise();
        float width = side * HALF_WIDTH;
        float x = .5f + state.facing.getStepX() * (travel - .5f) + cross.getStepX() * width;
        float z = .5f + state.facing.getStepZ() * (travel - .5f) + cross.getStepZ() * width;
        consumer.addVertex(transform, x, BELT_HEIGHT + (state.ramp ? travel - 1 : 0), z).setColor(0xFFFFFFFF)
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(state.lightCoords)
                .setNormal(transform, state.ramp ? -.7071f * state.facing.getStepX() : 0,
                        state.ramp ? .7071f : 1, state.ramp ? -.7071f * state.facing.getStepZ() : 0);
    }
}
