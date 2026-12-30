package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.menu.SteamBoilerMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static br.com.quantumindustries.block.entity.SteamBoilerBlockEntity.*;
import static br.com.quantumindustries.menu.SteamBoilerMenu.Layout.*;

public final class SteamBoilerScreen extends SteamPanelScreen<SteamBoilerMenu> {
    public SteamBoilerScreen(SteamBoilerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.STEAM_BOILER.get(), WIDTH, HEIGHT);
    }

    @Override protected Port fixedPort(Direction side) {
        return side == front().getOpposite() ? new Port("steam.outlet", ConnectionMode.PUSH) : new Port("steam.water_fuel", ConnectionMode.PULL);
    }

    private Component status() {
        if (menu.production() > 0) return null;
        if (menu.steam() > STEAM_CAPACITY - WATER_PER_TICK) return tr("steam.full");
        if (menu.water() < WATER_PER_TICK) return tr("steam.low_water");
        return menu.fuelTicks() == 0 ? tr("steam.low_fuel") : null;
    }

    @Override protected void drawMain(GuiGraphicsExtractor g, int mx, int my, float partial) {
        tank(g, WATER_X, WATER_Y, menu.water(), WATER_CAPACITY, Fill.WATER);
        labelMiddle(g, tr("thermal.water"), WATER_TEXT_X, WATER_TEXT_Y, WATER_TEXT_W, look.pencil());
        labelMiddle(g, Component.literal(menu.production() + " uV/t"), RATE_X, RATE_Y, RATE_W, look.pencil());
        arrow(g, PROGRESS_X, PROGRESS_Y, menu.production(), WATER_PER_TICK);
        slot(g, FUEL_X, FUEL_Y, false);
        flame(g, FLAME_X, FLAME_Y, menu.burnTicks(), BURN_TICKS);
        tank(g, STEAM_X, STEAM_Y, menu.steam(), STEAM_CAPACITY, Fill.STEAM);
        labelMiddle(g, tr("thermal.steam"), STEAM_TEXT_X, STEAM_TEXT_Y, STEAM_TEXT_W, look.pencil());
        footer(g, STATUS_X, STATUS_Y, STATUS_W, status());
        if (over(WATER_X, WATER_Y, WATER_W, WATER_H, mx, my)) tooltip(g, tr("thermal.water"), Component.literal(menu.water() + " / " + WATER_CAPACITY + " mB"));
        else if (over(STEAM_X, STEAM_Y, STEAM_W, STEAM_H, mx, my))
            tooltip(g, tr("thermal.steam"), Component.literal(menu.steam() + " / " + STEAM_CAPACITY + " uV"), Component.literal(menu.pressure() + " kPa"));
        else if (over(FLAME_X, FLAME_Y, FLAME_W, FLAME_H, mx, my)) tooltip(g, tr("remaining", BurnerScreen.time(menu.burnTicks() / 20)));
    }

    @Override protected void drawDetails(GuiGraphicsExtractor g, int mx, int my) {
        row(g, 0, tr("steam.water_use"), menu.production() + " mB/t");
        row(g, 1, tr("steam.export"), menu.exported() + " uV/t");
        row(g, 2, tr("thermal.pressure"), menu.pressure() + " kPa");
        row(g, 3, tr("thermal.autonomy"), menu.remainingTicks() == 0 ? "—" : BurnerScreen.time(menu.remainingTicks() / 20));
        heightChoice(g);
        footer(g, STATUS_X, STATUS_Y, STATUS_W, null);
    }
}
