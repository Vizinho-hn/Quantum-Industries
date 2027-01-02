package br.com.quantumindustries.client.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/** Smooth shapes and text. Edges fade over one pixel of the window and text uses a font of the exact pixel size. */
final class Smooth {
    private static final int[] SIZES = {7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 22, 24, 27, 30, 34, 40, 48};
    private static final Style[] STYLES = new Style[SIZES.length];
    private static final Matrix3x2f FLAT = new Matrix3x2f();
    /** Letter size that stands for the eight lines of the game's own font. */
    private static final float LETTER = 9;
    static {
        for (int i = 0; i < SIZES.length; i++) STYLES[i] = style("px_" + SIZES[i]);
    }
    private Smooth() {}
    private static Style style(String name) {
        return Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("quantumindustries", "flow/" + name)));
    }
    private static int gui() { return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale()); }
    /** Window pixels in one unit of the current pose. */
    static float pixels(GuiGraphicsExtractor g) { return Math.max(.01f, g.pose().m00() * gui()); }

    // ---- Shapes ----

    private static final class Shape implements GuiElementRenderState {
        private final Matrix3x2f pose;
        private final ScreenRectangle scissor;
        private final FloatArrayList points = new FloatArrayList();
        private final IntArrayList colors = new IntArrayList();
        private final Vector2f at = new Vector2f();
        private float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        private ScreenRectangle bounds;
        Shape(GuiGraphicsExtractor g) {
            pose = new Matrix3x2f(g.pose());
            scissor = g.peekScissorStack();
        }
        private void point(float x, float y, int color) {
            pose.transformPosition(x, y, at);
            points.add(at.x);
            points.add(at.y);
            colors.add(color);
            left = Math.min(left, at.x);
            right = Math.max(right, at.x);
            top = Math.min(top, at.y);
            bottom = Math.max(bottom, at.y);
        }
        /** The back of a face is not drawn, so every quad keeps the same turn. */
        void quad(float ax, float ay, int a, float bx, float by, int b, float cx, float cy, int c, float dx, float dy, int d) {
            boolean turned = (cx - ax) * (dy - by) - (dx - bx) * (cy - ay) > 0;
            point(ax, ay, a);
            if (turned) point(dx, dy, d); else point(bx, by, b);
            point(cx, cy, c);
            if (turned) point(bx, by, b); else point(dx, dy, d);
        }
        void send(GuiGraphicsExtractor g) {
            if (colors.isEmpty()) return;
            int x = (int) Math.floor(left), y = (int) Math.floor(top);
            bounds = new ScreenRectangle(x, y, (int) Math.ceil(right) - x, (int) Math.ceil(bottom) - y);
            if (scissor != null) bounds = scissor.intersection(bounds);
            if (bounds != null) g.submitGuiElementRenderState(this);
        }
        @Override public void buildVertices(VertexConsumer out) {
            for (int i = 0; i < colors.size(); i++)
                out.addVertexWith2DPose(FLAT, points.getFloat(2*i), points.getFloat(2*i + 1)).setColor(colors.getInt(i));
        }
        @Override public RenderPipeline pipeline() { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
        @Override public ScreenRectangle scissorArea() { return scissor; }
        @Override public ScreenRectangle bounds() { return bounds; }
    }
    private static int clear(int color) { return color & 0xffffff; }
    static int fade(int color, float part) { return Math.round((color >>> 24) * part) << 24 | color & 0xffffff; }
    /** The same color a little closer to white, for the top of a card. */
    static int lift(int color) { return mix(color, 0xffffffff, .09f); }
    private static int mix(int a, int b, float t) {
        if (a == b) return a;
        int out = 0;
        for (int s = 0; s < 32; s += 8) out |= Math.round((a >>> s & 255) * (1 - t) + (b >>> s & 255) * t) << s;
        return out;
    }

    static void round(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int color) { round(g, x, y, w, h, r, color, color); }
    /** Rounded plate, with its color running from top to bottom. */
    static void round(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        float px = pixels(g), half = .5f / px;
        r = Math.min(r, Math.min(w, h) / 2);
        int steps = Math.clamp((int) Math.ceil(Math.sqrt(r * px) * 1.4), 1, 12), n = 4 * (steps + 1);
        var shape = new Shape(g);
        float mx = x + w/2, my = y + h/2;
        int middle = mix(top, bottom, .5f);
        float[] ix = new float[n], iy = new float[n], ox = new float[n], oy = new float[n];
        int[] ink = new int[n];
        for (int i = 0; i < n; i++) {
            int corner = i / (steps + 1);
            double angle = Math.PI / 2 * (corner + (i % (steps + 1)) / (double) steps);
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            float cx = corner == 0 || corner == 3 ? x + w - r : x + r, cy = corner < 2 ? y + h - r : y + r;
            // A sharp corner would lose its fade, so the radius never goes under half a pixel.
            float in = Math.max(0, r - half), out = r + half, lost = Math.max(0, half - r);
            ix[i] = cx + cos * in - Math.signum(cx - mx) * lost;
            iy[i] = cy + sin * in - Math.signum(cy - my) * lost;
            ox[i] = cx + cos * out;
            oy[i] = cy + sin * out;
            ink[i] = mix(top, bottom, Math.clamp((iy[i] - y) / h, 0f, 1f));
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            shape.quad(mx, my, middle, ix[i], iy[i], ink[i], ix[j], iy[j], ink[j], mx, my, middle);
            shape.quad(ix[i], iy[i], ink[i], ox[i], oy[i], clear(ink[i]), ox[j], oy[j], clear(ink[j]), ix[j], iy[j], ink[j]);
        }
        shape.send(g);
    }
    /** Plate with an outline. The outline keeps a whole number of window pixels. */
    static void frame(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float line, int edge, int top, int bottom) {
        float px = pixels(g), t = Math.max(1, Math.round(line * px)) / px;
        round(g, x, y, w, h, r, edge);
        round(g, x + t, y + t, w - 2*t, h - 2*t, Math.max(0, r - t), top, bottom);
    }
    static void frame(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int edge, int fill) {
        frame(g, x, y, w, h, r, .6f, edge, fill, fill);
    }
    static void disc(GuiGraphicsExtractor g, float x, float y, float r, int color) { round(g, x - r, y - r, 2*r, 2*r, r, color); }

    /** Line through the points x, y, x, y... Its ends are cut square. */
    static void line(GuiGraphicsExtractor g, float[] p, float width, int color) { line(g, p, width, color, .5f / pixels(g), color); }
    /** Soft light along a line. */
    static void glow(GuiGraphicsExtractor g, float[] p, float width, int color) { line(g, p, 0, color, width / 2, color); }
    private static void line(GuiGraphicsExtractor g, float[] p, float width, int color, float soft, int end) {
        int n = p.length / 2;
        if (n < 2) return;
        boolean closed = n > 3 && p[0] == p[2*n - 2] && p[1] == p[2*n - 1];
        float in = Math.max(0, width/2 - soft), out = width/2 + soft;
        // A line thinner than one pixel gets paler instead of thinner.
        if (width > 0 && width/2 < soft) color = fade(color, width / 2 / soft);
        var shape = new Shape(g);
        float[] nx = new float[n], ny = new float[n];
        for (int i = 0; i < n; i++) {
            int a = i > 0 ? i - 1 : closed ? n - 2 : 0, b = i < n - 1 ? i + 1 : closed ? 1 : n - 1;
            float ax = p[2*i] - p[2*a], ay = p[2*i + 1] - p[2*a + 1], bx = p[2*b] - p[2*i], by = p[2*b + 1] - p[2*i + 1];
            float al = (float) Math.hypot(ax, ay), bl = (float) Math.hypot(bx, by);
            if (al == 0) { ax = bx; ay = by; al = bl; }
            if (bl == 0) { bx = ax; by = ay; bl = al; }
            if (al == 0) return;
            float x = -ay/al - by/bl, y = ax/al + bx/bl, length = (float) Math.hypot(x, y);
            if (length < .01f) { x = -ay/al; y = ax/al; length = 1; }
            x /= length;
            y /= length;
            // Widen the turn so both sides keep the same thickness.
            float miter = Math.min(2.2f, 1 / Math.max(.1f, Math.abs(x * -ay/al + y * ax/al)));
            nx[i] = x * miter;
            ny[i] = y * miter;
        }
        int none = clear(end);
        for (int i = 0; i + 1 < n; i++) {
            float x = p[2*i], y = p[2*i + 1], u = p[2*i + 2], v = p[2*i + 3];
            int j = i + 1;
            if (in > 0) shape.quad(x - nx[i]*in, y - ny[i]*in, color, x + nx[i]*in, y + ny[i]*in, color, u + nx[j]*in, v + ny[j]*in, color, u - nx[j]*in, v - ny[j]*in, color);
            for (int side = -1; side < 2; side += 2) shape.quad(x + side*nx[i]*in, y + side*ny[i]*in, color, x + side*nx[i]*out, y + side*ny[i]*out, none,
                    u + side*nx[j]*out, v + side*ny[j]*out, none, u + side*nx[j]*in, v + side*ny[j]*in, color);
        }
        shape.send(g);
    }
    /** Points of an S from one height to another. */
    static float[] bend(float x, float y, float u, float v) {
        int n = x == u ? 2 : 22;
        float[] p = new float[2*n];
        float middle = (y + v) / 2, pull = (v - y) * .1f;
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1), s = 1 - t;
            p[2*i] = s*s*s*x + 3*s*s*t*x + 3*s*t*t*u + t*t*t*u;
            p[2*i + 1] = s*s*s*y + 3*s*s*t*(middle + pull) + 3*s*t*t*(middle - pull) + t*t*t*v;
        }
        return p;
    }
    /** Point at a part of the length, from zero to one. */
    static float[] along(float[] p, float part) {
        float length = 0;
        for (int i = 2; i < p.length; i += 2) length += (float) Math.hypot(p[i] - p[i-2], p[i+1] - p[i-1]);
        float left = length * part;
        for (int i = 2; i < p.length; i += 2) {
            float step = (float) Math.hypot(p[i] - p[i-2], p[i+1] - p[i-1]);
            if (left <= step && step > 0) return new float[]{p[i-2] + (p[i] - p[i-2]) * left/step, p[i-1] + (p[i+1] - p[i-1]) * left/step, length};
            left -= step;
        }
        return new float[]{p[p.length - 2], p[p.length - 1], length};
    }
    static void dashes(GuiGraphicsExtractor g, float[] p, float width, float on, float off, int color) {
        float length = along(p, 0)[2];
        int count = Math.max(1, Math.round((length + off) / (on + off)));
        for (int i = 0; i < count; i++) {
            float a = i * (on + off) / length, b = Math.min(1, a + on / length);
            if (a >= 1) return;
            var from = along(p, a);
            var middle = along(p, (a + b) / 2);
            var to = along(p, b);
            line(g, new float[]{from[0], from[1], middle[0], middle[1], to[0], to[1]}, width, color);
        }
    }
    /** Sheet of small dots that moves together with what is drawn on it. */
    static void dots(GuiGraphicsExtractor g, float x, float y, float w, float h, float step, float shiftX, float shiftY, int color) {
        float size = Math.max(1, Math.round(pixels(g) * .7f)) / pixels(g);
        var shape = new Shape(g);
        for (float i = x + Math.floorMod(Math.round(shiftX * 16), Math.round(step * 16)) / 16f; i < x + w; i += step)
            for (float j = y + Math.floorMod(Math.round(shiftY * 16), Math.round(step * 16)) / 16f; j < y + h; j += step)
                shape.quad(i, j, color, i, j + size, color, i + size, j + size, color, i + size, j, color);
        shape.send(g);
    }

    // ---- Text ----

    private static boolean covered(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < 0x180 || c >= 0x400 && c < 0x460 || c >= 0x2010 && c < 0x2040 || "→←↑↓−×≤≥≈∞₂".indexOf(c) >= 0) continue;
            return false;
        }
        return true;
    }
    private static Component letters(String text, int size) { return Component.literal(text).withStyle(STYLES[size]); }
    private static int size(float pixels) {
        int i = SIZES.length - 1;
        while (i > 0 && SIZES[i] > pixels + .25f) i--;
        return i;
    }
    static float width(GuiGraphicsExtractor g, String text, float scale) {
        var font = Minecraft.getInstance().font;
        if (!covered(text)) return font.width(text) * scale;
        float px = pixels(g);
        return font.width(letters(text, size(LETTER * scale * px))) / px;
    }
    static void text(GuiGraphicsExtractor g, String text, float x, float y, float scale, int color) { text(g, text, x, y, scale, Float.MAX_VALUE, color, false); }
    /** Shrinks to three quarters to fit and then cuts the end. */
    static void text(GuiGraphicsExtractor g, String text, float x, float y, float scale, float room, int color, boolean shadow) {
        if (text.isEmpty() || room <= 0) return;
        var font = Minecraft.getInstance().font;
        var pose = g.pose();
        float px = pixels(g);
        pose.pushMatrix();
        if (!covered(text)) {
            float fit = Math.min(scale, room / Math.max(1, font.width(text)));
            pose.translate(x, y + (scale - fit) * 4).scale(fit);
            g.text(font, text, 0, 0, color, shadow);
            pose.popMatrix();
            return;
        }
        int full = size(LETTER * scale * px), least = size(LETTER * scale * px * .75f), i = full;
        while (i > least && font.width(letters(text, i)) > room * px) i--;
        if (font.width(letters(text, i)) > room * px) {
            int end = text.length();
            while (end > 1 && font.width(letters(text.substring(0, end).strip() + "…", i)) > room * px) end--;
            text = text.substring(0, end).strip() + "…";
        }
        // Letters stand on whole window pixels, with the base line where the game's font has it.
        float baseline = y + 7.4f * scale - (SIZES[full] - SIZES[i]) * .2f / px;
        var at = pose.transformPosition(x, baseline, new Vector2f());
        int s = gui();
        float sx = Math.round(at.x * s) / (float) s, sy = Math.round(at.y * s) / (float) s;
        pose.translate(x + (sx - at.x) * s / px, baseline + (sy - at.y) * s / px).scale(1 / px);
        g.text(font, letters(text, i), 0, -7, color, shadow);
        pose.popMatrix();
    }

    /** The same letters for the game's own text fields. */
    static Font font() {
        var real = Minecraft.getInstance().font;
        var style = style("gui_" + Math.min(6, gui()));
        return new Font(new Font.Provider() {
            @Override public net.minecraft.client.gui.GlyphSource glyphs(FontDescription description) { throw new IllegalStateException(); }
            @Override public net.minecraft.client.gui.font.glyphs.EffectGlyph effect() { throw new IllegalStateException(); }
        }) {
            private FormattedCharSequence dress(FormattedCharSequence text) {
                return sink -> text.accept((i, old, point) -> sink.accept(i, old.withFont(style.getFont()), point));
            }
            @Override public int width(String text) { return real.width(Component.literal(text).withStyle(style)); }
            @Override public int width(net.minecraft.network.chat.FormattedText text) { return width(text.getString()); }
            @Override public int width(FormattedCharSequence text) { return real.width(dress(text)); }
            @Override public String plainSubstrByWidth(String text, int width) { return real.getSplitter().plainHeadByWidth(text, width, style); }
            @Override public String plainSubstrByWidth(String text, int width, boolean end) {
                return end ? real.getSplitter().plainTailByWidth(text, width, style) : plainSubstrByWidth(text, width);
            }
            @Override public PreparedText prepareText(String text, float x, float y, int color, boolean shadow, int back) {
                return real.prepareText(FormattedCharSequence.forward(text, style), x, y, color, shadow, false, back);
            }
            @Override public PreparedText prepareText(FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int back) {
                return real.prepareText(dress(text), x, y, color, shadow, empty, back);
            }
        };
    }

    // ---- Icons ----

    /** Drawn in a square of ten units. Returns false when there is no smooth version. */
    static boolean icon(GuiGraphicsExtractor g, VisorScreen.Icon icon, float x, float y, int ink) {
        float[][] lines = switch (icon) {
            case PLAY -> new float[][]{{3, 1.8f, 8.2f, 5, 3, 8.2f, 3, 1.8f}};
            case PAUSE -> new float[][]{{3.2f, 2, 3.2f, 8}, {6.8f, 2, 6.8f, 8}};
            case FAST -> new float[][]{{1.5f, 2, 4.7f, 5, 1.5f, 8}, {5.5f, 2, 8.7f, 5, 5.5f, 8}};
            case OUT -> new float[][]{{5, 6.6f, 5, 1.4f}, {2.7f, 3.6f, 5, 1.3f, 7.3f, 3.6f}, {1.4f, 6.2f, 1.4f, 8.7f, 8.6f, 8.7f, 8.6f, 6.2f}};
            case NET -> new float[][]{{5, 2, 5, 5}, {1.9f, 7.8f, 1.9f, 5, 8.1f, 5, 8.1f, 7.8f}};
            case COUNT -> new float[][]{{1.4f, 2.4f, 8.6f, 2.4f}, {1.4f, 5, 6.3f, 5}, {1.4f, 7.6f, 4, 7.6f}};
            case NAME -> new float[][]{{.8f, 8, 3.1f, 2, 5.4f, 8}, {1.6f, 6.1f, 4.6f, 6.1f}, {8, 2, 8, 8}, {6.6f, 6.6f, 8, 8.1f, 9.4f, 6.6f}};
            case ALL -> new float[][]{{1.5f, 1.5f, 4.2f, 1.5f, 4.2f, 4.2f, 1.5f, 4.2f, 1.5f, 1.5f}, {5.8f, 1.5f, 8.5f, 1.5f, 8.5f, 4.2f, 5.8f, 4.2f, 5.8f, 1.5f},
                    {1.5f, 5.8f, 4.2f, 5.8f, 4.2f, 8.5f, 1.5f, 8.5f, 1.5f, 5.8f}, {5.8f, 5.8f, 8.5f, 5.8f, 8.5f, 8.5f, 5.8f, 8.5f, 5.8f, 5.8f}};
            case BOX -> new float[][]{{1.5f, 2, 8.5f, 2, 8.5f, 8.2f, 1.5f, 8.2f, 1.5f, 2}, {1.5f, 4.6f, 8.5f, 4.6f}, {5, 4.6f, 5, 6.2f}};
            case CRAFT -> new float[][]{{5, 1.6f, 5, 8.4f}, {1.6f, 5, 8.4f, 5}};
            case ATOM -> new float[][]{orbit(.8f), orbit(-.8f)};
            default -> null;
        };
        if (lines == null) return false;
        for (var line : lines) {
            var p = line.clone();
            for (int i = 0; i < p.length; i += 2) {
                p[i] += x;
                p[i + 1] += y;
            }
            line(g, p, 1.1f, ink);
        }
        if (icon == VisorScreen.Icon.ATOM) disc(g, x + 5, y + 5, 1, ink);
        if (icon == VisorScreen.Icon.NET) {
            disc(g, x + 5, y + 1.9f, 1.4f, ink);
            disc(g, x + 1.9f, y + 8, 1.4f, ink);
            disc(g, x + 8.1f, y + 8, 1.4f, ink);
        }
        return true;
    }
    private static float[] orbit(float turn) {
        float[] p = new float[2 * 25];
        for (int i = 0; i < 25; i++) {
            double a = i % 24 * Math.PI / 12, u = 4.6 * Math.cos(a), v = 1.7 * Math.sin(a);
            p[2*i] = (float) (5 + u * Math.cos(turn) - v * Math.sin(turn));
            p[2*i + 1] = (float) (5 + u * Math.sin(turn) + v * Math.cos(turn));
        }
        return p;
    }
}
