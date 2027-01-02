package br.com.quantumindustries.orders;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import net.minecraft.core.UUIDUtil;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.AtomicTable;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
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
    private static final int BASE_ORDER = 64, ORDER_PER_RACK = 32, QUEUE_PER_RACK = 16;
    /** Squared distance. The console of the largest chamber stands five blocks in front of the computer. */
    public static final int REACH = 121;
    private static final int RACKS_AT_MAXIMUM = Cabinet.MAX_MEMORY_RACKS;
    public static final int CAPACITY = 18000, RATE = 4096, LOCAL_QUEUE = 32, ORBITAL_QUEUE = 128,
            QUEUE = LOCAL_QUEUE + QUEUE_PER_RACK * RACKS_AT_MAXIMUM,
            MAX_ORDER = BASE_ORDER + ORDER_PER_RACK * RACKS_AT_MAXIMUM;
    public static final int MAX_CAPACITY = 512000, MAX_RATE = 65536;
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
    public record Order(int serial, Item item, Mode mode, int total, int delivered, boolean automatic,
                        BlockPos yard, String route, Map<Item, Integer> bankLimit) {
        public Order { bankLimit = Map.copyOf(bankLimit); }
        public Order(int serial, Item item, Mode mode, int total, int delivered, boolean automatic) {
            this(serial, item, mode, total, delivered, automatic, null, "", Map.of());
        }
        public RequestPart part() { return RequestPart.of(item); }
        public boolean managed() { return automatic || yard != null; }
        public int remaining() { return total - delivered; }
        Order collect(int n) { return new Order(serial, item, mode, total, delivered + n, automatic, yard, route, bankLimit); }
        Order collectedMaterials(List<ItemStack> cargo) {
            var remaining = new LinkedHashMap<>(bankLimit);
            for (var stack : cargo) remaining.computeIfPresent(stack.getItem(), (item, n) -> Math.max(0, n - stack.getCount()));
            return new Order(serial, item, mode, total, delivered, automatic, yard, route, remaining);
        }
    }
    private final OrderStock goods = new OrderStock(this::inventoryChanged);
    private final QuantumBench bench = new QuantumBench(this);
    // Each paid orbital job shares the desk position but owns its own saved ingredients and ticket.
    private final List<QuantumBench> benches = List.of(bench, new QuantumBench(this), new QuantumBench(this),
            new QuantumBench(this), new QuantumBench(this));
    private final OrderPlanner planner = new OrderPlanner(this);
    private final UsageLedger ledger = new UsageLedger();
    private final Set<Item> learned = new LinkedHashSet<>();
    private final Map<Integer, JobTrace> traces = new LinkedHashMap<>();
    private static final int LESSONS = 4096, HISTORY = 6;
    private final List<Order> queue = new ArrayList<>();
    private final int[] balances = new int[ElementStock.SYMBOLS.size()];
    private UUID owner;
    private final IndustrialController industrial = new IndustrialController();
    private final MachineBoosts boosts = new MachineBoosts(this);
    private final FactoryDiskRunner diskRunner = new FactoryDiskRunner();
    public MachineBoosts boosts() { return boosts; }
    public int auxiliaryHeat() { return industrial.loadUnits() + boosts.loadUnits(); }
    public int diskHeat() { return diskRunner.heatLoad(); }
    public IndustrialController industrial() { return industrial; }
    void payIndustrial(int cost) {
        if (!spend(cost)) throw new IllegalStateException("Industrial energy preflight changed");
    }
    private static Runnable clientLoad = () -> {};
    public static void setClientLoadListener(Runnable listener) {
        clientLoad = java.util.Objects.requireNonNull(listener);
    }
    @Override public void setLevel(net.minecraft.world.level.Level newLevel) {
        super.setLevel(newLevel);
        if (newLevel.isClientSide()) clientLoad.run();
        industrial.restoreJobs(this);
    }
    @Override public void setRemoved() {
        industrial.disconnect();
        boosts.suspend();
        diskRunner.suspend();
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        industrial.disconnect();
        boosts.suspend();
        diskRunner.suspend();
        super.onChunkUnloaded();
    }
    public static final int LOCAL_GROUPS = 16;
    private static final int MAX_FLIGHTS = LOCAL_GROUPS + 16;
    private boolean accelerated;
    private int lastBatches, lastMachines, lastCharge;
    private record DiskCapture(FactoryDiskRunner.Kind kind, Identifier recipeId, int batches,
                               List<ItemStack> inputs, List<Identifier> cells, long energy, int cooling, int duration) {
        void save(ValueOutput out) {
            out.putString("kind", kind.name());
            out.putString("recipe", recipeId.toString());
            out.putInt("batches", batches);
            var inList = out.list("inputs", ItemStack.CODEC);
            inputs.forEach(inList::add);
            if (!cells.isEmpty()) {
                var cellList = out.list("cells", Identifier.CODEC);
                cells.forEach(cellList::add);
            }
            out.putLong("fe", energy);
            out.putInt("cooling", cooling);
            out.putInt("duration", duration);
        }
        static DiskCapture load(ValueInput in) {
            var kindText = in.getStringOr("kind", "");
            var recipe = Identifier.tryParse(in.getStringOr("recipe", ""));
            int batches = in.getIntOr("batches", 0);
            long fe = in.getLongOr("fe", -1L);
            int cooling = in.getIntOr("cooling", -1);
            int duration = in.getIntOr("duration", 0);
            if (recipe == null || batches < 1 || fe < 0 || cooling < 0 || duration < 1) return null;
            FactoryDiskRunner.Kind kind;
            try { kind = FactoryDiskRunner.Kind.valueOf(kindText); }
            catch (IllegalArgumentException invalid) { return null; }
            var inputs = new ArrayList<ItemStack>();
            in.listOrEmpty("inputs", ItemStack.CODEC).forEach(inputs::add);
            var cells = new ArrayList<Identifier>();
            in.listOrEmpty("cells", Identifier.CODEC).forEach(cells::add);
            return inputs.isEmpty() ? null : new DiskCapture(kind, recipe, batches, List.copyOf(inputs), List.copyOf(cells), fe, cooling, duration);
        }
    }
    private static final class OrderCapture {
        boolean valid = true;
        FactoryDiskRunner.Kind kind;
        Identifier recipeId;
        List<Identifier> cells = List.of();
        int batches, cooling, duration;
        long energy;
        final List<ItemStack> inputs = new ArrayList<>(), outputs = new ArrayList<>();
        void record(DiskCapture run, List<ItemStack> cargo) {
            if (!valid) return;
            if (run == null || cargo.isEmpty()) { valid = false; return; }
            for (var stack : cargo) if (!OrderStock.plain(stack)) { valid = false; return; }
            if (kind == null) {
                kind = run.kind;
                recipeId = run.recipeId;
                cells = run.cells;
            } else if (kind != run.kind || !recipeId.equals(run.recipeId) || !cells.equals(run.cells)) {
                valid = false;
                return;
            }
            batches += run.batches;
            energy += run.energy;
            cooling = Math.max(cooling, run.cooling);
            duration += run.duration;
            inputs.addAll(run.inputs);
            for (var stack : cargo) outputs.add(stack.copy());
        }
        FactoryDiskRunner.Line finish() {
            if (!valid || kind == null || recipeId == null || batches < 1 || inputs.isEmpty() || outputs.isEmpty()) return null;
            return new FactoryDiskRunner.Line(kind, recipeId, batches, inputs, outputs, cells, energy, cooling, Math.max(1, duration));
        }
    }
    private record Run(Commission ticket, BlockPos endpoint, int order, int orbitalGas, ItemStack expected, DiskCapture capture) {
        Run(Commission ticket, BlockPos endpoint, int order, int orbitalGas) {
            this(ticket, endpoint, order, orbitalGas, ItemStack.EMPTY, null);
        }
        Run(Commission ticket, BlockPos endpoint, int order, int orbitalGas, ItemStack expected) {
            this(ticket, endpoint, order, orbitalGas, expected, null);
        }
    }
    private final Map<Integer, OrderCapture> orderCaptures = new LinkedHashMap<>();
    private final List<Run> flights = new ArrayList<>(MAX_FLIGHTS);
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
        super(ModBlocks.COMPUTER_ENTITY.get(), pos, state, MAX_CAPACITY, MAX_RATE);
    }
    @Override public int capacity() {
        return CAPACITY + (MAX_CAPACITY - CAPACITY) * memoryRacks() / RACKS_AT_MAXIMUM;
    }
    @Override protected int receiveRateLimit() {
        return RATE + (MAX_RATE - RATE) * memoryRacks() / RACKS_AT_MAXIMUM;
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
        if (!canManage(user) && !(ownedBy(user.getUUID()) && reaches(user, cabinet)) || cabinetPos == null || !level.hasChunkAt(cabinetPos)) return false;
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
        if (socket == null || !level.hasChunkAt(socket)) return null;
        var plug = level.getBlockState(socket);
        var outward = plug.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? plug.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                : hub.front().getOpposite();
        var outside = socket.relative(hub.customRoom() ? outward : hub.front().getOpposite());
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
    public boolean overclockAvailable() {
        var rack = cabinet();
        return rack != null && rack.overclockReady(this);
    }
    public boolean overclockReady() {
        return accelerated && overclockAvailable();
    }
    public boolean autarchyReady() {
        var rack = cabinet();
        return rack != null && rack.autarchyReady(this);
    }
    public ItemStack cartridge(br.com.quantumindustries.facility.CabinetModule slot) {
        var rack = cabinet();
        return rack == null ? ItemStack.EMPTY : rack.module(slot);
    }
    /** Cartridges move only by the owner beside the machine, and never under running work. */
    public boolean cartridgesOpen(ServerPlayer user) { return canUse(user) && flights.isEmpty(); }
    public void swapCartridge(br.com.quantumindustries.facility.CabinetModule slot, ItemStack stack) {
        var rack = cabinet();
        if (rack != null) rack.swapModule(slot, stack);
    }
    public boolean diskRecorded() {
        var rack = cabinet();
        return rack != null && FactoryDiskRunner.hasLine(rack.module(br.com.quantumindustries.facility.CabinetModule.FACTORY));
    }
    public int diskProgress() { return diskRunner.progress(); }
    public boolean clearDisk() {
        if (!(level instanceof ServerLevel)) return false;
        var rack = cabinet();
        if (rack == null || !rack.permits(this)) return false;
        var disk = rack.module(br.com.quantumindustries.facility.CabinetModule.FACTORY);
        if (disk.isEmpty() || !FactoryDiskRunner.hasLine(disk)) return false;
        diskRunner.reset();
        diskRunner.clearSamples();
        changed();
        return rack.writeModule(this, br.com.quantumindustries.facility.CabinetModule.FACTORY, FactoryDiskRunner::clearLine);
    }
    boolean diskBlockedByOrders() {
        if (paused || occupied()) return true;
        for (var order : queue) if (!order.automatic() || order.yard() != null) return true;
        return false;
    }
    boolean spendDiskEnergy(int amount) {
        if (amount < 0 || !spend(amount)) return false;
        fees += amount;
        return true;
    }
    public int parallelWidth() { return overclockReady() ? Commission.OVERCLOCK_WIDTH : Commission.WIDTH; }
    private Commission commission(int parallel) {
        return Commission.issue(worldPosition, parallel, overclockReady() ? Commission.OVERCLOCK_SPEED : Commission.SPEED);
    }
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
    private QuantumBench grid(Commission ticket) {
        for (var work : benches) if (ticket.equals(work.commission())) return work;
        return null;
    }
    private WorkCell cell(ServerLevel server, Run run) {
        var pos = run.endpoint;
        if (pos.equals(worldPosition)) return grid(run.ticket);
        if (!run.expected.isEmpty() && server.hasChunkAt(pos)
                && LineRecipe.Kind.device(server.getBlockState(pos)) != null)
            return new LineWork(run.ticket, server, operator(server), pos, run.expected);
        return server.hasChunkAt(pos) && server.getBlockEntity(pos) instanceof WorkCell cell ? cell : null;
    }
    private void cancelled(ServerLevel server, Run run) {
        var cell = cell(server, run);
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
                && player.level().mayInteract(player, worldPosition) && player.distanceToSqr(worldPosition.getCenter()) <= REACH) {
            owner = player.getUUID();
            changed();
        }
        return canManage(player);
    }
    /** In a large free room the computer may stand out of reach, so the console in use vouches for its player. */
    public boolean bind(ServerPlayer player, Cabinet console) {
        if (!reaches(player, console)) return bind(player);
        if (owner == null) {
            owner = player.getUUID();
            changed();
        }
        return ownedBy(player.getUUID());
    }
    private boolean reaches(ServerPlayer player, Cabinet console) {
        return console.customRoom() && console.getLevel() == level && !isRemoved() && console.canUse(player)
                && console.computerPos().equals(worldPosition) && player.level().mayInteract(player, worldPosition);
    }
    public boolean canUse(ServerPlayer user) { return canManage(user) && workAllowed(); }
    /** Also accepts the owner's paired suit. Machine panels and links still require canUse. */
    public boolean serves(ServerPlayer user) {
        return canUse(user) || br.com.quantumindustries.facility.SuitTerminal.allows(user, this);
    }
    private boolean canManage(ServerPlayer user) {
        return user.getUUID().equals(owner) && user.level() == level && !isRemoved() && user.isAlive()
                && user.mayBuild() && !user.isSpectator() && user.level().mayInteract(user, worldPosition)
                && user.distanceToSqr(worldPosition.getCenter()) <= REACH;
    }
    public Order order(int index) { return index >= 0 && index < queue.size() ? queue.get(index) : null; }
    public StateCode state() { return state; }
    public Item hint() { return hint; }
    public int deficit() { return deficit; }
    // A rotating reserve rule must never transfer its deficit to the next order.
    private Order plannedOrder, attemptedImport;
    private LinePlan.Pending pendingLine;
    private OrbitalBatch orbitalBatch;
    boolean beginImport() {
        if (wait <= 0 || state != StateCode.MISSING || queue.isEmpty() || queue.getFirst() != plannedOrder
                || deficit <= 0 || hint == Items.AIR) return false;
        attemptedImport = plannedOrder;
        return true;
    }
    /** Largest amount a single order accepts. */
    public int maxOrder() {
        return BASE_ORDER + ORDER_PER_RACK * memoryRacks();
    }
    private int memoryRacks() {
        var rack = cabinet();
        return rack == null ? 0 : rack.memoryRackCount();
    }
    /** Items per second delivered by the factory disk. */
    public float diskRate() {
        return level instanceof ServerLevel server ? diskRunner.rate(server) : 0f;
    }
    public int queueLimit() {
        int scaled = LOCAL_QUEUE + QUEUE_PER_RACK * memoryRacks();
        return Math.min(QUEUE, Math.max(orbitalLanes() > 0 ? ORBITAL_QUEUE : LOCAL_QUEUE, scaled));
    }
    public int queued() { return queue.size(); }

    public record Completion(Item item, int count) {}
    public static final int RECENT = 4;
    private final List<Completion> recent = new ArrayList<>(RECENT);
    private int completionId;
    public int completionId() { return completionId; }
    public Completion completion(int index) { return index < recent.size() ? recent.get(index) : null; }

    private void completed(Item output, List<ItemStack> cargo) {
        if (output == null || output == Items.AIR) return;
        int count = 0;
        for (var stack : cargo) if (stack.is(output)) count += stack.getCount();
        if (count <= 0) return;
        if (recent.size() == RECENT) recent.removeLast();
        recent.addFirst(new Completion(output, count));
        completionId++;
    }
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
    List<QuantumBench> benches() { return benches; }
    QuantumBench availableBench() {
        if (bench.idle()) return bench;
        if (remoteFlights() < orbitalLanes())
            for (var work : benches) if (work.idle()) return work;
        return null;
    }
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
    boolean hasLineJob(BlockPos pos) {
        for (var run : flights) if (!run.expected.isEmpty() && run.endpoint.equals(pos)) return true;
        return false;
    }
    public int activeSerial() { return occupied() ? flights.getFirst().order : 0; }

    private void inventoryChanged() {
        if (level instanceof ServerLevel) {
            learn();
            changed();
            plannedOrder = attemptedImport = null;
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
        if (mode == Mode.CRAFT) {
            var plan = linePlan(server, WorkshopNetwork.scan(server, worldPosition), item, amount, "");
            if (plan != null) return enqueue(item, mode, amount, false, null, plan.option(dispatchCost()));
        }
        // Loose pieces that do not add up to whole atoms would stay behind and hold the queue.
        int whole = mode == Mode.DISMANTLE ? AtomicTable.of(server).batch(item) : 1;
        if (amount > whole) amount -= amount % whole;
        boolean possible = switch (mode) {
            case STOCK -> planner.makes(server, item);
            case CRAFT -> planner.makes(server, item)
                    || autarchyReady() && learned.contains(item) && AtomicTable.of(server).known(item);
            case ATOMS -> learned.contains(item) && AtomicTable.of(server).known(item);
            case DISMANTLE -> amount > 0 && !AtomicTable.of(server).split(item, amount).isEmpty();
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
                || pending(part) > 0 || wanted <= 0 || wanted > maxOrder() || readyForPickup(part) > 0) return false;
        return enqueue(part.item(), Mode.STOCK, wanted, false, yard.getBlockPos());
    }
    /** Pin a validated, server-generated route across replanning, partial deliveries and save/load. */
    public boolean orderRoute(Item item, int amount, Mode mode, String route) {
        return orderRoute(item, amount, mode, route, null);
    }
    public boolean orderRoute(Item item, int amount, Mode mode, String route, CascadeReport.Option preview) {
        if (!(level instanceof ServerLevel server) || amount < 1 || amount > maxOrder() || item == null || item == Items.AIR
                || (mode != Mode.CRAFT && mode != Mode.ATOMS)) return false;
        invalidateRemoteStock();
        var options = CascadeReport.quote(0, this, item, amount).options();
        if (route.isEmpty() && options.size() == 1) route = options.getFirst().key();
        for (var option : options) {
            if (!option.key().equals(route) || option.atomic() != (mode == Mode.ATOMS)) continue;
            if (preview != null && !preview.equals(option)) return false;
            if (option.external()) {
                var user = owner == null ? null : server.getServer().getPlayerList().getPlayer(owner);
                if (user == null || !industrial.present(this, server, user) || !TerminalLink.canSupply(user, this, option))
                    return false;
            }
            return enqueue(item, mode, amount, false, null, option);
        }
        return false;
    }
    private boolean enqueue(Item item, Mode mode, int amount, boolean automatic, BlockPos yard) {
        return enqueue(item, mode, amount, automatic, yard, null);
    }
    private boolean enqueue(Item item, Mode mode, int amount, boolean automatic, BlockPos yard, CascadeReport.Option option) {
        if (!(level instanceof ServerLevel) || owner == null || isRemoved() || !workAllowed() || queue.size() >= queueLimit()
                || amount < 1 || amount > maxOrder() || item == Items.AIR) return false;
        var limits = new LinkedHashMap<Item, Integer>();
        if (option != null && option.mixed()) for (var source : option.sources())
            if (source.bank() > 0) limits.put(source.item(), source.bank());
        var order = new Order(++serial, item, mode, amount, 0, automatic, yard, option == null ? "" : option.key(), limits);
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
        if (!(level instanceof ServerLevel) || amount < 0 || amount > maxOrder()) return;
        for (int i = queue.size() - 1; i >= 0; i--) if (queue.get(i).automatic()) cancel(i);
        reserves.clear();
        if (part != null && amount > 0) reserves.put(part.item(), amount);
        inventoryChanged();
    }
    /** Keeps an item ready in the delivery tray. Zero removes the rule and its pending order. */
    public boolean reserve(Item item, int amount) {
        if (!(level instanceof ServerLevel server) || amount < 0 || amount > maxOrder()) return false;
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
        if (order.automatic && order.mode != Mode.DISMANTLE) reserves.remove(order.item);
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
        while (traces.size() > queue.size() + HISTORY) {
            var old = traces.entrySet().stream().filter(e -> e.getValue().closed).findFirst();
            if (old.isEmpty()) break;
            traces.remove(old.get().getKey());
        }
    }
    private void close(Order order, boolean cancelled) {
        if (pendingLine != null && pendingLine.serial() == order.serial) pendingLine = null;
        orbitalBatch = null;
        orderCaptures.remove(order.serial);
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
        Item product = trace == null ? null : trace.finish(run.ticket.serial(), cargo, true);
        completed(product, cargo);
        for (var stack : cargo) ledger.flow(stack.getItem()).made += stack.getCount();
        for (int i = 0; i < queue.size(); i++) {
            var order = queue.get(i);
            if (order.serial != run.order || order.mode == Mode.STOCK) continue;
            if (order.mode == Mode.CRAFT) {
                var capture = orderCaptures.computeIfAbsent(order.serial, ignored -> new OrderCapture());
                capture.record(run.capture, cargo);
            }
            int made = 0;
            if (order.mode == Mode.DISMANTLE) made = cell instanceof AtomicBank bank ? bank.formula().getCount() : 0;
            else for (var stack : cargo) if (stack.is(order.item)) made += stack.getCount();
            made = Math.min(made, order.remaining());
            if (made == 0) {
                if (cell instanceof AtomicBank && order.route.startsWith("mixed/")) {
                    var next = order.collectedMaterials(cargo);
                    queue.set(i, next);
                    follow(next);
                }
                return;
            }
            var next = order.collect(made);
            delivered += made;
            if (next.remaining() > 0) {
                queue.set(i, next);
                follow(next);
                return;
            }
            if (order.mode == Mode.CRAFT) recordDisk(level, order.serial);
            queue.remove(i);
            close(next, false);
            finished = next;
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, .4f, 1.35f);
            return;
        }
    }
    private void recordDisk(ServerLevel level, int orderSerial) {
        var capture = orderCaptures.remove(orderSerial);
        if (capture == null) return;
        var rack = cabinet();
        if (rack == null || !rack.permits(this)) return;
        var disk = rack.module(br.com.quantumindustries.facility.CabinetModule.FACTORY);
        if (disk.isEmpty() || FactoryDiskRunner.hasLine(disk)) return;
        var line = capture.finish();
        if (line == null || !FactoryDiskRunner.recipeValid(level, line)) return;
        rack.writeModule(this, br.com.quantumindustries.facility.CabinetModule.FACTORY,
                stack -> FactoryDiskRunner.writeLine(stack, line));
    }
    private Order finished;
    private StateCode follow(ServerLevel level, WorkshopNetwork network, Run run) {
        var endpoint = run.endpoint;
        var commission = run.ticket;
        if (!level.hasChunkAt(endpoint)) return StateCode.UNLOADED;
        var cell = cell(level, run);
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
            Runnable overflow = null;
            // Parallel intermediates must not occupy every slot needed for subsequent results.
            if (!cargo.isEmpty() && !network.supply().isEmpty() && (restored == null || freeSlots() <= 2)) {
                for (var order : queue) {
                    if (order.serial != run.order || !order.route.startsWith(LineRecipe.PREFIX)
                            || cargo.getFirst().is(order.item)) continue;
                    var remainders = goods.afterReturn(cargo.subList(1, cargo.size()));
                    if (remainders == null) break;
                    overflow = LineStock.overflow(level, operator(level), network, cargo.getFirst());
                    if (overflow != null) restored = remainders;
                    break;
                }
            }
            if (restored == null) return StateCode.STOCK;
            network.signal(level, endpoint);
            collect(level, run, cell, cargo);
            cell.release(commission, true);
            if (overflow != null) overflow.run();
            goods.apply(restored);
            if (exporting && finished != null && finished.mode != Mode.DISMANTLE)
                for (int left = finished.total, n; left > 0 && (n = goods.deliver(finished.item, left)) > 0; ) left -= n;
            flights.remove(run);
            changed();
            operations += run.ticket.batches();
            steps = Math.max(0, steps - 1);
            return StateCode.RUNNING;
        }
        if (cell instanceof LineWork) return StateCode.RUNNING;
        if (cell instanceof QuantumBench work) {
            progress = work.percent();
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
            int previous = flights.size();
            for (var run : List.copyOf(flights)) {
                var code = follow(level, network, run);
                if (code != StateCode.RUNNING && result != StateCode.LOST) result = code;
            }
            if (!occupied()) progress = 0;
            if (finished != null && result == StateCode.RUNNING && !occupied())
                return status(StateCode.COMPLETE, finished.item, finished.total);
            // Refill idle lanes when an ingredient arrives, even if another machine is still crafting.
            if (!paused && result == StateCode.RUNNING && flights.size() < previous && !queue.isEmpty()
                    && pendingLine != null && pendingLine.matches(level, queue.getFirst()))
                return runLine(level, network, queue.getFirst());
            return result;
        }
        if (queue.isEmpty()) {
            steps = quote = 0;
            if (autarchyReady()) {
                var background = tryBackgroundDismantle(level, network);
                if (background != null) return background;
            }
            if (state == StateCode.COMPLETE || state == StateCode.CANCELLED) return state;
            return status(StateCode.IDLE);
        }
        progress = 0;
        var order = queue.getFirst();
        plannedOrder = order;
        if (order.mode.matter()) return convert(level, network, order);
        if (order.route.startsWith(LineRecipe.PREFIX)) {
            plannedOrder = null; // A wired order never asks ME to fill a deficit.
            return runLine(level, network, order);
        }
        // Only the processor's own grid works without a data bus.
        if (cableCount == 0 && order.mode == Mode.STOCK) return status(StateCode.WIRE, ModBlocks.DATA_BUS.get().asItem(), 1);
        var plan = planner.plan(level, network, shelf(order), remoteStock(order), order, outstanding(order), accelerated);
        steps = plan.batches();
        quote = Math.max(0, plan.energy() - (OrderPlanner.START_COST - dispatchCost()) * plan.batches());
        if (plan.next() == null) {
            // A diagnostic hint may name the finished product or an unavailable alternative.
            // Only a planned withdrawal can supply a confirmed recipe.
            if (order.mode == Mode.CRAFT && !plan.fetch()) plannedOrder = null;
            // Give a rule with stock on ME one transfer attempt before yielding to another rule.
            if (plan.fetch() && attemptedImport != order)
                return status(plan.reason(), plan.hint(), plan.amount());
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
        boolean grid = plan.next().bench() != null;
        int localYield = grid ? (accelerated ? parallelWidth() : QuantumBench.WIDTH) * plan.next().output().getCount() : local;
        if (rack != null && local > 0 && energy() >= rack.fee() && (grid || !accelerated && plan.batches() == 1)
                && (order.remaining() > localYield || queue.size() > 1) && rack.wakingOrbit(this))
            return status(StateCode.BUSY);
        int remote = local == 0 || rack == null ? 0 : Math.max(0, rack.orbitalLanes());
        int lanes = local + remote;
        int fee = rack == null ? OrderPlanner.START_COST : rack.fee();
        if (energy() < fee) return status(StateCode.POWER);
        int charged = 0;
        // Each lane gets a distinct workstation and a new snapshot of what is still on the shelf.
        // Parallelize direct recipes only. A dependency is collected and replanned before another batch.
        for (var row : queue) {
            if (row.mode.matter() || row.route.startsWith(LineRecipe.PREFIX)) continue;
            // A large virtual group must not drain the ingredients of a prioritized multi-step order.
            if (accelerated && row != order && plan.batches() > 1) break;
            int outstanding = outstanding(row);
            if (outstanding <= 0 || flights.size() == lanes || energy() < fee) continue;
            var request = row == order ? plan : planner.plan(level, network, shelf(row), remoteStock(row), row, outstanding, accelerated);
            boolean shared = false;
            while (request.next() != null && outstanding > 0 && flights.size() < lanes && energy() >= fee) {
                var unit = request.next();
                boolean cpu = unit.bench() != null;
                boolean direct = (cpu || request.batches() == 1) && unit.output().is(row.item);
                if (!flights.isEmpty() && !direct && !shared) break;
                int away = remoteFlights();
                boolean extra = cpu && unit.bench() != bench;
                boolean offsite = extra || flights.size() - away >= local;
                if (offsite && (away >= remote || !extra && (cpu || accelerated))) break;
                boolean boost = accelerated;
                int price = fee + (boost ? unit.power() : 0);
                if (energy() < price) {
                    if (flights.isEmpty()) return status(StateCode.POWER);
                    break;
                }
                int copies = 1;
                if (cpu || boost) {
                    int needed = direct ? Math.ceilDiv(outstanding, unit.output().getCount()) : request.repeats();
                    copies = Math.min(boost ? parallelWidth() : QuantumBench.WIDTH, Math.min(needed, energy() / price));
                    // Two stacks per group keep the shelf able to take the product back.
                    copies = cpu ? Math.min(copies, Math.max(1, 2 * unit.output().getMaxStackSize() / unit.output().getCount()))
                            : unit.station() != null ? unit.recipe().value().batchLimit(copies)
                            : unit.material() != null ? unit.bank().batchLimit(unit.material(), copies)
                            : 1;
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
                var ticket = commission(boost ? copies : 0);
                int gas = 0;
                if (offsite) {
                    gas = rack.dispatchRemote(this, () -> step.submit(ticket));
                    if (gas == 0) break;
                } else if (!step.submit(ticket)) break;
                int charge = price * copies;
                int ticks = cpu ? ticket.ticks(QuantumBench.TICKS) : unit.station() != null ? ticket.ticks(unit.recipe().value().ticks())
                        : step.material() != null
                        ? ticket.ticks(step.bank().library().synthesis().get(step.material()).ticks())
                        : autarchyTicks(level, step.output());
                long machineEnergy = cpu ? 0 : unit.station() != null
                        ? (long) ticks * unit.power()
                        : step.material() != null
                        ? (long) copies * step.bank().library().synthesis().get(step.material()).cost()
                        : autarchyEnergy(level, step.output());
                int heat = ticket.load(rack == null ? 3 : rack.tier() + 2);
                DiskCapture capture = row.mode == Mode.CRAFT && unit.station() != null
                        ? new DiskCapture(FactoryDiskRunner.Kind.PLANT, unit.recipe().id().identifier(), copies,
                                step.inputs().stream().map(ItemStack::copy).toList(), List.of(), charge + machineEnergy, heat, Math.max(1, ticks))
                        : row.mode == Mode.CRAFT && cpu && unit.craftId() != null
                        ? new DiskCapture(FactoryDiskRunner.Kind.GRID, unit.craftId(), copies,
                                step.inputs().stream().map(ItemStack::copy).toList(), unit.cells(), charge, heat, Math.max(1, ticks))
                        : null;
                var run = new Run(ticket, step.pos(), row.serial, gas, ItemStack.EMPTY, capture);
                flights.add(run);
                goods.apply(after);
                if (!spend(charge)) throw new IllegalStateException("Dispatch energy changed during submission");
                fees += charge;
                charged += charge;
                note(row, run, unit.kind(), cpu ? ModBlocks.QUANTUM_COMPUTER.get().asItem()
                                : level.getBlockState(step.pos()).getBlock().asItem(), step.output().getItem(), unit.inputs(),
                        step.inputs(), copies, step.output().getCount(), charge + machineEnergy, ticks);
                network.signal(level, step.pos());
                if (!direct) {
                    // Idle twins split a long intermediate. Every lane may bring back a product and a byproduct.
                    int rest = request.repeats() - copies;
                    var twin = boost && unit.station() != null && rest > 0 && freeSlots() >= 2 * flights.size() + 4
                            ? network.ready(unit.recipe().value().station()) : null;
                    if (twin == null) break;
                    request = request.share(twin, rest);
                    shared = true;
                    continue;
                }
                outstanding -= step.output().getCount();
                if (outstanding > 0 && flights.size() < lanes && energy() >= fee)
                    request = planner.plan(level, network, shelf(row), remoteStock(row), row, outstanding, accelerated);
            }
            if (row == order && flights.isEmpty()) return status(StateCode.BUSY, plan.hint(), 1);
        }
        lastBatches = batches();
        lastMachines = flights.size();
        lastCharge = charged;
        return status(StateCode.RUNNING, plan.hint(), 0);
    }

    private static int autarchyEnergy(ServerLevel level, ItemStack output) {
        var bill = AtomicTable.of(level).cost(output.getItem(), output.getCount());
        return bill == null ? 0 : AtomicBank.cycleEnergy(bill.energy());
    }
    private static int autarchyTicks(ServerLevel level, ItemStack output) {
        return Math.max(1, autarchyEnergy(level, output) / AtomicBank.RATE);
    }
    private StateCode tryBackgroundDismantle(ServerLevel level, WorkshopNetwork network) {
        if (paused || reserves.isEmpty() || occupied() || !queue.isEmpty() || !autarchyReady()
                || network.banks().isEmpty() || energy() < dispatchCost()) return null;
        var table = AtomicTable.of(level);
        var rack = cabinet();
        var rules = List.copyOf(reserves.entrySet());
        for (int i = 0; i < rules.size(); i++) {
            var entry = rules.get(Math.floorMod(rule + i, rules.size()));
            var item = entry.getKey();
            int keep = entry.getValue();
            if (keep <= 0 || !table.known(item)) continue;
            if (diskRunner.running() && diskRunner.uses(item, rack)) continue;
            int inShelf = goods.count(item, false);
            int inOutput = goods.count(item, true);
            int surplus = Math.min(inShelf, inShelf + inOutput - keep);
            int whole = table.batch(item);
            if (surplus < whole) continue;
            int take = Math.min(surplus, new ItemStack(item).getMaxStackSize());
            take -= take % whole;
            if (take <= 0) continue;
            var cargo = new ItemStack(item, take);
            var atoms = table.split(item, take);
            if (atoms.isEmpty()) continue;
            boolean ready = false;
            for (var bank : network.banks()) {
                if (bank.attached(false) && bank.canDismantle() && bank.hasRoom(atoms) && bank.takesShell(cargo)) {
                    ready = true;
                    break;
                }
            }
            if (!ready) continue;
            var order = new Order(++serial, item, Mode.DISMANTLE, take, 0, true, null, "", Map.of());
            queue.add(order);
            follow(order);
            var result = convert(level, network, order);
            if (!occupied()) {
                queue.remove(order);
                traces.remove(order.serial);
                continue;
            }
            rule = Math.floorMod(rule + i + 1, rules.size());
            changed();
            return result;
        }
        return null;
    }

    /** The owner only has to be online. The workshop keeps producing while they travel, even to another dimension. */
    ServerPlayer operator(ServerLevel level) {
        var user = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        return user != null && user.isAlive() && user.mayBuild() && !user.isSpectator()
                && level.mayInteract(user, worldPosition) ? user : null;
    }
    LinePlan.Plan linePlan(ServerLevel level, WorkshopNetwork network, Item target, int count, String key) {
        if (network.workstations().isEmpty() || network.conflict() || network.oversized()
                || count < 1 || count > 64) return null;
        var user = operator(level);
        if (user == null) return null;
        var book = LineRecipe.Book.of(level, network);
        if (book.roots(network, target).isEmpty()) return null;
        if (key.startsWith(OrbitalBatch.PREFIX)) return null;
        var search = new LinePlan(level, network);
        if (key.isEmpty() && orbitalLanes() > 0) search.quickSurvey();
        return search.plan(new LineStock(level, user, this, network), target, count, key);
    }

    LinePlan.Plan waitingSteps(ServerLevel level, Order order) {
        if (pendingLine == null || !pendingLine.matches(level, order)) return null;
        return new LinePlan.Plan(pendingLine.root(), List.copyOf(pendingLine.tasks()));
    }

    private StateCode advanceOrbital(ServerLevel level, WorkshopNetwork network, Order order, LineStock stock) {
        if (orbitalBatch == null || !orbitalBatch.matches(level, order)) {
            var root = LineRecipe.Book.of(level, network).roots(network, order.item).stream()
                    .filter(r -> order.route.equals(OrbitalBatch.route(r))).findFirst().orElse(null);
            if (root == null) return status(StateCode.RECIPE, order.item, 1);
            orbitalBatch = new OrbitalBatch(level, order, root, stock);
        }
        if (!orbitalBatch.advance(level, network)) return status(StateCode.RUNNING);
        var pass = orbitalBatch;
        orbitalBatch = null;
        pendingLine = pass.pending(level);
        if (pendingLine != null) return null;
        steps = quote = 0;
        if (queue.size() > 1) queue.addLast(queue.removeFirst());
        return status(StateCode.MISSING, pass.missing(), pass.deficit());
    }

    /** All source stacks stay in the actual desk or barrels until one native operation is accepted. */
    private StateCode runLine(ServerLevel level, WorkshopNetwork network, Order order) {
        var user = operator(level);
        if (user == null || network.workstations().isEmpty()) return status(StateCode.DETACHED);
        var rack = cabinet();
        if (rack == null) return status(StateCode.CABINET);
        int fee = rack.fee();
        if (energy() < fee) return status(StateCode.POWER);
        boolean partial = order.route.startsWith(OrbitalBatch.PREFIX);
        if (partial && (rack.wakingOrbit(this) || rack.orbitalLanes() <= 0))
            return status(StateCode.DETACHED);
        var stock = new LineStock(level, user, this, network);
        if (pendingLine == null || !pendingLine.matches(level, order)) {
            pendingLine = null;
            if (occupied()) return status(StateCode.RUNNING);
            if (partial) {
                var blocked = advanceOrbital(level, network, order, stock);
                if (blocked != null) return blocked;
            } else {
                var search = new LinePlan(level, network);
                var plan = search.plan(stock, order.item, order.remaining(), order.route);
                if (plan == null) return status(StateCode.MISSING, search.missing() == null ? order.item : search.missing(), 1);
                pendingLine = new LinePlan.Pending(order.serial, level, plan);
            }
        }
        int local = rack.dispatchLanes(accelerated);
        if (local == 0 || pendingLine.tasks().size() > 1 && rack.wakingOrbit(this)) return status(StateCode.BUSY);
        int remote = Math.max(0, rack.orbitalLanes());
        steps = pendingLine.tasks().size() + flights.size();
        quote = pendingLine.tasks().size() * fee;
        int charged = 0;
        var assigned = new java.util.HashSet<BlockPos>();
        for (var running : flights) assigned.add(running.endpoint);
        for (var iterator = pendingLine.tasks().iterator(); iterator.hasNext();) {
            var task = iterator.next();
            if (energy() < fee || flights.size() >= local + remote) break;
            var path = task.path();
            boolean cpu = !path.physical();
            var work = cpu ? availableBench() : null;
            if (cpu && work == null) continue;
            boolean offsite = cpu && work != bench || flights.size() - remoteFlights() >= local;
            if (offsite && (remoteFlights() >= remote || work == bench)) continue;
            BlockPos target = worldPosition;
            if (path.kind() != LineRecipe.Kind.GRID) {
                target = null;
                for (var entry : network.workstations().entrySet()) {
                    var pos = entry.getKey();
                    if (entry.getValue() == path.kind() && !assigned.contains(pos)
                            && level.hasChunkAt(pos) && level.mayInteract(user, pos)
                            && (path.kind() != LineRecipe.Kind.SMELT || LineFurnace.ready(level, pos, task.feed().getFirst(), stock))
                            && (!path.kind().fabrication() || PoweredFabrication.ready(level, pos, path))
                            && (path.kind() != LineRecipe.Kind.FILL || PoweredProcessing.ready(level, pos, path))
                            && (path.kind() != LineRecipe.Kind.ASSEMBLY || EnergizedAssembler.ready(level, pos))
                            && (path.kind() != LineRecipe.Kind.TABLE || ExtendedTable.ready(level, pos))) {
                        target = pos;
                        break;
                    }
                }
                if (target == null) continue;
            }
            var device = target;
            var ticket = commission(cpu && accelerated ? 1 : 0);
            var feed = path.kind() == LineRecipe.Kind.SMELT
                    ? LineFurnace.feed(level, device, task.feed(), stock)
                    : path.kind() == LineRecipe.Kind.ALLOY
                    ? PoweredFabrication.feed(level, device, path, task.feed(), stock) : task.feed();
            if (feed.isEmpty()) continue;
            java.util.function.BooleanSupplier accept = () -> stock.submit(feed, () -> {
                var products = path.products(level, task.cells());
                if (products.isEmpty()) return false;
                return switch (path.kind()) {
                    case GRID -> work.begin(ticket, feed, products);
                    case TABLE -> ExtendedTable.ready(level, device) && work.begin(ticket, feed, products);
                    case SMELT -> LineFurnace.start(level, device, feed);
                    case ALLOY, PRESS, ENERGIZE -> PoweredFabrication.start(level, device, path, feed);
                    case FILL -> PoweredProcessing.start(level, device, path, feed.getFirst());
                    case ASSEMBLY -> EnergizedAssembler.start(level, device, feed);
                    case INFUSION -> InfusionAltar.start(level, user, device, path, feed);
                };
            });
            int gas = 0;
            if (offsite) {
                gas = rack.dispatchRemote(this, accept);
                if (gas == 0) continue;
            } else if (!accept.getAsBoolean()) continue;
            iterator.remove();
            if (path.kind() != LineRecipe.Kind.GRID) assigned.add(device);
            var run = new Run(ticket, cpu ? worldPosition : device, order.serial, gas,
                    cpu ? ItemStack.EMPTY : task.output().copy());
            flights.add(run);
            if (!spend(fee)) throw new IllegalStateException("Line energy changed during submission");
            fees += fee;
            charged += fee;
            note(order, run, path.kind() == LineRecipe.Kind.GRID ? OrderPlanner.Kind.CPU : OrderPlanner.Kind.PLANT,
                    path.kind().icon(), task.output().getItem(), feed, feed, 1, task.output().getCount(),
                    fee, cpu ? ticket.ticks(QuantumBench.TICKS) : 0);
            network.signal(level, device);
        }
        if (!occupied()) {
            var needed = pendingLine.tasks().getFirst().path().kind().icon();
            pendingLine = null; // A changed supply, cable or occupied machine needs a new plan.
            return status(StateCode.BUSY, needed, 1);
        }
        lastMachines = lastBatches = flights.size();
        lastCharge = charged;
        changed();
        return status(StateCode.RUNNING);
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
    private Map<Item, Long> remoteItems = Map.of(), ownStorage = Map.of(), refinedStorage = Map.of();

    // The planner fetches both sources into the shelf. Validate each external share with its own network.
    CascadeReport.Supply sources(Item item, int local, int fetch, int bank) {
        int stored = (int) Math.min(fetch, ownStorage.getOrDefault(item, 0L));
        int refined = (int) Math.min(fetch - stored, refinedStorage.getOrDefault(item, 0L));
        return new CascadeReport.Supply(item, local + stored, fetch - stored - refined, bank, refined);
    }
    private long remoteTime = Long.MIN_VALUE;
    void invalidateRemoteStock() { remoteTime = Long.MIN_VALUE; }
    Map<Item, Long> remoteStock() {
        if (!(level instanceof ServerLevel server) || owner == null) return Map.of();
        long now = server.getGameTime();
        if (remoteTime != Long.MIN_VALUE && now >= remoteTime && now < remoteTime + 10) return remoteItems;
        remoteTime = now;
        var user = server.getServer().getPlayerList().getPlayer(owner);
        if (user == null || !industrial.present(this, server, user)) return remoteItems = ownStorage = refinedStorage = Map.of();
        var counts = new LinkedHashMap<Item, Long>();
        LineStock.countStorage(user, this, counts);
        ownStorage = Map.copyOf(counts);
        var link = TerminalLink.read(0, user, this);
        refinedStorage = link.refined().stock();
        link.combined().forEach((item, amount) -> counts.merge(item, amount, TerminalLink::sum));
        remoteItems = Map.copyOf(counts);
        return remoteItems;
    }
    // Pay every stack at the same bank, including per-stack rounding and any condensate.
    boolean canPay(AtomicBank bank, AtomicTable.Bill bill, Item item, Map<Item, Long> remote) {
        if (!knows(item) || !bank.canDispatch() || !bank.affords(bill)) return false;
        var reagent = bank.requiredItem(bill);
        return reagent.isEmpty() || remote.getOrDefault(reagent.getItem(), 0L) >= reagent.getCount() - stocked(reagent.getItem());
    }

    /** Learned formulas run at a bank arm. The order is explicit, so normal production never spends atoms by surprise. */
    private StateCode convert(ServerLevel level, WorkshopNetwork network, Order order) {
        boolean build = order.mode == Mode.ATOMS;
        var item = order.item;
        var table = AtomicTable.of(level);
        steps = 1;
        quote = 0;
        if (!build && flights.stream().noneMatch(run -> run.order == order.serial) && table.split(item, order.remaining()).isEmpty()) {
            queue.remove(order);
            close(order, false);
            changed();
            return status(StateCode.COMPLETE, item, 0);
        }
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
            int n = most;
            ItemStack cargo;
            var ticket = commission(accelerated ? 1 : 0);
            ItemStack[] after;
            if (build) {
                if (!order.route.isEmpty()) {
                    var whole = table.orderCost(item, order.remaining());
                    if (!knows(item) || !bank.affords(whole)) {
                        if (problem != StateCode.MISSING) {
                            problem = StateCode.ATOMS;
                            hint = item;
                        }
                        continue;
                    }
                    var needed = bank.requiredItem(whole);
                    if (!needed.isEmpty() && stocked(needed.getItem()) < needed.getCount()) {
                        problem = StateCode.MISSING;
                        hint = needed.getItem();
                        amount = needed.getCount() - stocked(hint);
                        continue;
                    }
                }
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
                    amount = Math.max(1, cargo.getCount() - stocked(hint));
                    continue;
                }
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
                if (!bank.takesShell(cargo)) {
                    problem = StateCode.OUTPUT;
                    hint = bank.shell(cargo).getItem();
                    continue;
                }
                after = goods.afterWithdrawal(List.of(cargo));
                if (after == null || !bank.dismantle(ticket, cargo.copy())) continue;
            }
            var run = new Run(ticket, bank.getBlockPos(), order.serial, 0);
            flights.add(run);
            goods.apply(after);
            int fee = dispatchCost();
            if (!spend(fee)) throw new IllegalStateException("Dispatch energy changed during submission");
            fees += fee;
            int energy = bank.duration() * bank.draw();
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
            boosts.suspend();
            diskRunner.suspend();
            if (state != StateCode.CABINET) {
                state = status(StateCode.CABINET);
                wait = 0;
                update(true);
            } else update(false);
            return;
        }
        for (var work : benches) {
            if (!work.idle() && !owns(work.commission(), worldPosition)) {
                // Damaged save data: the ingredients go back to the shelf as soon as there is room.
                var back = goods.afterReturn(work.cargo());
                if (back != null) {
                    work.release(work.commission(), true);
                    goods.apply(back);
                }
            } else if (work.tick()) {
                changed();
                if (work.completed()) wait = 0;
            }
        }
        industrial.tick(this, server, owner);
        boosts.tick(server, owner);
        diskRunner.tick(server, this, cabinet(), goods);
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
        wait = orbitalBatch != null && !paused && state == StateCode.RUNNING ? 0
                : accelerated && (occupied() || !queue.isEmpty() && state == StateCode.COMPLETE) ? 0 : occupied() ? 4 : queue.isEmpty() && reserves.isEmpty() ? 39 : state == StateCode.RUNNING ? 1 : 9;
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
        boosts.suspend();
        diskRunner.suspend();
        for (var run : flights) {
            var cell = cell(server, run);
            if (cell != null) cell.release(run.ticket, false);
        }
        for (int i = 0; i < SIZE; i++) Block.popResource(server, pos, goods.removeItemNoUpdate(i));
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        industrial.save(out);
        boosts.save(out);
        diskRunner.save(out);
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
        for (int i = 1; i < benches.size(); i++) {
            var work = benches.get(i);
            if (!work.idle()) work.save(out.child("orbital_bench_" + i));
        }
        for (int i = 0; i < queue.size(); i++) {
            var order = queue.get(i);
            out.putInt("id_" + i, order.serial);
            out.putString("part_" + i, id(order.item));
            if (!order.route.isEmpty()) out.putString("route_" + i, order.route);
            if (order.route.startsWith("mixed/")) {
                var limits = out.child("bank_limit_" + i);
                for (var material : MatterMaterial.ARCHIVE)
                    limits.putInt(material.getSerializedName(), order.bankLimit.getOrDefault(material.item(), 0));
            }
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
            if (!first.expected.isEmpty()) out.store("line_expected_0", ItemStack.CODEC, first.expected);
            if (first.capture != null) first.capture.save(out.child("disk_cap_0"));
            for (int i = 1; i < flights.size(); i++) {
                var run = flights.get(i);
                out.store("ticket_" + i, UUIDUtil.CODEC, run.ticket.serial());
                out.putInt("parallel_" + i, run.ticket.parallel());
                out.putInt("parallel_speed_" + i, run.ticket.speed());
                out.store("endpoint_" + i, BlockPos.CODEC, run.endpoint);
                out.putInt("active_" + i, run.order);
                out.putInt("orbital_gas_" + i, run.orbitalGas);
                if (!run.expected.isEmpty()) out.store("line_expected_" + i, ItemStack.CODEC, run.expected);
                if (run.capture != null) run.capture.save(out.child("disk_cap_" + i));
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
        boosts.load(in);
        diskRunner.load(in);
        orderCaptures.clear();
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
        if (single != null) reserves.put(single.item(), Math.clamp(in.getIntOr("threshold", 1), 1, MAX_ORDER));
        for (int i = 0; i < RESERVES; i++) {
            var item = item(in.getStringOr("reserve_" + i, ""));
            if (item != Items.AIR) reserves.put(item, Math.clamp(in.getIntOr("amount_" + i, 1), 1, MAX_ORDER));
        }
        learned.clear();
        for (var id : in.listOrEmpty("learned", Identifier.CODEC)) {
            var item = BuiltInRegistries.ITEM.getValue(id);
            if (item != Items.AIR && learned.size() < LESSONS) learned.add(item);
        }
        learn();
        ledger.load(in.childOrEmpty("ledger"));
        bench.load(in.childOrEmpty("bench"));
        for (int i = 1; i < benches.size(); i++) benches.get(i).load(in.childOrEmpty("orbital_bench_" + i));
        traces.clear();
        recent.clear();
        completionId = 0;
        queue.clear();
        for (int i = 0; i < QUEUE; i++) {
            var part = item(in.getStringOr("part_" + i, ""));
            int total = in.getIntOr("total_" + i, 0);
            int done = in.getIntOr("delivered_" + i, 0);
            if (part != Items.AIR && total > 0 && total <= MAX_ORDER && done >= 0 && done < total)
                queue.add(new Order(in.getIntOr("id_" + i, 0), part, mode(in.getStringOr("mode_" + i, "")), total, done, in.getBooleanOr("auto_" + i, false),
                        in.read("yard_" + i, BlockPos.CODEC).orElse(null), in.getStringOr("route_" + i, ""), readBankLimit(in, i)));
        }
        cabinetPos = in.read("cabinet", BlockPos.CODEC).orElse(null);
        fees = Math.max(0, in.getLongOr("fees", 0));
        accelerated = in.getBooleanOr("quantum_acceleration", false);
        lastBatches = lastMachines = lastCharge = 0;
        pendingLine = null;
        orbitalBatch = null;
        flights.clear();
        // Lane zero retains the original one-block save format.
        for (int i = 0; i < MAX_FLIGHTS; i++) {
            int parallel = in.getIntOr("parallel_" + i, 0);
            int parallelSpeed = in.getIntOr("parallel_speed_" + i, Commission.BASE_SPEED);
            var ticket = i == 0 ? Commission.read(in) : in.read("ticket_" + i, UUIDUtil.CODEC)
                    .map(id -> new Commission(worldPosition, id, parallel, parallelSpeed)).orElse(null);
            var target = i == 0 ? BlockPos.of(in.getLongOr("destination", 0))
                    : in.read("endpoint_" + i, BlockPos.CODEC).orElse(null);
            int active = in.getIntOr(i == 0 ? "active" : "active_" + i, 0);
            if (ticket != null && ticket.controller().equals(worldPosition) && target != null
                    && queue.stream().anyMatch(order -> order.serial == active)
                    && (!target.equals(worldPosition) || grid(ticket) != null)
                    && flights.stream().noneMatch(run -> run.ticket.equals(ticket)
                            || !target.equals(worldPosition) && run.endpoint.equals(target)))
                flights.add(new Run(ticket, target, active, Math.clamp(in.getIntOr("orbital_gas_" + i, 0), 0, 10),
                        in.read("line_expected_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY),
                        in.child("disk_cap_" + i).map(DiskCapture::load).orElse(null)));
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
    private static Map<Item, Integer> readBankLimit(ValueInput in, int index) {
        if (!in.getStringOr("route_" + index, "").startsWith("mixed/")) return Map.of();
        var saved = in.child("bank_limit_" + index);
        var result = new LinkedHashMap<Item, Integer>();
        // Older mixed orders predate the per-material ceiling. Preserve their original planning bound.
        for (var material : MatterMaterial.ARCHIVE) {
            int limit = saved.isEmpty() ? OrderPlanner.SURVEY_BATCHES : saved.get().getIntOr(material.getSerializedName(), 0);
            if (limit > 0) result.put(material.item(), Math.min(limit, OrderPlanner.SURVEY_BATCHES));
        }
        return result;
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
