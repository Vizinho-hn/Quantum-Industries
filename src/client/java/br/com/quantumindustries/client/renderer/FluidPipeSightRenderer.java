package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.FluidPipeBlock;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.FluidTransfer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FluidPipeSightRenderer implements BlockEntityRenderer<FluidPipeBlockEntity, FluidPipeSightRenderer.State> {
    private static final Identifier FLUID = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/pipe_fluid.png");
    private static final int[][] FACES = {{0,1,3,2}, {5,4,6,7}, {4,0,2,6}, {1,5,7,3}, {2,3,7,6}, {4,5,1,0}};
    private static final int[][] NORMALS = {{0,0,-1}, {0,0,1}, {-1,0,0}, {1,0,0}, {0,1,0}, {0,-1,0}};

    public static final class State extends BlockEntityRenderState {
        int amount, color, connections, reducers;
        boolean lava;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.FLUID_PIPE_ENTITY.get(), context -> new FluidPipeSightRenderer());
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(FluidPipeBlockEntity entity, State state, float partial, Vec3 camera,
                                             ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        var block = entity.getBlockState();
        state.amount = ((FluidPipeBlock) block.getBlock()).hasWindow() ? entity.storedFluid() : 0;
        var fluid = entity.tank().getResource(0);
        state.lava = FluidTransfer.isLava(fluid);
        state.color = state.lava ? 0xffff8b24 : fluid.is(net.minecraft.world.level.material.Fluids.WATER)
                ? 0xff4099ee : 0xff8fcfb9;
        state.connections = 0;
        state.reducers = 0;
        for (Direction direction : Direction.values()) {
            var end = FluidPipeBlock.end(block, direction);
            int bit = 1 << direction.get3DDataValue();
            if (end != FluidPipeBlock.End.CLOSED) state.connections |= bit;
            if (end == FluidPipeBlock.End.REDUCED) state.reducers |= bit;
        }
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.amount <= 0) return;
        float h = .36f + .24f * state.amount / FluidPipeBlockEntity.CAPACITY;
        int light = state.lava ? 0xf000f0 : state.lightCoords;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(FLUID), (transform, out) -> {
            box(transform, out, state.color, light, .37f, .34f, .37f, .63f, h, .63f);
            for (Direction dir : Direction.values()) {
                int bit = 1 << dir.get3DDataValue();
                if ((state.connections & bit) == 0) continue;
                float end = (state.reducers & bit) == 0 ? .01f : .18f;
                switch (dir) {
                    case WEST -> box(transform, out, state.color, light, end, .34f, .39f, .37f, h, .61f);
                    case EAST -> box(transform, out, state.color, light, .63f, .34f, .39f, 1 - end, h, .61f);
                    case NORTH -> box(transform, out, state.color, light, .39f, .34f, end, .61f, h, .37f);
                    case SOUTH -> box(transform, out, state.color, light, .39f, .34f, .63f, .61f, h, 1 - end);
                    case DOWN -> box(transform, out, state.color, light, .4f, .01f, .4f, .6f, .34f, .6f);
                    case UP -> box(transform, out, state.color, light, .4f, h, .4f, .6f, .99f, .6f);
                }
            }
        });
    }

    public static void previewLiquid(PoseStack.Pose pose, net.minecraft.client.renderer.MultiBufferSource buffers,
            net.minecraft.world.level.block.state.BlockState state) {
        boolean lava = state.is(net.minecraft.world.level.block.Blocks.LAVA);
        var consumer = buffers.getBuffer(lava ? RenderTypes.entityCutout(FLUID) : RenderTypes.entityTranslucent(FLUID));
        float height = state.getFluidState().getOwnHeight();
        box(pose, consumer, lava ? 0xFFFF812B : 0xB0439CF0, 0xF000F0, .002f, .002f, .002f,
                .998f, height, .998f);
    }

    private static void box(PoseStack.Pose pose, VertexConsumer out, int color, int light,
                            float x0, float y0, float z0, float x1, float y1, float z1) {
        for (int face = 0; face < FACES.length; face++) {
            int[] normal = NORMALS[face];
            for (int vertex = 0; vertex < 4; vertex++) {
                int corner = FACES[face][vertex];
                out.addVertex(pose, (corner & 1) == 0 ? x0 : x1, (corner & 2) == 0 ? y0 : y1,
                                   (corner & 4) == 0 ? z0 : z1)
                        .setColor(color).setUv(vertex == 1 || vertex == 2 ? 1 : 0, vertex < 2 ? 1 : 0)
                        .setOverlay(655360).setLight(light).setNormal(pose, normal[0], normal[1], normal[2]);
            }
        }
    }
}
