package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.ComputerScreen;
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
        double cx = screen.width / 2d, cy = screen.height / 2d;
        double scale = Math.min(1d, Math.min((screen.width - 4d) / 416, (screen.height - 4d) / 282));
        var event = new MouseButtonEvent(cx + (x - 208) * scale, cy + (y - 141) * scale, new MouseButtonInfo(button, modifiers));
        if (!screen.mouseClicked(event, false)) throw new AssertionError("Nothing at " + x + ", " + y);
        if (game.screen == screen) screen.mouseReleased(event);
    }
    /** Cell of the storage grid, counted from the top left. */
    static void cell(Minecraft game, int i, int button, int modifiers) {
        click(game, 24 + i % 19 * 20, 84 + i / 19 * 20, button, modifiers);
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
    static void job(Minecraft game, int row) { click(game, 40, 77 + 20 * row, LEFT, 0); }
    /** Row zero is the shelf, the rows below are the steps of the cascade. */
    static void step(Minecraft game, int row) { click(game, 280, 98 + 23 * row, LEFT, 0); }
}
