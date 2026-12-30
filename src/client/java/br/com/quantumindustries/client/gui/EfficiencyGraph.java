package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.OperatingCurve;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Share one scale and one response function with the instrument on the block and the Codex. */
public final class EfficiencyGraph {
    private EfficiencyGraph() {}

    public static void draw(GuiGraphicsExtractor g, OperatingCurve curve, int x, int y, int w, int h) {
        for (int i = 1; i <= 4; i++) {
            int u = x + w * i / 4, v = y + h - h * i / 4;
            g.fill(x, v, x + w + 1, v + 1, 0xff21393f);
            g.fill(u, y, u + 1, y + h, 0xff21393f);
        }
        g.fill(x - 1, y, x, y + h + 2, 0xff72939a);
        g.fill(x - 1, y + h + 1, x + w + 1, y + h + 2, 0xff72939a);
        int prev = y + h - h * curve.at(curve.minimum()) / 100;
        for (int i = 0; i <= w; i++) {
            int next = y + h - Math.round(h * curve.sample(i, w) / 100f);
            g.fill(x + i, Math.min(next, prev), x + i + 1, Math.max(next, prev) + 1, 0xff67e6dd);
            prev = next;
        }
        int a = x + Math.round(w * curve.marker()), b = y + h - Math.round(h * curve.percent() / 100f);
        for (int v = b + 4; v <= y + h; v += 3) g.fill(a, v, a + 1, v + 1, 0xffffd581);
        g.fill(a - 3, b - 3, a + 4, b + 4, 0xff0e1c24);
        g.fill(a - 2, b - 2, a + 3, b + 3, 0xffffd581);
        g.fill(a, b, a + 1, b + 1, 0xff633a17);
    }
}
