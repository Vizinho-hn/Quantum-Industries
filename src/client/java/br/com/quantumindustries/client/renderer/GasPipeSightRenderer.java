package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.GasTransporterBlock;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.entity.GasTransporterBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Steam behind the glass of its duct. A gas always fills the duct; its pressure sets how bright it looks. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class GasPipeSightRenderer implements BlockEntityRenderer<GasTransporterBlockEntity, FluidPipeSightRenderer.State> {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.GAS_TRANSPORTER_ENTITY.get(), context -> new GasPipeSightRenderer());
    }

    @Override public FluidPipeSightRenderer.State createRenderState() { return new FluidPipeSightRenderer.State(); }

    @Override public void extractRenderState(GasTransporterBlockEntity entity, FluidPipeSightRenderer.State state, float partial,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        state.amount = entity.amount() > 0 ? FluidPipeBlockEntity.CAPACITY : 0;
        int tone = 190 + 63 * entity.amount() / GasTransporterBlockEntity.CAPACITY;
        state.color = 0xff000000 | tone - 4 << 16 | tone << 8 | tone + 2;
        state.position = entity.getBlockPos();
        state.phase = entity.getLevel() == null ? 0 : (entity.getLevel().getGameTime() % 20 + partial) / 20f;
        state.connections = 0;
        for (var side : Direction.values())
            if (entity.getBlockState().getValue(GasTransporterBlock.PROPERTY_BY_DIRECTION.get(side))) state.connections |= 1 << side.get3DDataValue();
        state.outlet = state.inlet = null;
        var travel = entity.flow() > 0 ? entity.flowDirection() : null;
        if (travel == null) return;
        if (open(state, travel)) state.outlet = travel;
        if (open(state, travel.getOpposite())) state.inlet = travel.getOpposite();
        // On a bend, the other open side is the only place where the steam can come from or go to.
        if (Integer.bitCount(state.connections) != 2) return;
        for (var side : Direction.values()) {
            if (!open(state, side) || side == state.outlet || side == state.inlet) continue;
            if (state.outlet == null) state.outlet = side;
            else if (state.inlet == null) state.inlet = side;
        }
    }

    private static boolean open(FluidPipeSightRenderer.State state, Direction side) {
        return (state.connections & 1 << side.get3DDataValue()) != 0;
    }

    @Override public void submit(FluidPipeSightRenderer.State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        FluidPipeSightRenderer.draw(state, pose, collector);
    }
}
