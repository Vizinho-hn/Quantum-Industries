package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.SteamBoilerMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

/**
 * Steam Boiler dashboard. Follows the shared QUI grid: header, three tabs,
 * a specification sidebar, a centre monitor and a fuel column. Every number
 * comes from the menu (server-owned block entity).
 */
public final class SteamBoilerScreen extends QuiMachineScreen<SteamBoilerMenu> {
    private static final int WATER_CAPACITY=4000, STEAM_CAPACITY=2000, BURN_TICKS=160;
    private static final int LAVA_ENERGY=0xFFFF9A4D;
    private int section;

    public SteamBoilerScreen(SteamBoilerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, ModBlocks.STEAM_BOILER.get().asItem().getDefaultInstance());
    }

    @Override protected void init() {
        super.init();
        if (connectionControls(menu.position, false)) return;
        tab("monitor", null, 5, 28, 124, 14, () -> section == 0, () -> { section = 0; rebuildWidgets(); });
        tab("fuels", null, 131, 28, 124, 14, () -> section == 1, () -> { section = 1; rebuildWidgets(); });
        tab("diagnostics", null, 257, 28, 124, 14, () -> section == 2, () -> { section = 2; rebuildWidgets(); });
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int water = menu.value(0), steam = menu.value(1), fuel = menu.value(2), burn = menu.value(3),
                stateOrd = menu.value(4), pressure = menu.value(5);
        String stateKey;
        switch (stateOrd) {
            case 0 -> stateKey = "thermal.idle";
            case 1 -> stateKey = "thermal.running";
            case 2 -> stateKey = "thermal.output_full";
            default -> stateKey = "thermal.blocked";
        }
        boolean isRunning = stateKey.equals("thermal.running");
        boolean isFull = stateKey.equals("thermal.output_full");
        boolean isBlocked = stateKey.equals("thermal.blocked");
        int stateColor = isRunning ? GOOD : isFull ? POWER : isBlocked ? HOT : MUTED;
        frame(g, tr(stateKey), stateColor);
        if (connections) { drawConnections(g); finish(g, mx, my, pt); return; }

        drawSidebar(g, stateKey, stateColor, water, steam, fuel, burn, pressure);
        drawFuelColumn(g, fuel, burn);
        drawModeFooter(g, steam, pressure);

        if (section == 1) drawFuelTab(g, fuel, burn);
        else if (section == 2) drawDiagnostics(g, stateKey, stateColor, water, steam, fuel, burn, pressure);
        else drawMonitor(g, water, steam, mx, my);
        finish(g, mx, my, pt);
    }

    private void drawSidebar(GuiGraphicsExtractor g, String stateKey, int stateColor,
                             int water, int steam, int fuel, int burn, int pressure) {
        panelAt(g, 6, 44, 90, 144);
        header(g, "thermal.status", 12, 49);
        row(g, 60, tr("thermal.status"), tr(stateKey).getString(), stateColor);
        row(g, 71, tr("thermal.water"), number(water) + " / " + number(WATER_CAPACITY) + " mB", TEXT);
        bar(g, 12, 82, 78, 6, water, WATER_CAPACITY, POWER);
        row(g, 93, tr("thermal.steam"), number(steam) + " / " + number(STEAM_CAPACITY), LAVA_ENERGY);
        bar(g, 12, 104, 78, 6, steam, STEAM_CAPACITY, LAVA_ENERGY);
        row(g, 115, tr("thermal.pressure"), pressure + " kPa", TEXT);
        divider(g, 126);
        header(g, "thermal.fuel", 12, 139);
        scaled(g, fuel + " un.", 12, 150, .62f, TEXT);
        scaled(g, tr("thermal.burn").getString() + ": " + duration(burn), 12, 159, .58f, burn > 0 ? HOT : MUTED);
        bar(g, 12, 168, 78, 4, burn, BURN_TICKS, HOT);
    }

    private void drawFuelColumn(GuiGraphicsExtractor g, int fuel, int burn) {
        panelAt(g, 264, 44, 120, 46);
        header(g, "thermal.coal_fuel", 270, 49);
        scaled(g, fuel + " \u00d7 " + number(160) + " ticks", 270, 64, .62f, TEXT);
        bar(g, 270, 82, 108, 4, burn, BURN_TICKS, HOT);
    }

    private void drawModeFooter(GuiGraphicsExtractor g, int steam, int pressure) {
        panelAt(g, 264, 94, 120, 46);
        header(g, "thermal.output", 270, 99);
        scaled(g, number(steam) + " uV \u00b7 " + pressure + " kPa", 270, 114, .55f, steam > 0 ? GOOD : MUTED);
    }

    private void drawMonitor(GuiGraphicsExtractor g, int water, int steam, int mx, int my) {
        panelAt(g, 100, 44, 160, 64);
        modelAt(g, 106, 45, 148, 62);

        panelAt(g, 100, 112, 160, 86);
        header(g, "thermal.resources", 106, 116);
        row(g, 126, tr("thermal.water"), number(water) + " mB", POWER);
        row(g, 142, tr("thermal.steam"), number(steam) + " uV", LAVA_ENERGY);
    }

    private void drawFuelTab(GuiGraphicsExtractor g, int fuel, int burn) {
        panelAt(g, 100, 44, 160, 144);
        header(g, "fuels", 106, 49);
        g.item(Items.COAL.getDefaultInstance(), leftPos + 106, topPos + 78);
        scaled(g, tr("coal_fuel").getString(), 126, 78, .68f, TEXT);
        scaled(g, fuel + " un. \u00b7 " + number(fuel * 160) + " ticks", 126, 87, .54f, MUTED);
        scaled(g, tr("thermal.burn_remaining").getString() + ": " + duration(burn), 126, 96, .54f, TEXT);
        divider(g, 106);
        scaled(g, tr("thermal.fuel_hint_coal").getString(), 106, 116, .50f, MUTED);
        scaled(g, tr("thermal.fuel_hint_manual").getString(), 106, 126, .50f, MUTED);
        scaled(g, tr("thermal.fuel_hint_auto").getString(), 106, 136, .50f, MUTED);
    }

    private void drawDiagnostics(GuiGraphicsExtractor g, String stateKey, int stateColor,
                                 int water, int steam, int fuel, int burn, int pressure) {
        panelAt(g, 100, 44, 160, 144);
        header(g, "diagnostics", 106, 49);
        diag(g, 64, tr("status"), tr(stateKey).getString(), stateColor);
        diag(g, 75, tr("thermal.water"), number(water) + " / " + number(WATER_CAPACITY) + " mB", POWER);
        diag(g, 86, tr("thermal.steam"), number(steam) + " / " + number(STEAM_CAPACITY) + " uV", LAVA_ENERGY);
        diag(g, 97, tr("thermal.pressure"), pressure + " kPa", TEXT);
        diag(g, 108, tr("coal_fuel"), fuel + " un.", TEXT);
        diag(g, 119, tr("thermal.burn"), burn + " ticks", burn > 0 ? HOT : MUTED);
        diag(g, 130, tr("thermal.autonomy"), duration(fuel * 160), TEXT);
        diag(g, 141, tr("thermal.output"), steam + " uV/t", POWER);
    }

    private String duration(int ticks) {
        int seconds = Math.max(0, ticks) / 20;
        if (seconds <= 0) return "\u2014";
        if (seconds >= 60) return (seconds / 60) + " min " + (seconds % 60) + " s";
        return seconds + " s";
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
