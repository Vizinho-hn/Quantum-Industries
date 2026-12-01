package br.com.quantumindustries.client.engineering;

import br.com.quantumindustries.client.codex.CodexJeiBridge;
import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.engineering.TechnologyCatalog;
import br.com.quantumindustries.engineering.TechnologyCatalog.Chain;
import br.com.quantumindustries.engineering.TechnologyCatalog.Edge;
import br.com.quantumindustries.engineering.TechnologyCatalog.Family;
import br.com.quantumindustries.engineering.TechnologyCatalog.Node;
import br.com.quantumindustries.research.GuidebookCatalog;
import java.text.Normalizer;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Vector2d;

final class TechnologyMap {
    private static final int NODE_WIDTH = 126, NODE_HEIGHT = 34;
    private static final int HEADER = 43, FOOTER = 19;
    private enum Mode { OVERVIEW, FLOW, PRODUCTION }

    private final EngineeringScreen screen;
    private final Font font;
    private final EditBox search;
    private final Map<Identifier, Node> nodes = TechnologyCatalog.NODES;
    private final Map<Identifier, String> searchIndex = new LinkedHashMap<>();
    private final Map<Integer, Identifier> relatedButtons = new LinkedHashMap<>();
    private final Map<Identifier, Vector2d> layout = new LinkedHashMap<>();
    private List<Edge> edges = List.of();

    private static final double DEFAULT_ZOOM = .8;
    private Mode mode = Mode.OVERVIEW;
    private int family = -1, era, chainIndex;
    private boolean simulationOnly, showChains = true, showInspector = true;
    private Identifier selected = Identifier.parse("quantumindustries:manual_dynamo");
    private double zoom = DEFAULT_ZOOM, panX, panY;
    private int dragButton = -1;
    private final int x, y, w, h;

    TechnologyMap(EngineeringScreen screen, Font font, int x, int y, int w, int h) {
        this.screen = screen;
        this.font = font;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        search = new EditBox(font, x + 3, y + 3, Math.max(60, w / 3 - 6), 16, label("search"));
        search.setHint(label("search"));
        screen.styleField(search);
        search.setMaxLength(60);
        search.setResponder(value -> { rebuild(); center(); });
        for (var node : nodes.values()) {
            var chapter = chapter(node);
            searchIndex.put(node.item(), normalize(node.stack().getHoverName().getString() + " " + node.item()
                    + " " + family(node.family()).getString() + " " + (chapter == null ? "" :
                    Component.translatable(chapter.subtitle()).getString())));
        }
        rebuild();
        center();
    }

    EditBox search() { return search; }

    void draw(GuiGraphicsExtractor g, int mx, int my, float partial) {
        screen.referencePanel(g, x, y, w, h);
        screen.drawField(g, search, mx, my, partial);
        int start = x + w / 3, step = (w - w / 3 - 3) / 3;
        screen.button(g, start, y + 3, step - 2, label("mode." + key(mode)), true, true);
        screen.button(g, start + step, y + 3, step - 2, label("center"), true);
        screen.button(g, start + 2 * step, y + 3, step - 2, label("map_zoom", (int) Math.round(zoom * 100)), true);
        int width = (w - 6) / 5;
        screen.button(g, x + 3, y + 22, width - 2, family < 0 ? label("map_all") : family(Family.values()[family]), true);
        screen.button(g, x + 3 + width, y + 22, width - 2, era == 0 ? label("map_all_eras") : label("map_era", era), true);
        screen.button(g, x + 3 + width * 2, y + 22, width - 2, label("map_sim"), simulationOnly, true);
        screen.button(g, x + 3 + width * 3, y + 22, width - 2, label("map_chains"), showChains, true);
        screen.button(g, x + 3 + width * 4, y + 22, width - 2, label("map_inspect"), showInspector, true);
        if (showChains) drawChains(g);
        screen.referencePanel(g, mapX(), y + HEADER, mapWidth(), mapHeight());
        g.enableScissor(mapX() + 1, y + HEADER + 1, mapX() + mapWidth() - 1, y + HEADER + mapHeight() - 1);
        drawGraph(g, mx, my);
        g.disableScissor();
        if (showInspector) drawInspector(g, mx, my);
        screen.draw(g, label("map_controls"), x + 5, y + h - 13, screen.referenceText(), w - 10);
    }

