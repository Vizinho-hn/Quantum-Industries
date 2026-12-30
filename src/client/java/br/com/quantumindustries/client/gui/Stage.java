package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.item.QuantumGuidebookItem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.level.block.Block;

/** Look of the panels at each point of the mod. The Codex chapter of the machine says which one it is. */
public enum Stage {
    /** Dark planks, brass rivets and brass keys. */
    MECHANICAL(0xff41332a, 0xff745a43, 0xff281e18, 0xff34291f, 0xff52402f, 0xff8d6826, 0xffd9b35c, 0xff553c16, 0xff5f4a38, 0xff4c3b2d, 0xff211913, 0xff35291f, 0xffd0a24a),
    /** Dark iron with a copper bar. */
    ELECTRIC(0xff393a3c, 0xff66676a, 0xff242526, 0xff2d2e30, 0xff48494c, 0xffa85d38, 0xffd99866, 0xff6e3520, 0xff545558, 0xff444548, 0xff1f2021, 0xff2e2f31, 0xffb8693f),
    /** Blue steel. */
    ATOMIC(0xff313844, 0xff566173, 0xff20252e, 0xff272d37, 0xff3c4452, 0xffa85d38, 0xffd99866, 0xff6e3520, 0xff475163, 0xff3a4250, 0xff1e232b, 0xff282e39, 0xff7f8da1),
    /** Night blue with a cold light. */
    QUANTUM(0xff272c43, 0xff4d5a85, 0xff181b2c, 0xff1f2338, 0xff363f61, 0xffa85d38, 0xffd99866, 0xff6e3520, 0xff414c72, 0xff343c5b, 0xff171a29, 0xff20253a, 0xff62c4dc);

    public final int body, light, dark, key, hover, on, onLight, onDark, rim, slotLight, slotDark, slot, trim;

    private static final Map<Block, Stage> KNOWN = new HashMap<>();
    private static Stage current = ATOMIC;

    Stage(int body, int light, int dark, int key, int hover, int on, int onLight, int onDark, int rim, int slotLight, int slotDark, int slot, int trim) {
        this.body = body;
        this.light = light;
        this.dark = dark;
        this.key = key;
        this.hover = hover;
        this.on = on;
        this.onLight = onLight;
        this.onDark = onDark;
        this.rim = rim;
        this.slotLight = slotLight;
        this.slotDark = slotDark;
        this.slot = slot;
        this.trim = trim;
    }

    /** Stage of the panel being drawn. Every panel sets it before its first stroke. */
    public static Stage current() { return current; }

    public static void enter(Stage stage) { current = stage; }
    public static void enter(Block block) { current = of(block); }

    public static Stage of(Block block) {
        return KNOWN.computeIfAbsent(block, key -> {
            var chapter = QuantumGuidebookItem.chapterFor(key);
            if (chapter == null) return switch (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(key).getPath()) {
                case "refractory_pipe", "closed_refractory_pipe", "insulated_conduit", "high_voltage_cable",
                     "hydro_generator", "water_intake", "filling_pump" -> ELECTRIC;
                case "quantum_vault", "grid_battery" -> ATOMIC;
                default -> QUANTUM;
            };
            return switch (chapter.era()) {
                case 0, 1 -> MECHANICAL;
                case 2 -> ELECTRIC;
                case 3 -> ATOMIC;
                default -> QUANTUM;
            };
        });
    }

    /** Window with the finish of the stage: planks and rivets, or a metal bar along the top. */
    void window(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        VisorScreen.box(g, x, y, w, h, body, light, dark);
        if (this == MECHANICAL) {
            for (int seam = 24; seam < h - 8; seam += 24) g.fill(x + 2, y + seam, x + w - 2, y + seam + 1, 0xff372b23);
            for (int i = 0; i < 4; i++) {
                int left = i % 2 == 0 ? x + 3 : x + w - 6, top = i < 2 ? y + 3 : y + h - 6;
                g.fill(left, top, left + 3, top + 3, onDark);
                g.fill(left, top, left + 2, top + 2, trim);
            }
        } else g.fill(x + 2, y + 2, x + w - 2, y + 3, trim);
    }
}
