package br.com.quantumindustries.client.render;

import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Solid bars, or heaps of powder, lying in a machine. The colour comes from the picture of the item. */
final class MetalStock {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/metal_stock.png");
    private static final int EMBER = 0xffffa63a;

    private TextureAtlasSprite sprite;
    private int color, count;
    private boolean bar;

    void clear() { count = 0; }

    void set(ItemStack stack, ItemStackRenderState icon, int shown) {
        count = 0;
        var material = stack.isEmpty() || icon.isEmpty() ? null : icon.pickParticleMaterial(RandomSource.create(42));
        if (material == null) return;
        count = shown;
        if (sprite == material.sprite()) return;
        // Metals of a mod often have only their own tag, as in c:ingots/tin.
        bar = stack.tags().anyMatch(tag -> tag.location().getPath().startsWith("ingots/"));
        sprite = material.sprite();
        color = color(sprite);
    }

    int count() { return count; }

    /** Average of the lighter half of the picture, which leaves its dark outline out. */
    private static int color(TextureAtlasSprite sprite) {
        var image = sprite.contents().getOriginalImage();
        int size = Math.min(sprite.contents().width(), sprite.contents().height());
        long light = 0, solid = 0;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int pixel = image.getPixel(x, y);
            if (ARGB.alpha(pixel) < 128) continue;
            light += brightness(pixel);
            solid++;
        }
        long red = 0, green = 0, blue = 0, used = 0;
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int pixel = image.getPixel(x, y);
            if (ARGB.alpha(pixel) < 128 || brightness(pixel) * solid < light) continue;
            red += ARGB.red(pixel);
            green += ARGB.green(pixel);
            blue += ARGB.blue(pixel);
            used++;
        }
        return used == 0 ? -1 : ARGB.color((int) (red / used), (int) (green / used), (int) (blue / used));
    }

    private static int brightness(int pixel) { return ARGB.red(pixel) + ARGB.green(pixel) + ARGB.blue(pixel); }

    /** Centre of the underside, in sixteenths of a block. Heat goes from 0 to 1. */
    void submit(PoseStack pose, SubmitNodeCollector collector, int light, float x, float y, float z, float turn, float heat) {
        var bone = QksModelCache.get("metal_stock").bone(bar ? "bar" : "heap");
        int tint = ARGB.srgbLerp(.7f * heat, color, EMBER);
        pose.pushPose();
        pose.translate(x / 16, y / 16, z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.translate(-.5f, 0, -.5f);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE),
                (pass, out) -> QksCompiledModel.submitBone(bone, pass, out, light, tint));
        pose.popPose();
    }
}
