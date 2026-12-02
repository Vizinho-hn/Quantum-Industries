package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ThermalHistory;
import br.com.quantumindustries.energy.ThermoelectricModel;
import br.com.quantumindustries.energy.ThermoelectricModel.Coolant;
import br.com.quantumindustries.menu.ThermoelectricMenu;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static br.com.quantumindustries.client.gui.QuiTheme.*;

public final class ThermoelectricScreen extends QuiMachineScreen<ThermoelectricMenu> {
    private static final String[] CONDITIONS = {
            "no_heat", "no_coolant", "overheat", "locked", "no_gradient", "full", "generating"
    };
    private static final int CARD_BORDER = 0xFF1D5F8A;
    private static final int CARD_TOP = 0xFF0B2848;
    private static final int CARD_BOTTOM = 0xFF0A2340;
    private static final int PANEL_BORDER = 0xFF1B6A96;
    private static final int PANEL_TOP = 0xFF0A2442;
    private static final int PANEL_BOTTOM = 0xFF08203A;
    private static final int DIVIDER = 0xFF1B4A6C;
    private static final int GREEN = 0xFF3DF07A;
    private static final int YELLOW = 0xFFFFD23A;
    private static final int WIRE_CYAN = 0xFF26D8F0;
    private static final int BAR_CYAN = 0xFF2EE6F8;
    private static final int DANGER = 0xFFE2473F;

    private enum Page { OVERVIEW, RECIPES }

    private enum NavIcon { BARS, CUBE, GEAR, BOLT, HOT, COLD, WINDOW }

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

    private final ItemStack machineIcon;
    private Page page = Page.OVERVIEW;
    private int channel = 3;
    private int window = ThermalHistory.SIZE;

