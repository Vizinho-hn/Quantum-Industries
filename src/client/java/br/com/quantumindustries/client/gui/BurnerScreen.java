package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.menu.PortConfigurationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;

import static br.com.quantumindustries.menu.BurnerLayout.*;

/** Generator that burns coal and lava. */
abstract class BurnerScreen<M extends PortConfigurationMenu> extends PanelScreen<M> {
    /** What the panel shows. The burn counts ticks and the lava millibuckets. */
    record Reading(int burn, int burnTotal, int lava, int tank, int energy, int capacity, int rate, int maxRate) {}

    BurnerScreen(M menu, Inventory inventory, Component title, Block machine) {
        super(menu, inventory, title, machine, WIDTH, HEIGHT);
    }

    abstract Reading reading();
    abstract boolean fueled();

    @Override protected final Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    @Override protected final void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        var now = reading();
        slot(g, FUEL_X, FUEL_Y, true);
        flame(g, FLAME_X, FLAME_Y, now.burn, now.burnTotal);
        tube(g, TANK_X, TANK_Y, now.lava, now.tank, Fill.LAVA);
        slot(g, LAVA_X, LAVA_Y, false);
        slot(g, EMPTY_X, EMPTY_Y, false);
        labelMiddle(g, Component.literal(now.rate + " FE/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        arrow(g, PROGRESS_X, PROGRESS_Y, now.rate, now.maxRate);
        tube(g, ENERGY_X, ENERGY_Y, now.energy, now.capacity);
        footer(g, STATUS_X, STATUS_Y, STATUS_W, now.rate > 0 ? null : now.energy >= now.capacity ? noOutlet() : fueled() ? null : tr("bio.empty"));
        if (over(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H, mx, my)) energyHint(g, now.energy, now.capacity, String.valueOf(now.rate));
        else if (over(TANK_X, TANK_Y, TANK_W, TANK_H, mx, my)) tooltip(g, tr("thermal.mode_lava"), Component.literal(now.lava + " / " + now.tank + " mB"));
        else if (over(FLAME_X, FLAME_Y, FLAME_W, FLAME_H, mx, my)) tooltip(g, tr("remaining", decimal(now.burn / 20d) + " s"));
        else if (hasRecipes() && over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) tooltip(g, tr("process_recipes"));
    }

    /** Minutes and seconds of fuel. */
    static String time(int seconds) { return seconds < 60 ? seconds + " s" : seconds / 60 + " min " + seconds % 60 + " s"; }
}
