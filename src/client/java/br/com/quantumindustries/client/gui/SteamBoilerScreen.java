package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.SteamBoilerMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static br.com.quantumindustries.block.entity.SteamBoilerBlockEntity.*;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class SteamBoilerScreen extends QuiConversionScreen<SteamBoilerMenu> {
    public SteamBoilerScreen(SteamBoilerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.STEAM_BOILER.get());
    }

    @Override String port(Direction face, Direction front) {
        return face == front ? "steam.outlet" : "steam.water_fuel";
    }

    private String status() {
        if (menu.production() > 0) return "running";
        if (menu.steam() > STEAM_CAPACITY - WATER_PER_TICK) return "steam.full";
        if (menu.water() < WATER_PER_TICK) return "steam.low_water";
        if (menu.fuelTicks() == 0) return "steam.low_fuel";
        return "standby";
    }

    private String duration(int ticks) { return decimal(ticks / 20d) + " s"; }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        String status = status();
        int tint = menu.production() > 0 ? GOOD : status.equals("steam.full") ? GAS : POWER;
        frame(g, tr(status), tint);
        if (page == Page.PORTS) {
            drawPorts(g);
        } else {
            fuel(g);
            switch (page) {
                case MONITOR -> {
                    meterCard(g, 46, "thermal.water", menu.water() + " / " + WATER_CAPACITY + " mB",
                            menu.water(), WATER_CAPACITY, COLD, tr("steam.used", menu.production() + " mB/t"));
                    meterCard(g, 119, "thermal.steam", menu.steam() + " / " + STEAM_CAPACITY + " uV",
                            menu.steam(), STEAM_CAPACITY, GAS, tr("steam.sent", menu.exported() + " uV/t"));
                    preview(g, 25, tr("steam.production"), menu.production() + " uV/t", tint);
                }
                case SUPPLY -> {
                    section(g, "steam.boiler_supply");
                    hint(g, 0, new ItemStack(Items.WATER_BUCKET), "thermal.water", tr("steam.water_hint"));
                    hint(g, 1, new ItemStack(Items.COAL), "thermal.fuel", tr("steam.fuel_hint", duration(BURN_TICKS)));
                    hint(g, 2, new ItemStack(ModBlocks.GAS_TRANSPORTER.get()), "steam.outlet",
                            tr("steam.boiler_hint", direction(front())));
                }
                case DIAGNOSTICS -> {
                    section(g, "diagnostics");
                    row(g, 0, tr("status"), tr(status), tint);
                    row(g, 1, "steam.water_use", menu.production() + " mB/t", COLD);
                    row(g, 2, "steam.production", menu.production() + " uV/t", GAS);
                    row(g, 3, "steam.export", menu.exported() + " uV/t", GAS);
                    row(g, 4, "steam.fuel_time", duration(menu.fuelTicks()), POWER);
                    row(g, 5, tr("steam.outlet"), direction(front()), ACCENT);
                }
                default -> {}
            }
        }
        finish(g, mx, my, pt);
    }

    private void fuel(GuiGraphicsExtractor g) {
        panelAt(g, 263, 46, 121, 64);
        fitted(g, tr("thermal.fuel"), 270, 52, 79, .9f, MUTED);
        fitted(g, Component.literal("×" + menu.fuel()), 270, 65, 78, 1f, POWER);
        fitted(g, tr("steam.burning", duration(menu.burnTicks())), 270, 79, 107, .86f, TEXT);
        bar(g, 270, 94, 107, 8, menu.burnTicks(), BURN_TICKS, HOT);
        panelAt(g, 263, 113, 121, 75);
        fitted(g, tr("thermal.pressure"), 270, 120, 107, .9f, MUTED);
        gauge(g, leftPos + 270, topPos + 131, menu.pressure(),
                br.com.quantumindustries.block.entity.GasTransporterBlockEntity.MAX_KPA);
        fitted(g, Component.literal(menu.pressure() + " kPa"), 324, 140, 53, 1f, GAS);
        fitted(g, tr("steam.autonomy"), 270, 163, 73, .8f, MUTED);
        fitted(g, Component.literal(duration(menu.remainingTicks())), 345, 163, 32, .85f, TEXT);
        fitted(g, tr("steam.free_output"), 270, 175, 107, .8f, IDLE);
    }
}
