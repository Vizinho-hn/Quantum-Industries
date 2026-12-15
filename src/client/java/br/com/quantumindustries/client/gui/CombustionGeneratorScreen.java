package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.client.codex.CodexMachinePreviewState;
import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ThermalHistory;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.menu.CombustionGeneratorMenu;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Vector2f;

import static br.com.quantumindustries.client.gui.QuiTheme.*;

public final class CombustionGeneratorScreen extends QuiMachineScreen<CombustionGeneratorMenu> {
    private static final String[] CONDITIONS = {
            "no_fuel", "full", "generating_solid", "generating_lava", "generating_dual"
    };

    private static final int CARD_BORDER = 0xFF1E6490;
    private static final int CARD_TOP = 0xFF0B2746;
    private static final int CARD_BOTTOM = 0xFF081F38;
    private static final int PANEL_BORDER = 0xFF1D74A4;
    private static final int PANEL_TOP = 0xFF09223E;
    private static final int PANEL_BOTTOM = 0xFF06192F;
    private static final int DIVIDER = 0xFF1B4E72;
    private static final int GREEN = 0xFF39F078;
    private static final int GREEN_BORDER = 0xFF32E274;
    private static final int YELLOW = 0xFFFFD542;
    private static final int WIRE_CYAN = 0xFF2EF2FF;
    private static final int BAR_CYAN = 0xFF30ECFF;
    private static final int LAVA_ORANGE = 0xFFFF8C1A;
    private static final int LAVA_BORDER = 0xFFD84B35;
    private static final int SOLID_BORDER = 0xFF289AD6;
    private static final int DANGER = 0xFFE2473F;

    private enum TopTab { MONITORING, CONFIG, FUELS, UPGRADES, INFO }
    private enum SubView { OVERVIEW, GRAPHS, LOGS }
    private enum IconKind {
        BARS, GEAR, FUEL, ARROW_UP, INFO, GAUGE, DOC, DOUBLE_CHEVRON, CHEVRON_UP
    }

    private record FuelEntry(Item icon, String nameKey, String rateText, String durationText, String totalText) {}

    private static final List<FuelEntry> FUEL_ENTRIES = List.of(
            new FuelEntry(Items.LAVA_BUCKET, "comb.fuel_lava", "8 FE/t", "100 s / 1000 mB", "16.000 FE"),
            new FuelEntry(Items.COAL, "comb.fuel_coal", "6 FE/t", "80 s", "9.600 FE"),
            new FuelEntry(Items.COAL_BLOCK, "comb.fuel_coal_block", "6 FE/t", "800 s", "96.000 FE"),
            new FuelEntry(Items.BLAZE_ROD, "comb.fuel_blaze", "6 FE/t", "120 s", "14.400 FE"),
            new FuelEntry(Items.OAK_LOG, "comb.fuel_wood", "6 FE/t", "15 s", "1.800 FE"),
            new FuelEntry(Items.MAGMA_BLOCK, "comb.fuel_dual", "10 FE/t", "comb.fuel_dual_note", "+67%")
    );

    private final ItemStack machineIcon;
    private final ItemStack lavaIcon = new ItemStack(Items.LAVA_BUCKET);
    private final ItemStack defaultCoalIcon = new ItemStack(Items.COAL);

    private TopTab topTab = TopTab.MONITORING;
    private SubView subView = SubView.OVERVIEW;
    private int channel = 3;
    private int window = ThermalHistory.SIZE;

    private MachineFaces.Medium configMedium = MachineFaces.Medium.ENERGY;
    private boolean configSync;

    public CombustionGeneratorScreen(CombustionGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ModBlocks.COMBUSTION_GENERATOR.get().asItem().getDefaultInstance());
        this.machineIcon = ModBlocks.COMBUSTION_GENERATOR.get().asItem().getDefaultInstance();
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        menu.showingFaces = (topTab == TopTab.CONFIG);

        // Horizontal Top Tab Bar (y = 24..40, matching preview layout)
        topTabButton("comb.tab_monitoring", IconKind.BARS, 5, 24, 82, 16,
                () -> topTab == TopTab.MONITORING, () -> selectTopTab(TopTab.MONITORING));
        topTabButton("comb.tab_config", IconKind.GEAR, 90, 24, 78, 16,
                () -> topTab == TopTab.CONFIG, () -> selectTopTab(TopTab.CONFIG));
        topTabButton("comb.fuels", IconKind.FUEL, 171, 24, 76, 16,
                () -> topTab == TopTab.FUELS, () -> selectTopTab(TopTab.FUELS));
        topTabButton("comb.tab_upgrades", IconKind.ARROW_UP, 250, 24, 68, 16,
                () -> topTab == TopTab.UPGRADES, () -> selectTopTab(TopTab.UPGRADES));
        topTabButton("comb.tab_info", IconKind.INFO, 321, 24, 68, 16,
                () -> topTab == TopTab.INFO, () -> selectTopTab(TopTab.INFO));

        // Right vertical quick-rail (x = 392..412)
        railIconButton("comb.rail_cycle", IconKind.DOUBLE_CHEVRON, 392, 43,
                () -> false, this::cycleView);
        railIconButton("comb.tab_config", IconKind.GEAR, 392, 67,
                () -> topTab == TopTab.CONFIG,
                () -> selectTopTab(topTab == TopTab.CONFIG ? TopTab.MONITORING : TopTab.CONFIG));
        railIconButton("codex", IconKind.DOC, 392, 91,
                () -> false, this::openCodex);
        railIconButton("comb.rail_channel", IconKind.BARS, 392, 115,
                () -> topTab == TopTab.MONITORING && channel != 3, this::cycleChannel);
        railIconButton("window", IconKind.CHEVRON_UP, 392, 139,
                () -> window == 30, () -> window = window == 30 ? ThermalHistory.SIZE : 30);

        if (topTab == TopTab.CONFIG) {
            buildConfigWidgets();
            return;
        }

        // Left sidebar sub-tabs (always accessible; jump to Monitoring sub-view on click)
        subTabButton("comb.sub_overview", IconKind.GAUGE, 8, 46, 84, 12,
                () -> topTab == TopTab.MONITORING && subView == SubView.OVERVIEW,
                () -> selectMonitoring(SubView.OVERVIEW));
        subTabButton("comb.sub_graphs", IconKind.BARS, 8, 60, 84, 12,
                () -> topTab == TopTab.MONITORING && subView == SubView.GRAPHS,
                () -> selectMonitoring(SubView.GRAPHS));
        subTabButton("comb.sub_logs", IconKind.DOC, 8, 74, 84, 12,
                () -> topTab == TopTab.MONITORING && subView == SubView.LOGS,
                () -> selectMonitoring(SubView.LOGS));

