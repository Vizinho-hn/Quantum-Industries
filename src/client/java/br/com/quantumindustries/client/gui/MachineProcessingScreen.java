package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.JawCrusherBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.menu.MachineProcessingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.menu.MachineProcessingMenu.CrusherLayout.*;

/** Panel of the Jaw Crusher. */
public final class MachineProcessingScreen extends PanelScreen<MachineProcessingMenu> {
    public MachineProcessingScreen(MachineProcessingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.JAW_CRUSHER.get(), WIDTH, HEIGHT, NOTEBOOK);
    }

    @Override protected void init() {
        super.init();
        if (page() == Page.MAIN) key("wire.crank", CRANK_X, CRANK_Y, CRANK_W, () -> equipped() && !menu.result().isEmpty(), () -> press(0));
    }

    private boolean equipped() { return minecraft.player.getInventory().countItem(ModItems.HAND_CRANK.get()) > 0; }

    @Override protected Port fixedPort(Direction side) {
        var state = minecraft.level.getBlockState(menu.position);
        if (!(state.getBlock() instanceof JawCrusherBlock)) return null;
        if (side == JawCrusherBlock.driveFace(state)) return new Port("drive.input_shaft", ConnectionMode.PULL);
        if (JawCrusherBlock.isInputPort(state, side)) return new Port("input", ConnectionMode.PULL);
        return JawCrusherBlock.isOutputPort(state, side) ? new Port("output", ConnectionMode.PUSH) : null;
    }

    @Override protected Rect2i recipeArea() { return new Rect2i(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H); }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        var result = menu.result();
        slot(g, INPUT_X, INPUT_Y, true);
        slot(g, OUTPUT_X, OUTPUT_Y, true);
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.progress(), menu.duration());
        if (!result.isEmpty()) labelMiddle(g, made(), RESULT_X, RESULT_Y, RESULT_W, look.pencil());
        footer(g, STATUS_X, STATUS_Y, STATUS_W, result.isEmpty() ? null : blocked() ? tr("output_full")
                : menu.working() || menu.progress() > 0 ? null : tr("drive.no_shaft"));
        if (over(PROGRESS_X, PROGRESS_Y, PROGRESS_W, PROGRESS_H, mx, my)) progressHint(g, menu.progress(), menu.duration());
        else if (!equipped() && over(CRANK_X, CRANK_Y, CRANK_W, CRANK_H, mx, my)) tooltip(g, tr("wire.missing"));
    }

    private Component made() {
        var result = menu.result();
        return result.getHoverName().copy().append(" ×" + result.getCount());
    }

    private boolean blocked() {
        var result = menu.result();
        var stored = menu.getSlot(1).getItem();
        return !stored.isEmpty() && (!net.minecraft.world.item.ItemStack.isSameItemSameComponents(stored, result)
                || stored.getCount() + result.getCount() > stored.getMaxStackSize());
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        boolean none = menu.result().isEmpty();
        row(g, 0, tr("panel.product"), none ? "—" : made().getString());
        row(g, 1, tr("work_label"), none ? "—" : menu.progress() + " / " + menu.duration());
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
