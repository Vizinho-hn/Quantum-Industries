package br.com.quantumindustries.client;

import br.com.quantumindustries.research.ResearchCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import static br.com.quantumindustries.client.ResearchTheme.*;

final class ResearchTreeView {
    static final int LEFT = 153, TOP = 139, RIGHT = 559, BOTTOM = 239;
    private static final int NODE_W = 120, NODE_H = 32;
    private static final int FIRST_TRACK_TITLE_Y = 7, TRACK_HEIGHT = 64, TRACK_NODE_OFFSET = 14;
    private static final Map<String, Grid> FOUNDATIONS = Map.ofEntries(
            Map.entry("material_observation", new Grid(0, 20)),
            Map.entry("material_malleability", new Grid(1, 20)),
            Map.entry("manual_forming", new Grid(2, 20)),
            Map.entry("metal_sheets", new Grid(3, 20)),
            Map.entry("basic_magnetism", new Grid(1, 76)),
            Map.entry("basic_mechanics", new Grid(3, 76)),
            Map.entry("mechanical_transmission", new Grid(4, 76)),
            Map.entry("hydraulic_power", new Grid(5, 20)),
            Map.entry("conductivity", new Grid(0, 135)),
            Map.entry("copper_wire", new Grid(1, 135)),
            Map.entry("copper_winding", new Grid(3, 128)),
            Map.entry("electrical_insulation", new Grid(3, 168)),
            Map.entry("electromechanical_structure", new Grid(5, 76)),
            Map.entry("manual_dynamo_design", new Grid(6, 116)),
            Map.entry("alloy_metallurgy", new Grid(4, 20)),
            Map.entry("mineral_beneficiation", new Grid(6, 56)),
            Map.entry("scientific_analyzer_tier_2", new Grid(7, 86)),
            Map.entry("atomic_characterization", new Grid(0, 20)),
            Map.entry("mechanical_energy_storage", new Grid(7, 20))
    );

    private record Grid(int column, int y) {}
    private record Node(int id, int x, int y) {}

    enum State {
        HIDDEN("gui.quantumindustries.research.state.hidden", LINE), BLOCKED("gui.quantumindustries.research.state.blocked", LINE), WAITING("gui.quantumindustries.research.state.waiting", GOLD),
        READY("gui.quantumindustries.research.state.ready", CYAN), EVIDENCE("gui.quantumindustries.research.state.evidence", GOLD), DONE("gui.quantumindustries.research.state.done", GREEN);

        final String label;
        final int color;
        State(String label, int color) { this.label = label; this.color = color; }
    }

    private List<Node> nodes = List.of();
    private float zoom, panX, panY;
    private int worldW, worldH;

    ResearchTreeView() { setEra(1); }

    void setEra(int era) {
        List<Node> layout = new ArrayList<>();
        for (int id = 0; id < ResearchCatalog.STUDIES.size(); id++) {
            var study = ResearchCatalog.STUDIES.get(id);
            if (study.era() != era) continue;
            Grid grid = era == 2 ? eraTwoGrid(study.key()) : FOUNDATIONS.get(study.key());
            if (grid == null) grid = new Grid(layout.size() % 4, 20 + layout.size() / 4 * 48);
            layout.add(new Node(id, 8 + grid.column() * 144, grid.y()));
        }
        nodes = List.copyOf(layout);
        worldW = nodes.stream().mapToInt(node -> node.x + NODE_W + 8).max().orElse(1);
        worldH = nodes.stream().mapToInt(node -> node.y + NODE_H + 8).max().orElse(1);
        reset();
    }

    private static Grid eraTwoGrid(String key) {
        int row = ResearchCatalog.eraTwoTrack(key).ordinal();
        var branch = ResearchCatalog.ERA_TWO_BRANCHES.get(row);
        return new Grid(branch.studies().indexOf(key), trackTitleY(row) + TRACK_NODE_OFFSET);
    }

    private static int trackTitleY(int row) {
        return FIRST_TRACK_TITLE_Y + row * TRACK_HEIGHT;
    }

    void reset() {
        zoom = Math.min(1f, Math.min((RIGHT - LEFT - 8f) / worldW, (BOTTOM - TOP - 8f) / worldH));
        panX = (RIGHT - LEFT - worldW * zoom) / 2;
        panY = (BOTTOM - TOP - worldH * zoom) / 2;
    }

    static boolean contains(double x, double y) {
        return x >= LEFT && x < RIGHT && y >= TOP && y < BOTTOM;
    }

    void pan(double dx, double dy) {
        panX += (float) dx;
        panY += (float) dy;
        constrain();
    }

