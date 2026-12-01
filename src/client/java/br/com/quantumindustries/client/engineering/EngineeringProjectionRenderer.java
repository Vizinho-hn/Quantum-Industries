package br.com.quantumindustries.client.engineering;

import br.com.quantumindustries.client.codex.CodexMachinePreviewRenderer;
import br.com.quantumindustries.client.inspection.MechanicalOverlayRenderer;
import br.com.quantumindustries.engineering.EngineeringBlueprintItem;
import br.com.quantumindustries.engineering.EngineeringCatalog;
import br.com.quantumindustries.engineering.EngineeringProjection;
import com.mojang.blaze3d.vertex.QuadInstance;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class EngineeringProjectionRenderer {
    private static List<Cell> cells = List.of();
    private static ClientLevel world;
    private static BlockPos origin;
    private static java.util.UUID project;
    private static final HashMap<BlockState, List<BakedQuad>> MODELS = new HashMap<>();
    private static Object lastModels;
    private EngineeringProjectionRenderer() {}

    public static void install() { EngineeringProjection.setClientReceiver(EngineeringProjectionRenderer::receive); }

    private static void receive(EngineeringProjection request) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().identifier().equals(request.dimension())) return;
        world = level;
        origin = request.origin();
        project = request.project();
        cells = request.elements().stream().flatMap(element -> EngineeringCatalog.resolve(element)
                .stream().map(state -> new Cell(request.position(element.position()), EngineeringCatalog.rotate(state, request.rotation())))).toList();
    }

    @SubscribeEvent
    public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        cells = List.of();
        world = null;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        var game = Minecraft.getInstance();
        var level = game.level;
        if (world != level) {
            world = null;
            cells = List.of();
        }
        if (level == null || game.player == null || game.options.hideGui || cells.isEmpty()
                || !origin.closerThan(game.player.blockPosition(), 64)
                || !(EngineeringBlueprintItem.represents(game.player.getMainHandItem(), project)
                || EngineeringBlueprintItem.represents(game.player.getOffhandItem(), project))) return;
        var modelSet = game.getModelManager().getBlockStateModelSet();
        if (lastModels != modelSet) {
            MODELS.clear();
            lastModels = modelSet;
        }
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        var pose = event.getPoseStack();
        var buffers = game.renderBuffers().bufferSource();
        RenderType translucent = RenderTypes.translucentMovingBlock();
        var lines = RenderTypes.lines();
        var instance = new QuadInstance();
        instance.setLightCoords(0xF000F0);
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        pose.pushPose();
        pose.translate(-camera.x(), -camera.y(), -camera.z());
        for (var cell : cells) {
            var pos = cell.pos();
            if (!level.hasChunkAt(pos) || !pos.closerThan(game.player.blockPosition(), 48)) continue;
            var actual = level.getBlockState(pos);
            var status = EngineeringProjection.compare(cell.state(), actual, !actual.getCollisionShape(level, pos).isEmpty());
            int color = switch (status) {
                case MATCHING -> 0x63D486;
                case MISSING -> 0x73DBF5;
                case WRONG_BLOCK -> 0xF56B72;
                case WRONG_ORIENTATION -> 0xF6C15B;
                case OBSTRUCTED -> 0xCA81F2;
            };
            float edge = .025f;
            MechanicalOverlayRenderer.drawBox(buffers.getBuffer(lines), pose.last(), pos.getX() - edge,
                    pos.getY() - edge, pos.getZ() - edge, pos.getX() + 1 + edge, pos.getY() + 1 + edge,
                    pos.getZ() + 1 + edge, color >> 16, color >> 8 & 255, color & 255, 215);
            if (status != EngineeringProjection.Match.MISSING) continue;
            pose.pushPose();
            pose.translate(pos.getX(), pos.getY(), pos.getZ());
            instance.setColor(0x6273DBF5);
            if (br.com.quantumindustries.engineering.EngineeringCatalog.liquid(cell.state())) {
                br.com.quantumindustries.client.renderer.FluidPipeSightRenderer.previewLiquid(pose.last(), buffers, cell.state());
            } else if (!CodexMachinePreviewRenderer.submitVirtualMachine(cell.state(), pose, buffers, 0, 0x6273DBF5)) {
                var quads = MODELS.computeIfAbsent(cell.state(), state -> {
                    var parts = new ArrayList<BlockStateModelPart>();
                    modelSet.get(state).collectParts(RandomSource.create(42), parts);
                    var baked = new ArrayList<BakedQuad>();
                    for (var part : parts) {
                        baked.addAll(part.getQuads(null));
                        for (var direction : Direction.values()) baked.addAll(part.getQuads(direction));
                    }
                    return List.copyOf(baked);
                });
                for (var quad : quads) buffers.getBuffer(translucent).putBakedQuad(pose.last(), quad, instance);
            }
            pose.popPose();
        }
        pose.popPose();
        buffers.endBatch();
    }

    private record Cell(BlockPos pos, BlockState state) {}
}
