package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ElectricFurnaceMenu;
import br.com.quantumindustries.logistics.MachineFaces;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.CAPACITY;
import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.GUI_KEY;
import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.HEATER_SLOT;
import static br.com.quantumindustries.menu.ElectricFurnaceMenu.Layout.*;

public final class ElectricFurnaceScreen extends PanelScreen<ElectricFurnaceMenu> {
    public ElectricFurnaceScreen(ElectricFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.ELECTRIC_FURNACE.get(), WIDTH, HEIGHT);
    }

    @Override protected Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        tube(g, ENERGY_X, ENERGY_Y, menu.energy(), CAPACITY);
        label(g, Component.literal(menu.debitedFe() + " FE/t"), RATE_X, RATE_Y, RATE_W, PENCIL);
        slot(g, INPUT_X, INPUT_Y, true);
        slot(g, OUTPUT_X, OUTPUT_Y, true);
        slot(g, HEATER_X, HEATER_Y, false);
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.progress(), menu.duration());
        thermometer(g, TEMPERATURE_X, TEMPERATURE_Y - 5);
        label(g, Component.literal(menu.temperatureC() + " °C"), TEMPERATURE_X + 12, TEMPERATURE_Y, TEMPERATURE_W - 12, PENCIL);
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, PENCIL);
        var status = status();
        if (status != null) labelRight(g, status, STATUS_X + STATUS_W, STATUS_Y, STATUS_W, blocked() ? ALERT : WARM);
        hints(g, mx, my);
    }

    private boolean blocked() {
        return switch (menu.operatingState()) {
            case NO_ENERGY, OUTPUT_FULL, LOCKED -> true;
            default -> false;
        };
    }

    /** Only what the drawing does not show. The heat swings around the melting point, so a batch in progress says nothing. */
    private Component status() {
        return switch (menu.operatingState()) {
            case NO_ENERGY -> tr(powered() ? "no_power" : "no_open_side");
            case OUTPUT_FULL -> tr("output_full");
            case LOCKED -> menu.operatingState().label();
            case HEATING -> menu.progress() > 0 ? null : menu.operatingState().label();
            default -> null;
        };
    }

    /** A new machine starts with every side closed, so a cable beside it does nothing yet. */
    private boolean powered() {
        var entity = minecraft.level.getBlockEntity(menu.position);
        if (entity != null) for (var side : Direction.values())
            if (MachineFaces.effective(entity, MachineFaces.Medium.ENERGY, side).allowsInput()) return true;
        return false;
    }

    private void hints(GuiGraphicsExtractor g, int mx, int my) {
        if (over(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H, mx, my)) {
            tooltip(g, tr("energy"), Component.literal(menu.energy() + " / " + CAPACITY + " FE"),
                    Component.literal(menu.debitedFe() + " FE/t"));
        } else if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) {
            var lines = new ArrayList<Component>();
            int duration = menu.duration(), progress = menu.progress();
            lines.add(Component.literal((duration > 0 ? Math.clamp(progress * 100L / duration, 0, 100) : 0) + "%"));
            if (progress > 0) lines.add(tr("remaining", decimal(Math.max(0, duration - progress) / 20d) + " s"));
            if (hasRecipes()) lines.add(tr("process_recipes"));
            tooltip(g, lines.toArray(Component[]::new));
        } else if (over(HEATER_X, HEATER_Y, 16, 16, mx, my) && !menu.getSlot(HEATER_SLOT).hasItem() && menu.getCarried().isEmpty()) {
            tooltip(g, Component.translatable(GUI_KEY + "heater_module"));
        }
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        boolean coil = menu.resistanceMilliOhms() > 0;
        row(g, 0, tr("temperature"), menu.temperatureC() + " / " + menu.requiredTempC() + " °C");
        row(g, 1, tr("panel.heat"), menu.thermalEnergyTu() + " TU");
        row(g, 2, tr("thermal_flow"), "+" + menu.heatingRateTu() + " / −" + menu.coolingRateTu() + " TU/t");
        row(g, 3, Component.translatable(GUI_KEY + "heater_module"), !coil ? "—"
                : decimal(menu.resistanceMilliOhms() / 1000d) + " Ω · " + decimal(menu.powerMilliWatts() / 1000d) + " W");
        row(g, 4, tr("panel.circuit"), !coil ? "—"
                : decimal(menu.terminalMilliVolts() / 1000d) + " V · " + decimal(menu.currentMilliAmps() / 1000d) + " A");
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, PENCIL);
    }
}