    private void drawChains(GuiGraphicsExtractor g) {
        screen.referencePanel(g, x + 2, y + HEADER, leftWidth() - 4, mapHeight());
        for (int i = 0; i < Math.min(chainOptions().size(), chainRows()); i++) {
            var chain = chainOptions().get(i);
            screen.button(g, x + 5, y + HEADER + 5 + 18 * i, leftWidth() - 10,
                    label("chain." + chain.id()), mode != Mode.OVERVIEW && chainIndex == i, true);
        }
    }

    private void drawGraph(GuiGraphicsExtractor g, int mx, int my) {
        if (layout.isEmpty()) {
            screen.draw(g, label("map_empty"), mapX() + 6, y + HEADER + 8, screen.referenceText(), mapWidth() - 12);
            return;
        }
        for (var edge : edges) drawEdge(g, edge, selected.equals(edge.from()) || selected.equals(edge.to()));
        for (var entry : layout.entrySet()) {
            var point = screenPoint(entry.getValue());
            int px = (int) point.x, py = (int) point.y, nw = nodeWidth(), nh = nodeHeight();
            if (px + nw < mapX() || px >= mapX() + mapWidth() || py + nh < y + HEADER || py >= y + HEADER + mapHeight()) continue;
            boolean active = selected.equals(entry.getKey());
            boolean hover = inMap(mx, my) && inside(mx, my, px, py, nw, nh);
            if (screen.getMenu().tierOne()) screen.referencePanel(g, px, py, nw, nh);
            else if (active) CodexTheme.drawActiveCard(g, px, py, nw, nh);
            else CodexTheme.drawPanel(g, px, py, nw, nh);
            if (active) {
                int highlight = screen.getMenu().tierOne() ? 0xFF955831 : CodexTheme.CYAN;
                g.fill(px + 4, py + 3, px + nw - 4, py + 4, highlight);
            }
            var node = nodes.get(entry.getKey());
            var stack = node.stack();
            g.item(stack, px + 4, py + (nh - 16) / 2);
            screen.draw(g, stack.getHoverName(), px + 22, py + (nh < 26 ? (nh - 8) / 2 : 6),
                    screen.referenceText(), nw - 26);
            if (nh >= 26) screen.draw(g, family(node.family()), px + 22, py + nh - 11,
                    screen.referenceText(), nw - 26);
            if (hover) g.setComponentTooltipForNextFrame(font, List.of(stack.getHoverName(), family(node.family())), mx, my);
        }
        if (inMap(mx, my) && nodeAt(mx, my) == null) {
            for (var edge : edges) {
                var points = endpoints(edge);
                var a = points[0];
                var b = points[1];
                double mid = (a.x + b.x) / 2;
                if (along(mx, my, a.x, mid, a.y) || along(my, mx, a.y, b.y, mid)
                        || along(mx, my, mid, b.x, b.y)) {
                    g.setTooltipForNextFrame(label("relation." + key(edge.relation())), mx, my);
                    break;
                }
            }
        }
    }

    private static boolean along(int position, int cross, double first, double last, double fixed) {
        return Math.abs(cross - fixed) <= 3 && position >= Math.min(first, last) && position <= Math.max(first, last);
    }

    private Vector2d[] endpoints(Edge edge) {
        var a = screenPoint(layout.get(edge.from()));
        var b = screenPoint(layout.get(edge.to()));
        boolean forward = b.x >= a.x;
        return new Vector2d[] {a.add(forward ? nodeWidth() : 0, nodeHeight() / 2.0),
                b.add(forward ? 0 : nodeWidth(), nodeHeight() / 2.0)};
    }

