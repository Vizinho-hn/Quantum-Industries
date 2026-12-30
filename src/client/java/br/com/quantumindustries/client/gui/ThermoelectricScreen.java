package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ThermoelectricModel;
import br.com.quantumindustries.menu.ThermoelectricMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.menu.ThermoelectricMenu.Layout.*;

public final class ThermoelectricScreen extends PanelScreen<ThermoelectricMenu> {
    private static final String[] CONDITIONS = {
            "no_heat", "no_coolant", "overheat", "locked", "no_gradient", "full", "generating"
    };

    public ThermoelectricScreen(ThermoelectricMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.THERMOELECTRIC_GENERATOR.get(), WIDTH, HEIGHT);
    }

    @Override protected Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        int hot = menu.value(1), cold = menu.value(2), power = menu.value(5), energy = menu.value(0);
        tube(g, HOT_X, HOT_Y, hot, ThermoelectricModel.LAVA);
        for (int i = 0; i < ThermoelectricMenu.SLOTS; i++) slot(g, MODULE_X + i % 2 * 18, MODULE_Y + i / 2 * 18, false);
        tube(g, COLD_X, COLD_Y, menu.value(6), 100, Fill.WATER);
        labelMiddle(g, Component.literal(hot + " °C"), HOT_TEXT_X, HOT_TEXT_Y, HOT_TEXT_W, hot > ThermoelectricModel.MAX_HOT ? look.alert() : look.pencil());
        labelMiddle(g, Component.literal(cold + " °C"), COLD_TEXT_X, COLD_TEXT_Y, COLD_TEXT_W, look.pencil());
        labelMiddle(g, Component.literal(rate() + " FE/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        arrow(g, PROGRESS_X, PROGRESS_Y, Math.max(0, power), ThermoelectricModel.MAX_FE * 100);
        tube(g, ENERGY_X, ENERGY_Y, energy, ThermoelectricGeneratorBlockEntity.CAPACITY);
        int state = Math.clamp(menu.value(7), 0, CONDITIONS.length - 1);
        footer(g, STATUS_X, STATUS_Y, STATUS_W, state == CONDITIONS.length - 1 ? null
                : Component.translatable("message.quantumindustries.thermoelectric_generator." + CONDITIONS[state]));
        if (over(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H, mx, my)) energyHint(g, energy, ThermoelectricGeneratorBlockEntity.CAPACITY, rate());
        else if (over(HOT_X, HOT_Y, HOT_W, HOT_H, mx, my))
            tooltip(g, tr("hot"), Component.literal(hot + " °C"), tr("limit_thermal", ThermoelectricModel.MAX_HOT));
        else if (over(COLD_X, COLD_Y, COLD_W, COLD_H, mx, my))
            tooltip(g, tr("cold"), Component.literal(cold + " °C"), tr("thermo.coolant_tooltip", menu.value(6)));
        else if (hasRecipes() && over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) tooltip(g, tr("process_recipes"));
    }

    /** The machine sends hundredths of FE, because a small gradient gives less than one each tick. */
    private String rate() { return decimal(menu.value(5) / 100d); }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        row(g, 0, tr("generation"), rate() + " / " + ThermoelectricModel.MAX_FE + " FE/t");
        row(g, 1, tr("thermo.delta_title"), menu.value(1) - menu.value(2) + " K");
        row(g, 2, tr("cooling"), menu.value(6) + "%");
        row(g, 3, tr("transfer"), menu.value(9) + " u/t");
        row(g, 4, tr("panel.energy"), menu.value(0) + " / " + ThermoelectricGeneratorBlockEntity.CAPACITY + " FE");
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
