package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.material.AlloyCatalog;
import br.com.quantumindustries.menu.MachineProcessingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity.ENERGY_PER_TICK;
import static br.com.quantumindustries.menu.MachineProcessingMenu.Layout.*;

public final class ElectricAlloySmelterScreen extends PanelScreen<MachineProcessingMenu> {
    private static final int METAL_A = 0, METAL_B = 1, OUTPUT = 2;

    public ElectricAlloySmelterScreen(MachineProcessingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.ELECTRIC_ALLOY_SMELTER.get(), WIDTH, HEIGHT);
    }

    @Override protected Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    private ItemStack held(int slot) { return menu.getSlot(slot).getItem(); }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        var pair = AlloyCatalog.findPair(held(METAL_A), held(METAL_B), 2);
        tube(g, ENERGY_X, ENERGY_Y, menu.energy(), menu.capacity());
        label(g, Component.literal(rate() + " FE/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        slot(g, METAL_A_X, METAL_A_Y, true);
        plus(g, PLUS_X, PLUS_Y);
        slot(g, METAL_B_X, METAL_B_Y, true);
        slot(g, OUTPUT_X, OUTPUT_Y, true);
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.progress(), menu.duration());
        if (pair != null) {
            var alloy = alloy(pair);
            int length = Math.min(ALLOY_W, font.width(alloy));
            label(g, alloy, ALLOY_X + (ALLOY_W - length) / 2, ALLOY_Y, length, look.pencil());
            need(g, METAL_A, pair, NEED_A_X, NEED_A_Y, NEED_A_W);
            need(g, METAL_B, pair, NEED_B_X, NEED_B_Y, NEED_B_W);
        }
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, look.pencil());
        var status = status();
        if (status != null) labelRight(g, status, STATUS_X + STATUS_W, STATUS_Y, STATUS_W, menu.recipe() == null ? look.warm() : look.alert());
        if (over(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H, mx, my)) energyHint(g, menu.energy(), menu.capacity(), rate());
        else if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) progressHint(g, menu.progress(), menu.duration());
    }

    private static Component alloy(AlloyCatalog.Recipe recipe) {
        return Component.translatable("gui.quantumindustries.smelter.alloy." + recipe.alloyId()).append(" ×" + recipe.outputCount());
    }

    /** What the slot holds and what one batch takes, only while it is not enough. */
    private void need(GuiGraphicsExtractor g, int slot, AlloyCatalog.Recipe pair, int x, int y, int width) {
        int wanted = pair.isInputA(held(slot)) ? pair.countA() : pair.countB(), count = held(slot).getCount();
        if (count >= wanted) return;
        var text = Component.literal(count + "/" + wanted);
        label(g, text, x + (width - font.width(text)) / 2, y, width, look.warm());
    }

    /** Only what the drawing does not show. */
    private Component status() {
        boolean first = held(METAL_A).isEmpty(), second = held(METAL_B).isEmpty();
        if (first && second) return null;
        if (first || second) return tr("panel.other_metal");
        var recipe = menu.recipe();
        if (recipe == null) return tr("panel.more_metal");
        var output = held(OUTPUT);
        var made = recipe.assemble();
        if (!output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, made)
                || output.getCount() + made.getCount() > output.getMaxStackSize())) return tr("output_full");
        return !menu.working() && menu.energy() < ENERGY_PER_TICK ? noPower() : null;
    }

    /** Average of the batch. The debit of a single tick is a whole number that goes up and down around it. */
    private String rate() {
        var recipe = menu.recipe();
        if (recipe == null || !menu.working()) return "0";
        return recipe.totalFe() % recipe.workTicks() == 0 ? String.valueOf(recipe.totalFe() / recipe.workTicks())
                : decimal(recipe.totalFe() / (double) recipe.workTicks());
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        var recipe = AlloyCatalog.findPair(held(METAL_A), held(METAL_B), 2);
        row(g, 0, tr("panel.alloy"), recipe == null ? "—" : alloy(recipe).getString());
        row(g, 1, tr("per_cycle"), recipe == null ? "—" : recipe.totalFe() + " FE");
        row(g, 2, tr("panel.duration"), recipe == null ? "—" : decimal(recipe.workTicks() / 20d) + " s");
        row(g, 3, tr("production"), recipe == null ? "—" : decimal(recipe.outputCount() * 1200d / recipe.workTicks()) + " / min");
        row(g, 4, tr("panel.energy"), menu.energy() + " / " + menu.capacity() + " FE");
        label(g, playerInventoryTitle, 9, STATUS_Y, STATUS_X - 11, look.pencil());
    }
}
