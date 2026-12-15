package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.WireDrawingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity.*;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class WireDrawingScreen extends QuiProcessScreen<WireDrawingMenu> {
    private final ItemStack tool = new ItemStack(ModItems.HAND_CRANK.get());
    private Button crank;

    public WireDrawingScreen(WireDrawingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.WIRE_DRAWING_BENCH.get());
    }

    @Override protected void init() {
        super.init();
        if (connectionControls(menu.position, true)) return;
        crank = tab("wire.crank", null, 13, 248, 103, 18, () -> false, () -> {
            if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, WireDrawingMenu.CRANK);
        });
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        if (connections) {
            frame(g, tr("connections"), ACCENT);
            drawConnections(g);
            finish(g, mx, my, partial);
            return;
        }
        var input = menu.getSlot(0).getItem();
        var output = menu.getSlot(1).getItem();
        var result = menu.result();
        boolean empty = result.isEmpty(), blocked = menu.outputBlocked();
        boolean running = menu.powered() && !empty && !blocked;
        String status = blocked ? "output_full" : empty ? output.isEmpty() ? "no_input" : "wire.done"
                : running ? "running" : menu.equipped() ? "wire.manual" : "no_power";
        frame(g, tr(status), running ? GOOD : blocked ? HOT : empty ? IDLE : POWER);
        line(g, tr("wire.hint"), 14, 32, 362, MUTED, mx, my);
        processLane(g);
        if (!input.isEmpty()) line(g, input.getHoverName(), 14, 101, 110, TEXT, mx, my);
        var shown = output.isEmpty() ? result : output;
        if (!shown.isEmpty()) line(g, shown.getHoverName(), 274, 101, 104, TEXT, mx, my);
        int left = WORK_TICKS - menu.progress();
        int strokes = Math.ceilDiv(left, STROKE_WORK);
        timeline(g, menu.progress(), WORK_TICKS, tr("cycle", decimal(WORK_TICKS / 20d) + " s"),
                tr("remaining", running ? decimal(left / 20d) + " s" : "—"));
        facts(g, tr("energy"), tr("wire.stroke"), tr("per_cycle"));
        energy(g, menu.energy(), CAPACITY);
        value(g, empty ? "—" : Integer.toString(strokes), 145, 171, TEXT);
        fitted(g, empty ? Component.literal("—") : tr("wire.units", result.getCount()).copy()
                .append(" · " + FE_PER_TICK * WORK_TICKS + " FE"), 267, 171, 110, 1f, POWER);
        g.item(tool, leftPos + 14, topPos + 215);
        fitted(g, tr(menu.equipped() ? "wire.tool" : "wire.missing"), 34, 219, 86, .9f, menu.equipped() ? TEXT : IDLE);
        crank.active = menu.equipped() && menu.cooldown() == 0 && !empty && !blocked;
        fitted(g, menu.cooldown() > 0 ? tr("wire.cooldown").copy().append(" " + decimal(menu.cooldown() / 20d) + " s")
                : running ? tr("wire.rate", FE_PER_TICK) : tr(status), 14, 235, 103, .88f, crank.active ? GOOD : MUTED);
        finish(g, mx, my, partial);
    }
}
