package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.CabinetModule;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.AtomicTable;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.InsightReport;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.QuantumComputer.Mode;
import br.com.quantumindustries.orders.QuantumComputer.StateCode;
import br.com.quantumindustries.orders.TerminalLink.Action;
import br.com.quantumindustries.orders.TerminalLink.Request;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** Terminal actions run through the real menu. Every step counts the items, atoms and energy again. */
final class TerminalRestart extends RestartScene {
    private static final BlockPos HUB = new BlockPos(6, 148, 10), OUTLET = new BlockPos(6, 149, 5), BANK = OUTLET.north(2);
    /** The electric sawmill gets eight planks from a log, so a chest holds the matter of one log. */
    private static final Map<String, Integer> CHEST = Map.of("C", 1, "H", 2, "O", 1);
    private FakePlayer user;
    private Cabinet hub;
    private QuantumComputer cpu;
    private AtomicBank bank;
    private ServiceHatch power;
    private ComputerMenu menu;
    private int phase, waited, part;
    private long fees;
    private boolean cascade;

    TerminalRestart(ServerLevel level) { super(level); }
    private int stock(Item item) { return cpu.inventory().countItem(item); }
    private boolean send(Action action, Item item, int amount) {
        return menu.execute(user, new Request(menu.containerId, action, item, amount, menu.position));
    }
    private void attach() {
        hub = (Cabinet) level.getBlockEntity(HUB);
        cpu = hub.computer();
        bank = (AtomicBank) level.getBlockEntity(BANK);
        power = hub.plan().scan(level, user.getUUID()).port(FE_INLET);
    }
    private void open() {
        menu = new ComputerMenu(7, user.getInventory(), cpu);
        user.containerMenu = menu;
        menu.broadcastChanges();
        check(menu.report() != null && menu.link() != null && menu.catalog() != null, "reports");
    }
    /** Independent of the table's own relaxation: no grid recipe may turn a stack into more atoms. */
    private void matter() {
        var table = AtomicTable.of(level);
        int known = 0;
        for (var holder : level.recipeAccess().recipeMap().byType(RecipeType.CRAFTING)) {
            var recipe = holder.value();
            java.util.List<Ingredient> parts = recipe instanceof ShapedRecipe shaped
                    ? shaped.getIngredients().stream().flatMap(java.util.Optional::stream).toList()
                    : recipe instanceof ShapelessRecipe ? recipe.placementInfo().ingredients() : java.util.List.of();
            if (parts.isEmpty() || recipe.isSpecial()) continue;
            var made = recipe.assemble(CraftingInput.EMPTY);
            if (made.isEmpty() || !table.known(made.getItem())) continue;
            var paid = new HashMap<String, Integer>();
            boolean complete = true;
            for (var part : parts) {
                Map<String, Integer> least = null;
                for (var option : AtomicTable.options(part)) {
                    var bill = table.cost(option, 64);
                    if (bill == null) continue;
                    if (least == null) least = new HashMap<>(bill.atoms());
                    else least.replaceAll((symbol, n) -> Math.min(n, bill.atoms().getOrDefault(symbol, 0)));
                }
                if (least == null) { complete = false; break; }
                least.forEach((symbol, n) -> paid.merge(symbol, n, Integer::sum));
            }
            if (!complete) continue;
            known++;
            table.split(made.getItem(), 64 * made.getCount()).forEach((symbol, n) ->
                    check(n <= paid.getOrDefault(symbol, 0), "matter created by " + holder.id().identifier() + " " + symbol + n));
        }
        check(known > 500, "formulas " + known);
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            var bill = table.cost(item, 1);
            if (bill != null) table.split(item, 1).forEach((symbol, n) ->
                    check(n <= bill.atoms().getOrDefault(symbol, 0), "round trip " + item));
        }
        for (var item : java.util.List.of(Items.CHEST, Items.OAK_PLANKS, Items.BAMBOO_PLANKS, Items.CRIMSON_PLANKS, Items.STICK, Items.OAK_SLAB))
            System.out.println("QI_TEST atoms of 64 " + item + " " + table.cost(item, 64).atoms() + " batch " + table.batch(item));
        check(table.cost(Items.CHEST, 1).atoms().equals(CHEST), "chest formula " + table.cost(Items.CHEST, 1));
        for (var item : java.util.List.of(Items.NETHER_STAR, Items.BEDROCK, Items.DRAGON_EGG, Items.TOTEM_OF_UNDYING))
            check(!table.known(item), "formula for " + item);
        System.out.println("QI_TEST terminal matter " + known + " recipes");
    }
    private void balance(Map<String, Integer> atoms, String label) {
        for (int i = 0; i < ElementStock.SYMBOLS.size(); i++)
            check(bank.balance(i) == atoms.getOrDefault(ElementStock.SYMBOLS.get(i), 0), label + " " + bank.balances());
    }
    @Override protected void start() {
        user = player("Cabinetmaker");
        user.setPos(HUB.south(2).getCenter());
        if (resumed) {
            attach();
            br.com.quantumindustries.orders.LineStockChecks.radio(level, user, player("Visitor"), cpu, true, this::check);
            check(cpu.knows(Items.CHEST) && cpu.knows(Items.OAK_LOG) && !cpu.knows(Items.IRON_BLOCK), "lessons");
            check(cpu.reserves().equals(Map.of(Items.STICK, 6)), "rule " + cpu.reserves());
            check(cpu.occupied() && cpu.order(0).mode() == Mode.CRAFT && cpu.order(0).item() == Items.LADDER
                    && cpu.order(0).route().startsWith("grid/"), "restored order route");
            check(stock(Items.STICK) == 0 && stock(Items.OAK_PLANKS) == 64, "sticks stay on the bench");
            return;
        }
        matter();
        br.com.quantumindustries.orders.LineStockChecks.verifyCatalog(level, this::check);
        place(HUB, ModBlocks.CABINET_CONSOLE.get());
        hub = (Cabinet) level.getBlockEntity(HUB);
        Chamber.compact(hub);
        check(hub.bind(user), "claim");
        for (var e : hub.plan().materials().entrySet())
            for (int left = e.getValue(); left > 0; left -= 64)
                check(user.getInventory().add(new ItemStack(e.getKey(), Math.min(64, left))), "space");
        for (int i = 0; i < hub.plan().height(); i++) check(hub.plan().build(user, i, false, 256) > 0, "layer " + i);
        Chamber.assemble(this, user, hub);
        place(OUTLET, ModBlocks.DATA_BUS.get());
        place(OUTLET.north(), ModBlocks.DATA_BUS.get());
        place(BANK, ModBlocks.ATOMIC_BANK.get());
        attach();
        br.com.quantumindustries.orders.LineStockChecks.verify(level, user, cpu, this::check);
        br.com.quantumindustries.orders.LineStockChecks.radio(level, user, player("Visitor"), cpu, false, this::check);
        place(bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
        place(bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
        check(hub.plan().scan(level, user.getUUID()).port(CRYOGENIC_INLET)
                .supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "nitrogen");
        check(hub.command(user, START), "start");
    }
    private void hands() {
        open();
        check(!cpu.knows(Items.OAK_LOG), "clean slate");
        menu.setCarried(new ItemStack(Items.OAK_LOG, 10));
        check(send(Action.STORE, Items.OAK_LOG, 1) && stock(Items.OAK_LOG) == 1 && menu.getCarried().getCount() == 9, "store one");
        check(send(Action.STORE, Items.OAK_LOG, 0) && stock(Items.OAK_LOG) == 10 && menu.getCarried().isEmpty(), "store all");
        check(cpu.knows(Items.OAK_LOG), "learned on entry");
        check(send(Action.TAKE, Items.OAK_LOG, 5) && stock(Items.OAK_LOG) == 5 && menu.getCarried().getCount() == 5, "take half");
        check(!send(Action.TAKE, Items.OAK_LOG, 1) && menu.getCarried().getCount() == 5, "hand already full");
        check(send(Action.STORE, Items.OAK_LOG, 0) && stock(Items.OAK_LOG) == 10, "back on the shelf");
        check(!send(Action.TAKE, Items.OAK_LOG, 65) && !send(Action.TAKE, Items.OAK_LOG, -1)
                && !send(Action.TAKE, Items.DIAMOND, 1), "bad requests");
        check(stock(Items.OAK_LOG) == 10 && menu.getCarried().isEmpty(), "nothing moved");
    }
    private void tap(int slot, int button, ContainerInput action) { menu.clicked(slot, button, action, user); }
    private ItemStack at(int slot) { return menu.getSlot(slot).getItem(); }
    private boolean lay(String recipe) {
        return menu.execute(user, new Request(menu.containerId, Action.LAYOUT, Items.AIR, 0, menu.position, recipe));
    }
    private int held(Item item) { return user.getInventory().countItem(item); }
    /** The 3x3 grid refills from the stock, never makes or loses an item and empties itself on closing. */
    private void bench() {
        check(send(Action.TAKE, Items.OAK_LOG, 1), "one log");
        tap(ComputerMenu.GRID + 4, 0, ContainerInput.PICKUP);
        check(at(ComputerMenu.GRID + 4).is(Items.OAK_LOG) && at(ComputerMenu.RESULT).is(Items.OAK_PLANKS)
                && at(ComputerMenu.RESULT).getCount() == 4 && stock(Items.OAK_LOG) == 9, "planks offered");
        tap(ComputerMenu.RESULT, 0, ContainerInput.PICKUP);
        check(menu.getCarried().is(Items.OAK_PLANKS) && menu.getCarried().getCount() == 4
                && at(ComputerMenu.GRID + 4).getCount() == 1 && stock(Items.OAK_LOG) == 8, "grid refilled from the stock");
        check(send(Action.STORE, Items.OAK_PLANKS, 0) && stock(Items.OAK_PLANKS) == 4, "planks stored");
        tap(ComputerMenu.RESULT, 0, ContainerInput.QUICK_MOVE);
        check(held(Items.OAK_PLANKS) == 36 && stock(Items.OAK_LOG) == 0 && at(ComputerMenu.GRID + 4).isEmpty()
                && at(ComputerMenu.RESULT).isEmpty(), "nine logs make 36 planks " + held(Items.OAK_PLANKS) + " " + stock(Items.OAK_LOG));
        check(!lay("minecraft:nothing") && !lay("not an id") && !lay("minecraft:iron_ingot_from_smelting_raw_iron"), "foreign recipes");
        check(lay("minecraft:chest") && at(ComputerMenu.RESULT).is(Items.CHEST) && at(ComputerMenu.GRID + 4).isEmpty()
                && stock(Items.OAK_PLANKS) == 0 && held(Items.OAK_PLANKS) == 32, "four planks from the stock and four from the player");
        for (int i = ComputerMenu.PLAYER; i < menu.slots.size(); i++) if (at(i).is(Items.OAK_PLANKS)) tap(i, 0, ContainerInput.QUICK_MOVE);
        check(stock(Items.OAK_PLANKS) == 32 && held(Items.OAK_PLANKS) == 0, "planks back in stock");
        tap(ComputerMenu.RESULT, 1, ContainerInput.THROW);
        var dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, user.getBoundingBox().inflate(6),
                e -> e.getItem().is(Items.CHEST));
        check(dropped.stream().mapToInt(e -> e.getItem().getCount()).sum() == 1 && stock(Items.OAK_PLANKS) == 24, "throwing makes one chest only");
        dropped.forEach(net.minecraft.world.entity.Entity::discard);
        check(menu.clickMenuButton(user, ComputerMenu.HIDE_MACHINE_SLOTS) && !lay("minecraft:chest"), "hidden grid");
        tap(ComputerMenu.RESULT, 0, ContainerInput.PICKUP);
        check(menu.getCarried().isEmpty() && menu.clickMenuButton(user, ComputerMenu.SHOW_MACHINE_SLOTS), "hidden result");
        check(menu.clickMenuButton(user, ComputerMenu.CLEAR_GRID) && stock(Items.OAK_PLANKS) == 32 && at(ComputerMenu.RESULT).isEmpty(), "clear key");

        var named = new ItemStack(Items.OAK_LOG, 2);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keep"));
        check(lay("minecraft:stick"), "sticks");
        menu.setCarried(named.copy());
        tap(ComputerMenu.GRID + 8, 0, ContainerInput.PICKUP);
        menu.removed(user);
        check(stock(Items.OAK_PLANKS) == 32 && user.getInventory().getItem(0).getCount() == 2
                && ItemStack.matches(user.getInventory().getItem(0), named), "closing returns the grid");
        user.getInventory().clearContent();
        open();
        for (int i = 0; i < cpu.inventory().getContainerSize(); i++)
            if (cpu.inventory().getItem(i).is(Items.OAK_PLANKS)) cpu.inventory().setItem(i, ItemStack.EMPTY);
        check(cpu.supply(new ItemStack(Items.OAK_LOG, 10)), "logs again");
    }
    private void cartridges() {
        var overclock = CabinetModule.OVERCLOCK;
        menu.setCarried(new ItemStack(overclock.item(), 2));
        tap(1, 0, ContainerInput.PICKUP);
        check(menu.getCarried().getCount() == 2 && hub.module(CabinetModule.AUTARCHY).isEmpty(), "wrong socket");
        tap(0, 0, ContainerInput.PICKUP);
        check(menu.getCarried().getCount() == 1 && hub.module(overclock).getCount() == 1, "one cartridge goes in");
        tap(0, 0, ContainerInput.PICKUP);
        check(menu.getCarried().getCount() + hub.module(overclock).getCount() == 2, "no copy of the cartridge");
        menu.setCarried(ItemStack.EMPTY);
        if (hub.module(overclock).isEmpty()) hub.swapModule(overclock, new ItemStack(overclock.item()));
        tap(0, 0, ContainerInput.QUICK_MOVE);
        check(hub.module(overclock).isEmpty() && held(overclock.item()) == 1, "shift takes it back");
        for (int i = ComputerMenu.PLAYER; i < menu.slots.size(); i++) if (at(i).is(overclock.item())) tap(i, 0, ContainerInput.QUICK_MOVE);
        check(hub.module(overclock).getCount() == 1 && held(overclock.item()) == 0 && stock(overclock.item()) == 0, "shift puts it in");
        tap(0, 0, ContainerInput.PICKUP);
        check(hub.module(overclock).isEmpty() && menu.getCarried().getCount() == 1, "hand takes it");
        menu.setCarried(ItemStack.EMPTY);
    }
    private void special() {
        var named = new ItemStack(Items.OAK_LOG, 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keep"));
        menu.setCarried(named.copy());
        check(!send(Action.STORE, Items.OAK_LOG, 0) && ItemStack.matches(menu.getCarried(), named) && stock(Items.OAK_LOG) == 10, "named stack");
        menu.setCarried(ItemStack.EMPTY);
        check(!menu.execute(user, new Request(menu.containerId + 1, Action.TAKE, Items.OAK_LOG, 1, menu.position))
                && !menu.execute(player("Other"), new Request(menu.containerId, Action.TAKE, Items.OAK_LOG, 1, menu.position)), "foreign");
        check(!send(Action.CRAFT, Items.BEDROCK, 1) && !send(Action.CRAFT, Items.CHEST, 0) && !send(Action.CRAFT, Items.CHEST, 65)
                && !send(Action.ATOMS, Items.CHEST, 1) && !send(Action.DISMANTLE, Items.BEDROCK, 1)
                && !send(Action.RESERVE, Items.BEDROCK, 4), "refused orders");
        check(cpu.queued() == 0 && cpu.reserves().isEmpty(), "no trace of refused orders");
    }
    private boolean idle() { return cpu.queued() == 0 && !cpu.occupied(); }
    private void next() { phase++; waited = 0; }

    @Override protected boolean tick() {
        power.receiveEnergy(512);
        bank.receiveEnergy(96);
        waited++;
        if (waited > 500) throw new AssertionError(phase + " " + hub.condition() + " / " + cpu.state() + " " + cpu.hint() + " / " + bank.reason());
        return resumed ? after() : before();
    }
    private boolean before() {
        switch (phase) {
            case 0 -> {
                if (!cpu.workAllowed() || cpu.energy() < 4000 || bank.energy() < 9000) return false;
                // The menu accepts eight terminal actions in a tick.
                switch (part++) {
                    case 0 -> { hands(); return false; }
                    case 1 -> { bench(); return false; }
                    default -> cartridges();
                }
                next();
            }
            case 1 -> {
                special();
                fees = cpu.fees();
                check(send(Action.WATCH, Items.AIR, 0) && send(Action.CRAFT, Items.CHEST, 1) && cpu.queued() == 1, "craft a chest");
                next();
            }
            case 2 -> {
                menu.broadcastChanges();
                var view = menu.cascade();
                if (cpu.occupied() && view != null && view.target() != null && view.stages().size() == 2) {
                    cascade = true;
                    for (var stage : view.stages()) check(stage.kind() == CascadeReport.Kind.CPU, "cascade " + stage);
                    check(view.stages().getFirst().output() == Items.OAK_PLANKS && view.stages().getLast().output() == Items.CHEST, "order of the cascade");
                    check(view.parts().size() == 1 && view.parts().getFirst().item() == Items.OAK_LOG
                            && view.parts().getFirst().used() + view.parts().getFirst().need() == 2, "two logs " + view.parts());
                }
                if (!idle()) return false;
                check(cascade, "cascade seen while it ran");
                check(stock(Items.CHEST) == 1 && stock(Items.OAK_LOG) == 8 && stock(Items.OAK_PLANKS) == 0, "one chest from two logs");
                long spent = cpu.fees() - fees;
                check(spent >= 3L * cpu.dispatchCost(), "three crafts paid " + spent);
                check(cpu.knows(Items.CHEST) && cpu.knows(Items.OAK_PLANKS), "products learned");
                menu.broadcastChanges();
                balance(Map.of(), "clean bank");
                check(send(Action.DISMANTLE, Items.CHEST, 1), "split the chest");
                next();
            }
            case 3 -> {
                if (!idle()) return false;
                balance(CHEST, "chest atoms");
                check(stock(Items.CHEST) == 0 && bank.inventory().isEmpty(), "chest is gone");
                check(!cpu.knows(Items.IRON_BLOCK) && !send(Action.ATOMS, Items.IRON_BLOCK, 1), "never seen");
                check(!send(Action.ATOMS, Items.CHEST, 2) && idle(), "partial atomic request accepted");
                balance(CHEST, "refused order left the entire bill untouched");
                check(menu.execute(user, new Request(menu.containerId, Action.ATOMS, Items.CHEST, 1, menu.position, "atoms")),
                        "choose atomic route over logs");
                next();
            }
            case 4 -> {
                if (!idle()) return false;
                balance(Map.of(), "exact debit");
                check(stock(Items.CHEST) == 1 && stock(Items.OAK_LOG) == 8, "only atoms paid");
                // Nine nuggets make one whole atom of iron. The other seven stay on the shelf and the order still ends.
                check(cpu.supply(new ItemStack(Items.IRON_NUGGET, 16)) && send(Action.DISMANTLE, Items.IRON_NUGGET, 16), "sixteen nuggets");
                next();
            }
            case 5 -> {
                check(waited < 400, "loose nuggets hold the queue: " + cpu.state());
                if (!idle()) return false;
                balance(Map.of("Fe", 1), "one atom of iron");
                check(stock(Items.IRON_NUGGET) == 7 && !send(Action.DISMANTLE, Items.IRON_NUGGET, 7), "seven nuggets left");
                for (int i = 0; i < cpu.inventory().getContainerSize(); i++)
                    if (cpu.inventory().getItem(i).is(Items.IRON_NUGGET)) cpu.inventory().setItem(i, ItemStack.EMPTY);
                check(cpu.supply(new ItemStack(Items.OAK_LOG, 8)) && stock(Items.OAK_LOG) == 16, "sixteen logs");
                check(cpu.toggleAcceleration() && send(Action.CRAFT, Items.OAK_PLANKS, 64), "one group of sixteen");
                next();
            }
            case 6 -> {
                if (cpu.occupied()) check(cpu.batches() == 16 && cpu.inFlight() == 1, "group " + cpu.batches());
                if (!idle()) return false;
                check(stock(Items.OAK_PLANKS) == 64 && stock(Items.OAK_LOG) == 0 && waited < 30, "64 planks in " + waited);
                check(cpu.toggleAcceleration(), "ordinary speed");
                var insight = InsightReport.read(1, cpu, Map.of());
                check(!insight.advice().isEmpty() && insight.stations().stream().anyMatch(w -> w.item() == ModItems.QUANTUM_COMPUTER.get() && w.batches() >= 19)
                        && insight.items().stream().anyMatch(f -> f.item() == Items.OAK_LOG && f.used() == 18), "ledger " + insight);
                check(cpu.supply(new ItemStack(Items.STICK, 14)) && send(Action.CRAFT, Items.LADDER, 6), "ladders");
                check(send(Action.RESERVE, Items.STICK, 6), "rule");
                next();
            }
            case 7 -> {
                if (!cpu.occupied()) return false;
                check(stock(Items.STICK) == 0, "fourteen sticks on the bench");
                return true;
            }
            default -> throw new AssertionError("phase");
        }
        return false;
    }
    private boolean after() {
        if (!idle() || stock(Items.LADDER) == 0 || stock(Items.STICK) < 8) return false;
        check(stock(Items.LADDER) == 6, "six ladders once " + stock(Items.LADDER));
        int tray = 0;
        for (int i = QuantumComputer.INPUT_END; i < QuantumComputer.SLOT_COUNT; i++)
            if (cpu.inventory().getItem(i).is(Items.STICK)) tray += cpu.inventory().getItem(i).getCount();
        check(tray == 6 && stock(Items.STICK) == 8 && stock(Items.OAK_PLANKS) == 60, "rule filled the tray " + tray);
        open();
        check(menu.catalog().reserves().equals(Map.of(Items.STICK, 6)), "rule in the catalog");
        check(send(Action.RESERVE, Items.STICK, 0) && cpu.reserves().isEmpty(), "rule removed");
        return true;
    }
}
