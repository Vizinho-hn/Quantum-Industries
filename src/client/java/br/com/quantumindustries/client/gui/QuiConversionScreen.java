package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.block.SteamHeadBlock;
import br.com.quantumindustries.menu.SteamMachineMenu;
import br.com.quantumindustries.menu.PortConfigurationMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** Shared telemetry and read-only port map for machines with fixed connections. */
abstract class QuiConversionScreen<M extends PortConfigurationMenu> extends QuiMachineScreen<M> {
    enum Page { MONITOR, SUPPLY, DIAGNOSTICS, PORTS }
    Page page = Page.MONITOR;

    QuiConversionScreen(M menu, Inventory inventory, Component title, Block block) {
        super(menu, inventory, title, block.asItem().getDefaultInstance());
    }

    boolean hideSlotsOnPage() { return page == Page.PORTS; }

    @Override protected void init() {
        super.init();
        hideMachineSlots(hideSlotsOnPage());
        pageButton("monitor", Page.MONITOR, 7, 102);
        pageButton("steam.supply", Page.SUPPLY, 112, 88);
        pageButton("diagnostics", Page.DIAGNOSTICS, 203, 89);
        pageButton("connections", Page.PORTS, 295, 89);
        if (menu instanceof SteamMachineMenu) {
            tab("steam.compact", null, 15, 231, 99, 16, () -> !extended(), () -> setHeight(SteamMachineMenu.COMPACT));
            tab("steam.extended", null, 15, 250, 99, 16, this::extended, () -> setHeight(SteamMachineMenu.EXTENDED));
        }
    }

    private boolean extended() {
        return minecraft.level != null && SteamHeadBlock.hasHead(minecraft.level, menu.position);
    }

    private void setHeight(int button) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override void frame(GuiGraphicsExtractor g, Component status, int color) {
        super.frame(g, status, color);
        if (menu instanceof SteamMachineMenu)
            fitted(g, tr("steam.height"), 16, 217, 99, .95f, MUTED);
    }

    private void pageButton(String key, Page target, int x, int width) {
        tab(key, null, x, 29, width, 15, () -> page == target, () -> {
            if (page != target) {
                page = target;
                rebuildWidgets();
            }
        });
    }

    void meterCard(GuiGraphicsExtractor g, int y, String title, String quantity, int current, int maximum,
            int tint, Component footnote) {
        panelAt(g, 7, y, 111, 69);
        fitted(g, tr(title), 14, y + 7, 97, .92f, MUTED);
        if (title.equals("steam.rotation")) {
            gauge(g, leftPos + 13, topPos + y + 18, current, maximum);
            fitted(g, Component.literal(quantity), 65, y + 29, 48, 1f, tint);
        } else {
            fitted(g, Component.literal(quantity), 14, y + 21, 97, 1.05f, tint);
            bar(g, 14, y + 37, 97, 9, current, maximum, tint);
        }
        fitted(g, footnote, 14, y + 53, 97, .86f, TEXT);
    }

    void preview(GuiGraphicsExtractor g, float yaw, Component label, String reading, int color) {
        modelAt(g, 121, 46, 139, 101, yaw, 18);
        panelAt(g, 121, 150, 139, 38);
        fitted(g, label, 129, 156, 123, .9f, MUTED);
        fitted(g, Component.literal(reading), 129, 168, 123, 1.35f, color);
    }

    void row(GuiGraphicsExtractor g, int index, Component name, Component reading, int tint) {
        int y = 70 + 18 * index;
        fitted(g, name, 16, y, 125, .92f, MUTED);
        fitted(g, reading, 146, y, 105, .95f, tint);
        if (index < 5) g.fill(leftPos + 15, topPos + y + 12, leftPos + 252, topPos + y + 13, 0xff494642);
    }

    void row(GuiGraphicsExtractor g, int index, String key, String reading, int color) {
        row(g, index, tr(key), Component.literal(reading), color);
    }

    void section(GuiGraphicsExtractor g, String title) {
        panelAt(g, 7, 46, 253, 142);
        fitted(g, tr(title), 16, 54, 232, 1f, ACCENT);
    }

    void hint(GuiGraphicsExtractor g, int index, ItemStack item, String title, Component detail) {
        int top = 69 + index * 37;
        g.item(item, leftPos + 16, topPos + top + 4);
        fitted(g, tr(title), 39, top, 213, .98f, TEXT);
        fitted(g, detail, 39, top + 13, 213, .84f, MUTED);
    }

    static Component direction(Direction side) {
        return Component.translatable("gui.quantumindustries.connection.face." + side.getName());
    }

    Direction front() {
        return minecraft.level.getBlockState(menu.position)
                .getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
    }

    abstract String port(Direction face, Direction front);

    void drawPorts(GuiGraphicsExtractor g) {
        panelAt(g, 7, 46, 377, 142);
        fitted(g, tr("face"), 15, 54, 100, .94f, MUTED);
        fitted(g, tr("port"), 125, 54, 122, .94f, MUTED);
        fitted(g, tr("steam.neighbor"), 252, 54, 124, .94f, MUTED);
        var front = front();
        var sides = new Direction[]{ front, front.getOpposite(), front.getClockWise(),
                front.getCounterClockWise(), Direction.UP, Direction.DOWN };
        String[] relative = { "front", "back", "left", "right", "top", "bottom" };
        for (int i = 0; i < sides.length; i++) {
            int y = 71 + i * 18;
            var side = sides[i];
            var label = tr(relative[i]).copy();
            if (side.getAxis().isHorizontal()) label.append(" · ").append(direction(side));
            var pos = menu.position.relative(side);
            var neighbor = minecraft.level.hasChunkAt(pos) ? minecraft.level.getBlockState(pos) : null;
            Component name = neighbor == null || neighbor.isAir() ? Component.literal("—") : neighbor.getBlock().getName();
            var port = side == Direction.UP && menu instanceof SteamMachineMenu && extended()
                    ? "steam.head" : port(side, front);
            if (i % 2 == 0) g.fill(leftPos + 12, topPos + y - 4, leftPos + 379, topPos + y + 12, 0x18dbc79e);
            fitted(g, label, 15, y, 106, .93f, TEXT);
            fitted(g, tr(port), 125, y, 123, .93f, port.equals("fixed") ? IDLE : ACCENT);
            fitted(g, name, 252, y, 124, .9f, MUTED);
        }
    }
}
