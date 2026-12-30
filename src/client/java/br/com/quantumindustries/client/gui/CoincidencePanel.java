package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.PositronTrap;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import static br.com.quantumindustries.client.gui.QuiMachineScreen.tr;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** Two independent scales: a recorded batch pulse and a prediction for the ideal lifetime distribution. */
final class CoincidencePanel {
    private static final int GRAPH_X = 204, GRAPH_Y = 84, W = 160, H = 44;
    private static final int[] WINDOWS = {0, 150, 300, 600};
    private static final int[] CURVE = new int[W + 1];
    static {
        for (int x = 0; x <= W; x++) CURVE[x] = (int) Math.round(H * PositronTrap.acceptance(timeAt(x)));
    }

    private final FacilityScreen screen;
    private final Locale locale;
    private final Button[] choices = new Button[WINDOWS.length];
    private Button replay;
    private int selected;
    private long replayStart = -1, now;

    CoincidencePanel(FacilityScreen screen, Locale locale) {
        this.screen = screen;
        this.locale = locale;
    }

    void init() {
        for (int i = 0; i < choices.length; i++) {
            int index = i;
            String key = i == 0 ? "signal.live" : "signal." + WINDOWS[i];
            choices[i] = screen.tab(key, null, 14 + 65 * i, 240, 62, 17, () -> selected == index && (index != 0 || replayStart < 0),
                    () -> {
                        selected = index;
                        if (index == 0) replayStart = -1;
                    });
        }
        replay = screen.tab("signal.replay", null, 274, 240, 104, 17,
                () -> replayStart >= 0, () -> replayStart = now);
    }

    void visible(boolean show, PositronTrap trap, long time) {
        now = time;
        for (Button button : choices) button.visible = show;
        replay.visible = show;
        replay.active = show && trap.analyzed() > 0 && trap.flash() > 0;
        if (!show || time - replayStart >= 48 || replayStart < trap.flash()) replayStart = -1;
    }

    private static int timeAt(int x) { return Math.round(x * 600f / W); }
    private String percent(int time) {
        return String.format(locale, "%.1f%%", 100 * PositronTrap.acceptance(time));
    }
    private void label(GuiGraphicsExtractor g, Component text, int x, int y, int width, int ink) {
        screen.fitted(g, text, x, y, width, .97f, ink);
    }

    void draw(GuiGraphicsExtractor g, PositronTrap trap, int left, int top, int mx, int my, float partial) {
        int x = mx - left, y = my - top;
        int window = selected == 0 ? trap.window() : WINDOWS[selected];
        boolean hover = x >= GRAPH_X && x <= GRAPH_X + W && y >= GRAPH_Y && y <= GRAPH_Y + H;
        int sample = hover ? timeAt(x - GRAPH_X) : window;
        g.fill(left + 179, top + 56, left + 180, top + 179, 0xff364453);
        label(g, tr("signal.detectors"), 16, 59, 82, TEXT);
        label(g, tr("signal.load", trap.confined(), trap.capacity()), 100, 59, 73, COLD);
        double phase = replayStart >= 0 ? (now - replayStart + partial) / 48
                : trap.flash() > 0 ? (now - trap.flash() + partial) / 14 : -1;
        detectors(g, left + 94, top + 100, phase);
        label(g, tr(replayStart >= 0 ? "signal.playing" : "signal.energy"), 16, 131, 156, ACCENT);
        label(g, tr("signal.reserve", trap.reserve(), PositronTrap.AUTONOMY), 16, 151, 156, TEXT);
        for (int i = 0; i < 20; i++) {
            int px = left + 16 + 8 * i;
            int ink = trap.reserve() < 55 ? HOT : trap.reserve() < 96 ? ACCENT : GOOD;
            g.fill(px, top + 165, px + 6, top + 173,
                    i * PositronTrap.AUTONOMY < 20 * trap.reserve() ? ink : 0xff293848);
        }

        label(g, tr(hover ? "signal.cursor" : selected == 0 ? "signal.window" : "signal.compare", sample),
                189, 59, 185, hover ? COLD : TEXT);
        graph(g, left + GRAPH_X, top + GRAPH_Y, window, hover ? x - GRAPH_X : -1);
        screen.value(g, "0", GRAPH_X, 133, MUTED);
        screen.value(g, "300", GRAPH_X + W / 2 - 8, 133, MUTED);
        screen.value(g, "600 ps", GRAPH_X + W - 25, 133, MUTED);
        label(g, tr("signal.ideal", percent(sample)), 189, 151, 184, COLD);
        label(g, tr("signal.rate", PositronTrap.performance(sample, trap.stability())), 189, 166, 184, GOOD);
        if (x >= 16 && x <= 174 && y >= 74 && y <= 142)
            g.setTooltipForNextFrame(tr("signal.pair", trap.analyzed()), mx, my);
        else if (x >= 189 && x <= 373 && y >= 149 && y <= 178)
            g.setTooltipForNextFrame(tr("signal.law", PositronTrap.LIFETIME_PS), mx, my);
    }

