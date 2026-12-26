package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.render.MachinePose;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Readings, glass and keys of the machine panels. {@link Stage} gives the colours of the frame. The dial comes from tools/render-machine-view.py. */
public final class WorkshopTheme {
    public static final int TEXT = 0xffd9e1ea, MUTED = 0xff9aa7b8, ACCENT = 0xfff0c069,
            POWER = 0xfff0c069, GOOD = 0xff86cf86, HOT = 0xfff08a78, COLD = 0xff7cc3df,
            IDLE = 0xff8a96a8, MECHANICAL = 0xffe0a574, GAS = 0xffb9c5d3;
    private static final int INK = 0xfffff3e6, SHADOW = 0xff12151b;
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
        var stage = Stage.current();
        stage.window(g, x, y, 416, 282);
        g.fill(x + 8, y + 25, x + 408, y + 26, stage.key);
        g.fill(x + 8, y + 192, x + 408, y + 193, stage.key);
    }

    static void book(GuiGraphicsExtractor g, int x, int y) {
        sprite(g, BOOK, x, y, 14, 12);
    }

    static void slot(GuiGraphicsExtractor g, int x, int y) {
        var stage = Stage.current();
        g.fill(x - 1, y - 1, x + 17, y + 17, stage.slotLight);
        g.fill(x - 1, y - 1, x + 16, y + 16, stage.slotDark);
        g.fill(x, y, x + 16, y + 16, stage.slot);
    }

    private static void bevel(GuiGraphicsExtractor g, int x, int y, int w, int h,
                              int body, int light, int dark) {
        g.fill(x, y, x + w, y + h, body);
        g.fill(x, y, x + w, y + 1, light);
        g.fill(x, y + 1, x + 1, y + h, light);
        g.fill(x + 1, y + h - 1, x + w, y + h, dark);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, dark);
    }

    /** Small plate for the readings over the world. Keep the centre clear for the machine itself. */
    public static void plate(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (w < 7 || h < 7) return;
        Stage.current().window(g, x, y, w, h);
    }

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (w < 5 || h < 5) return;
        bevel(g, x, y, w, h, 0xff0b1017, SHADOW, Stage.current().rim);
    }

    static int button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean down, boolean hover) {
        var stage = Stage.current();
        g.fill(x, y, x + w, y + h, SHADOW);
        if (down) {
            bevel(g, x + 1, y + 1, w - 2, h - 2, stage.on, stage.onLight, stage.onDark);
            return INK;
        }
        bevel(g, x + 1, y + 1, w - 2, h - 2, !active ? stage.dark : hover ? stage.hover : stage.key,
                !active ? stage.key : stage.light, stage.dark);
        return active ? TEXT : 0xff6d7889;
    }

    public static void lamp(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 2, y + 2, x + 7, y + 7, color);
        g.fill(x + 2, y + 6, x + 7, y + 7, 0x50000000);
        g.fill(x + 6, y + 2, x + 7, y + 6, 0x50000000);
    }

    public static void meter(GuiGraphicsExtractor g, int x, int y, int w, int h, int value, int max, int color) {
        if (w < 5 || h < 3) return;
        int inset = h < 6 ? 1 : 2;
        int filled = max <= 0 ? 0 : (int) Math.clamp((long) value * (w - 4) / max, 0, w - 4);
        g.fill(x + 2, y + inset, x + w - 2, y + h - inset, 0xff232b36);
        if (filled > 0) {
            g.fill(x + 2, y + inset, x + 2 + filled, y + h - inset, color);
            if (h >= 5) {
                g.fill(x + 2, y + inset, x + 2 + filled, y + inset + 1, 0x50ffffff);
                g.fill(x + 2, y + h - inset - 1, x + 2 + filled, y + h - inset, 0x38000000);
            }
        }
    }

    static void sightGlass(GuiGraphicsExtractor g, int x, int y, int value, int max, int tint) {
        int height = max <= 0 ? 0 : Math.clamp(Math.round(value * 47f / max), 0, 47);
        bevel(g, x, y, 14, 57, 0xff0b1017, SHADOW, Stage.current().rim);
        g.fill(x + 2, y + 5, x + 12, y + 52, 0xff232b36);
        if (height > 0) {
            g.fill(x + 2, y + 52 - height, x + 12, y + 52, tint);
            g.fill(x + 2, y + 52 - height, x + 12, y + 53 - height, 0x90ffffff);
        }
        for (int dy = 5; dy <= 52; dy += 6)
            g.fill(x + (dy % 12 == 5 ? 7 : 9), y + dy, x + 12, y + dy + 1, 0xaa13191a);
        g.fill(x + 3, y + 5, x + 4, y + 52, 0x66e6fbf7);
        g.fill(x + 11, y + 5, x + 12, y + 52, 0x6631160e);
    }

    static void gauge(GuiGraphicsExtractor g, int x, int y, int value, int max) {
        sprite(g, GAUGE, x, y, 49, 30);
        float reading = max <= 0 ? 0 : Math.clamp((float) value / max, 0, 1);
        g.pose().pushMatrix();
        g.pose().translate(x + 24.5f, y + 23.5f).rotate((reading - .5f) * (float) Math.PI);
        g.fill(-1, -14, 1, 2, 0xffa85d38);
        g.fill(0, -13, 1, 1, 0xfff0c069);
        g.pose().popMatrix();
        bevel(g, x + 22, y + 21, 5, 5, Stage.current().body, Stage.current().light, SHADOW);
        g.fill(x + 23, y + 22, x + 25, y + 24, 0xffb9c5d3);
    }

    static void cradle(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        panel(g, x, y, w, h);
    }

    static void model(GuiGraphicsExtractor g, ItemStack item, int x, int y, int w, int h,
                      float yaw, float pitch, MachinePose pose) {
        cradle(g, x, y, w, h);
        QuiTheme.model(g, item, x, y, w, h, yaw, pitch, false, pose);
    }
}
