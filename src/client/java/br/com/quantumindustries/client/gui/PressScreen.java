package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.PressMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity.CAPACITY;
import static br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity.ENERGY_PER_TICK;
import static br.com.quantumindustries.menu.PressMenu.Layout.*;

public final class PressScreen extends PanelScreen<PressMenu> {
    public PressScreen(PressMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.ELECTROMECHANICAL_PRESS.get(), WIDTH, HEIGHT);
    }

    @Override protected Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        var result = menu.result();
        tube(g, ENERGY_X, ENERGY_Y, menu.energy(), CAPACITY);
        label(g, Component.literal(rate() + " FE/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        slot(g, INPUT_X, INPUT_Y, true);
        slot(g, OUTPUT_X, OUTPUT_Y, true);
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.progress(), menu.duration());
        if (!result.isEmpty()) {
            var made = made(result);
            int length = Math.min(RESULT_W, font.width(made));
            label(g, made, RESULT_X + (RESULT_W - length) / 2, RESULT_Y, length, look.pencil());
        }
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, look.pencil());
        var status = result.isEmpty() ? null : menu.outputBlocked() ? tr("output_full") : menu.energy() < ENERGY_PER_TICK ? noPower() : null;
        if (status != null) labelRight(g, status, STATUS_X + STATUS_W, STATUS_Y, STATUS_W, look.alert());
        if (over(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H, mx, my)) energyHint(g, menu.energy(), CAPACITY, String.valueOf(rate()));
        else if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) progressHint(g, menu.progress(), menu.duration());
    }

    private static Component made(ItemStack result) {
        return result.getCount() == 1 ? result.getHoverName() : result.getHoverName().copy().append(" ×" + result.getCount());
    }

    private int rate() {
        return menu.result().isEmpty() || menu.outputBlocked() || menu.energy() < ENERGY_PER_TICK ? 0 : ENERGY_PER_TICK;
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        var result = menu.result();
        boolean none = result.isEmpty();
        row(g, 0, tr("panel.product"), none ? "—" : made(result).getString());
        row(g, 1, tr("per_cycle"), none ? "—" : menu.duration() * ENERGY_PER_TICK + " FE");
        row(g, 2, tr("panel.duration"), none ? "—" : decimal(menu.duration() / 20d) + " s");
        row(g, 3, tr("production"), none ? "—" : result.getCount() * 1200 / menu.duration() + " / min");
        row(g, 4, tr("panel.energy"), menu.energy() + " / " + CAPACITY + " FE");
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, look.pencil());
    }
}
