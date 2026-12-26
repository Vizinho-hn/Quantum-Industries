package br.com.quantumindustries.client.inspection;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.client.gui.WorkshopTheme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.ModList;

public final class InspectionCard {
    private InspectionCard() {}

    /** Reserve space for the default top-center Jade overlay only when the two panels could overlap. */
    public static int top(GuiGraphicsExtractor g, int width) {
        return ModList.get().isLoaded("jade") && width + 148 > g.guiWidth() / 2 ? 56 : 7;
    }

    public static int stateColor(MachineStatusInspectable.State state) {
        return switch (state) {
            case WORKING -> WorkshopTheme.POWER;
            case READY -> WorkshopTheme.GOOD;
            case BLOCKED -> WorkshopTheme.HOT;
            case IDLE -> WorkshopTheme.IDLE;
        };
    }

    /** A row reads "label value". No label makes a line of text, and a fill below zero has no bar. */
    public record Row(Component label, Component value, double fill, int color) {
        public static Row text(Component text, int color) { return new Row(null, text, -1, color); }
    }

    private record Line(FormattedCharSequence label, FormattedCharSequence value, double fill, int color) {
        int height() { return fill < 0 ? 11 : 14; }
    }

    /** One small card in the corner. It only grows to fit its longest row and never reaches the crosshair. */
    public static void draw(GuiGraphicsExtractor g, Minecraft game, List<Row> rows) {
        var font = game.font;
        int limit = Math.min(200, g.guiWidth() / 2 - 40), inner = 84;
        for (var row : rows) inner = Math.max(inner, font.width(row.value()) + (row.label() == null ? 0 : font.width(row.label()) + 10));
        inner = Math.min(inner, limit);
        var lines = new ArrayList<Line>();
        int height = 11;
        for (var row : rows) {
            boolean fits = row.label() == null || font.width(row.label()) + 6 + font.width(row.value()) <= inner;
            if (row.label() != null && fits) {
                lines.add(new Line(row.label().getVisualOrderText(), row.value().getVisualOrderText(), row.fill(), row.color()));
                continue;
            }
            var text = row.label() == null ? row.value() : row.label().copy().append(": ").append(row.value());
            var split = font.split(text, inner);
            for (int i = 0; i < split.size(); i++)
                lines.add(new Line(null, split.get(i), i + 1 == split.size() ? row.fill() : -1, row.color()));
        }
        for (var line : lines) height += line.height();
        int width = inner + 14, top = top(g, width);
        float scale = Math.min(1f, (g.guiHeight() - top - 46f) / height);
        if (scale <= 0) return;
        g.pose().pushMatrix();
        try {
            g.pose().translate(7, top).scale(scale);
            WorkshopTheme.plate(g, 0, 0, width, height);
            int y = 7;
            for (var line : lines) {
                if (line.label() != null) g.text(font, line.label(), 7, y, WorkshopTheme.MUTED, false);
                g.text(font, line.value(), line.label() == null ? 7 : 7 + inner - font.width(line.value()), y,
                        line.label() == null || line.fill() < 0 ? line.color() : WorkshopTheme.TEXT, false);
                if (line.fill() >= 0) {
                    g.fill(7, y + 9, 7 + inner, y + 12, 0xff14110f);
                    int bar = Math.clamp(Math.round(inner * line.fill()), 0, inner);
                    if (line.fill() > 0) g.fill(7, y + 9, 7 + Math.max(1, bar), y + 11, line.color());
                }
                y += line.height();
            }
        } finally {
            g.pose().popMatrix();
        }
    }
}
