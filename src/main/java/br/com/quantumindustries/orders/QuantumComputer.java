package br.com.quantumindustries.orders;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import net.minecraft.core.UUIDUtil;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.PoweredMachine;
import br.com.quantumindustries.production.ProductionPort;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
    public static final int CAPACITY = 18000, RATE = 96, QUEUE = 4;
    public static final int INPUT_END = INPUTS, SLOT_COUNT = SIZE;
    public enum StateCode {
        IDLE, RUNNING, COMPLETE, PAUSED, POWER, WIRE, CONFLICT, TOO_LONG, UNLOADED, DETACHED, LOST,
        CANCELLED, STOCK, OUTPUT, MISSING, MACHINE, BUSY, CARD, CYCLE, COMPLEX, CELL_POWER, COOLANT,
        VENT, HEAD, PROFILE, RECIPE, BLOCKED, CABINET;
        public Component text() {
            return Component.translatable("gui.quantumindustries.cpu.state." + name().toLowerCase(Locale.ROOT));
        }
    }

    public record Order(int serial, RequestPart part, int total, int delivered, boolean automatic, BlockPos yard) {
        public Order(int serial, RequestPart part, int total, int delivered, boolean automatic) {
            this(serial, part, total, delivered, automatic, null);
        }
        public boolean managed() { return automatic || yard != null; }
        public int remaining() { return total - delivered; }
        Order collect(int n) { return new Order(serial, part, total, delivered + n, automatic, yard); }
    }
    private final OrderStock goods = new OrderStock(this::inventoryChanged);
    private final OrderPlanner planner = new OrderPlanner();
    private final List<Order> queue = new ArrayList<>();
    private final int[] balances = new int[ElementStock.SYMBOLS.size()];
    private UUID owner;
    private record Run(Commission ticket, BlockPos endpoint, int order) {}
    private final List<Run> flights = new ArrayList<>(QUEUE);
    private BlockPos cabinetPos;
    private long fees;
    private int serial;
    private boolean paused, exporting;
    private RequestPart keep;
    private int threshold;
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
        if (!canUse(user) || cabinetPos == null || !level.hasChunkAt(cabinetPos)) return false;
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
        if (cabinetPos == null) return true;
        var hub = cabinet();
        return hub != null && hub.permits(this);
    }
    public boolean monitoringFee(Cabinet cabinet) {
        if (!linkedTo(cabinet.getBlockPos()) || !canLink(cabinet) || !spend(1)) return false;
        fees++;
        return true;
    }
    public int inFlight() { return flights.size(); }
    public long fees() { return fees; }
    public int dispatchCost() { var rack = cabinet(); return rack == null ? OrderPlanner.START_COST : rack.fee(); }
    private void cancelled(ServerLevel server, Run run) {
        if (!server.hasChunkAt(run.endpoint) || !(server.getBlockEntity(run.endpoint) instanceof WorkCell cell)
                || !run.ticket.equals(cell.commission())) return;
        var network = WorkshopNetwork.scan(server, worldPosition);
        var copy = !network.oversized() && !network.conflict() && network.reaches(run.endpoint)
                ? goods.afterReturn(cell.cargo()) : null;
        cell.release(run.ticket, copy != null);
        if (copy != null) goods.apply(copy);
    }
    public boolean bind(ServerPlayer player) {
        if (owner == null && player.level() == level && player.mayBuild() && !player.isSpectator()
                && player.level().mayInteract(player, worldPosition) && player.distanceToSqr(worldPosition.getCenter()) <= 64) {
            owner = player.getUUID();
            changed();
        }
        return canUse(player);
    }
    public boolean canUse(ServerPlayer user) {
        return user.getUUID().equals(owner) && user.level() == level && !isRemoved() && user.isAlive()
                && user.mayBuild() && !user.isSpectator() && user.level().mayInteract(user, worldPosition)
                && user.distanceToSqr(worldPosition.getCenter()) <= 64;
    }
    public Order order(int index) { return index >= 0 && index < queue.size() ? queue.get(index) : null; }
    public StateCode state() { return state; }
    public Item hint() { return hint; }
    public int deficit() { return deficit; }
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
    public int keep() { return keep == null ? -1 : keep.ordinal(); }
    public int threshold() { return threshold; }
    public boolean exporting() { return exporting; }
    public boolean paused() { return paused; }
    public BlockPos destination() { return occupied() ? flights.getFirst().endpoint : null; }
    public boolean occupied() { return !flights.isEmpty(); }
    public int activeSerial() { return occupied() ? flights.getFirst().order : 0; }

    private void inventoryChanged() {
        if (level instanceof ServerLevel) {
            changed();
            wait = 0;
        }
    }
    private StateCode status(StateCode code, Item item, int missing) {
        hint = item;
        deficit = missing;
        return code;
    }
    private StateCode status(StateCode code) { return status(code, Items.AIR, 0); }

    public boolean request(RequestPart part, int amount) { return enqueue(part, amount, false); }
    public int readyForPickup(RequestPart part) { return goods.count(part.item(), true); }
    public int pending(RequestPart part) {
        int n = 0;
        for (var job : queue) if (job.part == part) n += job.remaining();
        return n;
    }
    public int stocked(Item item) { return goods.count(item, false); }
    /** The yard interleaves its own backorders without disturbing manual requests. */
    public boolean requestFromYard(br.com.quantumindustries.facility.DispatchYard yard, RequestPart part, int wanted) {
        if (yard.getLevel() != level || !yard.ownedBy(owner) || !yard.enabled() || paused || !exporting || part == null
                || pending(part) > 0 || wanted <= 0 || wanted > 64 || readyForPickup(part) > 0) return false;
        return enqueue(part, wanted, false, yard.getBlockPos());
    }
    private boolean enqueue(RequestPart part, int amount, boolean automatic) {
        return enqueue(part, amount, automatic, null);
    }
    private boolean enqueue(RequestPart part, int amount, boolean automatic, BlockPos yard) {
        if (!(level instanceof ServerLevel) || owner == null || isRemoved() || queue.size() >= QUEUE
                || amount < 1 || amount > 64 || part == null || part.item() == Items.AIR) return false;
        queue.add(new Order(++serial, part, amount, 0, automatic, yard));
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
    public void replenish(RequestPart part, int amount) {
        if (!(level instanceof ServerLevel) || amount < 0 || amount > 64) return;
        for (int i = queue.size() - 1; i >= 0; i--) if (queue.get(i).automatic()) cancel(i);
        keep = part != null && amount > 0 ? part : null;
        threshold = keep == null ? 0 : amount;
        inventoryChanged();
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
        if (order.automatic) {
            keep = null;
            threshold = 0;
        }
        for (var run : List.copyOf(flights)) if (run.order == order.serial) {
            cancelled(server, run);
            // A sleeping endpoint keeps its physical inputs. The orphan check releases it on load.
            flights.remove(run);
        }
        if (!occupied()) progress = 0;
        state = status(StateCode.CANCELLED, order.part.item(), 0);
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
                    .whenAvailable(() -> lane < INPUTS || exporting));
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
        if (exporting) for (int i = INPUTS; i < SIZE; i++) if (!goods.getItem(i).isEmpty()) return goods.getItem(i);
        return ItemStack.EMPTY;
    }
    @Override public ItemStack takeProduct(int limit) { return takeMatching(limit, ignored -> true); }
    @Override public ItemStack takeMatching(int limit, Predicate<ItemStack> accepted) {
        if (!exporting || !(level instanceof ServerLevel) || isRemoved() || limit <= 0) return ItemStack.EMPTY;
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
    private StateCode follow(ServerLevel level, WorkshopNetwork network, Run run) {
        var endpoint = run.endpoint;
        var commission = run.ticket;
        if (!level.hasChunkAt(endpoint)) return StateCode.UNLOADED;
        if (!network.reaches(endpoint)) {
            if (level.getBlockEntity(endpoint) instanceof WorkCell cell && commission.equals(cell.commission()))
                return StateCode.DETACHED;
        }
        if (!(level.getBlockEntity(endpoint) instanceof WorkCell cell) || !commission.equals(cell.commission())) {
            // Breaking a workstation already drops its physical inventory. Never materialize a replacement here.
            flights.remove(run);
            changed();
            paused = true;
            return StateCode.LOST;
        }
        if (cell.completed()) {
            var restored = goods.afterReturn(cell.cargo());
            if (restored == null) return StateCode.STOCK;
            network.signal(level, endpoint);
            cell.release(commission, true);
            goods.apply(restored);
            flights.remove(run);
            changed();
            operations++;
            steps = Math.max(0, steps - 1);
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
                case EMPTY, FORMING, READY -> StateCode.RUNNING;
                case RIGHT -> StateCode.HEAD;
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
                    || !yard.ownedBy(owner) || !yard.wants(order.part)) {
                queue.removeFirst();
                changed();
                return status(StateCode.CANCELLED);
            }
        }
        if (!occupied() && queue.isEmpty() && keep != null) {
            int missing = threshold - goods.count(keep.item(), true);
            if (missing > 0) enqueue(keep, missing, true);
        }
        if (!occupied() && !queue.isEmpty()) {
            var order = queue.getFirst();
            Item target = order.part.item();
            if (goods.count(target, false) > 0) {
                int n = goods.deliver(target, order.remaining());
                if (n == 0) return status(StateCode.OUTPUT, target, order.remaining());
                delivered += n;
                progress = 100;
                steps = quote = 0;
                var current = order.collect(n);
                if (current.remaining() > 0) queue.set(0, current);
                else {
                    queue.removeFirst();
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
            for (var run : List.copyOf(flights)) {
                var code = follow(level, network, run);
                if (code != StateCode.RUNNING && result != StateCode.LOST) result = code;
            }
            if (!occupied()) progress = 0;
            return result;
        }
        if (queue.isEmpty()) {
            steps = quote = 0;
            if (state == StateCode.COMPLETE || state == StateCode.CANCELLED) return state;
            return status(StateCode.IDLE);
        }
        progress = 0;
        if (cableCount == 0) return status(StateCode.WIRE, ModBlocks.DATA_BUS.get().asItem(), 1);
        var order = queue.getFirst();
        var plan = planner.plan(level, network, goods.counts(), order.part.item());
        steps = plan.batches();
        quote = Math.max(0, plan.energy() - (OrderPlanner.START_COST - dispatchCost()) * plan.batches());
        if (plan.next() == null) {
            // A missing ingredient in one automatic bay must not starve a different product.
            if (order.yard != null && queue.size() > 1) {
                queue.addLast(queue.removeFirst());
                changed();
            }
            return status(plan.reason(), plan.hint(), plan.amount());
        }
        var rack = cabinet();
        int lanes = rack == null ? 1 : rack.lanes();
        int fee = rack == null ? OrderPlanner.START_COST : rack.fee();
        if (energy() < fee) return status(StateCode.POWER);
        // Each lane gets a distinct workstation and a new snapshot of what is still on the shelf.
        // Parallelize direct recipes only. A dependency is collected and replanned before another batch.
        for (var row : queue) {
            int outstanding = row.remaining() - goods.count(row.part.item(), false);
            if (outstanding <= 0 || flights.size() == lanes || energy() < fee) continue;
            var request = row == order ? plan : planner.plan(level, network, goods.counts(), row.part.item());
            while (request.next() != null && outstanding > 0 && flights.size() < lanes && energy() >= fee) {
                var step = request.next();
                boolean direct = request.batches() == 1 && step.output().is(row.part.item());
                if (!flights.isEmpty() && !direct) break;
                var after = goods.afterWithdrawal(step.inputs());
                if (after == null) break;
                var ticket = Commission.issue(worldPosition);
                if (!step.submit(ticket)) break;
                flights.add(new Run(ticket, step.pos(), row.serial));
                goods.apply(after);
                spend(fee);
                fees += fee;
                network.signal(level, step.pos());
                if (!direct) break;
                outstanding -= step.output().getCount();
                if (outstanding > 0 && flights.size() < lanes && energy() >= fee)
                    request = planner.plan(level, network, goods.counts(), row.part.item());
            }
            if (row == order && flights.isEmpty()) return status(StateCode.BUSY, plan.hint(), 1);
        }
        return status(StateCode.RUNNING, plan.hint(), 0);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (state == StateCode.RUNNING) cycle = (cycle + 1) % 2400;
        if (wait-- > 0) {
            update(false);
            return;
        }
        var previous = state;
        state = cabinetPos != null && !workAllowed() && (occupied() || !queue.isEmpty() || keep != null)
                ? StateCode.CABINET : operate(server);
        wait = occupied() ? 4 : queue.isEmpty() && keep == null ? 39 : state == StateCode.RUNNING ? 1 : 9;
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
        for (var run : flights) if (server.hasChunkAt(run.endpoint)
                && server.getBlockEntity(run.endpoint) instanceof WorkCell cell) cell.release(run.ticket, false);
        for (int i = 0; i < SIZE; i++) Block.popResource(server, pos, goods.removeItemNoUpdate(i));
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.putString("owner", owner.toString());
        for (int i = 0; i < SIZE; i++) if (!goods.getItem(i).isEmpty())
            out.store("stock_" + i, ItemStack.CODEC, goods.getItem(i));
        out.putInt("serial", serial);
        out.putBoolean("paused", paused);
        out.putBoolean("exporting", exporting);
        out.putInt("cycle", cycle);
        out.putInt("delivered", delivered);
        out.putInt("operations", operations);
        if (keep != null) {
            out.putString("keep", keep.id());
            out.putInt("threshold", threshold);
        }
        for (int i = 0; i < queue.size(); i++) {
            var order = queue.get(i);
            out.putInt("id_" + i, order.serial);
            out.putString("part_" + i, order.part.id());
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
            for (int i = 1; i < flights.size(); i++) {
                var run = flights.get(i);
                out.store("ticket_" + i, UUIDUtil.CODEC, run.ticket.serial());
                out.store("endpoint_" + i, BlockPos.CODEC, run.endpoint);
                out.putInt("active_" + i, run.order);
            }
            out.putInt("steps", steps);
            out.putInt("estimate", quote);
            out.putString("workpiece", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(hint).toString());
        }
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        cycle = Math.floorMod(in.getIntOr("cycle", 0), 2400);
        state = StateCode.values()[Math.clamp(in.getIntOr("display", 0), 0, StateCode.values().length - 1)];
        sampleTime = in.getLongOr("time", 0);
        progress = Math.clamp(in.getIntOr("percent", 0), 0, 100);
        if (in.getBooleanOr("visual_only", false)) return;
        try { owner = UUID.fromString(in.getStringOr("owner", "")); }
        catch (IllegalArgumentException invalid) { owner = null; }
        for (int i = 0; i < SIZE; i++)
            goods.getItems().set(i, in.read("stock_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        serial = in.getIntOr("serial", 0);
        paused = in.getBooleanOr("paused", false);
        exporting = in.getBooleanOr("exporting", false);
        delivered = Math.max(0, in.getIntOr("delivered", 0));
        operations = Math.max(0, in.getIntOr("operations", 0));
        keep = RequestPart.read(in.getStringOr("keep", ""));
        threshold = keep == null ? 0 : Math.clamp(in.getIntOr("threshold", 1), 1, 64);
        queue.clear();
        for (int i = 0; i < QUEUE; i++) {
            var part = RequestPart.read(in.getStringOr("part_" + i, ""));
            int total = in.getIntOr("total_" + i, 0);
            int done = in.getIntOr("delivered_" + i, 0);
            if (part != null && total > 0 && total <= 64 && done >= 0 && done < total)
                queue.add(new Order(in.getIntOr("id_" + i, 0), part, total, done, in.getBooleanOr("auto_" + i, false),
                        in.read("yard_" + i, BlockPos.CODEC).orElse(null)));
        }
        cabinetPos = in.read("cabinet", BlockPos.CODEC).orElse(null);
        fees = Math.max(0, in.getLongOr("fees", 0));
        flights.clear();
        // Lane zero retains the original one-block save format.
        for (int i = 0; i < QUEUE; i++) {
            var ticket = i == 0 ? Commission.read(in) : in.read("ticket_" + i, UUIDUtil.CODEC)
                    .map(id -> new Commission(worldPosition, id)).orElse(null);
            var target = i == 0 ? BlockPos.of(in.getLongOr("destination", 0))
                    : in.read("endpoint_" + i, BlockPos.CODEC).orElse(null);
            int active = in.getIntOr(i == 0 ? "active" : "active_" + i, 0);
            if (ticket != null && ticket.controller().equals(worldPosition) && target != null
                    && queue.stream().anyMatch(order -> order.serial == active)
                    && flights.stream().noneMatch(run -> run.ticket.equals(ticket) || run.endpoint.equals(target)))
                flights.add(new Run(ticket, target, active));
        }
        if (occupied()) {
            steps = Math.clamp(in.getIntOr("steps", 0), 0, 256);
            quote = Math.max(0, in.getIntOr("estimate", 0));
            var id = net.minecraft.resources.Identifier.tryParse(in.getStringOr("workpiece", ""));
            hint = id == null ? Items.AIR : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
        }
        wait = 0;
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
