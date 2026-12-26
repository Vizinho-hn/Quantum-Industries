package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.production.PlantRecipes;
import br.com.quantumindustries.menu.PlantMenu;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.PlantRecipe;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.research.MaterialBlueprintItem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** Four live slots above a separate, read-only recipe card. The card never writes to the machine. */
public final class PlantScreen extends QuiMachineScreen<PlantMenu> {
    private List<PlantRecipe> recipes = List.of();
    private int page;
    private boolean pinned;

    public PlantScreen(PlantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new ItemStack(menu.station.block()));
    }

    @Override protected void init() {
        super.init();
        recipes = PlantRecipes.forStation(menu.station);
        page = Math.min(page, Math.max(0, recipes.size() - 1));
        tab("bio.run", null, 15, 231, 99, 16, () -> !menu.paused(), () -> action(PlantMenu.RESUME));
        tab("bio.pause", null, 15, 250, 99, 16, menu::paused, () -> action(PlantMenu.PAUSE));
        tab("plant.prev", "‹", 13, 144, 18, 17, () -> false, () -> flip(-1)).active = recipes.size() > 1;
        tab("plant.next", "›", 78, 144, 18, 17, () -> false, () -> flip(1)).active = recipes.size() > 1;
        tab("plant.follow", null, 13, 164, 83, 16, () -> !pinned, () -> pinned = !pinned);
    }

    private void action(int button) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }
    private void flip(int amount) {
        if (!recipes.isEmpty()) {
            page = Math.floorMod(page + amount, recipes.size());
            pinned = true;
        }
    }
    private void lane(GuiGraphicsExtractor g, int slot, int x, int y, int width) {
        var stack = menu.getSlot(slot).getItem();
        var label = stack.isEmpty() ? tr("plant.lane_" + slot) : stack.getHoverName();
        fitted(g, label, x, y, width, .94f, stack.isEmpty() ? MUTED : TEXT);
    }
    private void illustration(GuiGraphicsExtractor g, ItemStack part, int x, int y, int mx, int my) {
        if (part.isEmpty()) return;
        g.item(part, leftPos + x, topPos + y);
        Component label = Component.literal(part.getCount() + "× ").append(part.getHoverName());
        fitted(g, label, x + 19, y + 4, 101, .91f, 0xff422f1f);
        if (mx >= leftPos + x && mx < leftPos + x + 121 && my >= topPos + y && my < topPos + y + 17)
            g.setTooltipForNextFrame(label, mx, my);
    }
    private void recipeCard(GuiGraphicsExtractor g, int mx, int my) {
        panelAt(g, 7, 123, 377, 65);
        fitted(g, tr("recipes"), 15, 130, 81, .9f, ACCENT);
        if (recipes.isEmpty()) return;
        if (!pinned) {
            var one = menu.getSlot(0).getItem();
            var two = menu.getSlot(1).getItem();
            for (int i = 0; (!one.isEmpty() || !two.isEmpty()) && i < recipes.size(); i++) {
                var r = recipes.get(i);
                if (r.available(minecraft.level) && r.compatible(one, two)) {
                    page = i;
                    break;
                }
            }
        }
        var recipe = recipes.get(page);
        value(g, (page + 1) + "/" + recipes.size(), 43, 149, TEXT);
        int left = leftPos + 103, top = topPos + 128;
        g.fill(left, top, left + 275, top + 55, 0xff9b7146);
        g.fill(left + 1, top, left + 274, top + 53, 0xffdfc698);
        g.fill(left + 4, top + 14, left + 271, top + 15, 0xffb99b6d);
        g.fill(left + 135, top + 16, left + 136, top + 51, 0xffb99b6d);
        int cost = recipe.ticks() * recipe.power();
        var label = tr("plant.plan", decimal(recipe.ticks() / 20d), cost);
        fitted(g, label, 110, 132, 125, .9f, 0xff5c3a22);
        Component target = recipe.dimension().<Component>map(id -> Component.translatableWithFallback(
                "gui.quantumindustries.plant.dimension." + id.getPath(), id.toString())).orElse(tr("output"));
        if (recipe.controller()) target = tr("plant.controller");
        fitted(g, target, 247, 132, 126, .9f, recipe.available(minecraft.level) ? 0xff4a4b2b : 0xff882d1a);
        for (int i = 0; i < 4; i++) illustration(g, recipe.stack(i), i < 2 ? 109 : 246, 144 + i % 2 * 18, mx, my);
    }

    /** A schematic of the archived structure. No purity value can be inferred from a film. */
    private boolean showAnalysis(GuiGraphicsExtractor g) {
        var card = MaterialBlueprintItem.read(menu.getSlot(2).getItem());
        if (card.isEmpty() || menu.reason() == PlantBlockEntity.Reason.RUNNING) return false;
        var blueprint = card.get();
        panelAt(g, 121, 27, 139, 69);
        int left = leftPos + 127, top = topPos + 34;
        g.fill(left, top, left + 51, top + 54, 0xff111f28);
        g.fill(left + 1, top + 1, left + 50, top + 53, 0xff203546);
        String symbol = blueprint.composition().keySet().iterator().next();
        var lattice = blueprint.structure();
        boolean layered = lattice.equals("hexagonal_layered");
        int spacing = lattice.equals("beta_tin") ? 12 : 9;
        for (int row = -2; row <= 2; row++) {
            for (int col = -2; col <= 2; col++) {
                int x = left + 25 + col * 9 + (layered ? (row & 1) * 4 : 0), y = top + 27 + row * spacing;
                boolean dark = switch (lattice) {
                    case "body_centered" -> (row + col) % 2 != 0;
                    case "face_centered" -> (row & 1) != 0 && (col & 1) != 0;
                    case "cubic_diamond" -> (row + col) % 2 != 0 || (row + col) % 4 != 0 && (row & 1) == 0;
                    default -> false;
                };
                boolean beam = row == 0 && col == 0;
                int radius = beam ? 3 : dark ? 0 : 1;
                g.fill(x - radius, y - radius, x + radius + 1, y + radius + 1,
                        beam ? 0xffffd280 : dark ? 0xff4e7882 : 0xff76b9bd);
                if (!dark) g.fill(x, y, x + 1, y + 1, 0xffffffff);
            }
        }
        fitted(g, tr("bank.plate", symbol), 183, 38, 71, .9f, ACCENT);
        fitted(g, Component.translatable("gui.quantumindustries.material_blueprint." + blueprint.materialId()),
                183, 52, 71, 1f, TEXT);
        fitted(g, Component.translatable("gui.quantumindustries.material_blueprint.structure." + lattice),
                183, 66, 71, .91f, COLD);
        fitted(g, tr("bank.purity"), 183, 80, 71, .84f, MUTED);
        return true;
    }

    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        int color = switch (menu.reason()) {
            case RUNNING, READY -> GOOD;
            case EMPTY, PAUSED -> IDLE;
            case POWER -> POWER;
            default -> HOT;
        };
        frame(g, tr("plant.tag." + menu.reason().name().toLowerCase(java.util.Locale.ROOT)), color);
        panelAt(g, 7, 27, 111, 94);
        panelAt(g, 263, 27, 121, 94);
        fitted(g, tr("input"), 15, 34, 94, .94f, ACCENT);
        fitted(g, tr("output"), 272, 34, 100, .94f, GOOD);
        for (int i = 0; i < 4; i++) lane(g, i, i < 2 ? 36 : 293, 53 + i % 2 * 29, i < 2 ? 76 : 84);
        fitted(g, tr("plant.feed_port"), 15, 104, 97, .87f, MUTED);
        fitted(g, tr("plant.out_port"), 272, 104, 106, .87f, MUTED);
        if (menu.station != Station.MATERIAL_ANALYZER || !showAnalysis(g))
            modelAt(g, 121, 27, 139, 69, 29, 20);
        panelAt(g, 121, 97, 139, 24);
        boolean ready = menu.reason() == PlantBlockEntity.Reason.READY;
        int percent = ready ? 100 : menu.duration() == 0 ? 0 : 100 * menu.progress() / menu.duration();
        fitted(g, menu.reason().text(), 127, 100, 99, .88f, color);
        fitted(g, Component.literal(percent + "%"), 228, 100, 28, .84f, TEXT);
        bar(g, 127, 111, 127, 6, percent, 100, GOOD);
        recipeCard(g, mx, my);
        fitted(g, menu.linkedBank() ? tr("bank.link") : tr("plant.hint." + menu.station.getSerializedName()), 16, 216, 98, .89f, ACCENT);
        fitted(g, tr("energy"), 298, 201, 89, .9f, MUTED);
        fitted(g, Component.literal(menu.energy() + " / " + PlantBlockEntity.CAPACITY), 298, 215, 92, .95f, TEXT);
        bar(g, 298, 227, 91, 8, menu.energy(), PlantBlockEntity.CAPACITY, POWER);
        fitted(g, Component.literal(menu.draw() + " FE/t"), 298, 240, 56, .95f, POWER);
        fitted(g, tr("plant.back"), 298, 255, 57, .86f, MUTED);
        if (menu.station.ordinal() >= Station.MATERIAL_ANALYZER.ordinal()) labBadge(g, 3);
        finish(g, mx, my, pt);
    }
}
