package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.StopReason;
import br.com.quantumindustries.menu.SteamEngineMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.block.entity.RotaryConversionBlockEntity.*;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class SteamEngineScreen extends QuiConversionScreen<SteamEngineMenu> {
    public SteamEngineScreen(SteamEngineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.STEAM_ENGINE.get());
    }

    @Override protected void init() {
        super.init();
        if (page == Page.MONITOR) {
            tab("thermal.rpm_down", "−", 270, 65, 18, 17, () -> false, () -> adjustRpm(SteamEngineMenu.RPM_DOWN));
            tab("thermal.rpm_up", "+", 359, 65, 18, 17, () -> false, () -> adjustRpm(SteamEngineMenu.RPM_UP));
        }
    }

    private void adjustRpm(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override String port(Direction face, Direction front) {
        if (face == front.getOpposite()) return "thermal.steam_inlet";
        if (face == front.getClockWise()) return "thermal.output_shaft";
        return "fixed";
    }

    private String status() {
        if (!menu.enabled()) return "steam.disabled";
        if (menu.stopReason() != StopReason.NONE && menu.stopReason() != StopReason.NO_SOURCE) return "thermal.blocked";
        if (menu.throttled()) return "steam.governed";
        if (menu.capacity() > 0 || menu.consumed() > 0) return "running";
        if (menu.rpmTenths() != 0) return "steam.coasting";
        return "thermal.no_steam";
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        String status = status();
        int tint = switch (status) {
            case "running" -> GOOD;
            case "steam.governed" -> POWER;
            case "thermal.blocked" -> HOT;
            default -> IDLE;
        };
        frame(g, tr(status), tint);
        int speed = Math.abs(menu.rpmTenths());
        String actual = decimal(speed / 10d) + " RPM";
        String limit = decimal(menu.limitTenths() / 10d) + " RPM";
        if (page == Page.PORTS) {
            drawPorts(g);
        } else {
            output(g, limit);
            switch (page) {
                case MONITOR -> {
                    meterCard(g, 46, "steam.buffer", menu.reserve() + " / " + STEAM_RESERVE + " uV",
                            menu.reserve(), STEAM_RESERVE, GAS, tr("steam.pressure", menu.pressure()));
                    meterCard(g, 119, "steam.rotation", actual, speed, menu.limitTenths(), MECHANICAL,
                            tr("steam.max_speed", limit));
                    preview(g, 48, tr("steam.use"), menu.consumed() + " uV/t", GAS);
                }
                case SUPPLY -> {
                    section(g, "steam.engine_supply");
                    hint(g, 0, new ItemStack(ModBlocks.STEAM_BOILER.get()), "thermal.steam_inlet",
                            tr("steam.source_hint", direction(front().getOpposite())));
                    hint(g, 1, new ItemStack(ModBlocks.GAS_TRANSPORTER.get()), "steam.pipe", tr("steam.pipe_hint", STEAM_COST));
                    hint(g, 2, new ItemStack(ModBlocks.MECHANICAL_SHAFT_BLOCK.get()), "thermal.output_shaft",
                            tr("steam.shaft_hint", direction(front().getClockWise())));
                }
                case DIAGNOSTICS -> {
                    section(g, "diagnostics");
                    row(g, 0, tr("status"), tr(status), tint);
                    row(g, 1, "steam.use", menu.consumed() + " uV/t", GAS);
                    row(g, 2, "steam.inlet_pressure", menu.pressure() + " kPa", GAS);
                    row(g, 3, "steam.rotation", decimal(menu.rpmTenths() / 10d) + " RPM", MECHANICAL);
                    row(g, 4, "steam.machine_limit", limit, POWER);
                    row(g, 5, tr("thermal.qks_network"), Component.translatable("gui.quantumindustries.mechanical.stop_reason."
                            + menu.stopReason().name().toLowerCase(Locale.ROOT)), TEXT);
                }
                default -> {}
            }
        }
        finish(g, mx, my, pt);
    }

    private void output(GuiGraphicsExtractor g, String limit) {
        panelAt(g, 263, 46, 121, 64);
        fitted(g, tr("steam.governor"), 270, 52, 107, .91f, MUTED);
        String rpm = menu.governor() + " RPM";
        value(g, rpm, 323 - font.width(rpm) / 2, 70, POWER);
        fitted(g, tr("steam.max_speed", limit), 270, 92, 107, .83f, TEXT);
        panelAt(g, 263, 113, 121, 75);
        fitted(g, tr("steam.capacity"), 270, 120, 107, .90f, MUTED);
        value(g, menu.capacity() + " / " + STEAM_CAPACITY + " UM", 270, 133, MECHANICAL);
        bar(g, 270, 147, 107, 8, menu.capacity(), STEAM_CAPACITY, MECHANICAL);
        fitted(g, tr("steam.shaft", direction(front().getClockWise())), 270, 162, 107, .89f, TEXT);
        fitted(g, tr("steam.toggle"), 270, 175, 107, .75f, IDLE);
    }
}