    private void drawEdge(GuiGraphicsExtractor g, Edge edge, boolean active) {
        var points = endpoints(edge);
        var a = points[0];
        var b = points[1];
        int color = active ? edge.relation().color() : (edge.relation().color() & 0xFFFFFF) | 0x78000000;
        if (screen.getMenu().tierOne() && !active) color = (color & 0xFFFFFF) | 0xB0000000;
        int mid = (int) (a.x + (b.x - a.x) / 2);
        int thickness = active ? 2 : 1;
        horizontal(g, (int) a.x, mid, (int) a.y, thickness, color);
        g.fill(mid, (int) Math.min(a.y, b.y), mid + thickness, (int) Math.max(a.y, b.y) + 1, color);
        horizontal(g, mid, (int) b.x, (int) b.y, thickness, color);
        int offset = b.x >= a.x ? -5 : 5;
        EngineeringScreen.drawSegment(g, new Vector2d(b.x + offset, b.y - 3), b, color, 1);
        EngineeringScreen.drawSegment(g, new Vector2d(b.x + offset, b.y + 3), b, color, 1);
    }

    private static void horizontal(GuiGraphicsExtractor g, int a, int b, int y, int thickness, int color) {
        g.fill(Math.min(a, b), y, Math.max(a, b) + 1, y + thickness, color);
    }

    private void drawInspector(GuiGraphicsExtractor g, int mx, int my) {
        int px = x + w - rightWidth(), py = y + HEADER, iw = rightWidth() - 4;
        screen.referencePanel(g, px, py, iw, mapHeight());
        relatedButtons.clear();
        var node = nodes.get(selected);
        if (node == null || !layout.containsKey(selected)) return;
        var stack = node.stack();
        g.item(stack, px + 5, py + 5);
        int text = screen.referenceText();
        screen.draw(g, stack.getHoverName(), px + 25, py + 6, text, iw - 29);
        screen.draw(g, family(node.family()), px + 25, py + 17, text, iw - 29);
        if (inside(mx, my, px + 4, py + 3, iw - 8, 26)) {
            g.setComponentTooltipForNextFrame(font, List.of(stack.getHoverName(), family(node.family())), mx, my);
        }
        var chapter = chapter(node);
        int line = py + 31;
        if (chapter != null) line = screen.wrapReference(g, Component.translatable(chapter.subtitle()), px + 6, line, iw - 12, py + 74);
        Component process = mode == Mode.PRODUCTION ? production(node) : null;
        if (process == null && chapter != null && !chapter.paragraphs().isEmpty()) {
            process = Component.translatable(chapter.paragraphs().getFirst());
        }
        if (process != null) line = screen.wrapReference(g, process, px + 6, line + 3,
                iw - 12, Math.min(toolY() - 20, py + 122));
        line = screen.wrapReference(g, label(node.chamberSupported() ? "map_supported" : "map_reference"), px + 6,
                line + 3, iw - 12, toolY() - 4);
        for (var edge : related()) {
            if (line + 16 >= toolY()) break;
            var other = nodes.get(edge.from().equals(selected) ? edge.to() : edge.from());
            boolean outgoing = edge.from().equals(selected);
            Component title = Component.literal((outgoing ? "→ " : "← ") + other.stack().getHoverName().getString());
            screen.button(g, px + 4, line, iw - 8, title, true);
            relatedButtons.put(line, other.item());
            if (inside(mx, my, px + 4, line, iw - 8, 15)) {
                g.setComponentTooltipForNextFrame(font, List.of(title, label("relation." + key(edge.relation()))), mx, my);
            }
            line += 17;
        }
        screen.button(g, px + 4, toolY(), iw - 8, label("tech_recipe"), true);
        screen.button(g, px + 4, toolY() + 17, iw - 8, label("tech_codex"), chapter != null);
        screen.button(g, px + 4, toolY() + 34, iw - 8, label("tech_place"), node.placeableBlock() != null);
    }

    private Component production(Node node) {
        return switch (node.item().getPath()) {
            case "mechanical_sawmill" -> screen.getMenu().sawPlanksCount() > 0
                    ? label("process.planks", screen.getMenu().sawPlanksCount(), screen.getMenu().sawPlanksTicks())
                    : label("process.recipe_missing");
            case "electric_sawmill" -> {
                if (screen.getMenu().sawPlanksCount() == 0) yield label("process.recipe_missing");
                int ticks = br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.WORK_TICKS;
                yield label("process.electric_planks", br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.YIELD,
                        ticks, ticks * br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.FE_PER_TICK);
            }
            case "bellows_alloy_kiln", "electric_alloy_smelter" -> {
                var recipe = br.com.quantumindustries.material.AlloyCatalog.RECIPES.stream()
                        .filter(entry -> entry.alloyId().equals("bronze")).findFirst().orElseThrow();
                yield label(node.item().getPath().equals("electric_alloy_smelter") ? "process.electric_bronze" : "process.bronze",
                        recipe.countA(), recipe.countB(), recipe.outputCount(), recipe.workTicks(), recipe.totalFe());
            }
            default -> null;
        };
    }

