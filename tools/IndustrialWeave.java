import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Generates high-resolution 256x256 skins, 128x128 relief heightmaps, 256x256 beveled 3D pack textures,
 * glow layers, and 256x128 vanilla armor fallbacks for Scuba (F), Hazmat (G), and Exoskeleton (B).
 * Mirrors the exact pipeline of tools/NanoWeave.java. Run with: java tools/IndustrialWeave.java
 */
public final class IndustrialWeave {
    private static final String DIR = "src/main/resources/assets/quantumindustries/textures/entity/equipment/";
    private static final int CELL = 2;

    private record Palette(String id, int inner, int plate, int accent, int trim, int visor, int glow, int leather) {}

    private static final Palette SCUBA = new Palette(
            "scuba",
            0x27402c, // dark mossy wetsuit fabric
            0x3c6343, // wetsuit canvas plates
            0xb86c42, // copper helmet & tanks
            0xd4a44a, // brass porthole bezel & collar
            0x5aaec9, // porthole blue glass
            0xe0483e, // red LED on pack
            0x5c3c26  // brown leather gloves/boots
    );

    private static final Palette HAZMAT = new Palette(
            "hazmat",
            0x2c3038, // charcoal joints & inner suit
            0xe2b22a, // safety yellow suit
            0x3a404a, // hazard stripe dark & boots/gloves
            0xf4ca46, // bright yellow highlight trim
            0xe07e28, // amber-orange reactor visor
            0x4fe2fc, // glowing cyan canister core
            0x23272e  // heavy dark rubber sole
    );

    private static final Palette EXO = new Palette(
            "exoskeleton",
            0x25282e, // dark steel under-frame
            0x9ea8b4, // brushed steel armor plates
            0xb86d42, // copper hydraulic pistons
            0x8a5c3a, // bronze helmet shell
            0x2e5e36, // dark green visor backing
            0x5cf272, // glowing green batteries & visor
            0x66442d  // brown waist harness
    );

    private static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    private static int tint(int color, int d) {
        int r = Math.clamp((color >> 16 & 255) + d, 0, 255);
        int g = Math.clamp((color >> 8 & 255) + d, 0, 255);
        int b = Math.clamp((color & 255) + d, 0, 255);
        return 0xff000000 | r << 16 | g << 8 | b;
    }

    private static void cell(BufferedImage out, int x, int y, int argb) {
        for (int j = 0; j < CELL; j++) {
            for (int i = 0; i < CELL; i++) {
                out.setRGB(x * CELL + i, y * CELL + j, argb);
            }
        }
    }

    private static String[] flipped(String[] art) {
        var out = new String[art.length];
        for (int i = 0; i < art.length; i++) out[i] = new StringBuilder(art[i]).reverse().toString();
        return out;
    }

    private static String[] whole(String[] half) {
        var other = flipped(half);
        var out = new String[half.length];
        for (int i = 0; i < half.length; i++) out[i] = half[i] + other[i];
        return out;
    }

    private static String[] narrow(String[] art, int width) {
        if (width == 4) return art;
        var out = new String[art.length];
        for (int i = 0; i < art.length; i++) out[i] = art[i].charAt(0) + art[i].substring(3);
        return out;
    }

    private static String[] fill(int w, int h, char kind) {
        var out = new String[h];
        java.util.Arrays.fill(out, String.valueOf(kind).repeat(w));
        return out;
    }

