package br.com.quantumindustries.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Shared instrument housing for the computer and the atomic bank. */
abstract class TerminalScreen<M extends AbstractContainerMenu> extends QuiMachineScreen<M> {
    static final int FRAME = 0xff12151b, WHITE = 0xffd9e1ea, DIM = 0xff9aa7b8, CYAN = 0xff7cc3df, TEAL = 0xff2a3f4e,
            NIGHT = 0xff0b1017, DEEP = 0xff2f5a70, FAINT = 0xff6d7889,
            VIOLET = 0xffb9a3e3, GREEN = 0xff86cf86, GOLD = 0xfff0c069, COPPER = 0xffd99866;

    TerminalScreen(M menu, Inventory inventory, Component title, ItemStack icon) {
        super(menu, inventory, title, icon);
    }

    final void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, color);
    }
    /** Plate with clipped corners. */
    final void plate(GuiGraphicsExtractor g, int x, int y, int w, int h, int edge, int fill) {
        box(g, x + 1, y, w - 2, h, edge);
        box(g, x, y + 1, w, h - 2, edge);
        box(g, x + 1, y + 1, w - 2, h - 2, fill);
    }
    final void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        box(g, x, y, w, h, Stage.current().rim);
        box(g, x, y, w - 1, h - 1, FRAME);
        box(g, x + 1, y + 1, w - 2, h - 2, Stage.current().slot);
    }
    final void segments(GuiGraphicsExtractor g, int x, int y, int w, int h, long value, long max, int tint) {
        plate(g, x, y, w, h, Stage.current().slotLight, NIGHT);
        int cells = (w - 3) / 5;
        int lit = max <= 0 || value <= 0 ? 0 : (int) Math.clamp((value * cells + max - 1) / max, 1, cells);
        for (int i = 0; i < cells; i++) box(g, x + 2 + i*5, y + 2, 4, h - 4, i < lit ? tint : Stage.current().hover);
    }

    final void window(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Stage.current().window(g, leftPos + x, topPos + y, w, h);
    }
}
