package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.block.SteamHeadBlock;
import br.com.quantumindustries.menu.SteamMachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;

/** Page of the notebook for a machine that may have a second block on top. */
abstract class SteamPanelScreen<M extends SteamMachineMenu> extends PanelScreen<M> {
    private static final int KEYS_X = 79, KEYS_Y = 67;

    SteamPanelScreen(M menu, Inventory inventory, Component title, Block machine, int width, int height) {
        super(menu, inventory, title, machine, width, height, NOTEBOOK);
    }

    @Override protected void init() {
        super.init();
        if (page() != Page.DETAILS) return;
        key("steam.compact", KEYS_X, KEYS_Y, 44, () -> !extended(), () -> press(SteamMachineMenu.COMPACT));
        key("steam.extended", KEYS_X + 48, KEYS_Y, 44, this::extended, () -> press(SteamMachineMenu.EXTENDED));
    }

    private boolean extended() { return SteamHeadBlock.hasHead(minecraft.level, menu.position); }

    /** Below four lines of numbers. */
    final void heightChoice(GuiGraphicsExtractor g) { label(g, tr("steam.height"), 9, KEYS_Y + 3, KEYS_X - 12, look.soft()); }
}
