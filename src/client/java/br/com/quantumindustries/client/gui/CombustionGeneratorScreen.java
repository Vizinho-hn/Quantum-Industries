package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.CombustionGeneratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;
import static br.com.quantumindustries.energy.CombustionGeneratorModel.*;

public final class CombustionGeneratorScreen extends QuiGeneratorScreen<CombustionGeneratorMenu> {
    private static final String[] CONDITIONS = {
            "no_fuel", "full", "generating_solid", "generating_lava", "generating_dual"
    };

    public CombustionGeneratorScreen(CombustionGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.COMBUSTION_GENERATOR.get());
    }

    @Override int count() { return menu.count(); }
    @Override int sample(int channel, int index) { return menu.sample(channel, index); }
    @Override int powerLimit() { return DUAL_FE_PER_TICK; }
    @Override int temperatureLimit() { return MAX_TEMP_C; }
    @Override String channelName(int channel) {
        return switch (channel) {
            case 0 -> "temperature";
            case 1 -> "ambient";
            case 2 -> "efficiency";
            default -> "generation";
        };
    }

    @Override protected void init() {
        super.init();
        if (connectionControls(menu.position, true)) return;
        page("overview", Page.MONITOR, 7, 68);
        page("charts", Page.CHARTS, 78, 54);
        page("fuels", Page.SOURCES, 135, 77);
        page("ledger", Page.READINGS, 215, 62);
        page("automate", Page.AUTOMATION, 280, 61);
        page("spec", Page.SPECS, 344, 40);
        recorderButtons();
        if (page == Page.SPECS) tab("comb.open_codex", null, 123, 168, 146, 15, () -> false, this::openCodex);
    }

    private static String duration(int seconds) {
        if (seconds >= 3600) return seconds / 3600 + " h " + (seconds / 60 % 60) + " min";
        if (seconds >= 60) return seconds / 60 + " min " + seconds % 60 + " s";
        return seconds + " s";
    }

    private int ember() {
        return menu.burnTotal() <= 0 ? 0 : Math.clamp(menu.burnTicks() * 100 / menu.burnTotal(), 0, 100);
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int state = Math.clamp(menu.conditionCode(), 0, CONDITIONS.length - 1);
        var condition = Component.translatable("message.quantumindustries.combustion_generator." + CONDITIONS[state]);
        int tint = state >= 2 ? GOOD : state == 1 ? POWER : IDLE;
        frame(g, condition, tint);
        if (connections) drawConnections(g);
        else switch (page) {
            case MONITOR -> {
                monitor(g, mx, my, menu.generation() * 100, menu.efficiencyBp(), menu.energy(), CAPACITY, 26);
                reservoirs(g, mx, my);
            }
            case CHARTS -> charts(g, mx, my);
            case SOURCES -> fuels(g, mx, my);
            case READINGS -> readings(g, condition, tint);
            case AUTOMATION -> automation(g);
            case SPECS -> specifications(g);
        }
        inventory(g, mx, my);
        finish(g, mx, my, pt);
    }

    private void reservoirs(GuiGraphicsExtractor g, int mx, int my) {
        panelAt(g, 7, 46, 111, 69);
        var stock = menu.solidFuelStack();
        fitted(g, tr("comb.solid_card"), 14, 53, 96, .95f, MUTED);
        var label = !stock.isEmpty() ? stock.getHoverName() : menu.burnTicks() > 0 ? tr("burning") : tr("comb.status_empty");
        fitted(g, label, 14, 68, 95, .95f, TEXT);
        bar(g, 14, 82, 97, 9, menu.burnTicks(), menu.burnTotal(), ACCENT);
        fitted(g, Component.literal(duration(menu.solidRemainingSeconds())), 14, 98, 96, 1f, ACCENT);
        if (hovered(mx, my, 7, 46, 111, 69)) g.setTooltipForNextFrame(
                tr("comb.solid_left").copy().append(" · " + menu.solidRemainingSeconds() + " s"), mx, my);

        panelAt(g, 7, 119, 111, 69);
        fitted(g, tr("comb.lava_name"), 14, 126, 78, .99f, MUTED);
        fitted(g, Component.literal(menu.lavaMb() + " mB"), 14, 142, 80, 1.16f, HOT);
        fitted(g, Component.literal(duration(menu.lavaRemainingSeconds())), 14, 163, 78, 1f, TEXT);
        sightGlass(g, leftPos + 96, topPos + 125, menu.lavaMb(), LAVA_CAPACITY, HOT);
        if (hovered(mx, my, 7, 119, 111, 69))
            g.setTooltipForNextFrame(Component.literal(menu.lavaMb() + " / " + LAVA_CAPACITY + " mB"), mx, my);
    }

    private void inventory(GuiGraphicsExtractor g, int mx, int my) {
        footer(g, menu.ambientC(), TRANSFER);
        fitted(g, tr("temperature"), 15, 244, 51, .9f, MUTED);
        fitted(g, Component.literal(menu.temperatureC() + " °C"), 73, 244, 42, .96f, HOT);
        fitted(g, tr("comb.ember"), 15, 257, 53, .92f, MUTED);
        fitted(g, Component.literal(ember() + "%"), 73, 257, 41, .96f, ACCENT);
        panelAt(g, 298, 198, 108, 76);
        fitted(g, tr("comb.feed"), 308, 206, 90, 1f, TEXT);
        String[] keys = {"comb.slot_solid", "comb.slot_lava", "comb.slot_out"};
        for (int i = 0; i < keys.length; i++) {
            int x = menu.getSlot(i).x;
            fitted(g, tr(keys[i]), x - 5, 248, 27, .86f, MUTED);
            if (!menu.getSlot(i).hasItem() && hovered(mx, my, x - 1, 225, 18, 18))
                g.setTooltipForNextFrame(i == 2 ? tr("comb.drain") : i == 1
                        ? Items.LAVA_BUCKET.getDefaultInstance().getHoverName() : tr("comb.solid_card"), mx, my);
        }
        fitted(g, tr("comb.pipe_hint"), 305, 262, 95, .8f, ACCENT);
    }

    private void fuels(GuiGraphicsExtractor g, int mx, int my) {
        var entries = CombustionFuel.values();
        for (int i = 0; i < entries.length; i++) {
            var fuel = entries[i];
            int x = i < 4 ? 7 : 197, y = 46 + (i % 4) * 31;
            panelAt(g, x, y, 187, 29);
            g.item(fuel.icon(), leftPos + x + 7, topPos + y + 6);
            fitted(g, fuel.title(), x + 28, y + 5, 151, .93f, TEXT);
            int ticks = fuel.ticks();
            String time = ticks % 20 == 0 ? duration(ticks / 20) : decimal(ticks / 20d) + " s";
            fitted(g, Component.literal(time), x + 28, y + 17, 69, .87f, MUTED);
            fitted(g, Component.literal(ticks * fuel.rate() + " FE"), x + 102, y + 17, 78, .9f, POWER);
            if (hovered(mx, my, x, y, 187, 29)) g.setTooltipForNextFrame(fuel.title().copy()
                    .append(" · " + ticks + " t × " + fuel.rate() + " FE/t"), mx, my);
        }
        fitted(g, tr("comb.fuel_note", SOLID_FE_PER_TICK, LAVA_FE_PER_TICK, DUAL_FE_PER_TICK), 14, 175, 364, .94f, ACCENT);
    }

    private void readings(GuiGraphicsExtractor g, Component condition, int tint) {
        panelAt(g, 7, 46, 377, 142);
        reading(g, 0, "comb.mode_label", condition, tint);
        reading(g, 1, "generation", Component.literal(menu.generation() + " FE/t"), GOOD);
        reading(g, 2, "temperature", Component.literal(menu.temperatureC() + " °C"), HOT);
        reading(g, 3, "efficiency", Component.literal(decimal(menu.efficiencyBp() / 100d) + "%"), POWER);
        reading(g, 4, "comb.solid_left", Component.literal(ember() + "%  ·  " + menu.solidRemainingSeconds() + " s"), TEXT);
        reading(g, 5, "comb.lava_name", Component.literal(menu.lavaMb() + " mB  ·  " + menu.lavaRemainingSeconds() + " s"), HOT);
        reading(g, 6, "thermal.reserve", Component.literal(menu.energy() + " / " + CAPACITY + " FE"), POWER);
    }

    private void automation(GuiGraphicsExtractor g) {
        tip(g, 46, Items.COAL, "comb.upg_dual_title", tr("comb.upg_dual_desc", DUAL_FE_PER_TICK, DUAL_TARGET_C));
        tip(g, 94, Items.LAVA_BUCKET, "comb.upg_pipe_title", tr("comb.upg_pipe_desc"));
        tip(g, 142, ModBlocks.LEAD_ACID_ACCUMULATOR.get().asItem(), "comb.upg_throttle_title", tr("comb.upg_throttle_desc"));
    }

    private void tip(GuiGraphicsExtractor g, int y, Item icon, String title, Component hint) {
        panelAt(g, 7, y, 377, 46);
        g.item(icon.getDefaultInstance(), leftPos + 15, topPos + y + 14);
        fitted(g, tr(title), 39, y + 6, 337, 1f, ACCENT);
        int line = 0;
        for (var text : font.split(hint, 336))
            g.text(font, text, leftPos + 39, topPos + y + 19 + line++ * 10, TEXT, false);
    }

    private void specifications(GuiGraphicsExtractor g) {
        panelAt(g, 7, 46, 377, 142);
        reading(g, 0, "comb.info_cap", Component.literal(CAPACITY + " FE · " + TRANSFER + " FE/t"), POWER);
        reading(g, 1, "comb.info_tank", Component.literal(LAVA_CAPACITY + " mB · 1 mB / " + LAVA_TICKS_PER_MB + " t"), HOT);
        reading(g, 2, "comb.mode_label", tr("comb.mode_legend"), ACCENT);
        reading(g, 3, "comb.info_rates", Component.literal(SOLID_FE_PER_TICK + " / " + LAVA_FE_PER_TICK
                + " / " + DUAL_FE_PER_TICK + " FE/t"), TEXT);
        reading(g, 4, "comb.info_temps", Component.literal(SOLID_TARGET_C + " / " + LAVA_TARGET_C
                + " / " + DUAL_TARGET_C + " °C"), HOT);
        reading(g, 5, "comb.info_eff", Component.literal(decimal(SOLID_EFFICIENCY_BP / 100d) + "% / "
                + decimal(LAVA_EFFICIENCY_BP / 100d) + "% / " + decimal(DUAL_EFFICIENCY_BP / 100d) + "%"), GOOD);
    }
}
