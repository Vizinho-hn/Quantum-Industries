package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.SteamEngineMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

/**
 * Steam Engine dashboard. Follows the shared QUI grid: header, three tabs,
 * a specification sidebar, a centre monitor and a connections column.
 * Every number comes from the menu (server-owned block entity).
 */
public final class SteamEngineScreen extends QuiMachineScreen<SteamEngineMenu> {
    private static final int STEAM_RESERVE = 100;
    private static final int RPM_MAX = 360;
    private static final int LAVA_ENERGY=0xFFFF9A4D;
    private int section;

    public SteamEngineScreen(SteamEngineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, ModBlocks.STEAM_ENGINE.get().asItem().getDefaultInstance());
    }

    @Override protected void init() {
        super.init();
        if (connectionControls(menu.position, false)) return;
        tab("monitor", null, 5, 28, 124, 14, () -> section == 0, () -> { section = 0; rebuildWidgets(); });
        tab("fuels", null, 131, 28, 124, 14, () -> section == 1, () -> { section = 1; rebuildWidgets(); });
        tab("diagnostics", null, 257, 28, 124, 14, () -> section == 2, () -> { section = 2; rebuildWidgets(); });
        if (section == 0) {
            tab("rpm_down", "\u2212", 214, 152, 16, 14, () -> false, () -> adjustRpm(SteamEngineMenu.RPM_DOWN));
            tab("rpm_up", "+", 234, 152, 16, 14, () -> false, () -> adjustRpm(SteamEngineMenu.RPM_UP));
        }
    }

    private void adjustRpm(int action) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int steamReserve = menu.value(0), rpm = menu.value(1), enabled = menu.value(2),
                rotorHeat = menu.value(3), field = menu.value(4), rpmMax = menu.value(5);
        boolean enabledB = enabled == 1;
        String stateKey = enabledB && rpm > 0 ? "thermal.running"
                : enabledB ? "thermal.idle" : "thermal.blocked";
        boolean isRunning = stateKey.equals("thermal.running");
        boolean isBlocked = stateKey.equals("thermal.blocked");
        int stateColor = isRunning ? GOOD : isBlocked ? HOT : MUTED;
        frame(g, tr(stateKey), stateColor);
        if (connections) { drawConnections(g); finish(g, mx, my, pt); return; }

        drawSidebar(g, stateKey, stateColor, steamReserve, rpm, rotorHeat, field, rpmMax);
        drawModeFooter(g, steamReserve, rpm, rpmMax);

        if (section == 1) drawFuelTab(g, steamReserve);
        else if (section == 2) drawDiagnostics(g, stateKey, stateColor, steamReserve, rpm, rotorHeat, field, rpmMax, enabledB);
        else drawMonitor(g, steamReserve, rpm, rotorHeat, rpmMax, mx, my);
        finish(g, mx, my, pt);
    }

    private void drawSidebar(GuiGraphicsExtractor g, String stateKey, int stateColor,
                             int steamReserve, int rpm, int rotorHeat, int field, int rpmMax) {
        panelAt(g, 6, 44, 90, 144);
        header(g, "thermal.status", 12, 49);
        row(g, 60, tr("thermal.status"), tr(stateKey).getString(), stateColor);
        row(g, 71, tr("thermal.steam"), number(steamReserve) + " / " + number(STEAM_RESERVE) + " uV", LAVA_ENERGY);
        bar(g, 12, 82, 78, 6, steamReserve, STEAM_RESERVE, LAVA_ENERGY);
        row(g, 93, tr("thermal.rpm"), rpm + " / " + rpmMax + " RPM", TEXT);
        bar(g, 12, 104, 78, 6, rpm, rpmMax, rpm >= rpmMax ? HOT : POWER);
        row(g, 115, tr("thermal.heat"), rotorHeat + " \u00b0C", rotorHeat >= 400 ? HOT : TEXT);
        divider(g, 126);
        header(g, "thermal.mechanical", 12, 139);
        scaled(g, tr("thermal.output_shaft").getString(), 12, 150, .62f, TEXT);
        scaled(g, tr("thermal.qks_network").getString(), 12, 159, .62f, TEXT);
    }

    private void drawModeFooter(GuiGraphicsExtractor g, int steamReserve, int rpm, int rpmMax) {
        panelAt(g, 264, 44, 120, 46);
        header(g, "thermal.output", 270, 49);
        boolean atLimit = rpm >= rpmMax;
        scaled(g, atLimit ? tr("thermal.rpm_limit").getString()
                        : tr("thermal.torque").getString() + ": " + rpm + " UM",
                270, 64, .55f, rpm > 0 ? GOOD : MUTED);
        bar(g, 270, 82, 108, 4, steamReserve, STEAM_RESERVE, LAVA_ENERGY);
        scaled(g, "RPM " + rpm + " / " + rpmMax, 270, 90, .50f, atLimit ? HOT : TEXT);
    }

    private void drawMonitor(GuiGraphicsExtractor g, int steamReserve, int rpm, int rotorHeat, int rpmMax, int mx, int my) {
        panelAt(g, 100, 44, 160, 64);
        modelAt(g, 106, 45, 148, 62);

        panelAt(g, 100, 112, 160, 86);
        header(g, "thermal.resources", 106, 116);
        row(g, 126, tr("thermal.steam"), number(steamReserve) + " uV", LAVA_ENERGY);
        row(g, 142, tr("thermal.rpm"), rpm + " RPM", POWER);
        scaled(g, tr("thermal.limit").getString() + ": " + rpmMax + " RPM", 106, 158, .62f, MUTED);
    }

    private void drawFuelTab(GuiGraphicsExtractor g, int steamReserve) {
        panelAt(g, 100, 44, 160, 144);
        header(g, "thermal.input", 106, 49);
        scaled(g, tr("thermal.steam_inlet").getString(), 106, 78, .68f, TEXT);
        scaled(g, number(steamReserve) + " / " + number(STEAM_RESERVE) + " uV", 106, 87, .54f, MUTED);
        divider(g, 97);
        scaled(g, tr("thermal.inlet_hint_rear").getString(), 106, 107, .50f, MUTED);
        scaled(g, tr("thermal.inlet_hint_boiler").getString(), 106, 117, .50f, MUTED);
        scaled(g, tr("thermal.inlet_hint_pipe").getString(), 106, 127, .50f, MUTED);
    }

    private void drawDiagnostics(GuiGraphicsExtractor g, String stateKey, int stateColor,
                                 int steamReserve, int rpm, int rotorHeat, int field, int rpmMax, boolean enabledB) {
        panelAt(g, 100, 44, 160, 144);
        header(g, "diagnostics", 106, 49);
        diag(g, 64, tr("status"), tr(stateKey).getString(), stateColor);
        diag(g, 75, tr("thermal.enabled"), enabledB ? tr("thermal.yes").getString() : tr("thermal.no").getString(), enabledB ? GOOD : MUTED);
        diag(g, 86, tr("thermal.steam"), number(steamReserve) + " / " + number(STEAM_RESERVE) + " uV", LAVA_ENERGY);
        diag(g, 97, tr("thermal.rpm"), rpm + " / " + rpmMax + " RPM", POWER);
        diag(g, 108, tr("thermal.heat"), rotorHeat + " \u00b0C", rotorHeat >= 400 ? HOT : TEXT);
        diag(g, 119, tr("thermal.field"), field + " / 100", field > 0 ? GOOD : MUTED);
        diag(g, 130, tr("thermal.torque"), rpm > 0 ? rpm + " UM" : "\u2014", TEXT);
    }

    private String number(int value) {
        return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')), "%,d", value);
    }

    private void header(GuiGraphicsExtractor g, String key, int x, int y) {
        CodexTheme.drawScaledText(g, font, tr(key).getString().toUpperCase(Locale.ROOT),
                leftPos + x, topPos + y, .66f, MUTED);
    }

    private void scaled(GuiGraphicsExtractor g, String text, int x, int y, float scale, int color) {
        CodexTheme.drawScaledText(g, font, text, leftPos + x, topPos + y, scale, color);
    }

    private void row(GuiGraphicsExtractor g, int y, Component label, String value, int color) {
        CodexTheme.drawScaledText(g, font, label.getString(), leftPos + 12, topPos + y, .66f, MUTED);
        int width = Math.round(font.width(value) * .66f);
        CodexTheme.drawScaledText(g, font, value, leftPos + 90 - width, topPos + y, .66f, color);
    }

    private void diag(GuiGraphicsExtractor g, int y, Component label, String value, int color) {
        CodexTheme.drawScaledText(g, font, label.getString(), leftPos + 106, topPos + y, .68f, MUTED);
        int width = Math.round(font.width(value) * .68f);
        CodexTheme.drawScaledText(g, font, value, leftPos + 254 - width, topPos + y, .68f, color);
    }

    private void divider(GuiGraphicsExtractor g, int y) {
        g.fill(leftPos + 12, topPos + y, leftPos + 90, topPos + y + 1, 0x552E5A70);
    }
}
