package br.com.quantumindustries.client.engineering;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.ResearchTheme;
import br.com.quantumindustries.assay.AssayCatalog;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.engineering.EngineeringCatalog;
import br.com.quantumindustries.engineering.EngineeringMenu;
import br.com.quantumindustries.engineering.EngineeringTopology;
import br.com.quantumindustries.engineering.EngineeringProtocol.Action;
import br.com.quantumindustries.engineering.EngineeringProtocol.Reply;
import br.com.quantumindustries.engineering.EngineeringProtocol.Request;
import br.com.quantumindustries.engineering.IndustrialProject;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import br.com.quantumindustries.client.codex.CodexTheme;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class EngineeringScreen extends AbstractContainerScreen<EngineeringMenu> {
    private static final String KEY = "gui.quantumindustries.engineering.";
    private static final UUID NONE = new UUID(0, 0);
    private static final int LEFT = 88;
    private static final int RIGHT = 104;
    private static final int TAB_HEIGHT = 18;
    private static final ResearchTheme NOTEBOOK = new ResearchTheme(true);
    private static final int WOOD = 0xFF65452F;
    private static final String[] WORKSPACE_TABS = {"tab_projects", "tab_map", "tab_materials", "tab_documents"};
    private static final List<AssayCatalog.Material> ASSAY_MATERIALS = List.of(AssayCatalog.Material.values());
    private static final List<Technology> TECHNOLOGIES = List.of(
            new Technology("wheel", ModBlocks.PRIMITIVE_WATER_WHEEL, "hydraulic_power", List.of(1, 2)),
            new Technology("shaft", ModBlocks.MECHANICAL_SHAFT_BLOCK, "mechanical_transmission", List.of(0, 2)),
            new Technology("dynamo", ModBlocks.MANUAL_DYNAMO, "manual_dynamo_design", List.of(1, 3)),
            new Technology("cable", ModBlocks.COPPER_BUSBAR, "energy_transport", List.of(2, 4, 5)),
            new Technology("storage", ModBlocks.LEAD_ACID_ACCUMULATOR, "electrical_power", List.of(3, 5)),
            new Technology("saw", ModBlocks.ELECTRIC_SAWMILL, "electric_sawmill", List.of(3, 4)));

    private record Technology(String id, java.util.function.Supplier<? extends net.minecraft.world.level.block.Block> block,
            String chapter, List<Integer> links) {
        ItemStack icon() { return block.get().asItem().getDefaultInstance(); }
    }
    private final Inventory inventory;
    private Reply seen;
    private EditBox query;
    private EditBox name;
    private List<CatalogEntry> catalog;
    private List<CatalogEntry> filtered = List.of();
    private int panelWidth;
    private int panelHeight;
    private int offset;
    private int projectOffset;
    private int materialsOffset;
    private int layer;
    private int view;
    private int size = 21;
    private int panU;
    private int panV;
    private boolean requested;
    private boolean adding;
    private boolean cameraDrag;
    private int pointerX, pointerY;
    private int workspaceTab;
    private int technologyIndex;
    private int technologyLinksY;
    private int materialIndex;
    private int materialOffset;
    private boolean waiting;
    private int waitingTicks;
    private String confirm = "";
    private Identifier placing;
    private BlockPos selected;
    private Action transfer;
    private double dragX;
    private double dragY;
    private List<EngineeringScene.Cell> scene = List.of();
    private net.minecraft.world.phys.Vec3 focus = net.minecraft.world.phys.Vec3.ZERO;
    private float yaw = -28;
    private float pitch = 26;
    private java.util.Map<Item, Integer> materials = java.util.Map.of();
    private int unavailable;
    private int shaftWarnings;
    private int stock = 8;
    private boolean continuous;
    private Identifier feedItem = Identifier.fromNamespaceAndPath("minecraft", "oak_log");
    private List<EngineeringTopology.Edge> topology = List.of();
    private int overlay;
    private static final String[] SIM_BUTTONS = {"config", "run", "step", "reset", "water", "end", "stock", "feed"};

    public EngineeringScreen(EngineeringMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.inventory = inventory;
    }

    @Override protected void init() {
        panelWidth = Math.min(width - 10, 640);
        panelHeight = Math.min(height - 10, 440);
        super.init();
        leftPos = (width - panelWidth) / 2;
        topPos = (height - panelHeight) / 2 + TAB_HEIGHT;
        panelHeight -= TAB_HEIGHT;
        catalog = BuiltInRegistries.BLOCK.keySet().stream().map(id -> {
            var block = BuiltInRegistries.BLOCK.getValue(id);
            return EngineeringCatalog.canPlace(block.defaultBlockState())
                    ? new CatalogEntry(id, EngineeringCatalog.icon(block.defaultBlockState()).getDefaultInstance()) : null;
        }).filter(java.util.Objects::nonNull).sorted(java.util.Comparator.comparing(e ->
                e.stack().getHoverName().getString().toLowerCase(Locale.ROOT))).toList();
        query = new EditBox(font, leftPos + 4, topPos + 77, LEFT - 9, 16, label("search"));
        query.setMaxLength(48);
        query.setHint(label("search"));
        query.setResponder(value -> {
            String needle = value.strip().toLowerCase(Locale.ROOT);
            filtered = catalog.stream().filter(entry -> entry.searchKey().contains(needle)).toList();
            offset = 0;
        });
        name = new EditBox(font, leftPos + 4, topPos + 24, Math.min(130, panelWidth - 202), 16, label("name"));
        name.setHint(label("name"));
        name.setMaxLength(IndustrialProject.MAX_NAME);
        if (menu.tierOne()) {
            for (var field : List.of(name, query)) {
                field.setBordered(false);
                field.setX(field.getX() + 4);
                field.setY(field.getY() + 4);
                field.setWidth(field.getWidth() - 8);
                field.setTextColor(NOTEBOOK.ink(ResearchTheme.TEXT));
            }
        } else {
            name.setTextColor(CodexTheme.TEXT);
            query.setTextColor(CodexTheme.TEXT);
        }
        addRenderableWidget(name);
        addRenderableWidget(query);
        filtered = catalog;
    }

    @Override protected void containerTick() {
        if (waiting && ++waitingTicks > 40) {
            waiting = false;
            if (seen == null) requested = false;
        }
        if (!requested) {
            requested = true;
            send(Action.LIST, NONE, BlockPos.ZERO, BlockPos.ZERO, "");
        }
        sync();
    }

    private void sync() {
        if (seen == menu.reply()) return;
        UUID old = project() == null ? NONE : project().id();
        seen = menu.reply();
        waiting = false;
        scene = project() == null ? List.of() : project().elements().stream().flatMap(element ->
                EngineeringCatalog.resolve(element).stream().map(state -> new EngineeringScene.Cell(element.position(), state))).toList();
        var totals = new LinkedHashMap<Item, Integer>();
        for (var cell : scene) totals.merge(EngineeringCatalog.icon(cell.block()), 1, Integer::sum);
        materials = java.util.Collections.unmodifiableMap(totals);
        unavailable = project() == null ? 0 : project().elements().size() - scene.size();
        shaftWarnings = project() == null ? 0 : EngineeringTopology.misalignedShafts(project());
        topology = project() == null ? List.of() : EngineeringTopology.diagram(project());
        if (project() != null) {
            layer = Math.clamp(layer, 0, (view == 3 ? project().dimensions().getY() : layers(project())) - 1);
            panU = Math.clamp(panU, 0, axisU(project()) - 1);
            panV = Math.clamp(panV, 0, axisV(project()) - 1);
            if (selected != null && !project().contains(selected)) selected = null;
        }
        if (project() != null && !project().id().equals(old)) {
            name.setValue(project().name());
            stock = 8;
            continuous = Boolean.parseBoolean(project().environment().get("test_feed_continuous"));
            feedItem = Identifier.fromNamespaceAndPath("minecraft", "oak_log");
            if (!project().resources().isEmpty()) {
                var input = project().resources().entrySet().iterator().next();
                feedItem = input.getKey();
                stock = Math.clamp(input.getValue(), 0, 64);
            }
            selected = null;
            placing = null;
            view = menu.tierOne() ? 0 : 3;
            layer = panU = panV = materialsOffset = 0;
            centerScene();
        }
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
        int x = leftPos, y = topPos, w = panelWidth, h = panelHeight;
        pointerX = mx;
        pointerY = my;
        drawWorkspaceTabs(g);
        if (workspaceTab != 0) {
            drawReference(g);
            return;
        }
        if (menu.tierOne()) {
            panel(g, x, y, w, h, WOOD);
            NOTEBOOK.frame(g, x + 2, y + 1, w - 4, 43, ResearchTheme.LINE, ResearchTheme.PANEL, ResearchTheme.DARK);
            panel(g, x + 11, y + 7, 4, 4, NOTEBOOK.ink(ResearchTheme.GOLD));
            panel(g, x + 6, y + 11, 4, 4, NOTEBOOK.ink(ResearchTheme.CYAN));
            panel(g, x + 11, y + 15, 4, 4, NOTEBOOK.ink(ResearchTheme.CYAN));
            draw(g, label("tier1").copy().withStyle(net.minecraft.ChatFormatting.BOLD), x + 21, y + 9,
                    referenceText(), Math.max(0, w - (project() == null ? 27 : 151)));
        } else {
            g.fillGradient(x, y, x + w, y + h, CodexTheme.BG_TOP, CodexTheme.BG_BOTTOM);
            panel(g, x, y, w, 45, CodexTheme.HEADER_BG);
            panel(g, x, y + 44, w, 1, CodexTheme.CYAN_LINE);
            panel(g, x + w / 4, y + 44, w / 2, 1, CodexTheme.CYAN_SOFT);
            CodexTheme.drawLogoQ(g, x + 5, y + 4, 15);
            String title = font.plainSubstrByWidth(label("tier2").getString(), Math.max(0, w - 156));
            CodexTheme.drawScaledBoldText(g, font, title, x + 25, y + 8, 1, CodexTheme.TEXT);
        }
        header(g);
        if (project() != null) {
            var dimensions = project().dimensions();
            button(g, x + w - 128, y + 4, 42, Component.literal("−"), editable());
            draw(g, Component.literal(dimensions.getX() + "×" + dimensions.getZ()), x + w - 82, y + 8, referenceText(), 32);
            button(g, x + w - 46, y + 4, 42, Component.literal("+"), editable());
            if (inside(mx, my, x + w - 128, y + 4, 42, 15)) {
                g.setComponentTooltipForNextFrame(font, List.of(label("grid_less")), mx, my);
            } else if (inside(mx, my, x + w - 46, y + 4, 42, 15)) {
                g.setComponentTooltipForNextFrame(font, List.of(label("grid_more")), mx, my);
            }
        }
        query.visible = adding;
        if (menu.tierOne()) {
            referencePanel(g, x + 3, y + 66, LEFT - 6, h - 86);
            referencePanel(g, x + w - RIGHT + 3, y + 66, RIGHT - 6, h - 86);
            NOTEBOOK.binding(g, x, y + 84, y + h - 24);
            referencePanel(g, x + 2, y + h - 18, w - 4, 16);
        } else {
            CodexTheme.drawPanel(g, x + 2, y + 66, LEFT - 5, h - 86);
            CodexTheme.drawPanel(g, x + w - RIGHT + 2, y + 66, RIGHT - 5, h - 86);
            panel(g, x, y + h - 18, w, 18, CodexTheme.FOOTER_BG);
            panel(g, x, y + h - 18, w, 1, CodexTheme.CYAN_LINE);
        }
        button(g, x + 4, y + 48, LEFT - 8, label(adding ? "projects" : "add"), true);
        if (adding) drawCatalog(g, mx, my); else drawProjects(g);
        drawMaterials(g);
        drawGrid(g, mx, my);
        if (!menu.tierOne() && project() != null) drawSimulation(g, mx, my);
        drawField(g, name, mx, my, partial);
        if (query.visible) drawField(g, query, mx, my, partial);
        String status = seen != null && !seen.error().isEmpty() ? "error." + seen.error()
                : !confirm.isEmpty() ? "confirm" : waiting ? "loading" : transfer != null ? "target" : "controls";
        Component message = status.startsWith("error.")
                ? Component.translatable("commands.quantumindustries.engineering." + status) : label(status);
        int statusColor = menu.tierOne() ? NOTEBOOK.ink(status.startsWith("error.") ? ResearchTheme.GOLD : ResearchTheme.MUTED) : status.startsWith("error.") ? CodexTheme.AMBER : CodexTheme.SUBTEXT;
        draw(g, message, x + 5, y + h - 14, statusColor, w - 10);
    }

    private void drawWorkspaceTabs(GuiGraphicsExtractor g) {
        int step = panelWidth / WORKSPACE_TABS.length;
        int y = topPos - TAB_HEIGHT;
        panel(g, leftPos, y, panelWidth, TAB_HEIGHT, menu.tierOne() ? WOOD : CodexTheme.HEADER_BG);
        for (int i = 0; i < WORKSPACE_TABS.length; i++) {
            button(g, leftPos + i * step + 1, y + 1, step - 2, label(WORKSPACE_TABS[i]), workspaceTab == i, true);
        }
    }

    private int referenceListWidth() { return Math.min(142, panelWidth / 3); }
    private int referenceRows() { return Math.max(1, (panelHeight - 30) / 19); }
    private int detailX() { return leftPos + referenceListWidth() + 10; }

    private void drawReference(GuiGraphicsExtractor g) {
        int x = leftPos, y = topPos, w = panelWidth, h = panelHeight;
        panel(g, x, y, w, h, menu.tierOne() ? WOOD : CodexTheme.BG_BOTTOM);
        if (workspaceTab == 3) {
            drawDocuments(g);
            return;
        }
        referencePanel(g, x + 2, y + 3, referenceListWidth(), h - 6);
        referencePanel(g, detailX() - 4, y + 3, w - referenceListWidth() - 8, h - 6);
        int first = workspaceTab == 1 ? 0 : materialOffset;
        int count = workspaceTab == 1 ? TECHNOLOGIES.size() : ASSAY_MATERIALS.size();
        for (int index = first; index < Math.min(first + referenceRows(), count); index++) {
            ItemStack icon = workspaceTab == 1 ? TECHNOLOGIES.get(index).icon() : ASSAY_MATERIALS.get(index).sample();
            int rowY = y + 9 + (index - first) * 19;
            boolean active = index == (workspaceTab == 1 ? technologyIndex : materialIndex);
            Component caption = workspaceTab == 1 ? label("tech_short." + TECHNOLOGIES.get(index).id())
                    : icon.getHoverName();
            button(g, x + 23, rowY, referenceListWidth() - 25, caption, active, true);
            g.item(icon, x + 5, rowY);
            if (inside(pointerX, pointerY, x + 4, rowY, referenceListWidth() - 3, 17)) {
                g.setComponentTooltipForNextFrame(font, List.of(icon.getHoverName()), pointerX, pointerY);
            }
        }
        if (workspaceTab == 1) drawTechnology(g); else drawObservations(g);
    }

    private void drawTechnology(GuiGraphicsExtractor g) {
        var technology = TECHNOLOGIES.get(technologyIndex);
        int x = detailX(), y = topPos + 10, width = leftPos + panelWidth - x - 10;
        g.item(technology.icon(), x, y - 3);
        draw(g, technology.icon().getHoverName(), x + 20, y, referenceText(), width - 20);
        y = wrapReference(g, label("tech." + technology.id()), x, y + 20, width, topPos + panelHeight - 127);
        draw(g, label("tech_links"), x, y + 8, referenceText(), width);
        technologyLinksY = y + 20;
        for (int i = 0; i < technology.links().size(); i++) {
            var related = TECHNOLOGIES.get(technology.links().get(i));
            button(g, x, technologyLinksY + 17 * i, width, related.icon().getHoverName(), true);
        }
        int tools = topPos + panelHeight - 55;
        button(g, x, tools, width, label("tech_recipe"), true);
        button(g, x, tools + 17, width, label("tech_codex"), true);
        button(g, x, tools + 34, width, label("tech_place"), editable()
                && EngineeringCatalog.canPlace(technology.block().get().defaultBlockState()));
    }

    private void drawObservations(GuiGraphicsExtractor g) {
        var material = ASSAY_MATERIALS.get(materialIndex);
        int x = detailX(), y = topPos + 10, width = leftPos + panelWidth - x - 10;
        draw(g, Component.translatable(material.translationKey()), x, y, referenceText(), width);
        for (var method : AssayCatalog.Method.values()) {
            y += 8;
            if (y + 16 >= topPos + panelHeight - 28) break;
            draw(g, Component.translatable(method.translationKey()), x, y + 4, referenceText(), width);
            var observation = menu.hasObservation(material, method)
                    ? Component.translatable(material.observationKey(method)) : label("material_pending");
            y = wrapReference(g, observation, x, y + 16, width, topPos + panelHeight - 36);
        }
        button(g, x, topPos + panelHeight - 23, width, label("material_assay"), true);
    }

    private List<ItemStack> documents() {
        return java.util.stream.IntStream.range(0, inventory.getContainerSize()).mapToObj(inventory::getItem)
                .filter(stack -> stack.is(ModItems.ENGINEERING_BLUEPRINT.get()) || stack.is(ModItems.RESEARCH_DATA.get())
                        || stack.is(ModItems.EMPIRICAL_FIELD_NOTES.get())).toList();
    }

    private void drawDocuments(GuiGraphicsExtractor g) {
        int x = leftPos + 8, y = topPos + 11, width = panelWidth - 16;
        referencePanel(g, leftPos + 2, topPos + 3, panelWidth - 4, panelHeight - 6);
        draw(g, label("documents_inventory"), x, y, referenceText(), width);
        var stacks = documents();
        int cols = Math.max(1, (width - 4) / 20);
        for (int i = 0; i < stacks.size(); i++) {
            int cx = x + i % cols * 20, cy = y + 16 + i / cols * 20;
            var stack = stacks.get(i);
            g.item(stack, cx, cy);
            if (inside(pointerX, pointerY, cx, cy, 18, 18)) {
                g.setComponentTooltipForNextFrame(font, getTooltipFromItem(minecraft, stack), pointerX, pointerY);
            }
        }
        int helpY = y + 20 + ((stacks.size() + cols - 1) / cols) * 20;
        wrapReference(g, label("documents_help"), x, helpY, width, topPos + panelHeight - 28);
        button(g, x, topPos + panelHeight - 23, Math.min(190, width), label("documents_archive"), true);
    }

    private void referencePanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (menu.tierOne()) NOTEBOOK.frame(g, x, y, w, h, ResearchTheme.LINE, ResearchTheme.PANEL, ResearchTheme.DARK);
        else CodexTheme.drawPanel(g, x, y, w, h);
    }

    private void drawField(GuiGraphicsExtractor g, EditBox field, int mx, int my, float partial) {
        if (menu.tierOne()) NOTEBOOK.frame(g, field.getX() - 4, field.getY() - 4, field.getWidth() + 8, 16,
                field.isFocused() ? ResearchTheme.CYAN : ResearchTheme.LINE, 0xFF145368, ResearchTheme.PANEL);
        field.extractRenderState(g, mx, my, partial);
    }

    private int referenceText() { return menu.tierOne() ? NOTEBOOK.ink(ResearchTheme.TEXT) : CodexTheme.TEXT; }

    private int wrapReference(GuiGraphicsExtractor g, Component message, int x, int y, int w, int bottom) {
        for (var line : font.split(message, Math.max(1, w))) {
            if (y + 9 > bottom) break;
            g.text(font, line, x, y, referenceText(), false);
            y += 11;
        }
        return y;
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int x, int y) {}

    private void header(GuiGraphicsExtractor g) {
        String[] names = {"new", "rename", "copy", "delete", "export"};
        for (int i = 0; i < names.length; i++) {
            button(g, leftPos + panelWidth - 196 + 39 * i, topPos + 24, 37, label(names[i]),
                    i == 0 || project() != null && (i == 2 || editable()));
        }
        int x = leftPos + LEFT, y = topPos + 48;
        String[] views = menu.tierOne() ? new String[]{"top", "front", "side"}
                : new String[]{"top", "front", "side", "scene"};
        for (int i = 0; i < views.length; i++) button(g, x + 36 * i, y, 34, label(views[i]), view == i, true);
        int start = viewButtons();
        button(g, x + start, y, 16, Component.literal("-"), true);
        button(g, x + start + 18, y, 16, Component.literal("+"), true);
        draw(g, Component.literal(Integer.toString(layer + 1)), x + start + 39, y + 4, referenceText(), 15);
        if (!menu.tierOne()) button(g, x + start + 57, y, 34, label("center"), view == 3);
    }

    private void drawProjects(GuiGraphicsExtractor g) {
        if (seen == null) return;
        int rows = Math.max(1, (panelHeight - 89) / 18);
        for (int i = 0; i < rows && projectOffset + i < seen.projects().size(); i++) {
            var summary = seen.projects().get(projectOffset + i);
            button(g, leftPos + 4, topPos + 69 + i * 18, LEFT - 8,
                    Component.literal((summary.editable() ? "" : "• ") + summary.name()),
                    project() != null && summary.id().equals(project().id()), true);
        }
    }

    private void drawCatalog(GuiGraphicsExtractor g, int mx, int my) {
        int cap = catalogCapacity();
        for (int i = 0; i < cap && offset + i < filtered.size(); i++) {
            var item = filtered.get(offset + i);
            int x = leftPos + 5 + (i % 4) * 19, y = topPos + 97 + (i / 4) * 19;
            boolean selected = item.id().equals(placing);
            if (menu.tierOne()) NOTEBOOK.frame(g, x, y, 18, 18,
                    selected ? ResearchTheme.CYAN : ResearchTheme.LINE, ResearchTheme.PANEL, ResearchTheme.DARK);
            else CodexTheme.drawTab(g, x, y, 18, 18, selected, inside(mx, my, x, y, 18, 18));
            g.item(item.stack(), x + 1, y + 1);
            if (inside(mx, my, x, y, 18, 18)) {
                g.setComponentTooltipForNextFrame(font,
                        List.of(item.stack().getHoverName(), Component.literal(item.id().toString())), mx, my);
            }
        }
    }

    private void drawGrid(GuiGraphicsExtractor g, int mx, int my) {
        int x = gridX(), y = gridY(), w = gridWidth(), h = gridHeight();
        referencePanel(g, x, y, w, h);
        var p = project();
        if (p == null) {
            draw(g, label("pick_project"), x + 8, y + 8, menu.tierOne() ? 0xFF443725 : CodexTheme.SUBTEXT, w - 16);
            return;
        }
        if (view == 3) {
            drawScene(g, mx, my);
            drawTools(g, mx, my);
            return;
        }
        g.enableScissor(x, y, x + w, y + h);
        for (int u = panU; u < axisU(p) && cellX(u) < x + w; u++) {
            for (int v = panV; v < axisV(p) && cellY(v) < y + h; v++) {
                int a = cellX(u), b = cellY(v);
                panel(g, a, b, size - 1, size - 1, menu.tierOne() ? 0x27957C5A : CodexTheme.CYAN_TRACE);
            }
        }
        for (var e : p.elements()) {
            BlockPos cell = e.position();
            if (slice(cell) != layer || u(cell) < panU || v(cell) < panV) continue;
            int a = cellX(u(cell)), b = cellY(v(cell));
            if (a >= x + w || b >= y + h) continue;
            int color = menu.tierOne() ? (cell.equals(selected) ? 0xFFBC9268 : 0xFFCBB68D)
                    : (cell.equals(selected) ? CodexTheme.CYAN_LINE : 0xFF183748);
            panel(g, a, b, size - 1, size - 1, color);
            var state = EngineeringCatalog.resolve(e);
            if (state.isPresent()) {
                var stack = EngineeringCatalog.icon(state.get()).getDefaultInstance();
                g.item(stack, a + (size - 16) / 2, b + (size - 16) / 2);
                if (inside(mx, my, a, b, size, size)) {
                    g.setComponentTooltipForNextFrame(font, List.of(stack.getHoverName(),
                            Component.literal(e.position().toShortString()), Component.literal(e.state().toString())), mx, my);
                }
            } else draw(g, Component.literal("?"), a + 4, b + 4, 0xFFFFFFFF, size - 4);
        }
        drawTopology(g, false);
        var cursor = cursor(mx, my);
        if (cursor != null && editable() && (placing != null || transfer != null)) {
            int a = cellX(u(cursor)), b = cellY(v(cursor));
            panel(g, a, b, size - 1, size - 1, element(cursor) == null ? 0x885C9B50 : 0x88BA5340);
            var block = placing == null ? null : BuiltInRegistries.BLOCK.getValue(placing);
            if (block != null && element(cursor) == null) g.item(EngineeringCatalog.icon(block.defaultBlockState()).getDefaultInstance(), a + 1, b + 1);
        }
        g.disableScissor();
        drawTools(g, mx, my);
    }

    private void drawTools(GuiGraphicsExtractor g, int mx, int my) {
        int x = gridX(), y = gridY(), w = gridWidth(), h = gridHeight();
        String[] actions = {"remove", "rotate", "move", "duplicate", "undo", "redo", "clear"};
        int step = Math.max(12, w / actions.length);
        for (int i = 0; i < actions.length; i++) {
            int ax = x + i * step, ay = y + h + 2;
            boolean fluidTool = i == 1 && selected != null && element(selected) != null
                    && EngineeringCatalog.resolve(element(selected)).filter(EngineeringCatalog::liquid).isPresent();
            String actionName = fluidTool ? "liquid_mode" : actions[i];
            button(g, ax, ay, step - 2, label(actionName + ".short"), editable());
            if (inside(mx, my, ax, ay, step - 2, 15)) {
                g.setTooltipForNextFrame(label(actionName), mx, my);
            }
        }
    }

    private void drawMaterials(GuiGraphicsExtractor g) {
        int x = leftPos + panelWidth - RIGHT + 6, y = topPos + 72;
        button(g, x - 2, topPos + 48, RIGHT - 10, label("overlay." + overlay), overlay != 0);
        var cable = selectedCable();
        if (cable != null) {
            drawProperties(g, x, y, cable);
            return;
        }
        draw(g, label("materials"), x, y, (menu.tierOne() ? NOTEBOOK.ink(ResearchTheme.CYAN) : CodexTheme.CYAN), RIGHT - 12);
        var p = project();
        if (p == null) return;
        int i = 0, shown = 0;
        for (var entry : materials.entrySet()) {
            if (i++ < materialsOffset) continue;
            if (shown++ >= Math.max(1, (panelHeight - 121) / 22)) break;
            y += 22;
            var stack = entry.getKey().getDefaultInstance();
            g.item(stack, x, y - 3);
            draw(g, stack.getHoverName(), x + 18, y - 2, referenceText(), RIGHT - 31);
            int need = entry.getValue(), have = inventory.countItem(entry.getKey());
            draw(g, Component.literal(have + " / " + need), x + 18, y + 8, menu.tierOne() ? NOTEBOOK.ink(have >= need ? ResearchTheme.GREEN : ResearchTheme.GOLD)
                    : (have >= need ? 0xFF91D69C : 0xFFF2B37F),
                    RIGHT - 31);
        }
        Component result = unavailable > 0 ? Component.translatable(KEY + "missing", unavailable)
                : shaftWarnings > 0 ? Component.translatable(KEY + "misaligned", shaftWarnings) : label("physical_unknown");
        draw(g, result, x, topPos + panelHeight - 36, menu.tierOne() ? NOTEBOOK.ink(ResearchTheme.GOLD) : 0xFFE6B573, RIGHT - 12);
    }

    private net.minecraft.world.level.block.state.BlockState selectedCable() {
        var p = project();
        if (p == null || selected == null) return null;
        var cell = element(selected);
        return cell == null ? null : EngineeringCatalog.resolve(cell).filter(EngineeringTopology::isCable).orElse(null);
    }

    private void drawProperties(GuiGraphicsExtractor g, int x, int y, net.minecraft.world.level.block.state.BlockState cable) {
        draw(g, label("ports"), x, y, (menu.tierOne() ? NOTEBOOK.ink(ResearchTheme.CYAN) : CodexTheme.CYAN), RIGHT - 12);
        draw(g, Component.literal(selected.toShortString()), x, y + 12, referenceText(), RIGHT - 12);
        if (cable.is(br.com.quantumindustries.core.ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get())) {
            button(g, x, topPos + 97, RIGHT - 12, label(cable.getValue(
                    br.com.quantumindustries.block.IndustrialCircuitSwitchBlock.CLOSED) ? "switch_closed" : "switch_open"), editable());
            return;
        }
        for (var direction : net.minecraft.core.Direction.values()) {
            int row = direction.ordinal();
            int px = x + (row % 2) * 45;
            int py = topPos + 97 + (row / 2) * 30;
            draw(g, Component.translatable(KEY + "direction." + direction.getSerializedName()), px, py, referenceText(), 44);
            var mode = EngineeringTopology.mode(cable, element(selected).ports(), direction);
            button(g, px, py + 10, 43, label("port." + mode.name().toLowerCase(Locale.ROOT)), editable());
        }
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (workspaceTab != 0 && event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            workspaceTab = 0;
            return true;
        }
        if (getFocused() instanceof EditBox field && field.visible
                && minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(event))) {
            field.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0 && inside(mx, my, leftPos, topPos - TAB_HEIGHT, panelWidth, TAB_HEIGHT)) {
            workspaceTab = Math.min(WORKSPACE_TABS.length - 1, (mx - leftPos) / (panelWidth / WORKSPACE_TABS.length));
            setFocused(null);
            return true;
        }
        if (workspaceTab != 0) {
            if (event.button() == 0) clickReference(mx, my);
            return true;
        }
        if (event.button() == 2 && inside(mx, my, gridX(), gridY(), gridWidth(), gridHeight())) {
            dragX = dragY = 0;
            return true;
        }
        sync();
        if (event.button() == 0) {
            if (name.isMouseOver(mx, my)) {
                setFocused(name);
                return name.mouseClicked(event, doubleClick);
            }
            if (query.visible && query.isMouseOver(mx, my)) {
                setFocused(query);
                return query.mouseClicked(event, doubleClick);
            }
            setFocused(null);
        }
        if (event.button() != 0) {
            if (event.button() == 1 && inside(mx, my, gridX(), gridY(), gridWidth(), gridHeight())) {
                placing = null;
                transfer = null;
                selected = null;
                return true;
            }
            return false;
        }
        int x = mx - leftPos, y = my - topPos;
        if (x < 0 || y < 0 || x >= panelWidth || y >= panelHeight) return false;
        var p = project();
        if (p != null && y >= 4 && y < 19 && x >= panelWidth - 128) {
            int delta = x < panelWidth - 86 ? -4 : x >= panelWidth - 46 && x < panelWidth - 4 ? 4 : 0;
            var old = p.dimensions();
            var size = new BlockPos(Math.clamp(old.getX() + delta, 1, IndustrialProject.MAX_SIDE),
                    old.getY(), Math.clamp(old.getZ() + delta, 1, IndustrialProject.MAX_SIDE));
            if (editable() && !size.equals(old)) send(Action.RESIZE, p.id(), BlockPos.ZERO, size, "");
            return true;
        }
        if (y >= 24 && y < 40 && x >= panelWidth - 196) {
            int button = (x - panelWidth + 196) / 39;
            String value = name.getValue();
            if (button == 0) send(Action.NEW, NONE, BlockPos.ZERO, new BlockPos(16, 8, 16),
                    value.isBlank() ? label("default_name").getString() : value);
            if (p != null) {
                if (button == 1 && editable()) send(Action.RENAME, p.id(), BlockPos.ZERO, BlockPos.ZERO, value);
                if (button == 2) send(Action.COPY, p.id(), BlockPos.ZERO, BlockPos.ZERO, value);
                if (button == 3 && editable()) confirm(Action.DELETE);
                if (button == 4 && editable()) send(Action.EXPORT, p.id(), BlockPos.ZERO, BlockPos.ZERO, "");
            }
            return true;
        }
        if (y >= 48 && y < 64) {
            if (x >= panelWidth - RIGHT) overlay = (overlay + 1) % 4;
            else if (x < LEFT) {
                adding = !adding;
                query.visible = adding;
                setFocused(adding ? query : null);
            }
            else {
                int dx = x - LEFT;
                if (dx < 0) return true;
                int buttons = viewButtons();
                if (dx < buttons - 2) {
                    view = dx / 36;
                    if (view != 3) size = Math.clamp(size, 18, 32);
                    layer = panU = panV = 0;
                } else if (p != null && dx < buttons + 35) {
                    layer = Math.clamp(layer + (dx < buttons + 17 ? -1 : 1), 0, layers(p) - 1);
                } else if (view == 3 && dx >= buttons + 57 && dx < buttons + 91) {
                    if (selected == null) centerScene();
                    else focus = selected.getCenter();
                }
            }
            return true;
        }
        if (x < LEFT && y >= 69) {
            if (adding) {
                int row = (y - 97) / 19;
                int col = (x - 5) / 19;
                int slot = offset + row * 4 + col;
                if (editable() && y >= 97 && x >= 5 && col < 4 && row * 4 + col < catalogCapacity()
                        && slot >= 0 && slot < filtered.size()) {
                    placing = filtered.get(slot).id();
                    transfer = null;
                }
            } else if (seen != null) {
                int idx = projectOffset + (y - 69) / 18;
                if (idx < seen.projects().size()) send(Action.OPEN, seen.projects().get(idx).id(),
                        BlockPos.ZERO, BlockPos.ZERO, "");
            }
            return true;
        }
        if (p == null) return false;
        if (x >= panelWidth - RIGHT && y >= 88 && y < panelHeight - 36) {
            var cable = selectedCable();
            if (cable != null) {
                if (!editable()) return true;
                if (cable.is(br.com.quantumindustries.core.ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get())) {
                    if (y >= 97 && y < 112) send(Action.SWITCH, p.id(), selected, selected, "");
                } else {
                    int col = (x - (panelWidth - RIGHT + 6)) / 45;
                    int row = (y - 97) / 30;
                    if (y >= 97 && row >= 0 && row < 3 && col >= 0 && col < 2) {
                        var direction = net.minecraft.core.Direction.values()[row * 2 + col];
                        send(Action.PORT, p.id(), selected, selected, direction.getSerializedName());
                    }
                }
                return true;
            }
            int index = materialsOffset + (y - 88) / 22;
            if (index < materials.size()) {
                var item = java.util.List.copyOf(materials.keySet()).get(index);
                return br.com.quantumindustries.client.codex.CodexJeiBridge.showRecipe(item.getDefaultInstance());
            }
        }
        if (view == 3 && inside(mx, my, gridX(), gridY() + gridHeight() - 14, gridWidth(), 14)
                && menu.simulationReply() != null && menu.simulationReply().telemetry() != null) {
            var cell = menu.simulationReply().telemetry().diagnosticCell();
            if (cell != null) {
                selected = cell;
                focus = cell.getCenter();
                return true;
            }
        }
        var cursor = cursor(mx, my);
        if (cursor == null && inside(mx, my, gridX(), gridY(), gridWidth(), gridHeight())
                && (view != 3 || scenePlaneCell(mx, my) == null)) {
            cameraDrag = true;
            setDragging(true);
            dragX = dragY = 0;
            return true;
        }
        if (cursor != null) {
            if (placing != null && editable()) send(Action.PLACE, p.id(), BlockPos.ZERO, cursor, placing.toString());
            else if (transfer != null && selected != null && editable()) {
                send(transfer, p.id(), selected, cursor, "");
                transfer = null;
            } else selected = cursor;
            return true;
        }
        int simStep = Math.max(12, gridWidth() / SIM_BUTTONS.length);
        if (!menu.tierOne() && inside(mx, my, gridX(), gridY() + gridHeight() + 19, simStep * SIM_BUTTONS.length, 15)) {
            simulationClick((mx - gridX()) / simStep, p);
            return true;
        }
        int step = Math.max(12, gridWidth() / 7), toolbar = gridY() + gridHeight() + 2;
        if (editable() && inside(mx, my, gridX(), toolbar, step * 7, 15)) {
            int action = (mx - gridX()) / step;
            if (action == 6) confirm(Action.CLEAR);
            if (action == 4 || action == 5) send(action == 4 ? Action.UNDO : Action.REDO, p.id(),
                    BlockPos.ZERO, BlockPos.ZERO, "");
            if (selected != null && action < 4) {
                placing = null;
                if (action < 2) send(action == 0 ? Action.REMOVE : Action.ROTATE, p.id(), selected, selected, "");
                else transfer = action == 2 ? Action.MOVE : Action.DUPLICATE;
            }
            return true;
        }
        return false;
    }

    private void clickReference(int x, int y) {
        if (workspaceTab == 3) {
            if (inside(x, y, leftPos + 8, topPos + panelHeight - 23, Math.min(190, panelWidth - 16), 15))
                send(Action.OPEN_DOCUMENT_ARCHIVE, NONE, BlockPos.ZERO, BlockPos.ZERO, "");
            return;
        }
        if (inside(x, y, leftPos + 4, topPos + 9, referenceListWidth() - 3, referenceRows() * 19)) {
            int row = (y - topPos - 9) / 19;
            if (workspaceTab == 1 && row < TECHNOLOGIES.size()) technologyIndex = row;
            if (workspaceTab == 2 && row + materialOffset < ASSAY_MATERIALS.size()) materialIndex = row + materialOffset;
            return;
        }
        if (x < detailX() || x >= leftPos + panelWidth - 10) return;
        if (workspaceTab == 2) {
            if (y >= topPos + panelHeight - 23 && y < topPos + panelHeight - 8)
                openCodex("material_observation");
            return;
        }
        var technology = TECHNOLOGIES.get(technologyIndex);
        int linkY = y - technologyLinksY;
        if (linkY >= 0 && linkY / 17 < technology.links().size() && linkY % 17 < 15) {
            technologyIndex = technology.links().get(linkY / 17);
            return;
        }
        int toolY = y - (topPos + panelHeight - 55);
        if (toolY >= 0 && toolY < 15) {
            if (!br.com.quantumindustries.client.codex.CodexJeiBridge.showRecipe(technology.icon()))
                openCodex(technology.chapter());
        } else if (toolY >= 17 && toolY < 32) {
            openCodex(technology.chapter());
        } else if (toolY >= 34 && toolY < 49 && editable()
                && EngineeringCatalog.canPlace(technology.block().get().defaultBlockState())) {
            placing = BuiltInRegistries.BLOCK.getKey(technology.block().get());
            transfer = null;
            workspaceTab = 0;
        }
    }

    private void openCodex(String chapter) {
        send(Action.OPEN_CODEX, NONE, BlockPos.ZERO, BlockPos.ZERO, chapter);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && cameraDrag) {
            cameraDrag = false;
            setDragging(false);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override protected boolean hasClickedOutside(double x, double y, int left, int top) {
        return !inside((int) x, (int) y, leftPos, topPos, panelWidth, panelHeight);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if ((event.button() != 2 && !(event.button() == 0 && cameraDrag)) || project() == null) return false;
        if (view == 3) {
            if (event.button() == 0 || (minecraft.player != null && minecraft.player.isShiftKeyDown())) {
                focus = focus.subtract(unproject(dx / size, dy / size, 0));
            } else {
                yaw += (float)dx * .9f;
                pitch = Math.clamp(pitch + (float)dy * .6f, 5, 85);
            }
            return true;
        }
        dragX -= dx;
        dragY -= dy;
        int horizontal = (int) (dragX / size);
        int vertical = (int) (dragY / size);
        panU = Math.clamp(panU + horizontal, 0, axisU(project()) - 1);
        panV = Math.clamp(panV + vertical, 0, axisV(project()) - 1);
        dragX -= horizontal * size;
        dragY -= vertical * size;
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0 && dx == 0) return false;
        if (workspaceTab != 0) {
            if (workspaceTab == 2 && x >= leftPos && x < leftPos + referenceListWidth()
                    && y >= topPos && y < topPos + panelHeight) {
                materialOffset = Math.clamp(materialOffset + (dy > 0 ? -1 : 1), 0,
                        Math.max(0, ASSAY_MATERIALS.size() - referenceRows()));
            }
            return true;
        }
        int step = dy > 0 ? -1 : 1;
        if (x < gridX()) {
            if (adding) offset = Math.clamp(offset + step * 4, 0, Math.max(0, filtered.size() - catalogCapacity()));
            else if (seen != null) projectOffset = Math.clamp(projectOffset + step, 0, Math.max(0, seen.projects().size() - 1));
            return true;
        }
        if (x >= leftPos + panelWidth - RIGHT) {
            materialsOffset = Math.clamp(materialsOffset + step, 0, Math.max(0, materials.size() - 1));
            return true;
        }
        if (project() != null && inside((int)x, (int)y, gridX(), gridY(), gridWidth(), gridHeight())) {
            if (view == 3) {
                size = Math.clamp(size - step * 3, 8, 96);
                return true;
            }
            if (minecraft.player != null && minecraft.player.isShiftKeyDown()) {
                panV = Math.clamp(panV + step, 0, axisV(project()) - 1);
            } else if (dx != 0) {
                panU = Math.clamp(panU + (dx > 0 ? 1 : -1), 0, axisU(project()) - 1);
            } else size = Math.clamp(size - step * 2, 18, 32);
            return true;
        }
        return false;
    }

    private void confirm(Action action) {
        if (confirm.equals(action.name())) {
            send(action, project().id(), BlockPos.ZERO, BlockPos.ZERO, "");
            confirm = "";
        } else confirm = action.name();
    }

    private void send(Action action, UUID id, BlockPos from, BlockPos to, String value) {
        if (waiting) return;
        waiting = true;
        waitingTicks = 0;
        if (action != Action.DELETE && action != Action.CLEAR) confirm = "";
        ClientPacketDistributor.sendToServer(new Request(menu.containerId, action, id,
                project() == null ? 0 : project().modified(), from, to, value));
    }

    private IndustrialProject project() { return seen == null ? null : seen.document(); }
    private boolean editable() { return project() != null && project().author().equals(inventory.player.getUUID()); }
    private int viewButtons() { return menu.tierOne() ? 110 : 146; }

    private void centerScene() {
        if (scene.isEmpty()) {
            focus = new net.minecraft.world.phys.Vec3(project().dimensions().getX() / 2.0, 0,
                    project().dimensions().getZ() / 2.0);
            size = Math.clamp(gridWidth() / Math.max(1, project().dimensions().getX()), 12, 32);
        } else {
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = -1, maxY = -1, maxZ = -1;
            for (var cell : scene) {
                var p = cell.position();
                minX = Math.min(minX, p.getX()); minY = Math.min(minY, p.getY()); minZ = Math.min(minZ, p.getZ());
                maxX = Math.max(maxX, p.getX()); maxY = Math.max(maxY, p.getY()); maxZ = Math.max(maxZ, p.getZ());
            }
            focus = new net.minecraft.world.phys.Vec3((minX + maxX + 1) / 2.0, (minY + maxY + 1) / 2.0,
                    (minZ + maxZ + 1) / 2.0);
            if (view == 3) {
                int span = Math.max(maxX - minX + 1, maxZ - minZ + 1);
                size = Math.clamp(Math.min(gridWidth() / Math.max(span + 3, 1),
                        gridHeight() / Math.max(maxY - minY + span / 2 + 4, 1)), 8, 64);
            }
        }
    }

    private void drawScene(GuiGraphicsExtractor g, int mx, int my) {
        int x = gridX(), y = gridY(), w = gridWidth(), h = gridHeight();
        g.enableScissor(x + 2, y + 2, x + w - 2, y + h - 2);
        var dims = project().dimensions();
        for (int u = 0; u <= dims.getX(); u++) gridLine(g, u, 0, u, dims.getZ());
        for (int v = 0; v <= dims.getZ(); v++) gridLine(g, 0, v, dims.getX(), v);
        g.disableScissor();
        var sim = menu.simulationReply();
        var angles = sim == null || sim.telemetry() == null ? java.util.Map.<BlockPos, Float>of() : sim.telemetry().angles();
        g.submitPictureInPictureRenderState(new EngineeringScene(scene, angles, focus, yaw, pitch,
                x, y, w, h, size));
        g.nextStratum();
        g.enableScissor(x, y, x + w, y + h);
        drawTopology(g, true);
        g.disableScissor();
        var target = cursor(mx, my);
        if (target != null && (placing != null || transfer != null)) {
            var point = screenPoint(target.getCenter());
            if (inside((int)point.x(), (int)point.y(), x + 5, y + 5, w - 10, h - 10))
                panel(g, (int)point.x() - 4, (int)point.y() - 4, 8, 8,
                        element(target) == null ? 0xA05AFF83 : 0xA0FF675A);
        }
        if (selected != null) {
            var point = screenPoint(selected.getCenter());
            if (inside((int)point.x(), (int)point.y(), x + 5, y + 5, w - 10, h - 10)) {
                panel(g, (int)point.x() - 2, (int)point.y() - 2, 5, 5, 0xFFFFCE61);
            }
        }
        draw(g, label("scene_controls"), x + 7, y + 5, CodexTheme.SUBTEXT, w - 14);
        if (selected != null && element(selected) != null) {
            var cell = element(selected);
            var label = EngineeringCatalog.resolve(cell).map(state -> state.getBlock().getName().getString()).orElse(cell.block().toString());
            draw(g, Component.literal(label + " · " + cell.position().toShortString()), x + 4, y + 16, 0xFFFFDE91, w - 8);
        }
        if (sim != null && sim.telemetry() != null) {
            var t = sim.telemetry();
            var cargoStack = BuiltInRegistries.ITEM.getValue(t.result()).getDefaultInstance();
            for (var cargo : t.cargo()) {
                var pos = cargo.position();
                var direction = cargo.facing();
                double travel = cargo.fraction() - .5;
                var point = screenPoint(new net.minecraft.world.phys.Vec3(pos.getX() + .5 + direction.getStepX() * travel,
                        pos.getY() + .95, pos.getZ() + .5 + direction.getStepZ() * travel));
                if (inside((int)point.x(), (int)point.y(), x + 8, y + 8, w - 16, h - 16))
                    g.item(cargoStack, (int)point.x() - 8, (int)point.y() - 8);
            }
            draw(g, Component.translatable(KEY + "sim_metrics", t.tick(), t.stock(), t.produced(), t.stored(), t.injected(),
                    t.load(), t.capacity()), x + 4, y + h - 22, 0xFFFFFFFF, w - 8);
            draw(g, label("sim_status." + t.status()), x + 4, y + h - 11, 0xFFFFDE91, w - 8);
            if (t.diagnosticCell() != null && inside(mx, my, x, y + h - 14, w, 14))
                g.setTooltipForNextFrame(label("inspect_diagnostic"), mx, my);
            draw(g, Component.translatable(KEY + "sim_energy", t.generatedFe(), t.consumedFe(), t.storedFe(), t.lostFe()),
                    x + 4, y + h - 33, 0xFFFFDE91, w - 8);
        }
    }

    private void drawSimulation(GuiGraphicsExtractor g, int mx, int my) {
        int x = gridX(), y = gridY() + gridHeight() + 19, step = Math.max(12, gridWidth() / SIM_BUTTONS.length);
        for (int i = 0; i < SIM_BUTTONS.length; i++) {
            String key = SIM_BUTTONS[i];
            Component caption = i == 6 ? Component.literal(Integer.toString(stock)) : i == 7
                    ? label(continuous ? "sim_continuous" : "sim_finite") : label("sim_" + key);
            if (i == 1 && menu.simulationReply() != null && menu.simulationReply().running()) caption = label("sim_pause");
            int a = x + i * step;
            button(g, a, y, step - 2, caption, true);
            if (inside(mx, my, a, y, step - 2, 15)) {
                g.setTooltipForNextFrame(label("sim_tip." + key), mx, my);
            }
        }
    }

    private void simulationClick(int action, IndustrialProject p) {
        switch (action) {
            case 0 -> {
                if (placing != null) {
                    var block = BuiltInRegistries.BLOCK.getValue(placing);
                    if (!EngineeringCatalog.liquid(block.defaultBlockState())) feedItem = BuiltInRegistries.ITEM.getKey(block.asItem());
                }
                send(Action.SIM_CONFIG, p.id(), BlockPos.ZERO, new BlockPos(stock, continuous ? 1 : 0, 0), feedItem.toString());
                placing = null;
                view = 3;
            }
            case 1 -> send(Action.SIM_TOGGLE, p.id(), BlockPos.ZERO, BlockPos.ZERO, "");
            case 2 -> send(Action.SIM_STEP, p.id(), BlockPos.ZERO, BlockPos.ZERO, "");
            case 3 -> send(Action.SIM_RESET, p.id(), BlockPos.ZERO, BlockPos.ZERO, "");
            case 4 -> send(Action.SIM_FLOW, p.id(), BlockPos.ZERO, BlockPos.ZERO, "");
            case 5 -> send(Action.SIM_END, p.id(), BlockPos.ZERO, BlockPos.ZERO, "");
            case 6 -> stock = stock >= 64 ? 0 : stock == 0 ? 1 : stock <= 1 ? 8 : Math.min(64, stock * 2);
            case 7 -> continuous = !continuous;
            default -> {}
        }
    }

    private void drawTopology(GuiGraphicsExtractor g, boolean rendered3d) {
        if (overlay == 0) return;
        EngineeringTopology.Network network = EngineeringTopology.Network.values()[overlay - 1];
        int color = switch (network) {
            case MECHANICAL -> 0xFFBF6D27;
            case POWER -> 0xFFFFCD58;
            case ITEMS -> 0xFF3D9C55;
        };
        for (var edge : topology) {
            if (edge.network() != network) continue;
            var from = edge.from();
            var to = edge.to();
            if (rendered3d) {
                drawSegment(g, screenPoint(from.getCenter()), screenPoint(to.getCenter()), color, 2);
            } else if (slice(from) == layer && slice(to) == layer) {
                drawSegment(g, new org.joml.Vector2d(cellX(u(from)) + size / 2.0, cellY(v(from)) + size / 2.0),
                        new org.joml.Vector2d(cellX(u(to)) + size / 2.0, cellY(v(to)) + size / 2.0), color, 2);
            }
        }
    }

    private void gridLine(GuiGraphicsExtractor g, int x1, int z1, int x2, int z2) {
        var start = screenPoint(new net.minecraft.world.phys.Vec3(x1, layer, z1));
        var end = screenPoint(new net.minecraft.world.phys.Vec3(x2, layer, z2));
        drawSegment(g, start, end, x1 == 0 && z1 == 0 ? CodexTheme.CYAN_LINE : CodexTheme.CYAN_TRACE, 1);
    }

    private static void drawSegment(GuiGraphicsExtractor g, org.joml.Vector2d start, org.joml.Vector2d end,
            int color, int thickness) {
        double dx = end.x() - start.x(), dy = end.y() - start.y();
        g.pose().pushMatrix();
        g.pose().translate((float)start.x(), (float)start.y()).rotate((float)Math.atan2(dy, dx));
        g.fill(0, 0, (int)Math.hypot(dx, dy), thickness, color);
        g.pose().popMatrix();
    }

    private org.joml.Vector2d screenPoint(net.minecraft.world.phys.Vec3 point) {
        var delta = point.subtract(focus);
        var rot = new org.joml.Vector3d(delta.x(), delta.y(), delta.z());
        rot.rotateY(Math.toRadians(yaw)).rotateX(Math.toRadians(180 + pitch));
        return new org.joml.Vector2d(gridX() + gridWidth() / 2.0 + rot.x * size,
                gridY() + gridHeight() / 2.0 + rot.y * size);
    }

    private net.minecraft.world.phys.Vec3 unproject(double x, double y, double z) {
        var rotated = new org.joml.Vector3d(x, y, z).rotateX(Math.toRadians(-180 - pitch)).rotateY(Math.toRadians(-yaw));
        return new net.minecraft.world.phys.Vec3(rotated.x, rotated.y, rotated.z);
    }

    private BlockPos sceneCursor(int x, int y) {
        double u = (x - gridX() - gridWidth() / 2.0) / size;
        double v = (y - gridY() - gridHeight() / 2.0) / size;
        var from = focus.add(unproject(u, v, -64));
        var to = focus.add(unproject(u, v, 64));
        var box = new net.minecraft.world.phys.AABB(0, 0, 0, 1, 1, 1);
        net.minecraft.world.phys.BlockHitResult best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (var cell : scene) {
            var result = net.minecraft.world.phys.AABB.clip(List.of(box), from, to, cell.position());
            if (result == null) continue;
            double distance = from.distanceToSqr(result.getLocation());
            if (distance < nearest) {
                best = result;
                nearest = distance;
            }
        }
        boolean positioning = placing != null || transfer != null;
        BlockPos target;
        if (best != null) target = positioning ? best.getBlockPos().relative(best.getDirection()) : best.getBlockPos();
        else return positioning ? scenePlaneCell(x, y) : null;
        return project().contains(target) ? target : null;
    }

    private BlockPos scenePlaneCell(int x, int y) {
        double u = (x - gridX() - gridWidth() / 2.0) / size;
        double v = (y - gridY() - gridHeight() / 2.0) / size;
        var point = focus.add(unproject(u, v, 0));
        var ray = unproject(0, 0, 1);
        if (Math.abs(ray.y()) < 1e-6) return null;
        var intersection = point.add(ray.scale((layer - point.y()) / ray.y()));
        var target = BlockPos.containing(intersection.x(), layer, intersection.z());
        return project().contains(target) ? target : null;
    }

    private int gridX() { return leftPos + LEFT; }
    private int gridY() { return topPos + 67; }
    private int gridWidth() { return Math.max(12, panelWidth - (LEFT + RIGHT)); }
    private int gridHeight() { return Math.max(12, panelHeight - (menu.tierOne() ? 107 : 125)); }
    private int cellX(int u) { return gridX() + 1 + (u - panU) * size; }
    private int cellY(int v) { return gridY() + 1 + (v - panV) * size; }
    private int catalogCapacity() { return 4 * Math.max(1, (panelHeight - 117) / 19); }

    private int u(BlockPos p) { return view == 2 ? p.getZ() : p.getX(); }
    private int v(BlockPos p) { return view == 0 ? p.getZ() : axisV(project()) - p.getY() - 1; }
    private int slice(BlockPos p) { return view == 0 ? p.getY() : view == 1 ? p.getZ() : p.getX(); }
    private int axisU(IndustrialProject p) { return view == 2 ? p.dimensions().getZ() : p.dimensions().getX(); }
    private int axisV(IndustrialProject p) { return view == 0 ? p.dimensions().getZ() : p.dimensions().getY(); }
    private int layers(IndustrialProject p) { return view == 0 ? p.dimensions().getY() : view == 1 ? p.dimensions().getZ() : p.dimensions().getX(); }

    private BlockPos cursor(int x, int y) {
        if (project() == null || !inside(x, y, gridX() + 1, gridY() + 1, gridWidth() - 1, gridHeight() - 1)) return null;
        if (view == 3) return sceneCursor(x, y);
        int u = panU + (x - gridX() - 1) / size, v = panV + (y - gridY() - 1) / size;
        if (u >= axisU(project()) || v >= axisV(project())) return null;
        return switch (view) {
            case 1 -> new BlockPos(u, axisV(project()) - v - 1, layer);
            case 2 -> new BlockPos(layer, axisV(project()) - v - 1, u);
            default -> new BlockPos(u, layer, v);
        };
    }

    private IndustrialProject.Element element(BlockPos pos) {
        return project().elements().stream().filter(e -> e.position().equals(pos)).findFirst().orElse(null);
    }

    private static Component label(String suffix) { return Component.translatable(KEY + suffix); }
    private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) { g.fill(x, y, x + w, y + h, color); }
    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
    private void button(GuiGraphicsExtractor g, int x, int y, int w, Component caption, boolean active) {
        button(g, x, y, w, caption, active, false);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, Component caption, boolean active, boolean tab) {
        if (menu.tierOne()) {
            boolean highlight = active && (tab || inside(pointerX, pointerY, x, y, w, 15));
            NOTEBOOK.frame(g, x, y, w, 15, highlight ? ResearchTheme.CYAN : ResearchTheme.LINE,
                    active ? 0xFF145368 : ResearchTheme.PANEL, ResearchTheme.DARK);
            draw(g, caption, x + 4, y + 4, NOTEBOOK.ink(active ? ResearchTheme.TEXT : ResearchTheme.MUTED), w - 8);
        } else {
            boolean hovered = inside(pointerX, pointerY, x, y, w, 15);
            if (tab) CodexTheme.drawTab(g, x, y, w, 15, active, hovered);
            else if (active && hovered) CodexTheme.drawCyanButton(g, x, y, w, 15, true);
            else CodexTheme.drawTab(g, x, y, w, 15, false, false);
            String text = font.plainSubstrByWidth(caption.getString(), Math.max(0, w - 6));
            g.text(font, text, x + (w - font.width(text)) / 2, y + 4,
                    active ? CodexTheme.TEXT : CodexTheme.SUBTEXT, false);
        }
    }
    private void draw(GuiGraphicsExtractor g, Component text, int x, int y, int color, int max) {
        g.text(font, font.plainSubstrByWidth(text.getString(), Math.max(0, max)), x, y, color, false);
    }

    private record CatalogEntry(Identifier id, ItemStack stack) {
        String searchKey() { return (stack.getHoverName().getString() + " " + id).toLowerCase(Locale.ROOT); }
    }
}
