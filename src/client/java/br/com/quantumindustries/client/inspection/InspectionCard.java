package br.com.quantumindustries.client.inspection;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.client.gui.WorkshopTheme;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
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

    public static void draw(GuiGraphicsExtractor g, Minecraft game, BlockEntity machine, List<Component> readings) {
        int width = Math.clamp(g.guiWidth() / 2 - 18, 156, 206);
        int color = machine instanceof MachineStatusInspectable status
                ? stateColor(status.statusState()) : WorkshopTheme.ACCENT;
        int top = top(g, width);
        var title = game.font.split(machine.getBlockState().getBlock().getName(), width - 45);
        var lines = readings.stream().flatMap(t -> game.font.split(t, width - 16).stream()).toList();
        int header = Math.max(22, title.size() * 10 + 6);
        int height = header + 13 + lines.size() * 10;
        float scale = Math.min(1f, Math.min((g.guiWidth() / 2f - 14) / width,
                (g.guiHeight() - top - 46f) / height));
        if (scale <= 0) return;
        g.pose().pushMatrix();
        try {
            g.pose().translate(7, top).scale(scale);
            WorkshopTheme.plate(g, 0, 0, width, height);
            WorkshopTheme.lamp(g, width - 16, (header - 9) / 2 + 1, color);
            g.item(machine.getBlockState().getBlock().asItem().getDefaultInstance(), 5, (header - 16) / 2);
            int y = (header - title.size() * 10) / 2 + 1;
            for (var line : title) {
                g.text(game.font, line, 25, y, WorkshopTheme.TEXT, false);
                y += 10;
            }
            g.fill(7, header, width - 7, header + 1, WorkshopTheme.EDGE);
            y = header + 5;
            for (var line : lines) {
                g.text(game.font, line, 7, y, y == header + 5 ? color : WorkshopTheme.MUTED, false);
                y += 10;
            }
        } finally {
            g.pose().popMatrix();
        }
    }
}
