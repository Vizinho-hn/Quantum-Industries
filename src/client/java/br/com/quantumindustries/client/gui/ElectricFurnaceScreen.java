package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ElectricFurnaceMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.CAPACITY;
import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.GUI_KEY;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

public final class ElectricFurnaceScreen extends QuiProcessScreen<ElectricFurnaceMenu> {
    public ElectricFurnaceScreen(ElectricFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.ELECTRIC_FURNACE.get());
    }

    @Override
    protected void init() {
        super.init();
        if (connectionControls(menu.position, true)) return;
        tab("overview", null, 9, 34, 77, 15, () -> true, () -> showConnections(false));
        tab("codex_short", null, 9, 52, 77, 15, () -> false, this::openCodex);
        tab("connections", null, 9, 70, 77, 15, () -> false, () -> showConnections(true));
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        var state = menu.operatingState();
        int statusColor = state.processing() ? GOOD : menu.isHeating() ? HOT : IDLE;
        Component status = state.processing() ? tr("running") : menu.isHeating() ? state.label() : tr("standby");
        frame(g, connections ? tr("connections") : status, statusColor);
        if (connections) {
            drawConnections(g);
        } else {
            panelAt(g, 93, 28, 294, 161);
            drawSidebar(g, mx, my);
            drawThermalOverview(g);
            drawEnergy(g);
            drawProcess(g, mx, my);
            drawDiagnostics(g, mx, my, statusColor);
        }
        drawHeater(g);
        finish(g, mx, my, partialTick);
    }

    private void drawSidebar(GuiGraphicsExtractor g, int mx, int my) {
        panelAt(g, 4, 28, 87, 161);
        rule(g, 11, 91, 72);
        text(g, tr("input"), 9, 98, MUTED);
        text(g, tr("output"), 55, 98, MUTED);
        rule(g, 11, 135, 72);
        text(g, tr("status"), 11, 142, MUTED);
        rule(g, 11, 153, 72);
        line(g, menu.operatingState().label(), 11, 159, 73, TEXT, mx, my);
        value(g, menu.thermalEnergyTu() + " TU", 11, 174, HOT);
    }

    private void drawThermalOverview(GuiGraphicsExtractor g) {
        modelAt(g, 98, 32, 116, 75);
        int current = menu.temperatureC();
        int target = menu.requiredTempC();
        temperatureCard(g, "temperature", current, 34, HOT, 0xff442329);
        temperatureCard(g, "target_temperature", target, 72, COLD, 0xff153753);
        g.fill(leftPos + 296, topPos + 49, leftPos + 307, topPos + 50, HOT);
        g.fill(leftPos + 296, topPos + 87, leftPos + 307, topPos + 88, COLD);
        g.fill(leftPos + 306, topPos + 49, leftPos + 307, topPos + 88, CYAN);
        g.fill(leftPos + 306, topPos + 68, leftPos + 317, topPos + 69, CYAN);
        CodexTheme.drawActiveCard(g, leftPos + 317, topPos + 48, 66, 41);
        value(g, "ΔT", 325, 54, MUTED);
        rule(g, 325, 65, 49);
        large(g, (current - target) + " °C", 325, 71, 1.5f, TEXT);

        CodexTheme.drawActiveCard(g, leftPos + 98, topPos + 111, 150, 21);
        text(g, tr("consumption"), 107, 118, MUTED);
        large(g, menu.debitedFe() + " FE/t", 174, 116, 1.35f, POWER);
        panelAt(g, 254, 110, 130, 23);
        text(g, tr("thermal_flow"), 261, 113, MUTED);
        value(g, "+" + menu.heatingRateTu() + " / −" + menu.coolingRateTu() + " TU/t", 261, 123, COLD);
    }

    private void temperatureCard(GuiGraphicsExtractor g, String label, int temperature, int y, int color, int background) {
        panelAt(g, 219, y, 78, 31);
        g.fillGradient(leftPos + 223, topPos + y + 3, leftPos + 293, topPos + y + 28, background, 0xff0a1823);
        g.fill(leftPos + 224, topPos + y + 30, leftPos + 292, topPos + y + 31, color);
        text(g, tr(label), 225, y + 5, color);
        large(g, temperature + " °C", 225, y + 17, 1.2f, TEXT);
    }

    private void drawEnergy(GuiGraphicsExtractor g) {
        panelAt(g, 96, 136, 181, 22);
        text(g, tr("buffer"), 103, 139, MUTED);
        String balance = menu.energy() + " / " + CAPACITY + " FE";
        value(g, balance, 270 - font.width(balance), 139, TEXT);
        bar(g, 103, 148, 167, 7, menu.energy(), CAPACITY, CYAN);
    }

    private void drawProcess(GuiGraphicsExtractor g, int mx, int my) {
        panelAt(g, 96, 160, 181, 29);
        int duration = menu.duration();
        int progress = menu.progress();
        int percent = duration > 0 ? Math.clamp(100 * progress / duration, 0, 100) : 0;
        text(g, tr("progress"), 103, 163, MUTED);
        value(g, percent + "%", 248, 163, TEXT);
        bar(g, 103, 176, 77, 8, progress, duration, CYAN);
        String remaining = menu.operatingState().processing() && duration > 0
                ? decimal(Math.max(0, duration - progress) / 20d) + " s" : "—";
        line(g, tr("remaining", remaining), 188, 176, 84, TEXT, mx, my);

        if (mx >= leftPos + 103 && mx < leftPos + 180 && my >= topPos + 176 && my < topPos + 184) {
            g.setTooltipForNextFrame(tr("cycle", duration > 0 ? decimal(duration / 20d) + " s" : "—"), mx, my);
        }
    }

    private void drawDiagnostics(GuiGraphicsExtractor g, int mx, int my, int statusColor) {
        panelAt(g, 280, 136, 104, 53);
        text(g, tr("diagnostics"), 288, 141, MUTED);
        rule(g, 288, 152, 88);
        diagnostic(g, Component.translatable(GUI_KEY + (menu.isHeating() ? "heater_on" : "heater_off")),
                159, menu.isHeating() ? HOT : IDLE, mx, my);
        diagnostic(g, menu.operatingState().label(), 174, statusColor, mx, my);
    }

    private void diagnostic(GuiGraphicsExtractor g, Component label, int y, int color, int mx, int my) {
        g.fill(leftPos + 288, topPos + y + 1, leftPos + 292, topPos + y + 5, color);
        float scale = Math.min(1f, 82f / Math.max(1, font.width(label)));
        if (scale >= .8f) {
            CodexTheme.drawScaledText(g, font, label.getString(), leftPos + 296, topPos + y, scale, color);
        } else {
            line(g, label, 296, y, 82, color, mx, my);
        }
    }

    private void rule(GuiGraphicsExtractor g, int x, int y, int width) {
        g.fill(leftPos + x, topPos + y, leftPos + x + width, topPos + y + 1, EDGE);
    }

    private void drawHeater(GuiGraphicsExtractor g) {
        text(g, Component.translatable(GUI_KEY + "heater_module"), 301, 201, MUTED);
        if (menu.resistanceMilliOhms() <= 0) return;
        value(g, "R  " + decimal(menu.resistanceMilliOhms() / 1000d) + " Ω", 11, 218, MUTED);
        value(g, "U  " + decimal(menu.terminalMilliVolts() / 1000d) + " V", 11, 232, MUTED);
        value(g, "I  " + decimal(menu.currentMilliAmps() / 1000d) + " A", 11, 246, MUTED);
        value(g, "P  " + decimal(menu.powerMilliWatts() / 1000d) + " W", 11, 260, MUTED);
    }

    private void large(GuiGraphicsExtractor g, String label, int x, int y, float scale, int color) {
        CodexTheme.drawScaledBoldText(g, font, label, leftPos + x, topPos + y, scale, color);
    }
}
