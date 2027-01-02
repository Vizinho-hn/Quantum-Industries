package br.com.quantumindustries.menu;

import br.com.quantumindustries.orders.IndustrialController;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.facility.CabinetModule;
import br.com.quantumindustries.facility.SuitTerminal;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.LineStock;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.CatalogReport;
import br.com.quantumindustries.orders.InsightReport;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactorySurvey;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.orders.MachineBoosts;
import br.com.quantumindustries.orders.WorkshopNetwork;
import br.com.quantumindustries.orders.RemotePanel;
import br.com.quantumindustries.orders.MachinePanel;
import br.com.quantumindustries.production.PlantBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

import static br.com.quantumindustries.orders.QuantumComputer.*;

public final class ComputerMenu extends PortConfigurationMenu {
    public static final List<Integer> AMOUNTS = List.of(1, 4, 16, 64);
    public static final int ORDER = 1000, KEEP = 2000, FORGET = 301, PAUSE = 302, RESUME = 303,
            OPEN = 304, CLOSE = 305, FACTORY = 306, ROW_ACTION = 16384;
    public static final int INDUSTRIAL = 400, ADD_CPU = 410, REMOVE_CPU = 411, PREV_CABLE = 412, NEXT_CABLE = 413;
    public static final int MAX_CPU = 414, ACCELERATE = 415, REMOVE_CPUS = 416, CLEAR_GRID = 417, CLEAR_DISK = 418;
    /** Three cartridges, the crafted item and the nine cells of the grid come before the 36 player slots. */
    public static final int RESULT = CabinetModule.values().length, GRID = RESULT + 1, PLAYER = GRID + 9;
    private static final int METRICS = 46, PRODUCTS = METRICS + ElementStock.SYMBOLS.size(),
            DATA = (PRODUCTS + RECENT * 2) * 2;
    private final QuantumComputer desk;
    private final Player viewer;
    private final ContainerData data;
    private final TransientCraftingContainer grid = new TransientCraftingContainer(this, 3, 3);
    private final ResultContainer output = new ResultContainer();
    /** Set while the grid changes cell by cell, so that the recipe is looked up once. */
    private boolean arranging;
    private FactoryReport report;
    private TerminalLink link;
    private TerminalLink.Upgrades upgrades;
    /** WATCH takes an order serial, zero for the running order, or one of these. */
    public static final int VIEW_INSIGHT = -1, VIEW_NONE = -2, VIEW_NETWORK = -3;
    private static final int BURST = 8;
    private CatalogReport catalog;
    private CascadeReport cascade;
    private InsightReport insight;
    private int view = VIEW_NONE, quoted, burst, lessons = -1;
    private Item quote;
    private int quoteRevision, lineMask;
    private Object recipes;
    private long nextSurvey, nextAction, nextView, burstTime;
    public CatalogReport catalog() { return catalog; }
    public CascadeReport cascade() { return cascade; }
    public InsightReport insight() { return insight; }
    public void accept(CatalogReport update) { if (viewer.level().isClientSide()) catalog = update; }
    public void accept(CascadeReport update) { if (viewer.level().isClientSide()) cascade = update; }
    public void accept(InsightReport update) { if (viewer.level().isClientSide()) insight = update; }
    public FactoryReport report() { return report; }
    public TerminalLink link() { return link; }
    public List<MachineBoosts.Entry> upgrades() { return upgrades == null ? List.of() : upgrades.entries(); }
    public void accept(TerminalLink.Upgrades update) {
        if (viewer.level().isClientSide() && update.menuId() == containerId) upgrades = update;
    }
    public void accept(FactoryReport update) {
        if (viewer.level().isClientSide() && update.menuId() == containerId && position.equals(update.origin()))
            report = update;
    }
    public void accept(TerminalLink update) {
        if (viewer.level().isClientSide() && update.menuId() == containerId) link = update;
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer user) || user.containerMenu != this || !stillValid(user)) return;
        long now = user.level().getGameTime();
        var level = (ServerLevel) desk.getLevel();
        var map = level.recipeAccess().recipeMap();
        boolean refresh = catalog == null || recipes != map || lessons != desk.learned().size()
                || !catalog.reserves().equals(desk.reserves());
        var bus = now >= nextSurvey || refresh ? WorkshopNetwork.scan(level, position) : null;
        if (bus != null && (refresh || lineMask != bus.lineMask())) {
            recipes = map;
            lessons = desk.learned().size();
            lineMask = bus.lineMask();
            catalog = CatalogReport.read(containerId, desk, bus);
            PacketDistributor.sendToPlayer(user, catalog);
            nextView = now;
        }
        if (now >= nextView) view(user, now);
        if (now < nextSurvey) return;
        nextSurvey = now + 10;
        var fresh = FactorySurvey.read(containerId, user, desk, bus);
        if (fresh != null && !fresh.equals(report)) {
            report = fresh;
            PacketDistributor.sendToPlayer(user, fresh);
        }
        var network = TerminalLink.read(containerId, user, desk);
        if (!network.equals(link)) {
            link = network;
            PacketDistributor.sendToPlayer(user, link);
        }
    }

    /** Heavier reports exist only while their page is open. */
    private void view(ServerPlayer user, long now) {
        nextView = now + (view == VIEW_INSIGHT ? 20 : desk.occupied() ? 5 : 10);
        if (view == VIEW_NETWORK) {
            var fresh = new TerminalLink.Upgrades(containerId, remote() ? List.of() : desk.boosts().report(user));
            if (!fresh.equals(upgrades)) PacketDistributor.sendToPlayer(user, upgrades = fresh);
        } else if (view == VIEW_INSIGHT) {
            var fresh = InsightReport.read(containerId, desk, link == null ? java.util.Map.of() : link.combined());
            if (!fresh.equals(insight)) PacketDistributor.sendToPlayer(user, insight = fresh);
        } else if (view != VIEW_NONE) {
            var fresh = quote != null ? CascadeReport.quote(containerId, desk, quote, quoted)
                    : CascadeReport.order(containerId, desk, view);
            if (quote != null) {
                if (cascade == null || !java.util.Objects.equals(cascade.target(), fresh.target())
                        || !cascade.options().equals(fresh.options())) quoteRevision++;
                fresh = fresh.withRevision(quoteRevision);
            }
            if (!fresh.equals(cascade)) PacketDistributor.sendToPlayer(user, cascade = fresh);
        }
    }
    private boolean watch(TerminalLink.Request request) {
        boolean preview = request.action() == TerminalLink.Action.PREVIEW;
        if (preview && (request.amount() < 1 || request.amount() > desk.maxOrder()) || !preview && request.amount() < VIEW_NETWORK) return false;
        quote = preview ? request.item() : null;
        quoted = preview ? request.amount() : 0;
        view = preview ? 0 : request.amount();
        nextView = 0;
        return true;
    }
    private boolean online() { return link != null && link.online(); }
    /** Shelf, linked storage, then external networks. The caller owns every unit returned here. */
    private int pull(ServerPlayer user, Item item, int wanted) {
        return LineStock.pull(user, desk, item, wanted, link != null && link.available(item) > 0);
    }
    /** Returns what was stored. Use dedicated storage first, keeping the shelf free for jobs. */
    private int store(ServerPlayer user, ItemStack stack, int amount) {
        if (stack.isEmpty() || !desk.accepts(stack)) return 0;
        var rest = stack.copyWithCount(Math.min(amount, stack.getCount()));
        int wanted = rest.getCount();
        rest.shrink(LineStock.store(user, desk, rest));
        if (!rest.isEmpty()) rest.shrink(desk.deposit(rest, online()));
        if (!rest.isEmpty() && online()) {
            rest.shrink(TerminalLink.insert(user, desk, rest.getItem(), rest.getCount()));
            if (!rest.isEmpty()) rest.shrink(desk.deposit(rest, false));
        }
        int moved = wanted - rest.getCount();
        if (moved > 0) desk.learn(stack.getItem());
        return moved;
    }
    private boolean terminal(ServerPlayer user, TerminalLink.Request request, long now) {
        var item = request.item();
        int amount = request.amount();
        if (now != burstTime) burst = 0;
        burstTime = now;
        if (++burst > BURST || !position.equals(request.target()) || item == null) return false;
        boolean done;
        switch (request.action()) {
            case TAKE -> {
                if (showingFaces || !getCarried().isEmpty() || amount < 1 || amount > 64) return false;
                int moved = pull(user, item, Math.min(amount, new ItemStack(item).getMaxStackSize()));
                if (moved == 0) return feedback(user, "changed");
                setCarried(new ItemStack(item, moved));
                done = true;
            }
            case STORE -> {
                var held = getCarried();
                if (showingFaces || held.isEmpty() || amount < 0 || amount > 64) return false;
                if (!desk.accepts(held)) return feedback(user, "special");
                int moved = store(user, held, amount == 0 ? held.getCount() : amount);
                if (moved == 0) return feedback(user, "shelf_full");
                held.shrink(moved);
                setCarried(held.isEmpty() ? ItemStack.EMPTY : held);
                done = true;
            }
            case CRAFT, ATOMS, DISMANTLE -> {
                if (desk.queued() >= desk.queueLimit()) return feedback(user, "queue_full");
                if (request.action() == TerminalLink.Action.DISMANTLE) {
                    done = desk.request(item, amount, Mode.DISMANTLE);
                } else {
                    CascadeReport.Option preview = null;
                    if (quote != null || request.revision() != 0) {
                        if (quote != item || quoted != amount || cascade == null || cascade.target() == null
                                || request.revision() != cascade.revision() || cascade.target().serial() != 0
                                || cascade.target().item() != item || cascade.target().total() != amount)
                            return feedback(user, "quote_changed");
                        for (var option : cascade.options()) if (option.key().equals(request.route())) preview = option;
                        if (preview == null) return feedback(user, "quote_changed");
                    }
                    done = desk.orderRoute(item, amount, Mode.valueOf(request.action().name()), request.route(), preview);
                    if (!done && preview != null) {
                        nextSurvey = nextView = now;
                        return feedback(user, "quote_changed");
                    }
                    if (done && preview != null) {
                        quote = null;
                        view = VIEW_NONE;
                    }
                }
                if (!done) return feedback(user, "refused");
            }
            case RESERVE -> {
                done = desk.reserve(item, amount);
                if (!done) return feedback(user, "refused");
            }
            case LAYOUT -> done = !showingFaces && getCarried().isEmpty() && layout(user, request.route());
            default -> { return false; }
        }
        nextSurvey = nextView = now;
        return done;
    }

    public boolean execute(ServerPlayer user, TerminalLink.Request request) {
        if (request.menuId() != containerId || user.containerMenu != this || !stillValid(user)
                || report == null || link == null) return false;
        long now = user.level().getGameTime();
        switch (request.action()) {
            case WATCH, PREVIEW -> { return watch(request); }
            case TAKE, STORE, CRAFT, ATOMS, DISMANTLE, RESERVE, LAYOUT -> { return terminal(user, request, now); }
            default -> { if (!getCarried().isEmpty()) return false; }
        }
        if (now < nextAction) return false;
        nextAction = now + 2;
        var item = request.item();
        if (request.action() == TerminalLink.Action.OPEN_MACHINE || request.action() == TerminalLink.Action.INSTALL_SPEED
                || request.action() == TerminalLink.Action.INSTALL_ENERGY) {
            var pos = request.target();
            if (view != VIEW_NETWORK || remote() || request.amount() != 1 || upgrades == null
                    || upgrades.entries().stream().noneMatch(e -> e.pos().equals(pos) && e.item() == item)
                    || !user.level().hasChunkAt(pos)) return false;
            var be = user.level().getBlockEntity(pos);
            if (be == null || be.getBlockState().getBlock().asItem() != item) return false;
            var access = new MachinePanel(desk, be);
            boolean opening = request.action() == TerminalLink.Action.OPEN_MACHINE;
            boolean success = opening ? access.open(user) : access.install(user, request.action() == TerminalLink.Action.INSTALL_SPEED);
            if (!success) user.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                    "gui.quantumindustries.qui.terminal.hardware." + (opening ? "unavailable" : "failed")));
            nextSurvey = nextView = now;
            return success;
        }
        if (request.action() == TerminalLink.Action.UPGRADE) {
            if (view != VIEW_NETWORK || remote() || upgrades == null
                    || upgrades.entries().stream().noneMatch(e -> e.pos().equals(request.target()) && e.item() == item))
                return false;
            nextView = now + 1;
            return desk.boosts().configure(user, request.target(), item, request.amount());
        }
        if (request.action() == TerminalLink.Action.PAUSE || request.action() == TerminalLink.Action.RESUME
                || request.action() == TerminalLink.Action.PANEL) {
            if (remote()) return false;
            var target = request.target();
            if (report.nodes().stream().noneMatch(n -> n.pos().equals(target) && n.icon() == item)) return false;
            if (!user.level().hasChunkAt(target)) return false;
            if (target.equals(position) && request.action() != TerminalLink.Action.PANEL) {
                nextSurvey = now;
                return desk.pauseStations(user, request.action() == TerminalLink.Action.PAUSE) > 0;
            }
            var device = user.level().getBlockEntity(target);
            if (device == null || device.getBlockState().getBlock().asItem() != item) return false;
            var remote = new RemotePanel(desk, device);
            if (request.action() == TerminalLink.Action.PANEL) return remote.open(user);
            if (!(device instanceof PlantBlockEntity plant) || !remote.valid(user)) return false;
            plant.setPaused(request.action() == TerminalLink.Action.PAUSE);
            nextSurvey = now;
            return true;
        }
        boolean supply = request.action() == TerminalLink.Action.SUPPLY;
        if (!position.equals(request.target()) || request.amount() < 1 || request.amount() > 64 || item == null
                || item == net.minecraft.world.item.Items.AIR) return false;
        if (!supply && showingFaces) return false;
        if (supply && (desk.state() != StateCode.MISSING || desk.hint() != item || desk.deficit() <= 0)) return false;
        var sample = new ItemStack(item);
        int wanted = Math.min(sample.getMaxStackSize(), supply ? Math.min(desk.deficit(), 64) : request.amount());
        // Plan all merges first. Inventory.add can discard a remainder for creative players.
        var destination = supply ? desk.inventory() : user.getInventory();
        int size = supply ? INPUT_END : 36;
        int room = 0;
        for (int i = 0; i < size && room < wanted; i++) {
            var stack = destination.getItem(i);
            if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, sample))
                room += Math.max(0, sample.getMaxStackSize() - stack.getCount());
        }
        if (room == 0) return feedback(user, "full");
        wanted = Math.min(wanted, room);
        int moved = !supply ? pull(user, item, wanted)
                : link != null && link.available(item) > 0 ? TerminalLink.extract(user, desk, item, wanted) : 0;
        if (moved == 0) return feedback(user, "changed");
        for (int pass = 0; pass < 2 && moved > 0; pass++) {
            for (int i = 0; i < size && moved > 0; i++) {
                var stack = destination.getItem(i);
                if (pass == 0 ? !ItemStack.isSameItemSameComponents(stack, sample) : !stack.isEmpty()) continue;
                int add = Math.min(moved, sample.getMaxStackSize() - stack.getCount());
                if (add <= 0) continue;
                destination.setItem(i, sample.copyWithCount(stack.getCount() + add));
                moved -= add;
            }
        }
        // A third-party storage callback may have changed the destination during extraction.
        if (moved > 0) user.drop(sample.copyWithCount(moved), false);
        nextSurvey = now;
        return true;
    }
    private boolean feedback(ServerPlayer user, String key) {
        user.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                "gui.quantumindustries.qui.terminal." + key), true);
        return false;
    }

    public ComputerMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, pos, inv.player.level() instanceof ServerLevel server && server.hasChunkAt(pos)
                && server.getBlockEntity(pos) instanceof QuantumComputer machine ? machine : null);
    }
    /** The suit may open a computer in another dimension, so the server passes the machine itself. */
    public ComputerMenu(int id, Inventory inv, QuantumComputer desk) { this(id, inv, desk.getBlockPos(), desk); }
    private ComputerMenu(int id, Inventory inv, BlockPos pos, QuantumComputer desk) {
        super(ModMenuTypes.COMPUTER_MENU.get(), id, pos);
        viewer = inv.player;
        this.desk = desk;
        var cartridges = desk == null ? new SimpleContainer(RESULT) : new SimpleContainer(RESULT) {
            @Override public ItemStack getItem(int i) { return desk.cartridge(CabinetModule.values()[i]); }
            @Override public void setItem(int i, ItemStack stack) { desk.swapCartridge(CabinetModule.values()[i], stack); }
            @Override public ItemStack removeItem(int i, int count) { return count < 1 ? ItemStack.EMPTY : removeItemNoUpdate(i); }
            @Override public ItemStack removeItemNoUpdate(int i) {
                var stack = getItem(i);
                if (!stack.isEmpty()) setItem(i, ItemStack.EMPTY);
                return stack;
            }
        };
        for (int i = 0; i < RESULT; i++) {
            var module = CabinetModule.values()[i];
            addSlot(new Slot(cartridges, i, 259, 42 + 26 * i) {
                @Override public boolean isActive() { return !showingFaces; }
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) { return stack.is(module.item()) && cartridgesOpen(); }
                @Override public boolean mayPickup(Player player) { return cartridgesOpen(); }
            });
        }
        addSlot(new ResultSlot(viewer, grid, output, 0, 180, 136) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public void onTake(Player player, ItemStack stack) {
                var before = cells();
                super.onTake(player, stack);
                if (player instanceof ServerPlayer user && !arranging) restock(user, before);
            }
        });
        for (int i = 0; i < 9; i++)
            addSlot(new Slot(grid, i, 90 + 18 * (i % 3), 118 + 18 * (i / 3)) {
                @Override public boolean isActive() { return !showingFaces; }
            });
        // All computer stock, including deliveries, is accessible through the terminal grid.
        for (int i = 0; i < 36; i++)
            addSlot(new Slot(inv, (i + 9) % 36, 72 + 18 * (i % 9), i < 27 ? 176 + 18 * (i / 9) : 234) {
                @Override public boolean isActive() { return !showingFaces; }
            });
        data = desk == null ? new SimpleContainerData(DATA) : new ContainerData() {
            @Override public int get(int i) { return metric(i / 2) >>> (16 * (i % 2)) & 0xffff; }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return DATA; }
        };
        addDataSlots(data);
    }
    private int metric(int i) {
        if (i >= PRODUCTS) {
            var result = desk.completion((i - PRODUCTS) / 2);
            if (result == null) return 0;
            return (i - PRODUCTS) % 2 == 0 ? Item.getId(result.item()) : result.count();
        }
        if (i >= METRICS) return desk.balance(i - METRICS);
        return switch (i) {
            case 0 -> desk.energy();
            case 1 -> desk.state().ordinal();
            case 2 -> desk.queued();
            case 3 -> Item.getId(desk.hint());
            case 4 -> desk.deficit();
            case 5 -> desk.progress();
            case 6 -> desk.steps();
            case 7 -> desk.quote();
            case 8 -> desk.delivered();
            case 9 -> desk.operations();
            case 10 -> desk.exporting() ? 1 : 0;
            case 11 -> desk.paused() ? 1 : 0;
            case 12 -> desk.stations();
            case 13 -> desk.cables();
            case 14 -> desk.devices();
            case 15 -> desk.archive();
            case 16 -> desk.keep();
            case 17 -> desk.threshold();
            case 18 -> desk.occupied() ? 1 : 0;
            case 19 -> desk.activeSerial();
            case 20 -> desk.banks();
            case 21 -> desk.dispatchCost();
            case 22 -> desk.industrial().requested();
            case 23 -> desk.industrial().loadUnits();
            case 24 -> desk.bathLevel();
            case 25 -> desk.industrial().status().ordinal();
            case 26 -> desk.industrial().supplied();
            case 27 -> desk.industrial().processors();
            case 28 -> desk.industrial().canReduce() ? 1 : 0;
            case 29 -> desk.orbitalLanes();
            case 30 -> desk.inFlight();
            case 31 -> desk.remoteFlights();
            case 32 -> desk.orbitalGas();
            case 33 -> desk.industrial().consumption();
            case 34 -> desk.accelerated() ? 1 : 0;
            case 35 -> desk.batches();
            case 36 -> desk.lastBatches();
            case 37 -> desk.lastMachines();
            case 38 -> desk.lastCharge();
            case 39 -> remote() ? 1 : 0;
            case 40 -> desk.queueLimit();
            case 41 -> desk.completionId();
            case 42 -> desk.maxOrder();
            case 43 -> Math.round(desk.diskRate() * 100);
            case 44 -> desk.diskProgress();
            case 45 -> desk.diskRecorded() ? 1 : 0;
            default -> 0;
        };
    }
    private int read(int n) { return data.get(2 * n) & 0xffff | data.get(2 * n + 1) << 16; }
    public int orbitalLanes() { return read(29); }
    public int inFlight() { return read(30); }
    public boolean accelerated() { return read(34) != 0; }
    public int batches() { return read(35); }
    public int lastBatches() { return read(36); }
    public int lastMachines() { return read(37); }
    public int lastCharge() { return read(38); }
    /** Station panels stay local, even in the same dimension. */
    public boolean remote() {
        return viewer instanceof ServerPlayer user ? !desk.canUse(user) : read(39) != 0;
    }
    public int mePower() { return read(33); }
    public int orbitalGas() { return read(32); }
    public int remoteFlights() { return read(31); }
    public boolean canReduce() { return read(28) != 0; }
    public int processors() { return read(27); }
    public int policy() { return read(22); }
    public int paid() { return read(23); }
    public int nitrogen() { return read(24); }
    public int industrialStatus() { return read(25); }
    public int autoSupplied() { return read(26); }
    public int fee() { return read(21); }
    public int energy() { return read(0); }
    public StateCode state() { return StateCode.values()[read(1)]; }
    public int queued() { return read(2); }
    public Item hint() { return Item.byId(read(3)); }
    public int deficit() { return read(4); }
    public int progress() { return read(5); }
    public int steps() { return read(6); }
    public int quote() { return read(7); }
    public int delivered() { return read(8); }
    public int operations() { return read(9); }
    public boolean exporting() { return read(10) != 0; }
    public boolean paused() { return read(11) != 0; }
    public int stations() { return read(12); }
    public int cables() { return read(13); }
    public int devices() { return read(14); }
    public int archive() { return read(15); }
    public int keep() { return read(16); }
    public int threshold() { return read(17); }
    public boolean occupied() { return read(18) != 0; }
    public int active() { return read(19); }
    public int banks() { return read(20); }
    public int balance(int i) { return read(METRICS + i); }
    public int queueLimit() { return Math.max(LOCAL_QUEUE, read(40)); }
    public int maxOrder() { return Math.max(64, read(42)); }
    /** Items per second delivered by the factory disk. */
    public float diskRate() { return read(43) / 100f; }
    public int diskProgress() { return read(44); }
    public boolean diskRecorded() { return read(45) != 0; }
    public int completionId() { return read(41); }
    public Completion completion(int index) {
        int at = PRODUCTS + index * 2;
        return new Completion(Item.byId(read(at)), read(at + 1));
    }

    @Override protected int reach() { return QuantumComputer.REACH; }
    @Override public boolean stillValid(Player player) {
        return viewer == player && (player.level().isClientSide() || desk != null
                && player instanceof ServerPlayer operator && (canUseMachine(player, desk) && desk.canUse(operator)
                || SuitTerminal.allows(operator, desk)));
    }
    @Override protected Block machineBlock(Player player) { return desk.getBlockState().getBlock(); }
    public static int command(int base, int selection, int qty) { return base + selection * AMOUNTS.size() + qty; }
    // Identify the displayed order, never just a row that can change before the click arrives.
    public static int rowAction(Order order, boolean cancel) {
        return rowAction(order.serial(), cancel);
    }
    public static int rowAction(int serial, boolean cancel) {
        return ROW_ACTION + ((serial & 0x1fff_ffff) << 1) + (cancel ? 1 : 0);
    }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)) return false;
        if (id == OPEN_CODEX || id == HIDE_MACHINE_SLOTS || id == SHOW_MACHINE_SLOTS) return super.clickMenuButton(player, id);
        if (id == FACTORY && getCarried().isEmpty()) {
            ((ServerPlayer) player).openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (index, inv, user) -> new FactoryMenu(index, inv, desk),
                    br.com.quantumindustries.orders.FactoryReport.tr("title")), position);
            return true;
        }
        int size = RequestPart.ALL.size() * AMOUNTS.size();
        if (id >= ORDER && id < ORDER + size || id >= KEEP && id < KEEP + size) {
            int slot = id >= KEEP ? id - KEEP : id - ORDER;
            var item = RequestPart.ALL.get(slot / AMOUNTS.size());
            int n = AMOUNTS.get(slot % AMOUNTS.size());
            if (id < KEEP) return desk.request(item, n);
            desk.replenish(item, n);
            return true;
        }
        if (id >= ROW_ACTION) {
            boolean cancel = (id & 1) != 0;
            for (int i = 0; i < desk.queued(); i++)
                if (id == rowAction(desk.order(i), cancel)) return cancel ? desk.cancel(i) : desk.prioritize(i);
            return false;
        }
        if (id == PREV_CABLE || id == NEXT_CABLE) {
            if (!TerminalLink.cycleCable((ServerPlayer)player, desk, id == PREV_CABLE ? -1 : 1)) return false;
            nextSurvey = 0;
            return true;
        }
        if (id == CLEAR_GRID) {
            if (showingFaces || grid.isEmpty()) return false;
            empty((ServerPlayer) player);
            nextSurvey = 0;
            return true;
        }
        if (id == CLEAR_DISK) return !remote() && desk.clearDisk();
        if (id == ACCELERATE) return desk.toggleAcceleration();
        if (id == MAX_CPU) {
            if (link == null || link.state() == TerminalLink.State.ABSENT) return false;
            desk.industrial().changeProcessors(desk, IndustrialController.MAX_CPUS - desk.industrial().processors());
            return true;
        }
        if (id == REMOVE_CPUS) {
            if (!desk.industrial().canReduce()) return false;
            desk.industrial().removeIdle(desk);
            return true;
        }
        if (id == ADD_CPU || id == REMOVE_CPU) {
            if (id == REMOVE_CPU && !desk.industrial().canReduce()) return false;
            if (id == ADD_CPU && (link == null || link.state() == TerminalLink.State.ABSENT)) return false;
            desk.industrial().changeProcessors(desk, id == ADD_CPU ? 1 : -1);
            return true;
        }
        if (id >= INDUSTRIAL && id < INDUSTRIAL + 8) {
            int flag = id - INDUSTRIAL;
            int current = desk.industrial().requested();
            if (Integer.bitCount(flag) != 1 || ((current & flag) == 0
                    && (link == null || !link.supports(flag)))) return false;
            desk.industrial().configure(desk, current ^ flag);
            return true;
        }
        if (id == FORGET) desk.replenish(null, 0);
        else if (id == PAUSE || id == RESUME) desk.setPaused(id == PAUSE);
        else if (id == OPEN || id == CLOSE) desk.allowExport(id == OPEN);
        else return false;
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (showingFaces || !stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stock = slot.getItem();
        var before = stock.copy();
        if (!(player instanceof ServerPlayer user)) return ItemStack.EMPTY;
        if (index == RESULT) {
            craftStack(user);
            return ItemStack.EMPTY;
        }
        if (index < PLAYER) {
            var moving = stock.copy();
            if (index >= GRID) moving.shrink(store(user, moving, moving.getCount()));
            if (!moving.isEmpty()) moveItemStackTo(moving, PLAYER, slots.size(), true);
            if (moving.getCount() == before.getCount()) return ItemStack.EMPTY;
            slot.setByPlayer(moving.isEmpty() ? ItemStack.EMPTY : moving);
            slot.onTake(player, before);
            nextSurvey = 0;
            return ItemStack.EMPTY;
        }
        for (int i = 0; i < RESULT; i++) {
            var socket = getSlot(i);
            if (socket.hasItem() || !socket.mayPlace(stock)) continue;
            socket.setByPlayer(stock.split(1));
            if (stock.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            return ItemStack.EMPTY;
        }
        int moved = store(user, stock, stock.getCount());
        if (moved == 0) return moveWithinInventory(player, index);
        stock.shrink(moved);
        nextSurvey = 0;
        if (stock.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stock);
        return before;
    }

    // ---- Crafting grid ----

    private boolean cartridgesOpen() {
        return viewer instanceof ServerPlayer user ? desk.cartridgesOpen(user) : !remote() && inFlight() == 0;
    }
    private List<ItemStack> cells() { return grid.getItems().stream().map(ItemStack::copy).toList(); }

    @Override public void slotsChanged(Container changed) {
        if (changed != grid) super.slotsChanged(changed);
        else if (!arranging && viewer instanceof ServerPlayer user) assemble(user);
    }
    /** The server alone decides what the grid makes. */
    private void assemble(ServerPlayer user) {
        var level = user.level();
        var input = grid.asCraftInput();
        var found = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level);
        var made = ItemStack.EMPTY;
        if (found.isPresent() && output.setRecipeUsed(user, found.get())) {
            var product = found.get().value().assemble(input);
            if (product.isItemEnabled(level.enabledFeatures())) made = product;
        }
        output.setItem(0, made);
    }
    private void arrange(ServerPlayer user, Runnable work) {
        boolean outer = arranging;
        arranging = true;
        try { work.run(); }
        finally { arranging = outer; }
        if (!outer) assemble(user);
    }
    /** Brings each cell back to what it held before, from the stock or to it. */
    private void restock(ServerPlayer user, List<ItemStack> before) {
        if (!stillValid(user)) return;
        arrange(user, () -> {
            var missing = new LinkedHashMap<Item, List<Integer>>();
            for (int i = 0; i < 9; i++) {
                var was = before.get(i);
                var now = grid.getItem(i);
                if (was.isEmpty() || !desk.accepts(was) || !now.isEmpty() && !ItemStack.isSameItemSameComponents(was, now)) continue;
                int extra = now.getCount() - was.getCount();
                if (extra > 0) {
                    give(user, now.copyWithCount(extra));
                    grid.setItem(i, was.copy());
                }
                for (int n = extra; n < 0; n++) missing.computeIfAbsent(was.getItem(), key -> new ArrayList<>()).add(i);
            }
            missing.forEach((item, places) -> fill(user, item, places));
        });
        nextSurvey = 0;
    }
    /** One withdrawal per kind of item, one unit for each place in the list. */
    private void fill(ServerPlayer user, Item item, List<Integer> places) {
        int got = pull(user, item, places.size());
        for (int cell : places) {
            if (got-- <= 0) break;
            grid.setItem(cell, new ItemStack(item, grid.getItem(cell).getCount() + 1));
        }
    }
    private void give(ServerPlayer user, ItemStack stack) {
        stack.shrink(store(user, stack, stack.getCount()));
        if (!stack.isEmpty()) user.getInventory().placeItemBackInInventory(stack);
    }
    private void empty(ServerPlayer user) {
        arrange(user, () -> {
            for (int i = 0; i < 9; i++) {
                var stack = grid.removeItemNoUpdate(i);
                if (!stack.isEmpty()) give(user, stack);
            }
        });
    }
    private boolean fits(Player player, ItemStack stack) {
        int room = 0;
        for (int i = 0; i < 36; i++) {
            var there = player.getInventory().getItem(i);
            if (there.isEmpty() || ItemStack.isSameItemSameComponents(there, stack))
                room += Math.max(0, stack.getMaxStackSize() - there.getCount());
        }
        return room >= stack.getCount();
    }
    /** Shift-click makes up to one stack and leaves the grid as it was. */
    private void craftStack(ServerPlayer user) {
        var slot = getSlot(RESULT);
        var product = slot.getItem().copy();
        if (product.isEmpty()) return;
        var before = cells();
        int rounds = Math.max(1, product.getMaxStackSize() / product.getCount());
        arrange(user, () -> {
            var wanted = new LinkedHashMap<Item, List<Integer>>();
            for (int round = 1; round < rounds; round++) for (int i = 0; i < 9; i++) {
                var stack = before.get(i);
                if (!stack.isEmpty() && desk.accepts(stack) && stack.getCount() + round <= stack.getMaxStackSize())
                    wanted.computeIfAbsent(stack.getItem(), key -> new ArrayList<>()).add(i);
            }
            wanted.forEach((item, places) -> fill(user, item, places));
            for (int round = 0; round < rounds; round++) {
                assemble(user);
                var made = slot.getItem().copy();
                if (!ItemStack.isSameItemSameComponents(made, product) || !fits(user, made)) break;
                var moving = made.copy();
                moveItemStackTo(moving, PLAYER, slots.size(), true);
                slot.onQuickCraft(moving, made);
                output.setItem(0, ItemStack.EMPTY);
                slot.onTake(user, made);
            }
        });
        restock(user, before);
    }
    /** Lays a recipe on the grid with items from the stock first and from the player second. */
    private boolean layout(ServerPlayer user, String id) {
        var key = Identifier.tryParse(id);
        var found = key == null ? null : user.level().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, key)).orElse(null);
        if (found == null || !(found.value() instanceof CraftingRecipe recipe) || recipe.isSpecial()) return false;
        var wanted = new Ingredient[9];
        if (recipe instanceof ShapedRecipe shaped) {
            if (shaped.getWidth() > 3 || shaped.getHeight() > 3) return false;
            for (int i = 0; i < shaped.getIngredients().size(); i++)
                wanted[i / shaped.getWidth() * 3 + i % shaped.getWidth()] = shaped.getIngredients().get(i).orElse(null);
        } else {
            var parts = recipe.placementInfo().ingredients();
            if (parts.isEmpty() || parts.size() > 9) return false;
            for (int i = 0; i < parts.size(); i++) wanted[i] = parts.get(i);
        }
        empty(user);
        arrange(user, () -> {
            var stock = new HashMap<Item, Long>(link.combined());
            LineStock.count(user, desk, stock);
            var places = new LinkedHashMap<Item, List<Integer>>();
            for (int i = 0; i < 9; i++) {
                if (wanted[i] == null) continue;
                var choice = wanted[i].items().map(Holder::value).filter(item -> stock.getOrDefault(item, 0L) > 0).findFirst();
                if (choice.isPresent()) {
                    stock.merge(choice.get(), -1L, Long::sum);
                    places.computeIfAbsent(choice.get(), item -> new ArrayList<>()).add(i);
                }
            }
            places.forEach((item, list) -> fill(user, item, list));
            for (int i = 0; i < 9; i++) for (int j = 0; j < 36 && wanted[i] != null && grid.getItem(i).isEmpty(); j++)
                // Named, damaged or enchanted items stay with the player.
                if (desk.accepts(user.getInventory().getItem(j)) && wanted[i].test(user.getInventory().getItem(j))) grid.setItem(i, user.getInventory().removeItem(j, 1));
        });
        return true;
    }
    /** Throwing the whole stack repeats while the slot refills, which would craft until the stock ran out. */
    @Override public void clicked(int index, int button, ContainerInput action, Player player) {
        super.clicked(index, index == RESULT && action == ContainerInput.THROW ? 0 : button, action, player);
    }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != output && super.canTakeItemForPickAll(stack, slot);
    }
    /** What is left on the grid goes to the stock, or to the player when the stock cannot take it. */
    @Override public void removed(Player player) {
        super.removed(player);
        if (!(player instanceof ServerPlayer user) || grid.isEmpty()) return;
        if (stillValid(user)) empty(user);
        else {
            arranging = true;
            clearContainer(user, grid);
        }
        output.clearContent();
    }
}
