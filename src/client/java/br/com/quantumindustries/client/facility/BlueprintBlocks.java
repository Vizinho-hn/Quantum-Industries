package br.com.quantumindustries.client.facility;

import com.mojang.blaze3d.vertex.QuadInstance;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Shared by the desk model and one projected part. Never keep a level, facility or position. */
final class BlueprintBlocks {
    private BlueprintBlocks() {}
    private static final Map<BlockState, List<BakedQuad>> GEOMETRY = new HashMap<>();
    private static BlockStateModelSet models;

    static BlockStateModelSet resources() {
        var current = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (models != current) {
            GEOMETRY.clear();
            models = current;
        }
        return current;
    }

    static List<BakedQuad> get(BlockState state) {
        resources();
        return GEOMETRY.computeIfAbsent(state, BlueprintBlocks::bake);
    }

    static QuadInstance light(int color) {
        var light = new QuadInstance();
        light.setColor(color);
        light.setLightCoords(0xf000f0);
        light.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        return light;
    }

    private static List<BakedQuad> bake(BlockState state) {
        var parts = new ArrayList<BlockStateModelPart>();
        models.get(state).collectParts(RandomSource.create(42L), parts);
        var faces = new ArrayList<BakedQuad>();
        for (var part : parts) {
            faces.addAll(part.getQuads(null));
            for (var dir : Direction.values()) faces.addAll(part.getQuads(dir));
        }
        return List.copyOf(faces);
    }
}
