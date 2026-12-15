package br.com.quantumindustries.thermal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * Guards the Thermal Generator resources against the failure modes that a
 * compile-only build cannot see: malformed model UVs, missing variants,
 * wrong atlas size or absent localisation keys.
 */
public final class ThermalGeneratorAssetCheck {
    private static final Path ASSETS = Path.of("src/main/resources/assets/quantumindustries");
    private static final Path IDLE = ASSETS.resolve("models/block/thermal_generator.json");
    private static final Path ACTIVE = ASSETS.resolve("models/block/thermal_generator_active.json");
    private static final Path BLOCKBENCH = Path.of("design/thermal_generator.bbmodel");
    private static final String[] FACES = {"north", "south", "east", "west", "up", "down"};
    private static final int ELEMENTS = 50;

    private ThermalGeneratorAssetCheck() {}

    public static void main(String[] args) throws Exception {
        model(IDLE, "quantumindustries:block/thermal_generator");
        model(ACTIVE, "quantumindustries:block/thermal_generator_active");
        blockbench();
        textures();
        blockstate();
        item();
        localisation();
        System.out.println("Thermal generator assets: model, blockbench, textures, blockstate and language passed");
    }

    private static void model(Path path, String atlas) throws Exception {
        JsonObject model = json(path);
        check("minecraft:block/block".equals(string(model, "parent")), path + ": parent");
        JsonObject textures = object(model, "textures");
        check(atlas.equals(string(textures, "atlas")), path + ": atlas texture");
        check(atlas.equals(string(textures, "particle")), path + ": particle texture");
        JsonArray elements = array(model, "elements");
        check(elements.size() == ELEMENTS, path + ": expected " + ELEMENTS + " elements");
        for (JsonElement element : elements) {
            JsonObject cube = element.getAsJsonObject();
            coordinates(cube, "from", 0, 16, path);
            coordinates(cube, "to", 0, 16, path);
            JsonObject faces = object(cube, "faces");
            for (String face : FACES) {
                JsonObject side = object(faces, face);
                check("#atlas".equals(string(side, "texture")), path + ": face texture " + face);
                JsonArray uv = array(side, "uv");
                check(uv.size() == 4, path + ": face " + face + " must have 4 UV values, found " + uv.size());
                for (JsonElement value : uv) {
                    double v = value.getAsDouble();
                    check(v >= 0 && v <= 16, path + ": UV outside 0..16: " + v);
                }
            }
        }
    }

    private static void blockbench() throws Exception {
        JsonObject model = json(BLOCKBENCH);
        JsonObject resolution = object(model, "resolution");
        check(resolution.get("width").getAsInt() == 64 && resolution.get("height").getAsInt() == 64,
                BLOCKBENCH + ": resolution");
        JsonArray elements = array(model, "elements");
        check(elements.size() == ELEMENTS, BLOCKBENCH + ": expected " + ELEMENTS + " elements");
        for (JsonElement element : elements) {
            JsonObject cube = element.getAsJsonObject();
            check("cube".equals(string(cube, "type")), BLOCKBENCH + ": cube type");
            coordinates(cube, "from", 0, 16, BLOCKBENCH);
            coordinates(cube, "to", 0, 16, BLOCKBENCH);
            JsonObject faces = object(cube, "faces");
            for (String face : FACES) {
                JsonObject side = object(faces, face);
                JsonArray uv = array(side, "uv");
                check(uv.size() == 4, BLOCKBENCH + ": face " + face + " must have 4 UV values");
                for (JsonElement value : uv) {
                    double v = value.getAsDouble();
                    check(v >= 0 && v <= 64, BLOCKBENCH + ": UV outside 0..64: " + v);
                }
            }
        }
    }

