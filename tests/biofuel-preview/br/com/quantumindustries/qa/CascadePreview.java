package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.TerminalHand.LEFT;
import static br.com.quantumindustries.qa.TerminalHand.RIGHT;

/** Silicon chain ordered with the mouse wheel, watched step by step, then taken apart and rebuilt from atoms. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CascadePreview extends FactoryScene<CascadePreview.View> {
    enum View { BUILD, STORAGE, HANDS, CRAFTABLE, DIALOG, QUEUED, CASCADE, STATION, DEVICE, CPU, DONE, BANK, SPLIT, FORMULA, ASSEMBLE, REBUILT,
        ENERGY, ITEMS, WAITS, MAP, BENCH, COMPUTER }
    private static final CascadePreview RUN = "cascade".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new CascadePreview() : null;
    private static final BlockPos CELL = ChamberRig.REAR.west(2), COLD = ChamberRig.REAR.west(3), BOARD = ChamberRig.REAR.east(2),
            BANK = ChamberRig.REAR.east(5);
    private ChamberRig rig;
    private AtomicBank bank;
    private QuantumComputer desk;
    private volatile boolean shot;
    private volatile int racks, chests;
    private View seen;
    private int step;
    private CascadePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View v) { return shot ? 14 : 3000; }
    @Override protected int timeoutTicks() { return 1400; }
    @Override protected boolean screen(View v) { return v != View.BUILD; }
    @Override protected String result() {
        return "Direct take and store, wheel order, stock search preserved, manual tracking, four live steps, station detail, split, formula, rebuild, measured advice.";
    }
    private int[] near;
    private static ItemLike rack() { return ModItems.MEMORY_RACK.get(); }
    private void feed(ItemLike item, int n) {
        var stack = new ItemStack(item, n);
        check(desk.supply(stack) && stack.isEmpty(), "stock " + item);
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
                var floor = ChamberRig.REAR.below();
                for (int x = 3; x <= 5; x++) place(level, floor.east(x), ModBlocks.DATA_BUS.get());
                // The exchanger stands on ice, so its cable comes from behind.
                place(level, floor.west(3), Blocks.PACKED_ICE);
                for (var pos : new BlockPos[]{floor.west(2).north(), floor.west(3).north(), COLD.north()})
                    place(level, pos, ModBlocks.DATA_BUS.get());
                place(level, CELL, Station.ELECTROLYTIC_CELL.block());
                place(level, COLD, Station.HEAT_EXCHANGER.block());
                place(level, BOARD, Station.CIRCUIT_ENGRAVER.block());
                place(level, BANK, ModBlocks.ATOMIC_BANK.get());
                bank = (AtomicBank) level.getBlockEntity(BANK);
                place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                feed(ModItems.QUARTZ_GRIT.get(), 8);
                feed(ModItems.GALVANIC_ELECTROLYTE.get(), 4);
                feed(ModItems.NITROGEN_CYLINDER.get(), 1);
                feed(Items.COPPER_INGOT, 6);
                feed(ModItems.INVAR_FRAME.get(), 1);
                feed(Items.OAK_LOG, 20);
                // A chest is worth whole atoms even alone, so it can be rebuilt from its own remains.
                feed(Items.CHEST, 1);
                SupplyLinePreview.camera(player, ChamberRig.ORIGIN, 11.6, 156, 12, 1.5);
            }
            case STORAGE -> menu(player);
            case QUEUED -> check(stock(ModItems.QUARTZ_GRIT.get()) == 8 && player.getInventory().isEmpty(), "hands kept something");
            case SPLIT -> check(atoms() == 0, "atoms from nowhere");
            case BENCH -> {
                for (var it : java.util.List.of(Items.OAK_PLANKS, Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.DIAMOND,
                        Items.EMERALD, Items.LAPIS_LAZULI, Items.QUARTZ, Items.COAL, Items.GLASS, Items.OBSIDIAN, Items.BRICKS))
                    desk.supply(new ItemStack(it, 64));
                var bag = player.getInventory();
                int n = 0;
                for (var it : java.util.List.of(Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.TORCH, Items.BREAD, Items.STONE, Items.OAK_LOG))
                    bag.setItem(n++, new ItemStack(it));
                var hub = (br.com.quantumindustries.facility.Cabinet) rig.rack();
                hub.swapModule(br.com.quantumindustries.facility.CabinetModule.OVERCLOCK, new ItemStack(ModItems.OVERCLOCK_CARTRIDGE.get()));
                hub.swapModule(br.com.quantumindustries.facility.CabinetModule.FACTORY, new ItemStack(ModItems.FACTORY_DISK.get()));
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(512);
        bank.receiveEnergy(96);
        for (var pos : new BlockPos[]{CELL, COLD, BOARD}) ((PlantBlockEntity) level.getBlockEntity(pos)).receiveEnergy(64);
        if (v == View.STORAGE && age == 6) rig.open(player);
        racks = stock(rack());
        chests = stock(Items.CHEST);
        boolean idle = desk.queued() == 0 && !desk.occupied();
        shot |= switch (v) {
            case BUILD -> age > 155 && desk.workAllowed() && bank.energy() > 8000;
            case STORAGE -> age > 30;
            case DONE -> {
                if (!idle) yield false;
                check(racks == 2 && desk.knows(rack().asItem()) && desk.knows(ModItems.ETCHED_PROCESSOR.get()), "racks " + racks);
                check(stock(ModItems.QUARTZ_GRIT.get()) + 2 * (8 - stock(ModItems.GALVANIC_ELECTROLYTE.get()) - 4) == 8
                        && stock(ModItems.INVAR_FRAME.get()) == 0, "silicon balance");
                System.out.println("QI_TEST two memory racks through " + desk.operations() + " batches, fees " + desk.fees());
                yield true;
            }
            case FORMULA -> {
                if (!idle || chests != 0) yield false;
                check(atoms() > 0, "no atoms");
                yield true;
            }
            case REBUILT -> {
                if (!idle || chests != 1) yield false;
                check(atoms() == 0, "atoms left " + bank.balances());
                System.out.println("QI_TEST one chest split and rebuilt, bank empty again");
                yield true;
            }
            default -> true;
        };
        check(age < 900, "stalled " + desk.state() + " " + desk.hint() + " " + desk.operations() + " " + bank.reason());
    }
    private static CascadeReport.Stage running(ComputerMenu m, CascadeReport.Kind kind) {
        if (m.cascade() == null || m.cascade().target() == null || m.cascade().target().serial() == 0) return null;
        for (var stage : m.cascade().stages()) if (stage.kind() == kind && stage.phase() == CascadeReport.Phase.RUNNING) return stage;
        return null;
    }
    private void stillInStock(Minecraft game, ItemLike item) {
        String id = BuiltInRegistries.ITEM.getKey(item.asItem()).toString();
        check(BiofuelPanelPreview.find(game, "terminal.view.0") != null
                && game.screen.children().stream().anyMatch(widget -> widget instanceof EditBox field && id.equals(field.getValue())),
                "order did not preserve the stock grid and search for " + id);
    }
    private static boolean quoted(ComputerMenu m, ItemLike item) {
        return m.cascade() != null && m.cascade().target() != null && m.cascade().target().serial() == 0
                && m.cascade().target().item() == item.asItem();
    }
    /** Drop, swap and hotbar keys belong to the search while it is focused, and to the slot otherwise. */
    private void typing(Minecraft game, ItemLike item) {
        var slot = game.player.containerMenu.slots.stream().filter(s -> s.getItem().is(item.asItem())).findFirst().orElseThrow();
        TerminalHand.search(game, "");
        for (int key : new int[]{GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_3}) {
            TerminalHand.over(game, slot, key);
            check(slot.getItem().getCount() == 8, "typing in the search moved the item: key " + key);
        }
        TerminalHand.over(game, slot, GLFW.GLFW_KEY_ENTER);
        TerminalHand.over(game, slot, GLFW.GLFW_KEY_F);
        check(game.player.getOffhandItem().getCount() == 8 && !slot.hasItem(), "the swap key stopped working outside the search");
        TerminalHand.over(game, slot, GLFW.GLFW_KEY_F);
        check(slot.getItem().getCount() == 8, "swap back");
        System.out.println("QI_TEST search keys leave the slot alone");
    }
    /** Every move waits for what the server answered to the one before. */
    private boolean hands(Minecraft game, ComputerMenu m) {
        int held = m.getCarried().getCount();
        var grit = ModItems.QUARTZ_GRIT.get();
        switch (step) {
            case 0 -> { TerminalHand.find(game, grit); TerminalHand.cell(game, 0, LEFT, 0); }
            case 1 -> { if (held != 8) return false; TerminalHand.cell(game, 0, LEFT, 0); }
            case 2 -> { if (held != 0) return false; TerminalHand.cell(game, 0, RIGHT, 0); }
            case 3 -> { if (held != 4) return false; TerminalHand.cell(game, 0, RIGHT, 0); }
            case 4 -> { if (held != 3) return false; TerminalHand.cell(game, 0, LEFT, 0); }
            case 5 -> { if (held != 0) return false; TerminalHand.cell(game, 0, LEFT, GLFW.GLFW_MOD_SHIFT); }
            case 6 -> {
                if (game.player.getInventory().countItem(grit) != 8) return false;
                typing(game, grit);
                TerminalHand.click(game, 80, 242, LEFT, GLFW.GLFW_MOD_SHIFT);
            }
            case 7 -> {
                if (game.player.getInventory().countItem(grit) != 0) return false;
                TerminalHand.search(game, "");
            }
            default -> { return ++step > 14; }
        }
        step++;
        return false;
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m)
                || m.report() == null || m.catalog() == null) return false;
        TerminalHand.park(game);
        if (seen != v) { seen = v; step = 0; }
        switch (v) {
            case HANDS -> { return hands(game, m); }
            case CRAFTABLE -> { press(game, "terminal.view.0"); press(game, "terminal.view.1"); }
            case DIALOG -> {
                if (step++ == 0) { press(game, "terminal.view.2"); press(game, "terminal.view.3"); TerminalHand.recipe(game, rack()); }
                if (!quoted(m, rack())) return false;
                check(m.cascade().stages().size() >= 5 && m.cascade().parts().stream().noneMatch(CascadeReport.Part::lacking),
                        "quote " + m.cascade());
            }
            case QUEUED -> {
                if (step++ == 0) press(game, "terminal.make");
                stillInStock(game, rack());
                return m.queued() > 0;
            }
            case CASCADE -> {
                if (step++ == 0) press(game, "terminal.craft");
                return running(m, CascadeReport.Kind.PLANT) != null && running(m, CascadeReport.Kind.PLANT).progress() > 20;
            }
            case STATION -> {
                var stages = m.cascade().stages();
                for (int i = 0; i < stages.size(); i++) if (stages.get(i).phase() == CascadeReport.Phase.RUNNING
                        && stages.get(i).kind() == CascadeReport.Kind.PLANT) return TerminalHand.step(game, stages.get(i).output());
                return false;
            }
            case DEVICE -> press(game, "terminal.see");
            case CPU -> {
                if (step++ == 0) press(game, "terminal.craft");
                return m.cascade() != null && m.cascade().stages().stream().anyMatch(s -> s.kind() == CascadeReport.Kind.CPU
                        && s.output() == ModItems.COPPER_WIRE.get() && s.phase() == CascadeReport.Phase.DONE);
            }
            case DONE -> {
                if (racks != 2 || m.queued() != 0 || ++step < 12) return false;
                var screen = (ComputerScreen) game.screen;
                if (step == 12) {
                    TerminalHand.click(game, 60, 200, TerminalHand.RIGHT, 0);
                    return false;
                }
                if (step == 16) {
                    // A finished branch is folded until it is clicked.
                    check(screen.spot(ModItems.COOLED_WAFER.get()) == null, "finished branch is open");
                    check(TerminalHand.step(game, ModItems.ETCHED_PROCESSOR.get()), "processor is not on the tree");
                    return false;
                }
                if (step == 20) {
                    check(screen.spot(ModItems.COOLED_WAFER.get()) != null, "click did not open the branch");
                    near = screen.spot(rack().asItem());
                    TerminalHand.drag(game, 60, 200, 25, 12);
                    return false;
                }
                if (step == 24) {
                    var moved = screen.spot(rack().asItem());
                    check(Math.abs(moved[0] - near[0] - 25) < 4 && Math.abs(moved[1] - near[1] - 12) < 4, "drag " + near[0] + "," + near[1] + " to " + moved[0] + "," + moved[1]);
                    for (int i = 0; i < 30; i++) TerminalHand.drag(game, 60, 200, -200, -200);
                    TerminalHand.wheel(game, 200, 120, 1);
                    return false;
                }
                if (step == 28) {
                    var moved = screen.spot(rack().asItem());
                    check(moved[0] > -60 && moved[1] > -120, "tree left the board");
                    TerminalHand.click(game, 60, 200, TerminalHand.RIGHT, 0);
                    return false;
                }
                if (step == 32) {
                    var back = screen.spot(rack().asItem());
                    check(Math.abs(back[0] - near[0]) < 2 && Math.abs(back[1] - near[1]) < 2, "right click did not restore the view");
                }
                return step > 40;
            }
            case BANK -> {
                press(game, "cpu.network");
                TerminalHand.machine(game, m, ModBlocks.ATOMIC_BANK.get());
            }
            case SPLIT, FORMULA, ASSEMBLE -> {
                if (v == View.FORMULA && chests != 0) return false;
                if (step == 0) {
                    if (v != View.ASSEMBLE) { press(game, "terminal.stock"); TerminalHand.recipe(game, Items.CHEST); }
                    step = 1;
                }
                if (step == 1) {
                    if (!quoted(m, Items.CHEST)) return false;
                    if (v == View.FORMULA) return m.cascade().atoms().stream().allMatch(a -> a.have() >= a.need());
                    // The button wakes up on the frame after the quote.
                    if (v == View.ASSEMBLE && BiofuelPanelPreview.find(game, "terminal.make") == null) {
                        var routes = m.cascade().options();
                        for (int i = 0; i < routes.size(); i++) if (routes.get(i).atomic())
                            TerminalHand.click(game, 265, 81 + i*28, LEFT, 0);
                        return false;
                    }
                    if (BiofuelPanelPreview.find(game, v == View.SPLIT ? "terminal.split" : "terminal.make") == null) return false;
                    press(game, v == View.SPLIT ? "terminal.split" : "terminal.make");
                    stillInStock(game, Items.CHEST);
                    press(game, "terminal.craft");
                    step = 2;
                }
                return m.cascade() != null && m.cascade().target() != null && m.cascade().target().serial() != 0;
            }
            case ENERGY -> { if (step++ == 0) press(game, "terminal.ai"); return m.insight() != null; }
            case ITEMS -> press(game, "terminal.chart.1");
            case WAITS -> press(game, "terminal.chart.2");
            case MAP -> { press(game, "cpu.network"); TerminalHand.device(game, 0); }
            case BENCH -> {
                // The result is taken with the mouse and the grid must come back full.
                if (step == 0) { press(game, "terminal.stock"); TerminalHand.search(game, ""); step++; return false; }
                if (step == 1) {
                    if (m.link() == null || m.showingFaces) return false;
                    net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new br.com.quantumindustries.orders.TerminalLink.Request(
                            m.containerId, br.com.quantumindustries.orders.TerminalLink.Action.LAYOUT, Items.AIR, 0, m.position, "minecraft:chest"));
                    step++;
                    return false;
                }
                if (step == 2) {
                    if (!m.getSlot(ComputerMenu.RESULT).hasItem()) return false;
                    TerminalHand.click(game, 188, 144, LEFT, 0);
                    step++;
                    return false;
                }
                if (step == 3) {
                    if (!m.getCarried().is(Items.CHEST)) return false;
                    TerminalHand.click(game, 152, 184, LEFT, 0);
                    step++;
                    return false;
                }
                return ++step > 20 && m.getCarried().isEmpty() && m.getSlot(ComputerMenu.RESULT).hasItem()
                        && game.player.getInventory().countItem(Items.CHEST) == 1;
            }
            case COMPUTER -> press(game, "terminal.computer");
            default -> {}
        }
        return true;
    }
}
