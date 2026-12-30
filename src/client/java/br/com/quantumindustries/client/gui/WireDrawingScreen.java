package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.WireDrawingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity.*;
import static br.com.quantumindustries.menu.WireDrawingMenu.Layout.*;

public final class WireDrawingScreen extends PanelScreen<WireDrawingMenu> {
    public WireDrawingScreen(WireDrawingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.WIRE_DRAWING_BENCH.get(), WIDTH, HEIGHT);
    }

    @Override protected void init() {
        super.init();
        if (page() == Page.MAIN) key("wire.crank", CRANK_X, CRANK_Y, CRANK_W, this::turnable, () -> press(WireDrawingMenu.CRANK));
    }

    private boolean stopped() { return menu.result().isEmpty() || menu.outputBlocked(); }

    private boolean turnable() { return menu.equipped() && menu.cooldown() == 0 && !stopped(); }

    private int rate() { return menu.powered() && !stopped() ? FE_PER_TICK : 0; }

    @Override protected Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        var result = menu.result();
        tube(g, ENERGY_X, ENERGY_Y, menu.energy(), CAPACITY);
        label(g, Component.literal(rate() + " FE/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        slot(g, INPUT_X, INPUT_Y, true);
        slot(g, OUTPUT_X, OUTPUT_Y, true);
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.progress(), WORK_TICKS);
        if (!result.isEmpty())
            labelMiddle(g, result.getHoverName().copy().append(" ×" + result.getCount()), RESULT_X, RESULT_Y, RESULT_W, look.pencil());
        footer(g, STATUS_X, STATUS_Y, STATUS_W, result.isEmpty() ? null : menu.outputBlocked() ? tr("output_full")
                : menu.powered() || menu.equipped() ? null : noPower());
        if (over(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H, mx, my)) energyHint(g, menu.energy(), CAPACITY, String.valueOf(rate()));
        else if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) progressHint(g, menu.progress(), WORK_TICKS);
        else if (!menu.equipped() && over(CRANK_X, CRANK_Y, CRANK_W, CRANK_H, mx, my)) tooltip(g, tr("wire.missing"));
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        var result = menu.result();
        boolean none = result.isEmpty();
        row(g, 0, tr("panel.product"), none ? "—" : result.getHoverName().getString() + " ×" + result.getCount());
        row(g, 1, tr("per_cycle"), WORK_TICKS * FE_PER_TICK + " FE");
        row(g, 2, tr("panel.duration"), decimal(WORK_TICKS / 20d) + " s");
        row(g, 3, tr("wire.stroke"), none ? "—" : String.valueOf(Math.ceilDiv(WORK_TICKS - menu.progress(), STROKE_WORK)));
        row(g, 4, tr("panel.energy"), menu.energy() + " / " + CAPACITY + " FE");
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
