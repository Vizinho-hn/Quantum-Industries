package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.client.MechanicalRecipeCache;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The log crosses the blades from the back to the front and leaves them as boards. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ElectricSawmillRenderer implements BlockEntityRenderer<ElectricSawmillBlockEntity, ElectricSawmillRenderer.State> {
    /** Sixteenths of a block: the top of the rollers, the middle of the blades, and the front of the log before and after the cut. */
    private static final float BED = 4, BLADES = 6.75f, WAITING = 9, DONE = .5f;
    /** Boards on the front rollers, three on each layer. Each one stands for eight planks. */
    private static final int BOARDS = 9;

    public ElectricSawmillRenderer(BlockEntityRendererProvider.Context context) {}

    public static final class State extends BlockEntityRenderState {
        final TimberStock log = new TimberStock(), ready = new TimberStock();
        Direction facing = Direction.NORTH;
        float turns, front;
        int boards;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.ELECTRIC_SAWMILL_ENTITY.get(), ElectricSawmillRenderer::new);
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(ElectricSawmillBlockEntity saw, State state, float partialTick,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(saw, state, partialTick, camera, overlay);
        state.facing = saw.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        state.turns = MachinePose.capture(saw, partialTick).turns();
        float cut = Math.clamp(saw.visualProgress(partialTick) / ElectricSawmillBlockEntity.WORK_TICKS, 0, 1);
        state.front = WAITING + (DONE - WAITING) * cut;
        var log = ItemStack.EMPTY;
        for (int i = 0; i < 4 && log.isEmpty(); i++)
            if (saw.activeSlot() < 0 || saw.activeSlot() == i) log = saw.inventory().getItem(i);
        state.log.set(log, MechanicalRecipeCache.result(log));
        var planks = ItemStack.EMPTY;
        int count = 0;
        for (int i = 4; i < 8; i++) {
            var stack = saw.inventory().getItem(i);
            if (stack.isEmpty() || stack.is(ModItems.WOOD_PULP.get())) continue;
            if (planks.isEmpty()) planks = stack;
            count += stack.getCount();
        }
        // While a log goes through, its boards take the front rollers.
        state.boards = cut > 0 ? 0 : Math.min(BOARDS, (count + 7) / 8);
        state.ready.set(planks, planks);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5f, 0, .5f);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        pose.translate(-.5f, 0, -.5f);
        ProcessAssembly.SAWMILL.submit(pose, state.turns, collector, state.lightCoords);
        state.log.submitCut(pose, collector, state.lightCoords, BED, state.front, BLADES);
        for (int i = 0; i < state.boards; i++)
            state.ready.submitBoard(pose, collector, state.lightCoords, 5 + i % 3 * 2.05f, BED + i / 3 * .8f, DONE);
        pose.popPose();
    }
}
