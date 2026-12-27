package br.com.quantumindustries.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A log lying along the machine, and the boards cut from it, drawn with the pictures of their own blocks. Sizes are in sixteenths of a block. */
final class TimberStock {
    static final float LEFT = 5, WIDTH = 6, HEIGHT = 5, LENGTH = 5;
    /** Edges of the five boards. The gaps are the blades of the model. */
    static final float[][] BOARDS = { { 5, 5.5f }, { 6, 7 }, { 7.5f, 8.5f }, { 9, 10 }, { 10.5f, 11 } };
    private static final float BOARD_WIDTH = 1.9f, BOARD_HEIGHT = .75f;

    private Item kind = Items.AIR;
    private TextureAtlasSprite bark, rings, board;

    void set(ItemStack log, ItemStack planks) {
        if (kind == log.getItem()) return;
        kind = log.getItem();
        bark = picture(log, Direction.NORTH);
        rings = picture(log, Direction.UP);
        board = planks.isEmpty() ? bark : picture(planks, Direction.NORTH);
    }

    private static TextureAtlasSprite picture(ItemStack stack, Direction side) {
        if (!(stack.getItem() instanceof BlockItem item)) return null;
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(item.getBlock().defaultBlockState());
        var parts = new ArrayList<BlockStateModelPart>();
        model.collectParts(RandomSource.create(42), parts);
        for (var part : parts) for (var quad : part.getQuads(side)) return quad.materialInfo().sprite();
        return model.particleMaterial().sprite();
    }

    /** One log whose front is at the given depth. What has passed the blades is already in boards. */
    void submitCut(PoseStack pose, SubmitNodeCollector collector, int light, float y, float front, float blades) {
        if (bark == null || rings == null || board == null) return;
        TextureAtlasSprite side = bark, end = rings, cut = board;
        float back = front + LENGTH, split = Math.clamp(blades, front, back);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(side.atlasLocation()), (pass, out) -> {
            if (split < back) box(pass, out, light, LEFT, y, split, LEFT + WIDTH, y + HEIGHT, back, front, side, side, side, end);
            if (split > front) for (var edge : BOARDS)
                box(pass, out, light, edge[0], y, front, edge[1], y + HEIGHT, split, front,
                        edge[0] == LEFT ? side : cut, edge[1] == LEFT + WIDTH ? side : cut, side, end);
        });
    }

    /** A finished board, lying flat with its front at the given depth. */
    void submitBoard(PoseStack pose, SubmitNodeCollector collector, int light, float x, float y, float z) {
        if (board == null) return;
        var face = board;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(face.atlasLocation()), (pass, out) ->
                box(pass, out, light, x, y, z, x + BOARD_WIDTH, y + BOARD_HEIGHT, z + LENGTH, z, face, face, face, face));
    }

    /** The grain runs along the machine, and moves with the log. */
    private static void box(PoseStack.Pose pose, VertexConsumer out, int light, float x, float y, float z, float X, float Y, float Z, float front,
            TextureAtlasSprite west, TextureAtlasSprite east, TextureAtlasSprite flat, TextureAtlasSprite end) {
        float a = z - front, b = Z - front, high = Y - y, l = x - LEFT, r = X - LEFT;
        quad(pose, out, light, west, -1, 0, 0, x, Y, z, high, a, x, y, z, 0, a, x, y, Z, 0, b, x, Y, Z, high, b);
        quad(pose, out, light, east, 1, 0, 0, X, Y, Z, high, b, X, y, Z, 0, b, X, y, z, 0, a, X, Y, z, high, a);
        quad(pose, out, light, flat, 0, 1, 0, x, Y, z, l, a, x, Y, Z, l, b, X, Y, Z, r, b, X, Y, z, r, a);
        quad(pose, out, light, flat, 0, -1, 0, x, y, Z, l, b, x, y, z, l, a, X, y, z, r, a, X, y, Z, r, b);
        float scale = WIDTH / HEIGHT;
        quad(pose, out, light, end, 0, 0, -1, X, Y, z, r, 0, X, y, z, r, high * scale, x, y, z, l, high * scale, x, Y, z, l, 0);
        quad(pose, out, light, end, 0, 0, 1, x, Y, Z, l, 0, x, y, Z, l, high * scale, X, y, Z, r, high * scale, X, Y, Z, r, 0);
    }

    /** Four corners as x, y, z and their place on the picture, where the width of the log covers the whole picture. */
    private static void quad(PoseStack.Pose pose, VertexConsumer out, int light, TextureAtlasSprite sprite, float nx, float ny, float nz, float... corners) {
        for (int i = 0; i < corners.length; i += 5)
            out.addVertex(pose, corners[i] / 16, corners[i + 1] / 16, corners[i + 2] / 16).setColor(-1)
                    .setUv(sprite.getU(Math.clamp(corners[i + 3] / WIDTH, 0, 1)), sprite.getV(Math.clamp(corners[i + 4] / WIDTH, 0, 1)))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
