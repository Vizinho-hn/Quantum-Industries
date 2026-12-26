package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.TerminalLink;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedmods.refinedstorage.common.iface.InterfaceBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;

/** A real Refined Storage network feeding the terminal, alone or beside an ME grid (-PwithAE2). */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class RefinedPreview extends FactoryScene<RefinedPreview.View> {
    enum View {
        LINK, STOCK, SEARCH, TAKE, STORE, PLANKS, RECIPE, CRAFT, COPPER, MIXED, ROD, SHARED, SPLIT, CHEST,
        STALE, REFUSED, QUEUED, OFFLINE, RECOVERED, MAP, NETWORK, AUTO, RESTOCK, AMBIGUOUS, BLACKOUT, REMOVED
    }
    private static final RefinedPreview RUN = "refined".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new RefinedPreview() : null;
    private static final BlockPos PORT = ChamberRig.REAR.above(), BANK = ChamberRig.REAR.east(5),
            DISK = PORT.north(), CORE = PORT.north(2), SECOND = ChamberRig.REAR.north();
    private static final java.util.List<Item> FILLER = java.util.List.of(Items.FLINT, Items.BONE, Items.STRING, Items.FEATHER,
            Items.LEATHER, Items.PAPER, Items.BOOK, Items.CLAY_BALL, Items.BRICK, Items.SUGAR, Items.EGG, Items.WHEAT, Items.APPLE,
            Items.CARROT, Items.POTATO, Items.BEETROOT, Items.COCOA_BEANS, Items.INK_SAC, Items.SLIME_BALL, Items.GUNPOWDER,
            Items.GLOWSTONE_DUST, Items.BLAZE_ROD, Items.GHAST_TEAR, Items.NETHER_WART, Items.MELON_SLICE, Items.KELP, Items.BAMBOO,
            Items.STICK, Items.BOWL, Items.SNOWBALL, Items.HONEYCOMB, Items.PRISMARINE_SHARD, Items.RABBIT_HIDE, Items.SPIDER_EYE,
            Items.PHANTOM_MEMBRANE, Items.CACTUS, Items.VINE, Items.LILY_PAD, Items.SUGAR_CANE, Items.PUMPKIN);
    private final boolean dual = ModList.get().isLoaded("ae2");
    private ChamberRig rig;
    private AtomicBank bank;
    private QuantumComputer desk;
    private volatile int captureAt, quotedFe;
    private View seen;
    private int step, imported;
    private boolean asked;
    private long suppliedFe, baseline, supervision;

    private RefinedPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View v) { return captureAt; }
    @Override protected int timeoutTicks() { return 2200; }
    @Override protected boolean screen(View v) { return v != View.LINK; }
    @Override protected String result() {
        return "Refined Storage" + (dual ? " + AE2" : " without AE2") + ". Withdraw, store, craft, mixed bank route, stale quote, "
                + "outage and recovery, automatic supply, two interfaces, unpowered controller, removal.";
    }

    private void rs(ServerLevel level, BlockPos pos, String name) {
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse("refinedstorage:" + name));
        check(block != Blocks.AIR, "unknown block " + name);
        place(level, pos, block);
    }
    private void faceNorth(ServerLevel level, BlockPos pos, Block block) {
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }
    /** Read the storage block's own network, so the count stays available while the port is gone. */
    private StorageNetworkComponent storage(ServerLevel level) {
        for (var pos : java.util.List.of(PORT, SECOND)) if (level.getBlockEntity(pos) instanceof InterfaceBlockEntity port)
            for (var container : port.getContainerProvider().getContainers())
                if (container.getNode().getNetwork() != null) return container.getNode().getNetwork().getComponent(StorageNetworkComponent.class);
        throw new AssertionError("no RS network");
    }
    private long stored(ServerPlayer player, Item item) { return storage(player.level()).get(new ItemResource(item)); }
    private void put(ServerPlayer player, Item item, int count) {
        check(storage(player.level()).insert(new ItemResource(item), count, Action.EXECUTE, new PlayerActor(player)) == count, "RS insert " + item);
    }
    private int freeSlots() {
        int n = 0;
        for (int i = 0; i < QuantumComputer.INPUT_END; i++) if (desk.inventory().getItem(i).isEmpty()) n++;
        return n;
    }
    private int stock(Item item) { return desk.inventory().countItem(item); }
    private long meStock(ServerPlayer player, Item item) { return dual ? MeCell.count(player.level(), item) : 0; }
    private long meteredEnergy() { return suppliedFe - bank.energy() + desk.fees() - rig.rack().cost(); }

    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        captureAt = 3000;
        if (desk != null) imported = desk.industrial().supplied();
        if (v == View.CRAFT || v == View.ROD || v == View.CHEST) {
            baseline = meteredEnergy();
            supervision = rig.rack().cost();
        }
        switch (v) {
            case LINK -> {
                rig = ChamberRig.install(player, level);
                rig.fill();
                desk = rig.desk();
                close(player);
                for (var pos : BlockPos.betweenClosed(ChamberRig.REAR.offset(-14, -1, -8), ChamberRig.REAR.offset(14, 6, -1)))
                    place(level, pos.immutable(), Blocks.AIR);
                for (var pos : BlockPos.betweenClosed(ChamberRig.REAR.offset(-5, -2, -8), ChamberRig.REAR.offset(9, -2, 1)))
                    place(level, pos.immutable(), Blocks.POLISHED_ANDESITE);
                rs(level, PORT, "interface");
                rs(level, DISK, "1k_storage_block");
                rs(level, CORE, "creative_controller");
                if (dual) MeCell.build(level);
                for (int x = 3; x <= 5; x++) place(level, ChamberRig.REAR.below().east(x), ModBlocks.DATA_BUS.get());
                faceNorth(level, BANK, ModBlocks.ATOMIC_BANK.get());
                bank = (AtomicBank) level.getBlockEntity(BANK);
                faceNorth(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                faceNorth(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                faceNorth(level, BANK.above(), ModBlocks.MATERIAL_ANALYZER.get());
                var head = bank.analyzer();
                check(head != null && head.supply(new ItemStack(Items.COPPER_INGOT))
                        && head.supply(new ItemStack(ModItems.ANALYSIS_FILM.get())), "integrated analyzer");
                SupplyLinePreview.camera(player, BANK.west(3), 6.7, 8, 13, .93);
            }
            case STOCK -> {
                check(desk.inventory().isEmpty(), "initial shelf");
                menu(player);
                put(player, Items.DIAMOND, 100);
                put(player, Items.EMERALD, 7);
            }
            case STORE -> {
                check(player.getInventory().countItem(Items.DIAMOND) == 64 && stored(player, Items.DIAMOND) == 36, "withdrawal");
                // Deposits prefer the shelf. Leave only the space it keeps for returning cargo.
                for (var item : FILLER) {
                    if (freeSlots() <= 4) break;
                    check(desk.supply(new ItemStack(item)), "filler " + item);
                }
                check(freeSlots() == 4, "shelf still has " + freeSlots());
            }
            case PLANKS -> put(player, Items.WARPED_PLANKS, 8);
            case COPPER -> {
                put(player, Items.COPPER_INGOT, 1);
                var feed = new ItemStack(Items.COPPER_INGOT, 1);
                check(bank.supply(feed) && feed.isEmpty(), "copper feed");
            }
            case SHARED -> {
                // Half of the chest comes from each place. Without AE2 the shelf stands in for the ME cell.
                put(player, Items.WARPED_PLANKS, 5);
                if (dual) MeCell.put(player, Items.WARPED_PLANKS, 3);
                else check(desk.supply(new ItemStack(Items.WARPED_PLANKS, 3)), "local planks");
            }
            case STALE, QUEUED -> {
                if (v == View.QUEUED) desk.setPaused(true);
                put(player, Items.WARPED_PLANKS, v == View.QUEUED ? 1 : 8);
            }
            case REFUSED -> rejectStale(player);
            case OFFLINE -> {
                place(level, PORT, Blocks.AIR);
                desk.setPaused(false);
            }
            case RECOVERED -> rs(level, PORT, "interface");
            case RESTOCK -> {
                check((desk.industrial().requested() & IndustrialController.AUTO) != 0, "automatic supply switch");
                put(player, Items.WARPED_PLANKS, 8);
                check(desk.reserve(Items.CHEST, 4), "standing rule");
            }
            case AMBIGUOUS -> {
                check(desk.reserve(Items.CHEST, 0), "clear rule");
                rs(level, SECOND, "interface");
            }
            case BLACKOUT -> {
                place(level, SECOND, Blocks.AIR);
                place(level, CORE, Blocks.AIR);
            }
            case REMOVED -> place(level, PORT, Blocks.AIR);
            default -> {}
        }
    }
    private void rejectStale(ServerPlayer player) {
        var menu = (ComputerMenu) player.containerMenu;
        var report = menu.cascade();
        var option = report.options().stream().filter(CascadeReport.Option::usesRefined).findFirst().orElseThrow();
        var buy = new TerminalLink.Request(menu.containerId, TerminalLink.Action.CRAFT, Items.CHEST, 1, menu.position,
                option.key(), report.revision());
        check(storage(player.level()).extract(new ItemResource(Items.WARPED_PLANKS), 1, Action.EXECUTE, new PlayerActor(player)) == 1,
                "competing extraction");
        check(!menu.execute(player, buy) && desk.queued() == 0 && stored(player, Items.WARPED_PLANKS) == 7, "changed bill approved");
        System.out.println("RS_TEST STALE a plank vanished after the preview, order refused, queue=0 RS=7");
    }
    private void verifyEnergy(View v) {
        long actual = meteredEnergy() - baseline;
        System.out.println("RS_TEST ENERGY " + v + " displayed=" + quotedFe + " actual=" + actual
                + " chamber=" + (rig.rack().cost() - supervision));
        check(actual == quotedFe, "wrong FE preview");
    }
    private boolean crafted(ServerPlayer player, int chests, int fetched) {
        if (desk.queued() != 0 || desk.occupied() || stock(Items.CHEST) != chests) return false;
        check(stored(player, Items.WARPED_PLANKS) == 0 && meStock(player, Items.WARPED_PLANKS) == 0
                && stock(Items.WARPED_PLANKS) == 0 && desk.industrial().supplied() == imported + fetched,
                "planks RS=" + stored(player, Items.WARPED_PLANKS) + " ME=" + meStock(player, Items.WARPED_PLANKS)
                        + " local=" + stock(Items.WARPED_PLANKS) + " imported=" + (desk.industrial().supplied() - imported));
        return true;
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(512);
        suppliedFe += bank.receiveEnergy(96);
        if (v == View.STOCK && age == 6) rig.open(player);
        if (captureAt != 3000) return;
        var link = TerminalLink.read(0, player, desk);
        var refined = link.refined();
        boolean ready = switch (v) {
            case LINK -> {
                if (age <= 160 || !desk.workAllowed() || !bank.installed(MatterMaterial.COPPER)) yield false;
                check(player.isSpectator() && refined.state() == TerminalLink.State.DISCONNECTED, "spectator reached the storage");
                yield true;
            }
            case STOCK -> {
                if (age < 8) yield false;
                check(refined.state() == TerminalLink.State.ONLINE && refined.stock().get(Items.DIAMOND) == 100
                        && refined.stock().get(Items.EMERALD) == 7, "RS link " + refined);
                check(link.state() == (dual ? TerminalLink.State.ONLINE : TerminalLink.State.ABSENT), "ME link " + link.state());
                System.out.println("RS_TEST LINK refined=" + refined.state() + " me=" + link.state());
                yield true;
            }
            case STORE -> {
                if (player.getInventory().countItem(Items.DIAMOND) != 0 || stored(player, Items.DIAMOND) != 100) yield false;
                check(player.containerMenu.getCarried().isEmpty() && stock(Items.DIAMOND) == 0
                        && meStock(player, Items.DIAMOND) == 0, "stored elsewhere");
                for (int i = 0; i < QuantumComputer.INPUT_END; i++) desk.inventory().setItem(i, ItemStack.EMPTY);
                System.out.println("RS_TEST WITHDRAW 64 of 100 diamonds and stored back, RS=100");
                yield true;
            }
            case PLANKS, STALE -> refined.stock().getOrDefault(Items.WARPED_PLANKS, 0L) == 8;
            case CRAFT -> {
                if (!crafted(player, 1, 8)) yield false;
                verifyEnergy(v);
                System.out.println("RS_TEST CRAFT chest from 8 RS planks");
                yield true;
            }
            case COPPER -> bank.balance(0) == 2 && refined.stock().getOrDefault(Items.COPPER_INGOT, 0L) == 1;
            case ROD -> {
                if (desk.queued() != 0 || desk.occupied() || stock(Items.LIGHTNING_ROD) != 1) yield false;
                check(stored(player, Items.COPPER_INGOT) == 0 && bank.balance(0) == 0 && stock(Items.COPPER_INGOT) == 0
                        && desk.industrial().supplied() == imported + 1, "mixed debit");
                verifyEnergy(v);
                System.out.println("RS_TEST MIXED 1 RS ingot + 2 Cu from the bank, leftovers=0");
                yield true;
            }
            case SHARED -> link.available(Items.WARPED_PLANKS) == (dual ? 8 : 5);
            case CHEST -> {
                if (!crafted(player, 2, dual ? 8 : 5)) yield false;
                verifyEnergy(v);
                System.out.println("RS_TEST SPLIT 5 RS + 3 " + (dual ? "ME" : "local") + " planks -> second chest");
                yield true;
            }
            case QUEUED -> {
                if (age == 14) {
                    var choice = CascadeReport.quote(0, desk, Items.CHEST, 1).options().stream()
                            .filter(CascadeReport.Option::usesRefined).findFirst().orElseThrow();
                    check(desk.orderRoute(Items.CHEST, 1, QuantumComputer.Mode.CRAFT, choice.key()), "queue chest");
                }
                yield age > 20 && desk.queued() == 1 && stored(player, Items.WARPED_PLANKS) == 8;
            }
            case OFFLINE -> {
                if (age < 60) yield false;
                check(refined.state() == TerminalLink.State.DISCONNECTED && refined.stock().isEmpty()
                        && desk.queued() == 1 && !desk.occupied() && stock(Items.CHEST) == 2
                        && desk.industrial().supplied() == imported, "outage " + refined.state());
                System.out.println("RS_TEST OFFLINE order kept, nothing imported, state=" + desk.state());
                yield true;
            }
            case RECOVERED -> {
                if (!crafted(player, 3, 8)) yield false;
                System.out.println("RS_TEST RECOVERED third chest after reconnecting");
                yield true;
            }
            case RESTOCK -> {
                if (desk.queued() != 0 || desk.occupied() || stock(Items.CHEST) != 4) yield false;
                check(stored(player, Items.WARPED_PLANKS) == 0 && desk.industrial().supplied() == imported + 8
                        && desk.industrial().status() == IndustrialController.Status.OFF, "automatic " + desk.industrial().status());
                System.out.println("RS_TEST AUTO standing rule fetched 8 RS planks, status=" + desk.industrial().status());
                yield true;
            }
            case AMBIGUOUS, BLACKOUT, REMOVED -> {
                if (age < 45) yield false;
                var expected = v == View.AMBIGUOUS ? TerminalLink.State.AMBIGUOUS : v == View.BLACKOUT
                        ? TerminalLink.State.OFFLINE : TerminalLink.State.DISCONNECTED;
                check(refined.state() == expected && refined.stock().isEmpty(), "expected " + expected + " got " + refined.state());
                check(TerminalLink.extract(player, desk, Items.DIAMOND, 1) == 0
                        && TerminalLink.insert(player, desk, Items.GOLD_NUGGET, 1) == (dual ? 1 : 0), "moved items through a closed link");
                System.out.println("RS_TEST " + v + " state=" + refined.state() + ", nothing leaves");
                yield true;
            }
            default -> true;
        };
        if (ready) captureAt = age + 20;
        check(age < 700, "timeout " + desk.state() + " " + desk.hint() + " refined=" + refined + " bank=" + bank.balances());
    }
    private boolean quote(Minecraft game, ComputerMenu m, Item item, java.util.function.Predicate<CascadeReport.Option> wanted,
                          CascadeReport.Supply expected) {
        if (step++ == 0) { TerminalHand.recipe(game, item); return false; }
        var report = m.cascade();
        check(step < 140, "wanted " + item + ", got " + report);
        if (report == null || report.target() == null || report.target().serial() != 0 || report.target().item() != item
                || step < 6 || report.options().stream().noneMatch(wanted)) return false;
        var option = report.options().stream().filter(wanted).findFirst().orElseThrow();
        System.out.println("RS_TEST QUOTE " + option);
        check(option.sources().equals(java.util.List.of(expected)), "wrong sources " + option.sources());
        quotedFe = option.energy();
        if (report.options().size() > 1)
            TerminalHand.click(game, 265, 81 + 28*report.options().indexOf(option), TerminalHand.LEFT, 0);
        return true;
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m)
                || m.report() == null || m.catalog() == null || m.link() == null) return false;
        TerminalHand.park(game);
        if (seen != v) { seen = v; step = 0; }
        var refined = m.link().refined();
        switch (v) {
            case STOCK -> { return refined.stock().getOrDefault(Items.DIAMOND, 0L) == 100; }
            case SEARCH -> TerminalHand.find(game, Items.DIAMOND);
            case TAKE -> {
                if (m.getCarried().isEmpty()) {
                    if (game.player.getInventory().countItem(Items.DIAMOND) == 64) return true;
                    if (!asked) TerminalHand.cell(game, 0, TerminalHand.LEFT, 0);
                    asked = true;
                } else TerminalHand.click(game, 80, 184, TerminalHand.LEFT, 0);
                return false;
            }
            case STORE -> {
                if (step == 0) { TerminalHand.click(game, 80, 184, TerminalHand.LEFT, 0); step = 1; return false; }
                if (step == 1) {
                    if (m.getCarried().isEmpty()) return false;
                    TerminalHand.cell(game, 0, TerminalHand.LEFT, 0);
                    step = 2;
                }
                return m.getCarried().isEmpty();
            }
            case RECIPE, STALE -> {
                if (refined.stock().getOrDefault(Items.WARPED_PLANKS, 0L) != 8) return false;
                return quote(game, m, Items.CHEST, CascadeReport.Option::usesRefined,
                        new CascadeReport.Supply(Items.WARPED_PLANKS, 0, 0, 0, 8));
            }
            case MIXED -> { return quote(game, m, Items.LIGHTNING_ROD, CascadeReport.Option::mixed,
                    new CascadeReport.Supply(Items.COPPER_INGOT, 0, 0, 2, 1)); }
            case SPLIT -> { return quote(game, m, Items.CHEST, CascadeReport.Option::usesRefined,
                    new CascadeReport.Supply(Items.WARPED_PLANKS, dual ? 0 : 3, dual ? 3 : 0, 0, 5)); }
            case CRAFT, ROD, CHEST -> {
                if (step++ > 0) return true;
                if (BiofuelPanelPreview.find(game, "terminal.make") == null) { step = 0; return false; }
                press(game, "terminal.make");
            }
            case MAP -> press(game, "cpu.network");
            case NETWORK -> {
                TerminalHand.device(game, dual ? 2 : 1);
                check(BiofuelPanelPreview.find(game, "terminal.auto") != null, "RS panel without the supply switch");
            }
            case AUTO -> press(game, "terminal.auto");
            default -> {}
        }
        return true;
    }
}
