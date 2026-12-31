package br.com.quantumindustries.client.renderer;

import br.com.quantumindustries.block.FluidPipeBlock;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.FluidTransfer;
import br.com.quantumindustries.fluid.Biofuel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FluidPipeSightRenderer implements BlockEntityRenderer<FluidPipeBlockEntity, FluidPipeSightRenderer.State> {
    private static final int BIOFUEL_COLOR = 0xff9baf49;

    @SubscribeEvent
    public static void registerFluidModels(RegisterFluidModelsEvent event) {
        Material liquid = new Material(Identifier.fromNamespaceAndPath("quantumindustries", "block/pipe_fluid"));
        FluidTintSource tint = state -> BIOFUEL_COLOR;
        event.register(new FluidModel.Unbaked(liquid, liquid, null, tint), Biofuel.SOURCE, Biofuel.FLOWING);
    }
    private static final Identifier FLUID = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/pipe_fluid.png");
    private static final int[][] FACES = {{0,2,3,1}, {5,7,6,4}, {4,6,2,0}, {1,3,7,5}, {2,6,7,3}, {4,0,1,5}};
    private static final int[][] NORMALS = {{0,0,-1}, {0,0,1}, {-1,0,0}, {1,0,0}, {0,1,0}, {0,-1,0}};
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST,
            Direction.EAST, Direction.UP, Direction.DOWN};

    public static final class State extends BlockEntityRenderState {
        int amount, throughFlow, color, connections, reducers, pullMask, pushMask;
        boolean lava;
        Direction inlet, outlet;
        BlockPos position;
        float phase;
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
        boolean visible = ((FluidPipeBlock) block.getBlock()).hasWindow();
        state.amount = visible ? entity.storedFluid() : 0;
        var flow = visible ? entity.visualFlow() : null;
        var fluid = entity.tank().getResource(0);
        if (flow != null && (fluid.isEmpty() || flow.fluid().equals(fluid))) {
            fluid = flow.fluid();
            state.throughFlow = flow.amount();
            state.inlet = flow.inlet().orElse(null);
            state.outlet = flow.outlet().orElse(null);
        } else {
            state.throughFlow = 0;
            state.inlet = null;
            state.outlet = null;
        }
        state.lava = FluidTransfer.isLava(fluid);
        state.color = state.lava ? 0xffff8b24 : fluid.is(Fluids.WATER)
                ? 0xff4099ee : fluid.is(Biofuel.SOURCE.get()) ? BIOFUEL_COLOR : 0xff8fcfb9;
        state.position = entity.getBlockPos();
        state.phase = entity.getLevel() == null ? 0 : (entity.getLevel().getGameTime() % 20 + partial) / 20f;
        state.connections = 0;
        state.reducers = 0;
        state.pullMask = 0;
        state.pushMask = 0;
        for (Direction direction : Direction.values()) {
            var end = FluidPipeBlock.end(block, direction);
            int bit = 1 << direction.get3DDataValue();
            if (end != FluidPipeBlock.End.CLOSED) {
                state.connections |= bit;
                var mode = entity.connectionMode(direction);
                if (mode == br.com.quantumindustries.logistics.ConnectionMode.PULL) state.pullMask |= bit;
                else if (mode == br.com.quantumindustries.logistics.ConnectionMode.PUSH) state.pushMask |= bit;
            }
            if (end == FluidPipeBlock.End.REDUCED) state.reducers |= bit;
        }
        if ((state.connections & bit(state.inlet)) == 0) state.inlet = null;
        if ((state.connections & bit(state.outlet)) == 0) state.outlet = null;
        if (state.inlet == null && state.outlet == null) state.throughFlow = 0;
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        draw(state, pose, collector);
        if (state.pullMask != 0 || state.pushMask != 0) drawModeBands(state, pose, collector);
    }

    /** Subtle collar ring showing explicit PULL (cyan) or PUSH (amber) pipe faces. */
    private static void drawModeBands(State state, PoseStack pose, SubmitNodeCollector collector) {
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(FLUID), (transform, out) -> {
            for (Direction dir : Direction.values()) {
                int mask = bit(dir);
                boolean pull = (state.pullMask & mask) != 0;
                boolean push = (state.pushMask & mask) != 0;
                if (!pull && !push) continue;
                int tint = pull ? 0xff4bd4ff : 0xffe8963a;
                float lo = .29f, hi = .71f, t0 = .02f, t1 = .09f;
                switch (dir) {
                    case WEST -> box(transform, out, tint, light, t0, lo, lo, t1, hi, hi, 0, null, null);
                    case EAST -> box(transform, out, tint, light, 1 - t1, lo, lo, 1 - t0, hi, hi, 0, null, null);
                    case NORTH -> box(transform, out, tint, light, lo, lo, t0, hi, hi, t1, 0, null, null);
                    case SOUTH -> box(transform, out, tint, light, lo, lo, 1 - t1, hi, hi, 1 - t0, 0, null, null);
                    case DOWN -> box(transform, out, tint, light, lo, t0, lo, hi, t1, hi, 0, null, null);
                    case UP -> box(transform, out, tint, light, lo, 1 - t1, lo, hi, 1 - t0, hi, 0, null, null);
                }
            }
        });
    }

    /** The contents of one pipe. The steam duct uses it too. */
    static void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
        if (state.amount <= 0 && state.throughFlow <= 0) return;
        float low = .36f, high = .64f;
        float bottom = state.amount > 0 ? low : .38f;
        float h = low + .02f + (high - low - .02f) * state.amount / FluidPipeBlockEntity.CAPACITY;
        if (state.throughFlow > 0) h = Math.max(h, .52f + .10f * Math.min(1f, state.throughFlow / (float) FluidPipeBlockEntity.MAX_RATE));
        float top = h;
        int light = state.lava ? 0xf000f0 : state.lightCoords;
        int arms = state.amount <= 0 ? bit(state.inlet) | bit(state.outlet) : state.connections;
        if (state.inlet != Direction.UP && state.outlet != Direction.UP && state.amount < FluidPipeBlockEntity.CAPACITY) {
            arms &= ~bit(Direction.UP);
        }
        int openFaces = arms;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(FLUID), (transform, out) -> {
            Direction centerFlow = state.outlet != null ? state.outlet
                    : state.inlet == null ? null : state.inlet.getOpposite();
            box(transform, out, state.color, light, low, bottom, low, high, top, high, openFaces, state, centerFlow);
            for (Direction dir : Direction.values()) {
                if ((openFaces & bit(dir)) == 0) continue;
                float end = (state.reducers & bit(dir)) == 0 ? 0 : .19f;
                int innerFace = bit(dir.getOpposite());
                Direction flow = dir == state.outlet ? dir : dir == state.inlet ? dir.getOpposite() : null;
                switch (dir) {
                    case WEST -> box(transform, out, state.color, light, end, bottom, low, low, top, high, innerFace, state, flow);
                    case EAST -> box(transform, out, state.color, light, high, bottom, low, 1 - end, top, high, innerFace, state, flow);
                    case NORTH -> box(transform, out, state.color, light, low, bottom, end, high, top, low, innerFace, state, flow);
                    case SOUTH -> box(transform, out, state.color, light, low, bottom, high, high, top, 1 - end, innerFace, state, flow);
                    case DOWN -> box(transform, out, state.color, light, low, 0, low, high, bottom, high, innerFace, state, flow);
                    case UP -> box(transform, out, state.color, light, low, top, low, high, 1, high, innerFace, state, flow);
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
                .998f, height, .998f, 0, null, null);
    }

    /** Same surface and bounds in the world and in the GUI's off-screen render pass. */
    record LiquidBox(float x0, float y0, float z0, float x1, float y1, float z1, int tint) {
        private net.minecraft.client.renderer.rendertype.RenderType layer() {
            return (tint >>> 24) == 255 ? RenderTypes.entityCutout(FLUID) : RenderTypes.entityTranslucent(FLUID);
        }

        private void draw(PoseStack.Pose pose, VertexConsumer out, int light) {
            box(pose, out, tint, light, x0, y0, z0, x1, y1, z1, 0, null, null);
        }

        void submit(PoseStack pose, SubmitNodeCollector collector, int light) {
            collector.submitCustomGeometry(pose, layer(), (transform, out) -> draw(transform, out, light));
        }

        void preview(PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers) {
            draw(pose.last(), buffers.getBuffer(layer()), 0xF000F0);
        }
    }

    private static int bit(Direction direction) {
        return direction == null ? 0 : 1 << direction.get3DDataValue();
    }

    private static void box(PoseStack.Pose pose, VertexConsumer out, int color, int light,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            int hidden, State state, Direction flow) {
        for (int face = 0; face < FACES.length; face++) {
            if ((hidden & bit(SIDES[face])) != 0) continue;
            int[] normal = NORMALS[face];
            // Behind glass every face takes the light from above, or the sides turn too dark to read.
            int[] shade = state == null ? normal : NORMALS[4];
            for (int vertex = 0; vertex < 4; vertex++) {
                int corner = FACES[face][vertex];
                float x = (corner & 1) == 0 ? x0 : x1;
                float y = (corner & 2) == 0 ? y0 : y1;
                float z = (corner & 4) == 0 ? z0 : z1;
                out.addVertex(pose, x, y, z)
                        .setColor(flow == null ? color : flowColor(state, flow, x, y, z))
                        // Inside a pipe the texture keeps one scale, instead of stretching over each face.
                        .setUv(state == null ? vertex >= 2 ? 1 : 0 : normal[0] == 0 ? x : z,
                                state == null ? vertex == 0 || vertex == 3 ? 1 : 0 : normal[1] == 0 ? 1 - y : z)
                        .setOverlay(655360).setLight(light).setNormal(pose, shade[0], shade[1], shade[2]);
            }
        }
    }

    private static int flowColor(State state, Direction flow, float x, float y, float z) {
        float distance = ((state.position.getX() & 1) + x) * flow.getStepX()
                + ((state.position.getY() & 1) + y) * flow.getStepY()
                + ((state.position.getZ() & 1) + z) * flow.getStepZ();
        float brightness = .86f + .14f * (float) Math.cos((distance * .5f - state.phase) * Math.TAU);
        int red = (int) ((state.color >> 16 & 255) * brightness);
        int green = (int) ((state.color >> 8 & 255) * brightness);
        int blue = (int) ((state.color & 255) * brightness);
        return 0xff000000 | red << 16 | green << 8 | blue;
    }
}
