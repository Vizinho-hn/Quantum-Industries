package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ThermoelectricModel;
import br.com.quantumindustries.energy.ThermoelectricModel.Coolant;
import br.com.quantumindustries.menu.ThermoelectricMenu;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class ThermoelectricScreen extends QuiGeneratorScreen<ThermoelectricMenu> {
    private static final String[] CONDITIONS = {
            "no_heat", "no_coolant", "overheat", "locked", "no_gradient", "full", "generating"
    };
    private record HotSource(String key, Item icon, int temp) {}
    private record ColdSource(Coolant coolant, Item icon) {
        int temp() { return coolant.temperature(coolant.initialHeat()); }
        String key() { return coolant.name().toLowerCase(Locale.ROOT); }
    }

    private static final List<HotSource> HOT_SOURCES = List.of(
            new HotSource("lava", Items.LAVA_BUCKET, ThermoelectricModel.LAVA),
            new HotSource("fire", Items.FLINT_AND_STEEL, ThermoelectricModel.FIRE),
            new HotSource("magma", Items.MAGMA_BLOCK, ThermoelectricModel.MAGMA),
            new HotSource("lit", Items.CAMPFIRE, ThermoelectricModel.LIT_APPLIANCE)
    );
    private static final List<ColdSource> COLD_SOURCES = List.of(
            new ColdSource(Coolant.BLUE_ICE, Items.BLUE_ICE),
            new ColdSource(Coolant.PACKED_ICE, Items.PACKED_ICE),
            new ColdSource(Coolant.ICE, Items.ICE),
            new ColdSource(Coolant.SNOW, Items.SNOW_BLOCK),
            new ColdSource(Coolant.WATER, Items.WATER_BUCKET),
            new ColdSource(Coolant.FLOWING_WATER, Items.WATER_BUCKET)
    );

    public ThermoelectricScreen(ThermoelectricMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.THERMOELECTRIC_GENERATOR.get());
    }

    @Override int count() { return menu.count(); }
    @Override int sample(int channel, int index) { return menu.sample(channel, index); }
    @Override int powerLimit() { return ThermoelectricModel.MAX_FE; }
    @Override int temperatureLimit() { return ThermoelectricModel.MAX_HOT; }
    @Override String channelName(int channel) {
        return switch (channel) {
            case 0 -> "hot";
            case 1 -> "cold";
            case 2 -> "efficiency";
            default -> "net";
        };
    }

    @Override protected void init() {
        super.init();
        if (connectionControls(menu.position, false)) return;
        page("monitor", Page.MONITOR, 7, 102);
        page("recipes", Page.SOURCES, 112, 88);
        page("charts", Page.CHARTS, 203, 89);
        page("diagnostics", Page.READINGS, 295, 89);
        recorderButtons();
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int state = Math.clamp(menu.value(7), 0, CONDITIONS.length - 1);
        Component condition = Component.translatable("message.quantumindustries.thermoelectric_generator." + CONDITIONS[state]);
        int tint = state == 6 ? GOOD : state == 2 ? HOT : POWER;
        frame(g, state == 6 ? tr("running") : state == 2 ? tr("thermo.diag_overload_fail") : condition, tint);
        if (connections) drawConnections(g);
        else switch (page) {
            case MONITOR -> {
                monitor(g, mx, my, menu.value(5), menu.value(4), menu.value(0),
                        ThermoelectricGeneratorBlockEntity.CAPACITY, 24);
                contact(g, mx, my, true);
                contact(g, mx, my, false);
            }
            case SOURCES -> recipes(g, mx, my);
            case CHARTS -> charts(g, mx, my);
            case READINGS -> readings(g, state, condition, tint);
            default -> throw new IllegalStateException("Unsupported thermoelectric page");
        }
        footer(g, menu.value(3), ThermoelectricGeneratorBlockEntity.TRANSFER);
        fitted(g, tr("heat_in", menu.value(8)), 15, 244, 99, .95f, HOT);
        fitted(g, tr("exchange", menu.value(9)), 15, 257, 99, .95f, COLD);
        fitted(g, tr("modules"), 305, 201, 96, .96f, TEXT);
        finish(g, mx, my, pt);
    }

    private void contact(GuiGraphicsExtractor g, int mx, int my, boolean hot) {
        int y = hot ? 46 : 119, tint = hot ? HOT : COLD;
        int temperature = menu.value(hot ? 1 : 2);
        panelAt(g, 7, y, 111, 69);
        fitted(g, tr(hot ? "hot" : "cold"), 14, y + 7, 75, .98f, MUTED);
        fitted(g, Component.literal(temperature + " °C"), 14, y + 21, 70, 1.22f, tint);
        if (minecraft.level.getBlockEntity(menu.position) instanceof ThermoelectricGeneratorBlockEntity unit) {
            Direction side = hot ? unit.coolantFace().getOpposite() : unit.coolantFace();
            var pos = menu.position.relative(side);
            if (minecraft.level.hasChunkAt(pos)) {
                var source = minecraft.level.getBlockState(pos);
                var icon = source.getBlock().asItem().getDefaultInstance();
                if (source.is(net.minecraft.world.level.block.Blocks.WATER)) icon = Items.WATER_BUCKET.getDefaultInstance();
                if (source.is(net.minecraft.world.level.block.Blocks.LAVA)) icon = Items.LAVA_BUCKET.getDefaultInstance();
                if (source.is(net.minecraft.world.level.block.Blocks.FIRE)) icon = Items.FLINT_AND_STEEL.getDefaultInstance();
                if (!icon.isEmpty()) g.item(icon, leftPos + 92, topPos + y + 9);
                var face = QuiConversionScreen.direction(side);
                fitted(g, face, 14, y + 39, 51, .9f, TEXT);
                if (hovered(mx, my, 7, y, 111, 37))
                    g.setTooltipForNextFrame(face.copy().append(" · ").append(source.getBlock().getName()), mx, my);
            }
        }
        if (hot) {
            int delta = menu.value(1) - menu.value(2);
            fitted(g, Component.literal("ΔT " + delta + " K"), 57, y + 39, 55, .95f, ACCENT);
            bar(g, 14, y + 52, 97, 9, temperature, temperatureLimit(), temperature > temperatureLimit() ? 0xffe46246 : HOT);
            if (hovered(mx, my, 7, y + 37, 111, 31))
                g.setTooltipForNextFrame(tr("limit_thermal", temperatureLimit()), mx, my);
        } else {
            int left = menu.value(6);
            fitted(g, Component.literal(left + "%"), 77, y + 39, 32, .95f, left < 35 ? POWER : COLD);
            bar(g, 14, y + 52, 97, 9, left, 100, COLD);
            if (hovered(mx, my, 7, y + 37, 111, 31))
                g.setTooltipForNextFrame(tr("thermo.coolant_tooltip", left), mx, my);
        }
    }

    private void readings(GuiGraphicsExtractor g, int state, Component condition, int tint) {
        panelAt(g, 7, 46, 377, 142);
        int left = menu.value(6);
        boolean aboveLimit = menu.value(1) > temperatureLimit();
        int delta = menu.value(1) - menu.value(2);
        reading(g, 0, "status", condition, tint);
        reading(g, 1, "cooling", tr(left <= 0 ? "thermo.diag_cooling_none"
                : left <= 35 ? "thermo.diag_cooling_low" : "thermo.diag_cooling_ok"), left <= 35 ? POWER : GOOD);
        reading(g, 2, "hot", tr(aboveLimit ? "thermo.diag_overload_fail" : "thermo.diag_overload_ok"), aboveLimit ? HOT : TEXT);
        reading(g, 3, "thermo.delta_title", Component.literal(delta + " K"), delta > 0 && !aboveLimit ? GOOD : HOT);
        reading(g, 4, "net", tr(state == 6 ? "thermo.diag_gen_ok" : state == 5
                ? "thermo.diag_gen_full" : "thermo.diag_gen_idle"), tint);
        reading(g, 5, "production", Component.literal(powerLimit() + " FE/t"), POWER);
        fitted(g, tr("input_side"), 17, 171, 354, .93f, ACCENT);
    }

    private static Component sourceLabel(String key, int temperature) {
        return Component.translatable("jei.quantumindustries.thermoelectric." + key, temperature);
    }

    private void recipes(GuiGraphicsExtractor g, int mx, int my) {
        panelAt(g, 7, 46, 377, 142);
        fitted(g, tr("source_matrix"), 14, 53, 141, .96f, ACCENT);
        fitted(g, tr("thermo.recipes_hint", powerLimit(), temperatureLimit()), 158, 53, 216, .87f, MUTED);
        fitted(g, tr("recorder.cold"), 17, 70, 38, .9f, COLD);
        fitted(g, tr("recorder.hot"), 17, 83, 38, .9f, HOT);
        for (int col = 0; col < COLD_SOURCES.size(); col++) {
            var cold = COLD_SOURCES.get(col);
            int x = 66 + col * 52;
            g.item(cold.icon().getDefaultInstance(), leftPos + x + 17, topPos + 66);
            fitted(g, Component.literal(cold.temp() + "°"), x + 15, 84, 35, .9f, COLD);
            if (hovered(mx, my, x, 66, 51, 27)) g.setTooltipForNextFrame(sourceLabel(cold.key(), cold.temp()), mx, my);
        }
        for (int row = 0; row < HOT_SOURCES.size(); row++) {
            var hot = HOT_SOURCES.get(row);
            int y = 95 + row * 19;
            g.item(hot.icon().getDefaultInstance(), leftPos + 15, topPos + y);
            fitted(g, Component.literal(hot.temp() + "°"), 34, y + 4, 30, .93f, HOT);
            if (hovered(mx, my, 14, y, 51, 17)) g.setTooltipForNextFrame(sourceLabel(hot.key(), hot.temp()), mx, my);
            for (int col = 0; col < COLD_SOURCES.size(); col++) {
                var cold = COLD_SOURCES.get(col);
                int x = 66 + col * 52;
                double fe = (double) ThermoelectricModel.initialPowerNumerator(hot.temp(), cold.coolant())
                        / ThermoelectricModel.POWER_SCALE;
                boolean overheat = hot.temp() > temperatureLimit();
                int fill = overheat ? 0xff4b302b : fe >= 4 ? 0xff314437 : fe >= 2 ? 0xff354342 : 0xff403b32;
                g.fill(leftPos + x, topPos + y, leftPos + x + 49, topPos + y + 16, fill);
                var label = overheat ? tr("thermo.overheat_short") : Component.literal(decimal(fe));
                text(g, label, x + (49 - font.width(label)) / 2, y + 4, overheat ? HOT : fe >= 4 ? GOOD : TEXT);
                if (hovered(mx, my, x, y, 49, 16)) {
                    var total = overheat ? tr("thermo.diag_overload_fail")
                            : Component.translatable("jei.quantumindustries.thermoelectric.output", decimal(fe));
                    var lines = new java.util.ArrayList<net.minecraft.util.FormattedCharSequence>();
                    for (var line : List.of(sourceLabel(hot.key(), hot.temp()), sourceLabel(cold.key(), cold.temp()), total))
                        lines.addAll(font.split(line, Math.min(235, width - 28)));
                    g.setTooltipForNextFrame(lines, mx, my);
                }
            }
        }
        fitted(g, tr("thermo.recipes_modules"), 14, 173, 361, .9f, MUTED);
    }
}
