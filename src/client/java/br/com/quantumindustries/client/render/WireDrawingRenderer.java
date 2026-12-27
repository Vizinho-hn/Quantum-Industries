package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.core.ModBlocks;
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
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The metal leaves one reel, crosses the die and is wound on the other. Each coil has the colour and the size of its stock. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class WireDrawingRenderer implements BlockEntityRenderer<WireDrawingBenchBlockEntity, WireDrawingRenderer.State> {
    private final ItemModelResolver items;

    public WireDrawingRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }

    public static final class State extends BlockEntityRenderState {
        final MetalStock sheet = new MetalStock(), wire = new MetalStock();
        final ItemStackRenderState sheetIcon = new ItemStackRenderState(), wireIcon = new ItemStackRenderState();
        Direction facing = Direction.NORTH;
        float turns, feed, takeup;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.WIRE_DRAWING_BENCH_ENTITY.get(), WireDrawingRenderer::new);
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(WireDrawingBenchBlockEntity bench, State state, float partialTick,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(bench, state, partialTick, camera, overlay);
        state.facing = bench.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        state.turns = bench.reelPhase(partialTick);
        stock(bench, state.sheet, state.sheetIcon, bench.input());
        stock(bench, state.wire, state.wireIcon, bench.output());
        state.feed = size(bench.input(), 16);
        state.takeup = size(bench.output(), 64);
    }

    private void stock(WireDrawingBenchBlockEntity bench, MetalStock target, ItemStackRenderState icon, ItemStack stack) {
        icon.clear();
        if (!stack.isEmpty()) items.updateForTopItem(icon, stack.copyWithCount(1), ItemDisplayContext.FIXED, bench.getLevel(), null, 0);
        target.set(stack, icon, stack.getCount());
    }

    /** A thin coil still covers the core of the reel. */
    private static float size(ItemStack stack, int full) { return .6f + .4f * Math.min(1, stack.getCount() / (float) full); }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5f, 0, .5f);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        pose.translate(-.5f, 0, -.5f);
        part("feed", state, pose, collector, 1, -1);
        part("takeup", state, pose, collector, 1, -1);
        if (state.sheet.count() > 0) {
            part("feed_coil", state, pose, collector, state.feed, state.sheet.color());
            draw("wire", pose, collector, state.lightCoords, state.sheet.color());
        }
        if (state.wire.count() > 0) part("takeup_coil", state, pose, collector, state.takeup, state.wire.color());
        pose.popPose();
    }

    private static void part(String name, State state, PoseStack pose, SubmitNodeCollector collector, float size, int color) {
        var bone = QksModelCache.get("wire_drawing_bench").bone(name);
        pose.pushPose();
        pose.translate(bone.pivotX(), bone.pivotY(), bone.pivotZ());
        pose.mulPose(Axis.ZP.rotationDegrees(state.turns * 360));
        pose.scale(size, size, 1);
        pose.translate(-bone.pivotX(), -bone.pivotY(), -bone.pivotZ());
        draw(name, pose, collector, state.lightCoords, color);
        pose.popPose();
    }

    private static void draw(String name, PoseStack pose, SubmitNodeCollector collector, int light, int color) {
        var bone = QksModelCache.get("wire_drawing_bench").bone(name);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ProcessAssembly.DRAWBENCH.texture),
                (pass, out) -> QksCompiledModel.submitBone(bone, pass, out, light, color));
    }
}
