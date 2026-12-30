package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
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

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ElectromechanicalPressRenderer implements BlockEntityRenderer<ElectromechanicalPressBlockEntity, ElectromechanicalPressRenderer.State> {
    /** Heights in sixteenths of a block: the top of the anvil, the face of the raised die and a bar. */
    private static final float ANVIL = 3.5f, DIE = 6.5f, BAR = 1.5f;
    /** Middle of the metal, towards the front so that the die does not hide it. */
    private static final float DEPTH = 5.75f;
    private static final int SHEETS = 4;

    private final ItemModelResolver models;

    public ElectromechanicalPressRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState workpiece = new ItemStackRenderState();
        Direction facing = Direction.NORTH;
        float pressRatio;
        final MetalStock metal = new MetalStock();
        boolean sheets;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.ELECTROMECHANICAL_PRESS_ENTITY.get(), ElectromechanicalPressRenderer::new);
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(ElectromechanicalPressBlockEntity press, State state, float partialTick,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(press, state, partialTick, camera, overlay);
        state.workpiece.clear();
        state.pressRatio = 0.0f;
        state.metal.clear();
        state.sheets = false;
        if (press.getLevel() == null) return;
        ItemStack shown = press.input().isEmpty() ? press.output() : press.input();
        state.facing = press.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        state.sheets = press.input().isEmpty();
        state.pressRatio = press.strokePhase(partialTick);
        if (shown.isEmpty()) return;
        // Several sheets share one picture with other materials, so the colour comes from their ingot.
        ItemStack metal = br.com.quantumindustries.material.FormingMaterials.pressSource(shown);
        models.updateForTopItem(state.workpiece, metal.copyWithCount(1), ItemDisplayContext.FIXED, press.getLevel(), null, 0);
        state.metal.set(metal, state.workpiece, state.sheets ? Math.min(SHEETS, (shown.getCount() + 3) / 4) : 1);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5f, 0, .5f);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        pose.translate(-.5f, 0, -.5f);
        ProcessAssembly.PRESS.submit(pose, state.pressRatio, collector, state.lightCoords);
        if (state.sheets) {
            for (int i = 0; i < state.metal.count(); i++)
                state.metal.submitPressed(pose, collector, state.lightCoords, 8, ANVIL + .5f * i, DEPTH, i % 2 == 0 ? 0 : 7, 5, 5, .5f);
        } else if (state.metal.count() > 0) {
            // The die flattens the bar on its way down, and the sheet stays flat when it goes up again.
            float die = DIE - ProcessAssembly.PRESS_STROKE * ProcessAssembly.stroke(state.pressRatio);
            float height = state.pressRatio < .5f ? die - ANVIL : .5f;
            if (height >= BAR) state.metal.submitBar(pose, collector, state.lightCoords, 8, ANVIL, DEPTH, 1.4f);
            else {
                float flat = (BAR - height) / (BAR - .5f);
                state.metal.submitPressed(pose, collector, state.lightCoords, 8, ANVIL, DEPTH, 0, 4.2f + .8f * flat, 2.8f + 2.2f * flat, height);
            }
        }
        pose.popPose();
    }
}
