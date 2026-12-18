package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.BiofuelMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity.*;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class BiofuelScreen extends QuiConversionScreen<BiofuelMenu> {
    private static final int OLIVE = 0xffb5ce68;

    public BiofuelScreen(BiofuelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, menu.generator ? ModBlocks.BIOFUEL_GENERATOR.get() : ModBlocks.BIOMASS_VAT.get());
    }

    @Override boolean hideSlotsOnPage() { return page != Page.MONITOR; }

    @Override protected void init() {
        super.init();
        tab("bio.run", null, 15, 231, 99, 16, () -> !menu.paused(), () -> switchDrive(BiofuelMenu.RESUME));
        tab("bio.pause", null, 15, 250, 99, 16, menu::paused, () -> switchDrive(BiofuelMenu.PAUSE));
    }

    private void switchDrive(int action) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    @Override String port(Direction side, Direction front) {
        return switch (BiofuelMachineBlock.port(minecraft.level.getBlockState(menu.position), side)) {
            case FUEL_IN -> "bio.inlet";
            case FUEL_OUT -> "bio.outlet";
            case WATER_IN -> "bio.water_in";
            case POWER_OUT -> "drive.fe_out";
            case SCRAPS_IN -> "bio.feed";
            case RESIDUE_OUT -> "bio.residue";
            case CLOSED -> "fixed";
        };
    }

    private String status() {
        if (menu.paused()) return "bio.paused";
        if (menu.generator) {
            if (menu.working()) return "drive.generating";
            return menu.energy() > ENERGY_CAPACITY - FE_PER_MB ? "bio.full" : "bio.empty";
        }
        ItemStack residue = menu.getSlot(1).getItem();
        if (residueBlocked(residue)) return "bio.tray_full";
        if (menu.fuel() > TANK_CAPACITY - BATCH_MB) return "bio.tank_full";
        if (menu.getSlot(0).getItem().isEmpty()) return "no_input";
        if (!acceptsBiomass(menu.getSlot(0).getItem())) return "bio.bad_input";
        if (menu.water() < BATCH_MB) return "steam.low_water";
        return menu.working() ? "bio.mixing" : "bio.ready";
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        String status = status();
        int color = menu.paused() ? IDLE : menu.working() ? GOOD : POWER;
        frame(g, tr(status), color);
        fitted(g, tr(menu.generator ? "bio.motor" : "bio.mixer"), 16, 217, 97, .94f, MUTED);
        switch (page) {
            case MONITOR -> {
                if (menu.generator) engine(g);
                else vat(g);
            }
            case SUPPLY -> supply(g);
            case DIAGNOSTICS -> diagnostics(g, status, color);
            case PORTS -> drawPorts(g);
        }
        finish(g, mx, my, pt);
    }

    private void tank(GuiGraphicsExtractor g, int x, int width, int y, boolean water) {
        int amount = water ? menu.water() : menu.fuel();
        int tint = water ? COLD : OLIVE;
        panelAt(g, x, y, width, 69);
        fitted(g, tr(water ? "thermal.water" : "bio.fuel"), x + 8, y + 8, width - 32, 1f, TEXT);
        fitted(g, Component.literal(amount + " mB"), x + 8, y + 25, width - 32, 1.18f, tint);
        fitted(g, tr("bio.capacity", TANK_CAPACITY), x + 8, y + 48, width - 32, .86f, MUTED);
        sightGlass(g, leftPos + x + width - 21, topPos + y + 6, amount, TANK_CAPACITY, tint);
    }

    private void vat(GuiGraphicsExtractor g) {
        for (int i = 0; i < 2; i++) {
            int x = i == 0 ? 7 : 263, w = i == 0 ? 111 : 121;
            panelAt(g, x, 46, w, 69);
            fitted(g, tr(i == 0 ? "bio.feed" : "bio.residue"), x + 8, 51, w - 16, .92f, MUTED);
            var item = menu.getSlot(i).getItem();
            Component name = item.isEmpty() ? tr(i == 0 ? "bio.insert" : "bio.drawer") : item.getHoverName();
            fitted(g, name, x + (i == 0 ? 30 : 34), 68, w - 39, .92f, TEXT);
            fitted(g, tr(i == 0 ? "bio.from_top" : "bio.from_front"), x + 8, 88, w - 16, .92f, ACCENT);
            fitted(g, i == 0 ? tr("bio.use", BATCH_MB) : tr("bio.each"), x + 8, 101, w - 16, .85f, MUTED);
        }
        tank(g, 7, 111, 119, true);
        tank(g, 263, 121, 119, false);
        modelAt(g, 121, 46, 139, 101, 23, 19);
        panelAt(g, 121, 150, 139, 38);
        int percent = menu.progress() * 100 / BATCH_TICKS;
        fitted(g, tr("bio.batch", BATCH_TICKS / 20), 128, 157, 86, .94f, TEXT);
        value(g, percent + "%", 224, 157, OLIVE);
        bar(g, 128, 171, 125, 10, menu.progress(), BATCH_TICKS, OLIVE);
    }

    private void engine(GuiGraphicsExtractor g) {
        tank(g, 7, 111, 46, false);
        meterCard(g, 119, "thermal.reserve", menu.energy() + " / " + ENERGY_CAPACITY + " FE",
                menu.energy(), ENERGY_CAPACITY, POWER, tr("drive.max_power", TRANSFER));
        preview(g, 23, tr("bio.production"), (menu.working() ? FE_PER_MB : 0) + " FE/t", GOOD);
        panelAt(g, 263, 46, 121, 69);
        fitted(g, tr("bio.delivery"), 271, 53, 104, .95f, MUTED);
        gauge(g, leftPos + 270, topPos + 64, menu.sentToNetwork(), TRANSFER);
        fitted(g, Component.literal(menu.sentToNetwork() + " FE/t"), 324, 75, 53, 1f, POWER);
        fitted(g, tr("bio.terminal"), 271, 100, 104, .92f, TEXT);
        panelAt(g, 263, 119, 121, 69);
        fitted(g, tr("bio.runtime"), 271, 126, 104, .96f, MUTED);
        fitted(g, Component.literal(decimal(menu.fuel() / 20d) + " s"), 271, 141, 104, 1.14f, OLIVE);
        fitted(g, tr("bio.under_load"), 271, 157, 104, .88f, MUTED);
        fitted(g, Component.literal(menu.fuel() * FE_PER_MB + " FE"), 271, 171, 104, 1f, POWER);
    }

    private void supply(GuiGraphicsExtractor g) {
        section(g, menu.generator ? "bio.engine_setup" : "bio.vat_setup");
        if (menu.generator) {
            hint(g, 0, new ItemStack(ModItems.BIOMASS_VAT.get()), "bio.inlet", tr("bio.inlet_hint"));
            hint(g, 1, new ItemStack(ModItems.COPPER_BUSBAR.get()), "drive.fe_out", tr("bio.cable"));
            hint(g, 2, new ItemStack(ModItems.LEAD_ACID_ACCUMULATOR.get()), "thermal.reserve", tr("bio.reserve"));
        } else {
            hint(g, 0, new ItemStack(ModItems.WOOD_PULP.get()), "bio.feed", tr("bio.feed_hint"));
            hint(g, 1, new ItemStack(Items.WATER_BUCKET), "bio.water_in", tr("bio.water_hint", BATCH_MB));
            hint(g, 2, new ItemStack(ModItems.GLASS_PIPE.get()), "bio.outlet", tr("bio.pipe"));
        }
        sideView(g);
    }

    private void diagnostics(GuiGraphicsExtractor g, String status, int color) {
        section(g, "diagnostics");
        row(g, 0, tr("status"), tr(status), color);
        row(g, 1, "bio.fuel", menu.fuel() + " / " + TANK_CAPACITY + " mB", OLIVE);
        if (menu.generator) {
            row(g, 2, "bio.production", (menu.working() ? FE_PER_MB : 0) + " FE/t", GOOD);
            row(g, 3, "bio.delivery", menu.sentToNetwork() + " FE/t", POWER);
            row(g, 4, "thermal.reserve", menu.energy() + " / " + ENERGY_CAPACITY + " FE", POWER);
            row(g, 5, "bio.yield", FE_PER_MB + " FE/mB", OLIVE);
        } else {
            row(g, 2, "thermal.water", menu.water() + " / " + TANK_CAPACITY + " mB", COLD);
            row(g, 3, "bio.feed", "× " + menu.getSlot(0).getItem().getCount(), TEXT);
            row(g, 4, "bio.residue", "× " + menu.getSlot(1).getItem().getCount(), ACCENT);
            row(g, 5, "progress", menu.progress() + " / " + BATCH_TICKS + " t", OLIVE);
        }
        sideView(g);
    }

    private void sideView(GuiGraphicsExtractor g) {
        modelAt(g, 263, 46, 121, 96, -28, 20);
        panelAt(g, 263, 146, 121, 42);
        fitted(g, tr(menu.generator ? "bio.yield" : "bio.batch", BATCH_TICKS / 20), 270, 153, 107, .98f, MUTED);
        value(g, menu.generator ? FE_PER_MB + " FE/mB" : BATCH_MB + " mB", 270, 169, OLIVE);
    }
}
