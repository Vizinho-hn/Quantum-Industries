package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ThermalGeneratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity.*;
import static br.com.quantumindustries.menu.BurnerLayout.*;

public final class ThermalGeneratorScreen extends BurnerScreen<ThermalGeneratorMenu> {
    private static final String[] MODES = {"thermal.mode_auto_short", "thermal.mode_coal", "thermal.mode_lava"};

    public ThermalGeneratorScreen(ThermalGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.THERMAL_GENERATOR.get());
    }

    @Override protected void init() {
        super.init();
        if (page() == Page.MAIN) for (int i = 0; i < MODES.length; i++) {
            int mode = i;
            key(MODES[i], MODE_X + i * 44, MODE_Y, 44, () -> menu.value(67) == mode, () -> press(121 + mode));
        }
    }

    @Override Reading reading() {
        return new Reading(menu.value(2), Math.max(1, menu.value(72)), menu.value(1), TANK_CAPACITY, menu.value(0), CAPACITY, menu.value(3), RATE);
    }

    @Override boolean fueled() {
        int mode = menu.value(67);
        return menu.value(2) > 0 || mode != 2 && menu.getSlot(0).hasItem() || mode != 1 && menu.value(1) > 0;
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        int mode = menu.value(67);
        int coal = mode == 2 ? 0 : menu.value(2) + menu.getSlot(0).getItem().getCount() * COAL_TICKS;
        int lava = mode == 1 ? 0 : menu.value(1) * 2;
        int left = mode == 0 && coal > 0 && lava > 0 ? Math.min(coal, lava) : coal + lava;
        row(g, 0, tr("generation"), menu.value(3) + " / " + RATE + " FE/t");
        row(g, 1, tr("bio.delivery"), menu.value(70) + " FE/t");
        row(g, 2, tr("temperature"), menu.value(66) + " °C");
        row(g, 3, tr("thermal.autonomy"), left == 0 ? "—" : time(left / 20));
        row(g, 4, tr("panel.energy"), menu.value(0) + " / " + CAPACITY + " FE");
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
