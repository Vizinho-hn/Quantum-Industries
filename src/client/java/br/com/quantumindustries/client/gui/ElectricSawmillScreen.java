package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.MechanicalRecipeCache;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ElectricSawmillMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.CAPACITY;
import static br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.FE_PER_TICK;
import static br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.WORK_TICKS;
import static br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.YIELD;
import static br.com.quantumindustries.menu.ElectricSawmillMenu.Layout.*;

public final class ElectricSawmillScreen extends PanelScreen<ElectricSawmillMenu> {
    public ElectricSawmillScreen(ElectricSawmillMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.ELECTRIC_SAWMILL.get(), WIDTH, HEIGHT);
    }

    @Override protected Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        tube(g, ENERGY_X, ENERGY_Y, menu.energy(), CAPACITY);
        label(g, Component.literal(rate() + " FE/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        for (int i = 0; i < 8; i++)
            slot(g, (i < 4 ? INPUT_X : OUTPUT_X) + i % 2 * 18, INPUT_Y + i % 4 / 2 * 18, false);
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.progress(), WORK_TICKS);
        var planks = planks();
        if (!planks.isEmpty()) {
            var made = made(planks);
            int length = Math.min(RESULT_W, font.width(made));
            label(g, made, RESULT_X + (RESULT_W - length) / 2, RESULT_Y, length, look.pencil());
        }
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, look.pencil());
        var status = switch (menu.stateCode()) {
            case 2 -> noPower();
            case 3 -> tr("output_full");
            case 4 -> Component.translatable("gui.quantumindustries.electric_sawmill.state.4");
            default -> null;
        };
        if (status != null) labelRight(g, status, STATUS_X + STATUS_W, STATUS_Y, STATUS_W, look.alert());
        if (over(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H, mx, my)) energyHint(g, menu.energy(), CAPACITY, String.valueOf(rate()));
        else if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) progressHint(g, menu.progress(), WORK_TICKS);
    }

    private int rate() { return menu.working() ? FE_PER_TICK : 0; }

    /** What the log on the bed becomes, or the first one that waits. */
    private ItemStack planks() {
        int active = menu.activeSlot();
        for (int i = active < 0 ? 0 : active; i < (active < 0 ? 4 : active + 1); i++) {
            var planks = MechanicalRecipeCache.result(menu.getSlot(i).getItem());
            if (!planks.isEmpty()) return planks;
        }
        return ItemStack.EMPTY;
    }

    private static Component made(ItemStack planks) { return planks.getHoverName().copy().append(" ×" + YIELD); }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        var planks = planks();
        row(g, 0, tr("panel.product"), planks.isEmpty() ? "—" : made(planks).getString());
        row(g, 1, tr("panel.byproduct"), ModItems.WOOD_PULP.get().getName(ModItems.WOOD_PULP.get().getDefaultInstance()).getString() + " ×1");
        row(g, 2, tr("per_cycle"), WORK_TICKS * FE_PER_TICK + " FE");
        row(g, 3, tr("panel.duration"), decimal(WORK_TICKS / 20d) + " s");
        row(g, 4, tr("production"), YIELD * 1200 / WORK_TICKS + " / min");
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, look.pencil());
    }
}
