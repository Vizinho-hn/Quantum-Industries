import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Polished v3 generator for Scuba (F), Hazmat/Reactor (G), and Exoskeleton (B).
 * Mirrors tools/NanoWeave.java: 256x256 skins (wide/slim), 128x128 SuitRelief heightmaps,
 * 256x256 beveled 3D pack textures + emissive glow layers, and 256x128 vanilla armor fallbacks.
 * Run with: java tools/IndustrialWeave.java
 */
public final class IndustrialWeave {
    private static final String DIR = "src/main/resources/assets/quantumindustries/textures/entity/equipment/";
    private static final int CELL = 2;

    private record Palette(String id, int inner, int plate, int accent, int trim, int visor, int glow, int leather) {}

    private static final Palette SCUBA = new Palette(
            "scuba",
            0x223828, // deep mossy wetsuit seam
            0x3b6344, // rich green canvas wetsuit
            0xb86a3e, // warm riveted copper
            0xd4a448, // antique brass bezel & collar
            0x54a8c4, // deep reflective porthole glass
            0xe04438, // tiny red pressure LED
            0x5c3c24  // heavy oiled leather gloves & boots
    );

    private static final Palette HAZMAT = new Palette(
            "hazmat",
            0x242830, // dark charcoal seam / stripes
            0xe8b628, // crisp safety yellow
            0x383e48, // gunmetal boots, gloves, harness
            0xf8d24c, // sunlit yellow highlight
            0xe07822, // rich amber-orange visor
            0x4fe4ff, // glowing cyan canister core (BACK ONLY!)
            0x1f2228  // heavy dark rubber sole
    );

