package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ElectricFurnaceMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.CAPACITY;
import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.GUI_KEY;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class ElectricFurnaceScreen extends QuiProcessScreen<ElectricFurnaceMenu> {
    private enum Page { PROCESS, UPGRADES, INFORMATION }
    private Page page = Page.PROCESS;

    public ElectricFurnaceScreen(ElectricFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.ELECTRIC_FURNACE.get());
    }

    @Override
    protected void init() {
        super.init();
        boolean configuring = connectionControls(menu.position, true);
        menu.showingFaces = configuring || page != Page.PROCESS;
        if (configuring) return;
        tab("process", null, 8, 30, 93, 17, () -> page == Page.PROCESS, () -> select(Page.PROCESS));
        tab("configuration", null, 105, 30, 93, 17, () -> false, () -> showConnections(true));
        tab("upgrades", null, 202, 30, 93, 17, () -> page == Page.UPGRADES, () -> select(Page.UPGRADES));
        tab("information", null, 299, 30, 86, 17, () -> page == Page.INFORMATION, () -> select(Page.INFORMATION));
    }

    private void select(Page next) {
        page = next;
        menu.showingFaces = next != Page.PROCESS;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        var state = menu.operatingState();
        int tint = switch (state) {
            case PROCESSING, RESIDUAL -> GOOD;
            case OUTPUT_FULL, NO_ENERGY -> POWER;
            case HEATING -> HOT;
            case COOLING -> COLD;
            default -> IDLE;
        };
        Component summary = switch (state) {
            case PROCESSING, RESIDUAL -> tr("running");
            case OUTPUT_FULL -> tr("output_full");
            case NO_ENERGY -> tr("no_power");
            default -> state.label();
        };
        frame(g, connections ? tr("connections") : summary, connections ? ACCENT : tint);
        if (connections) {
            drawConnections(g);
        } else if (page == Page.PROCESS) {
            drawProcess(g, tint);
        } else {
            drawDetails(g);
        }
        text(g, Component.translatable(GUI_KEY + "heater_module"), 318, 201, MUTED);
        finish(g, mx, my, partialTick);
    }

    private void drawProcess(GuiGraphicsExtractor g, int tint) {
        panelAt(g, 7, 50, 378, 138);
        panelAt(g, 13, 55, 112, 65);
        panelAt(g, 265, 55, 114, 65);
        text(g, tr("input"), 21, 61, MUTED);
        text(g, tr("output"), 273, 61, MUTED);
        modelAt(g, 141, 55, 108, 65);
        value(g, "»", 130, 86, ACCENT);
        value(g, "»", 253, 86, ACCENT);
        String temperature = menu.temperatureC() + " °C";
        int x = 245 - font.width(temperature);
        panelAt(g, x - 3, 104, font.width(temperature) + 6, 14);
        value(g, temperature, x, 107, HOT);

        int duration = menu.duration();
        int progress = menu.progress();
        int percent = duration > 0 ? Math.clamp(progress * 100 / duration, 0, 100) : 0;
        panelAt(g, 13, 123, 366, 29);
        text(g, tr("progress"), 20, 127, TEXT);
        bar(g, 20, 139, 234, 8, progress, duration, ACCENT);
        value(g, percent + "%", 259, 139, TEXT);
        fitted(g, tr("cycle", duration > 0 ? seconds(duration) : "—"), 287, 127, 86, 1f, MUTED);
        fitted(g, tr("remaining", menu.operatingState().processing() ? seconds(duration - progress) : "—"), 287, 139, 86, 1f, MUTED);

        panelAt(g, 13, 155, 157, 29);
        panelAt(g, 173, 155, 97, 29);
        panelAt(g, 273, 155, 106, 29);
        text(g, tr("energy"), 20, 159, MUTED);
        bar(g, 20, 172, 68, 8, menu.energy(), CAPACITY, ACCENT);
        fitted(g, Component.literal(menu.energy() + " / " + CAPACITY + " FE"), 92, 171, 72, 1f, POWER);
        fitted(g, tr("production"), 180, 159, 84, 1f, MUTED);
        value(g, duration > 0 ? decimal(1200d / duration) + " / min" : "—", 180, 171, POWER);
        text(g, tr("status"), 280, 159, MUTED);
        fitted(g, menu.operatingState().label(), 280, 171, 92, 1f, tint);
    }

    private void drawDetails(GuiGraphicsExtractor g) {
        panelAt(g, 7, 50, 378, 138);
        if (page == Page.UPGRADES) {
            text(g, Component.translatable(GUI_KEY + "heater_module"), 19, 63, TEXT);
            value(g, menu.debitedFe() + " FE/t", 19, 80, POWER);
            if (menu.resistanceMilliOhms() > 0) {
                value(g, "R  " + decimal(menu.resistanceMilliOhms() / 1000d) + " Ω", 19, 99, MUTED);
                value(g, "U  " + decimal(menu.terminalMilliVolts() / 1000d) + " V", 19, 114, MUTED);
                value(g, "I  " + decimal(menu.currentMilliAmps() / 1000d) + " A", 19, 129, MUTED);
                value(g, "P  " + decimal(menu.powerMilliWatts() / 1000d) + " W", 19, 144, MUTED);
            }
        } else {
            text(g, tr("temperature"), 19, 63, MUTED);
            value(g, menu.temperatureC() + " / " + menu.requiredTempC() + " °C", 19, 79, HOT);
            value(g, menu.thermalEnergyTu() + " TU", 19, 94, HOT);
            text(g, tr("thermal_flow"), 19, 113, MUTED);
            value(g, "+" + menu.heatingRateTu() + " / −" + menu.coolingRateTu() + " TU/t", 19, 129, COLD);
            text(g, Component.translatable(GUI_KEY + (menu.isHeating() ? "heater_on" : "heater_off")), 19, 148, TEXT);
        }
        modelAt(g, 191, 60, 178, 117);
    }

    private String seconds(int ticks) {
        return decimal(Math.max(0, ticks) / 20d) + " s";
    }
}
