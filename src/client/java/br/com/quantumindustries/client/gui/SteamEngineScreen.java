package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.mechanical.StopReason;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.menu.SteamEngineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.RotaryConversionBlockEntity.*;
import static br.com.quantumindustries.menu.SteamEngineMenu.Layout.*;

public final class SteamEngineScreen extends SteamPanelScreen<SteamEngineMenu> {
    public SteamEngineScreen(SteamEngineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.STEAM_ENGINE.get(), WIDTH, HEIGHT);
    }

    @Override protected void init() {
        super.init();
        if (page() != Page.MAIN) return;
        key("panel.slower", SLOWER_X, SLOWER_Y, SLOWER_W, () -> false, () -> press(SteamEngineMenu.RPM_DOWN));
        key("panel.faster", FASTER_X, FASTER_Y, FASTER_W, () -> false, () -> press(SteamEngineMenu.RPM_UP));
    }

    @Override protected Port fixedPort(Direction side) {
        if (side == front().getOpposite()) return new Port("thermal.steam_inlet", ConnectionMode.PULL);
        return side == front().getClockWise() ? new Port("thermal.output_shaft", ConnectionMode.PUSH) : null;
    }

    private Component status() {
        if (!menu.enabled()) return tr("steam.disabled");
        if (menu.stopReason() != StopReason.NONE && menu.stopReason() != StopReason.NO_SOURCE) return tr("thermal.blocked");
        return menu.throttled() || menu.capacity() > 0 || menu.consumed() > 0 ? null
                : tr(menu.rpmTenths() == 0 ? "thermal.no_steam" : "steam.coasting");
    }

    private String speed() { return decimal(Math.abs(menu.rpmTenths()) / 10d) + " RPM"; }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        tank(g, STEAM_X, STEAM_Y, menu.reserve(), STEAM_RESERVE, Fill.STEAM);
        labelMiddle(g, tr("thermal.steam"), STEAM_TEXT_X, STEAM_TEXT_Y, STEAM_TEXT_W, look.pencil());
        labelMiddle(g, Component.literal(menu.consumed() + " uV/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        arrow(g, PROGRESS_X, PROGRESS_Y, Math.abs(menu.rpmTenths()), menu.limitTenths());
        labelMiddle(g, Component.literal(speed()), SPEED_X, SPEED_Y, SPEED_W, look.pencil());
        labelMiddle(g, Component.literal(menu.capacity() + " UM"), POWER_X, POWER_Y, POWER_W, look.soft());
        labelMiddle(g, Component.literal(String.valueOf(menu.governor())), LIMIT_X, LIMIT_Y, LIMIT_W, look.warm());
        labelMiddle(g, tr("panel.limit"), LIMIT_TEXT_X, LIMIT_TEXT_Y, LIMIT_TEXT_W, look.pencil());
        footer(g, STATUS_X, STATUS_Y, STATUS_W, status());
        if (over(STEAM_X, STEAM_Y, STEAM_W, STEAM_H, mx, my))
            tooltip(g, tr("thermal.steam"), Component.literal(menu.reserve() + " / " + STEAM_RESERVE + " uV"), Component.literal(menu.pressure() + " kPa"));
        else if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my))
            tooltip(g, tr("steam.max_speed", decimal(menu.limitTenths() / 10d) + " RPM"));
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        row(g, 0, tr("steam.rotation"), speed());
        row(g, 1, tr("steam.capacity"), menu.capacity() + " / " + STEAM_CAPACITY + " UM");
        row(g, 2, tr("steam.use"), menu.consumed() + " uV/t");
        row(g, 3, tr("steam.inlet_pressure"), menu.pressure() + " kPa");
        heightChoice(g);
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