    private int toolY() { return y + HEADER + mapHeight() - 53; }
    private List<Edge> related() {
        return edges.stream().filter(edge -> selected.equals(edge.from()) || selected.equals(edge.to())).toList();
    }

    boolean click(int mx, int my, int button) {
        if (button == 0 && inside(mx, my, x + w / 3, y + 3, w - w / 3 - 3, 16)) {
            int slot = (mx - x - w / 3) / ((w - w / 3 - 3) / 3);
            if (slot == 0) { mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length]; chainIndex = 0; rebuild(); center(); }
            if (slot == 1) center();
            if (slot == 2) { zoom = DEFAULT_ZOOM; center(); }
            return true;
        }
        if (button == 0 && inside(mx, my, x + 3, y + 22, w - 6, 15)) {
            int slot = (mx - x - 3) / ((w - 6) / 5);
            switch (slot) {
                case 0 -> family = (family + 2) % (Family.values().length + 1) - 1;
                case 1 -> era = (era + 1) % 3;
                case 2 -> simulationOnly = !simulationOnly;
                case 3 -> showChains = !showChains;
                case 4 -> showInspector = !showInspector;
                default -> { return false; }
            }
            rebuild();
            center();
            return true;
        }
        if (button == 0 && showChains && inside(mx, my, x + 5, y + HEADER + 5, leftWidth() - 10, Math.min(chainOptions().size(), chainRows()) * 18)) {
            int row = (my - y - HEADER - 5) / 18;
            if (mode == Mode.OVERVIEW) mode = row < 3 ? Mode.FLOW : Mode.PRODUCTION;
            chainIndex = Math.min(mode == Mode.PRODUCTION && row >= 3 ? row - 3 : row, chainOptions().size() - 1);
            rebuild();
            center();
            return true;
        }
        if (button == 0 && showInspector && mx >= x + w - rightWidth() + 4 && mx < x + w - 8) {
            var node = nodes.get(selected);
            if (node == null || !layout.containsKey(selected)) return false;
            for (var related : relatedButtons.entrySet()) {
                if (my >= related.getKey() && my < related.getKey() + 15) {
                    selected = related.getValue();
                    centerSelected();
                    return true;
                }
            }
            int tool = my - toolY();
            if (tool >= 0 && tool < 51) {
                if (tool < 15 && !CodexJeiBridge.showRecipe(node.stack()) && !node.chapter().isEmpty()) screen.openCodex(node.chapter());
                if (tool >= 17 && tool < 32 && !node.chapter().isEmpty()) screen.openCodex(node.chapter());
                if (tool >= 34 && tool < 49 && node.placeableBlock() != null) screen.placeTechnology(node.placeableBlock());
                return true;
            }
        }
        if (!inMap(mx, my)) return false;
        if (button == 0) {
            var hit = nodeAt(mx, my);
            if (hit != null) { selected = hit; return true; }
        }
        if (button == 0 || button == 2) { dragButton = button; return true; }
        return false;
    }

    boolean selectFirstSearchResult() {
        if (layout.isEmpty()) return false;
        selected = layout.keySet().iterator().next();
        centerSelected();
        return true;
    }

    boolean drag(int button, double dx, double dy) {
        if (button != dragButton) return false;
        panX += dx;
        panY += dy;
        return true;
    }

    boolean release(int button) {
        if (button != dragButton) return false;
        dragButton = -1;
        return true;
    }

    boolean scroll(double mx, double my, double amount) {
        if (!inMap(mx, my) || amount == 0) return false;
        double old = zoom;
        zoom = Math.clamp(zoom * Math.pow(1.15, amount), .55, 1.6);
        double ax = mx - mapX(), ay = my - y - HEADER;
        panX = ax - (ax - panX) * zoom / old;
        panY = ay - (ay - panY) * zoom / old;
        return true;
    }

    private List<Chain> chainOptions() {
        var chains = TechnologyCatalog.CHAINS;
        return switch (mode) {
            case OVERVIEW -> chains;
            case FLOW -> chains.subList(0, 3);
            case PRODUCTION -> chains.subList(3, chains.size());
        };
    }

    private void rebuild() {
        layout.clear();
        String needle = normalize(search.getValue());
        var activeChain = mode == Mode.OVERVIEW ? null : chainOptions().get(chainIndex);
        var candidates = activeChain == null ? List.copyOf(nodes.keySet()) : activeChain.steps();
        var ranks = new EnumMap<Family, Integer>(Family.class);
        var stages = new LinkedHashMap<Identifier, Integer>();
        var stageRows = new java.util.HashMap<Integer, Integer>();
        if (activeChain != null) for (var item : candidates) {
            int stage = 0;
            for (var edge : TechnologyCatalog.EDGES) {
                if (edge.to().equals(item) && edge.relation() != TechnologyCatalog.Relation.ALTERNATIVE
                        && stages.containsKey(edge.from())) stage = Math.max(stage, stages.get(edge.from()) + 1);
            }
            stages.put(item, stage);
        }
        for (var item : candidates) {
            var node = nodes.get(item);
            if ((family >= 0 && Family.values()[family] != node.family()) || (era != 0 && node.era() != era)
                    || (simulationOnly && !node.chamberSupported()) || !searchIndex.get(item).contains(needle)) continue;
            int index = activeChain == null ? ranks.merge(node.family(), 1, Integer::sum) - 1 : stages.get(item);
            int lane = activeChain == null ? node.family().ordinal() : stageRows.merge(index, 1, Integer::sum) - 1;
            layout.put(item, new Vector2d(index * (NODE_WIDTH + 30), lane * (NODE_HEIGHT + 29)));
        }
        edges = TechnologyCatalog.EDGES.stream().filter(edge -> layout.containsKey(edge.from()) && layout.containsKey(edge.to())).toList();
        if (!layout.isEmpty() && !layout.containsKey(selected)) selected = layout.keySet().iterator().next();
    }

    private void center() {
        if (mode == Mode.OVERVIEW) centerSelected();
        else {
            panX = 10;
            panY = (mapHeight() - nodeHeight()) / 2.0;
        }
    }

    private void centerSelected() {
        var point = layout.get(selected);
        if (point == null) { panX = panY = 12; return; }
        panX = (mapWidth() - nodeWidth()) / 2.0 - point.x * zoom;
        panY = (mapHeight() - nodeHeight()) / 2.0 - point.y * zoom;
    }

    private Vector2d screenPoint(Vector2d point) {
        return new Vector2d(mapX() + panX + point.x * zoom, y + HEADER + panY + point.y * zoom);
    }

    private Identifier nodeAt(int mx, int my) {
        for (var entry : layout.entrySet()) {
            var point = screenPoint(entry.getValue());
            if (inside(mx, my, (int) point.x, (int) point.y, nodeWidth(), nodeHeight())) return entry.getKey();
        }
        return null;
    }

    private int chainRows() { return Math.max(0, (mapHeight() - 10) / 18); }
    private int leftWidth() { return showChains ? Math.min(106, w / 5) : 0; }
    private int rightWidth() { return showInspector ? Math.min(156, w / 3) : 0; }
    private int mapX() { return x + leftWidth() + 2; }
    private int mapWidth() { return w - leftWidth() - rightWidth() - 4; }
    private int mapHeight() { return Math.max(25, h - HEADER - FOOTER); }
    private int nodeWidth() { return (int) (NODE_WIDTH * zoom); }
    private int nodeHeight() { return Math.max(18, (int) (NODE_HEIGHT * zoom)); }
    private boolean inMap(double mx, double my) { return inside(mx, my, mapX(), y + HEADER, mapWidth(), mapHeight()); }
    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static GuidebookCatalog.Chapter chapter(Node node) {
        return GuidebookCatalog.chapters().stream().filter(chapter -> chapter.id().equals(node.chapter())).findFirst().orElse(null);
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip();
    }

    private static Component family(Family family) { return label("family." + key(family)); }
    private static String key(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
    private static Component label(String suffix, Object... args) {
        return Component.translatable("gui.quantumindustries.engineering." + suffix, args);
    }
}
