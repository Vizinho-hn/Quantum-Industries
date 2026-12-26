package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.production.PlantBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.TerminalHand.LEFT;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class RoutePreview extends FactoryScene<RoutePreview.View> {
    enum View { BUILD, OPEN, CHOICE, GRID, CRAFT, AGAIN, DIRECT, ASSEMBLE, ONLY, SHORT, RESTORE, COPPER, DONE, STICKS, BAMBOO, MADE, FEED, MIXED, ROD }
    private static final RoutePreview RUN = "routes".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new RoutePreview() : null;
    private static final BlockPos BANK = ChamberRig.REAR.east(5);
    private ChamberRig rig;
    private AtomicBank bank;
    private QuantumComputer desk;
    private volatile boolean shot;
    private volatile int settle;
    private View seen;
    private int step;
    private RoutePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View v) { return shot ? settle : 3000; }
    @Override protected int timeoutTicks() { return 1600; }
    @Override protected boolean screen(View v) { return v != View.BUILD; }
    @Override protected String result() {
        return "Real terminal clicks: CPU chest kept all atoms, assembler chest kept all logs, short Cu refused, archived Cu restored, two grid recipes for sticks, rod from one stored ingot + two bank Cu.";
    }
    private int stock(ItemLike item) { return desk.inventory().countItem(item.asItem()); }
    private int atoms() { return bank.balances().values().stream().mapToInt(Integer::intValue).sum(); }
    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (v) {
            case BUILD -> {
                rig = ChamberRig.install(player, level);
                rig.fill();
                desk = rig.desk();
                close(player);
                for (int x = 3; x <= 5; x++) place(level, ChamberRig.REAR.below().east(x), ModBlocks.DATA_BUS.get());
                place(level, BANK, ModBlocks.ATOMIC_BANK.get());
                bank = (AtomicBank) level.getBlockEntity(BANK);
                place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                place(level, BANK.above(), ModBlocks.MATERIAL_ANALYZER.get());
                var head = bank.analyzer();
                check(head != null && head.supply(new ItemStack(Items.COPPER_INGOT))
                        && head.supply(new ItemStack(ModItems.ANALYSIS_FILM.get())), "integrated analyzer");
                SupplyLinePreview.camera(player, BANK, 3.35, 159, 18, .95);
            }
            case OPEN -> {
                menu(player);
                check(desk.supply(new ItemStack(Items.OAK_LOG, 6)) && desk.supply(new ItemStack(Items.CHEST)), "feed");
                check(desk.request(Items.CHEST, 1, QuantumComputer.Mode.DISMANTLE), "reclaim");
            }
            case GRID -> {
                check(!desk.orderRoute(Items.CHEST, 1, QuantumComputer.Mode.CRAFT, "grid/bogus")
                        && !desk.orderRoute(Items.CHEST, 1, QuantumComputer.Mode.ATOMS, "bank")
                        && !desk.orderRoute(Items.CHEST, 1, QuantumComputer.Mode.CRAFT, ""), "invalid route");
            }
            case FEED -> check(bank.supply(new ItemStack(Items.COPPER_INGOT, 2)), "feed for components");
            case STICKS -> check(desk.supply(new ItemStack(Items.BAMBOO, 2)), "bamboo");
            case SHORT -> check(!desk.orderRoute(Items.COPPER_INGOT, 2, QuantumComputer.Mode.CRAFT, "bank")
                    && desk.queued() == 0 && bank.balance(0) == 1, "short order debited");
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(512);
        bank.receiveEnergy(96);
        if (v == View.OPEN && age == 6) rig.open(player);
        boolean idle = desk.queued() == 0 && !desk.occupied();
        if (!shot && switch (v) {
            case BUILD -> age > 155 && desk.workAllowed() && bank.balance(0) == 1;
            case OPEN -> idle && stock(Items.CHEST) == 0 && atoms() == 5;
            case CRAFT -> {
                if (!idle || stock(Items.CHEST) != 1) yield false;
                check(stock(Items.OAK_LOG) == 4 && atoms() == 5, "grid debits");
                yield true;
            }
            case ASSEMBLE -> {
                if (!idle || stock(Items.CHEST) != 2) yield false;
                check(stock(Items.OAK_LOG) == 4 && atoms() == 1 && bank.balance(0) == 1, "formula debits");
                yield true;
            }
            case FEED -> idle && bank.balance(0) == 2;
            case ROD -> {
                if (!idle || stock(Items.LIGHTNING_ROD) != 1) yield false;
                check(atoms() == 0 && stock(Items.COPPER_INGOT) == 0 && stock(Items.STICK) == 1,
                        "partial ingredients not combined");
                yield true;
            }
            case MADE -> {
                if (!idle || stock(Items.STICK) == 0) yield false;
                check(stock(Items.STICK) == 1 && stock(Items.BAMBOO) == 0 && stock(Items.OAK_LOG) == 4, "wrong grid recipe");
                yield true;
            }
            case DONE -> {
                if (!idle || stock(Items.COPPER_INGOT) != 1) yield false;
                check(atoms() == 0 && stock(Items.CHEST) == 2 && stock(Items.OAK_LOG) == 4, "final balance");
                yield true;
            }
            default -> true;
        }) {
            // Allow the menu and grid to receive the delivery before capturing their contents.
            settle = age + 16;
            shot = true;
        }
        check(age < 580, "stalled " + desk.state() + " " + desk.hint() + " " + bank.balances() + " chests " + stock(Items.CHEST));
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m)
                || m.report() == null || m.catalog() == null) return false;
        TerminalHand.park(game);
        if (seen != v) { seen = v; step = 0; }
        var report = m.cascade();
        var item = v.ordinal() < View.ONLY.ordinal() ? Items.CHEST : Items.COPPER_INGOT;
        switch (v) {
            case MIXED -> {
                // Change the search from an open quote. Ctrl+F must not buy the first item.
                if (step++ == 0) { TerminalHand.recipe(game, Items.STICK); return false; }
                if (step == 2) { TerminalHand.recipe(game, Items.LIGHTNING_ROD); return false; }
                if (report == null || report.target() == null || report.target().item() != Items.LIGHTNING_ROD
                        || report.target().serial() != 0 || step < 5) return false;
                check(report.options().size() == 1 && report.options().getFirst().mixed(), "hybrid " + report);
            }
            case STICKS -> {
                if (step++ == 0) { TerminalHand.recipe(game, Items.STICK); return false; }
                if (report == null || report.target() == null || report.target().item() != Items.STICK
                        || report.target().serial() != 0 || step < 5) return false;
                check(report.options().size() >= 2 && BiofuelPanelPreview.find(game, "terminal.make") == null,
                        "two grid recipes " + report.options());
            }
            case BAMBOO -> {
                int i = 0;
                while (i < report.options().size()
                        && report.options().get(i).inputs().getFirst().item() != Items.BAMBOO) i++;
                check(i < report.options().size(), "no bamboo");
                TerminalHand.click(game, 265, 81 + 28*i, LEFT, 0);
            }
            case CHOICE, AGAIN, ONLY, SHORT, RESTORE -> {
                if (step++ == 0) {
                    if (v == View.SHORT || v == View.RESTORE) TerminalHand.click(game, v == View.SHORT ? 201 : 125, 74, LEFT, 0);
                    else TerminalHand.recipe(game, item);
                    return false;
                }
                if (report == null || report.target() == null || report.target().serial() != 0
                        || report.target().item() != item || report.target().total() != (v == View.SHORT ? 2 : 1) || step < 5) return false;
                boolean ready = BiofuelPanelPreview.find(game, "terminal.make") != null;
                System.out.println("QI_TEST " + v + " " + report.options());
                if (v == View.SHORT) check(report.options().isEmpty() && !ready, "shortage");
                else if (item == Items.CHEST) check(report.options().size() >= 2 && !ready, "no choice " + report);
                else check(report.options().size() == 1 && report.options().getFirst().archived() && ready, "archive " + report);
            }
            case GRID, DIRECT -> {
                var choices = report.options();
                int i = 0;
                while (i < choices.size() && choices.get(i).atomic() != (v == View.DIRECT)) i++;
                check(i < choices.size(), "no such route");
                TerminalHand.click(game, 265, 81 + 28*i, LEFT, 0);
            }
            case CRAFT, ASSEMBLE, COPPER, MADE, ROD -> {
                if (step++ == 0) press(game, "terminal.make");
                check(BiofuelPanelPreview.find(game, "terminal.view.0") != null, "stock page lost");
            }
            default -> {}
        }
        return true;
    }
}
