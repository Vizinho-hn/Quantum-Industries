package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.facility.QuartzPattern;
import br.com.quantumindustries.facility.Synchrotron;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;

import static br.com.quantumindustries.client.gui.QuiMachineScreen.tr;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** Local spectrometer. The thin outer track is the real lap. The inner pattern is a prediction. */
final class DiffractionPanel {
    private static final int X = 79, Y = 117, RADIUS = 55;
    private static final String[] PRESETS = {"short", "medium", "reference"};
    private static final String[] COLUMNS = {"plane", "spacing", "angle", "radius"};
    private static final int[] LEFT = {164, 212, 268, 322};
    private final Button[] buttons = new Button[PRESETS.length];
    private final FacilityScreen screen;
    private final Row[][] patterns;
    private int selected = PRESETS.length - 1;
    private record Pixel(int x, int y) {}
    private record Row(int ink, String[] values, double radius, Pixel[] circle) {}

    DiffractionPanel(FacilityScreen screen, Locale locale) {
        this.screen = screen;
        patterns = new Row[PRESETS.length][];
        for (int i = 0; i < patterns.length; i++) {
            patterns[i] = QuartzPattern.PRESETS.get(i).lines.stream().map(line -> {
                double radius = line.radius() / QuartzPattern.RADIUS_MM * RADIUS;
                return new Row(0xff000000 | line.rgb(), new String[]{line.plane(),
                        String.format(locale, "%.3f", line.spacing()), String.format(locale, "%.2f", line.twoTheta()),
                        String.format(locale, "%.1f", line.radius())}, radius, circle(radius));
            }).toArray(Row[]::new);
        }
    }
    void init() {
        for (int i = 0; i < buttons.length; i++) {
            int index = i;
            buttons[i] = screen.tab("diffract." + PRESETS[i], null, 14 + i * 122, 240, 118, 17,
                    () -> selected == index, () -> selected = index);
            buttons[i].visible = false;
        }
    }
    void visible(boolean show) {
        for (var b : buttons) b.visible = show;
    }

    // Generate once at the panel's native pixel scale, including the seven-pixel gap to the progress arc.
    private static Pixel[] circle(double radius) {
        var pixels = new ArrayList<Pixel>();
        int n = (int) Math.ceil(radius);
        for (int y = -n; y <= n; y++) for (int x = -n; x <= n; x++) {
            if (Math.abs(Math.hypot(x, y) - radius) <= .54) pixels.add(new Pixel(x, y));
        }
        return pixels.toArray(Pixel[]::new);
    }
    private static final Pixel[] ARC = new Pixel[180];
    static {
        for (int i = 0; i < ARC.length; i++) {
            double angle = Math.TAU * i / ARC.length;
            ARC[i] = new Pixel((int)Math.round(-RADIUS * Math.sin(angle)), (int)Math.round(-RADIUS * Math.cos(angle)));
        }
    }

    void draw(GuiGraphicsExtractor g, Synchrotron ring, int left, int top, int mx, int my) {
        int x = left + X, y = top + Y;
        int row = -1;
        double pointer = Math.hypot(mx - x, my - y);
        var rows = patterns[selected];
        for (int i = 0; i < rows.length; i++) {
            if (Math.abs(pointer - rows[i].radius) < 1.55 ||
                    mx >= left + 149 && mx < left + 371 && my >= top + 91 + 17*i && my < top + 108 + 17*i) row = i;
        }
        g.fill(x-61, y-61, x+62, y+62, 0xff1e3345);
        g.fill(x-60, y-60, x+61, y+61, 0xff091422);
        for (int i = -4; i <= 4; i++) {
            int d = 12*i, ink = i == 0 ? 0xff355064 : 0xff142435;
            g.fill(x-52, y+d, x+53, y+d+1, ink);
            g.fill(x+d, y-52, x+d+1, y+53, ink);
        }
        int marked = ring.marks() * ARC.length / 4;
        int progress = (int) (ring.statusProgress() * ARC.length);
        for (int i = 0; i < ARC.length; i++) {
            if (i % 45 == 0) continue;
            var p = ARC[i];
            int ink = i < marked ? GOOD : i < progress ? ACCENT : 0xff354353;
            g.fill(x+p.x-1, y+p.y-1, x+p.x+1, y+p.y+1, ink);
        }
        screen.fitted(g, tr("diffract.title"), 150, 58, 142, 1f, TEXT);
        screen.fitted(g, tr("diffract.sectors", ring.marks()), 296, 58, 78, .96f, ring.marks() == 4 ? GOOD : ACCENT);
        g.fill(left+149, top+71, left+371, top+72, 0xff36455b);
        for (int i = 0; i < COLUMNS.length; i++) {
            int start = LEFT[i], end = i + 1 < LEFT.length ? LEFT[i + 1] : 374;
            screen.fitted(g, tr("diffract." + COLUMNS[i]), start, 78, end - start - 3, .96f, MUTED);
            if (mx >= left + start && mx < left + end && my >= top + 74 && my < top + 91)
                g.setTooltipForNextFrame(tr("diffract." + COLUMNS[i] + ".hint"), mx, my);
        }
        for (int i = 0; i < rows.length; i++) {
            Row line = rows[i];
            int shift = row == i ? 1 : 0;
            int ink = row < 0 || i == row ? line.ink : 0xff000000 | (line.ink & 0x00fefefe) >> 1;
            for (Pixel p : line.circle) {
                g.fill(x+p.x-shift, y+p.y-shift, x+p.x+1, y+p.y+1, ink);
            }
            int pos = 96 + i * 17;
            if (row == i || (i & 1) == 0)
                g.fill(left+149, top+pos-4, left+371, top+pos+12, row == i ? 0xff263952 : 0xff151e2b);
            g.fill(left+153, top+pos+1, left+159, top+pos+7, line.ink);
            for (int j = 0; j < LEFT.length; j++)
                screen.value(g, line.values[j], LEFT[j], pos, j == 0 ? line.ink : TEXT);
        }
        g.fill(x-1, y-1, x+2, y+2, 0xfff9f9e3);
        screen.fitted(g, tr("diffract.law"), 150, 168, 220, .96f, COLD);
    }
}
