package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.energy.ThermalHistory;
import br.com.quantumindustries.menu.PortConfigurationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** One dial, reserve and four recording channels for generators using ThermalHistory. */
abstract class QuiGeneratorScreen<M extends PortConfigurationMenu> extends QuiMachineScreen<M> {
    enum Page { MONITOR, CHARTS, SOURCES, READINGS, AUTOMATION, SPECS }
    Page page = Page.MONITOR;
    private int channel = 3;
    private int window = ThermalHistory.SIZE;

    QuiGeneratorScreen(M menu, Inventory inventory, Component title, Block block) {
        super(menu, inventory, title, block.asItem().getDefaultInstance());
    }

    abstract int count();
    abstract int sample(int channel, int index);
    abstract int powerLimit();
    abstract String channelName(int channel);
    abstract int temperatureLimit();

    void page(String key, Page target, int x, int w) {
        tab(key, null, x, 29, w, 15, () -> page == target, () -> {
            if (page == target) return;
            page = target;
            rebuildWidgets();
        });
    }

    void recorderButtons() {
        if (page == Page.MONITOR) tab("next_metric", "›", 360, 124, 18, 14, () -> false,
                () -> channel = (channel + 1) % ThermalHistory.CHANNELS);
        if (page == Page.MONITOR || page == Page.CHARTS)
            tab("window", window + "s", 390, 137, 20, 17, () -> window == 30, () -> {
                window = window == 30 ? ThermalHistory.SIZE : 30;
                rebuildWidgets();
            });
    }

    void monitor(GuiGraphicsExtractor g, int mx, int my, int powerHundredths, int efficiency,
                 int charge, int capacity, float yaw) {
        modelAt(g, 121, 46, 139, 101, yaw, 20);
        panelAt(g, 121, 150, 139, 38);
        fitted(g, tr("buffer"), 128, 156, 54, .93f, TEXT);
        fitted(g, Component.literal(charge + " / " + capacity), 184, 156, 69, 1f, POWER);
        bar(g, 128, 171, 125, 10, charge, capacity, POWER);
        panelAt(g, 263, 46, 121, 69);
        fitted(g, tr(channelName(3)), 271, 53, 105, 1f, MUTED);
        gauge(g, leftPos + 270, topPos + 65, powerHundredths, powerLimit() * 100);
        String rate = count() == 0 && powerHundredths == 0 ? "—" : decimal(powerHundredths / 100d) + " FE/t";
        fitted(g, Component.literal(rate), 324, 76, 53, 1.1f, GOOD);
        fitted(g, tr("efficiency"), 271, 100, 63, .9f, MUTED);
        fitted(g, Component.literal(decimal(efficiency / 100d) + "%"), 337, 100, 41, .97f, TEXT);
        chart(g, mx, my, channel, 263, 119, 121, true);
    }

    void charts(GuiGraphicsExtractor g, int mx, int my) {
        chart(g, mx, my, 3, 7, 46, 187, false);
        chart(g, mx, my, 2, 197, 46, 187, false);
        chart(g, mx, my, 0, 7, 119, 187, false);
        chart(g, mx, my, 1, 197, 119, 187, false);
    }

    private void chart(GuiGraphicsExtractor g, int mx, int my, int ch, int x, int y, int width, boolean compact) {
        int tint = switch (ch) { case 0 -> HOT; case 1 -> COLD; case 2 -> POWER; default -> GOOD; };
        String unit = ch == 3 ? "FE/t" : ch == 2 ? "%" : "°C";
        double scale = ch >= 2 ? 100d : 1d;
        int count = count(), shown = Math.min(count, window);
        int low = ch == 1 ? -40 : 0;
        int high = switch (ch) {
            case 0 -> temperatureLimit();
            case 1 -> 100;
            case 2 -> 10000;
            default -> powerLimit() * 100;
        };
        int sum = 0, peak = Integer.MIN_VALUE;
        for (int i = count - shown; i < count; i++) {
            int value = sample(ch, i);
            low = Math.min(low, value);
            high = Math.max(high, value);
            peak = Math.max(peak, value);
            sum += value;
        }
        panelAt(g, x, y, width, 69);
        fitted(g, tr(channelName(ch)), x + 7, y + 7, compact ? 85 : 96, .94f, tint);
        if (!compact) fitted(g, Component.literal(window + " s  ·  " + unit), x + 109, y + 7, 70, .9f, MUTED);
        int w = compact ? width - 14 : width - 40;
        int plot = x + width - w - 7;
        if (!compact) {
            fitted(g, Component.literal(String.valueOf((int) (high / scale))), x + 6, y + 21, 25, .86f, MUTED);
            fitted(g, Component.literal(String.valueOf((int) (low / scale))), x + 6, y + 42, 25, .86f, MUTED);
        }
        QuiGraph.draw(g, leftPos + plot, topPos + y + 21, w, 29, count, window,
                i -> sample(ch, i), low, high, tint);
        if (hovered(mx, my, plot, y + 21, w, 29)) {
            int index = count - window + Math.round((mx - leftPos - plot) * (window - 1f) / (w - 1));
            g.setTooltipForNextFrame(index < 0 || index >= count ? tr("no_sample")
                    : tr("recorder.sample", count - index - 1, decimal(sample(ch, index) / scale) + " " + unit), mx, my);
        }
        if (shown == 0) {
            fitted(g, tr("no_sample"), x + 7, y + 55, width - 14, .85f, MUTED);
        } else if (compact) {
            fitted(g, Component.literal(decimal(sample(ch, count - 1) / scale) + " " + unit), x + 7, y + 55, 70, .9f, tint);
            fitted(g, Component.literal(window + " s"), x + 86, y + 55, 29, .9f, MUTED);
        } else {
            fitted(g, tr("recorder.current", decimal(sample(ch, count - 1) / scale)), x + 7, y + 55, 53, .85f, tint);
            fitted(g, tr("mean", decimal(sum / (scale * shown))), x + 65, y + 55, 56, .85f, TEXT);
            fitted(g, tr("peak", decimal(peak / scale)), x + 125, y + 55, 55, .85f, ACCENT);
        }
    }

    boolean hovered(int mx, int my, int x, int y, int w, int h) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h;
    }

    void reading(GuiGraphicsExtractor g, int row, String label, Component reading, int tint) {
        int y = 53 + row * 19;
        if (row % 2 == 0) g.fill(leftPos + 13, topPos + y - 3, leftPos + 378, topPos + y + 12, 0x18dbc79e);
        fitted(g, tr(label), 17, y, 177, .95f, MUTED);
        fitted(g, reading, 201, y, 172, .95f, tint);
    }

    void footer(GuiGraphicsExtractor g, int ambient, int transfer) {
        fitted(g, tr("ambient"), 15, 218, 53, .9f, MUTED);
        fitted(g, Component.literal(ambient + " °C"), 73, 218, 41, .94f, TEXT);
        fitted(g, tr("transfer"), 15, 231, 53, .9f, MUTED);
        fitted(g, Component.literal(transfer + " FE/t"), 73, 231, 41, .94f, POWER);
    }
}
