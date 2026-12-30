package br.com.quantumindustries.qa;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.TerminalLink;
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
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;

/** Dedicated ME interface and storage cell next to the real chamber and four-part atomic bank. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MeRoutePreview extends FactoryScene<MeRoutePreview.View> {
    enum View {
        LINK, STOCK, RECIPE, ROD, LOAD, EXTRA, SECOND, AMETHYST, LENS, SPYGLASS,
        PREPARE, SELECT, QUEUED, OFFLINE, RECOVERED, SPLIT, ECHO, DIAMOND, PLANKS, CHEST, THREE, ALL_SOURCES, RESULT, RULE_OFF, RESTOCK, SHORT, BATCH, FOUR, CYCLE, UNPACK
    }
    private static final MeRoutePreview RUN = "me_routes".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new MeRoutePreview() : null;
    private static final BlockPos PORT = ChamberRig.REAR.above(), BANK = ChamberRig.REAR.east(5);
    private ChamberRig rig;
    private AtomicBank bank;
    private QuantumComputer desk;
    private volatile int captureAt;
    private View seen;
    private int step;
    private boolean partial, seeded, unpacking;
    private int removedAt;
    private long suppliedFe, baseline, supervision;
    private volatile int quotedFe;

    private MeRoutePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View v) { return captureAt; }
    @Override protected int timeoutTicks() { return 2200; }
    @Override protected boolean screen(View v) { return v != View.LINK; }
    @Override protected String result() { return "ME + atomic bank. Manual, mixed, automatic, recovery, energy, stale quotes, catalysts and bulk orders."; }

    private void ae(ServerLevel level, BlockPos pos, String name) {
        faceNorth(level, pos, BuiltInRegistries.BLOCK.getValue(Identifier.parse("ae2:" + name)));
    }
    private void faceNorth(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        else if (state.hasProperty(BlockStateProperties.FACING))
            state = state.setValue(BlockStateProperties.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
    }
    private long stored(ServerPlayer player, Item item) {
        var node = GridHelper.getNodeHost(player.level(), PORT.west()).getGridNode(Direction.SOUTH);
        return node.getGrid().getStorageService().getInventory().getAvailableStacks().get(AEItemKey.of(item));
    }
    private void put(ServerPlayer player, Item item, int count) {
        var node = GridHelper.getNodeHost(player.level(), PORT).getGridNode(Direction.SOUTH);
        check(node.isActive(), "inactive ME port");
        var storage = node.getGrid().getStorageService().getInventory();
        check(storage.insert(AEItemKey.of(item), count, Actionable.MODULATE, IActionSource.ofPlayer(player)) == count, "drive insert");
    }
    private int stock(Item item) { return desk.inventory().countItem(item); }
    private void supply(int count) {
        var feed = new ItemStack(Items.COPPER_INGOT, count);
        check(bank.supply(feed) && feed.isEmpty(), "copper feed");
    }
    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        captureAt = 3000;
        if (v == View.ROD || v == View.SECOND || v == View.SPYGLASS || v == View.QUEUED
                || v == View.DIAMOND || v == View.RESULT || v == View.FOUR) {
            baseline = meteredEnergy();
            supervision = rig.rack().cost();
        }
        switch (v) {
            case LINK -> {
                rig = ChamberRig.install(player, level);
                rig.fill();
                desk = rig.desk();
                close(player);
                // Give the camera a clear line to the rear data port in the disposable workshop.
                for (var pos : BlockPos.betweenClosed(ChamberRig.REAR.offset(-14, -1, -8), ChamberRig.REAR.offset(14, 6, -1)))
                    place(level, pos.immutable(), Blocks.AIR);
                for (var pos : BlockPos.betweenClosed(ChamberRig.REAR.offset(-5, -2, -8), ChamberRig.REAR.offset(9, -2, 1)))
                    place(level, pos.immutable(), Blocks.POLISHED_ANDESITE);
                for (int x : new int[]{-13, 13}) for (int y = -1; y <= 5; y++)
                    place(level, ChamberRig.ORIGIN.offset(x, y, 8), Blocks.AIR);
                ae(level, PORT, "interface");
                ae(level, PORT.west(), "drive");
                ae(level, PORT.west().above(), "creative_energy_cell");
                var drive = (DriveBlockEntity) level.getBlockEntity(PORT.west());
                drive.getInternalInventory().setItemDirect(0, new ItemStack(
                        BuiltInRegistries.ITEM.getValue(Identifier.parse("ae2:item_storage_cell_1k"))));
                for (int x = 3; x <= 5; x++) place(level, ChamberRig.REAR.below().east(x), ModBlocks.DATA_BUS.get());
                faceNorth(level, BANK, ModBlocks.ATOMIC_BANK.get());
                bank = (AtomicBank) level.getBlockEntity(BANK);
                faceNorth(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                faceNorth(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                for (var arm : java.util.List.of(bank.armPos(false), bank.armPos(true)))
                    if (level.getBlockState(arm.below()).isAir()) place(level, arm.below(), Blocks.POLISHED_ANDESITE);
                faceNorth(level, BANK.above(), ModBlocks.MATERIAL_ANALYZER.get());
                var head = bank.analyzer();
                check(head != null && head.supply(new ItemStack(Items.COPPER_INGOT))
                        && head.supply(new ItemStack(ModItems.ANALYSIS_FILM.get())), "integrated analyzer");
                SupplyLinePreview.camera(player, BANK.west(3), 6.7, 8, 13, .93);
            }
            case STOCK -> {
                check(bank.installed(MatterMaterial.COPPER) && desk.inventory().isEmpty(), "initial balances");
                menu(player);
                put(player, Items.COPPER_INGOT, 1);
                supply(1);
            }
            case LOAD -> {
                put(player, Items.COPPER_INGOT, 1);
                supply(3);
            }
            case AMETHYST -> {
                put(player, Items.AMETHYST_SHARD, 1);
                supply(1);
            }
            case PREPARE -> {
                desk.setPaused(true);
                put(player, Items.COPPER_INGOT, 1);
                supply(3);
            }
            case QUEUED -> rejectStale(player);
            case OFFLINE -> {
                verifySavedLimit(level, 2);
                place(level, PORT, Blocks.AIR);
                desk.setPaused(false);
            }
            case RECOVERED -> ae(level, PORT, "interface");
            case SPLIT -> {
                check(desk.supply(new ItemStack(Items.DIAMOND)) && desk.request(Items.DIAMOND, 1, QuantumComputer.Mode.DISMANTLE),
                        "diamond into bank");
            }
            case PLANKS -> put(player, Items.WARPED_PLANKS, 8);
            case THREE -> {
                put(player, Items.COPPER_INGOT, 1);
                check(desk.supply(new ItemStack(Items.COPPER_INGOT)), "local copper");
            }
            case RULE_OFF -> {
                put(player, Items.AMETHYST_SHARD, 1);
                supply(2);
                check(desk.industrial().requested() == 0 && desk.reserve(Items.SPYGLASS, 2)
                        && desk.reserve(Items.CHEST, 1), "two standing rules");
            }
            case RESTOCK -> desk.industrial().configure(desk, IndustrialController.AUTO);
            case SHORT -> {
                check(desk.reserve(Items.SPYGLASS, 0) && desk.reserve(Items.CHEST, 0), "clear rules");
                desk.industrial().configure(desk, 0);
                put(player, Items.COPPER_INGOT, 6);
                supply(5);
            }
            case BATCH -> supply(1);
            case CYCLE -> put(player, Items.DIAMOND, 9);
            case UNPACK -> put(player, Items.DIAMOND_BLOCK, 1);
            default -> {}
        }
    }
    private long meteredEnergy() { return suppliedFe - bank.energy() + desk.fees() - rig.rack().cost(); }
    private void rejectStale(ServerPlayer player) {
        var menu = (ComputerMenu) player.containerMenu;
        var report = menu.cascade();
        var mixed = report.options().stream().filter(CascadeReport.Option::mixed).findFirst().orElseThrow();
        var buy = new TerminalLink.Request(menu.containerId, TerminalLink.Action.CRAFT, Items.LIGHTNING_ROD, 1,
                menu.position, mixed.key(), report.revision());
        check(!menu.execute(player, new TerminalLink.Request(menu.containerId, buy.action(), buy.item(), 1,
                menu.position, mixed.key(), report.revision() + 1)), "wrong preview accepted");
        // Another consumer has just taken the last ingot, before AE2 has necessarily refreshed its display.
        check(TerminalLink.extract(player, desk, Items.COPPER_INGOT, 1) == 1, "competing extraction");
        check(!menu.execute(player, buy) && desk.queued() == 0 && bank.balance(0) == 3 && stock(Items.COPPER_INGOT) == 0,
                "changed bill approved");
        put(player, Items.COPPER_INGOT, 1);
        System.out.println("QI_TEST stale version and disappearing ME ingredient rejected, queue=0 bank=3");
    }
    private void verifySavedLimit(ServerLevel level, int remaining) {
        var registries = level.registryAccess();
        var tag = desk.saveWithoutMetadata(registries);
        var fresh = new QuantumComputer(desk.getBlockPos(), desk.getBlockState());
        fresh.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        check(fresh.queued() == 1 && fresh.order(0).route().startsWith("mixed/")
                && fresh.order(0).bankLimit().getOrDefault(Items.COPPER_INGOT, 0) == remaining, "save limit " + remaining);
        System.out.println("QI_TEST RELOAD approved copper left=" + remaining);
    }
    private long available(ServerPlayer player, Item item) {
        return TerminalLink.read(0, player, desk).stock().getOrDefault(item, 0L);
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(512);
        suppliedFe += bank.receiveEnergy(96);
        if (v == View.STOCK && age == 6) rig.open(player);
        if (captureAt != 3000) return;
        boolean idle = desk.queued() == 0 && !desk.occupied();
        boolean ready = switch (v) {
            case LINK -> age > 160 && desk.workAllowed() && bank.balance(0) == 1;
            case STOCK, LOAD -> bank.balance(0) == (v == View.STOCK ? 2 : 3)
                    && TerminalLink.read(0, player, desk).stock().getOrDefault(Items.COPPER_INGOT, 0L) == 1;
            case AMETHYST -> bank.balance(0) == 2 && available(player, Items.AMETHYST_SHARD) == 1;
            case SPYGLASS -> {
                if (!idle || stock(Items.SPYGLASS) != 1) yield false;
                check(stored(player, Items.AMETHYST_SHARD) == 0 && bank.balance(0) == 0
                        && stock(Items.COPPER_INGOT) == 0 && stock(Items.AMETHYST_SHARD) == 0
                        && desk.industrial().supplied() == 3, "bad telescope bill");
                System.out.println("QI_TEST SPYGLASS 1 shard from ME + 2 Cu, leftovers=0");
                yield true;
            }
            case PREPARE -> bank.balance(0) == 3 && available(player, Items.COPPER_INGOT) == 1;
            case QUEUED -> desk.queued() == 1 && !desk.occupied() && stored(player, Items.COPPER_INGOT) == 1;
            case OFFLINE -> {
                if (age < 50) yield false;
                check(desk.queued() == 1 && !desk.occupied() && bank.balance(0) == 3 && stock(Items.LIGHTNING_ROD) == 2
                        && stored(player, Items.COPPER_INGOT) == 1 && desk.industrial().supplied() == 3,
                        "unapproved atomic draw during outage");
                System.out.println("QI_TEST OFFLINE queue=1 rods=2 ME=1 bank=3 imported=3 state=" + desk.state());
                yield true;
            }
            case RECOVERED -> {
                if (!partial && desk.queued() == 1 && desk.order(0).bankLimit().getOrDefault(Items.COPPER_INGOT, 0) == 1) {
                    verifySavedLimit(level, 1);
                    partial = true;
                }
                if (!idle || stock(Items.LIGHTNING_ROD) != 3) yield false;
                check(partial && stored(player, Items.COPPER_INGOT) == 0 && bank.balance(0) == 1
                        && desk.industrial().supplied() == 4 && stock(Items.COPPER_INGOT) == 0, "recovery debit");
                System.out.println("QI_TEST RECOVERED rods=3 ME=0 bank=1 imported=4");
                yield true;
            }
            case SPLIT -> {
                if (!idle || !desk.knows(Items.DIAMOND) || stock(Items.DIAMOND) != 0) yield false;
                if (!seeded) {
                    check(!desk.orderRoute(Items.DIAMOND, 1, QuantumComputer.Mode.ATOMS, "atoms")
                            && desk.queued() == 0, "diamond without catalyst");
                    System.out.println("QI_TEST no condensate rejected, bank=" + bank.balances());
                    put(player, ModItems.ECHO_CONDENSATE.get(), 1);
                    seeded = true;
                }
                yield available(player, ModItems.ECHO_CONDENSATE.get()) == 1;
            }
            case DIAMOND -> {
                if (!idle || stock(Items.DIAMOND) != 1) yield false;
                check(desk.industrial().supplied() == 5 && stored(player, ModItems.ECHO_CONDENSATE.get()) == 0
                        && stock(ModItems.ECHO_CONDENSATE.get()) == 0 && bank.stack(AtomicBank.CATALYST).isEmpty()
                        && bank.balances().values().stream().mapToInt(Integer::intValue).sum() == 1,
                        "echo balance " + bank.balances());
                System.out.println("QI_TEST DIAMOND 1 ME condensate + bank carbon, bank=" + bank.balances());
                yield true;
            }
            case PLANKS -> available(player, Items.WARPED_PLANKS) == 8;
            case CHEST -> {
                if (age == 4) {
                    var choice = CascadeReport.quote(0, desk, Items.CHEST, 1).options().stream()
                            .filter(opt -> opt.key().startsWith("grid/") && opt.usesMe()).findFirst().orElseThrow();
                    check(desk.orderRoute(Items.CHEST, 1, QuantumComputer.Mode.CRAFT, choice.key()), "choose chest");
                }
                if (age < 5 || !idle || stock(Items.CHEST) != 1) yield false;
                check(desk.industrial().supplied() == 13 && stored(player, Items.WARPED_PLANKS) == 0
                        && stock(Items.WARPED_PLANKS) == 0 && bank.balance(0) == 1, "chest debit");
                System.out.println("QI_TEST CHEST 8 warped planks from ME, bank untouched");
                yield true;
            }
            case THREE -> available(player, Items.COPPER_INGOT) == 1 && stock(Items.COPPER_INGOT) == 1;
            case RESULT -> {
                if (!idle || stock(Items.LIGHTNING_ROD) != 4) yield false;
                check(stock(Items.COPPER_INGOT) == 0 && bank.balance(0) == 0 && stored(player, Items.COPPER_INGOT) == 0
                        && desk.industrial().supplied() == 14, "local/ME/atoms");
                System.out.println("QI_TEST three sources 1 local + 1 ME + 1 Cu -> fourth rod, no leftovers");
                yield true;
            }
            case RULE_OFF -> {
                if (age < 68 || bank.balance(0) != 2) yield false;
                check(stock(Items.SPYGLASS) == 1 && desk.stocked(Items.SPYGLASS) == 0
                        && stored(player, Items.AMETHYST_SHARD) == 1 && desk.industrial().supplied() == 14,
                        "auto-supply disabled");
                System.out.println("QI_TEST rule off: 1 spyglass in tray, shard still on drive, 2 Cu in bank");
                yield true;
            }
            case RESTOCK -> {
                if (!idle || stock(Items.SPYGLASS) != 2 || desk.stocked(Items.SPYGLASS) != 0) yield false;
                check(stored(player, Items.AMETHYST_SHARD) == 0 && bank.balance(0) == 0
                        && stock(Items.COPPER_INGOT) == 0 && desk.industrial().supplied() == 15
                        && stock(Items.CHEST) == 1 && desk.stocked(Items.CHEST) == 0, "automatic restock");
                System.out.println("QI_TEST automatic restock: 2 spyglasses and chest in tray, ME=0 bank=0 imported=15");
                yield true;
            }
            case SHORT -> {
                if (bank.balance(0) != 5 || available(player, Items.COPPER_INGOT) != 6) yield false;
                check(CascadeReport.quote(0, desk, Items.LIGHTNING_ROD, 4).options().isEmpty()
                        && !desk.orderRoute(Items.LIGHTNING_ROD, 4, QuantumComputer.Mode.CRAFT, "mixed/grid/minecraft:lightning_rod")
                        && stored(player, Items.COPPER_INGOT) == 6 && desk.queued() == 0 && bank.balance(0) == 5,
                        "incomplete batch started");
                System.out.println("QI_TEST 4 rods with 11/12 units refused, 6 ME + 5 Cu untouched");
                yield true;
            }
            case BATCH -> bank.balance(0) == 6;
            case FOUR -> {
                if (!idle || stock(Items.LIGHTNING_ROD) != 8) yield false;
                check(stored(player, Items.COPPER_INGOT) == 0 && bank.balance(0) == 0 && stock(Items.COPPER_INGOT) == 0
                        && desk.industrial().supplied() == 21, "batch balance");
                System.out.println("QI_TEST BATCH 6 ME + 6 Cu -> 4 new rods, 8 total, ME=0 bank=0 local=0");
                yield true;
            }
            case CYCLE -> {
                if (age < 15 || available(player, Items.DIAMOND) != 9) yield false;
                var quote = CascadeReport.quote(0, desk, Items.DIAMOND, 1);
                check(quote.options().isEmpty() && desk.queued() == 0 && stock(Items.DIAMOND) == 1
                        && stored(player, Items.DIAMOND) == 9, "finished items used in a loop " + quote.options());
                System.out.println("QI_TEST CYCLE 9 diamonds on ME cannot count as a new diamond through a block");
                yield true;
            }
            case UNPACK -> {
                if (!unpacking && available(player, Items.DIAMOND_BLOCK) == 1 && age >= 15) {
                    var choice = CascadeReport.quote(0, desk, Items.DIAMOND, 1).options().stream()
                            .filter(opt -> opt.key().startsWith("grid/") && opt.output() == 9).findFirst().orElseThrow();
                    check(choice.sources().equals(java.util.List.of(new CascadeReport.Supply(Items.DIAMOND_BLOCK, 0, 1, 0)))
                            && desk.orderRoute(Items.DIAMOND, 1, QuantumComputer.Mode.CRAFT, choice.key()), "real block");
                    check(TerminalLink.extract(player, desk, Items.DIAMOND_BLOCK, 1) == 1, "competing block extraction");
                    unpacking = true;
                    removedAt = age;
                    yield false;
                }
                if (unpacking && age == removedAt + 55) {
                    check(desk.queued() == 1 && !desk.occupied() && stored(player, Items.DIAMOND) == 9
                            && stock(Items.DIAMOND) == 1 && desk.industrial().supplied() == 21, "imported the product");
                    put(player, Items.DIAMOND_BLOCK, 1);
                    System.out.println("QI_TEST WAITING missing block did not pull finished diamonds");
                }
                if (!unpacking || !idle || stock(Items.DIAMOND) != 10) yield false;
                check(stored(player, Items.DIAMOND) == 9 && stored(player, Items.DIAMOND_BLOCK) == 0
                        && desk.industrial().supplied() == 22, "unpack balance");
                System.out.println("QI_TEST UNPACK actual block consumed, existing 9 ME diamonds untouched, 9 new + 1 local");
                yield true;
            }
            case ROD, SECOND -> {
                int n = v == View.ROD ? 1 : 2;
                if (!idle || stock(Items.LIGHTNING_ROD) != n) yield false;
                long me = stored(player, Items.COPPER_INGOT);
                System.out.println("QI_TEST " + v + " rods=" + n + " ME=" + me + " bank=" + bank.balance(0)
                        + " imported=" + desk.industrial().supplied() + " local=" + stock(Items.COPPER_INGOT));
                check(me == 0 && bank.balance(0) == n - 1 && stock(Items.COPPER_INGOT) == 0
                        && desk.industrial().supplied() == n, "wrong copper sources");
                yield true;
            }
            default -> true;
        };
        if (ready) {
            if (v == View.ROD || v == View.SECOND || v == View.SPYGLASS || v == View.RECOVERED
                    || v == View.DIAMOND || v == View.RESULT || v == View.FOUR) {
                long actual = meteredEnergy() - baseline;
                System.out.println("QI_TEST ENERGY " + v + " displayed=" + quotedFe + " actual=" + actual
                        + " chamber=" + (rig.rack().cost() - supervision));
                check(actual == quotedFe, "wrong FE preview");
            }
            captureAt = age + 20;
        }
        check(age < 550, "timeout " + desk.state() + " " + desk.hint() + " bank=" + bank.balances()
                + " local=" + stock(Items.COPPER_INGOT) + " imported=" + desk.industrial().supplied());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m)
                || m.report() == null || m.catalog() == null || m.link() == null) return false;
        TerminalHand.park(game);
        if (seen != v) { seen = v; step = 0; }
        switch (v) {
            case CYCLE -> TerminalHand.find(game, Items.DIAMOND);
            case STOCK, LOAD -> {
                return m.link().state() == TerminalLink.State.ONLINE && m.link().stock().getOrDefault(Items.COPPER_INGOT, 0L) == 1;
            }
            case RECIPE, EXTRA, SELECT, ALL_SOURCES -> {
                if (step++ == 0) { TerminalHand.recipe(game, Items.LIGHTNING_ROD); return false; }
                var report = m.cascade();
                check(step < 110, "wanted rod, got " + (report == null ? null : report.target()));
                if (report == null || report.target() == null || report.target().serial() != 0
                        || report.target().item() != Items.LIGHTNING_ROD || step < 6) return false;
                System.out.println("QI_TEST " + v + " " + report.options());
                var mixed = report.options().stream().filter(opt -> opt.mixed()).findFirst().orElse(null);
                check(mixed != null, "no mixed route " + report);
                quotedFe = mixed.energy();
                check(mixed.sources().size() == 1 && mixed.sources().getFirst().item() == Items.COPPER_INGOT
                        && mixed.sources().getFirst().me() == 1 && mixed.sources().getFirst().bank() == (v == View.ALL_SOURCES ? 1 : 2)
                        && mixed.sources().getFirst().local() == (v == View.ALL_SOURCES ? 1 : 0), "wrong preview " + mixed);
                if (report.options().size() > 1) {
                    check(BiofuelPanelPreview.find(game, "terminal.make") == null, "route implicitly chosen");
                    TerminalHand.click(game, 265, 81 + 28*report.options().indexOf(mixed), TerminalHand.LEFT, 0);
                }
            }
            case LENS, ECHO -> {
                var item = v == View.LENS ? Items.SPYGLASS : Items.DIAMOND;
                if (step++ == 0) { TerminalHand.recipe(game, item); return false; }
                var report = m.cascade();
                check(step < 110, "wanted " + item + " got " + (report == null ? null : report.target()));
                if (report == null || report.target() == null || report.target().serial() != 0
                        || report.target().item() != item || step < 6) return false;
                System.out.println("QI_TEST " + v + " " + report.options());
                var choice = report.options().stream().filter(opt -> v == View.LENS ? opt.mixed() : opt.atomic())
                        .findFirst().orElseThrow(() -> new AssertionError("route missing " + report));
                quotedFe = choice.energy();
                var required = v == View.LENS ? Items.AMETHYST_SHARD : ModItems.ECHO_CONDENSATE.get();
                check(choice.sources().stream().anyMatch(src -> src.me() == 1 && src.item() == required)
                        && (v != View.LENS || choice.sources().stream().anyMatch(src -> src.bank() == 2 && src.item() == Items.COPPER_INGOT)),
                        "wrong ingredient breakdown");
                if (report.options().size() > 1)
                    TerminalHand.click(game, 265, 81 + 28*report.options().indexOf(choice), TerminalHand.LEFT, 0);
            }
            case BATCH -> {
                if (step++ == 0) {
                    TerminalHand.recipe(game, Items.LIGHTNING_ROD);
                    TerminalHand.click(game, 149, 94, TerminalHand.LEFT, 0);
                    return false;
                }
                var report = m.cascade();
                check(step < 180, "batch preview " + report);
                if (report == null || report.target() == null || report.target().item() != Items.LIGHTNING_ROD
                        || report.target().serial() != 0 || report.target().total() != 4 || report.options().isEmpty()) return false;
                var choice = report.options().getFirst();
                check(choice.mixed() && choice.sources().equals(java.util.List.of(new CascadeReport.Supply(
                        Items.COPPER_INGOT, 0, 6, 6))) && choice.output() == 4, "batch quote " + choice);
                quotedFe = choice.energy();
            }
            case ROD, SECOND, SPYGLASS, QUEUED, DIAMOND, RESULT, FOUR -> {
                if (BiofuelPanelPreview.find(game, "terminal.make") == null) return false;
                if (step++ == 0) press(game, "terminal.make");
                check(BiofuelPanelPreview.find(game, "terminal.view.0") != null, "lost stock grid");
            }
            default -> {}
        }
        return true;
    }
}
