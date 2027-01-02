package br.com.quantumindustries.client.render;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.equipment.ArmorType;
import org.joml.Vector3f;

/** Boxes of one industrial suit, grouped by armor piece and player joint. tools/industrial-suits.py writes the file. */
final class IndustrialSuitModel {
    private static final int FULL_LIGHT = 0xF000F0;

    enum Joint {
        HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG;

        ModelPart of(PlayerModel model) {
            return switch (this) {
                case HEAD -> model.head;
                case BODY -> model.body;
                case RIGHT_ARM -> model.rightArm;
                case LEFT_ARM -> model.leftArm;
                case RIGHT_LEG -> model.rightLeg;
                case LEFT_LEG -> model.leftLeg;
            };
        }

        /** Slim arms are three pixels wide instead of four, measured from the shoulder. */
        float fit(float x, boolean slim) {
            if (!slim || this != RIGHT_ARM && this != LEFT_ARM) return x;
            float shoulder = this == RIGHT_ARM ? 1 : -1;
            return shoulder + (x - shoulder) * .75f;
        }
    }

    private enum Side {
        WEST(-1, 0, 0), NORTH(0, 0, -1), EAST(1, 0, 0), SOUTH(0, 0, 1), UP(0, -1, 0), DOWN(0, 1, 0);

        final Vector3f normal;
        Side(float x, float y, float z) { normal = new Vector3f(x, y, z); }

        /** Top left, bottom left, bottom right and top right of the texture, seen from outside. */
        Vector3f[] corners(Vector3f a, Vector3f b) {
            return switch (this) {
                case WEST -> ring(a.x, a.y, b.z, a.x, b.y, b.z, a.x, b.y, a.z, a.x, a.y, a.z);
                case NORTH -> ring(a.x, a.y, a.z, a.x, b.y, a.z, b.x, b.y, a.z, b.x, a.y, a.z);
                case EAST -> ring(b.x, a.y, a.z, b.x, b.y, a.z, b.x, b.y, b.z, b.x, a.y, b.z);
                case SOUTH -> ring(b.x, a.y, b.z, b.x, b.y, b.z, a.x, b.y, b.z, a.x, a.y, b.z);
                case UP -> ring(a.x, a.y, b.z, a.x, a.y, a.z, b.x, a.y, a.z, b.x, a.y, b.z);
                case DOWN -> ring(a.x, b.y, a.z, a.x, b.y, b.z, b.x, b.y, b.z, b.x, b.y, a.z);
            };
        }
        private static Vector3f[] ring(float... v) {
            var out = new Vector3f[4];
            for (int i = 0; i < 4; i++) out[i] = new Vector3f(v[i * 3], v[i * 3 + 1], v[i * 3 + 2]).div(16);
            return out;
        }
    }

    private record Quad(Vector3f[] corners, float[] u, float[] v, Vector3f normal, boolean glow) {}

    private final Identifier texture;
    private final Map<ArmorType, Map<Joint, List<Quad>>> pieces = new EnumMap<>(ArmorType.class);

    private IndustrialSuitModel(Identifier texture) { this.texture = texture; }

    static IndustrialSuitModel load(ResourceManager resources, Kind kind, boolean slim) throws IOException {
        var model = new IndustrialSuitModel(id("textures/entity/equipment/" + kind.id + "_suit.png"));
        try (var in = resources.openAsReader(id("suits/" + kind.id + ".json"))) {
            var root = JsonParser.parseReader(in).getAsJsonObject();
            float size = root.get("texture_size").getAsFloat();
            for (var element : root.getAsJsonArray("boxes")) {
                var box = element.getAsJsonObject();
                var piece = ArmorType.valueOf(box.get("piece").getAsString().toUpperCase(Locale.ROOT));
                var joint = Joint.valueOf(box.get("joint").getAsString().toUpperCase(Locale.ROOT));
                var a = corner(box.getAsJsonArray("from"), joint, slim);
                var b = corner(box.getAsJsonArray("to"), joint, slim);
                var uv = box.getAsJsonArray("uv");
                var quads = model.pieces.computeIfAbsent(piece, k -> new EnumMap<>(Joint.class))
                        .computeIfAbsent(joint, k -> new ArrayList<>());
                for (var side : Side.values()) {
                    var area = uv.get(side.ordinal()).getAsJsonArray();
                    float u0 = area.get(0).getAsFloat() / size, v0 = area.get(1).getAsFloat() / size;
                    float u1 = u0 + area.get(2).getAsFloat() / size, v1 = v0 + area.get(3).getAsFloat() / size;
                    quads.add(new Quad(side.corners(a, b), new float[] {u0, u0, u1, u1}, new float[] {v0, v1, v1, v0},
                            box.has("glow") ? Side.UP.normal : side.normal, box.has("glow")));
                }
            }
        }
        return model;
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, path); }

    private static Vector3f corner(JsonArray at, Joint joint, boolean slim) {
        return new Vector3f(joint.fit(at.get(0).getAsFloat(), slim), at.get(1).getAsFloat(), at.get(2).getAsFloat());
    }

    void submit(ArmorType piece, PlayerModel player, PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        for (var joint : Joint.values()) submit(piece, joint, joint.of(player), pose, out, light, overlay);
    }

    void submit(ArmorType piece, Joint joint, ModelPart part, PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        var quads = pieces.getOrDefault(piece, Map.of()).get(joint);
        if (quads == null) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (matrix, to) -> {
            for (var quad : quads) for (int i = 0; i < 4; i++) {
                var p = quad.corners[i];
                to.addVertex(matrix, p.x, p.y, p.z).setColor(-1).setUv(quad.u[i], quad.v[i]).setOverlay(overlay)
                        .setLight(quad.glow ? FULL_LIGHT : light).setNormal(matrix, quad.normal.x, quad.normal.y, quad.normal.z);
            }
        });
        pose.popPose();
    }
}
