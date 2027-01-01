package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.TerminalLink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ItemLike;
import org.lwjgl.glfw.GLFW;

/** Uses the computer terminal through real mouse and keyboard events, in panel coordinates. */
final class TerminalHand {
    static final int LEFT = GLFW.GLFW_MOUSE_BUTTON_LEFT, RIGHT = GLFW.GLFW_MOUSE_BUTTON_RIGHT, WHEEL = GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
    private TerminalHand() {}

    static void click(Minecraft game, int x, int y, int button, int modifiers) {
        var screen = game.screen;
        var event = new MouseButtonEvent(BiofuelPanelPreview.canvas(screen, "logicalX", (screen.width - 416) / 2 + x),
                BiofuelPanelPreview.canvas(screen, "logicalY", (screen.height - 282) / 2 + y), new MouseButtonInfo(button, modifiers));
        if (!screen.mouseClicked(event, false)) throw new AssertionError("Nothing at " + x + ", " + y);
        if (game.screen == screen) screen.mouseReleased(event);
    }
    /** Cell of the storage grid, counted from the top left. */
    static void cell(Minecraft game, int i, int button, int modifiers) {
        click(game, 80 + i % 9 * 18, ((ComputerScreen) game.screen).gridTop() + 9 + i / 9 * 18, button, modifiers);
    }
    static void search(Minecraft game, String text) {
        var screen = (ComputerScreen) game.screen;
        if (!screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_F, 0, GLFW.GLFW_MOD_CONTROL))) throw new AssertionError("focus");
        screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_A, 0, GLFW.GLFW_MOD_CONTROL));
        if (text.isEmpty()) screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_BACKSPACE, 0, 0));
        for (char c : text.toCharArray()) {
            // The inventory key must type instead of closing the terminal.
            if (c == 'e') screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_E, 0, 0));
            if (!screen.charTyped(new CharacterEvent(c))) throw new AssertionError("character " + c);
        }
        if (game.screen != screen) throw new AssertionError("typing closed the terminal");
    }
    /** Presses a key as if the pointer rested on the slot. */
    static void over(Minecraft game, net.minecraft.world.inventory.Slot slot, int key) {
        try {
            var field = net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class.getDeclaredField("hoveredSlot");
            field.setAccessible(true);
            field.set(game.screen, slot);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        game.screen.keyPressed(new KeyEvent(key, 0, 0));
    }
    /** Looks an item up by its full id and leaves it alone or first in the grid. */
    static void find(Minecraft game, ItemLike item) {
        search(game, BuiltInRegistries.ITEM.getKey(item.asItem()).toString());
    }
    /** The wheel opens the crafting dialog, which then waits for the server's quote. */
    static void recipe(Minecraft game, ItemLike item) {
        find(game, item);
        cell(game, 0, WHEEL, 0);
    }
    /** Keeps hover boxes out of the captures without touching the real pointer. */
    static void park(Minecraft game) {
        try {
            for (var axis : new String[]{"xpos", "ypos"}) {
                var field = net.minecraft.client.MouseHandler.class.getDeclaredField(axis);
                field.setAccessible(true);
                field.setDouble(game.mouseHandler, 2);
            }
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }
    static void device(Minecraft game, int row) { click(game, 70, 87 + 27 * row, LEFT, 0); }
    /** The AE2 and Refined Storage rows sit right after the computer, only while each network exists. */
    static void machine(Minecraft game, ComputerMenu menu, ItemLike icon) {
        var nodes = menu.report().nodes();
        int row = 0;
        while (nodes.get(row).icon() != icon.asItem()) row++;
        if (row > 0 && menu.link() != null) {
            if (menu.link().state() != TerminalLink.State.ABSENT) row++;
            if (menu.link().refined().state() != TerminalLink.State.ABSENT) row++;
        }
        device(game, row);
    }
    static void job(Minecraft game, int i) { click(game, 168 + 21 * i, 12, LEFT, 0); }
    private static MouseButtonEvent at(Minecraft game, int x, int y, int button) {
        var screen = game.screen;
        return new MouseButtonEvent(BiofuelPanelPreview.canvas(screen, "logicalX", (screen.width - 416) / 2 + x),
                BiofuelPanelPreview.canvas(screen, "logicalY", (screen.height - 282) / 2 + y), new MouseButtonInfo(button, 0));
    }
    /** Holds the left button over the tree and moves it. */
    static void drag(Minecraft game, int x, int y, int dx, int dy) {
        game.screen.mouseClicked(at(game, x, y, LEFT), false);
        game.screen.mouseDragged(at(game, x + dx, y + dy, LEFT), dx, dy);
        game.screen.mouseReleased(at(game, x + dx, y + dy, LEFT));
    }
    static void wheel(Minecraft game, int x, int y, int turn) {
        var spot = at(game, x, y, LEFT);
        game.screen.mouseScrolled(spot.x(), spot.y(), 0, turn);
    }
    /** Clicks an item of the crafting tree. */
    static boolean step(Minecraft game, ItemLike item) {
        var spot = ((ComputerScreen) game.screen).spot(item.asItem());
        if (spot != null) click(game, spot[0], spot[1], LEFT, 0);
        return spot != null;
    }
}