    public ThermoelectricScreen(ThermoelectricMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.THERMOELECTRIC_GENERATOR.get().asItem().getDefaultInstance());
        this.machineIcon = ModBlocks.THERMOELECTRIC_GENERATOR.get().asItem().getDefaultInstance();
    }

    @Override
    protected void init() {
        super.init();
        if (connectionControls(menu.position, false)) {
            tab("overview", null, 12, 170, 96, 15, () -> false, () -> showConnections(false));
            return;
        }
        // Left navigation stack (Overview / Recipes / Configuration)
        navButton("overview", NavIcon.BARS, 8, 32, 84, 15,
                () -> page == Page.OVERVIEW, () -> page = Page.OVERVIEW);
        navButton("recipes", NavIcon.CUBE, 8, 49, 84, 15,
                () -> page == Page.RECIPES, () -> page = Page.RECIPES);
        navButton("configuration", NavIcon.GEAR, 8, 66, 84, 15,
                () -> false, () -> showConnections(true));

        // Right icon rail (channel selectors + time window; connections=72 and codex=94 are managed by superclass)
        railButton("generation", NavIcon.BOLT, 390, 30,
                () -> page == Page.OVERVIEW && channel == 3, () -> selectChannel(3));
        railButton("efficiency", NavIcon.BARS, 390, 51,
                () -> page == Page.OVERVIEW && channel == 2, () -> selectChannel(2));
        railButton("hot", NavIcon.HOT, 390, 116,
                () -> page == Page.OVERVIEW && channel == 0, () -> selectChannel(0));
        railButton("cold", NavIcon.COLD, 390, 137,
                () -> page == Page.OVERVIEW && channel == 1, () -> selectChannel(1));
        railButton("window", NavIcon.WINDOW, 390, 158,
                () -> window == 30, () -> window = window == 30 ? ThermalHistory.SIZE : 30);
    }

    private void selectChannel(int next) {
        channel = next;
        page = Page.OVERVIEW;
    }

    private void navButton(String key, NavIcon icon, int x, int y, int w, int h,
                           BooleanSupplier selected, Runnable onClick) {
        Component label = tr(key);
        var widget = new Button(Button.builder(label, b -> onClick.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean sel = selected.getAsBoolean();
                boolean hov = isHoveredOrFocused();
                int border = sel ? 0xFF4CF0FF : hov ? 0xFF3989BD : 0xFF2A6FA0;
                int top = sel ? 0xFF14A4BB : hov ? 0xFF17406A : 0xFF123456;
                int bot = sel ? 0xFF0B7790 : hov ? 0xFF10335A : 0xFF0D2A47;
                card(g, getX(), getY(), getWidth(), getHeight(), border, top, bot);
                int iconColor = sel ? 0xFFFFFFFF : 0xFFC3DFF0;
                drawSmallIcon(g, icon, getX() + 5, getY() + 3, iconColor);
                CodexTheme.drawScaledText(g, font, label.getString(), getX() + 18, getY() + 4, 0.78f,
                        sel ? 0xFFFFFFFF : 0xFFCFE6F2);
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }

    private void railButton(String key, NavIcon icon, int x, int y,
                            BooleanSupplier selected, Runnable onClick) {
        Component label = tr(key);
        var widget = new Button(Button.builder(label, b -> onClick.run()).bounds(leftPos + x, topPos + y, 20, 18)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean sel = selected.getAsBoolean();
                boolean hov = isHoveredOrFocused();
                int border = sel ? 0xFF4CF0FF : hov ? 0xFF3989BD : 0xFF2A6FA0;
                int top = sel ? 0xFF14A4BB : hov ? 0xFF17406A : 0xFF123456;
                int bot = sel ? 0xFF0B7790 : hov ? 0xFF10335A : 0xFF0D2A47;
                card(g, getX(), getY(), getWidth(), getHeight(), border, top, bot);
                if (icon == NavIcon.WINDOW) {
                    String tag = window + "s";
                    float s = 0.68f;
                    int tw = Math.round(font.width(tag) * s);
                    CodexTheme.drawScaledText(g, font, tag, getX() + (getWidth() - tw) / 2, getY() + 6, s,
                            sel ? 0xFFFFFFFF : 0xFFC3DFF0);
                } else {
                    int color = switch (icon) {
                        case BOLT -> sel ? 0xFFFFFFFF : YELLOW;
                        case HOT -> sel ? 0xFFFFFFFF : HOT;
                        case COLD -> sel ? 0xFFFFFFFF : COLD;
                        default -> sel ? 0xFFFFFFFF : 0xFFC3DFF0;
                    };
                    drawSmallIcon(g, icon, getX() + 6, getY() + 5, color);
                }
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int state = Math.clamp(menu.value(7), 0, CONDITIONS.length - 1);
        Component condition = Component.translatable("message.quantumindustries.thermoelectric_generator." + CONDITIONS[state]);
        int tint = state == 6 ? GREEN : state == 2 ? DANGER : state == 5 ? BAR_CYAN : YELLOW;
        Component headerStatus = state == 6 ? tr("active") : tr("standby");

        frame(g, headerStatus, tint);
        drawStatusPill(g, headerStatus, state, tint);

        if (connections) {
            drawConnections(g);
            drawBottomFooter(g);
            finish(g, mx, my, pt);
            return;
        }

        drawLeftSidebar(g, state);
        if (page == Page.RECIPES) {
            drawRecipesPanel(g, mx, my);
        } else {
            drawOverviewPanel(g, mx, my, state, condition, tint);
        }
        drawBottomFooter(g);
        finish(g, mx, my, pt);
    }

    private void drawStatusPill(GuiGraphicsExtractor g, Component status, int state, int tint) {
        int x = leftPos + 308, y = topPos + 4, w = 100, h = 20;
        int border = state == 6 ? 0xFF1FD0D8 : state == 2 ? DANGER : state == 5 ? 0xFF3FD6FF : 0xFF2D6586;
        int top = state == 6 ? 0xFF0C3A45 : state == 2 ? 0xFF3E1826 : 0xFF0D2840;
        int bot = state == 6 ? 0xFF0A2E3A : state == 2 ? 0xFF2B101C : 0xFF091E32;
        card(g, x, y, w, h, border, top, bot);

        // Pulsing status dot
        int dotX = x + 10, dotY = y + 7;
        if (state == 6) {
            double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() * 0.0032);
            int haloAlpha = (int) (0x35 + pulse * 0x45) << 24;
            g.fill(dotX - 2, dotY - 2, dotX + 8, dotY + 8, haloAlpha | (GREEN & 0x00FFFFFF));
        }
        g.fill(dotX, dotY, dotX + 6, dotY + 6, tint);
        g.fill(dotX + 1, dotY + 1, dotX + 3, dotY + 3, 0x88FFFFFF);

        float scale = Math.min(0.95f, 74f / Math.max(1, font.width(status)));
        int tw = Math.round(font.width(status) * scale);
        CodexTheme.drawScaledBoldText(g, font, status.getString(),
                x + 20 + Math.max(0, (74 - tw) / 2), y + 6, scale, tint);
    }

    private void drawLeftSidebar(GuiGraphicsExtractor g, int state) {
        card(g, leftPos + 4, topPos + 28, 92, 161, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);

        // INFORMATION section
        g.fill(leftPos + 9, topPos + 85, leftPos + 91, topPos + 86, DIVIDER);
        CodexTheme.drawScaledText(g, font, tr("thermo.info_header").getString(), leftPos + 11, topPos + 88, 0.74f, 0xFFA8DCF0);
        g.fill(leftPos + 9, topPos + 96, leftPos + 91, topPos + 97, DIVIDER);

        drawInfoRow(g, 100, tr("thermo.category").getString(), tr("thermo.category_energy").getString(), 0xFFEAF8FF);
        drawInfoRow(g, 110, tr("thermo.tier").getString(), tr("thermo.tier_value").getString(), 0xFFEAF8FF);
        drawInfoRow(g, 120, tr("thermo.dimensions").getString(), "1 x 1 x 1", 0xFFEAF8FF);

        // OVERALL STATUS section
        g.fill(leftPos + 9, topPos + 131, leftPos + 91, topPos + 132, DIVIDER);
        CodexTheme.drawScaledText(g, font, tr("thermo.status_header").getString(), leftPos + 11, topPos + 134, 0.74f, 0xFFA8DCF0);
        g.fill(leftPos + 9, topPos + 142, leftPos + 91, topPos + 143, DIVIDER);

        boolean active = state == 6;
        boolean full = state == 5;
        boolean overheat = state == 2;
        int coolantPct = menu.value(6);
        boolean noCoolant = state == 1 || coolantPct <= 0;
        boolean lowCoolant = !noCoolant && coolantPct <= 35;

        drawStatusRow(g, 147, active ? GREEN : 0xFF8EA7B8,
                tr("thermo.machine").getString(),
                (active ? tr("active") : tr("standby")).getString(),
                active ? GREEN : 0xFF9DB7C9);

        drawStatusRow(g, 157, active ? GREEN : full ? BAR_CYAN : 0xFF8EA7B8,
                tr("generation").getString(),
                (active ? tr("thermo.stable") : full ? tr("thermo.full_short") : tr("thermo.stopped")).getString(),
                active ? GREEN : full ? BAR_CYAN : 0xFF9DB7C9);

        drawStatusRow(g, 167, noCoolant ? DANGER : lowCoolant ? YELLOW : GREEN,
                tr("cooling").getString(),
                (noCoolant ? tr("thermo.missing") : lowCoolant ? tr("thermo.low") : tr("thermo.normal")).getString(),
                noCoolant ? HOT : lowCoolant ? YELLOW : GREEN);

        drawStatusRow(g, 177, overheat ? DANGER : 0xFF8EA7B8,
                tr("thermo.overload").getString(),
                (overheat ? tr("thermo.yes") : tr("thermo.no")).getString(),
                overheat ? HOT : 0xFF9DB7C9);
    }

    private void drawInfoRow(GuiGraphicsExtractor g, int y, String label, String val, int valColor) {
        float s = 0.70f;
        CodexTheme.drawScaledText(g, font, label, leftPos + 11, topPos + y, s, 0xFFBFE2F2);
        int vw = Math.round(font.width(val) * s);
        CodexTheme.drawScaledText(g, font, val, leftPos + 90 - vw, topPos + y, s, valColor);
    }

    private void drawStatusRow(GuiGraphicsExtractor g, int y, int sqColor, String label, String val, int valColor) {
        g.fill(leftPos + 11, topPos + y + 1, leftPos + 15, topPos + y + 5, sqColor);
        float s = 0.68f;
        int vw = Math.round(font.width(val) * s);
        int maxLabel = Math.max(20, 70 - vw);
        String clipped = clipScaled(label, s, maxLabel);
        CodexTheme.drawScaledText(g, font, clipped, leftPos + 18, topPos + y, s, 0xFFBFE2F2);
        CodexTheme.drawScaledText(g, font, val, leftPos + 90 - vw, topPos + y, s, valColor);
    }

    private void drawOverviewPanel(GuiGraphicsExtractor g, int mx, int my, int state, Component condition, int tint) {
        card(g, leftPos + 99, topPos + 28, 287, 161, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);

        // 3D animated machine preview
        hologramStage(g, leftPos + 103, topPos + 32, 95, 58);
        float yaw = 155f + (float) Math.sin(System.currentTimeMillis() * 0.00055) * 24f;
        model(g, machineIcon, leftPos + 103, topPos + 32, 95, 58, yaw, 22f, false);

        int hot = menu.value(1);
        int cold = menu.value(2);
        int delta = hot - cold;

        // Hot side card
        card(g, leftPos + 202, topPos + 33, 82, 26, DANGER, 0xFF43192A, 0xFF2F1220);
        drawThermometer(g, leftPos + 207, topPos + 38, true);
        CodexTheme.drawScaledText(g, font, tr("hot").getString(), leftPos + 219, topPos + 36, 0.72f, 0xFFFFD9D6);
        CodexTheme.drawScaledBoldText(g, font, hot + " °C", leftPos + 219, topPos + 46, 1.12f, 0xFFFFFFFF);

        // Cold side card
        card(g, leftPos + 202, topPos + 63, 82, 26, 0xFF3AA8FF, 0xFF0F315A, 0xFF0B2748);
        drawThermometer(g, leftPos + 207, topPos + 68, false);
        CodexTheme.drawScaledText(g, font, tr("cold").getString(), leftPos + 219, topPos + 66, 0.72f, 0xFFD6EBFF);
        CodexTheme.drawScaledBoldText(g, font, cold + " °C", leftPos + 219, topPos + 76, 1.12f, 0xFFFFFFFF);

        // Cyan connecting wires into ΔT
        g.fill(leftPos + 284, topPos + 45, leftPos + 294, topPos + 47, WIRE_CYAN);
        g.fill(leftPos + 284, topPos + 75, leftPos + 294, topPos + 77, WIRE_CYAN);
        g.fill(leftPos + 292, topPos + 45, leftPos + 294, topPos + 77, WIRE_CYAN);
        g.fill(leftPos + 294, topPos + 60, leftPos + 302, topPos + 62, WIRE_CYAN);

        // ΔT card
        card(g, leftPos + 302, topPos + 42, 80, 38, 0xFF3FD6FF, 0xFF0E3A60, 0xFF0B2D4D);
        String deltaTitle = tr("thermo.delta_short").getString();
        float dtScale = 0.76f;
        int dtw = Math.round(font.width(deltaTitle) * dtScale);
        CodexTheme.drawScaledText(g, font, deltaTitle, leftPos + 302 + (80 - dtw) / 2, topPos + 47, dtScale, 0xFFD4EEFB);
        String deltaVal = delta + " °C";
        float dvScale = Math.min(1.42f, 70f / Math.max(1, font.width(deltaVal)));
        int dvw = Math.round(font.width(deltaVal) * dvScale);
        CodexTheme.drawScaledBoldText(g, font, deltaVal, leftPos + 302 + (80 - dvw) / 2, topPos + 59, dvScale, 0xFFFFFFFF);
        if (hovered(mx, my, 302, 42, 80, 38)) {
            g.setTooltipForNextFrame(Component.literal(tr("thermo.delta_title").getString() + ": " + delta + " K (" + hot + " °C − " + cold + " °C)"), mx, my);
        }

        // Metrics row: Generation / Efficiency / Cooling
        // 1) Generation (highlighted)
        card(g, leftPos + 103, topPos + 94, 134, 22, 0xFF43E6FF, 0xFF0E4468, 0xFF0B3A5A);
        drawBoltIcon(g, leftPos + 108, topPos + 99, YELLOW);
        String genLabel = tr("thermo.generation_label").getString();
        CodexTheme.drawScaledText(g, font, genLabel, leftPos + 121, topPos + 102, 0.80f, 0xFFFFFFFF);
        String netStr = menu.count() == 0 ? "—" : decimal(menu.value(5) / 100.0) + " FE/t";
        int labelEnd = 123 + Math.round(font.width(genLabel) * 0.80f);
        float netScale = Math.min(1.05f, (233f - labelEnd) / Math.max(1, font.width(netStr)));
        int nw = Math.round(font.width(netStr) * netScale);
        CodexTheme.drawScaledBoldText(g, font, netStr, leftPos + 233 - nw, topPos + 101, netScale, YELLOW);

        // 2) Efficiency
        card(g, leftPos + 240, topPos + 94, 70, 22, CARD_BORDER, 0xFF0C2A4A, CARD_BOTTOM);
        drawGaugeIcon(g, leftPos + 244, topPos + 100, 0xFFCFE7F3);
        CodexTheme.drawScaledText(g, font, tr("efficiency").getString(), leftPos + 258, topPos + 97, 0.66f, 0xFFCFE7F3);
        int effRaw = menu.value(4);
        String effStr = menu.count() == 0 ? "—" : decimal(effRaw / 100.0) + "%";
        CodexTheme.drawScaledBoldText(g, font, effStr, leftPos + 258, topPos + 106, 0.88f,
                menu.count() > 0 && effRaw > 0 ? GREEN : 0xFF9DB7C9);

        // 3) Cooling
        card(g, leftPos + 313, topPos + 94, 69, 22, CARD_BORDER, 0xFF0C2A4A, CARD_BOTTOM);
        drawFanIcon(g, leftPos + 317, topPos + 99, 0xFFCFE7F3);
        CodexTheme.drawScaledText(g, font, tr("cooling").getString(), leftPos + 329, topPos + 97, 0.62f, 0xFFCFE7F3);
        int coolantPct = menu.value(6);
        boolean noCoolant = state == 1 || coolantPct <= 0;
        boolean lowCoolant = !noCoolant && coolantPct <= 35;
        String coolStr = (noCoolant ? tr("thermo.missing") : lowCoolant ? tr("thermo.low") : tr("thermo.adequate")).getString();
        int coolColor = noCoolant ? HOT : lowCoolant ? YELLOW : GREEN;
        float coolScale = Math.min(0.82f, 51f / Math.max(1, font.width(coolStr)));
        CodexTheme.drawScaledBoldText(g, font, coolStr, leftPos + 329, topPos + 106, coolScale, coolColor);
        if (hovered(mx, my, 313, 94, 69, 22)) {
            g.setTooltipForNextFrame(tr("thermo.coolant_tooltip", coolantPct), mx, my);
        }

        // Energy buffer card
        card(g, leftPos + 103, topPos + 119, 184, 22, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        drawBatteryIcon(g, leftPos + 107, topPos + 122, 0xFFBFE9F5);
        CodexTheme.drawScaledText(g, font, tr("thermo.buffer_title").getString(), leftPos + 120, topPos + 122, 0.70f, 0xFFDFF3FB);
        int energy = menu.value(0);
        int pct = ThermoelectricGeneratorBlockEntity.CAPACITY <= 0 ? 0
                : Math.clamp((int) Math.round(energy * 100.0 / ThermoelectricGeneratorBlockEntity.CAPACITY), 0, 100);
        String bufVal = energy + " / " + ThermoelectricGeneratorBlockEntity.CAPACITY + " FE (" + pct + "%)";
        float bvScale = 0.66f;
        int bvw = Math.round(font.width(bufVal) * bvScale);
        CodexTheme.drawScaledText(g, font, bufVal, leftPos + 283 - bvw, topPos + 122, bvScale, 0xFFEAF8FF);
        segmentedBar(g, leftPos + 107, topPos + 131, 176, 7, energy, ThermoelectricGeneratorBlockEntity.CAPACITY,
                0xFFB6D7E6, 0xFF07192E, 0xFF132D42, BAR_CYAN);

        // Generation / telemetry history card
        drawHistoryCard(g, mx, my);

        // Operational diagnostics card
        drawDiagnosticsCard(g, mx, my, state, condition, hot, cold, coolantPct);
    }

    private void drawHistoryCard(GuiGraphicsExtractor g, int mx, int my) {
        card(g, leftPos + 103, topPos + 143, 184, 43, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        drawSmallIcon(g, NavIcon.BARS, leftPos + 107, topPos + 146, 0xFFBFE9F5);

        String channelName = switch (channel) {
            case 0 -> tr("hot").getString();
            case 1 -> tr("cold").getString();
            case 2 -> tr("efficiency").getString();
            default -> tr("generation").getString();
        };
        String unit = channel == 3 ? "FE/t" : channel == 2 ? "%" : "°C";
        CodexTheme.drawScaledText(g, font, tr("thermo.history_title", channelName).getString(),
                leftPos + 117, topPos + 146, 0.70f, 0xFFDFF3FB);
        String winStr = tr("thermo.window_short", window).getString() + " · " + unit;
        int ww = Math.round(font.width(winStr) * 0.62f);
        CodexTheme.drawScaledText(g, font, winStr, leftPos + 283 - ww, topPos + 147, 0.62f, 0xFF9FC7DE);

        int count = menu.count();
        int n = Math.min(count, window);
        int lo = channel == 3 ? 0 : channel == 2 ? 0 : -40;
        int hi = channel == 3 ? 600 : channel == 2 ? 10000 : 250;
        int sum = 0, peak = Integer.MIN_VALUE, latest = 0;
        for (int i = count - n; i < count; i++) {
            int sample = menu.sample(channel, i);
            lo = Math.min(lo, sample);
            hi = Math.max(hi, sample);
            sum += sample;
            peak = Math.max(peak, sample);
            latest = sample;
        }
        double scale = channel >= 2 ? 100.0 : 1.0;

        // Y-axis ticks
        String hiLbl = formatShort(hi / scale);
        String midLbl = formatShort(((lo + hi) / 2.0) / scale);
        String loLbl = formatShort(lo / scale);
        drawRightScaled(g, hiLbl, 122, 155, 0.56f, 0xFFBFE2F2);
        drawRightScaled(g, midLbl, 122, 166, 0.56f, 0xFF8FB8CC);
        drawRightScaled(g, loLbl, 122, 177, 0.56f, 0xFFBFE2F2);

        int graphColor = channel == 3 ? GREEN : channel == 0 ? HOT : channel == 1 ? COLD : YELLOW;
        QuiGraph.draw(g, leftPos + 124, topPos + 155, 102, 27, count, window,
                i -> menu.sample(channel, i), lo, hi, graphColor);

        if (hovered(mx, my, 124, 155, 102, 27)) {
            int idx = count - window + Math.round((mx - leftPos - 124) * (window - 1) / 101f);
            g.setTooltipForNextFrame(idx >= 0 && idx < count
                    ? Component.literal(decimal(menu.sample(channel, idx) / scale) + " " + unit)
                    : tr("no_sample"), mx, my);
        }

        // Legend box (Current / Mean / Peak)
        card(g, leftPos + 229, topPos + 155, 55, 27, CARD_BORDER, 0xFF0A2340, 0xFF071A30);
        String curStr = n == 0 ? "—" : decimal(latest / scale);
        String meanStr = n == 0 ? "—" : decimal(sum / (scale * n));
        String peakStr = n == 0 ? "—" : decimal(peak / scale);
        drawLegendRow(g, 158, GREEN, tr("thermo.current_short").getString(), curStr);
        drawLegendRow(g, 166, YELLOW, tr("thermo.mean_short").getString(), meanStr);
        drawLegendRow(g, 174, BAR_CYAN, tr("thermo.peak_short").getString(), peakStr);

        if (hovered(mx, my, 229, 155, 55, 27)) {
            g.setTooltipForNextFrame(Component.literal(
                    tr("thermo.current_short").getString() + ": " + curStr + " " + unit + "  ·  "
                            + tr("thermo.mean_short").getString() + ": " + meanStr + " " + unit + "  ·  "
                            + tr("thermo.peak_short").getString() + ": " + peakStr + " " + unit), mx, my);
        }
    }

    private void drawLegendRow(GuiGraphicsExtractor g, int y, int color, String label, String val) {
        g.fill(leftPos + 232, topPos + y + 1, leftPos + 235, topPos + y + 4, color);
        CodexTheme.drawScaledText(g, font, label, leftPos + 237, topPos + y, 0.56f, 0xFFBFE2F2);
        drawRightScaled(g, val, 282, y, 0.56f, 0xFFEAF8FF);
    }

    private void drawDiagnosticsCard(GuiGraphicsExtractor g, int mx, int my, int state, Component condition,
                                     int hot, int cold, int coolantPct) {
        card(g, leftPos + 290, topPos + 119, 92, 67, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        drawClipboardIcon(g, leftPos + 294, topPos + 122, 0xFFBFE9F5);
        CodexTheme.drawScaledText(g, font, tr("thermo.diag_header").getString(), leftPos + 304, topPos + 123, 0.72f, 0xFFE2F5FC);
        g.fill(leftPos + 293, topPos + 132, leftPos + 379, topPos + 133, DIVIDER);

        boolean noCoolant = state == 1 || coolantPct <= 0;
        boolean lowCoolant = !noCoolant && coolantPct <= 35;
        boolean overheat = state == 2 || hot > ThermoelectricModel.MAX_HOT;
        boolean deltaOk = !overheat && state != 0 && state != 4 && (hot - cold) > 0;
        boolean generating = state == 6;
        boolean full = state == 5;

        drawDiagItem(g, mx, my, 136,
                noCoolant ? 2 : lowCoolant ? 1 : 0,
                noCoolant ? tr("thermo.diag_cooling_none") : lowCoolant ? tr("thermo.diag_cooling_low") : tr("thermo.diag_cooling_ok"));
        drawDiagItem(g, mx, my, 146,
                overheat ? 2 : 0,
                overheat ? tr("thermo.diag_overload_fail") : tr("thermo.diag_overload_ok"));
        drawDiagItem(g, mx, my, 156,
                deltaOk ? 0 : 2,
                deltaOk ? tr("thermo.diag_delta_ok") : tr("thermo.diag_delta_low"));
        drawDiagItem(g, mx, my, 166,
                generating ? 0 : full ? 1 : 2,
                generating ? tr("thermo.diag_gen_ok") : full ? tr("thermo.diag_gen_full") : tr("thermo.diag_gen_idle"));
        drawDiagItem(g, mx, my, 176,
                generating ? 0 : full ? 1 : 2,
                generating ? tr("thermo.diag_all_ok") : condition);
    }

    /** status: 0 = ok (green), 1 = warn (amber), 2 = error (red). */
    private void drawDiagItem(GuiGraphicsExtractor g, int mx, int my, int y, int status, Component text) {
        int bx = leftPos + 294, by = topPos + y;
        int bg = status == 0 ? 0xFF27C95A : status == 1 ? 0xFFD99A26 : DANGER;
        g.fill(bx, by, bx + 7, by + 7, bg);
        if (status == 0) {
            // Crisp 7x7 checkmark
            g.fill(bx + 1, by + 3, bx + 2, by + 5, 0xFFFFFFFF);
            g.fill(bx + 2, by + 4, bx + 3, by + 6, 0xFFFFFFFF);
            g.fill(bx + 3, by + 3, bx + 4, by + 5, 0xFFFFFFFF);
            g.fill(bx + 4, by + 2, bx + 5, by + 4, 0xFFFFFFFF);
            g.fill(bx + 5, by + 1, bx + 6, by + 3, 0xFFFFFFFF);
        } else if (status == 1) {
            // Exclamation
            g.fill(bx + 3, by + 1, bx + 4, by + 4, 0xFF0A1424);
            g.fill(bx + 3, by + 5, bx + 4, by + 6, 0xFF0A1424);
        } else {
            // Cross
            g.fill(bx + 1, by + 1, bx + 3, by + 3, 0xFFFFFFFF);
            g.fill(bx + 4, by + 1, bx + 6, by + 3, 0xFFFFFFFF);
            g.fill(bx + 3, by + 3, bx + 4, by + 4, 0xFFFFFFFF);
            g.fill(bx + 1, by + 4, bx + 3, by + 6, 0xFFFFFFFF);
            g.fill(bx + 4, by + 4, bx + 6, by + 6, 0xFFFFFFFF);
        }

        float s = 0.65f;
        String full = text.getString();
        String shown = clipScaled(full, s, 74);
        int textColor = status == 0 ? 0xFFE2F5FC : status == 1 ? YELLOW : 0xFFFFB2A8;
        CodexTheme.drawScaledText(g, font, shown, leftPos + 304, topPos + y + 1, s, textColor);
        if (!shown.equals(full) && hovered(mx, my, 293, y, 86, 9)) {
            g.setTooltipForNextFrame(text, mx, my);
        }
    }

    private void drawRecipesPanel(GuiGraphicsExtractor g, int mx, int my) {
        card(g, leftPos + 99, topPos + 28, 287, 161, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);
        CodexTheme.drawScaledBoldText(g, font, tr("thermo.recipes_title").getString(), leftPos + 108, topPos + 34, 0.88f, 0xFFE6F7FF);
        CodexTheme.drawScaledText(g, font,
                tr("thermo.recipes_hint", ThermoelectricModel.MAX_FE, ThermoelectricModel.MAX_HOT).getString(),
                leftPos + 108, topPos + 45, 0.70f, 0xFF9FC7DE);
        g.fill(leftPos + 106, topPos + 54, leftPos + 379, topPos + 55, DIVIDER);

        int colLeft = 148;
        int colW = 38;
        int rowTop = 81;
        int rowH = 21;

        // Cold headers
        for (int c = 0; c < COLD_SOURCES.size(); c++) {
            var cold = COLD_SOURCES.get(c);
            int cx = colLeft + c * colW;
            g.item(cold.icon().getDefaultInstance(), leftPos + cx + 11, topPos + 57);
            String temp = cold.temp() + "°";
            int tw = Math.round(font.width(temp) * 0.64f);
            CodexTheme.drawScaledText(g, font, temp, leftPos + cx + (colW - tw) / 2, topPos + 73, 0.64f, COLD);
            if (hovered(mx, my, cx, 57, colW, 22)) {
                g.setTooltipForNextFrame(Component.translatable("jei.quantumindustries.thermoelectric." + cold.key(), cold.temp()), mx, my);
            }
        }

        // Hot rows + output cells
        for (int r = 0; r < HOT_SOURCES.size(); r++) {
            var hot = HOT_SOURCES.get(r);
            int ry = rowTop + r * rowH;
            g.item(hot.icon().getDefaultInstance(), leftPos + 107, topPos + ry + 2);
            CodexTheme.drawScaledText(g, font, hot.temp() + "°", leftPos + 125, topPos + ry + 7, 0.64f,
                    hot.temp() > ThermoelectricModel.MAX_HOT ? DANGER : HOT);
            if (hovered(mx, my, 106, ry, 40, rowH)) {
                g.setTooltipForNextFrame(Component.translatable("jei.quantumindustries.thermoelectric." + hot.key(), hot.temp()), mx, my);
            }

            for (int c = 0; c < COLD_SOURCES.size(); c++) {
                var cold = COLD_SOURCES.get(c);
                int cx = colLeft + c * colW;
                int scaled = ThermoelectricModel.initialPowerNumerator(hot.temp(), cold.coolant());
                double fe = (double) scaled / ThermoelectricModel.POWER_SCALE;
                boolean overheat = hot.temp() > ThermoelectricModel.MAX_HOT;

                int cellBorder = overheat ? 0xFF7D2A2E : fe >= 4.0 ? 0xFF26A870 : fe >= 2.0 ? 0xFF1F7EA8 : 0xFF1A4666;
                int cellBg = overheat ? 0xFF33141E : fe >= 4.0 ? 0xFF0E3930 : fe >= 2.0 ? 0xFF0C2E4A : 0xFF092038;
                card(g, leftPos + cx + 2, topPos + ry + 2, colW - 4, rowH - 4, cellBorder, cellBg, cellBg);

                String cellText = overheat ? tr("thermo.overheat_short").getString() : decimal(fe);
                int textColor = overheat ? HOT : fe >= 4.0 ? GREEN : fe >= 2.0 ? BAR_CYAN : YELLOW;
                float s = 0.72f;
                int tw = Math.round(font.width(cellText) * s);
                CodexTheme.drawScaledText(g, font, cellText,
                        leftPos + cx + (colW - tw) / 2, topPos + ry + 7, s, textColor);

                if (hovered(mx, my, cx + 2, ry + 2, colW - 4, rowH - 4)) {
                    Component hotLbl = Component.translatable("jei.quantumindustries.thermoelectric." + hot.key(), hot.temp());
                    Component coldLbl = Component.translatable("jei.quantumindustries.thermoelectric." + cold.key(), cold.temp());
                    Component outLbl = Component.translatable("jei.quantumindustries.thermoelectric.output",
                            String.format(Locale.ROOT, "%.2f", fe));
                    g.setTooltipForNextFrame(Component.literal(hotLbl.getString() + " + " + coldLbl.getString() + " → " + outLbl.getString()), mx, my);
                }
            }
        }

        CodexTheme.drawScaledText(g, font, tr("thermo.recipes_modules").getString(),
                leftPos + 108, topPos + 174, 0.70f, 0xFFBFE2F2);
    }

    private void drawBottomFooter(GuiGraphicsExtractor g) {
        // Left thermal telemetry card inside the inventory bar
        card(g, leftPos + 9, topPos + 212, 112, 61, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        drawPackIcon(g, leftPos + 102, topPos + 198, 0xFFBFE9F5);

        float s = 0.72f;
        drawFooterRow(g, 217, tr("ambient").getString(), menu.value(3) + " °C", 0xFFEAF8FF, s);
        drawFooterRow(g, 231, tr("transfer").getString(), ThermoelectricGeneratorBlockEntity.TRANSFER + " FE/t", YELLOW, s);
        CodexTheme.drawScaledText(g, font, tr("heat_in", menu.value(8)).getString(), leftPos + 15, topPos + 245, s, HOT);
        CodexTheme.drawScaledText(g, font, tr("exchange", menu.value(9)).getString(), leftPos + 15, topPos + 258, s, COLD);

        // Right thermal modules card around the 4 real module slots (320, 219)
        card(g, leftPos + 298, topPos + 198, 108, 76, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        String modTitle = tr("modules").getString();
        float ms = Math.min(0.76f, 98f / Math.max(1, font.width(modTitle)));
        int mw = Math.round(font.width(modTitle) * ms);
        CodexTheme.drawScaledText(g, font, modTitle, leftPos + 298 + (108 - mw) / 2, topPos + 204, ms, 0xFFA8DCF0);
    }

    private void drawFooterRow(GuiGraphicsExtractor g, int y, String label, String val, int color, float s) {
        CodexTheme.drawScaledText(g, font, label, leftPos + 15, topPos + y, s, 0xFFA2C2D8);
        int vw = Math.round(font.width(val) * s);
        CodexTheme.drawScaledText(g, font, val, leftPos + 116 - vw, topPos + y, s, color);
    }

    private boolean hovered(int mx, int my, int x, int y, int w, int h) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h;
    }

    private void drawRightScaled(GuiGraphicsExtractor g, String text, int rightX, int y, float scale, int color) {
        int w = Math.round(font.width(text) * scale);
        CodexTheme.drawScaledText(g, font, text, leftPos + rightX - w, topPos + y, scale, color);
    }

    private String clipScaled(String text, float scale, int maxPx) {
        if (Math.round(font.width(text) * scale) <= maxPx) return text;
        int rawMax = Math.max(8, (int) Math.floor(maxPx / scale) - font.width("…"));
        return font.plainSubstrByWidth(text, rawMax) + "…";
    }

    private String formatShort(double value) {
        return Math.abs(value - Math.rint(value)) < 0.05
                ? Long.toString(Math.round(value))
                : decimal(value);
    }

    // ---------- Compact crisp pixel-art icons ----------

    private static void drawSmallIcon(GuiGraphicsExtractor g, NavIcon icon, int x, int y, int color) {
        switch (icon) {
            case BARS -> {
                g.fill(x, y + 5, x + 2, y + 8, color);
                g.fill(x + 3, y + 3, x + 5, y + 8, color);
                g.fill(x + 6, y + 1, x + 8, y + 8, color);
            }
            case CUBE -> {
                g.fill(x + 2, y + 1, x + 6, y + 2, color);
                g.fill(x + 1, y + 2, x + 7, y + 3, color);
                g.fill(x + 1, y + 3, x + 2, y + 7, color);
                g.fill(x + 6, y + 3, x + 7, y + 7, color);
                g.fill(x + 3, y + 4, x + 5, y + 8, color);
                g.fill(x + 2, y + 7, x + 6, y + 8, color);
            }
            case GEAR -> {
                g.fill(x + 3, y + 1, x + 5, y + 8, color);
                g.fill(x + 1, y + 3, x + 8, y + 5, color);
                g.fill(x + 2, y + 2, x + 7, y + 7, color);
                g.fill(x + 3, y + 3, x + 5, y + 5, 0xFF0D2A47);
            }
            case BOLT -> {
                g.fill(x + 4, y, x + 6, y + 3, color);
                g.fill(x + 2, y + 2, x + 5, y + 4, color);
                g.fill(x + 1, y + 4, x + 7, y + 5, color);
                g.fill(x + 4, y + 5, x + 6, y + 7, color);
                g.fill(x + 3, y + 6, x + 5, y + 9, color);
            }
            case HOT, COLD -> {
                int fill = icon == NavIcon.HOT ? 0xFFFF4D4D : 0xFF35B4FF;
                g.fill(x + 3, y, x + 5, y + 6, 0xFFE6F3FA);
                g.fill(x + 2, y + 5, x + 6, y + 8, 0xFFE6F3FA);
                g.fill(x + 3, y + 5, x + 5, y + 7, fill);
                if (icon == NavIcon.HOT) g.fill(x + 3, y + 2, x + 5, y + 6, fill);
            }
            case WINDOW -> {
                g.fill(x + 1, y + 3, x + 7, y + 5, color);
            }
        }
    }

    private static void drawThermometer(GuiGraphicsExtractor g, int x, int y, boolean hot) {
        int mercury = hot ? 0xFFFF3D3D : 0xFF35B4FF;
        // Outer white casing
        g.fill(x + 2, y, x + 6, y + 10, 0xFFE6F3FA);
        g.fill(x + 1, y + 9, x + 7, y + 15, 0xFFE6F3FA);
        // Dark interior cavity
        g.fill(x + 3, y + 1, x + 5, y + 10, 0xFF0A1424);
        // Mercury bulb & column
        g.fill(x + 2, y + 10, x + 6, y + 14, mercury);
        int top = hot ? y + 2 : y + 6;
        g.fill(x + 3, top, x + 5, y + 11, mercury);
    }

    private static void drawBoltIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 5, y, x + 8, y + 3, color);
        g.fill(x + 3, y + 2, x + 7, y + 5, color);
        g.fill(x + 1, y + 5, x + 9, y + 7, color);
        g.fill(x + 4, y + 7, x + 8, y + 9, color);
        g.fill(x + 3, y + 9, x + 6, y + 12, color);
    }

    private static void drawGaugeIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 2, y, x + 9, y + 1, color);
        g.fill(x + 1, y + 1, x + 2, y + 3, color);
        g.fill(x + 9, y + 1, x + 10, y + 3, color);
        g.fill(x, y + 3, x + 1, y + 8, color);
        g.fill(x + 10, y + 3, x + 11, y + 8, color);
        g.fill(x + 4, y + 6, x + 7, y + 8, color);
        // Needle pointing toward high efficiency
        g.fill(x + 6, y + 4, x + 7, y + 6, GREEN);
        g.fill(x + 7, y + 2, x + 8, y + 4, GREEN);
    }

    private static void drawFanIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 4, y, x + 7, y + 4, color);
        g.fill(x + 6, y + 5, x + 10, y + 8, color);
        g.fill(x, y + 5, x + 4, y + 8, color);
        g.fill(x + 4, y + 4, x + 6, y + 6, 0xFF3DF07A);
    }

    private static void drawBatteryIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 9, y + 1, color);
        g.fill(x, y + 5, x + 9, y + 6, color);
        g.fill(x, y, x + 1, y + 6, color);
        g.fill(x + 8, y, x + 9, y + 6, color);
        g.fill(x + 9, y + 2, x + 10, y + 4, color);
        g.fill(x + 2, y + 2, x + 4, y + 4, BAR_CYAN);
        g.fill(x + 5, y + 2, x + 7, y + 4, BAR_CYAN);
    }

    private static void drawClipboardIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 2, y, x + 6, y + 2, color);
        g.fill(x, y + 1, x + 8, y + 2, color);
        g.fill(x, y + 1, x + 1, y + 8, color);
        g.fill(x + 7, y + 1, x + 8, y + 8, color);
        g.fill(x, y + 7, x + 8, y + 8, color);
        g.fill(x + 2, y + 3, x + 6, y + 4, color);
        g.fill(x + 2, y + 5, x + 5, y + 6, color);
    }

    private static void drawPackIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 2, y, x + 6, y + 1, color);
        g.fill(x + 1, y + 1, x + 7, y + 2, color);
        g.fill(x, y + 2, x + 1, y + 8, color);
        g.fill(x + 7, y + 2, x + 8, y + 8, color);
        g.fill(x, y + 7, x + 8, y + 8, color);
        g.fill(x + 2, y + 4, x + 6, y + 6, color);
    }
}
