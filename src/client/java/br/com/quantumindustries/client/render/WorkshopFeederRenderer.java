package br.com.quantumindustries.client.render;

import br.com.quantumindustries.client.kinetic.ClientKineticTracker;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksCompiledModel.CompiledBone;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.production.FreightLiftBlockEntity;
import br.com.quantumindustries.production.WorkshopFeederBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The visible stock, index wheel and counterweight follow the same server stroke, including pauses. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class WorkshopFeederRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, WorkshopFeederRenderer.State> {
    private enum Assembly {
        TABLE("sorting_turntable"), SCALE("batch_scale"), LIFT("freight_lift");
        final String id;
        final Identifier atlas;
        Assembly(String id) {
            this.id = id;
            atlas = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/" + id + ".png");
        }
    }
    private final ItemModelResolver models;

    public WorkshopFeederRenderer(BlockEntityRendererProvider.Context context) { models = context.itemModelResolver(); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.WORKSHOP_FEEDER_ENTITY.get(), WorkshopFeederRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.FREIGHT_LIFT_ENTITY.get(), WorkshopFeederRenderer::new);
    }

    public static final class State extends BlockEntityRenderState {
        private final Workpiece stock = new Workpiece(), sample = new Workpiece();
        private Direction front;
        private Assembly assembly;
        private boolean right;
        private int rise;
        private double travel;
        private float stroke, load, angle, weight, brake;
    }

    private static final class Workpiece {
        final ItemStackRenderState model = new ItemStackRenderState();
        boolean flat;
        double base;
        void resolve(ItemModelResolver models, Level level, ItemStack stack) {
            model.clear();
            if (stack.isEmpty()) return;
            models.updateForTopItem(model, stack.copyWithCount(1), ItemDisplayContext.FIXED, level, null, 0);
            if (model.isEmpty()) return;
            var box = model.getModelBoundingBox();
            flat = !model.usesBlockLight() && box.getZsize() <= Math.min(box.getXsize(), box.getYsize()) * .25;
            base = flat ? -box.minZ : -box.minY;
        }
        void draw(PoseStack pose, SubmitNodeCollector collector, int light, float x, float y, float z, float scale) {
            if (model.isEmpty()) return;
            pose.pushPose();
            pose.translate(x / 16, y / 16 + base * scale + .002, z / 16);
            pose.scale(scale, scale, scale);
            if (flat) pose.mulPose(Axis.XP.rotationDegrees(-90));
            model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    @Override public State createRenderState() { return new State(); }
    @Override public AABB getRenderBoundingBox(T entity) {
        var box = new AABB(entity.getBlockPos()).inflate(.22, .35, .22);
        return entity instanceof FreightLiftBlockEntity lift ? box.expandTowards(0, lift.rise(), 0) : box;
    }
    @Override public void extractRenderState(T entity, State state, float partial,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        if (entity instanceof FreightLiftBlockEntity lift) {
            ClientKineticTracker.applyPending(lift);
            state.assembly = Assembly.LIFT;
            state.front = lift.front();
            state.rise = lift.rise();
            state.travel = lift.travel(partial);
            state.angle = lift.rotation(lift.getLevel().getGameTime() + partial);
            if (state.front == Direction.SOUTH || state.front == Direction.WEST) state.angle *= -1;
            state.stock.resolve(models, lift.getLevel(), lift.cargo());
            return;
        }
        var feeder = (WorkshopFeederBlockEntity) entity;
        var setting = feeder.setting();
        state.assembly = feeder.scale() ? Assembly.SCALE : Assembly.TABLE;
        state.front = feeder.front();
        state.right = setting.right();
        state.stroke = feeder.stroke(partial);
        state.weight = (setting.batch() - 1) * .5f;
        state.load = feeder.weighing(partial);
        state.brake = feeder.blocked() ? 2 : feeder.paused() ? 1.5f : 1;
        float turn = Math.clamp((state.stroke - .3f) / .4f, 0, 1);
        state.angle = 90 * (feeder.spring(partial) + (feeder.turning() ? (state.right ? -1 : 1) * turn * turn * (3 - 2 * turn) : 0));
        state.stock.resolve(models, feeder.getLevel(), feeder.stock());
        state.sample.resolve(models, feeder.getLevel(), setting.filtered() ? setting.sample().getDefaultInstance() : ItemStack.EMPTY);
    }

    @Override public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - s.front.toYRot()));
        pose.translate(-.5, 0, -.5);
        var parts = QksModelCache.get(s.assembly.id);
        if (s.assembly == Assembly.LIFT) {
            lift(s, parts, pose, collector);
            pose.popPose();
            return;
        }
        var flag = parts.bone("stop");
        pose.pushPose();
        pose.translate(0, flag.pivotY(), 0);
        pose.scale(1, s.brake, 1);
        pose.translate(0, -flag.pivotY(), 0);
        submit(s, pose, collector, flag);
        pose.popPose();
        if (s.assembly == Assembly.SCALE) {
            pose.pushPose();
            pose.translate(s.weight / 16, 0, 0);
            submit(s, pose, collector, parts.bone("weight"));
            pose.popPose();
            pose.pushPose();
            var needle = parts.bone("needle");
            pivot(pose, needle, Axis.ZP, -45 + 90 * s.load);
            submit(s, pose, collector, needle);
            pose.popPose();
            pose.pushPose();
            pose.translate(2.5 * Math.sin(Math.PI * s.stroke) / 16, 0, 0);
            submit(s, pose, collector, parts.bone("gate"));
            pose.popPose();
            pose.translate(0, -1.5 * s.load / 16, 0);
            submit(s, pose, collector, parts.bone("pan"));
            s.stock.draw(pose, collector, s.lightCoords, 8, 12, 8.5f, .4f);
        } else {
            var selector = parts.bone("selector");
            pose.pushPose();
            if (!s.right) pivot(pose, selector, Axis.YP, 180);
            submit(s, pose, collector, selector);
            pose.popPose();
            s.sample.draw(pose, collector, s.lightCoords, 1.25f, 12.5f, 14.75f, .22f);
            var carrier = parts.bone("carrier");
            pivot(pose, carrier, Axis.YP, s.angle);
            submit(s, pose, collector, carrier);
            // Approach along the local Z axis, index at the centre, then roll off in the rotated frame.
            float z = s.stroke < .3f ? 8 + 8 * (1 - s.stroke / .3f)
                    : 8 - 6.5f * Math.max(0, (s.stroke - .7f) / .3f);
            s.stock.draw(pose, collector, s.lightCoords, 8, 12, z, MechanicalConveyorRenderer.ITEM_SCALE);
        }
        pose.popPose();
    }

    private static void lift(State s, QksCompiledModel parts, PoseStack pose, SubmitNodeCollector collector) {
        var drum = parts.bone("drum");
        pose.pushPose();
        pivot(pose, drum, Axis.XP, s.angle);
        submit(s, pose, collector, drum);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, s.rise, 0);
        submit(s, pose, collector, parts.bone("crown"));
        pose.translate(0, -s.travel, 0);
        submit(s, pose, collector, parts.bone("counterweight"));
        pose.popPose();
        pose.translate(0, s.travel, 0);
        submit(s, pose, collector, parts.bone("tray"));
        s.stock.draw(pose, collector, s.lightCoords, 8, 12, 8, MechanicalConveyorRenderer.ITEM_SCALE);
    }

    private static void pivot(PoseStack pose, CompiledBone bone, Axis axis, float angle) {
        pose.translate(bone.pivotX(), bone.pivotY(), bone.pivotZ());
        pose.mulPose(axis.rotationDegrees(angle));
        pose.translate(-bone.pivotX(), -bone.pivotY(), -bone.pivotZ());
    }
    private static void submit(State s, PoseStack pose, SubmitNodeCollector collector, CompiledBone bone) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(s.assembly.atlas),
                (pass, vertices) -> QksCompiledModel.submitBone(bone, pass, vertices, s.lightCoords));
    }
}
