package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CombustionGeneratorModel;
import br.com.quantumindustries.menu.CombustionGeneratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.menu.BurnerLayout.*;

public final class CombustionGeneratorScreen extends BurnerScreen<CombustionGeneratorMenu> {
    public CombustionGeneratorScreen(CombustionGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.COMBUSTION_GENERATOR.get());
    }

    @Override Reading reading() {
        return new Reading(menu.burnTicks(), Math.max(1, menu.burnTotal()), menu.lavaMb(), CombustionGeneratorModel.LAVA_CAPACITY,
                menu.energy(), CombustionGeneratorModel.CAPACITY, menu.generation(), CombustionGeneratorModel.DUAL_FE_PER_TICK);
    }

    @Override boolean fueled() { return menu.solidRemainingSeconds() > 0 || menu.lavaRemainingSeconds() > 0; }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        int solid = menu.solidRemainingSeconds(), lava = menu.lavaRemainingSeconds();
        row(g, 0, tr("generation"), menu.generation() + " / " + CombustionGeneratorModel.DUAL_FE_PER_TICK + " FE/t");
        row(g, 1, tr("temperature"), menu.temperatureC() + " °C");
        row(g, 2, tr("comb.solid_card"), solid == 0 ? "—" : time(solid));
        row(g, 3, tr("thermal.mode_lava"), lava == 0 ? "—" : time(lava));
        row(g, 4, tr("panel.energy"), menu.energy() + " / " + CombustionGeneratorModel.CAPACITY + " FE");
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
