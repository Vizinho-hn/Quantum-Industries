package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.client.gui.WorkshopTheme;
import br.com.quantumindustries.client.inspection.InspectionCard;
import br.com.quantumindustries.energy.GeneratorModel;
import br.com.quantumindustries.inspection.InspectionSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Shift view of the alternator: the power curve on the paper of {@link AlternatorDial} and three gauges. */
final class AlternatorInspectionHud {
    private static final String KEY = "gui.quantumindustries.alternator_hud.";
    private static final int WIDTH = 150, PAD = 6, INNER = WIDTH - 2 * PAD, PLOT = 38, ROW = 11, RESET_HEAT = 40;
    private static final double MAX_RPM = 90;
    private static final int INK = 0xff2b2320, FACE = 0xffe9dcc0, OCHRE = 0xffc79a45, GREEN = 0xff4f9a45, CRIMSON = 0xffc4473a,
            SHADE = 0xff14110f, PAPER = 0xfff4dcb9, MUTED = 0xffaaa096, LIME = 0xff83c66d, COPPER = 0xffd99866, ORANGE = 0xffe68a47,
            RED = 0xffe16555, CYAN = 0xff63b8e8;

    private AlternatorInspectionHud() {}

    /** The snapshot carries the shaft load and is null until the server answers. */
    static void draw(GuiGraphicsExtractor g, Minecraft game, RotaryConversionBlockEntity alternator, InspectionSnapshot shaft) {
        double rpm = Math.abs(alternator.rpm());
        var advice = advice(alternator, rpm);
        var lines = advice == null ? java.util.List.<net.minecraft.util.FormattedCharSequence>of() : game.font.split(advice, INNER);
        int rows = shaft == null ? 2 : 3, left = 6 + PAD, y = InspectionCard.top(g, WIDTH);
        WorkshopTheme.plate(g, 6, y, WIDTH, 32 + PLOT + rows * ROW + (lines.isEmpty() ? 0 : 3 + lines.size() * 10));

        y += 7;
        g.text(game.font, Math.round(rpm) + " RPM", left, y, PAPER, false);
        var reading = AlternatorDial.reading(alternator, rpm);
        g.text(game.font, reading, left + INNER - game.font.width(reading), y, AlternatorDial.color(alternator, rpm), false);

        y += 11;
        curve(g, left, y, rpm);
        y += PLOT + 2;
        g.text(game.font, "50–60", left + at(55) - game.font.width("50–60") / 2, y, LIME, false);
        g.text(game.font, "65", left + at(65) + 4, y, RED, false);

        y += 11;
        if (shaft != null) {
            gauge(g, game, left, y, "shaft", shaft.load() / Math.max(1d, shaft.capacity()), shaft.load() + "/" + shaft.capacity() + " UM",
                    shaft.load() > shaft.capacity() ? RED : COPPER);
            y += ROW;
        }
        int heat = alternator.rotorHeat();
        gauge(g, game, left, y, "rotor", heat / (double) GeneratorModel.MAX_HEAT, heat + "%",
                alternator.isThermalTrip() || heat >= 80 ? RED : heat > RESET_HEAT ? ORANGE : CYAN);
        y += ROW;
        double reserve = alternator.energy() / (double) Math.max(1, alternator.capacity());
        gauge(g, game, left, y, "reserve", reserve, Math.round(reserve * 100) + "%", COPPER);
        y += ROW + 3;
        for (var line : lines) {
            g.text(game.font, line, left, y, ORANGE, false);
            y += 10;
        }
    }

    private static int at(double rpm) { return (int) Math.round(rpm / MAX_RPM * (INNER - 1)); }

    private static int height(double rpm) { return (int) Math.round(GeneratorModel.netRate(rpm) / (double) GeneratorModel.netRate(55) * (PLOT - 6)); }

    private static void curve(GuiGraphicsExtractor g, int x, int y, double rpm) {
        int floor = y + PLOT - 1;
        g.fill(x - 1, y - 1, x + INNER + 1, y + PLOT + 1, SHADE);
        g.fill(x, y, x + INNER, y + PLOT, FACE);
        for (int i = 0; i < INNER; i++) {
            double sample = i * MAX_RPM / (INNER - 1);
            int up = height(sample);
            if (up <= 0) continue;
            int color = sample > 65 ? CRIMSON : sample >= 50 && sample <= 60 ? GREEN : OCHRE;
            g.fill(x + i, floor - up, x + i + 1, floor, color & 0xffffff | 0x60000000);
            g.fill(x + i, floor - up - 1, x + i + 1, floor - up + 1, color);
        }
        g.fill(x, floor, x + INNER, floor + 1, INK);
        double shown = Math.min(rpm, MAX_RPM);
        int px = x + at(shown), py = floor - height(shown);
        g.fill(px, y, px + 1, floor, INK);
        g.fill(px - 2, py - 2, px + 3, py + 3, INK);
        g.fill(px - 1, py - 1, px + 2, py + 2, FACE);
    }

    private static void gauge(GuiGraphicsExtractor g, Minecraft game, int x, int y, String label, double fill, String value, int color) {
        g.text(game.font, Component.translatable(KEY + label), x, y, MUTED, false);
        g.text(game.font, value, x + INNER - game.font.width(value), y, PAPER, false);
        int from = x + 46, to = x + INNER - 48;
        g.fill(from, y + 2, to, y + 6, SHADE);
        if (fill > 0) g.fill(from, y + 2, from + Math.clamp(Math.round((to - from) * fill), 1, to - from), y + 5, color);
    }

    /** Only a stopped or overheating machine gets a line of text. */
    private static Component advice(RotaryConversionBlockEntity alternator, double rpm) {
        if (alternator.isThermalTrip()) return Component.translatable(KEY + "hint.trip");
        if (!alternator.isEnabled()) return Component.translatable(KEY + "hint.disabled");
        if (AlternatorDial.unlit(alternator)) return Component.translatable(KEY + "hint.excitation", GeneratorModel.FIELD_START);
        if (rpm > 65) return Component.translatable(KEY + "hint.heating");
        return rpm < 12 ? Component.translatable(KEY + "hint.low_rpm") : null;
    }
}
