package br.com.quantumindustries.orders;

import br.com.quantumindustries.core.ModBlocks;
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
        VENT, HEAD, PROFILE, RECIPE, BLOCKED;
        public Component text() {
            return Component.translatable("gui.quantumindustries.cpu.state." + name().toLowerCase(Locale.ROOT));
        }
    }

    public record Order(int serial, RequestPart part, int total, int delivered, boolean automatic) {
        public int remaining() { return total - delivered; }
        Order collect(int n) { return new Order(serial, part, total, delivered + n, automatic); }
    }
    private final OrderStock goods = new OrderStock(this::inventoryChanged);
    private final OrderPlanner planner = new OrderPlanner();
    private final List<Order> queue = new ArrayList<>();
    private final int[] balances = new int[ElementStock.SYMBOLS.size()];
    private UUID owner;
    private Commission commission;
    private BlockPos endpoint;
    private int activeOrder, serial;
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
        return !isRemoved() && ticket.equals(commission) && pos.equals(endpoint);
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
    public BlockPos destination() { return endpoint; }
    public boolean occupied() { return commission != null; }
    public int activeSerial() { return activeOrder; }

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
    private boolean enqueue(RequestPart part, int amount, boolean automatic) {
        if (!(level instanceof ServerLevel) || owner == null || isRemoved() || queue.size() >= QUEUE
                || amount < 1 || amount > 64 || part == null || part.item() == Items.AIR) return false;
        queue.add(new Order(++serial, part, amount, 0, automatic));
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
        if (commission != null && order.serial == activeOrder) {
            if (server.hasChunkAt(endpoint) && server.getBlockEntity(endpoint) instanceof WorkCell cell
                    && commission.equals(cell.commission())) {
                var network = WorkshopNetwork.scan(server, worldPosition);
                var copy = !network.oversized() && !network.conflict() && network.reaches(endpoint)
                        ? goods.afterReturn(cell.cargo()) : null;
                cell.release(commission, copy != null);
                if (copy != null) goods.apply(copy);
            }
            // An unloaded endpoint retains the actual inputs. Its orphan check unlocks them on load.
            clearCommission();
        }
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
    private void clearCommission() {
        commission = null;
        endpoint = null;
        activeOrder = progress = 0;
        changed();
    }
    private StateCode follow(ServerLevel level, WorkshopNetwork network) {
        if (!level.hasChunkAt(endpoint)) return StateCode.UNLOADED;
        if (!network.reaches(endpoint)) {
            if (level.getBlockEntity(endpoint) instanceof WorkCell cell && commission.equals(cell.commission()))
                return StateCode.DETACHED;
        }
        if (!(level.getBlockEntity(endpoint) instanceof WorkCell cell) || !commission.equals(cell.commission())) {
            // Breaking a workstation already drops its physical inventory. Never materialize a replacement here.
            clearCommission();
            paused = true;
            return StateCode.LOST;
        }
        if (cell.completed()) {
            var restored = goods.afterReturn(cell.cargo());
            if (restored == null) return StateCode.STOCK;
            network.signal(level, endpoint);
            cell.release(commission, true);
            goods.apply(restored);
            clearCommission();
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
        if (commission == null && paused) {
            snapshot(WorkshopNetwork.scan(level, worldPosition));
            return state == StateCode.LOST ? state : StateCode.PAUSED;
        }
        if (commission == null && queue.isEmpty() && keep != null) {
            int missing = threshold - goods.count(keep.item(), true);
            if (missing > 0) enqueue(keep, missing, true);
        }
        if (commission == null && !queue.isEmpty()) {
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
        if (commission != null) return follow(level, network);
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
        quote = plan.energy();
        if (plan.next() == null) return status(plan.reason(), plan.hint(), plan.amount());
        if (energy() < OrderPlanner.START_COST) return status(StateCode.POWER);
        var next = plan.next();
        var after = goods.afterWithdrawal(next.inputs());
        if (after == null) return status(StateCode.MISSING, plan.hint(), 1);
        var ticket = Commission.issue(worldPosition);
        if (!next.submit(ticket)) return status(StateCode.BUSY, plan.hint(), 1);
        // Station and ledger are changed in a single server tick. No speculative item remains here.
        commission = ticket;
        endpoint = next.pos();
        activeOrder = order.serial;
        goods.apply(after);
        spend(OrderPlanner.START_COST);
        network.signal(level, endpoint);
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
        state = operate(server);
        wait = commission != null ? 4 : queue.isEmpty() && keep == null ? 39 : state == StateCode.RUNNING ? 1 : 9;
        update(previous != state || commission != null);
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
        if (commission != null && server.hasChunkAt(endpoint) && server.getBlockEntity(endpoint) instanceof WorkCell cell)
            cell.release(commission, false);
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
        }
        if (commission != null) {
            commission.write(out);
            out.putLong("destination", endpoint.asLong());
            out.putInt("active", activeOrder);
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
                queue.add(new Order(in.getIntOr("id_" + i, 0), part, total, done, in.getBooleanOr("auto_" + i, false)));
        }
        commission = Commission.read(in);
        activeOrder = in.getIntOr("active", 0);
        endpoint = null;
        if (commission != null && commission.controller().equals(worldPosition)
                && queue.stream().anyMatch(order -> order.serial == activeOrder)) {
            endpoint = BlockPos.of(in.getLongOr("destination", 0));
            steps = Math.clamp(in.getIntOr("steps", 0), 0, 256);
            quote = Math.max(0, in.getIntOr("estimate", 0));
            var id = net.minecraft.resources.Identifier.tryParse(in.getStringOr("workpiece", ""));
            hint = id == null ? Items.AIR : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
        } else commission = null;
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