    // Legend:
    // . inner fabric   p primary plate   a accent (copper / dark stripe)   t trim (brass / bright yellow / bronze)
    // v visor glass    g glow (emissive) l leather / rubber boots & gloves  r rivet highlight
    private static final String[] SCUBA_FACE = {
            "raaaaaar", "aaaaaaaa", "aTTTTTTa", "aTvvvTTa",
            "aTvVVvTa", "aTvVVvTa", "aTvvvTTa", "aTTTTTTa",
            "aaaaaaaa", "aaTTTTaa", "aaTTTTaa", "aaaaaaaa",
            "raaaaaar", "tttttttt", "tttttttt", "aTTTTTTa"};
    private static final String[] SCUBA_TEMPLE = {
            "raaaaaaaaaaaaaar", "aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa",
            "aaaaTTTTaaaaaaaa", "aaaTvvvTaaaaaaaa", "aaaTvVVTaTTaaaaa", "aaaTvVVTaaTaaaaa",
            "aaaTvvvTaaaaaaaa", "aaaaTTTTaaaaaaaa", "aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa",
            "raaaaaaaaaaaaaar", "tttttttttttttttt", "tttttttttttttttt", "aaaaaaaaaaaaaaaa"};
    private static final String[] SCUBA_NAPE = {
            "raaaaaar", "aaaaaaaa", "aaaaaaaa", "aaaaaaaa",
            "aaTTTTaa", "aTvvvvTa", "aTvvvvTa", "aaTTTTaa",
            "aaaaaaaa", "aaaaaaaa", "aaaaaaaa", "aaaaaaaa",
            "raaaaaar", "tttttttt", "tttttttt", "aaaaaaaa"};
    private static final String[] SCUBA_CHEST = {
            "tttttttt", "tttttttt", "ppptttpp", "pppppppp",
            "pppppppp", "pppppppp", "ppppTTTT", "ppppTvvT",
            "ppppTvvT", "ppppTTTT", "pppppppp", "pppppppp",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp"};
    private static final String[] SCUBA_BACK = {
            "tttttttt", "tttttttt", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp"};
    private static final String[] SCUBA_ARM = {
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "tttttttt", "pppppppp", "pppppppp", "pppppppp",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll"};
    private static final String[] SCUBA_LEG = {
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "tttttttt", "pppppppp",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll"};

    // HAZMAT (G — Reator): crisp diagonal hazard stripes, charcoal joints, amber visor
    private static final String[] HAZ_FACE = {
            "ppaaappp", "paappaaa", "ppaaappp", "aapvvvva",
            "aavVVVVa", "aavVVVVa", "aavVVVVa", "aavVVVVa",
            "aavVVVVa", "aavvvvva", "aaPPPPaa", "aaPPPPaa",
            "aapaaapa", "aaaaaaaa", "aaaaaaaa", "pppppPPP"};
    private static final String[] HAZ_TEMPLE = {
            "ppaaappppaaapppp", "paappaaapaappaaa", "ppaaappppaaapppp", "aaaaaaaaaaaaaaaa",
            "aaaaaaaaaaappppp", "aaaaaaaaaaappppp", "aaaaaaaaaaappppp", "aaaaaaaaaaappppp",
            "aaaaaaaaaaappppp", "aaaaaaaaaaappppp", "aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa",
            "aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa", "ppaaappppaaapppp", "paappaaapaappaaa"};
    private static final String[] HAZ_NAPE = {
            "ppaaappp", "paappaaa", "ppaaappp", "pppppppp",
            "pppppppp", "aaPPPPaa", "aaPPPPaa", "pppppppp",
            "pppppppp", "pppppppp", "aaaaaaaa", "aaaaaaaa",
            "aaaaaaaa", "aaaaaaaa", "ppaaappp", "paappaaa"};
    private static final String[] HAZ_CHEST = {
            "aappaaPP", "paappaaP", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppaaaaa", "pppaaaaa",
            "pppaGGGG", "pppaGGGG", "pppaaaaa", "pppaaaaa",
            "pppppppp", "pppppppp", "aaaaaaaa", "aaaaaaaa",
            "aaTTTTaa", "aaaaaaaa", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp"};
    private static final String[] HAZ_BACK = {
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppaaaaa", "pppaaaaa", "pppaaaaa", "pppaaaaa",
            "pppaaaaa", "pppaaaaa", "pppaaaaa", "pppaaaaa",
            "pppppppp", "pppppppp", "aaaaaaaa", "aaaaaaaa",
            "aaaaaaaa", "aaaaaaaa", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp"};
    private static final String[] HAZ_ARM = {
            "ppaaappp", "paappaaa", "appaaapp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "aaaaaaaa", "aaaaaaaa", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "aaaaaaaa", "aaaaaaaa", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll"};
    private static final String[] HAZ_LEG = {
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "ppaaappp", "paappaaa",
            "appaaapp", "pppppppp", "pppppppp", "pppppppp",
            "aaaaaaaa", "aaaaaaaa", "aaaaaaaa", "aaaaaaaa",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll"};

    // EXOSKELETON (B): bronze helmet + green visor, brushed steel plates, copper pistons
    private static final String[] EXO_FACE = {
            "tttttttt", "tttttttt", "tttaattt", "t......t",
            "t.gggg.t", "t.gggg.t", "t.gggg.t", "t......t",
            "tttttttt", "ttrppprt", "ttpppppt", "ttpppppt",
            "ttpppppt", "ttpppppt", "ttrppprt", "tttttttt"};
    private static final String[] EXO_TEMPLE = {
            "tttttttttttttttt", "tttttttttttttttt", "tttttttttttttttt", "tttttttttttttttt",
            "tttttttttttttttt", "tttaattttttaattt", "tttttttttttttttt", "tttttttttttttttt",
            "tttttttttttttttt", "ttrpppttttpppttt", "ttpppppppppppttt", "ttpppppppppppttt",
            "ttpppppppppppttt", "ttpppppppppppttt", "tttttttttttttttt", "tttttttttttttttt"};
    private static final String[] EXO_NAPE = {
            "tttttttt", "tttttttt", "ttrppprt", "ttpppppt",
            "ttpppppt", "tttaattt", "tttaattt", "ttpppppt",
            "ttpppppt", "tttttttt", "tttttttt", "t..aa..t",
            "t..aa..t", "t..aa..t", "tttttttt", "tttttttt"};
    private static final String[] EXO_CHEST = {
            "pprppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "ppaaappp", "ppaaappp", "pppppppp",
            "pppppppp", "pppppppp", "llllllll", "llllllll",
            "llllllll", "llllllll", "pppppppp", "pppppppp",
            "ppaaappp", "pppppppp", "pprppppp", "pppppppp",
            "........", "........", "pppppppp", "pppppppp"};
    private static final String[] EXO_BACK = {
            "pprppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "llllllll", "llllllll",
            "llllllll", "llllllll", "pppppppp", "pppppppp",
            "ppaaappp", "ppaaappp", "pppppppp", "pppppppp",
            "........", "........", "pppppppp", "pppppppp"};
    private static final String[] EXO_ARM = {
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pprppppp", "p.aaaa.p", "p.aaaa.p", "p.aaaa.p",
            "p.aaaa.p", "p.aaaa.p", "pprppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "p.aaaa.p",
            "p.aaaa.p", "p.aaaa.p", "pprppppp", "pppppppp",
            "........", "........", "pppppppp", "pppppppp"};
    private static final String[] EXO_LEG = {
            "pppppppp", "pppppppp", "pppppppp", "p.aaaa.p",
            "p.aaaa.p", "p.aaaa.p", "p.aaaa.p", "pprppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "p.aaaa.p", "p.aaaa.p", "p.aaaa.p", "pprppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pprppppp"};

    private record Suit(Palette p, BufferedImage color, BufferedImage glow, BufferedImage relief) {
        void face(String[] art, int u, int v, int shade, boolean flat) {
            for (int y = 0; y < art.length; y++) {
                for (int x = 0; x < art[y].length(); x++) {
                    char k = art[y].charAt(x);
                    int grain = ((x * 7 + y * 13 + x * y) % 5 == 0 ? 4 : (x + y * 3) % 7 == 0 ? -3 : 0);
                    boolean top = y == 0 || art[y - 1].charAt(x) != k;
                    boolean bottom = y == art.length - 1 || art[y + 1].charAt(x) != k;
                    int edge = (top ? 14 : 0) + (bottom ? -14 : 0);

                    int height = flat ? 0 : switch (k) {
                        case 'T', 'r' -> 55;
                        case 'p' -> 38;
                        case 'a' -> 42;
                        case 't' -> 46;
                        case 'l' -> 26;
                        case 'g', 'G' -> 20;
                        case 'v', 'V' -> 12;
                        default -> 0;
                    };
                    boolean isLit = (k == 'g' || k == 'G');
                    relief.setRGB(u * 2 + x, v * 2 + y, 0xff000000 | height << 16 | (isLit ? 255 : 0));

                    int base = switch (k) {
                        case 'p', 'P' -> p.plate;
                        case 'a' -> p.accent;
                        case 't', 'T' -> p.trim;
                        case 'r' -> tint(p.plate, 28);
                        case 'v', 'V' -> p.visor;
                        case 'g', 'G' -> p.glow;
                        case 'l' -> p.leather;
                        default -> p.inner;
                    };
                    int argb = (k == 'v' || k == 'V')
                            ? tint(base, shade + ((x + y) % 7 == 0 ? 18 : 0) + (top ? 10 : -4))
                            : isLit ? tint(base, top ? 22 : 0)
                            : tint(base, shade + grain + (k == '.' ? 0 : edge));
                    cell(color, u * 2 + x, v * 2 + y, argb);
                    if (isLit) cell(glow, u * 2 + x, v * 2 + y, argb);
                }
            }
        }

        void box(int u, int v, int w, int h, int d, int flat, char crown, char sole,
                 String[] right, String[] front, String[] left, String[] back) {
            face(fill(w * 2, d * 2, crown), u + d, v, 8, false);
            face(fill(w * 2, d * 2, sole), u + d + w, v, -8, true);
            face(right, u, v + d, -4, flat < 0);
            face(front, u + d, v + d, 2, false);
            face(left, u + d + w, v + d, -4, flat > 0);
            face(back, u + 2 * d + w, v + d, -2, false);
        }
    }

    private static Suit buildSuit(Palette p, int width) {
        var s = new Suit(p, image(256, 256), image(256, 256), image(128, 128));
        char headTop = p == SCUBA ? 'a' : p == HAZMAT ? 'p' : 't';
        char armTop = p == EXO ? 'p' : p == SCUBA ? 'p' : 'a';
        char sole = p == SCUBA ? 'l' : p == HAZMAT ? 'l' : 'p';

        if (p == SCUBA) {
            s.box(0, 0, 8, 8, 8, 0, headTop, 't', SCUBA_TEMPLE, whole(SCUBA_FACE), flipped(SCUBA_TEMPLE), whole(SCUBA_NAPE));
            s.box(16, 16, 8, 12, 4, 0, 't', 'p', SCUBA_ARM, whole(SCUBA_CHEST), SCUBA_ARM, whole(SCUBA_BACK));
            var arm = narrow(SCUBA_ARM, width);
            s.box(40, 16, width, 12, 4, 1, armTop, 'l', arm, arm, arm, flipped(arm));
            s.box(32, 48, width, 12, 4, -1, armTop, 'l', arm, flipped(arm), arm, arm);
            s.box(0, 16, 4, 12, 4, 1, 'p', sole, SCUBA_LEG, SCUBA_LEG, SCUBA_LEG, flipped(SCUBA_LEG));
            s.box(16, 48, 4, 12, 4, -1, 'p', sole, SCUBA_LEG, flipped(SCUBA_LEG), SCUBA_LEG, SCUBA_LEG);
        } else if (p == HAZMAT) {
            s.box(0, 0, 8, 8, 8, 0, headTop, 'a', HAZ_TEMPLE, whole(HAZ_FACE), flipped(HAZ_TEMPLE), whole(HAZ_NAPE));
            s.box(16, 16, 8, 12, 4, 0, 'p', 'a', HAZ_ARM, whole(HAZ_CHEST), HAZ_ARM, whole(HAZ_BACK));
            var arm = narrow(HAZ_ARM, width);
            s.box(40, 16, width, 12, 4, 1, armTop, 'l', arm, arm, arm, flipped(arm));
            s.box(32, 48, width, 12, 4, -1, armTop, 'l', arm, flipped(arm), arm, arm);
            s.box(0, 16, 4, 12, 4, 1, 'p', sole, HAZ_LEG, HAZ_LEG, HAZ_LEG, flipped(HAZ_LEG));
            s.box(16, 48, 4, 12, 4, -1, 'p', sole, HAZ_LEG, flipped(HAZ_LEG), HAZ_LEG, HAZ_LEG);
        } else {
            s.box(0, 0, 8, 8, 8, 0, headTop, 't', EXO_TEMPLE, whole(EXO_FACE), flipped(EXO_TEMPLE), whole(EXO_NAPE));
            s.box(16, 16, 8, 12, 4, 0, 'p', 'p', EXO_ARM, whole(EXO_CHEST), EXO_ARM, whole(EXO_BACK));
            var arm = narrow(EXO_ARM, width);
            s.box(40, 16, width, 12, 4, 1, armTop, 'p', arm, arm, arm, flipped(arm));
            s.box(32, 48, width, 12, 4, -1, armTop, 'p', arm, flipped(arm), arm, arm);
            s.box(0, 16, 4, 12, 4, 1, 'p', sole, EXO_LEG, EXO_LEG, EXO_LEG, flipped(EXO_LEG));
            s.box(16, 48, 4, 12, 4, -1, 'p', sole, EXO_LEG, flipped(EXO_LEG), EXO_LEG, EXO_LEG);
        }
        return s;
    }

    /** Exact NanoWeave beveled block painter: auto-lit top/left edges & dark bottom/right edges. */
    private static void block(BufferedImage color, BufferedImage glow, double u, double v,
                              double w, double h, double d, int ink, boolean light) {
        double[][] faces = {
                {u + d, v, w, d, 12},
                {u + d + w, v, w, d, -20},
                {u, v + d, d, h, -8},
                {u + d, v + d, w, h, 2},
                {u + d + w, v + d, d, h, -8},
                {u + 2 * d + w, v + d, w, h, 5}
        };
        for (var f : faces) {
            int x0 = (int) Math.round(f[0] * 4), y0 = (int) Math.round(f[1] * 4);
            int fw = (int) Math.round(f[2] * 4), fh = (int) Math.round(f[3] * 4);
            for (int y = 0; y < fh; y++) {
                for (int x = 0; x < fw; x++) {
                    int edge = (y < 2 || x < 2 && fw > 6) ? 26 : (y >= fh - 2 || x >= fw - 2 && fw > 6) ? -34 : 0;
                    int argb = light
                            ? tint(ink, Math.min(x, Math.min(y, Math.min(fw - 1 - x, fh - 1 - y))) * 8 - 10)
                            : tint(ink, (int) f[4] + edge);
                    color.setRGB(x0 + x, y0 + y, argb);
                    if (light) glow.setRGB(x0 + x, y0 + y, argb);
                }
            }
        }
    }

    private static void buildPacks() throws Exception {
        var color = image(256, 256);
        var glow = image(256, 256);

        // --- F: SCUBA ---
        block(color, glow, 0, 0, 3, 8, 3, SCUBA.accent, false);          // copper tank body
        block(color, glow, 14, 0, 2, 1.5, 2, SCUBA.trim, false);         // brass valve cap
        block(color, glow, 24, 0, 7.6, 1, 3.4, SCUBA.trim, false);       // brass cross strap
        block(color, glow, 0, 12, 4, 3, 1.2, SCUBA.trim, false);         // front chest regulator
        block(color, glow, 14, 12, 1, 1, 1, SCUBA.glow, true);           // tiny red pressure LED
        block(color, glow, 20, 12, 5, 5, 1, SCUBA.trim, false);          // brass porthole bezel
        block(color, glow, 34, 12, 3, 3, 0.5, SCUBA.visor, false);       // cyan porthole glass
        block(color, glow, 44, 12, 1, 8, 1, SCUBA.accent, false);        // copper connecting tube

        // --- G: HAZMAT ---
        block(color, glow, 0, 20, 4.4, 7.4, 2.8, HAZMAT.glow, true);     // glowing cyan canister core
        block(color, glow, 18, 20, 5.4, 1.2, 3.6, 0x3b414c, false);      // top/bottom dark steel cap
        block(color, glow, 38, 20, 1, 9, 1, 0x4c5460, false);            // cage corner rod
        block(color, glow, 0, 32, 7.2, 4.2, 0.9, HAZMAT.visor, false);   // raised amber visor

        // --- B: EXOSKELETON ---
        block(color, glow, 0, 40, 8.8, 6.8, 2.2, 0x3d434d, false);       // dark steel back rack
        block(color, glow, 24, 40, 1.2, 5.0, 1.4, EXO.glow, true);       // glowing green battery cell
        block(color, glow, 34, 40, 5.2, 3.4, 5.4, EXO.plate, false);     // brushed steel shoulder pauldron
        block(color, glow, 0, 52, 7.0, 2.2, 0.9, EXO.glow, true);        // green visor glow bar
        block(color, glow, 20, 52, 1.2, 1.2, 1.4, EXO.accent, false);    // copper battery cap/bus

        save(color, "industrial_suit_packs");
        save(glow, "industrial_suit_packs_glow");
    }

    private static void copy(BufferedImage out, BufferedImage skin, int u, int v, int w, int h) {
        var g = out.createGraphics();
        g.drawImage(skin.getSubimage(u * 4, v * 4, w * 4, h * 4), u * 4, v * 4, null);
        g.dispose();
    }

    private static void save(BufferedImage art, String name) throws Exception {
        var f = new File(DIR + name + ".png");
        f.getParentFile().mkdirs();
        ImageIO.write(art, "png", f);
    }

    public static void main(String[] args) throws Exception {
        for (var p : new Palette[]{SCUBA, HAZMAT, EXO}) {
            for (int width = 3; width <= 4; width++) {
                var s = buildSuit(p, width);
                String name = p.id + "_" + (width == 4 ? "wide" : "slim");
                save(s.color, name);
                save(s.glow, name + "_glow");
                save(s.relief, name + "_relief");
            }
            // Vanilla 256x128 (64x32 aspect) fallback for armor stands & partial sets
            var wide = buildSuit(p, 4);
            var armor = image(256, 128);
            copy(armor, wide.color, 0, 0, 32, 16);
            copy(armor, wide.color, 16, 16, 24, 16);
            copy(armor, wide.color, 40, 16, 16, 16);
            copy(armor, wide.color, 0, 16, 16, 16);
            var pants = image(256, 128);
            copy(pants, wide.color, 0, 16, 16, 16);
            var waist = armor.getSubimage(64, 116, 96, 12);
            pants.createGraphics().drawImage(waist, 64, 116, null);
            for (int y = 64; y < 112; y++) {
                for (int x = 0; x < 64; x++) {
                    if (y >= 80 || x < 32 || x >= 48) armor.setRGB(x, y, 0);
                }
            }
            save(armor, "humanoid/" + p.id);
            save(pants, "humanoid_leggings/" + p.id);
        }
        buildPacks();
        System.out.println("Generated high-res IndustrialWeave skins, relief maps, armor fallbacks, and 256x256 packs.");
    }
}
