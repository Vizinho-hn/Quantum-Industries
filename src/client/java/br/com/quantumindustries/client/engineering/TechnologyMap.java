package br.com.quantumindustries.client.engineering;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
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
    private final java.util.Set<Identifier> matches = new java.util.HashSet<>();
    private final Map<Integer, Identifier> relatedButtons = new LinkedHashMap<>();
    private final Map<Identifier, Vector2d> layout = new LinkedHashMap<>();
    private List<Edge> edges = List.of();

    private static final double DEFAULT_ZOOM = .8, MIN_ZOOM = .30;
    private Mode mode = Mode.OVERVIEW;
    private int family = -1, era, chainIndex, chainOffset, inspectorScroll;
    private boolean keepContext = true;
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
        for (var edge : TechnologyCatalog.EDGES) {
            String keywords = label("relation." + key(edge.relation())).getString();
            if (edge.relation() == TechnologyCatalog.Relation.MOTION) keywords += " RPM";
            if (edge.relation() == TechnologyCatalog.Relation.PROCESS || edge.relation() == TechnologyCatalog.Relation.CRAFT) {
                searchIndex.merge(edge.from(), " " + normalize(nodes.get(edge.to()).stack().getHoverName().getString()), String::concat);
                searchIndex.merge(edge.to(), " " + normalize(nodes.get(edge.from()).stack().getHoverName().getString()), String::concat);
            }
            searchIndex.merge(edge.from(), " " + normalize(keywords), String::concat);
            searchIndex.merge(edge.to(), " " + normalize(keywords), String::concat);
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
        int width = (w - 6) / 7;
        screen.button(g, x + 3, y + 22, width - 2, family < 0 ? label("map_all") : family(Family.values()[family]), true);
        screen.button(g, x + 3 + width, y + 22, width - 2, era == 0 ? label("map_all_eras") : label("map_era", era), true);
        screen.button(g, x + 3 + width * 2, y + 22, width - 2, label("map_sim"), simulationOnly, true);
        screen.button(g, x + 3 + width * 3, y + 22, width - 2, label("map_chains"), showChains, true);
        screen.button(g, x + 3 + width * 4, y + 22, width - 2, label("map_inspect"), showInspector, true);
        screen.button(g, x + 3 + width * 5, y + 22, width - 2, label("map_context"), keepContext, true);
        screen.button(g, x + 3 + width * 6, y + 22, width - 2, label("map_clear"), true);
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
        for (int i = chainOffset; i < Math.min(chainOptions().size(), chainOffset + chainRows()); i++) {
            var chain = chainOptions().get(i);
            screen.button(g, x + 5, y + HEADER + 5 + 18 * (i - chainOffset), leftWidth() - 10,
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
            boolean compact = zoom < .65;
            int iconX = compact ? px + (nw - 16) / 2 : px + 4;
            g.item(stack, iconX, py + (nh - 16) / 2);
            if (!compact) {
                screen.draw(g, stack.getHoverName(), px + 22, py + (nh < 26 ? (nh - 8) / 2 : 6),
                        screen.referenceText(), nw - 26);
                if (nh >= 26) screen.draw(g, family(node.family()), px + 22, py + nh - 11,
                        screen.referenceText(), nw - 26);
            }
            if (!matches.contains(entry.getKey()) && !active) g.fill(px + 3, py + 4, px + nw - 3, py + nh - 4, 0x5308151D);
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
        int clipTop = Math.min(py + 27, toolY() - 3);
        g.enableScissor(px + 2, clipTop, px + iw - 2, toolY() - 2);
        int line = py + 31 - inspectorScroll;
        if (chapter != null) line = screen.wrapReference(g, Component.translatable(chapter.subtitle()), px + 6, line, iw - 12, Integer.MAX_VALUE);
        Component process = mode == Mode.PRODUCTION ? production(node) : null;
        if (process == null && chapter != null && !chapter.paragraphs().isEmpty()) {
            process = Component.translatable(chapter.paragraphs().getFirst());
        }
        if (process != null) line = screen.wrapReference(g, process, px + 6, line + 3,
                iw - 12, Integer.MAX_VALUE);
        if (node.item().getPath().equals("peristaltic_pump")) {
            line = screen.wrapReference(g, label("pump_ports"), px + 6, line + 3, iw - 12, Integer.MAX_VALUE);
        }
        if (node.item().getPath().endsWith("cogwheel")) {
            var cog = br.com.quantumindustries.block.entity.CogwheelBlockEntity.MESH_EFFICIENCY;
            line = screen.wrapReference(g, label("gear_details", Math.round(cog * 100)), px + 6, line + 3, iw - 12, Integer.MAX_VALUE);
        }
        line = screen.wrapReference(g, label("support." + key(node.support())), px + 6,
                line + 3, iw - 12, Integer.MAX_VALUE);
        line = drawRecipeResults(g, node, px + 6, line + 5, iw - 12);
        for (var edge : related()) {

            var other = nodes.get(edge.from().equals(selected) ? edge.to() : edge.from());
            boolean outgoing = edge.from().equals(selected);
            Component title = Component.literal((outgoing ? "→ " : "← ") + other.stack().getHoverName().getString());
            screen.button(g, px + 4, line, iw - 8, title, true);
            if (line >= py + 27 && line + 15 < toolY()) relatedButtons.put(line, other.item());
            if (relatedButtons.containsKey(line) && inside(mx, my, px + 4, line, iw - 8, 15)) {
                g.setComponentTooltipForNextFrame(font, List.of(title, label("relation." + key(edge.relation()))), mx, my);
            }
            line += 17;
        }
        inspectorMax = Math.max(0, line + inspectorScroll - toolY());
        g.disableScissor();
        screen.button(g, px + 4, toolY(), iw - 8, label("tech_recipe"), true);
        if (inside(mx, my, px + 4, toolY(), iw - 8, 15))
            g.setTooltipForNextFrame(label("recipe_jei_hint"), mx, my);
        screen.button(g, px + 4, toolY() + 17, iw - 8, label("tech_codex"), chapter != null);
        screen.button(g, px + 4, toolY() + 34, iw - 8, label("tech_place"), node.placeableBlock() != null);
    }

    private int drawRecipeResults(GuiGraphicsExtractor g, Node node, int x, int y, int width) {
        if (!node.item().equals(queriedProduct)) return y;
        var response = screen.getMenu().recipePreview();
        if (response == null || !response.product().equals(node.item())) {
            return screen.wrapReference(g, label("recipe_loading"), x, y, width, Integer.MAX_VALUE);
        }
        if (response != formattedPreview) {
            formattedRecipes = formatRecipes(response);
            formattedPreview = response;
        }
        for (var line : formattedRecipes) {
            y = screen.wrapReference(g, line, x, y, width, Integer.MAX_VALUE);
        }
        return y;
    }

    private br.com.quantumindustries.engineering.EngineeringProtocol.RecipePreview formattedPreview;
    private List<Component> formattedRecipes = List.of();

    private static List<Component> formatRecipes(br.com.quantumindustries.engineering.EngineeringProtocol.RecipePreview response) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return List.of();
        if (response.displays().isEmpty()) return List.of(label("recipe_not_listed"));
        var context = SlotDisplayContext.fromLevel(level);
        var lines = new java.util.ArrayList<Component>();
        int index = 0;
        for (var display : response.displays()) {
            var result = display.result().resolveForStacks(context).stream()
                    .filter(stack -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(response.product()))
                    .findFirst().orElse(ItemStack.EMPTY);
            if (result.isEmpty()) continue;
            lines.add(label("recipe_output", ++index, result.getCount(), result.getHoverName()));
            List<SlotDisplay> inputs = switch (display) {
                case ShapedCraftingRecipeDisplay shaped -> shaped.ingredients();
                case ShapelessCraftingRecipeDisplay shapeless -> shapeless.ingredients();
                case FurnaceRecipeDisplay furnace -> List.of(furnace.ingredient());
                default -> List.of();
            };
            var groups = new LinkedHashMap<SlotDisplay, Integer>();
            for (var slot : inputs) groups.merge(slot, 1, Integer::sum);
            for (var group : groups.entrySet()) {
                var stacks = group.getKey().resolveForStacks(context).stream().filter(stack -> !stack.isEmpty()).toList();
                if (stacks.isEmpty()) continue;
                String names = stacks.stream().limit(3)
                        .map(stack -> (stack.getCount() > 1 ? stack.getCount() + "× " : "") + stack.getHoverName().getString())
                        .distinct().collect(java.util.stream.Collectors.joining(" / "));
                if (stacks.size() > 3) names += " …";
                lines.add(Component.literal(group.getValue() + "× (" + names + ")"));
            }
            if (display instanceof FurnaceRecipeDisplay furnace) lines.add(label("recipe_furnace", furnace.duration()));
        }
        return lines.isEmpty() ? List.of(label("recipe_not_listed")) : List.copyOf(lines);
    }

    private Component production(Node node) {
        return switch (node.item().getPath()) {
            case "wire_drawing_bench" -> label("process.wire_drawing");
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

    private int inspectorMax;
    private Identifier queriedProduct;

    private int toolY() { return y + HEADER + mapHeight() - 53; }
    private List<Edge> related() {
        return edges.stream().filter(edge -> selected.equals(edge.from()) || selected.equals(edge.to())).toList();
    }

    boolean click(int mx, int my, int button) {
        if (button == 0 && inside(mx, my, x + w / 3, y + 3, w - w / 3 - 3, 16)) {
            int slot = (mx - x - w / 3) / ((w - w / 3 - 3) / 3);
            if (slot == 0) { mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length]; chainIndex = chainOffset = 0; rebuild(); center(); }
            if (slot == 1) center();
            if (slot == 2) { zoom = DEFAULT_ZOOM; center(); }
            return true;
        }
        if (button == 0 && inside(mx, my, x + 3, y + 22, w - 6, 15)) {
            int slot = (mx - x - 3) / ((w - 6) / 7);
            switch (slot) {
                case 0 -> family = (family + 2) % (Family.values().length + 1) - 1;
                case 1 -> era = (era + 1) % 3;
                case 2 -> simulationOnly = !simulationOnly;
                case 3 -> showChains = !showChains;
                case 4 -> showInspector = !showInspector;
                case 5 -> keepContext = !keepContext;
                case 6 -> { family = -1; era = 0; simulationOnly = false; search.setValue(""); }
                default -> { return false; }
            }
            rebuild();
            center();
            return true;
        }
        if (button == 0 && showChains && inside(mx, my, x + 5, y + HEADER + 5, leftWidth() - 10, Math.min(chainOptions().size(), chainRows()) * 18)) {
            int row = chainOffset + (my - y - HEADER - 5) / 18;
            if (row >= chainOptions().size()) return false;
            var chain = chainOptions().get(row);
            mode = chain.kind() == TechnologyCatalog.ChainKind.FLOW ? Mode.FLOW : Mode.PRODUCTION;
            chainIndex = chainOptions().indexOf(chain);
            chainOffset = Math.clamp(chainOffset, 0, Math.max(0, chainOptions().size() - chainRows()));
            rebuild();
            center();
            return true;
        }
        if (button == 1 && showInspector && inside(mx, my, x + w - rightWidth() + 4, toolY(), rightWidth() - 12, 15)
                && layout.containsKey(selected)) {
            return br.com.quantumindustries.client.codex.CodexJeiBridge.showRecipe(nodes.get(selected).stack());
        }
        if (button == 0 && showInspector && mx >= x + w - rightWidth() + 4 && mx < x + w - 8) {
            var node = nodes.get(selected);
            if (node == null || !layout.containsKey(selected)) return false;
            for (var related : relatedButtons.entrySet()) {
                if (my >= related.getKey() && my < related.getKey() + 15) {
                    selected = related.getValue();
                    inspectorScroll = 0;
                    centerSelected();
                    return true;
                }
            }
            int tool = my - toolY();
            if (tool >= 0 && tool < 51) {
                if (tool < 15) {
                    queriedProduct = node.item();
                    screen.queryRecipes(node.item());
                }
                if (tool >= 17 && tool < 32 && !node.chapter().isEmpty()) screen.openCodex(node.chapter());
                if (tool >= 34 && tool < 49 && node.placeableBlock() != null) screen.placeTechnology(node.placeableBlock());
                return true;
            }
        }
        if (!inMap(mx, my)) return false;
        if (button == 0) {
            var hit = nodeAt(mx, my);
            if (hit != null) { selected = hit; inspectorScroll = 0; return true; }
        }
        if (button == 0 || button == 2) { dragButton = button; return true; }
        return false;
    }

    boolean selectFirstSearchResult() {
        if (layout.isEmpty()) return false;
        selected = layout.keySet().stream().filter(matches::contains).findFirst().orElse(layout.keySet().iterator().next());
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
        if (amount == 0) return false;
        if (showChains && inside(mx, my, x, y + HEADER, leftWidth(), mapHeight())) {
            chainOffset = Math.clamp(chainOffset + (amount < 0 ? 1 : -1), 0, Math.max(0, chainOptions().size() - chainRows()));
            return true;
        }
        if (showInspector && inside(mx, my, x + w - rightWidth(), y + HEADER, rightWidth(), mapHeight())) {
            inspectorScroll = Math.clamp(inspectorScroll + (amount < 0 ? 24 : -24), 0, inspectorMax);
            return true;
        }
        if (!inMap(mx, my)) return false;
        double old = zoom;
        zoom = Math.clamp(zoom * Math.pow(1.15, amount), MIN_ZOOM, 1.6);
        double ax = mx - mapX(), ay = my - y - HEADER;
        panX = ax - (ax - panX) * zoom / old;
        panY = ay - (ay - panY) * zoom / old;
        return true;
    }

    private List<Chain> chainOptions() {
        var chains = TechnologyCatalog.CHAINS;
        return switch (mode) {
            case OVERVIEW -> chains;
            case FLOW -> chains.stream().filter(chain -> chain.kind() == TechnologyCatalog.ChainKind.FLOW).toList();
            case PRODUCTION -> chains.stream().filter(chain -> chain.kind() == TechnologyCatalog.ChainKind.PRODUCTION).toList();
        };
    }

    private void rebuild() {
        layout.clear();
        matches.clear();
        inspectorScroll = 0;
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
            if ((family < 0 || Family.values()[family] == node.family()) && (era == 0 || node.era() == era)
                    && (!simulationOnly || node.support().isSimulated()) && searchIndex.get(item).contains(needle)) {
                matches.add(item);
            }
        }
        var context = new java.util.HashSet<Identifier>();
        if (keepContext && !matches.isEmpty()) {
            if (activeChain != null) context.addAll(candidates);
            else TechnologyCatalog.EDGES.forEach(edge -> {
                if (matches.contains(edge.from())) context.add(edge.to());
                if (matches.contains(edge.to())) context.add(edge.from());
            });
        }
        for (var item : candidates) {
            var node = nodes.get(item);
            if (!matches.contains(item) && !context.contains(item)) continue;
            int index = activeChain == null ? ranks.merge(node.family(), 1, Integer::sum) - 1 : stages.get(item);
            int lane = activeChain == null ? node.family().ordinal() : stageRows.merge(index, 1, Integer::sum) - 1;
            layout.put(item, new Vector2d(index * (NODE_WIDTH + 30), lane * (NODE_HEIGHT + 29)));
        }
        edges = TechnologyCatalog.EDGES.stream().filter(edge -> layout.containsKey(edge.from()) && layout.containsKey(edge.to())).toList();
        if (!layout.isEmpty() && !layout.containsKey(selected)) selected = layout.keySet().stream().filter(matches::contains).findFirst().orElse(layout.keySet().iterator().next());
    }

    private void center() {
        if (mode == Mode.OVERVIEW) centerSelected();
        else {
            double right = layout.values().stream().mapToDouble(point -> point.x + NODE_WIDTH).max().orElse(NODE_WIDTH);
            double bottom = layout.values().stream().mapToDouble(point -> point.y + NODE_HEIGHT).max().orElse(NODE_HEIGHT);
            zoom = Math.clamp(Math.min((mapWidth() - 12) / right, (mapHeight() - 12) / bottom), MIN_ZOOM, DEFAULT_ZOOM);
            panX = Math.max(6, (mapWidth() - right * zoom) / 2.0);
            panY = Math.max(6, (mapHeight() - bottom * zoom) / 2.0);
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
