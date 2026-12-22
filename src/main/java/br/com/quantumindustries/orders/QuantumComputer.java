package br.com.quantumindustries.orders;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import net.minecraft.core.UUIDUtil;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.AtomicTable;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.PoweredMachine;
import br.com.quantumindustries.production.ProductionPort;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import static br.com.quantumindustries.orders.OrderStock.*;

/** Small job controller. All production runs at the attached blocks, with independent power supplies. */
public final class QuantumComputer extends PoweredMachine implements ProductionPort {
    public static final int CAPACITY = 18000, RATE = 512, QUEUE = 4;
    public static final int INPUT_END = INPUTS, SLOT_COUNT = SIZE;
    public enum StateCode {
        IDLE, RUNNING, COMPLETE, PAUSED, POWER, WIRE, CONFLICT, TOO_LONG, UNLOADED, DETACHED, LOST,
        CANCELLED, STOCK, OUTPUT, MISSING, MACHINE, BUSY, CARD, CYCLE, COMPLEX, CELL_POWER, COOLANT,
        VENT, HEAD, PROFILE, RECIPE, BLOCKED, CABINET, ATOMS, LEDGER;
        public Component text() {
            return Component.translatable("gui.quantumindustries.cpu.state." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** STOCK delivers what is on the shelf first. CRAFT always makes new units, the last two use the Atomic Bank. */
    public enum Mode {
        STOCK, CRAFT, ATOMS, DISMANTLE;
        boolean matter() { return this == ATOMS || this == DISMANTLE; }
    }
    public record Order(int serial, Item item, Mode mode, int total, int delivered, boolean automatic, BlockPos yard) {
        public Order(int serial, Item item, Mode mode, int total, int delivered, boolean automatic) {
            this(serial, item, mode, total, delivered, automatic, null);
        }
        public RequestPart part() { return RequestPart.of(item); }
        public boolean managed() { return automatic || yard != null; }
        public int remaining() { return total - delivered; }
        Order collect(int n) { return new Order(serial, item, mode, total, delivered + n, automatic, yard); }
    }
    private final OrderStock goods = new OrderStock(this::inventoryChanged);
    private final QuantumBench bench = new QuantumBench(this);
    private final OrderPlanner planner = new OrderPlanner(bench);
    private final UsageLedger ledger = new UsageLedger();
    private final Set<Item> learned = new LinkedHashSet<>();
    private final Map<Integer, JobTrace> traces = new LinkedHashMap<>();
    private static final int LESSONS = 4096, HISTORY = 6;
    private final List<Order> queue = new ArrayList<>();
    private final int[] balances = new int[ElementStock.SYMBOLS.size()];
    private UUID owner;
    private final IndustrialController industrial = new IndustrialController();
    public IndustrialController industrial() { return industrial; }
    void payIndustrial(int cost) {
        if (!spend(cost)) throw new IllegalStateException("Industrial energy preflight changed");
    }
    @Override public void setLevel(net.minecraft.world.level.Level newLevel) {
        super.setLevel(newLevel);
        industrial.restoreJobs(this);
    }
    @Override public void setRemoved() {
        industrial.disconnect();
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        industrial.disconnect();
        super.onChunkUnloaded();
    }
    public static final int LOCAL_GROUPS = 16;
    private static final int MAX_FLIGHTS = LOCAL_GROUPS + 4;
    private boolean accelerated;
    private int lastBatches, lastMachines, lastCharge;
    private record Run(Commission ticket, BlockPos endpoint, int order, int orbitalGas) {}
    private final List<Run> flights = new ArrayList<>(QUEUE);
    private BlockPos cabinetPos;
    private long fees;
    private int serial;
    private boolean paused, exporting;
    public static final int RESERVES = OUTPUTS;
    private final Map<Item, Integer> reserves = new LinkedHashMap<>();
    private int rule;
    private int cableCount, stationMask, devices, banks, archives, progress, steps, quote;
    private int delivered, operations, cycle, wait;
    private StateCode state = StateCode.IDLE;
    private Item hint = Items.AIR;
    private int deficit;
    private long sampleTime;

    public QuantumComputer(BlockPos pos, BlockState state) {
        super(ModBlocks.COMPUTER_ENTITY.get(), pos, state, CAPACITY, RATE);
    }
    public SimpleContainer inventory() { return goods; }
    public boolean owns(Commission ticket, BlockPos pos) {
        if (isRemoved()) return false;
        for (var run : flights) if (ticket.equals(run.ticket) && pos.equals(run.endpoint)) return true;
        return false;
    }
    public boolean ownedBy(UUID actor) { return actor != null && actor.equals(owner); }
    public boolean linkedTo(BlockPos pos) { return pos.equals(cabinetPos); }
    public boolean canLink(Cabinet cabinet) {
        return cabinet.getLevel() == level && !cabinet.isRemoved() && cabinet.ownedBy(owner)
                && cabinet.computerPos().equals(worldPosition) && (cabinetPos == null || linkedTo(cabinet.getBlockPos()));
    }
    public boolean link(Cabinet cabinet) {
        if (!(level instanceof ServerLevel) || !canLink(cabinet)) return false;
        cabinetPos = cabinet.getBlockPos().immutable();
        inventoryChanged();
        return true;
    }
    public boolean unlink(ServerPlayer user, Cabinet cabinet) {
        if (!canManage(user) || cabinetPos == null || !level.hasChunkAt(cabinetPos)) return false;
        var actual = level.getBlockEntity(cabinetPos);
        if (actual instanceof Cabinet bound && (bound != cabinet || bound.enabled() || !bound.canUse(user))) return false;
        cabinetPos = null;
        inventoryChanged();
        return true;
    }
    Cabinet cabinet() {
        return cabinetPos != null && level != null && level.hasChunkAt(cabinetPos)
                && level.getBlockEntity(cabinetPos) instanceof Cabinet it && canLink(it) ? it : null;
    }
    public boolean workAllowed() {
        if (cabinetPos == null) return false;
        var hub = cabinet();
        return hub != null && hub.permits(this);
    }
    private final WorkshopRadio radio = new WorkshopRadio();
    WorkshopRadio radio() { return radio; }
    public boolean wireless() {
        var hub = cabinet();
        return hub != null && hub.wireless() && hub.permits(this);
    }
    java.util.UUID operator() { return owner; }

    public int bathLevel() {
        var hub = cabinet();
        return hub == null ? 0 : hub.liquid();
    }
    BlockPos meAnchor() {
        var hub = cabinet();
        if (hub == null) return null;
        var socket = hub.outlet();
        var outside = socket.relative(hub.front().getOpposite());
        return level.hasChunkAt(outside) && level.getBlockState(outside).is(ModBlocks.DATA_BUS.get()) ? outside : socket;
    }
    public boolean prepare(Cabinet cabinet, int cost) {
        if (!linkedTo(cabinet.getBlockPos()) || !canLink(cabinet) || !spend(cost)) return false;
        fees += cost;
        return true;
    }
    public boolean monitoringFee(Cabinet cabinet) {
        return prepare(cabinet, 1);
    }
    public int remoteFlights() {
        int n = 0;
        for (var run : flights) if (run.orbitalGas > 0) n++;
        return n;
    }
    public int orbitalGas() {
        int gas = 0;
        for (var run : flights) gas += run.orbitalGas;
        return gas;
    }
    public int orbitalLanes() { var rack = cabinet(); return rack == null ? -1 : rack.orbitalLanes(); }
    public int inFlight() { return flights.size(); }
    public int batches() {
        int total = 0;
        for (var run : flights) total += run.ticket.batches();
        return total;
    }
    public boolean accelerated() { return accelerated; }
    public int lastBatches() { return lastBatches; }
    public int lastMachines() { return lastMachines; }
    public int lastCharge() { return lastCharge; }
    public boolean toggleAcceleration() {
        if (!(level instanceof ServerLevel) || !workAllowed() || occupied()) return false;
        accelerated = !accelerated;
        lastBatches = lastMachines = lastCharge = 0;
        inventoryChanged();
        return true;
    }
    public int localHeat(int normal) {
        int total = 0;
        for (var run : flights) if (run.orbitalGas == 0)
            total += run.ticket.load(normal);
        return total;
    }
    public long fees() { return fees; }
    public int dispatchCost() { var rack = cabinet(); return rack == null ? OrderPlanner.START_COST : rack.fee(); }
    /** The processor's bench answers at the computer's own position. */
    private WorkCell cell(ServerLevel server, BlockPos pos) {
        if (pos.equals(worldPosition)) return bench;
        return server.hasChunkAt(pos) && server.getBlockEntity(pos) instanceof WorkCell cell ? cell : null;
    }
    private void cancelled(ServerLevel server, Run run) {
        var cell = cell(server, run.endpoint);
        if (cell == null || !run.ticket.equals(cell.commission())) return;
        var network = WorkshopNetwork.scan(server, worldPosition);
        var cargo = cell.cargo();
        var copy = !network.oversized() && !network.conflict() && network.reaches(run.endpoint)
                ? goods.afterReturn(cargo) : null;
        var trace = traces.get(run.order);
        if (trace != null) trace.finish(run.ticket.serial(), cargo, false);
        if (!cell.completed()) for (var stack : cargo) {
            var flow = ledger.flow(stack.getItem());
            flow.used = Math.max(0, flow.used - stack.getCount());
        }
        cell.release(run.ticket, copy != null);
        if (copy != null) goods.apply(copy);
    }
    public boolean bind(ServerPlayer player) {
        if (owner == null && player.level() == level && player.mayBuild() && !player.isSpectator()
                && player.level().mayInteract(player, worldPosition) && player.distanceToSqr(worldPosition.getCenter()) <= 64) {
            owner = player.getUUID();
            changed();
        }
        return canManage(player);
    }
    public boolean canUse(ServerPlayer user) { return canManage(user) && workAllowed(); }
    /** Also accepts the owner's paired suit. Machine panels and links still require canUse. */
    public boolean serves(ServerPlayer user) {
        return canUse(user) || br.com.quantumindustries.facility.SuitTerminal.allows(user, this);
    }
    private boolean canManage(ServerPlayer user) {
        return user.getUUID().equals(owner) && user.level() == level && !isRemoved() && user.isAlive()
                && user.mayBuild() && !user.isSpectator() && user.level().mayInteract(user, worldPosition)
                && user.distanceToSqr(worldPosition.getCenter()) <= 64;
    }
    public Order order(int index) { return index >= 0 && index < queue.size() ? queue.get(index) : null; }
    public StateCode state() { return state; }
    public Item hint() { return hint; }
    public int deficit() { return deficit; }
    // Any inventory or queue change resets wait. Let the planner refresh before importing.
    boolean hasCurrentDeficit() {
        return wait > 0 && state == StateCode.MISSING && !queue.isEmpty() && deficit > 0 && hint != Items.AIR;
    }
    public int queued() { return queue.size(); }
    public int delivered() { return delivered; }
    public int operations() { return operations; }
    public int progress() { return progress; }
    public int steps() { return steps; }
    public int quote() { return quote; }
    public int cables() { return cableCount; }
    public int devices() { return devices; }
    public int stations() { return stationMask; }
    public int banks() { return banks; }
    public int archive() { return archives; }
    public int balance(int index) { return balances[index]; }
    public int keep() {
        var part = reserves.isEmpty() ? null : RequestPart.of(reserves.keySet().iterator().next());
        return part == null ? -1 : part.ordinal();
    }
    public int threshold() { return reserves.isEmpty() ? 0 : reserves.values().iterator().next(); }
    public Map<Item, Integer> reserves() { return java.util.Collections.unmodifiableMap(reserves); }
    public boolean knows(Item item) { return learned.contains(item); }
    public Set<Item> learned() { return java.util.Collections.unmodifiableSet(learned); }
    UsageLedger ledger() { return ledger; }
    OrderPlanner planner() { return planner; }
    QuantumBench bench() { return bench; }
    JobTrace trace(int serial) { return traces.get(serial); }
    java.util.Collection<JobTrace> traces() { return traces.values(); }
    Map<Item, Integer> shelf() { return goods.counts(); }
    int freeSlots() {
        int n = 0;
        for (int i = 0; i < INPUTS; i++) if (goods.getItem(i).isEmpty()) n++;
        return n;
    }
    public boolean exporting() { return exporting; }
    public boolean paused() { return paused; }
    public BlockPos destination() { return occupied() ? flights.getFirst().endpoint : null; }
    public boolean occupied() { return !flights.isEmpty(); }
    public int activeSerial() { return occupied() ? flights.getFirst().order : 0; }

    private void inventoryChanged() {
        if (level instanceof ServerLevel) {
            learn();
            changed();
            wait = 0;
        }
    }
    /** Every route into the computer ends in this inventory, so one look at the slots catches all of them. */
    public void learn(Item item) {
        if (level instanceof ServerLevel && item != Items.AIR && learned.size() < LESSONS && learned.add(item)) changed();
    }
    private void learn() {
        for (int i = 0; i < SIZE && learned.size() < LESSONS; i++)
            if (!goods.getItem(i).isEmpty()) learned.add(goods.getItem(i).getItem());
    }
    /** Only items without individual data can be counted, stored and rebuilt. */
    public boolean accepts(ItemStack stack) { return plain(stack); }
    /** Room for returning cargo is kept free while another storage can take the rest. */
    public int deposit(ItemStack offered, boolean overflow) {
        if (!(level instanceof ServerLevel) || !workAllowed() || !plain(offered)) return 0;
        var rest = offered.copy();
        while (!rest.isEmpty()) {
            int lane = goods.inlet(rest);
            if (lane < 0 || overflow && goods.getItem(lane).isEmpty() && freeSlots() <= 4 || !goods.insert(rest)) break;
        }
        return offered.getCount() - rest.getCount();
    }
    private StateCode status(StateCode code, Item item, int missing) {
        hint = item;
        deficit = missing;
        return code;
    }
    private StateCode status(StateCode code) { return status(code, Items.AIR, 0); }

    public boolean request(RequestPart part, int amount) {
        return part != null && enqueue(part.item(), Mode.STOCK, amount, false, null);
    }
    public boolean request(Item item, int amount, Mode mode) {
        if (!(level instanceof ServerLevel server) || item == null || item == Items.AIR) return false;
        var table = AtomicTable.of(server);
        boolean possible = switch (mode) {
            case STOCK, CRAFT -> planner.makes(server, item);
            case ATOMS -> learned.contains(item) && table.known(item);
            case DISMANTLE -> amount > 0 && !table.split(item, amount).isEmpty();
        };
        return possible && enqueue(item, mode, amount, false, null);
    }
    public int readyForPickup(RequestPart part) { return goods.count(part.item(), true); }
    public int pending(RequestPart part) {
        int n = 0;
        for (var job : queue) if (job.item == part.item()) n += job.remaining();
        return n;
    }
    public int stocked(Item item) { return goods.count(item, false); }
    /** The yard interleaves its own backorders without disturbing manual requests. */
    public boolean requestFromYard(br.com.quantumindustries.facility.DispatchYard yard, RequestPart part, int wanted) {
        if (yard.getLevel() != level || !yard.ownedBy(owner) || !yard.enabled() || paused || !exporting || part == null
                || pending(part) > 0 || wanted <= 0 || wanted > 64 || readyForPickup(part) > 0) return false;
        return enqueue(part.item(), Mode.STOCK, wanted, false, yard.getBlockPos());
    }
    private boolean enqueue(Item item, Mode mode, int amount, boolean automatic, BlockPos yard) {
        if (!(level instanceof ServerLevel) || owner == null || isRemoved() || !workAllowed() || queue.size() >= QUEUE
                || amount < 1 || amount > 64 || item == Items.AIR) return false;
        var order = new Order(++serial, item, mode, amount, 0, automatic, yard);
        queue.add(order);
        follow(order);
        inventoryChanged();
        return true;
    }
    public void setPaused(boolean value) {
        if (!(level instanceof ServerLevel) || paused == value) return;
        paused = value;
        inventoryChanged();
    }
    public void allowExport(boolean value) {
        if (!(level instanceof ServerLevel) || exporting == value) return;
        exporting = value;
        level.invalidateCapabilities(worldPosition);
        inventoryChanged();
    }
    /** The original single rule. It replaces every other one. */
    public void replenish(RequestPart part, int amount) {
        if (!(level instanceof ServerLevel) || amount < 0 || amount > 64) return;
        for (int i = queue.size() - 1; i >= 0; i--) if (queue.get(i).automatic()) cancel(i);
        reserves.clear();
        if (part != null && amount > 0) reserves.put(part.item(), amount);
        inventoryChanged();
    }
    /** Keeps an item ready in the delivery tray. Zero removes the rule and its pending order. */
    public boolean reserve(Item item, int amount) {
        if (!(level instanceof ServerLevel server) || amount < 0 || amount > 64) return false;
        if (amount > 0 && (!reserves.containsKey(item) && reserves.size() >= RESERVES || !planner.makes(server, item))) return false;
        for (int i = queue.size() - 1; i >= 0; i--)
            if (queue.get(i).automatic() && queue.get(i).item == item) cancel(i);
        if (amount == 0) reserves.remove(item);
        else reserves.put(item, amount);
        inventoryChanged();
        return true;
    }
    public boolean prioritize(int index) {
        if (!(level instanceof ServerLevel) || index <= 0 || index >= queue.size()) return false;
        queue.addFirst(queue.remove(index));
        inventoryChanged();
        return true;
    }
    public boolean cancel(int index) {
        if (!(level instanceof ServerLevel server) || index < 0 || index >= queue.size()) return false;
        var order = queue.remove(index);
        if (order.automatic) reserves.remove(order.item);
        for (var run : List.copyOf(flights)) if (run.order == order.serial) {
            cancelled(server, run);
            // A sleeping endpoint keeps its physical inputs. The orphan check releases it on load.
            flights.remove(run);
        }
        if (!occupied()) progress = 0;
        close(order, true);
        state = status(StateCode.CANCELLED, order.item, 0);
        inventoryChanged();
        update(true);
        return true;
    }

    @Override public ConnectionMode itemMode(Direction face) {
        if (face == null) return exporting ? ConnectionMode.AUTO : ConnectionMode.PULL;
        if (face == Direction.UP) return ConnectionMode.PULL;
        if (face == Direction.DOWN && exporting) return ConnectionMode.PUSH;
        return ConnectionMode.NONE;
    }
    private ResourceHandler<ItemResource> slots(int start, int end) {
        var handlers = new ArrayList<ResourceHandler<ItemResource>>();
        for (int i = start; i < end; i++) {
            int lane = i;
            handlers.add(new MachineItemSlot(this, () -> goods.getItem(lane), s -> goods.getItems().set(lane, s),
                    i < INPUTS ? OrderStock::plain : null, 64, before -> inventoryChanged())
                    .whenAvailable(() -> workAllowed() && (lane < INPUTS || exporting)));
        }
        return new CombinedResourceHandler<>(handlers);
    }
    private final ResourceHandler<ItemResource> input = slots(0, INPUTS);
    private final ResourceHandler<ItemResource> output = slots(INPUTS, SIZE);
    private final ResourceHandler<ItemResource> both = new CombinedResourceHandler<>(input, output);
    public ResourceHandler<ItemResource> port(Direction face) {
        return switch (itemMode(face)) {
            case AUTO -> both;
            case PULL -> input;
            case PUSH -> output;
            case NONE -> null;
        };
    }
    @Override public boolean canSupply(ItemStack stack) {
        return level instanceof ServerLevel && !isRemoved() && goods.inlet(stack) != -1;
    }
    @Override public boolean supply(ItemStack stack) { return canSupply(stack) && goods.insert(stack); }
    @Override public ItemStack product() {
        if (exporting && workAllowed()) for (int i = INPUTS; i < SIZE; i++) if (!goods.getItem(i).isEmpty()) return goods.getItem(i);
        return ItemStack.EMPTY;
    }
    @Override public ItemStack takeProduct(int limit) { return takeMatching(limit, ignored -> true); }
    @Override public ItemStack takeMatching(int limit, Predicate<ItemStack> accepted) {
        if (!exporting || !workAllowed() || !(level instanceof ServerLevel) || isRemoved() || limit <= 0) return ItemStack.EMPTY;
        for (int i = INPUTS; i < SIZE; i++) {
            var stack = goods.getItem(i);
            if (!stack.isEmpty() && accepted.test(stack.copyWithCount(Math.min(limit, stack.getCount()))))
                return goods.removeItem(i, limit);
        }
        return ItemStack.EMPTY;
    }

    private void snapshot(WorkshopNetwork network) {
        devices = network.deviceCount();
        cableCount = network.cables();
        stationMask = network.stationMask();
        banks = network.banks().size();
        archives = 0;
        Arrays.fill(balances, 0);
        if (network.conflict() || network.oversized()) return;
        for (var bank : network.banks()) {
            archives |= bank.installedMask();
            for (int i = 0; i < balances.length; i++) balances[i] += bank.balance(i);
        }
    }
    private void follow(Order order) {
        traces.computeIfAbsent(order.serial, ignored -> new JobTrace(order)).order = order;
        while (traces.size() > QUEUE + HISTORY) {
            var old = traces.entrySet().stream().filter(e -> e.getValue().closed).findFirst();
            if (old.isEmpty()) break;
            traces.remove(old.get().getKey());
        }
    }
    private void close(Order order, boolean cancelled) {
        follow(order);
        var trace = traces.get(order.serial);
        trace.closed = true;
        trace.cancelled = cancelled;
    }
    /** Notes who works on what. The cascade and the analysis read these numbers, production never does. */
    private void note(Order order, Run run, OrderPlanner.Kind kind, Item machine, Item output, List<ItemStack> unit,
                      List<ItemStack> consumed, int batches, int amount, long energy, int ticks) {
        follow(order);
        traces.get(order.serial).start(run.ticket.serial(), new JobTrace.Key(kind, machine, output), run.endpoint,
                unit.stream().filter(stack -> !stack.isEmpty()).toList(), consumed, amount);
        for (var stack : consumed) if (!stack.isEmpty()) ledger.flow(stack.getItem()).used += stack.getCount();
        ledger.work(machine, energy, batches, ticks);
    }
    /** New units count from the cargo, so an order never counts pieces that were already on the shelf. */
    private void collect(ServerLevel level, Run run, WorkCell cell, List<ItemStack> cargo) {
        var trace = traces.get(run.order);
        if (trace != null) trace.finish(run.ticket.serial(), cargo, true);
        for (var stack : cargo) ledger.flow(stack.getItem()).made += stack.getCount();
        for (int i = 0; i < queue.size(); i++) {
            var order = queue.get(i);
            if (order.serial != run.order || order.mode == Mode.STOCK) continue;
            int made = 0;
            if (order.mode == Mode.DISMANTLE) made = cell instanceof AtomicBank bank ? bank.formula().getCount() : 0;
            else for (var stack : cargo) if (stack.is(order.item)) made += stack.getCount();
            made = Math.min(made, order.remaining());
            if (made == 0) return;
            var next = order.collect(made);
            delivered += made;
            if (next.remaining() > 0) {
                queue.set(i, next);
                follow(next);
                return;
            }
            queue.remove(i);
            close(next, false);
            finished = next;
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, .4f, 1.35f);
            return;
        }
    }
    private Order finished;
    private StateCode follow(ServerLevel level, WorkshopNetwork network, Run run) {
        var endpoint = run.endpoint;
        var commission = run.ticket;
        if (!level.hasChunkAt(endpoint)) return StateCode.UNLOADED;
        var cell = cell(level, endpoint);
        if (!network.reaches(endpoint) && cell != null && commission.equals(cell.commission())) return StateCode.DETACHED;
        if (cell == null || !commission.equals(cell.commission())) {
            // Breaking a workstation already drops its physical inventory. Never materialize a replacement here.
            flights.remove(run);
            var trace = traces.get(run.order);
            if (trace != null) trace.finish(commission.serial(), List.of(), false);
            changed();
            paused = true;
            return StateCode.LOST;
        }
        if (cell.completed()) {
            var cargo = cell.cargo();
            var restored = goods.afterReturn(cargo);
            if (restored == null) return StateCode.STOCK;
            network.signal(level, endpoint);
            collect(level, run, cell, cargo);
            cell.release(commission, true);
            goods.apply(restored);
            if (exporting && finished != null && finished.mode != Mode.DISMANTLE)
                for (int left = finished.total, n; left > 0 && (n = goods.deliver(finished.item, left)) > 0; ) left -= n;
            flights.remove(run);
            changed();
            operations += run.ticket.batches();
            steps = Math.max(0, steps - 1);
            return StateCode.RUNNING;
        }
        if (cell == bench) {
            progress = bench.percent();
            return StateCode.RUNNING;
        }
        if (cell instanceof PlantBlockEntity plant) {
            progress = Math.round(100 * plant.statusProgress());
            return switch (plant.reason()) {
                case RUNNING, EMPTY, READY -> StateCode.RUNNING;
                case NO_AIR -> StateCode.PROFILE;
                case VENT -> StateCode.VENT;
                case COOLANT -> StateCode.COOLANT;
                case HEAD -> StateCode.HEAD;
                case POWER -> StateCode.CELL_POWER;
                case INCOMPLETE -> StateCode.RECIPE;
                default -> StateCode.BLOCKED;
            };
        }
        if (cell instanceof AtomicBank bank) {
            progress = Math.round(100 * bank.statusProgress());
            return switch (bank.reason()) {
                case POWER -> StateCode.CELL_POWER;
                case EMPTY, FORMING, RECOVERING, READY -> StateCode.RUNNING;
                case RIGHT, LEFT -> StateCode.HEAD;
                case MATERIAL -> StateCode.ATOMS;
                case FULL -> StateCode.LEDGER;
                case ARCHIVE -> StateCode.CARD;
                case UNKNOWN -> StateCode.RECIPE;
                default -> StateCode.BLOCKED;
            };
        }
        return StateCode.BLOCKED;
    }
    private StateCode operate(ServerLevel level) {
        if (!occupied() && paused) {
            snapshot(WorkshopNetwork.scan(level, worldPosition));
            return state == StateCode.LOST ? state : StateCode.PAUSED;
        }
        if (!occupied() && !queue.isEmpty() && queue.getFirst().yard != null) {
            // A replacement console, a removed rule or a split network revokes new work.
            // A batch already at a workstation always returns its physical cargo first.
            var order = queue.getFirst();
            var jobs = WorkshopNetwork.scan(level, worldPosition);
            if (!exporting || jobs.conflict() || jobs.oversized() || !jobs.reaches(order.yard)
                    || !level.hasChunkAt(order.yard)
                    || !(level.getBlockEntity(order.yard) instanceof br.com.quantumindustries.facility.DispatchYard yard)
                    || !yard.ownedBy(owner) || !yard.wants(order.part())) {
                close(queue.removeFirst(), true);
                changed();
                return status(StateCode.CANCELLED);
            }
        }
        if (!occupied() && queue.isEmpty() && !reserves.isEmpty()) {
            // Each turn starts at the next rule, so one blocked item does not hold back the others.
            var rules = List.copyOf(reserves.keySet());
            for (int i = 0; i < rules.size(); i++) {
                var item = rules.get(Math.floorMod(rule + i, rules.size()));
                int missing = reserves.get(item) - goods.count(item, true);
                if (missing <= 0) continue;
                enqueue(item, Mode.STOCK, missing, true, null);
                rule = Math.floorMod(rule + i, rules.size());
                break;
            }
        }
        if (!occupied() && !queue.isEmpty() && queue.getFirst().mode == Mode.STOCK) {
            var order = queue.getFirst();
            Item target = order.item;
            if (goods.count(target, false) > 0) {
                int n = goods.deliver(target, order.remaining());
                if (n == 0) return status(StateCode.OUTPUT, target, order.remaining());
                delivered += n;
                progress = 100;
                steps = quote = 0;
                var current = order.collect(n);
                follow(current);
                if (current.remaining() > 0) queue.set(0, current);
                else {
                    queue.removeFirst();
                    close(current, false);
                    level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, .4f, 1.35f);
                }
                changed();
                return status(StateCode.COMPLETE, target, n);
            }
        }

        var network = WorkshopNetwork.scan(level, worldPosition);
        snapshot(network);
        if (network.oversized()) return StateCode.TOO_LONG;
        if (network.conflict()) return StateCode.CONFLICT;
        if (occupied()) {
            var result = StateCode.RUNNING;
            finished = null;
            for (var run : List.copyOf(flights)) {
                var code = follow(level, network, run);
                if (code != StateCode.RUNNING && result != StateCode.LOST) result = code;
            }
            if (!occupied()) progress = 0;
            if (finished != null && result == StateCode.RUNNING && !occupied())
                return status(StateCode.COMPLETE, finished.item, finished.total);
            return result;
        }
        if (queue.isEmpty()) {
            steps = quote = 0;
            if (state == StateCode.COMPLETE || state == StateCode.CANCELLED) return state;
            return status(StateCode.IDLE);
        }
        progress = 0;
        var order = queue.getFirst();
        if (order.mode.matter()) return convert(level, network, order);
        // Only the processor's own grid works without a data bus.
        if (cableCount == 0 && order.mode == Mode.STOCK) return status(StateCode.WIRE, ModBlocks.DATA_BUS.get().asItem(), 1);
        var plan = planner.plan(level, network, shelf(order), remoteStock(order), order.item, outstanding(order), accelerated);
        steps = plan.batches();
        quote = Math.max(0, plan.energy() - (OrderPlanner.START_COST - dispatchCost()) * plan.batches());
        if (plan.next() == null) {
            // A missing ingredient in one automatic bay must not starve a different product.
            if (order.yard != null && queue.size() > 1) {
                queue.addLast(queue.removeFirst());
                changed();
            } else if (order.automatic && reserves.size() > 1) {
                queue.removeFirst();
                if (traces.get(order.serial) instanceof JobTrace trace && trace.lines.isEmpty()) traces.remove(order.serial);
                else close(order, true);
                rule++;
                changed();
            }
            return status(plan.reason(), plan.hint(), plan.amount());
        }
        var rack = cabinet();
        int local = rack == null ? 1 : rack.dispatchLanes(accelerated);
        if (!accelerated && rack != null && local > 0 && energy() >= rack.fee() && plan.batches() == 1
                && (order.remaining() > local || queue.size() > 1) && rack.wakingOrbit(this))
            return status(StateCode.BUSY);
        int lanes = local + (accelerated || local == 0 || rack == null ? 0 : Math.max(0, rack.orbitalLanes()));
        int fee = rack == null ? OrderPlanner.START_COST : rack.fee();
        if (energy() < fee) return status(StateCode.POWER);
        int charged = 0;
        // Each lane gets a distinct workstation and a new snapshot of what is still on the shelf.
        // Parallelize direct recipes only. A dependency is collected and replanned before another batch.
        for (var row : queue) {
            if (row.mode.matter()) continue;
            // A large virtual group must not drain the ingredients of a prioritized multi-step order.
            if (accelerated && row != order && plan.batches() > 1) break;
            int outstanding = outstanding(row);
            if (outstanding <= 0 || flights.size() == lanes || energy() < fee) continue;
            var request = row == order ? plan : planner.plan(level, network, shelf(row), Map.of(), row.item, outstanding, accelerated);
            while (request.next() != null && outstanding > 0 && flights.size() < lanes && energy() >= fee) {
                var unit = request.next();
                boolean cpu = unit.bench() != null;
                boolean direct = (cpu || request.batches() == 1) && unit.output().is(row.item);
                if (!flights.isEmpty() && !direct || cpu && flights.size() >= local) break;
                boolean boost = accelerated && (cpu || unit.station() != null);
                int price = fee + (boost ? unit.power() : 0);
                if (energy() < price) {
                    if (flights.isEmpty()) return status(StateCode.POWER);
                    break;
                }
                int copies = 1;
                if (cpu || boost && direct) {
                    int needed = direct ? Math.ceilDiv(outstanding, unit.output().getCount()) : request.repeats();
                    copies = Math.min(boost ? Commission.WIDTH : QuantumBench.WIDTH, Math.min(needed, energy() / price));
                    // Two stacks per group keep the shelf able to take the product back.
                    copies = cpu ? Math.min(copies, Math.max(1, 2 * unit.output().getMaxStackSize() / unit.output().getCount()))
                            : unit.recipe().value().batchLimit(copies);
                    if (copies == 0) break;
                }
                // Reserve all inputs together, including both lanes when they use the same item.
                var candidate = unit.multiply(copies);
                var after = goods.afterWithdrawal(candidate.inputs());
                while (after == null && copies > 1) {
                    candidate = unit.multiply(--copies);
                    after = goods.afterWithdrawal(candidate.inputs());
                }
                if (after == null) break;
                var step = candidate;
                var ticket = Commission.issue(worldPosition, boost ? copies : 0);
                int gas = 0;
                if (flights.size() >= local) {
                    gas = rack.dispatchRemote(this, () -> step.submit(ticket));
                    if (gas == 0) break;
                } else if (!step.submit(ticket)) break;
                var run = new Run(ticket, step.pos(), row.serial, gas);
                flights.add(run);
                goods.apply(after);
                int charge = price * copies;
                if (!spend(charge)) throw new IllegalStateException("Dispatch energy changed during submission");
                fees += charge;
                charged += charge;
                int ticks = cpu ? ticket.ticks(QuantumBench.TICKS) : unit.station() != null ? ticket.ticks(unit.recipe().value().ticks())
                        : step.bank().library().synthesis().get(step.material()).ticks();
                note(row, run, unit.kind(), cpu ? ModBlocks.QUANTUM_COMPUTER.get().asItem()
                                : level.getBlockState(step.pos()).getBlock().asItem(), step.output().getItem(), unit.inputs(),
                        step.inputs(), copies, step.output().getCount(), charge + (long) ticks * (cpu ? 0 : unit.station() != null
                                ? unit.power() : step.bank().library().synthesis().get(step.material()).power()), ticks);
                network.signal(level, step.pos());
                if (!direct) break;
                outstanding -= step.output().getCount();
                if (outstanding > 0 && flights.size() < lanes && energy() >= fee)
                    request = planner.plan(level, network, shelf(row), Map.of(), row.item, outstanding, accelerated);
            }
            if (row == order && flights.isEmpty()) return status(StateCode.BUSY, plan.hint(), 1);
        }
        lastBatches = batches();
        lastMachines = flights.size();
        lastCharge = charged;
        return status(StateCode.RUNNING, plan.hint(), 0);
    }