    void zoomAt(double x, double y, double delta) {
        float min = Math.min(0.38f, zoom);
        float next = Math.max(min, Math.min(1.5f, (float) (zoom * Math.pow(1.15, delta))));
        float mouseX = (float) x - LEFT, mouseY = (float) y - TOP;
        panX = mouseX - (mouseX - panX) * next / zoom;
        panY = mouseY - (mouseY - panY) * next / zoom;
        zoom = next;
        constrain();
    }

    private void constrain() {
        panX = Math.max(24 - worldW * zoom, Math.min(RIGHT - LEFT - 24, panX));
        panY = Math.max(24 - worldH * zoom, Math.min(BOTTOM - TOP - 24, panY));
    }

    int hit(double x, double y) {
        if (!contains(x, y)) return -1;
        double wx = (x - LEFT - panX) / zoom, wy = (y - TOP - panY) / zoom;
        for (Node node : nodes) {
            if (wx >= node.x && wx < node.x + NODE_W && wy >= node.y && wy < node.y + NODE_H) return node.id;
        }
        return -1;
    }

    void draw(ResearchTheme theme, GuiGraphicsExtractor g, Font font, State[] states, int selected,
              int hovered, IntFunction<ItemStack> icon, int era) {
        theme.frame(g, LEFT - 1, TOP - 1, RIGHT - LEFT + 2, BOTTOM - TOP + 2, LINE, DARK, DARK);
        if (nodes.isEmpty()) {
            theme.text(g, font, "Nenhuma pesquisa nesta era.", LEFT + 10, TOP + 12, MUTED, false);
            return;
        }
        g.enableScissor(LEFT, TOP, RIGHT, BOTTOM);
        g.pose().pushMatrix();
        try {
            g.pose().translate(LEFT + panX, TOP + panY).scale(zoom);
            if (era == 1) {
                int[] rows = {7, 62, 115};
                for (int i = 0; i < rows.length; i++) {
                    theme.text(g, font, ResearchCatalog.ERA_ONE_BRANCHES.get(i).title(), 8, rows[i], MUTED, false);
                }
            }
            for (Node node : nodes) {
                for (String dependency : ResearchCatalog.STUDIES.get(node.id).prerequisites()) {
                    for (Node source : nodes) {
                        if (ResearchCatalog.STUDIES.get(source.id).key().equals(dependency)) edge(theme, g, source, node, states[source.id] == State.DONE);
                    }
                }
            }
            if (era == 2) {
                for (int row = 0; row < ResearchCatalog.ERA_TWO_BRANCHES.size(); row++) {
                    var branch = ResearchCatalog.ERA_TWO_BRANCHES.get(row);
                    theme.text(g, font, Component.translatable(branch.title()).getString(), 8, trackTitleY(row), CYAN, true);
                }
            }
            for (Node node : nodes) {
                State state = states[node.id];
                boolean active = state != State.HIDDEN && (selected == node.id || hovered == node.id);
                theme.frame(g, node.x, node.y, NODE_W, NODE_H, active ? CYAN : state.color,
                        state == State.HIDDEN ? 0xFF060A10 : PANEL, DARK);
                if (state == State.HIDDEN) {
                    theme.lock(g, node.x + 54, node.y + 10);
                    continue;
                }
                if (state == State.BLOCKED) {
                    theme.lock(g, node.x + 7, node.y + 10);
                } else {
                    g.fakeItem(icon.apply(node.id), node.x + 5, node.y + 8);
                }
                String name = Component.translatable(ResearchCatalog.STUDIES.get(node.id).name()).getString();
                theme.text(g, font, font.plainSubstrByWidth(name, 92), node.x + 24, node.y + 6, TEXT, false);
                theme.text(g, font, Component.translatable(state.label).getString(), node.x + 24, node.y + 19, state.color, false);
            }
        } finally {
            g.pose().popMatrix();
            g.disableScissor();
        }
    }

    private static void edge(ResearchTheme theme, GuiGraphicsExtractor g, Node from, Node to, boolean known) {
        int a = from.x + NODE_W, b = to.x, mid = (a + b) / 2;
        if (to.x <= from.x) {
            a = from.x;
            mid = Math.min(from.x, to.x) - 4;
        }
        int y1 = from.y + NODE_H / 2, y2 = to.y + NODE_H / 2;
        int color = known ? GREEN : LINE;
        theme.fill(g, a, y1, mid + 2, y1 + 2, color);
        theme.fill(g, mid, Math.min(y1, y2), mid + 2, Math.max(y1, y2) + 2, color);
        theme.fill(g, mid, y2, b, y2 + 2, color);
    }
}
