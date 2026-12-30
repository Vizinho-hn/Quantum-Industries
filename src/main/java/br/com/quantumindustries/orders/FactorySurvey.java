package br.com.quantumindustries.orders;

import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.HatchBlock;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.production.PlantBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;

import static br.com.quantumindustries.orders.FactoryReport.*;
import static br.com.quantumindustries.orders.FactoryReport.Role.*;

/** A server-side read, scoped to one local computer and the data bus attached to it. */
public final class FactorySurvey {
    private record Key(int node, Item item, Role role, boolean variant) {}
    private final List<Node> nodes = new ArrayList<>();
    private final Map<Key, Integer> stock = new LinkedHashMap<>();
    private final List<Bank> banks = new ArrayList<>();
    private final List<Task> queue = new ArrayList<>();
    private final Set<BlockPos> sources = new HashSet<>(), hatches = new HashSet<>();
    private final List<Link> links = new ArrayList<>();
    private final ServerLevel world;
    private final ServerPlayer user;
    private final QuantumComputer desk;
    private int flags;

    private FactorySurvey(ServerPlayer user, QuantumComputer desk) {
        this.user = user;
        this.world = (ServerLevel) desk.getLevel();
        this.desk = desk;
    }
    public static FactoryReport read(int id, ServerPlayer user, QuantumComputer desk) {
        if (!desk.serves(user) || desk.getLevel().getBlockEntity(desk.getBlockPos()) != desk) return null;
        return new FactorySurvey(user, desk).read(id, WorkshopNetwork.scan((ServerLevel) desk.getLevel(), desk.getBlockPos()));
    }
    public static FactoryReport read(int id, ServerPlayer user, QuantumComputer desk, WorkshopNetwork network) {
        if (!desk.serves(user) || desk.getLevel().getBlockEntity(desk.getBlockPos()) != desk) return null;
        return new FactorySurvey(user, desk).read(id, network);
    }
    private boolean allowed(BlockPos pos) {
        return world.hasChunkAt(pos) && world.getWorldBorder().isWithinBounds(pos) && world.mayInteract(user, pos);
    }
    private static int percent(MachineStatusInspectable machine) {
        return Math.clamp(Math.round(100 * machine.statusProgress()), 0, 100);
    }
    private int node(BlockEntity be, Component text, int fe, int capacity, int n2, int heat, int progress, boolean warn) {
        return node(be, text, fe, capacity, n2, 0, heat, progress, warn);
    }
    private int node(BlockEntity be, Component text, int fe, int capacity, int n2, int water,
                     int heat, int progress, boolean warn) {
        return node(be, text, fe, capacity, n2, water, heat, progress, 0, 0, warn);
    }
    private int node(BlockEntity be, Component text, int fe, int capacity, int n2, int water,
                     int heat, int progress, int draw, int left, boolean warn) {
        if (nodes.size() >= MAX_NODES) {
            flags |= PARTIAL;
            return -1;
        }
        if (!sources.add(be.getBlockPos())) return -1;
        nodes.add(new Node(be.getBlockPos(), be.getBlockState().getBlock().asItem(), text,
                fe, capacity, n2, water, heat, progress, draw, left, warn));
        return nodes.size() - 1;
    }
    private void lot(int node, ItemStack stack, Role role) {
        if (node < 0 || stack.isEmpty()) return;
        if (stock.size() >= MAX_STOCK) { flags |= PARTIAL; return; }
        stock.merge(new Key(node, stack.getItem(), role, !OrderStock.plain(stack)), stack.getCount(),
                (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
    }
    private FactoryReport read(int id, WorkshopNetwork network) {
        if (desk.wireless()) flags |= WIFI;
        if (network.conflict()) flags |= CONFLICT;
        if (network.oversized()) flags |= TOO_LONG;
        if (network.cables() == 0 && !desk.wireless()) flags |= NO_WIRE;
        var status = desk.state().text();
        if (desk.deficit() > 0 && desk.hint() != net.minecraft.world.item.Items.AIR)
            status = tr("missing", status, desk.deficit(), new ItemStack(desk.hint()).getHoverName());
        int cpu = node(desk, status, desk.energy(), desk.capacity(), 0, 0, 0, desk.progress(), 0, desk.bench().left(),
                switch (desk.state()) { case IDLE, RUNNING, COMPLETE, CANCELLED -> false; default -> true; });
        for (int i = 0; i < QuantumComputer.SLOT_COUNT; i++)
            lot(cpu, desk.inventory().getItem(i), i < QuantumComputer.INPUT_END ? READY : DELIVERY);
        for (var bench : desk.benches())
            for (var stack : bench.contents()) lot(cpu, stack, RESERVED);
        for (int i = 0; i < desk.queued(); i++) {
            var t = desk.order(i);
            queue.add(new Task(t.item(), t.serial(), t.total(), t.delivered(), t.managed()));
        }
        if (desk.cabinet() != null) site(desk.cabinet());
        if (!network.conflict() && !network.oversized()) {
            for (var wire : network.lines()) links.add(new Link(wire, network.parentOf(wire), Kind.WIRE));
            for (var cell : network.plants()) plant(cell);
            for (var bank : network.banks()) bank(bank);
            for (var site : network.sites()) site(site);
            for (var pos : network.workstations().keySet()) workstation(network, pos);
            for (var pos : network.external()) if (!network.workstations().containsKey(pos)) workstation(network, pos);
            for (var rack : LineStock.racks(world, user, network)) {
                var pos = rack.getBlockPos();
                if (!allowed(pos)) continue;
                var disks = rack.drives();
                int idRack = node(rack, tr("slots", disks.size(), StorageRack.BAYS), 0, 0, 0, 0,
                        100 * rack.used() / Math.max(1, disks.size() * StorageRack.CAPACITY), false);
                if (idRack < 0) continue;
                for (var disk : disks) for (var item : disk.items())
                    lot(idRack, new ItemStack(item, disk.count(item)), STORED);
                links.add(new Link(pos, network.parentOf(pos), Kind.SUPPLY));
            }
            for (var barrel : LineStock.barrels(world, user, network)) {
                var pos = barrel.getBlockPos();
                if (allowed(pos) && container(barrel)) links.add(new Link(pos, network.parentOf(pos), Kind.SUPPLY));
            }
            for (var reader : network.readers()) {
                int before = nodes.size();
                reader(reader);
                if (nodes.size() == before) continue;
                links.add(new Link(reader.getBlockPos(), network.parentOf(reader.getBlockPos()), Kind.READER));
                var previous = reader.getBlockPos();
                for (int i = before; i < nodes.size(); i++) {
                    var pos = nodes.get(i).pos();
                    if (!pos.equals(previous)) links.add(new Link(pos, previous, Kind.STORAGE));
                    previous = pos;
                }
            }
            for (var n : nodes) {
                var pos = n.pos();
                if (pos.equals(desk.getBlockPos()) || links.stream().anyMatch(l -> l.pos().equals(pos))) continue;
                var parent = network.parentOf(pos);
                links.add(new Link(pos, parent == null ? desk.getBlockPos() : parent,
                        parent == null ? Kind.LOCAL : Kind.TERMINAL));
            }
        }
        var lots = new ArrayList<Lot>(stock.size());
        stock.forEach((key, count) -> lots.add(new Lot(key.node, key.item, key.role, count, key.variant)));
        return new FactoryReport(id, desk.getBlockPos(), network.cables(), flags, nodes, lots, banks, queue, links);
    }
    private void workstation(WorkshopNetwork network, BlockPos pos) {
        if (!allowed(pos)) return;
        var be = world.getBlockEntity(pos);
        if (be == null || be.isRemoved()) return;
        var status = tr(desk.hasLineJob(pos) ? "line.active" : "line.connected");
        if (node(be, status, 0, 0, 0, 0, 0, false) >= 0)
            links.add(new Link(pos, network.parentOf(pos), Kind.WORKSTATION));
    }
    private boolean publicCell(BlockEntity source, WorkCell cell) {
        if (!allowed(source.getBlockPos()) || cell.reservedForDesk() && !desk.owns(cell.commission(), source.getBlockPos())) {
            flags |= PARTIAL;
            return false;
        }
        return true;
    }
    private void plant(PlantBlockEntity cell) {
        if (!publicCell(cell, cell)) return;
        boolean active = cell.reason() == PlantBlockEntity.Reason.RUNNING;
        int id = node(cell, cell.reason().text(), cell.energy(), cell.capacity(), 0, 0, 0, percent(cell),
                active ? cell.draw() : 0, active ? cell.duration() - cell.progress() : 0,
                switch (cell.reason()) { case EMPTY, RUNNING, READY -> false; default -> true; });
        for (int i = 0; i < 4; i++) lot(id, cell.stack(i), cell.reservedForDesk() ? RESERVED : i < 2 ? WORKING : STORED);
    }
    private void bank(AtomicBank bank) {
        if (!publicCell(bank, bank)) return;
        int layout = bank.layout();
        int id = node(bank, layout == 3 ? bank.reason().text() : tr("arms"), bank.energy(), bank.capacity(), 0, 0, 0,
                percent(bank), bank.running() ? bank.draw() : 0, bank.running() ? bank.duration() - bank.progress() : 0, layout != 3 || switch (bank.reason()) {
                    case EMPTY, READY, RECOVERING, FORMING -> false;
                    default -> true;
                });
        if (id < 0) return;
        var balances = new ArrayList<Integer>();
        for (int i = 0; i < ElementStock.SYMBOLS.size(); i++) balances.add(bank.balance(i));
        banks.add(new Bank(id, layout, bank.installedMask(), balances));
        for (int i = 0; i < AtomicBank.SLOTS; i++)
            lot(id, bank.stack(i), i >= AtomicBank.CARDS && i < AtomicBank.PRODUCT ? INSTALLED
                    : bank.reservedForDesk() ? RESERVED : i < AtomicBank.CARDS ? WORKING : STORED);
    }
    private void site(Facility site) {
        if (!allowed(site.getBlockPos()) || !site.ownedBy(user.getUUID())) { flags |= PARTIAL; return; }
        if (sources.contains(site.getBlockPos())) return;
        var parts = new ArrayList<ServiceHatch>();
        int fe = 0, cap = 0, n2 = 0, water = 0;
        for (var cell : site.plan().cells()) {
            if (!(cell.block() instanceof HatchBlock) || !allowed(cell.pos()) || hatches.contains(cell.pos())
                    || !(world.getBlockEntity(cell.pos()) instanceof ServiceHatch hatch)
                    || !hatch.getBlockState().is(cell.block()) || !hatch.accessible(user.getUUID())) continue;
            parts.add(hatch);
            hatches.add(cell.pos());
            fe += hatch.energy();
            cap += hatch.capacity();
            n2 += hatch.coolant();
            water += hatch.water();
        }
        int id = node(site, site.statusDetail(), fe, cap, n2, water, site.heat(), percent(site),
                switch (site.condition()) { case RUNNING, IDLE, COMPLETE, HALTED, ORDERING, ARMED -> false; default -> true; });
        for (var stack : site.workInProgress()) lot(id, stack, WORKING);
        for (var hatch : parts) {
            lot(id, hatch.stock(), WORKING);
            lot(id, hatch.product(), STORED);
        }
    }
    private void reader(ServiceHatch reader) {
        if (!reader.ownedBy(user.getUUID()) || !allowed(reader.getBlockPos())) { flags |= PARTIAL; return; }
        var pos = reader.getBlockPos().relative(reader.face().getOpposite());
        if (sources.contains(pos)) return;
        if (allowed(pos)) {
            var be = world.getBlockEntity(pos);
            if (be instanceof BaseContainerBlockEntity chest && container(chest)) return;
            if (be != null && machine(be)) return;
        }
        node(reader, tr("inaccessible"), 0, 0, 0, 0, 0, true);
    }
    private boolean readable(BaseContainerBlockEntity chest) {
        if (chest.isRemoved() || !allowed(chest.getBlockPos()) || chest.isLocked()
                || !BuiltInRegistries.BLOCK.getKey(chest.getBlockState().getBlock()).getNamespace().equals("minecraft")
                || chest instanceof RandomizableContainerBlockEntity loot && loot.getLootTable() != null) return false;
        if (chest.getBlockState().getBlock() instanceof ChestBlock && ChestBlock.isChestBlockedAt(world, chest.getBlockPos()))
            return false;
        return chest.canOpen(user);
    }
    private boolean container(BaseContainerBlockEntity chest) {
        if (!readable(chest)) return false;
        var block = chest.getBlockState();
        var halves = new ArrayList<BaseContainerBlockEntity>();
        halves.add(chest);
        if (block.getBlock() instanceof ChestBlock && block.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            var pos = chest.getBlockPos().relative(ChestBlock.getConnectedDirection(block));
            if (!allowed(pos) || !(world.getBlockEntity(pos) instanceof BaseContainerBlockEntity other)
                    || !other.getBlockState().is(block.getBlock()) || !readable(other)
                    || other.getBlockState().getValue(ChestBlock.TYPE) == ChestType.SINGLE
                    || !pos.relative(ChestBlock.getConnectedDirection(other.getBlockState())).equals(chest.getBlockPos())) return false;
            halves.add(other);
        }
        for (var half : halves) {
            int used = 0;
            for (int i = 0; i < half.getContainerSize(); i++) if (!half.getItem(i).isEmpty()) used++;
            int id = node(half, tr("slots", used, half.getContainerSize()), 0, 0, 0, 0,
                    100 * used / Math.max(1, half.getContainerSize()), false);
            for (int i = 0; i < half.getContainerSize(); i++) lot(id, half.getItem(i), STORED);
        }
        return true;
    }
    /** The reader can also monitor a production machine's exposed capability without inserting or extracting. */
    private boolean machine(BlockEntity be) {
        if (be instanceof QuantumComputer || be instanceof ServiceHatch || be instanceof Facility || be instanceof WorkCell
                || !BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getNamespace().equals("quantumindustries"))
            return false;
        var energy = be instanceof EnergyInspectable it ? it : null;
        var status = be instanceof MachineStatusInspectable it ? it : null;
        if (energy == null && status == null) return false;
        var text = status == null ? null : status.statusDetail();
        int id = node(be, text == null ? tr("reading") : text, energy == null ? 0 : energy.energy(),
                energy == null ? 0 : energy.capacity(), 0, 0, status == null ? 0 : percent(status),
                status != null && status.statusState() == MachineStatusInspectable.State.BLOCKED);
        var slots = world.getCapability(Capabilities.Item.BLOCK, be.getBlockPos(), null);
        if (slots != null) {
            if (slots.size() > 128) flags |= PARTIAL;
            for (int i = 0; i < Math.min(slots.size(), 128); i++) {
                var resource = slots.getResource(i);
                if (!resource.isEmpty()) lot(id, resource.toStack((int) Math.min(Integer.MAX_VALUE, slots.getAmountAsLong(i))), STORED);
            }
        }
        return true;
    }
}