    private int outstanding(Order order) {
        return order.remaining() - (order.mode == Mode.STOCK ? goods.count(order.item, false) : 0);
    }
    private Map<Item, Integer> shelf(Order order) {
        var items = goods.counts();
        if (order.mode == Mode.CRAFT) items.remove(order.item);
        return items;
    }
    /** Orders placed at the terminal may use the linked ME storage, like a request made at an ME terminal. */
    boolean terminalOrder() { return !queue.isEmpty() && queue.getFirst().mode != Mode.STOCK; }
    Map<Item, Long> remoteStock(Order order) {
        boolean open = order != null && order.mode != Mode.STOCK || (industrial.requested() & IndustrialController.AUTO) != 0;
        return open ? remoteStock() : Map.of();
    }
    /** The network page can stop or start every free station at once. Each one checks its own permission. */
    public int pauseStations(ServerPlayer user, boolean value) {
        int changed = 0;
        var network = WorkshopNetwork.scan(user.level(), worldPosition);
        for (var plant : network.plants()) if (plant.paused() != value && new RemotePanel(this, plant).valid(user)) {
            plant.setPaused(value);
            changed++;
        }
        return changed;
    }
    private Map<Item, Long> remoteItems = Map.of();
    private long remoteTime = Long.MIN_VALUE;
    Map<Item, Long> remoteStock() {
        if (!(level instanceof ServerLevel server) || owner == null) return Map.of();
        long now = server.getGameTime();
        if (remoteTime != Long.MIN_VALUE && now >= remoteTime && now < remoteTime + 20) return remoteItems;
        remoteTime = now;
        var user = server.getServer().getPlayerList().getPlayer(owner);
        remoteItems = user == null || !industrial.present(this, server, user) ? Map.of() : TerminalLink.read(0, user, this).stock();
        return remoteItems;
    }
    /** Learned formulas run at a bank arm. The order is explicit, so normal production never spends atoms by surprise. */
    private StateCode convert(ServerLevel level, WorkshopNetwork network, Order order) {
        boolean build = order.mode == Mode.ATOMS;
        var item = order.item;
        var table = AtomicTable.of(level);
        steps = 1;
        quote = 0;
        if (network.banks().isEmpty()) return status(StateCode.MACHINE, ModBlocks.ATOMIC_BANK.get().asItem(), 1);
        if (energy() < dispatchCost()) return status(StateCode.POWER);
        int most = Math.min(order.remaining(), new ItemStack(item).getMaxStackSize());
        var problem = StateCode.BUSY;
        Item hint = ModBlocks.ATOMIC_BANK.get().asItem();
        int amount = 1;
        for (var bank : network.banks()) {
            if (!bank.attached(build)) {
                if (problem == StateCode.BUSY) {
                    problem = StateCode.MACHINE;
                    hint = (build ? ModBlocks.MATTER_ASSEMBLER : ModBlocks.MATTER_DECOMPOSER).get().asItem();
                }
                continue;
            }
            if (build ? !bank.canDispatch() : !bank.canDismantle()) {
                if (problem == StateCode.MACHINE) problem = StateCode.BUSY;
                continue;
            }
            int n = most, energy;
            ItemStack cargo;
            var ticket = Commission.issue(worldPosition, 0);
            ItemStack[] after;
            if (build) {
                var bill = table.cost(item, n);
                while (n > 1 && !bank.affords(bill)) bill = table.cost(item, --n);
                if (bill == null) return status(StateCode.RECIPE, item, 1);
                if (!bank.affords(bill)) {
                    problem = StateCode.ATOMS;
                    hint = item;
                    continue;
                }
                cargo = bank.requiredItem(bill);
                after = goods.afterWithdrawal(List.of(cargo));
                if (after == null) {
                    problem = StateCode.MISSING;
                    hint = cargo.getItem();
                    amount = cargo.getCount();
                    continue;
                }
                energy = bill.energy();
                if (!bank.assemble(ticket, item, n, cargo.copy())) continue;
            } else {
                n = Math.min(n, goods.count(item, false));
                if (n == 0) return status(StateCode.MISSING, item, order.remaining());
                int whole = table.batch(item);
                if (n > whole) n -= n % whole;
                cargo = new ItemStack(item, n);
                var atoms = bank.atoms(cargo);
                if (atoms.isEmpty()) return status(StateCode.MISSING, item, whole - n);
                if (!bank.hasRoom(atoms)) {
                    problem = StateCode.LEDGER;
                    continue;
                }
                after = goods.afterWithdrawal(List.of(cargo));
                energy = atoms.values().stream().mapToInt(Integer::intValue).sum() * AtomicTable.SPLIT_FE;
                if (after == null || !bank.dismantle(ticket, cargo.copy())) continue;
            }
            var run = new Run(ticket, bank.getBlockPos(), order.serial, 0);
            flights.add(run);
            goods.apply(after);
            int fee = dispatchCost();
            if (!spend(fee)) throw new IllegalStateException("Dispatch energy changed during submission");
            fees += fee;
            quote = fee + energy;
            lastBatches = lastMachines = 1;
            lastCharge = fee;
            var arm = (build ? ModBlocks.MATTER_ASSEMBLER : ModBlocks.MATTER_DECOMPOSER).get().asItem();
            note(order, run, build ? OrderPlanner.Kind.BANK : OrderPlanner.Kind.DISMANTLE, arm, item,
                    build ? List.of(cargo) : List.of(new ItemStack(item)), List.of(cargo), 1, n, fee + energy, bank.duration());
            network.signal(level, bank.getBlockPos());
            return status(StateCode.RUNNING, item, 0);
        }
        return status(problem, hint, amount);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (!queue.isEmpty()) {
            ledger.ticks++;
            ledger.waits[state.ordinal()]++;
        }
        if (!workAllowed()) {
            industrial.suspend();
            if (state != StateCode.CABINET) {
                state = status(StateCode.CABINET);
                wait = 0;
                update(true);
            } else update(false);
            return;
        }
        if (!bench.idle() && !owns(bench.commission(), worldPosition)) {
            // Damaged save data: the ingredients go back to the shelf as soon as there is room.
            var back = goods.afterReturn(bench.cargo());
            if (back != null) {
                bench.release(bench.commission(), true);
                goods.apply(back);
            }
        } else if (bench.tick()) {
            changed();
            if (bench.completed()) wait = 0;
        }
        industrial.tick(this, server, owner);
        if (state == StateCode.RUNNING) cycle = (cycle + 1) % 2400;
        if (wait-- > 0) {
            update(false);
            return;
        }
        var previous = state;
        var gap = hint;
        state = operate(server);
        if (state == StateCode.MISSING && (previous != state || gap != hint) && hint != Items.AIR)
            ledger.flow(hint).missed += Math.max(1, deficit);
        wait = accelerated && (occupied() || !queue.isEmpty() && state == StateCode.COMPLETE) ? 0 : occupied() ? 4 : queue.isEmpty() && reserves.isEmpty() ? 39 : state == StateCode.RUNNING ? 1 : 9;
        update(previous != state || occupied());
    }
    public float phase(float partial) {
        float elapsed = level != null && state == StateCode.RUNNING && level.isClientSide()
                ? Math.clamp(level.getGameTime() - sampleTime + partial, 0, 5) : 0;
        return (cycle + elapsed) / 20f;
    }
    @Override public float statusProgress() { return progress / 100f; }
    @Override public Component statusDetail() {
        return hint == Items.AIR ? state.text() : state.text().copy().append(" • ").append(new ItemStack(hint).getHoverName());
    }
    @Override public State statusState() {
        return switch (state) {
            case IDLE, CANCELLED -> State.IDLE;
            case COMPLETE -> State.READY;
            case RUNNING -> State.WORKING;
            default -> State.BLOCKED;
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel server)) return;
        industrial.remove();
        for (var run : flights) {
            var cell = cell(server, run.endpoint);
            if (cell != null) cell.release(run.ticket, false);
        }
        for (int i = 0; i < SIZE; i++) Block.popResource(server, pos, goods.removeItemNoUpdate(i));
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        industrial.save(out);
        if (owner != null) out.putString("owner", owner.toString());
        for (int i = 0; i < SIZE; i++) if (!goods.getItem(i).isEmpty())
            out.store("stock_" + i, ItemStack.CODEC, goods.getItem(i));
        out.putBoolean("quantum_acceleration", accelerated);
        out.putInt("serial", serial);
        out.putBoolean("paused", paused);
        out.putBoolean("exporting", exporting);
        out.putInt("cycle", cycle);
        out.putInt("delivered", delivered);
        out.putInt("operations", operations);
        int n = 0;
        for (var entry : reserves.entrySet()) {
            out.putString("reserve_" + n, id(entry.getKey()));
            out.putInt("amount_" + n++, entry.getValue());
        }
        var lessons = out.list("learned", Identifier.CODEC);
        for (var item : learned) lessons.add(BuiltInRegistries.ITEM.getKey(item));
        ledger.save(out.child("ledger"));
        bench.save(out.child("bench"));
        for (int i = 0; i < queue.size(); i++) {
            var order = queue.get(i);
            out.putInt("id_" + i, order.serial);
            out.putString("part_" + i, id(order.item));
            if (order.mode != Mode.STOCK) out.putString("mode_" + i, order.mode.name());
            out.putInt("total_" + i, order.total);
            out.putInt("delivered_" + i, order.delivered);
            out.putBoolean("auto_" + i, order.automatic);
            if (order.yard != null) out.store("yard_" + i, BlockPos.CODEC, order.yard);
        }
        if (cabinetPos != null) out.store("cabinet", BlockPos.CODEC, cabinetPos);
        out.putLong("fees", fees);
        if (occupied()) {
            var first = flights.getFirst();
            first.ticket.write(out);
            out.putLong("destination", first.endpoint.asLong());
            out.putInt("active", first.order);
            out.putInt("orbital_gas_0", first.orbitalGas);
            for (int i = 1; i < flights.size(); i++) {
                var run = flights.get(i);
                out.store("ticket_" + i, UUIDUtil.CODEC, run.ticket.serial());
                out.putInt("parallel_" + i, run.ticket.parallel());
                out.store("endpoint_" + i, BlockPos.CODEC, run.endpoint);
                out.putInt("active_" + i, run.order);
                out.putInt("orbital_gas_" + i, run.orbitalGas);
            }
            out.putInt("steps", steps);
            out.putInt("estimate", quote);
            out.putString("workpiece", id(hint));
        }
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        cycle = Math.floorMod(in.getIntOr("cycle", 0), 2400);
        state = StateCode.values()[Math.clamp(in.getIntOr("display", 0), 0, StateCode.values().length - 1)];
        sampleTime = in.getLongOr("time", 0);
        progress = Math.clamp(in.getIntOr("percent", 0), 0, 100);
        if (in.getBooleanOr("visual_only", false)) return;
        industrial.load(this, in);
        try { owner = UUID.fromString(in.getStringOr("owner", "")); }
        catch (IllegalArgumentException invalid) { owner = null; }
        for (int i = 0; i < SIZE; i++)
            goods.getItems().set(i, in.read("stock_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        serial = in.getIntOr("serial", 0);
        paused = in.getBooleanOr("paused", false);
        exporting = in.getBooleanOr("exporting", false);
        delivered = Math.max(0, in.getIntOr("delivered", 0));
        operations = Math.max(0, in.getIntOr("operations", 0));
        reserves.clear();
        var single = RequestPart.read(in.getStringOr("keep", ""));
        if (single != null) reserves.put(single.item(), Math.clamp(in.getIntOr("threshold", 1), 1, 64));
        for (int i = 0; i < RESERVES; i++) {
            var item = item(in.getStringOr("reserve_" + i, ""));
            if (item != Items.AIR) reserves.put(item, Math.clamp(in.getIntOr("amount_" + i, 1), 1, 64));
        }
        learned.clear();
        for (var id : in.listOrEmpty("learned", Identifier.CODEC)) {
            var item = BuiltInRegistries.ITEM.getValue(id);
            if (item != Items.AIR && learned.size() < LESSONS) learned.add(item);
        }
        learn();
        ledger.load(in.childOrEmpty("ledger"));
        bench.load(in.childOrEmpty("bench"));
        traces.clear();
        queue.clear();
        for (int i = 0; i < QUEUE; i++) {
            var part = item(in.getStringOr("part_" + i, ""));
            int total = in.getIntOr("total_" + i, 0);
            int done = in.getIntOr("delivered_" + i, 0);
            if (part != Items.AIR && total > 0 && total <= 64 && done >= 0 && done < total)
                queue.add(new Order(in.getIntOr("id_" + i, 0), part, mode(in.getStringOr("mode_" + i, "")), total, done, in.getBooleanOr("auto_" + i, false),
                        in.read("yard_" + i, BlockPos.CODEC).orElse(null)));
        }
        cabinetPos = in.read("cabinet", BlockPos.CODEC).orElse(null);
        fees = Math.max(0, in.getLongOr("fees", 0));
        accelerated = in.getBooleanOr("quantum_acceleration", false);
        lastBatches = lastMachines = lastCharge = 0;
        flights.clear();
        // Lane zero retains the original one-block save format.
        for (int i = 0; i < MAX_FLIGHTS; i++) {
            int parallel = in.getIntOr("parallel_" + i, 0);
            var ticket = i == 0 ? Commission.read(in) : in.read("ticket_" + i, UUIDUtil.CODEC)
                    .map(id -> new Commission(worldPosition, id, parallel)).orElse(null);
            var target = i == 0 ? BlockPos.of(in.getLongOr("destination", 0))
                    : in.read("endpoint_" + i, BlockPos.CODEC).orElse(null);
            int active = in.getIntOr(i == 0 ? "active" : "active_" + i, 0);
            if (ticket != null && ticket.controller().equals(worldPosition) && target != null
                    && queue.stream().anyMatch(order -> order.serial == active)
                    && flights.stream().noneMatch(run -> run.ticket.equals(ticket) || run.endpoint.equals(target)))
                flights.add(new Run(ticket, target, active, Math.clamp(in.getIntOr("orbital_gas_" + i, 0), 0, 10)));
        }
        if (occupied()) {
            steps = Math.clamp(in.getIntOr("steps", 0), 0, 256);
            quote = Math.max(0, in.getIntOr("estimate", 0));
            hint = item(in.getStringOr("workpiece", ""));
        }
        wait = 0;
    }
    private static String id(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }
    private static Item item(String key) {
        var id = key.isEmpty() ? null : Identifier.tryParse(key);
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
    }
    private static Mode mode(String key) {
        for (var mode : Mode.values()) if (mode.name().equals(key)) return mode;
        return Mode.STOCK;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("visual_only", true);
        tag.putInt("stored_fe", energy());
        tag.putInt("display", state.ordinal());
        tag.putInt("percent", progress);
        tag.putLong("time", level == null ? 0 : level.getGameTime());
        tag.putInt("cycle", cycle);
        return tag;
    }
}
