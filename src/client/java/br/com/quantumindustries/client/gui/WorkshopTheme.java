package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.render.MachinePose;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Enamel instruments, cast iron and copper for the early industrial workshop. */
public final class WorkshopTheme {
    public static final int TEXT = 0xfffff1d6, MUTED = 0xffd0c3ae, ACCENT = 0xffffc579,
            POWER = 0xffffd680, GOOD = 0xffa9db87, HOT = 0xffff936c, COLD = 0xff93cdd4,
            EDGE = 0xff777268, IDLE = 0xffbdb6aa, MECHANICAL = 0xfff3b77d, GAS = 0xffe7d8bd;
    private static final int INK = 0xff281d16, SHADOW = 0xff18181a;
    private static final Identifier CONSOLE = texture("console");
    private static final Identifier CRADLE = texture("cradle");
    private static final Identifier SLOT = texture("slot");
    private static final Identifier GAUGE = texture("gauge");
    private static final Identifier BOOK = texture("book");

    private WorkshopTheme() {}

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath("quantumindustries", "textures/gui/workshop/" + name + ".png");
    }

    private static void sprite(GuiGraphicsExtractor g, Identifier resource, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, resource, x, y, 0, 0, w, h, w, h);
    }

    static void console(GuiGraphicsExtractor g, int x, int y) {
        sprite(g, CONSOLE, x, y, 416, 282);
    }

    static void book(GuiGraphicsExtractor g, int x, int y) {
        sprite(g, BOOK, x, y, 14, 12);
    }

    static void slot(GuiGraphicsExtractor g, int x, int y) {
        sprite(g, SLOT, x - 1, y - 1, 18, 18);
    }

    private static void bevel(GuiGraphicsExtractor g, int x, int y, int w, int h,
                              int body, int light, int dark) {
        g.fill(x, y, x + w, y + h, body);
        g.fill(x, y, x + w, y + 1, light);
        g.fill(x, y + 1, x + 1, y + h, light);
        g.fill(x + 1, y + h - 1, x + w, y + h, dark);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, dark);
    }

    /** Small iron inspection plate. Keep the centre clear for the machine itself. */
    public static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (w < 7 || h < 7) return;
        bevel(g, x, y, w, h, SHADOW, 0xff191719, 0xff100f10);
        bevel(g, x + 1, y + 1, w - 2, h - 2, 0xff403e3a, 0xff847e6d, 0xff4e4942);
        bevel(g, x + 2, y + 2, w - 4, h - 4, 0xff282a2b, 0xff393938, 0xff222221);
        g.fill(x + 6, y + 1, x + w - 6, y + 2, 0xffb1794a);
        g.fill(x + 3, y + 3, x + 5, y + 5, 0xffd1a46b);
        g.fill(x + w - 5, y + 3, x + w - 3, y + 5, 0xffd1a46b);
    }

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (w < 5 || h < 5) return;
        bevel(g, x, y, w, h, 0xff343335, SHADOW, 0xff6b6966);
        bevel(g, x + 1, y + 1, w - 2, h - 2, 0xff282a2b, 0xff202122, 0xff414042);
    }

    static int button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean down, boolean hover) {
        int side = hover && active ? 0xffffdfa9 : SHADOW;
        g.fill(x, y, x + w, y + h, side);
        if (down) {
            bevel(g, x + 1, y + 1, w - 2, h - 2, 0xffe2b476, 0xff8e5b34, 0xffffdb97);
            return INK;
        }
        bevel(g, x + 1, y + 1, w - 2, h - 2, !active ? 0xff393838 : hover ? 0xff5e665d : 0xff445650,
                !active ? 0xff565353 : 0xff889683, 0xff23302e);
        if (h >= 12) g.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, 0x45101113);
        return active ? TEXT : IDLE;
    }

    public static void lamp(GuiGraphicsExtractor g, int x, int y, int color) {
        bevel(g, x, y, 9, 9, SHADOW, 0xffba9862, 0xff66442d);
        g.fill(x + 2, y + 2, x + 7, y + 7, color);
        g.fill(x + 2, y + 6, x + 7, y + 7, 0x55000000);
        g.fill(x + 3, y + 2, x + 5, y + 3, 0xaaffffff);
    }

    public static void meter(GuiGraphicsExtractor g, int x, int y, int w, int h, int value, int max, int color) {
        if (w < 5 || h < 3) return;
        bevel(g, x, y, w, h, 0xff151718, 0xff121213, EDGE);
        int inset = h < 6 ? 1 : 2;
        int filled = max <= 0 ? 0 : (int) Math.clamp((long) value * (w - 4) / max, 0, w - 4);
        g.fill(x + 2, y + inset, x + w - 2, y + h - inset, 0xff45423f);
        if (filled > 0) {
            g.fill(x + 2, y + inset, x + 2 + filled, y + h - inset, color);
            if (h >= 5) {
                g.fill(x + 2, y + inset, x + 2 + filled, y + inset + 1, 0x4affffff);
                g.fill(x + 2, y + h - inset - 1, x + 2 + filled, y + h - inset, 0x4c381d11);
            }
        }
        if (w >= 40 && h >= 6) for (int i = 1; i < 10; i++) {
            int tick = x + 2 + i * (w - 4) / 10;
            g.fill(tick, y + 1, tick + 1, y + (i == 5 ? h - 2 : 3), 0x94171512);
        }
    }

    static void sightGlass(GuiGraphicsExtractor g, int x, int y, int value, int max, int tint) {
        int height = max <= 0 ? 0 : Math.clamp(Math.round(value * 47f / max), 0, 47);
        bevel(g, x, y, 14, 57, 0xff181b1c, SHADOW, EDGE);
        g.fill(x + 2, y + 5, x + 12, y + 52, 0xff374647);
        if (height > 0) {
            g.fill(x + 2, y + 52 - height, x + 12, y + 52, tint);
            g.fill(x + 2, y + 52 - height, x + 12, y + 53 - height, 0x75fff9df);
        }
        for (int dy = 5; dy <= 52; dy += 6)
            g.fill(x + (dy % 12 == 5 ? 7 : 9), y + dy, x + 12, y + dy + 1, 0xaa13191a);
        g.fill(x + 3, y + 5, x + 4, y + 52, 0x66e6fbf7);
        g.fill(x + 11, y + 5, x + 12, y + 52, 0x6631160e);
        for (int dy : new int[]{1, 52})
            bevel(g, x - 1, y + dy, 16, 4, 0xffac693c, 0xffdaa773, 0xff6f4026);
    }

    static void gauge(GuiGraphicsExtractor g, int x, int y, int value, int max) {
        sprite(g, GAUGE, x, y, 49, 30);
        float reading = max <= 0 ? 0 : Math.clamp((float) value / max, 0, 1);
        g.pose().pushMatrix();
        g.pose().translate(x + 24.5f, y + 23.5f).rotate((reading - .5f) * (float) Math.PI);
        g.fill(-1, -14, 1, 2, 0xff8b331c);
        g.fill(0, -13, 1, 1, 0xffcb5426);
        g.pose().popMatrix();
        bevel(g, x + 22, y + 21, 5, 5, 0xff504433, 0xff836033, INK);
        g.fill(x + 23, y + 22, x + 25, y + 24, 0xffe3b56c);
    }

    static void cradle(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, CRADLE, x, y, 0f, 0f, w, h, 139, 101, 139, 101);
    }

    static void model(GuiGraphicsExtractor g, ItemStack item, int x, int y, int w, int h,
                      float yaw, float pitch, MachinePose pose) {
        cradle(g, x, y, w, h);
        QuiTheme.model(g, item, x, y, w, h, yaw, pitch, false, pose);
    }
}
