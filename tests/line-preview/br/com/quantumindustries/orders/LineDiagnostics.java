package br.com.quantumindustries.orders;

import java.util.LinkedHashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;

/** Compare the server catalog with the client and diagnose a failed plan without mutating inventory. */
public final class LineDiagnostics {
    static int catalogSize(ServerLevel level, QuantumComputer desk) {
        var network = WorkshopNetwork.scan(level, desk.getBlockPos());
        var products = desk.planner().products(level);
        LineRecipe.Book.of(level, network).catalog(network, products::add);
        products.addAll(desk.learned());
        return products.size();
    }

    public static void verifyCatalog(ServerLevel level, QuantumComputer desk, int actual) {
        int expected = catalogSize(level, desk);
        if (actual != expected) throw new AssertionError("catalog " + actual + " of " + expected);
        System.out.println("QI_LINE completeCatalog=" + actual);
    }

    public static void explain(ServerLevel level, QuantumComputer desk, Item target) {
        var network = WorkshopNetwork.scan(level, desk.getBlockPos());
        var stock = new LineStock(level, desk.operator(level), desk, network);
        var book = LineRecipe.Book.of(level, network);
        System.out.println("QI_AUDIT stations=" + network.workstations() + " barrels=" + network.supply()
                + " slots=" + stock.snapshot().size() + " roots=" + book.roots(network, target).size());
        var wanted = new LinkedHashSet<Item>();
        wanted.add(target);
        for (var holder : level.recipeAccess().recipeMap().byType(RecipeType.CRAFTING)) {
            var key = holder.id().identifier();
            if (!key.getNamespace().equals("allthemods") || !key.getPath().startsWith("allthetweaks/")) continue;
            var sample = br.com.quantumindustries.recipe.GridSample.of(holder.value());
            if (sample == null) System.out.println("QI_AUDIT unsupported " + key + " " + holder.value().getClass());
            else wanted.add(sample.output().getItem());
        }
        for (int i=1; i<=5; i++) wanted.add(BuiltInRegistries.ITEM.getValue(Identifier.parse("kubegroovy:atm_star_shard_" + i)));
        wanted.add(BuiltInRegistries.ITEM.getValue(Identifier.parse("allthetweaks:patrick_star")));
        var initial = stock.snapshot();
        for (var item : wanted) {
            var paths = book.making(item);
            System.out.println("QI_AUDIT product=" + item + " routes=" + paths.size());
            for (var path : paths) {
                if (!path.holder().id().identifier().getNamespace().equals("allthemods")) continue;
                var search = new LinePlan(level,network);
                var result = search.plan(stock,item,1,path.key());
                var need = new LinkedHashSet<String>();
                var cells = new java.util.ArrayList<ItemStack>();
                for (var slot : path.slots()) {
                    if (slot.ingredient() == null) { cells.add(ItemStack.EMPTY); continue; }
                    var match = initial.stream().filter(slot.ingredient()::test).findFirst().orElse(ItemStack.EMPTY);
                    if (match.isEmpty()) need.add(slot.ingredient().toString());
                    cells.add(match);
                }
                System.out.println("QI_AUDIT " + path.key() + " steps=" + (result==null ? "none" : result.tasks().size())
                        + " missing=" + search.missing() + " nonleaf=" + need + " direct="
                        + (need.isEmpty() && !path.products(level,cells).isEmpty()));
            }
        }
    }
}