    private static void textures() throws Exception {
        for (String name : new String[]{"thermal_generator.png", "thermal_generator_active.png"}) {
            Path path = ASSETS.resolve("textures/block/" + name);
            check(Files.isRegularFile(path), "missing texture " + path);
            BufferedImage image = ImageIO.read(path.toFile());
            boolean active = name.endsWith("_active.png");
            check(image != null && image.getWidth() == 64 && image.getHeight() == (active ? 512 : 64),
                    path + ": expected 64x64 per frame");
            Path metadata = path.resolveSibling(name + ".mcmeta");
            check(active == Files.isRegularFile(metadata), path + ": only the running variant should animate");
            if (active) {
                check(object(json(metadata), "animation").get("frametime").getAsInt() == 2, path + ": frame timing");
                boolean changes = false;
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++)
                    changes |= image.getRGB(x, y) != image.getRGB(x, y + 64);
                check(changes, path + ": repeated static texture");
            }
        }
    }

    private static void blockstate() throws Exception {
        JsonObject state = json(ASSETS.resolve("blockstates/thermal_generator.json"));
        JsonObject variants = object(state, "variants");
        for (String facing : new String[]{"north", "east", "south", "west"}) {
            for (String lit : new String[]{"true", "false"}) {
                String key = "facing=" + facing + ",lit=" + lit;
                JsonObject variant = object(variants, key);
                String expected = "quantumindustries:block/thermal_generator" + ("true".equals(lit) ? "_active" : "");
                check(expected.equals(string(variant, "model")), "blockstate " + key + ": model");
            }
        }
        check(variants.size() == 8, "blockstate must expose exactly 8 variants");
    }

    private static void item() throws Exception {
        JsonObject item = json(ASSETS.resolve("items/thermal_generator.json"));
        JsonObject model = object(item, "model");
        check("minecraft:model".equals(string(model, "type")), "item model type");
        check("quantumindustries:block/thermal_generator".equals(string(model, "model")), "item must use the idle model");
    }

    private static void localisation() throws Exception {
        Set<String> required = Set.of(
                "block.quantumindustries.thermal_generator",
                "gui.quantumindustries.qui.thermal.mode_auto",
                "gui.quantumindustries.qui.thermal.mode_coal",
                "gui.quantumindustries.qui.thermal.mode_lava",
                "gui.quantumindustries.qui.thermal.mode",
                "gui.quantumindustries.qui.thermal.status",
                "gui.quantumindustries.qui.thermal.reserve",
                "gui.quantumindustries.qui.thermal.info",
                "gui.quantumindustries.qui.thermal.autonomy",
                "gui.quantumindustries.qui.thermal.runtime_short",
                "gui.quantumindustries.qui.thermal.dissipation",
                "gui.quantumindustries.qui.thermal.active",
                "gui.quantumindustries.qui.thermal.ratio",
                "gui.quantumindustries.qui.coal_fuel",
                "gui.quantumindustries.qui.lava_fuel",
                "gui.quantumindustries.qui.thermal.thermal_energy",
                "gui.quantumindustries.qui.thermal.conversion",
                "gui.quantumindustries.qui.thermal.mode_desc",
                "gui.quantumindustries.qui.thermal.residual",
                "gui.quantumindustries.qui.thermal.idle",
                "gui.quantumindustries.qui.thermal.heating",
                "gui.quantumindustries.qui.thermal.recovery",
                "gui.quantumindustries.qui.thermal.burn",
                "gui.quantumindustries.qui.thermal.category_line",
                "gui.quantumindustries.qui.thermal.size_line",
                "gui.quantumindustries.qui.thermal.authoritative",
                "gui.quantumindustries.qui.thermal.residual_hint",
                "gui.quantumindustries.qui.thermal.full_hint",
                "gui.quantumindustries.qui.thermal.no_history",
                "gui.quantumindustries.qui.thermal.graph",
                "gui.quantumindustries.qui.thermal.export",
                "gui.quantumindustries.qui.thermal.heat_input",
                "gui.quantumindustries.qui.thermal.window_6",
                "gui.quantumindustries.qui.thermal.window_12",
                "gui.quantumindustries.qui.thermal.window_60",
                "gui.quantumindustries.qui.thermal.active_mode",
                "gui.quantumindustries.qui.thermal.source.coal",
                "gui.quantumindustries.qui.thermal.source.lava",
                "gui.quantumindustries.qui.thermal.source.hybrid",
                "gui.quantumindustries.qui.thermal.source.residual",
                "gui.quantumindustries.qui.thermal.source.none",
                "jei.quantumindustries.thermal.profile.coal",
                "jei.quantumindustries.thermal.profile.lava",
                "jei.quantumindustries.thermal.heat_profile",
                "jei.quantumindustries.thermal.conversion_profile",
                "jei.quantumindustries.thermal.bucket",
                "message.quantumindustries.thermal_generator.status",
                "guidebook.quantumindustries.thermal_generator.title",
                "guidebook.quantumindustries.thermal_generator.subtitle",
                "guidebook.quantumindustries.thermal_generator.paragraph_0",
                "guidebook.quantumindustries.thermal_generator.paragraph_1",
                "guidebook.quantumindustries.thermal_generator.operation");
        Set<String> keys = new HashSet<>();
        for (String file : new String[]{"pt_br.json", "en_us.json"}) {
            JsonObject lang = json(ASSETS.resolve("lang/" + file));
            for (String key : required) {
                JsonElement value = lang.get(key);
                check(value != null && !value.getAsString().isBlank(), file + ": missing key " + key);
                keys.add(file + ":" + key);
            }
        }
        check(keys.size() == required.size() * 2, "localisation parity");
    }

    private static JsonObject json(Path path) throws Exception {
        check(Files.isRegularFile(path), "missing file " + path);
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static void coordinates(JsonObject cube, String key, double min, double max, Path path) {
        JsonArray values = array(cube, key);
        check(values.size() == 3, path + ": " + key + " must have 3 coordinates");
        for (JsonElement value : values) {
            double v = value.getAsDouble();
            check(v >= min && v <= max, path + ": " + key + " outside " + min + ".." + max + ": " + v);
        }
    }

    private static JsonObject object(JsonObject parent, String key) {
        check(parent.has(key) && parent.get(key).isJsonObject(), "missing object " + key);
        return parent.getAsJsonObject(key);
    }

    private static JsonArray array(JsonObject parent, String key) {
        check(parent.has(key) && parent.get(key).isJsonArray(), "missing array " + key);
        return parent.getAsJsonArray(key);
    }

    private static String string(JsonObject parent, String key) {
        check(parent.has(key) && parent.get(key).isJsonPrimitive(), "missing string " + key);
        return parent.get(key).getAsString();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