    private static final Palette EXO = new Palette(
            "exoskeleton",
            0x22252b, // dark iron under-skeleton
            0x9ea8b4, // bright brushed steel armor plates
            0xc2703e, // bright copper hydraulic pistons
            0x8e5f3a, // sculpted bronze helmet shell
            0x24462a, // dark green recessed visor frame
            0x5cf272, // glowing green batteries & visor
            0x6a442b  // ribbed brown leather waist belt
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
    // . dark seam/inner   p primary plate   a accent (copper / dark stripe / piston)   t trim (brass / bright yellow / bronze)
    // v visor glass       g glow (emissive) l leather / heavy boot-glove              r bright rivet / highlight
    // w visor reflection  s dark steel border

    // === F: ESCANDRO (riveted copper helmet, curved brass collar, circular porthole w/ cross grille) ===
    private static final String[] SCUBA_FACE = {
            "raaaaaar", "aaaaaaaa", "aaTTTTTT", "aTTvvvvT",
            "aTvVVVvT", "aTvVVVvT", "aTvvvvvT", "aTTvvvvT",
            "aaTTTTTT", "aaTTTTaa", "aaaaaaaa", "raaaaaar",
            "ttTTTTtt", "tttttttt", "TTTTTTTT", "aaTTTTaa"};
    private static final String[] SCUBA_TEMPLE = {
            "raaaaaaaaaaaaaar", "aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa", "aaaaTTTTaaaaaaaa",
            "aaaTvvvTaaaaaaaa", "aaaTvVVTaaaaaaaa", "aaaTvVVTaaaaaaaa", "aaaTvvvTaaaaaaaa",
            "aaaaTTTTaaaaaaaa", "aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa", "raaaaaaaaaaaaaar",
            "tttttttttttttttt", "tttttttttttttttt", "TTTTTTTTTTTTTTTT", "aaaaaaaaaaaaaaaa"};
    private static final String[] SCUBA_NAPE = {
            "raaaaaar", "aaaaaaaa", "aaaaaaaa", "aaTTTTaa",
            "aTvvvTTa", "aTvVVvTa", "aTvvvTTa", "aaTTTTaa",
            "aaaaaaaa", "aaaaaaaa", "aaaaaaaa", "raaaaaar",
            "tttttttt", "tttttttt", "TTTTTTTT", "aaaaaaaa"};
    private static final String[] SCUBA_CHEST = {
            "TTTTTTTT", "ttTTTTtt", "pppTTppp", "pppppppp",
            "pppppppp", "pppppppp", "pppp.ppp", "pppp.ppp",
            "pppp.ppp", "pppp.ppp", "pppp.ppp", "pppppppp",
            "llllllll", "llTTTTll", "llTTTTll", "llllllll",
            "pppp.ppp", "pppp.ppp", "pppp.ppp", "pppp.ppp",
            "pppp.ppp", "pppp.ppp", "pppppppp", "pppppppp"};
    private static final String[] SCUBA_BACK = {
            "TTTTTTTT", "tttttttt", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppp.ppp", "pppp.ppp",
            "pppp.ppp", "pppp.ppp", "pppp.ppp", "pppppppp",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "pppp.ppp", "pppp.ppp", "pppp.ppp", "pppp.ppp",
            "pppp.ppp", "pppp.ppp", "pppppppp", "pppppppp"};
    private static final String[] SCUBA_ARM = {
            "pppppppp", "pppppppp", "pp.pp.pp", "pp.pp.pp",
            "pp.pp.pp", "pp.pp.pp", "pp.pp.pp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "tttttttt",
            "TTTTTTTT", "pppppppp", "pppppppp", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll"};
    private static final String[] SCUBA_LEG = {
            "pppppppp", "pp.pp.pp", "pp.pp.pp", "pp.pp.pp",
            "pp.pp.pp", "pp.pp.pp", "pppppppp", "llllllll",
            "lTTTTTTl", "llllllll", "llllllll", "pppppppp",
            "pppp.ppp", "pppp.ppp", "pppp.ppp", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "slllllls"};

    // === G: REATOR / HAZMAT (crisp 45° black/yellow hazard stripes, amber visor, NO front cyan bar!) ===
    private static final String[] HAZ_FACE = {
            "pppppppp", "pppppppp", "ssssssss", "sswwwwvv",
            "sswVVVVv", "ssVVVVVv", "ssVVVVVv", "ssVVVVVv",
            "ssvvvvvv", "ssssssss", "ssaaasss", "ssaaasss",
            "ssssssss", "ssppppps", "sTTTTTTs", "pppppppp"};
    private static final String[] HAZ_TEMPLE = {
            "pppppppppppppppp", "pppppppppppppppp", "ssssssssssssssss", "ssaaapssaaapssss",
            "saaappssaaappsss", "aaappssaaappssss", "ssssssssssssssss", "sssssssssssppppp",
            "sssssssssssppppp", "sssssssssssppppp", "ssssssssssssssss", "saaappssaaappsss",
            "ssaaapssaaapssss", "pppppppppppppppp", "pppppppppppppppp", "TTTTTTTTTTTTTTTT"};
    private static final String[] HAZ_NAPE = {
            "pppppppp", "pppppppp", "ssppppps", "sTTTTTTs",
            "ssssssss", "ssppppps", "ssppppps", "ssssssss",
            "ssaaaass", "ssaaaass", "ssssssss", "pppppppp",
            "pppppppp", "TTTTTTTT", "ssssssss", "pppppppp"};
    private static final String[] HAZ_CHEST = {
            "sspppppp", "sspppppp", "sspppppp", "sspppppp",
            "pppppppp", "pppppppp", "ppTTTTpp", "ppTTTTpp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "ssssssss", "ssTTTTss", "ssTTTTss",
            "ssssssss", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "TTTTTTTT"};
    private static final String[] HAZ_BACK = {
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "ppaaappp", "ppaaappp", "ppaaappp", "ppaaappp",
            "ppaaappp", "ppaaappp", "ppaaappp", "ppaaappp",
            "pppppppp", "ssssssss", "ssssssss", "ssssssss",
            "ssssssss", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "TTTTTTTT"};
    // Thick, crisp 45° diagonal yellow/charcoal hazard stripes on shoulders!
    private static final String[] HAZ_ARM = {
            "pp..pp..", ".pp..pp.", "..pp..pp", "p..pp..p",
            "pp..pp..", ".pp..pp.", "pppppppp", "pppppppp",
            "ssssssss", "ssssssss", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "ssssssss",
            "ssssssss", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll"};
    private static final String[] HAZ_LEG = {
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pp..pp..", ".pp..pp.",
            "..pp..pp", "p..pp..p", "pppppppp", "pppppppp",
            "ssssssss", "ssssssss", "ssssssss", "llllllll",
            "llllllll", "llllllll", "llllllll", "llllllll",
            "llllllll", "llllllll", "llllllll", "slllllls"};

    // === B: EXOSKELETON (bronze cheek-guard helmet, recessed green visor, steel plates, copper pistons) ===
    private static final String[] EXO_FACE = {
            "TTTTTTTT", "ttrtttrt", "ttssssss", "tss.gggg",
            "tss.gggg", "tss.gggg", "ttssssss", "tttttttt",
            "tt.rpppt", "tt.ppppt", "tt.ppppt", "tt.ppppt",
            "tt.ppppt", "tt.rpppt", "tt.ppppt", "tttttttt"};
    private static final String[] EXO_TEMPLE = {
            "TTTTTTTTTTTTTTTT", "ttrtttrtttrtttrt", "tttttttttttttttt", "tttttttttttttttt",
            "ttssstttttttssst", "ttsrstttttttsrst", "tttttttttttttttt", "tttttttttttttttt",
            "tttttttttttttttt", "ttrpppttttrppptt", "ttpppppppppppppt", "ttpppppppppppppt",
            "ttpppppppppppppt", "ttpppppppppppppt", "tttttttttttttttt", "TTTTTTTTTTTTTTTT"};
    private static final String[] EXO_NAPE = {
            "TTTTTTTT", "ttrtttrt", "ttrppprt", "ttpppppt",
            "ttssssst", "ttsa..at", "ttsa..at", "ttssssst",
            "ttpppppt", "ttrppprt", "tttttttt", "tt.aa.tt",
            "tt.aa.tt", "tt.aa.tt", "tttttttt", "TTTTTTTT"};
    private static final String[] EXO_CHEST = {
            "pprppppp", "pppppppp", "pppp.ppp", "pppp.ppp",
            "pppppppp", "pprppppp", "ppp..ppp", "pp.aa.pp",
            "pp.aa.pp", "ppp..ppp", "llllllll", "ll.ll.ll",
            "ll.ll.ll", "llllllll", "pppppppp", "pprppppp",
            "pp.aa.pp", "pp.aa.pp", "pppppppp", "pprppppp",
            "........", "ssssssss", "pppppppp", "pprppppp"};
    private static final String[] EXO_BACK = {
            "pprppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "pppppppp", "pppppppp",
            "pppppppp", "pppppppp", "llllllll", "ll.ll.ll",
            "ll.ll.ll", "llllllll", "pppppppp", "pprppppp",
            "pp.aa.pp", "pp.aa.pp", "pppppppp", "pprppppp",
            "........", "ssssssss", "pppppppp", "pprppppp"};
    private static final String[] EXO_ARM = {
            "pppppppp", "pprppppp", "pppppppp", "ssssssss",
            "p.aaaa.p", "p.aaaa.p", "p.aaaa.p", "p.aaaa.p",
            "p.aaaa.p", "p.aaaa.p", "ssssssss", "pprppppp",
            "pppppppp", "pppppppp", "ssssssss", "p.aaaa.p",
            "p.aaaa.p", "p.aaaa.p", "ssssssss", "pprppppp",
            "........", "ssssssss", "pppppppp", "pprppppp"};
    private static final String[] EXO_LEG = {
            "pprppppp", "pppppppp", "ssssssss", "p.aaaa.p",
            "p.aaaa.p", "p.aaaa.p", "p.aaaa.p", "ssssssss",
            "pprppppp", "pppppppp", "pprppppp", "ssssssss",
            "p.aaaa.p", "p.aaaa.p", "p.aaaa.p", "ssssssss",
            "pprppppp", "pppppppp", "pppppppp", "ssssssss",
            "pprppppp", "pppppppp", "pppppppp", "srrrrrrs"};

    private record Suit(Palette p, BufferedImage color, BufferedImage glow, BufferedImage relief) {
        void face(String[] art, int u, int v, int shade, boolean flat) {
            for (int y = 0; y < art.length; y++) {
                for (int x = 0; x < art[y].length(); x++) {
                    char k = art[y].charAt(x);
                    int grain = ((x * 7 + y * 13 + x * y) % 5 == 0 ? 4 : (x + y * 3) % 7 == 0 ? -3 : 0);
                    boolean top = y == 0 || art[y - 1].charAt(x) != k;
                    boolean bottom = y == art.length - 1 || art[y + 1].charAt(x) != k;
                    int edge = (top ? 16 : 0) + (bottom ? -16 : 0);

                    int height = flat ? 0 : switch (k) {
                        case 'T', 'r' -> 58;
                        case 'p', 'P' -> 42;
                        case 'a' -> 46;
                        case 't' -> 48;
                        case 's' -> 30;
                        case 'l' -> 26;
                        case 'g', 'G' -> 18;
                        case 'v', 'V', 'w' -> 14;
                        default -> 0;
                    };
                    boolean isLit = (k == 'g' || k == 'G');
                    relief.setRGB(u * 2 + x, v * 2 + y, 0xff000000 | height << 16 | (isLit ? 255 : 0));

                    int base = switch (k) {
                        case 'p', 'P' -> p.plate;
                        case 'a' -> p.accent;
                        case 't', 'T' -> p.trim;
                        case 'r' -> tint(p.plate, 32);
                        case 's' -> 0x2c3038;
                        case 'v', 'V' -> p.visor;
                        case 'w' -> tint(p.visor, 48);
                        case 'g', 'G' -> p.glow;
                        case 'l' -> p.leather;
                        default -> p.inner;
                    };
                    int argb = (k == 'v' || k == 'V' || k == 'w')
                            ? tint(base, shade + ((x + y) % 7 == 0 ? 18 : 0) + (top ? 10 : -4))
                            : isLit ? tint(base, top ? 24 : 0)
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
        char armTop = p == EXO ? 'p' : p == SCUBA ? 'p' : 'p';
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
            s.box(0, 0, 8, 8, 8, 0, headTop, 's', HAZ_TEMPLE, whole(HAZ_FACE), flipped(HAZ_TEMPLE), whole(HAZ_NAPE));
            s.box(16, 16, 8, 12, 4, 0, 'p', 's', HAZ_ARM, whole(HAZ_CHEST), HAZ_ARM, whole(HAZ_BACK));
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

    /** Beveled NanoWeave block painter: auto-lit top/left edges & dark bottom/right edges. */
    private static void block(BufferedImage color, BufferedImage glow, double u, double v,
                              double w, double h, double d, int ink, boolean light) {
        double[][] faces = {
                {u + d, v, w, d, 14},
                {u + d + w, v, w, d, -22},
                {u, v + d, d, h, -8},
                {u + d, v + d, w, h, 3},
                {u + d + w, v + d, d, h, -8},
                {u + 2 * d + w, v + d, w, h, 6}
        };
        for (var f : faces) {
            int x0 = (int) Math.round(f[0] * 4), y0 = (int) Math.round(f[1] * 4);
            int fw = (int) Math.round(f[2] * 4), fh = (int) Math.round(f[3] * 4);
            for (int y = 0; y < fh; y++) {
                for (int x = 0; x < fw; x++) {
                    int edge = (y < 2 || x < 2 && fw > 6) ? 28 : (y >= fh - 2 || x >= fw - 2 && fw > 6) ? -36 : 0;
                    int argb = light
                            ? tint(ink, Math.min(x, Math.min(y, Math.min(fw - 1 - x, fh - 1 - y))) * 9 - 10)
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
        block(color, glow, 0, 0, 2.8, 7.6, 2.8, SCUBA.accent, false);       // copper tank core
        block(color, glow, 14, 0, 2, 1.5, 2, SCUBA.trim, false);            // brass valve cap
        block(color, glow, 24, 0, 7.8, 1, 3.6, SCUBA.trim, false);          // brass cross strap
        block(color, glow, 0, 12, 4, 3, 1.2, SCUBA.trim, false);            // front chest regulator
        block(color, glow, 14, 12, 1, 1, 0.6, SCUBA.glow, true);            // red LED
        block(color, glow, 20, 12, 5, 5, 1, SCUBA.trim, false);             // brass porthole bezel
        block(color, glow, 34, 12, 3, 3, 0.5, SCUBA.visor, false);          // cyan porthole glass
        block(color, glow, 44, 12, 1, 8, 1, SCUBA.accent, false);           // copper manifold pipe
        block(color, glow, 50, 12, 0.6, 3.2, 0.6, SCUBA.trim, false);       // porthole cross grille

        // --- G: HAZMAT ---
        block(color, glow, 0, 20, 4.2, 7.4, 2.8, HAZMAT.glow, true);        // glowing cyan core
        block(color, glow, 18, 20, 5.4, 1.2, 3.6, 0x353b46, false);         // heavy steel end cap
        block(color, glow, 38, 20, 0.8, 8.2, 0.8, 0x4b5360, false);         // cage steel rod
        block(color, glow, 44, 20, 1.0, 2.2, 1.0, 0xc84838, false);         // red top vent wire
        block(color, glow, 0, 32, 7.2, 4.2, 0.9, HAZMAT.visor, false);      // raised amber visor
        block(color, glow, 20, 32, 2.2, 1.8, 0.7, 0x2c3038, false);         // chin respirator

        // --- B: EXOSKELETON ---
        block(color, glow, 0, 40, 8.8, 6.8, 2.2, 0x383e48, false);          // dark steel rack
        block(color, glow, 24, 40, 1.2, 5.0, 1.4, EXO.glow, true);          // glowing green cell
        block(color, glow, 34, 40, 5.2, 2.4, 5.4, EXO.plate, false);        // lower pauldron tier
        block(color, glow, 0, 52, 7.0, 2.2, 0.8, EXO.glow, true);           // glowing green visor bar
        block(color, glow, 20, 52, 1.2, 0.8, 1.4, 0x525a66, false);         // metal battery terminal
        block(color, glow, 28, 52, 4.4, 1.6, 4.6, tint(EXO.plate, 18), false); // upper pauldron tier
        block(color, glow, 46, 52, 0.8, 2.0, 0.8, EXO.accent, false);       // copper battery bus cable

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
        System.out.println("Generated polished v3 IndustrialWeave textures.");
    }
}