    private static void graph(GuiGraphicsExtractor g, int x, int y, int window, int cursor) {
        int endpoint = Math.round(window * W / 600f);
        g.fill(x - 5, y - 6, x + W + 6, y + H + 3, 0xff091422);
        for (int i = 0; i <= W; i += W / 4) g.fill(x + i, y, x + i + 1, y + H + 1, 0xff26394e);
        for (int i = 0; i <= H; i += H / 4) g.fill(x, y + i, x + W + 1, y + i + 1, 0xff26394e);
        int base = y + H;
        for (int i = 0; i <= W; i++) {
            int line = base - CURVE[i];
            if (i <= endpoint) g.fill(x + i, line, x + i + 1, base + 1, 0x6524899e);
            g.fill(x + i, line - 1, x + i + 1, line + 1, i <= endpoint ? COLD : MUTED);
        }
        int p = cursor < 0 ? endpoint : cursor;
        g.fill(x + p, y - 3, x + p + 1, base + 1, ACCENT);
        g.fill(x + p - 2, base - CURVE[p] - 2, x + p + 3, base - CURVE[p] + 3, 0xffffe6b2);
    }

    private static void detectors(GuiGraphicsExtractor g, int x, int y, double phase) {
        boolean pulse = phase >= 0 && phase < 1;
        boolean hit = pulse && phase >= .52;
        g.fill(x - 78, y - 26, x + 78, y + 25, 0xff091422);
        g.fill(x - 64, y, x + 65, y + 1, 0xff35485b);
        for (int side = -1; side <= 1; side += 2) {
            int sensor = x + 66 * side;
            g.fill(sensor - 7, y - 16, sensor + 8, y + 17, 0xff51637a);
            g.fill(sensor - 5, y - 14, sensor + 6, y + 15, hit ? ACCENT : 0xff2c404e);
            g.fill(sensor - 3, y - 10, sensor + 4, y + 11, hit ? 0xffffedbb : 0xff6967ac);
            for (int i = 9; i < 57; i += 3) {
                int px = x + side * i;
                g.fill(px, y - 1, px + 1, y + 2, 0xff496274);
            }
            for (int i = 0; i < 6; i++) {
                int px = x + (49 - i) * side;
                g.fill(px, y - i, px + 1, y - i + 1, COLD);
                g.fill(px, y + i, px + 1, y + i + 1, COLD);
            }
            if (pulse) {
                int px = x + side * (int) Math.round(57 * Math.min(1, phase / .52));
                g.fill(px - 2, y - 2, px + 3, y + 3, ACCENT);
                g.fill(px - 1, y - 4, px + 2, y + 5, 0xffffefd5);
            }
        }
        g.fill(x - 5, y - 5, x + 6, y + 6, 0xff324458);
        g.fill(x - 3, y - 3, x + 4, y + 4, pulse ? 0xffffedbb : COLD);
    }
}