        if (topTab == TopTab.INFO) {
            actionButton("comb.open_codex", 108, 173, 148, 17, this::openCodex);
        }
    }

    private void buildConfigWidgets() {
        configToggleButton("energy", 12, 49, 86, 15,
                () -> configMedium == MachineFaces.Medium.ENERGY,
                () -> configMedium = MachineFaces.Medium.ENERGY);
        configToggleButton("items", 102, 49, 82, 15,
                () -> configMedium == MachineFaces.Medium.ITEMS,
                () -> configMedium = MachineFaces.Medium.ITEMS);
        configToggleButton("sync", 190, 49, 192, 15,
                () -> configSync,
                () -> configSync = !configSync);
        for (int i = 0; i < 6; i++) {
            int side = i;
            configCycleButton(362, 77 + i * 19, side);
        }
    }

    private void selectTopTab(TopTab next) {
        if (topTab == next) return;
        topTab = next;
        rebuildWidgets();
    }

    private void selectMonitoring(SubView next) {
        boolean needRebuild = topTab != TopTab.MONITORING;
        topTab = TopTab.MONITORING;
        subView = next;
        if (needRebuild) rebuildWidgets();
    }

    private void cycleView() {
        if (topTab != TopTab.MONITORING) {
            selectTopTab(TopTab.MONITORING);
            return;
        }
        subView = switch (subView) {
            case OVERVIEW -> SubView.GRAPHS;
            case GRAPHS -> SubView.LOGS;
            case LOGS -> SubView.OVERVIEW;
        };
    }

    private void cycleChannel() {
        channel = switch (channel) {
            case 3 -> 0;
            case 0 -> 2;
            default -> 3;
        };
        if (topTab != TopTab.MONITORING) {
            topTab = TopTab.MONITORING;
            subView = SubView.OVERVIEW;
            rebuildWidgets();
        }
    }

    // ---------- Custom styled buttons ----------

    private void topTabButton(String key, IconKind icon, int x, int y, int w, int h,
                              BooleanSupplier selected, Runnable onClick) {
        Component label = tr(key);
        var widget = new Button(Button.builder(label, b -> onClick.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean sel = selected.getAsBoolean();
                boolean hov = isHoveredOrFocused();
                if (sel) {
                    g.fill(getX() - 1, getY() - 1, getX() + getWidth() + 1, getY() + getHeight() + 1, 0x4432ECFF);
                }
                int border = sel ? 0xFF4CF4FF : hov ? 0xFF3E94CA : 0xFF285F86;
                int top = sel ? 0xFF105874 : hov ? 0xFF143C62 : 0xFF0C233A;
                int bot = sel ? 0xFF0A3950 : hov ? 0xFF0D2C4B : 0xFF08192B;
                chamferCard(g, getX(), getY(), getWidth(), getHeight(), border, top, bot);
                if (sel) {
                    g.fill(getX() + 3, getY() + getHeight() - 2, getX() + getWidth() - 3, getY() + getHeight() - 1, 0xAA6CF8FF);
                }

                String text = label.getString();
                float s = Math.min(0.72f, (getWidth() - 19f) / Math.max(1, font.width(text)));
                int tw = Math.round(font.width(text) * s);
                int totalW = 10 + 3 + tw;
                int startX = getX() + Math.max(4, (getWidth() - totalW) / 2);
                int iconColor = sel ? 0xFF5CF6FF : hov ? 0xFFD8F0FF : 0xFF9AC2DC;
                drawIcon(g, icon, startX, getY() + 4, iconColor);
                CodexTheme.drawScaledText(g, font, text, startX + 12, getY() + 5, s,
                        sel ? 0xFFFFFFFF : hov ? 0xFFE6F6FF : 0xFFB8D4E8);
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }

    private void subTabButton(String key, IconKind icon, int x, int y, int w, int h,
                              BooleanSupplier selected, Runnable onClick) {
        Component label = tr(key);
        var widget = new Button(Button.builder(label, b -> onClick.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean sel = selected.getAsBoolean();
                boolean hov = isHoveredOrFocused();
                int border = sel ? 0xFF4CF4FF : hov ? 0xFF3989BD : 0xFF215276;
                int top = sel ? 0xFF126B84 : hov ? 0xFF153D64 : 0xFF0D2844;
                int bot = sel ? 0xFF0A475E : hov ? 0xFF0E2D4C : 0xFF091D34;
                card(g, getX(), getY(), getWidth(), getHeight(), border, top, bot);
                int iconColor = sel ? 0xFFFFFFFF : 0xFFAAD2EA;
                drawIcon(g, icon, getX() + 4, getY() + 2, iconColor);
                String text = label.getString();
                float s = Math.min(0.66f, (getWidth() - 18f) / Math.max(1, font.width(text)));
                CodexTheme.drawScaledText(g, font, text, getX() + 15, getY() + 3, s,
                        sel ? 0xFFFFFFFF : 0xFFC5DFEF);
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }

    private void railIconButton(String key, IconKind icon, int x, int y,
                                BooleanSupplier selected, Runnable onClick) {
        Component label = tr(key);
        var widget = new Button(Button.builder(label, b -> onClick.run()).bounds(leftPos + x, topPos + y, 20, 20)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean sel = selected.getAsBoolean();
                boolean hov = isHoveredOrFocused();
                int border = sel ? 0xFF4CF4FF : hov ? 0xFF3E94CA : 0xFF286088;
                int top = sel ? 0xFF125A78 : hov ? 0xFF163F68 : 0xFF0D2640;
                int bot = sel ? 0xFF0A3C54 : hov ? 0xFF0E2D4E : 0xFF081B30;
                chamferCard(g, getX(), getY(), getWidth(), getHeight(), border, top, bot);
                int color = sel ? 0xFF5CF6FF : hov ? 0xFFFFFFFF : 0xFFC4E2F4;
                if (icon == IconKind.CHEVRON_UP) {
                    drawIcon(g, IconKind.CHEVRON_UP, getX() + 6, getY() + 4, color);
                    String tag = window + "s";
                    float s = 0.48f;
                    int tw = Math.round(font.width(tag) * s);
                    CodexTheme.drawScaledText(g, font, tag, getX() + (getWidth() - tw) / 2, getY() + 13, s,
                            sel ? 0xFF5CF6FF : 0xFF9AC2DC);
                } else {
                    drawIcon(g, icon, getX() + 6, getY() + 6, color);
                }
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }

    private void actionButton(String key, int x, int y, int w, int h, Runnable onClick) {
        Component label = tr(key);
        var widget = new Button(Button.builder(label, b -> onClick.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean hov = isHoveredOrFocused();
                int border = hov ? 0xFF6CF8FF : 0xFF36D8F0;
                int top = hov ? 0xFF166B8A : 0xFF104F6B;
                int bot = hov ? 0xFF0D4D66 : 0xFF0A364C;
                chamferCard(g, getX(), getY(), getWidth(), getHeight(), border, top, bot);
                CodexTheme.drawIcon(g, CodexTheme.ICON_BOOK, getX() + 6, getY() + 3, 11);
                String text = label.getString();
                float s = Math.min(0.74f, (getWidth() - 24f) / Math.max(1, font.width(text)));
                CodexTheme.drawScaledBoldText(g, font, text, getX() + 21, getY() + 5, s, 0xFFFFFFFF);
            }
        };
        addRenderableWidget(widget);
    }

    private void configToggleButton(String key, int x, int y, int w, int h,
                                    BooleanSupplier selected, Runnable onClick) {
        Component label = tr(key);
        var widget = new Button(Button.builder(label, b -> onClick.run()).bounds(leftPos + x, topPos + y, w, h)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean sel = selected.getAsBoolean();
                boolean hov = isHoveredOrFocused();
                int border = sel ? 0xFF4CF4FF : hov ? 0xFF3989BD : 0xFF265C82;
                int top = sel ? 0xFF126580 : hov ? 0xFF163D64 : 0xFF0D2844;
                int bot = sel ? 0xFF0A4258 : hov ? 0xFF0E2C4C : 0xFF091D34;
                card(g, getX(), getY(), getWidth(), getHeight(), border, top, bot);
                String text = label.getString();
                float s = Math.min(0.72f, (getWidth() - 8f) / Math.max(1, font.width(text)));
                int tw = Math.round(font.width(text) * s);
                CodexTheme.drawScaledText(g, font, text, getX() + (getWidth() - tw) / 2, getY() + 4, s,
                        sel ? 0xFFFFFFFF : 0xFFC5DFEF);
            }
        };
        addRenderableWidget(widget);
    }

    private void configCycleButton(int x, int y, int side) {
        Component label = tr("change");
        var widget = new Button(Button.builder(label, b -> cycleFace(side)).bounds(leftPos + x, topPos + y, 19, 15)) {
            @Override protected void extractDefaultLabel(ActiveTextCollector collector) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                boolean hov = isHoveredOrFocused();
                card(g, getX(), getY(), getWidth(), getHeight(),
                        hov ? 0xFF4CF4FF : 0xFF2A6A96,
                        hov ? 0xFF17496E : 0xFF0F3150,
                        hov ? 0xFF0E3350 : 0xFF0A233C);
                g.text(font, "›", getX() + 7, getY() + 4, hov ? 0xFFFFFFFF : 0xFFD4EEFA, false);
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }

    private Direction[] orderedFaces() {
        var state = minecraft.level.getBlockState(menu.position);
        var facing = state.getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        return new Direction[] {
                facing, facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise(),
                Direction.UP, Direction.DOWN
        };
    }

    private void cycleFace(int side) {
        var machine = minecraft.level.getBlockEntity(menu.position);
        if (!(machine instanceof MachineFaces.Owner) || minecraft.gameMode == null) return;
        var face = orderedFaces()[side];
        var physical = MachineFaces.physical(machine, configMedium, face);
        var current = MachineFaces.effective(machine, configMedium, face);
        var next = physical == ConnectionMode.AUTO ? current.next()
                : current == ConnectionMode.NONE ? physical : ConnectionMode.NONE;
        if (physical != ConnectionMode.NONE) {
            minecraft.gameMode.handleInventoryButtonClick(
                    menu.containerId, MachineFaces.button(configMedium, face, next, configSync));
        }
    }

    // ---------- Main render entry ----------

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int cond = Math.clamp(menu.conditionCode(), 0, CONDITIONS.length - 1);
        boolean active = cond >= 2;
        boolean full = cond == 1;

        drawOuterShell(g, active, full);

        if (topTab == TopTab.CONFIG) {
            drawConfigPanel(g);
        } else {
            drawLeftSidebar(g, cond, active, full);
            switch (topTab) {
                case MONITORING -> {
                    switch (subView) {
                        case OVERVIEW -> drawOverviewPanel(g, mx, my, cond, active, full);
                        case GRAPHS -> drawDetailedGraphsPanel(g, mx, my);
                        case LOGS -> drawLogsPanel(g, cond, active, full);
                    }
                }
                case FUELS -> drawFuelsPanel(g);
                case UPGRADES -> drawUpgradesPanel(g, cond, active);
                case INFO -> drawInfoPanel(g);
                case CONFIG -> {}
            }
        }

        drawInventoryFooter(g, cond);
        finish(g, mx, my, pt);
    }

    // ---------- Outer Shell & Header ----------

    private void drawOuterShell(GuiGraphicsExtractor g, boolean active, boolean full) {
        // Chamfered Codex outer housing (416x282)
        panelAt(g, 0, 0, W, H);
        // Inner deep-navy canvas backing
        g.fillGradient(leftPos + 3, topPos + 3, leftPos + W - 3, topPos + H - 3, 0xFF071A30, 0xFF051324);

        // Top header bar (y = 2..22)
        g.fillGradient(leftPos + 4, topPos + 3, leftPos + W - 4, topPos + 22, 0xFF09213B, 0xFF06182C);
        g.fill(leftPos + 4, topPos + 22, leftPos + W - 4, topPos + 23, 0xFF194B6E);

        // Left: QI pixel emblem + QUANTUM INDUSTRIES
        g.fill(leftPos + 9, topPos + 10, leftPos + 13, topPos + 14, BAR_CYAN);
        g.fill(leftPos + 15, topPos + 6, leftPos + 19, topPos + 10, YELLOW);
        g.fill(leftPos + 15, topPos + 14, leftPos + 19, topPos + 18, BAR_CYAN);
        CodexTheme.drawScaledText(g, font, "QUANTUM INDUSTRIES", leftPos + 24, topPos + 9, 0.76f, 0xFFB8D6E8);

        // Center: beveled cyan-bordered title pill with machine icon
        int pillX = leftPos + 122, pillY = topPos + 3, pillW = 176, pillH = 18;
        g.fill(pillX - 1, pillY, pillX + pillW + 1, pillY + pillH, 0x3338ECFF);
        chamferCard(g, pillX, pillY, pillW, pillH, 0xFF39C8E8, 0xFF0D3354, 0xFF08223A);
        g.item(machineIcon, pillX + 8, pillY + 1);
        String titleStr = title.getString();
        float titleScale = Math.min(0.92f, 140f / Math.max(1, font.width(titleStr)));
        int titleW = Math.round(font.width(titleStr) * titleScale);
        CodexTheme.drawScaledText(g, font, titleStr,
                pillX + 28 + Math.max(0, (142 - titleW) / 2), pillY + 5, titleScale, 0xFFF4FBFF);

        // Right: status pill (green ▶ Operando / cyan Buffer cheio / amber Em espera)
        drawHeaderStatusPill(g, active, full);
    }

    private void drawHeaderStatusPill(GuiGraphicsExtractor g, boolean active, boolean full) {
        int x = leftPos + 305, y = topPos + 4, w = 105, h = 17;
        int border = active ? GREEN_BORDER : full ? 0xFF38E2FF : 0xFF9C7B32;
        int top = active ? 0xFF0A3A28 : full ? 0xFF0B354A : 0xFF23222A;
        int bot = active ? 0xFF06261A : full ? 0xFF072334 : 0xFF151822;
        int textColor = active ? GREEN : full ? BAR_CYAN : YELLOW;
        Component status = active ? tr("comb.status_operating")
                : full ? tr("comb.status_buffer_full") : tr("standby");

        if (active) {
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x3336F078);
        }
        chamferCard(g, x, y, w, h, border, top, bot);

        // Left symbol inside status pill
        int sx = x + 10, sy = y + 4;
        if (active) {
            // Crisp green play triangle ▶
            g.fill(sx, sy, sx + 1, sy + 9, GREEN);
            g.fill(sx + 1, sy + 1, sx + 2, sy + 8, GREEN);
            g.fill(sx + 2, sy + 2, sx + 3, sy + 7, GREEN);
            g.fill(sx + 3, sy + 3, sx + 4, sy + 6, GREEN);
            g.fill(sx + 4, sy + 4, sx + 5, sy + 5, GREEN);
        } else if (full) {
            // Crisp cyan pause bars
            g.fill(sx, sy + 1, sx + 2, sy + 8, BAR_CYAN);
            g.fill(sx + 4, sy + 1, sx + 6, sy + 8, BAR_CYAN);
        } else {
            // Muted amber square LED
            g.fill(sx, sy + 2, sx + 5, sy + 7, YELLOW);
        }

        String text = status.getString();
        float s = Math.min(0.88f, 78f / Math.max(1, font.width(text)));
        int tw = Math.round(font.width(text) * s);
        CodexTheme.drawScaledBoldText(g, font, text,
                x + 19 + Math.max(0, (80 - tw) / 2), y + 5, s, textColor);
    }

    // ---------- Left Sidebar (x = 5..95, y = 43..197) ----------

    private void drawLeftSidebar(GuiGraphicsExtractor g, int cond, boolean active, boolean full) {
        card(g, leftPos + 5, topPos + 43, 90, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);

        // SPECIFICATIONS section (y = 89..139)
        g.fill(leftPos + 9, topPos + 89, leftPos + 91, topPos + 90, DIVIDER);
        CodexTheme.drawScaledText(g, font, tr("comb.specs_header").getString(),
                leftPos + 10, topPos + 92, 0.62f, 0xFFAEE2F6);
        g.fill(leftPos + 9, topPos + 98, leftPos + 91, topPos + 99, DIVIDER);

        drawSpecRow(g, 102, 0, tr("thermo.category").getString(), tr("thermo.category_energy").getString(), 0xFFEAF8FF);
        drawSpecRow(g, 110, 1, tr("thermo.tier").getString(), tr("thermo.tier_value").getString(), 0xFFEAF8FF);
        drawFuelSpecRow(g, 118, tr("comb.fuel_short").getString(), tr("comb.fuels_short").getString());
        drawSpecRow(g, 131, 3, tr("thermo.dimensions").getString(), "1 × 1 × 1", 0xFFEAF8FF);

        // OVERALL STATUS section (y = 140..195)
        g.fill(leftPos + 9, topPos + 140, leftPos + 91, topPos + 141, DIVIDER);
        CodexTheme.drawScaledText(g, font, tr("thermo.status_header").getString(),
                leftPos + 10, topPos + 143, 0.62f, 0xFFAEE2F6);
        g.fill(leftPos + 9, topPos + 149, leftPos + 91, topPos + 150, DIVIDER);

        boolean hasFuel = menu.lavaMb() > 0 || menu.burnTicks() > 0 || !menu.solidFuelStack().isEmpty();
        int tempC = menu.temperatureC();
        boolean tempIdeal = tempC >= 550;
        boolean tempWarm = tempC >= 120;
        int bufPct = CombustionGeneratorBlockEntity.CAPACITY <= 0 ? 0
                : menu.energy() * 100 / CombustionGeneratorBlockEntity.CAPACITY;

        drawStatusRow(g, 152, active ? GREEN : 0xFF7B95A8,
                tr("thermo.machine").getString(),
                (active ? tr("comb.status_operating") : tr("thermo.stopped")).getString(),
                active ? GREEN : 0xFF9DB7C9);

        drawStatusRow(g, 161, active ? GREEN : full ? BAR_CYAN : 0xFF7B95A8,
                tr("generation").getString(),
                (active ? tr("thermo.stable") : full ? tr("thermo.full_short") : tr("thermo.stopped")).getString(),
                active ? GREEN : full ? BAR_CYAN : 0xFF9DB7C9);

        drawStatusRow(g, 170, hasFuel ? GREEN : DANGER,
                tr("comb.fuel_singular").getString(),
                (hasFuel ? tr("comb.sufficient") : tr("comb.status_empty")).getString(),
                hasFuel ? GREEN : HOT);

        drawStatusRow(g, 179, tempIdeal ? GREEN : tempWarm ? YELLOW : 0xFF7B95A8,
                tr("temperature").getString(),
                (tempIdeal ? tr("comb.status_ideal")
                        : tempWarm ? tr("comb.status_warming") : tr("comb.status_cold")).getString(),
                tempIdeal ? GREEN : tempWarm ? YELLOW : 0xFF9DB7C9);

        drawStatusRow(g, 188, full ? BAR_CYAN : active ? GREEN : bufPct > 0 ? GREEN : 0xFF7B95A8,
                tr("comb.buffer_short").getString(),
                full ? tr("thermo.full_short").getString()
                        : active ? (bufPct > 0 ? tr("comb.charging").getString() : tr("comb.exporting").getString())
                        : bufPct + "%",
                full ? BAR_CYAN : active ? GREEN : 0xFF9DB7C9);
    }

    private void drawSpecRow(GuiGraphicsExtractor g, int y, int miniIcon, String label, String val, int valColor) {
        drawSpecMiniIcon(g, leftPos + 9, topPos + y, miniIcon);
        float s = 0.56f;
        int avail = 75;
        int lw = Math.round(font.width(label) * s);
        int vw = Math.round(font.width(val) * s);
        if (lw + vw + 4 > avail) {
            s = Math.max(0.46f, (avail - 4f) / Math.max(1, font.width(label) + font.width(val)));
            vw = Math.round(font.width(val) * s);
        }
        CodexTheme.drawScaledText(g, font, label, leftPos + 17, topPos + y, s, 0xFFA8CCE0);
        CodexTheme.drawScaledText(g, font, val, leftPos + 92 - vw, topPos + y, s, valColor);
    }

    private void drawFuelSpecRow(GuiGraphicsExtractor g, int y, String label, String val) {
        drawSpecMiniIcon(g, leftPos + 9, topPos + y, 2);
        float s = 0.54f;
        CodexTheme.drawScaledText(g, font, label, leftPos + 17, topPos + y, s, 0xFFA8CCE0);

        // Two-line right-aligned value matching the preview ("Lava e" / "Carvão" or "Lava &" / "Coal")
        int split = val.lastIndexOf(' ');
        if (split > 0 && Math.round((font.width(label) + font.width(val)) * s) > 71) {
            String line1 = val.substring(0, split);
            String line2 = val.substring(split + 1);
            int w1 = Math.round(font.width(line1) * s);
            int w2 = Math.round(font.width(line2) * s);
            CodexTheme.drawScaledText(g, font, line1, leftPos + 92 - w1, topPos + y, s, 0xFFEAF8FF);
            CodexTheme.drawScaledText(g, font, line2, leftPos + 92 - w2, topPos + y + 6, s, 0xFFEAF8FF);
        } else {
            int vw = Math.round(font.width(val) * s);
            CodexTheme.drawScaledText(g, font, val, leftPos + 92 - vw, topPos + y, s, 0xFFEAF8FF);
        }
    }

    private void drawStatusRow(GuiGraphicsExtractor g, int y, int sqColor, String label, String val, int valColor) {
        g.fill(leftPos + 9, topPos + y + 1, leftPos + 13, topPos + y + 5, sqColor);
        g.fill(leftPos + 10, topPos + y + 2, leftPos + 11, topPos + y + 3, 0x66FFFFFF);
        float s = 0.55f;
        int avail = 76;
        int rawTotal = font.width(label) + font.width(val);
        if (Math.round(rawTotal * s) + 3 > avail) {
            s = Math.max(0.45f, (avail - 3f) / Math.max(1, rawTotal));
        }
        int vw = Math.round(font.width(val) * s);
        CodexTheme.drawScaledText(g, font, label, leftPos + 16, topPos + y + 1, s, 0xFFB8D4E6);
        CodexTheme.drawScaledText(g, font, val, leftPos + 92 - vw, topPos + y + 1, s, valColor);
    }

    // ---------- Main Overview Panel (x = 98..389, y = 43..197) ----------

    private void drawOverviewPanel(GuiGraphicsExtractor g, int mx, int my, int cond, boolean active, boolean full) {
        card(g, leftPos + 98, topPos + 43, 291, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);

        // 1) Top-left clean dark-navy 3D isometric stage (NO noisy grid lines)
        drawCleanModelStage(g, leftPos + 102, topPos + 46, 96, 58);
        float yaw = -36f + (float) Math.sin(System.currentTimeMillis() * 0.00045) * 10f;
        drawLargeModel(g, machineIcon, leftPos + 102, topPos + 46, 96, 58, yaw, 23f, 0.86f);

        // 2) Top-right Stacked Fuel Cards (x = 202..374)
        // 2a) Lava Card (warm red-orange border, dark crimson-brown gradient)
        int lavaMb = menu.lavaMb();
        chamferCard(g, leftPos + 202, topPos + 46, 172, 28, LAVA_BORDER, 0xFF43171F, 0xFF2A0D13);
        g.item(lavaIcon, leftPos + 206, topPos + 52);
        CodexTheme.drawScaledText(g, font, tr("comb.lava_card").getString(),
                leftPos + 226, topPos + 48, 0.54f, 0xFFDEA89C);
        CodexTheme.drawScaledBoldText(g, font, tr("comb.lava_name").getString(),
                leftPos + 226, topPos + 53, 0.70f, 0xFFFFFFFF);
        segmentedBar(g, leftPos + 226, topPos + 61, 142, 6, lavaMb, CombustionGeneratorBlockEntity.LAVA_CAPACITY,
                0xFFD47B5B, 0xFF1F0B0E, 0xFF3E191E, LAVA_ORANGE);
        String lavaVal = formatInt(lavaMb) + " / " + formatInt(CombustionGeneratorBlockEntity.LAVA_CAPACITY) + " mB";
        drawCenteredScaled(g, lavaVal, 226, 142, 68, 0.50f, 0xFFFFD8C0);

        // 2b) Solid Fuel Card (bright cyan-blue border, dark navy gradient)
        ItemStack solid = menu.solidFuelStack();
        int solidCount = solid.getCount();
        chamferCard(g, leftPos + 202, topPos + 76, 172, 28, SOLID_BORDER, 0xFF0E3256, 0xFF08203A);
        g.item(solid.isEmpty() ? defaultCoalIcon : solid, leftPos + 206, topPos + 82);
        CodexTheme.drawScaledText(g, font, tr("comb.solid_card").getString(),
                leftPos + 226, topPos + 78, 0.54f, 0xFF8EC8E2);
        String solidName = solid.isEmpty()
                ? tr("comb.solid_default").getString()
                : clipScaled(solid.getHoverName().getString(), 0.70f, 138);
        CodexTheme.drawScaledBoldText(g, font, solidName,
                leftPos + 226, topPos + 83, 0.70f, 0xFFFFFFFF);
        int solidFill = solidCount > 0 ? solidCount : (menu.burnTicks() > 0 ? 1 : 0);
        segmentedBar(g, leftPos + 226, topPos + 91, 142, 6, solidFill, 64,
                0xFF6BBCD8, 0xFF07182B, 0xFF132E45, BAR_CYAN);
        String solidVal = tr("comb.solid_items_fmt", solidCount).getString();
        drawCenteredScaled(g, solidVal, 226, 142, 98, 0.50f, 0xFFC5EBFA);

        // 2c) Glowing Cyan Schematic Pipe from both cards into Generation Banner
        int pipeGlow = active ? 0x442EF2FF : 0x221B6A86;
        int pipeColor = active ? WIRE_CYAN : 0xFF246A8A;
        int lavaPipe = (lavaMb > 0 && active) ? WIRE_CYAN : pipeColor;
        int solidPipe = ((menu.burnTicks() > 0 || solidCount > 0) && active) ? WIRE_CYAN : pipeColor;
        // Subtle glow halo
        g.fill(leftPos + 374, topPos + 58, leftPos + 384, topPos + 62, pipeGlow);
        g.fill(leftPos + 374, topPos + 88, leftPos + 384, topPos + 92, pipeGlow);
        g.fill(leftPos + 380, topPos + 58, leftPos + 384, topPos + 107, pipeGlow);
        // Crisp 2px cyan schematic line
        g.fill(leftPos + 374, topPos + 59, leftPos + 383, topPos + 61, lavaPipe);
        g.fill(leftPos + 374, topPos + 89, leftPos + 383, topPos + 91, solidPipe);
        g.fill(leftPos + 381, topPos + 59, leftPos + 383, topPos + 107, pipeColor);

        // 3) Generation Banner (x = 102, y = 106, w = 283, h = 17)
        g.fill(leftPos + 101, topPos + 105, leftPos + 386, topPos + 124, active ? 0x3334ECFF : 0x1A247090);
        chamferCard(g, leftPos + 102, topPos + 106, 283, 17,
                active ? 0xFF4CF4FF : 0xFF287DA8, 0xFF0E4568, 0xFF09314D);
        String genLabel = tr("thermo.generation_label").getString();
        String genVal = decimal(menu.generation()) + " FE/t";
        float glScale = 0.90f;
        float gvScale = 0.96f;
        int glW = Math.round(font.width(genLabel) * glScale);
        int gvW = Math.round(font.width(genVal) * gvScale);
        int totalGenW = 10 + 5 + glW + 4 + gvW;
        int genStartX = leftPos + 102 + (283 - totalGenW) / 2;
        drawBoltIcon(g, genStartX, topPos + 109, YELLOW);
        CodexTheme.drawScaledBoldText(g, font, genLabel, genStartX + 14, topPos + 111, glScale, 0xFFFFFFFF);
        CodexTheme.drawScaledBoldText(g, font, genVal, genStartX + 14 + glW + 4, topPos + 111, gvScale, YELLOW);

        // 4) 4 Telemetry Cards Row (y = 125..148, height 23px)
        // 4.1) Temperature (x = 102, w = 63)
        int tempC = menu.temperatureC();
        chamferCard(g, leftPos + 102, topPos + 125, 63, 23, CARD_BORDER, 0xFF0C2A4A, CARD_BOTTOM);
        drawThermometer(g, leftPos + 105, topPos + 129, tempC >= 200);
        String tempLbl = tr("comb.temp_short").getString();
        float tlScale = Math.min(0.54f, 47f / Math.max(1, font.width(tempLbl)));
        CodexTheme.drawScaledText(g, font, tempLbl, leftPos + 115, topPos + 128, tlScale, 0xFFC5E2F2);
        CodexTheme.drawScaledBoldText(g, font, tempC + " °C", leftPos + 115, topPos + 137, 0.84f,
                tempC >= 200 ? 0xFFF4FBFF : 0xFF9DB7C9);

        // 4.2) Efficiency (x = 168, w = 56)
        chamferCard(g, leftPos + 168, topPos + 125, 56, 23, CARD_BORDER, 0xFF0C2A4A, CARD_BOTTOM);
        drawGaugeIcon(g, leftPos + 171, topPos + 131, 0xFFC5E2F2);
        String effLbl = tr("efficiency").getString();
        float elScale = Math.min(0.54f, 38f / Math.max(1, font.width(effLbl)));
        CodexTheme.drawScaledText(g, font, effLbl, leftPos + 184, topPos + 128, elScale, 0xFFC5E2F2);
        int effBp = menu.efficiencyBp();
        String effStr = effBp <= 0 ? "—" : decimal(effBp / 100.0) + " %";
        float evScale = Math.min(0.80f, 38f / Math.max(1, font.width(effStr)));
        CodexTheme.drawScaledBoldText(g, font, effStr, leftPos + 184, topPos + 137, evScale,
                effBp > 0 ? GREEN : 0xFF9DB7C9);

        // 4.3) Remaining burn time (x = 227, w = 64)
        chamferCard(g, leftPos + 227, topPos + 125, 64, 23, CARD_BORDER, 0xFF0C2A4A, CARD_BOTTOM);
        drawHourglassIcon(g, leftPos + 230, topPos + 131, 0xFFC5E2F2);
        String remLbl = tr("comb.remaining_short").getString();
        float rlScale = Math.min(0.54f, 48f / Math.max(1, font.width(remLbl)));
        CodexTheme.drawScaledText(g, font, remLbl, leftPos + 240, topPos + 128, rlScale, 0xFFC5E2F2);
        int remSec = Math.max(menu.solidRemainingSeconds(), menu.lavaRemainingSeconds());
        String remStr = remSec <= 0 ? "—" : formatDuration(remSec);
        float rvScale = Math.min(0.76f, 49f / Math.max(1, font.width(remStr)));
        CodexTheme.drawScaledBoldText(g, font, remStr, leftPos + 240, topPos + 137, rvScale,
                remSec > 0 ? YELLOW : 0xFF9DB7C9);
        if (hovered(mx, my, 227, 125, 64, 23)) {
            g.setTooltipForNextFrame(Component.literal(
                    tr("comb.solid_card").getString() + ": " + formatDuration(menu.solidRemainingSeconds())
                            + " · Lava: " + formatDuration(menu.lavaRemainingSeconds())), mx, my);
        }

        // 4.4) Energy Buffer (wider card on right: x = 294, w = 91)
        int energy = menu.energy();
        int pct = CombustionGeneratorBlockEntity.CAPACITY <= 0 ? 0
                : Math.clamp((int) Math.round(energy * 100.0 / CombustionGeneratorBlockEntity.CAPACITY), 0, 100);
        chamferCard(g, leftPos + 294, topPos + 125, 91, 23, CARD_BORDER, 0xFF0C2A4A, CARD_BOTTOM);
        drawBatteryIcon(g, leftPos + 298, topPos + 127, 0xFFBFE9F5);
        CodexTheme.drawScaledText(g, font, tr("comb.buffer_card").getString(),
                leftPos + 310, topPos + 127, 0.54f, 0xFFDFF3FB);
        segmentedBar(g, leftPos + 298, topPos + 134, 83, 6, energy, CombustionGeneratorBlockEntity.CAPACITY,
                0xFF94C8DE, 0xFF07182B, 0xFF132D44, BAR_CYAN);
        String bufLine = formatInt(energy) + " / " + formatInt(CombustionGeneratorBlockEntity.CAPACITY)
                + " FE (" + pct + " %)";
        float bfScale = Math.min(0.48f, 85f / Math.max(1, font.width(bufLine)));
        drawCenteredScaled(g, bufLine, 297, 85, 142, bfScale, 0xFFCDEBF7);
        if (hovered(mx, my, 294, 125, 91, 23)) {
            g.setTooltipForNextFrame(Component.literal(bufLine), mx, my);
        }

        // 5) Bottom Row (y = 150..195)
        drawHistoryCard(g, mx, my);
        drawDiagnosticsCard(g, mx, my, cond, active, full);
    }

    private void drawHistoryCard(GuiGraphicsExtractor g, int mx, int my) {
        card(g, leftPos + 102, topPos + 150, 186, 45, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        drawIcon(g, IconKind.BARS, leftPos + 106, topPos + 152, 0xFFBFE9F5);

        String titleKey = switch (channel) {
            case 0 -> "comb.history_temp";
            case 2 -> "comb.history_eff";
            default -> "comb.history_gen";
        };
        String unit = channel == 3 ? "FE/t" : channel == 2 ? "%" : "°C";
        String histTitle = tr(titleKey, window + "s").getString();
        float htScale = Math.min(0.60f, 168f / Math.max(1, font.width(histTitle)));
        CodexTheme.drawScaledText(g, font, histTitle, leftPos + 117, topPos + 153, htScale, 0xFFDFF3FB);
        g.fill(leftPos + 105, topPos + 160, leftPos + 285, topPos + 161, DIVIDER);

        int count = menu.count();
        int n = Math.min(count, window);
        int lo = 0;
        int hi = channel == 3 ? 1200 : channel == 2 ? 10000 : 1000;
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

        // 4 Y-axis ticks (12, 8, 4, 0 for Generation)
        double span = (hi - lo) / scale;
        double base = lo / scale;
        drawRightScaled(g, formatShort(base + span), 119, 162, 0.48f, 0xFFBFE2F2);
        drawRightScaled(g, formatShort(base + span * 2.0 / 3.0), 119, 169, 0.48f, 0xFF9AC2D8);
        drawRightScaled(g, formatShort(base + span / 3.0), 119, 176, 0.48f, 0xFF9AC2D8);
        drawRightScaled(g, formatShort(base), 119, 183, 0.48f, 0xFFBFE2F2);

        int graphColor = channel == 3 ? GREEN : channel == 0 ? LAVA_ORANGE : YELLOW;
        QuiGraph.draw(g, leftPos + 121, topPos + 162, 102, 25, count, window,
                i -> menu.sample(channel, i), lo, hi, graphColor);

        // X-axis labels (-60s / -30s / Agora)
        String leftAxis = "-" + window + "s";
        String midAxis = "-" + (window / 2) + "s";
        String rightAxis = tr("comb.now_axis").getString();
        CodexTheme.drawScaledText(g, font, leftAxis, leftPos + 121, topPos + 189, 0.48f, 0xFF9AC2D8);
        int midW = Math.round(font.width(midAxis) * 0.48f);
        CodexTheme.drawScaledText(g, font, midAxis, leftPos + 172 - midW / 2, topPos + 189, 0.48f, 0xFF9AC2D8);
        drawRightScaled(g, rightAxis, 223, 189, 0.48f, 0xFFBCE2F4);

        if (hovered(mx, my, 121, 162, 102, 25)) {
            int idx = count - window + Math.round((mx - leftPos - 121) * (window - 1) / 101f);
            g.setTooltipForNextFrame(idx >= 0 && idx < count
                    ? Component.literal(decimal(menu.sample(channel, idx) / scale) + " " + unit)
                    : tr("no_sample"), mx, my);
        }

        // Right legend box (Current / Mean / Peak)
        card(g, leftPos + 226, topPos + 162, 59, 30, CARD_BORDER, 0xFF0A2340, 0xFF06182C);
        String curVal = n == 0 ? "—" : decimal(latest / scale) + " " + unit;
        String meanVal = n == 0 ? "—" : decimal(sum / (scale * n)) + " " + unit;
        String peakVal = n == 0 ? "—" : decimal(peak / scale) + " " + unit;
        drawLegendRow(g, 165, GREEN, tr("thermo.current_short").getString() + ":", curVal);
        drawLegendRow(g, 174, YELLOW, tr("thermo.mean_short").getString() + ":", meanVal);
        drawLegendRow(g, 183, BAR_CYAN, tr("thermo.peak_short").getString() + ":", peakVal);
    }

    private void drawLegendRow(GuiGraphicsExtractor g, int y, int color, String label, String val) {
        g.fill(leftPos + 229, topPos + y + 1, leftPos + 232, topPos + y + 4, color);
        String combined = label + " " + val;
        float s = Math.min(0.48f, 49f / Math.max(1, font.width(combined)));
        int lw = Math.round(font.width(label) * s);
        CodexTheme.drawScaledText(g, font, label, leftPos + 234, topPos + y, s, 0xFFAECFE2);
        CodexTheme.drawScaledText(g, font, val, leftPos + 235 + lw, topPos + y, s, 0xFFEAF8FF);
    }

    private void drawDiagnosticsCard(GuiGraphicsExtractor g, int mx, int my, int cond, boolean active, boolean full) {
        card(g, leftPos + 291, topPos + 150, 94, 45, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        drawClipboardIcon(g, leftPos + 294, topPos + 152, 0xFFBFE9F5);
        String header = tr("comb.diag_header").getString();
        float hs = Math.min(0.54f, 79f / Math.max(1, font.width(header)));
        CodexTheme.drawScaledText(g, font, header, leftPos + 304, topPos + 153, hs, 0xFFE2F5FC);
        g.fill(leftPos + 294, topPos + 160, leftPos + 382, topPos + 161, DIVIDER);

        boolean hasLava = menu.lavaMb() > 0;
        boolean burningSolid = menu.burnTicks() > 0;
        boolean hasSolidStack = !menu.solidFuelStack().isEmpty();
        int tempC = menu.temperatureC();
        boolean tempIdeal = tempC >= 550;
        boolean tempWarm = tempC >= 120;
        boolean dual = cond == 4;

        drawDiagItem(g, mx, my, 163,
                hasLava ? 0 : 1,
                hasLava ? tr("comb.diag_lava_ok") : tr("comb.diag_lava_none"));
        drawDiagItem(g, mx, my, 169,
                burningSolid ? 0 : hasSolidStack ? 0 : (hasLava ? 1 : 2),
                burningSolid ? tr("comb.diag_solid_ok")
                        : hasSolidStack ? tr("comb.diag_solid_ready") : tr("comb.diag_solid_none"));
        drawDiagItem(g, mx, my, 175,
                tempIdeal ? 0 : tempWarm ? 1 : 2,
                tempIdeal ? tr("comb.diag_temp_ok")
                        : tempWarm ? tr("comb.diag_temp_warm") : tr("comb.diag_temp_cold"));
        drawDiagItem(g, mx, my, 181,
                dual ? 0 : active ? 0 : full ? 1 : 2,
                dual ? tr("comb.diag_gen_ok")
                        : active ? tr("comb.diag_gen_solo")
                        : full ? tr("thermo.diag_gen_full") : tr("comb.diag_idle"));
        drawDiagItem(g, mx, my, 187,
                active ? 0 : full ? 1 : 2,
                active ? tr("comb.diag_all_ok")
                        : full ? tr("thermo.diag_gen_full") : tr("comb.diag_idle"));
    }

    private void drawDiagItem(GuiGraphicsExtractor g, int mx, int my, int y, int status, Component text) {
        int bx = leftPos + 294, by = topPos + y;
        int bg = status == 0 ? 0xFF28CC5C : status == 1 ? 0xFFD99A26 : DANGER;
        g.fill(bx, by, bx + 5, by + 5, bg);
        if (status == 0) {
            g.fill(bx + 1, by + 2, bx + 2, by + 4, 0xFFFFFFFF);
            g.fill(bx + 2, by + 3, bx + 3, by + 4, 0xFFFFFFFF);
            g.fill(bx + 3, by + 1, bx + 4, by + 3, 0xFFFFFFFF);
        } else if (status == 1) {
            g.fill(bx + 2, by + 1, bx + 3, by + 3, 0xFF0A1424);
            g.fill(bx + 2, by + 4, bx + 3, by + 5, 0xFF0A1424);
        } else {
            g.fill(bx + 1, by + 1, bx + 2, by + 2, 0xFFFFFFFF);
            g.fill(bx + 3, by + 1, bx + 4, by + 2, 0xFFFFFFFF);
            g.fill(bx + 2, by + 2, bx + 3, by + 3, 0xFFFFFFFF);
            g.fill(bx + 1, by + 3, bx + 2, by + 4, 0xFFFFFFFF);
            g.fill(bx + 3, by + 3, bx + 4, by + 4, 0xFFFFFFFF);
        }

        String full = text.getString();
        float s = Math.min(0.52f, 81f / Math.max(1, font.width(full)));
        String shown = s < 0.44f ? clipScaled(full, 0.48f, 81) : full;
        float drawS = s < 0.44f ? 0.48f : s;
        int textColor = status == 0 ? 0xFFE2F5FC : status == 1 ? YELLOW : 0xFFFFB2A8;
        CodexTheme.drawScaledText(g, font, shown, leftPos + 301, topPos + y + 1, drawS, textColor);
        if (!shown.equals(full) && hovered(mx, my, 293, y, 90, 6)) {
            g.setTooltipForNextFrame(text, mx, my);
        }
    }

    // ---------- Monitoring Sub-view: Detailed Graphs ----------

    private void drawDetailedGraphsPanel(GuiGraphicsExtractor g, int mx, int my) {
        card(g, leftPos + 98, topPos + 43, 291, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);
        CodexTheme.drawScaledBoldText(g, font, tr("comb.graphs_title").getString(),
                leftPos + 106, topPos + 48, 0.84f, 0xFFE8F8FF);
        String sub = tr("comb.graphs_sub").getString();
        float ss = Math.min(0.58f, 274f / Math.max(1, font.width(sub)));
        CodexTheme.drawScaledText(g, font, sub, leftPos + 106, topPos + 57, ss, 0xFF9AC2DC);
        g.fill(leftPos + 104, topPos + 64, leftPos + 383, topPos + 65, DIVIDER);

        drawExpandedGraphBand(g, mx, my, 68, 3, tr("generation").getString(), "FE/t", 1200, 100.0, GREEN);
        drawExpandedGraphBand(g, mx, my, 111, 0, tr("temperature").getString(), "°C", 1000, 1.0, LAVA_ORANGE);
        drawExpandedGraphBand(g, mx, my, 154, 2, tr("efficiency").getString(), "%", 10000, 100.0, YELLOW);
    }

    private void drawExpandedGraphBand(GuiGraphicsExtractor g, int mx, int my, int y,
                                       int ch, String title, String unit, int defaultHi, double scale, int color) {
        card(g, leftPos + 104, topPos + y, 279, 39, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        CodexTheme.drawScaledBoldText(g, font, title + " (" + window + "s)", leftPos + 109, topPos + y + 3, 0.62f, color);

        int count = menu.count();
        int n = Math.min(count, window);
        int lo = 0, hi = defaultHi;
        int sum = 0, peak = Integer.MIN_VALUE, latest = 0;
        for (int i = count - n; i < count; i++) {
            int sample = menu.sample(ch, i);
            lo = Math.min(lo, sample);
            hi = Math.max(hi, sample);
            sum += sample;
            peak = Math.max(peak, sample);
            latest = sample;
        }

        drawRightScaled(g, formatShort(hi / scale), 124, y + 12, 0.48f, 0xFFBFE2F2);
        drawRightScaled(g, formatShort(lo / scale), 124, y + 30, 0.48f, 0xFFBFE2F2);

        QuiGraph.draw(g, leftPos + 126, topPos + y + 12, 178, 23, count, window,
                i -> menu.sample(ch, i), lo, hi, color);

        if (hovered(mx, my, 126, y + 12, 178, 23)) {
            int idx = count - window + Math.round((mx - leftPos - 126) * (window - 1) / 177f);
            g.setTooltipForNextFrame(idx >= 0 && idx < count
                    ? Component.literal(title + ": " + decimal(menu.sample(ch, idx) / scale) + " " + unit)
                    : tr("no_sample"), mx, my);
        }

        String cur = n == 0 ? "—" : decimal(latest / scale) + " " + unit;
        String avg = n == 0 ? "—" : decimal(sum / (scale * n)) + " " + unit;
        String pk = n == 0 ? "—" : decimal(peak / scale) + " " + unit;
        drawBandStat(g, y + 12, tr("thermo.current_short").getString(), cur, color);
        drawBandStat(g, y + 20, tr("thermo.mean_short").getString(), avg, 0xFFEAF8FF);
        drawBandStat(g, y + 28, tr("thermo.peak_short").getString(), pk, BAR_CYAN);
    }

    private void drawBandStat(GuiGraphicsExtractor g, int y, String label, String val, int valColor) {
        CodexTheme.drawScaledText(g, font, label + ":", leftPos + 308, topPos + y, 0.52f, 0xFF9AC2DC);
        drawRightScaled(g, val, 379, y, 0.52f, valColor);
    }

    // ---------- Monitoring Sub-view: Operational Logs ----------

    private void drawLogsPanel(GuiGraphicsExtractor g, int cond, boolean active, boolean full) {
        card(g, leftPos + 98, topPos + 43, 291, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);
        CodexTheme.drawScaledBoldText(g, font, tr("comb.logs_title").getString(),
                leftPos + 106, topPos + 48, 0.84f, 0xFFE8F8FF);
        String sub = tr("comb.logs_sub").getString();
        float ss = Math.min(0.58f, 274f / Math.max(1, font.width(sub)));
        CodexTheme.drawScaledText(g, font, sub, leftPos + 106, topPos + 57, ss, 0xFF9AC2DC);
        g.fill(leftPos + 104, topPos + 64, leftPos + 383, topPos + 65, DIVIDER);

        String modeStr = Component.translatable("message.quantumindustries.combustion_generator." + CONDITIONS[cond]).getString();
        String effStr = decimal(menu.efficiencyBp() / 100.0);
        int burnPct = menu.burnTotal() <= 0 ? 0 : Math.clamp(menu.burnTicks() * 100 / menu.burnTotal(), 0, 100);
        ItemStack solid = menu.solidFuelStack();
        String solidDesc = solid.isEmpty()
                ? tr("comb.status_empty").getString()
                : solid.getHoverName().getString() + " x" + solid.getCount();
        int bufPct = CombustionGeneratorBlockEntity.CAPACITY <= 0 ? 0
                : Math.clamp(menu.energy() * 100 / CombustionGeneratorBlockEntity.CAPACITY, 0, 100);

        String[] lines = {
                tr("comb.log_mode", modeStr, decimal(menu.generation())).getString(),
                tr("comb.log_chamber", menu.temperatureC(), menu.ambientC(), effStr).getString(),
                tr("comb.log_lava", formatInt(menu.lavaMb()), formatInt(CombustionGeneratorBlockEntity.LAVA_CAPACITY),
                        menu.lavaMb() > 0 ? formatDuration(menu.lavaRemainingSeconds()) : tr("comb.status_empty").getString()).getString(),
                tr("comb.log_solid", solidDesc, burnPct,
                        menu.solidRemainingSeconds() > 0 ? formatDuration(menu.solidRemainingSeconds()) : "0 s").getString(),
                tr("comb.log_buffer", formatInt(menu.energy()), formatInt(CombustionGeneratorBlockEntity.CAPACITY),
                        bufPct, CombustionGeneratorBlockEntity.TRANSFER).getString(),
                tr("comb.log_auto").getString()
        };
        int[] colors = {
                active ? GREEN : full ? BAR_CYAN : YELLOW,
                menu.temperatureC() >= 550 ? LAVA_ORANGE : 0xFFEAF8FF,
                menu.lavaMb() > 0 ? LAVA_ORANGE : 0xFF9DB7C9,
                (!solid.isEmpty() || menu.burnTicks() > 0) ? BAR_CYAN : 0xFF9DB7C9,
                full ? BAR_CYAN : GREEN,
                0xFFA8DCF0
        };

        int y = 70;
        for (int i = 0; i < lines.length; i++) {
            card(g, leftPos + 104, topPos + y, 279, 18, 0xFF194B6E, 0xFF071C33, 0xFF051526);
            g.fill(leftPos + 107, topPos + y + 5, leftPos + 110, topPos + y + 13, colors[i]);
            float ls = Math.min(0.62f, 264f / Math.max(1, font.width(lines[i])));
            CodexTheme.drawScaledText(g, font, lines[i], leftPos + 114, topPos + y + 6, ls, 0xFFE2F5FC);
            y += 20;
        }
    }

    // ---------- Top Tab: Configuration (Face Ports) ----------

    private void drawConfigPanel(GuiGraphicsExtractor g) {
        card(g, leftPos + 5, topPos + 43, 384, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);
        var machine = minecraft.level.getBlockEntity(menu.position);
        if (!(machine instanceof MachineFaces.Owner)) return;

        var sides = orderedFaces();
        String[] relative = { "front", "back", "left", "right", "top", "bottom" };

        g.fill(leftPos + 10, topPos + 67, leftPos + 383, topPos + 68, DIVIDER);
        CodexTheme.drawScaledText(g, font, tr("face").getString(), leftPos + 14, topPos + 70, 0.64f, 0xFF9AC2DC);
        CodexTheme.drawScaledText(g, font, tr("port").getString(), leftPos + 140, topPos + 70, 0.64f, 0xFF9AC2DC);
        CodexTheme.drawScaledText(g, font, tr("adjacent").getString(), leftPos + 252, topPos + 70, 0.64f, 0xFF9AC2DC);

        for (int i = 0; i < sides.length; i++) {
            var face = sides[i];
            var neighbor = minecraft.level.getBlockEntity(menu.position.relative(face));
            var fixed = MachineFaces.physical(machine, configMedium, face);
            var current = MachineFaces.effective(machine, configMedium, face);
            int rowY = 77 + i * 19;

            card(g, leftPos + 11, topPos + rowY, 347, 15, 0xFF174566, 0xFF0A2440, 0xFF071B32);
            var label = tr(relative[i]).copy();
            if (face.getAxis().isHorizontal()) {
                label.append(" · ").append(Component.translatable("gui.quantumindustries.connection.face." + face.getName()));
            }
            CodexTheme.drawScaledText(g, font, label.getString(), leftPos + 16, topPos + rowY + 4, 0.72f, 0xFFEAF8FF);

            Component portLabel = fixed == ConnectionMode.NONE ? tr("fixed") : switch (current) {
                case PULL -> tr("input");
                case PUSH -> tr("output");
                default -> current.label();
            };
            CodexTheme.drawScaledBoldText(g, font, portLabel.getString(), leftPos + 140, topPos + rowY + 4, 0.72f,
                    fixed == ConnectionMode.NONE ? IDLE : BAR_CYAN);

            if (MachineFaces.compatible(neighbor, configMedium)) {
                var conduit = (ConfigurableConduit) neighbor;
                CodexTheme.drawScaledText(g, font, conduit.connectionMode(face.getOpposite()).label().getString(),
                        leftPos + 252, topPos + rowY + 4, 0.70f, GREEN);
            } else {
                CodexTheme.drawScaledText(g, font, "—", leftPos + 252, topPos + rowY + 4, 0.70f, IDLE);
            }
        }
    }

    // ---------- Top Tab: Fuels ----------

    private void drawFuelsPanel(GuiGraphicsExtractor g) {
        card(g, leftPos + 98, topPos + 43, 291, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);
        CodexTheme.drawScaledBoldText(g, font, tr("comb.fuels_title").getString(),
                leftPos + 106, topPos + 48, 0.84f, 0xFFE6F7FF);
        String hint = tr("comb.fuels_hint").getString();
        float hintScale = Math.min(0.60f, 274f / Math.max(1, font.width(hint)));
        CodexTheme.drawScaledText(g, font, hint, leftPos + 106, topPos + 58, hintScale, 0xFF9FC7DE);
        g.fill(leftPos + 104, topPos + 66, leftPos + 383, topPos + 67, DIVIDER);

        int y = 71;
        for (FuelEntry entry : FUEL_ENTRIES) {
            card(g, leftPos + 104, topPos + y, 279, 18, CARD_BORDER, 0xFF0C2A4A, CARD_BOTTOM);
            g.item(new ItemStack(entry.icon()), leftPos + 107, topPos + y + 1);
            String name = clipScaled(tr(entry.nameKey()).getString(), 0.68f, 88);
            CodexTheme.drawScaledText(g, font, name, leftPos + 127, topPos + y + 6, 0.68f, 0xFFEAF8FF);
            CodexTheme.drawScaledBoldText(g, font, entry.rateText(), leftPos + 218, topPos + y + 6, 0.70f, YELLOW);
            String dur = entry.durationText().startsWith("comb.") ? tr(entry.durationText()).getString() : entry.durationText();
            CodexTheme.drawScaledText(g, font, clipScaled(dur, 0.60f, 70), leftPos + 260, topPos + y + 6, 0.60f, 0xFFBFE2F2);
            drawRightScaled(g, entry.totalText(), 379, y + 6, 0.66f, GREEN);
            y += 20;
        }
    }

    // ---------- Top Tab: Upgrades / Thermal Synergy ----------

    private void drawUpgradesPanel(GuiGraphicsExtractor g, int cond, boolean active) {
        card(g, leftPos + 98, topPos + 43, 291, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);
        CodexTheme.drawScaledBoldText(g, font, tr("comb.upgrades_title").getString(),
                leftPos + 106, topPos + 48, 0.82f, 0xFFE6F7FF);
        String sub = tr("comb.upgrades_sub").getString();
        float ss = Math.min(0.58f, 274f / Math.max(1, font.width(sub)));
        CodexTheme.drawScaledText(g, font, sub, leftPos + 106, topPos + 58, ss, 0xFF9FC7DE);
        g.fill(leftPos + 104, topPos + 66, leftPos + 383, topPos + 67, DIVIDER);

        drawUpgradeCard(g, 71, Items.MAGMA_BLOCK,
                tr("comb.upg_dual_title").getString(),
                tr("comb.upg_dual_desc").getString(),
                cond == 4 ? GREEN : LAVA_ORANGE, cond == 4);

        drawUpgradeCard(g, 112, Items.LAVA_BUCKET,
                tr("comb.upg_pipe_title").getString(),
                tr("comb.upg_pipe_desc").getString(),
                BAR_CYAN, menu.lavaMb() > 0 && !menu.solidFuelStack().isEmpty());

        drawUpgradeCard(g, 153, Items.REDSTONE,
                tr("comb.upg_throttle_title").getString(),
                tr("comb.upg_throttle_desc").getString(),
                YELLOW, cond == 1);
    }

    private void drawUpgradeCard(GuiGraphicsExtractor g, int y, Item icon, String heading, String body,
                                 int accent, boolean badgeActive) {
        int border = badgeActive ? GREEN_BORDER : CARD_BORDER;
        card(g, leftPos + 104, topPos + y, 279, 37, border, 0xFF0C2A4A, CARD_BOTTOM);
        g.item(new ItemStack(icon), leftPos + 109, topPos + y + 10);
        CodexTheme.drawScaledBoldText(g, font, clipScaled(heading, 0.68f, 200),
                leftPos + 130, topPos + y + 5, 0.68f, accent);
        if (badgeActive) {
            String tag = tr("active").getString();
            int tw = Math.round(font.width(tag) * 0.56f);
            card(g, leftPos + 378 - tw - 8, topPos + y + 4, tw + 8, 10, GREEN_BORDER, 0xFF0A3826, 0xFF062418);
            CodexTheme.drawScaledBoldText(g, font, tag, leftPos + 378 - tw - 4, topPos + y + 6, 0.56f, GREEN);
        }
        drawWrappedScaled(g, body, leftPos + 130, topPos + y + 15, 246, 0.54f, 0xFFC5DFEF, 3);
    }

    // ---------- Top Tab: Information & Physics Ledger ----------

    private void drawInfoPanel(GuiGraphicsExtractor g) {
        card(g, leftPos + 98, topPos + 43, 291, 154, PANEL_BORDER, PANEL_TOP, PANEL_BOTTOM);
        CodexTheme.drawScaledBoldText(g, font, tr("comb.info_title").getString(),
                leftPos + 106, topPos + 48, 0.82f, 0xFFE6F7FF);
        String sub = tr("comb.info_sub").getString();
        float ss = Math.min(0.58f, 274f / Math.max(1, font.width(sub)));
        CodexTheme.drawScaledText(g, font, sub, leftPos + 106, topPos + 58, ss, 0xFF9FC7DE);
        g.fill(leftPos + 104, topPos + 66, leftPos + 383, topPos + 67, DIVIDER);

        drawLedgerRow(g, 71, tr("comb.info_cap").getString(),
                formatInt(CombustionGeneratorBlockEntity.CAPACITY) + " FE · " + CombustionGeneratorBlockEntity.TRANSFER + " FE/t", BAR_CYAN);
        drawLedgerRow(g, 90, tr("comb.info_tank").getString(),
                formatInt(CombustionGeneratorBlockEntity.LAVA_CAPACITY) + " mB (1 mB / 2t)", LAVA_ORANGE);
        drawLedgerRow(g, 109, tr("comb.info_rates").getString(), "6 / 8 / 10 FE/t", YELLOW);
        drawLedgerRow(g, 128, tr("comb.info_temps").getString(), "640 / 860 / 935 °C", 0xFFFFB28A);
        drawLedgerRow(g, 147, tr("comb.info_eff").getString(),
                decimal(86.5) + "% / " + decimal(92.5) + "% / " + decimal(96.8) + "%", GREEN);
    }

    private void drawLedgerRow(GuiGraphicsExtractor g, int y, String key, String val, int valColor) {
        card(g, leftPos + 104, topPos + y, 279, 16, 0xFF194B6E, 0xFF0A2440, 0xFF071B32);
        CodexTheme.drawScaledText(g, font, clipScaled(key, 0.64f, 155), leftPos + 110, topPos + y + 5, 0.64f, 0xFFB8D6E8);
        drawRightScaled(g, val, 378, y + 5, 0.66f, valColor);
    }

    // ---------- Bottom Player Inventory Strip (y = 199..279) ----------

    private void drawInventoryFooter(GuiGraphicsExtractor g, int cond) {
        card(g, leftPos + 5, topPos + 199, 406, 80, PANEL_BORDER, 0xFF09213B, 0xFF06162A);

        // Backpack pixel icon + "Inventário do Jogador" on the left
        drawBackpackIcon(g, leftPos + 12, topPos + 204, 0xFFD4ECFA);
        CodexTheme.drawScaledText(g, font, tr("comb.player_inv").getString(),
                leftPos + 24, topPos + 205, 0.68f, 0xFFDFF3FB);

        // Compact live auxiliary telemetry below title
        card(g, leftPos + 11, topPos + 217, 110, 56, 0xFF174566, 0xFF081F36, 0xFF061628);
        float s = 0.60f;
        drawFooterRow(g, 222, tr("ambient").getString(), menu.ambientC() + " °C", 0xFFEAF8FF, s);
        drawFooterRow(g, 234, tr("transfer").getString(), CombustionGeneratorBlockEntity.TRANSFER + " FE/t", YELLOW, s);
        drawFooterRow(g, 246, tr("comb.mode_label").getString(),
                Component.translatable("message.quantumindustries.combustion_generator." + CONDITIONS[cond]).getString(),
                cond >= 2 ? GREEN : BAR_CYAN, 0.54f);
        int burnPct = menu.burnTotal() <= 0 ? 0 : Math.clamp(menu.burnTicks() * 100 / menu.burnTotal(), 0, 100);
        drawFooterRow(g, 258, tr("comb.ember").getString(), burnPct + "%", LAVA_ORANGE, s);

        // Right fuel slots card (Solid=314, Lava=344, Out=374 at y=226)
        card(g, leftPos + 298, topPos + 203, 108, 72, CARD_BORDER, CARD_TOP, CARD_BOTTOM);
        String slotTitle = tr("comb.slots_header").getString();
        float ms = Math.min(0.64f, 98f / Math.max(1, font.width(slotTitle)));
        drawCenteredScaled(g, slotTitle, 298, 108, 207, ms, 0xFFA8DCF0);

        drawCenteredScaled(g, tr("comb.slot_solid").getString(), 308, 28, 217, 0.52f, 0xFFBFE2F2);
        drawCenteredScaled(g, tr("comb.slot_lava").getString(), 338, 28, 217, 0.52f, LAVA_ORANGE);
        drawCenteredScaled(g, tr("comb.slot_out").getString(), 368, 28, 217, 0.52f, MUTED);

        segmentedBar(g, leftPos + 310, topPos + 247, 24, 5, menu.burnTicks(), Math.max(1, menu.burnTotal()),
                0xFF6BBCD8, 0xFF07182B, 0xFF132E45, LAVA_ORANGE);
        segmentedBar(g, leftPos + 340, topPos + 247, 54, 5, menu.lavaMb(), CombustionGeneratorBlockEntity.LAVA_CAPACITY,
                0xFFD47B5B, 0xFF1F0B0E, 0xFF3E191E, LAVA_ORANGE);

        String pipeHint = tr("comb.pipe_hint").getString();
        float phScale = Math.min(0.52f, 100f / Math.max(1, font.width(pipeHint)));
        drawCenteredScaled(g, pipeHint, 298, 108, 260, phScale, 0xFF8FB8CC);
    }

    private void drawFooterRow(GuiGraphicsExtractor g, int y, String label, String val, int color, float s) {
        CodexTheme.drawScaledText(g, font, label, leftPos + 16, topPos + y, s, 0xFF9AC2DC);
        String clipped = clipScaled(val, s, 60);
        int vw = Math.round(font.width(clipped) * s);
        CodexTheme.drawScaledText(g, font, clipped, leftPos + 116 - vw, topPos + y, s, color);
    }

    // ---------- Clean 3D Stage & Large Model Rendering ----------

    private static void drawCleanModelStage(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        // Subtle dark-navy gradient backdrop with soft ambient radial center, zero noisy grid lines
        card(g, x, y, w, h, 0xFF14486C, 0xFF0B2844, 0xFF06182C);
        g.fill(x + 12, y + 8, x + w - 12, y + h - 8, 0x16247AA8);
        g.fill(x + 22, y + 14, x + w - 22, y + h - 14, 0x1838A8D8);
        // Subtle horizon floor reflection below the machine
        g.fill(x + 16, y + h - 9, x + w - 16, y + h - 5, 0x22040D18);
    }

    private static void drawLargeModel(GuiGraphicsExtractor g, ItemStack item, int x, int y, int w, int h,
                                       float yawDeg, float pitchDeg, float scaleFactor) {
        var start = g.pose().transformPosition(x + 2, y + 2, new Vector2f());
        var end = g.pose().transformPosition(x + w - 2, y + h - 2, new Vector2f());
        var clip = new ScreenRectangle(
                Math.round(start.x), Math.round(start.y),
                Math.max(1, Math.round(end.x - start.x)),
                Math.max(1, Math.round(end.y - start.y)));
        g.submitPictureInPictureRenderState(new CodexMachinePreviewState(
                item.getItem(), yawDeg, pitchDeg,
                clip.left(), clip.top(), clip.right(), clip.bottom(),
                Math.min(clip.width(), clip.height()) * scaleFactor, clip));
    }

    // ---------- Geometry & Text Helpers ----------

    private static void chamferCard(GuiGraphicsExtractor g, int x, int y, int w, int h,
                                    int border, int topBg, int bottomBg) {
        if (w <= 4 || h <= 4) {
            card(g, x, y, w, h, border, topBg, bottomBg);
            return;
        }
        // Main body minus 1px corners for crisp beveled silhouette
        g.fill(x + 1, y, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + w, y + h - 1, border);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, topBg, bottomBg);
        // Top specular rim
        g.fill(x + 2, y + 1, x + w - 2, y + 2, (border & 0x00FFFFFF) | 0x44000000);
    }

    private boolean hovered(int mx, int my, int x, int y, int w, int h) {
        return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h;
    }

    private void drawRightScaled(GuiGraphicsExtractor g, String text, int rightX, int y, float scale, int color) {
        int w = Math.round(font.width(text) * scale);
        CodexTheme.drawScaledText(g, font, text, leftPos + rightX - w, topPos + y, scale, color);
    }

    private void drawCenteredScaled(GuiGraphicsExtractor g, String text, int boxX, int boxW, int y, float scale, int color) {
        int w = Math.round(font.width(text) * scale);
        CodexTheme.drawScaledText(g, font, text, leftPos + boxX + (boxW - w) / 2, topPos + y, scale, color);
    }

    private void drawWrappedScaled(GuiGraphicsExtractor g, String text, int x, int y, int maxPx, float scale, int color, int maxLines) {
        int rawMax = Math.max(20, (int) Math.floor(maxPx / scale));
        int lineStep = Math.max(6, Math.round(9 * scale) + 1);
        int drawn = 0;
        String rest = text.trim();
        while (!rest.isEmpty() && drawn < maxLines) {
            String piece;
            if (font.width(rest) <= rawMax || drawn == maxLines - 1) {
                piece = font.width(rest) <= rawMax ? rest : font.plainSubstrByWidth(rest, rawMax - font.width("…")) + "…";
                rest = "";
            } else {
                String cut = font.plainSubstrByWidth(rest, rawMax);
                int sp = cut.lastIndexOf(' ');
                piece = sp > 4 ? cut.substring(0, sp) : cut;
                rest = rest.substring(piece.length()).trim();
            }
            CodexTheme.drawScaledText(g, font, piece, x, y + drawn * lineStep, scale, color);
            drawn++;
        }
    }

    private String clipScaled(String text, float scale, int maxPx) {
        if (Math.round(font.width(text) * scale) <= maxPx) return text;
        int rawMax = Math.max(8, (int) Math.floor(maxPx / scale) - font.width("…"));
        return font.plainSubstrByWidth(text, rawMax) + "…";
    }

    private String formatInt(int value) {
        Locale loc = Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-'));
        return NumberFormat.getIntegerInstance(loc).format(value);
    }

    private String formatShort(double value) {
        return Math.abs(value - Math.rint(value)) < 0.05
                ? Long.toString(Math.round(value))
                : decimal(value);
    }

    private static String formatDuration(int totalSeconds) {
        if (totalSeconds <= 0) return "0 s";
        int mins = totalSeconds / 60;
        int secs = totalSeconds % 60;
        if (mins >= 60) {
            return (mins / 60) + " h " + (mins % 60) + " min";
        }
        return mins > 0 ? mins + " min " + secs + " s" : secs + " s";
    }

    // ---------- Crisp Pixel-Art Icons ----------

    private static void drawIcon(GuiGraphicsExtractor g, IconKind icon, int x, int y, int color) {
        switch (icon) {
            case BARS -> {
                g.fill(x, y + 5, x + 2, y + 8, color);
                g.fill(x + 3, y + 3, x + 5, y + 8, color);
                g.fill(x + 6, y + 1, x + 8, y + 8, color);
            }
            case GEAR -> {
                g.fill(x + 3, y, x + 5, y + 8, color);
                g.fill(x, y + 3, x + 8, y + 5, color);
                g.fill(x + 1, y + 1, x + 7, y + 7, color);
                g.fill(x + 3, y + 3, x + 5, y + 5, 0xFF0A223B);
            }
            case FUEL -> {
                // Fuel canister with flame drop
                g.fill(x + 2, y, x + 6, y + 1, color);
                g.fill(x + 1, y + 1, x + 7, y + 8, color);
                g.fill(x + 2, y + 2, x + 6, y + 7, 0xFF0B243E);
                g.fill(x + 3, y + 3, x + 5, y + 6, LAVA_ORANGE);
                g.fill(x + 7, y + 2, x + 8, y + 5, color);
            }
            case ARROW_UP -> {
                g.fill(x + 3, y, x + 5, y + 8, color);
                g.fill(x + 2, y + 1, x + 6, y + 3, color);
                g.fill(x + 1, y + 2, x + 7, y + 4, color);
            }
            case INFO -> {
                g.fill(x + 2, y, x + 6, y + 1, color);
                g.fill(x + 2, y + 7, x + 6, y + 8, color);
                g.fill(x, y + 2, x + 1, y + 6, color);
                g.fill(x + 7, y + 2, x + 8, y + 6, color);
                g.fill(x + 1, y + 1, x + 2, y + 2, color);
                g.fill(x + 6, y + 1, x + 7, y + 2, color);
                g.fill(x + 1, y + 6, x + 2, y + 7, color);
                g.fill(x + 6, y + 6, x + 7, y + 7, color);
                g.fill(x + 3, y + 2, x + 5, y + 3, color);
                g.fill(x + 3, y + 4, x + 5, y + 6, color);
            }
            case GAUGE -> {
                g.fill(x + 2, y + 1, x + 6, y + 2, color);
                g.fill(x + 1, y + 2, x + 2, y + 6, color);
                g.fill(x + 6, y + 2, x + 7, y + 6, color);
                g.fill(x + 3, y + 5, x + 5, y + 6, color);
                g.fill(x + 4, y + 3, x + 5, y + 5, BAR_CYAN);
            }
            case DOC -> {
                g.fill(x + 1, y, x + 7, y + 1, color);
                g.fill(x + 1, y + 7, x + 7, y + 8, color);
                g.fill(x + 1, y, x + 2, y + 8, color);
                g.fill(x + 6, y, x + 7, y + 8, color);
                g.fill(x + 3, y + 2, x + 5, y + 3, color);
                g.fill(x + 3, y + 4, x + 5, y + 5, color);
                g.fill(x + 3, y + 6, x + 5, y + 7, color);
            }
            case DOUBLE_CHEVRON -> {
                g.fill(x, y + 1, x + 2, y + 3, color);
                g.fill(x + 1, y + 3, x + 3, y + 5, color);
                g.fill(x, y + 5, x + 2, y + 7, color);
                g.fill(x + 4, y + 1, x + 6, y + 3, color);
                g.fill(x + 5, y + 3, x + 7, y + 5, color);
                g.fill(x + 4, y + 5, x + 6, y + 7, color);
            }
            case CHEVRON_UP -> {
                g.fill(x + 3, y + 1, x + 5, y + 3, color);
                g.fill(x + 2, y + 2, x + 3, y + 4, color);
                g.fill(x + 5, y + 2, x + 6, y + 4, color);
                g.fill(x + 1, y + 3, x + 2, y + 5, color);
                g.fill(x + 6, y + 3, x + 7, y + 5, color);
            }
        }
    }

    private static void drawSpecMiniIcon(GuiGraphicsExtractor g, int x, int y, int kind) {
        switch (kind) {
            case 0 -> { // Lightning bolt (Category)
                g.fill(x + 2, y, x + 4, y + 2, YELLOW);
                g.fill(x + 1, y + 2, x + 4, y + 3, YELLOW);
                g.fill(x + 2, y + 3, x + 3, y + 5, YELLOW);
            }
            case 1 -> { // Stacked tier badge (Tier)
                g.fill(x + 1, y, x + 4, y + 1, BAR_CYAN);
                g.fill(x, y + 2, x + 5, y + 3, BAR_CYAN);
                g.fill(x + 1, y + 4, x + 4, y + 5, 0xFF70B8D8);
            }
            case 2 -> { // Flame (Fuels)
                g.fill(x + 2, y, x + 3, y + 2, LAVA_ORANGE);
                g.fill(x + 1, y + 1, x + 4, y + 4, LAVA_ORANGE);
                g.fill(x + 2, y + 3, x + 3, y + 5, YELLOW);
            }
            default -> { // Cube wireframe (Dimensions)
                g.fill(x + 1, y, x + 4, y + 1, 0xFFB8D6E8);
                g.fill(x, y + 1, x + 1, y + 4, 0xFFB8D6E8);
                g.fill(x + 4, y + 1, x + 5, y + 4, 0xFFB8D6E8);
                g.fill(x + 1, y + 4, x + 4, y + 5, 0xFFB8D6E8);
                g.fill(x + 2, y + 2, x + 3, y + 4, 0xFF709AB8);
            }
        }
    }

    private static void drawThermometer(GuiGraphicsExtractor g, int x, int y, boolean hot) {
        int mercury = hot ? 0xFFFF4D3D : 0xFF35B4FF;
        g.fill(x + 2, y, x + 6, y + 10, 0xFFE6F3FA);
        g.fill(x + 1, y + 9, x + 7, y + 15, 0xFFE6F3FA);
        g.fill(x + 3, y + 1, x + 5, y + 10, 0xFF0A1424);
        g.fill(x + 2, y + 10, x + 6, y + 14, mercury);
        g.fill(x + 3, hot ? y + 2 : y + 6, x + 5, y + 11, mercury);
    }

    private static void drawBoltIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 4, y, x + 7, y + 3, color);
        g.fill(x + 2, y + 2, x + 6, y + 5, color);
        g.fill(x + 1, y + 5, x + 8, y + 7, color);
        g.fill(x + 3, y + 7, x + 7, y + 9, color);
        g.fill(x + 2, y + 9, x + 5, y + 11, color);
    }

    private static void drawGaugeIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 2, y, x + 9, y + 1, color);
        g.fill(x + 1, y + 1, x + 2, y + 3, color);
        g.fill(x + 9, y + 1, x + 10, y + 3, color);
        g.fill(x, y + 3, x + 1, y + 8, color);
        g.fill(x + 10, y + 3, x + 11, y + 8, color);
        g.fill(x + 4, y + 6, x + 7, y + 8, color);
        g.fill(x + 6, y + 4, x + 7, y + 6, GREEN);
        g.fill(x + 7, y + 2, x + 8, y + 4, GREEN);
    }

    private static void drawHourglassIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 7, y + 1, color);
        g.fill(x + 1, y + 1, x + 6, y + 3, YELLOW);
        g.fill(x + 2, y + 3, x + 5, y + 5, color);
        g.fill(x + 1, y + 5, x + 6, y + 8, YELLOW);
        g.fill(x, y + 8, x + 7, y + 9, color);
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

    private static void drawBackpackIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 2, y, x + 6, y + 1, color);
        g.fill(x + 1, y + 1, x + 7, y + 2, color);
        g.fill(x, y + 2, x + 1, y + 9, color);
        g.fill(x + 7, y + 2, x + 8, y + 9, color);
        g.fill(x, y + 8, x + 8, y + 9, color);
        g.fill(x + 1, y + 2, x + 7, y + 8, 0xFF163B5A);
        g.fill(x + 2, y + 4, x + 6, y + 5, color);
        g.fill(x + 2, y + 6, x + 6, y + 7, 0xFF74B8D8);
    }
}
