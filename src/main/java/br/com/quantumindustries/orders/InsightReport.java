package br.com.quantumindustries.orders;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicTable;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer.StateCode;
import br.com.quantumindustries.production.Station;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Measured consumption and what to change about it. Every number comes from this computer's own ledger. */
public record InsightReport(int menuId, long ticks, List<Work> stations, List<Flow> items, List<Wait> waits,
                            List<Advice> advice) implements CustomPacketPayload {
    public static final int TIPS = 6;
    private static final int LIMIT = 128, MINUTE = 1200, RESERVE_TIME = 5 * MINUTE;
    /** The screen offers one button per tip, always through an action the player could also start by hand. */
    public enum Tip {
        SUPPLY, CRAFT, ATOMS, FIND, BUILD, FEED, FEED_MACHINE, CHECK, SHELF, TRAY, MORE_ATOMS, BANK_FULL, WIRE, RESUME,
        ANOTHER, QUANTUM, SPACE, RESERVE, LOW, IDLE, GOOD
    }
    public record Work(Item item, long energy, long batches, long ticks) {}
    public record Flow(Item item, long used, long made, long missed, long have) {}
    public record Wait(StateCode code, long ticks) {}
    public record Advice(Tip tip, Item item, int value, boolean urgent) {}
    public InsightReport {
        stations = List.copyOf(stations);
        items = List.copyOf(items);
        waits = List.copyOf(waits);
        advice = List.copyOf(advice);
    }

    public static InsightReport read(int menu, QuantumComputer desk, Map<Item, Long> remote) {
        var ledger = desk.ledger();
        var shelf = desk.shelf();
        var stations = new ArrayList<Work>();
        ledger.stations.forEach((item, work) -> stations.add(new Work(item, work.energy, work.batches, work.ticks)));
        stations.sort(Comparator.comparingLong(Work::energy).reversed());
        var items = new ArrayList<Flow>();
        ledger.items.forEach((item, flow) -> {
            if (flow.used + flow.made + flow.missed > 0) items.add(new Flow(item, flow.used, flow.made, flow.missed,
                    shelf.getOrDefault(item, 0) + remote.getOrDefault(item, 0L)));
        });
        items.sort(Comparator.comparingLong(Flow::used).reversed().thenComparing(Comparator.comparingLong(Flow::made).reversed()));
        var waits = new ArrayList<Wait>();
        for (var code : StateCode.values()) {
            boolean busy = code == StateCode.RUNNING || code == StateCode.COMPLETE || code == StateCode.IDLE;
            if (!busy && ledger.waits[code.ordinal()] > 0) waits.add(new Wait(code, ledger.waits[code.ordinal()]));
        }
        waits.sort(Comparator.comparingLong(Wait::ticks).reversed());
        return new InsightReport(menu, ledger.ticks, stations, items, waits, advise(desk, stations, items, shelf, remote));
    }

    private static List<Advice> advise(QuantumComputer desk, List<Work> stations, List<Flow> items,
                                       Map<Item, Integer> shelf, Map<Item, Long> remote) {
        var level = (ServerLevel) desk.getLevel();
        var table = AtomicTable.of(level);
        var network = WorkshopNetwork.scan(level, desk.getBlockPos());
        var list = new ArrayList<Advice>();
        var hint = desk.hint();
        int amount = Math.max(1, desk.deficit());
        boolean builder = network.banks().stream().anyMatch(bank -> bank.attached(true));
        boolean splitter = network.banks().stream().anyMatch(bank -> bank.attached(false));
        // What stops the computer right now comes first.
        var now = switch (desk.state()) {
            case MISSING -> new Advice(remote.getOrDefault(hint, 0L) > 0 ? Tip.SUPPLY : desk.planner().makes(level, hint) ? Tip.CRAFT
                    : builder && desk.knows(hint) && table.known(hint) ? Tip.ATOMS : Tip.FIND, hint, amount, true);
            case MACHINE -> new Advice(Tip.BUILD, hint, 1, true);
            case POWER -> new Advice(Tip.FEED, ModBlocks.QUANTUM_COMPUTER.get().asItem(), desk.energy(), true);
            case CELL_POWER -> new Advice(Tip.FEED_MACHINE, working(level, desk), 0, true);
            case COOLANT, VENT, HEAD, PROFILE, BLOCKED, RECIPE, UNLOADED, DETACHED, LOST, CONFLICT, TOO_LONG ->
                    new Advice(Tip.CHECK, working(level, desk), 0, true);
            case STOCK -> new Advice(Tip.SHELF, Items.CHEST, desk.freeSlots(), true);
            case OUTPUT -> new Advice(Tip.TRAY, hint, amount, true);
            case ATOMS -> new Advice(Tip.MORE_ATOMS, hint, amount, true);
            case LEDGER -> new Advice(Tip.BANK_FULL, ModBlocks.ATOMIC_BANK.get().asItem(), 0, true);
            case WIRE -> new Advice(Tip.WIRE, ModBlocks.DATA_BUS.get().asItem(), 1, true);
            case PAUSED -> new Advice(Tip.RESUME, ModBlocks.QUANTUM_COMPUTER.get().asItem(), 0, true);
            default -> null;
        };
        if (now != null) list.add(now);
        long time = stations.stream().mapToLong(Work::ticks).sum(), batches = stations.stream().mapToLong(Work::batches).sum();
        // One workstation that holds most of the working time is the bottleneck. A twin splits its queue.
        stations.stream().max(Comparator.comparingLong(Work::ticks)).ifPresent(work -> {
            if (work.batches >= 8 && work.ticks * 2 >= time) for (var station : Station.values())
                if (station.block().asItem() == work.item
                        && network.plants().stream().filter(plant -> plant.station() == station).count() == 1)
                    list.add(new Advice(Tip.ANOTHER, work.item, (int) (100 * work.ticks / time), false));
        });
        if (!desk.accelerated() && batches >= 16)
            list.add(new Advice(Tip.QUANTUM, ModBlocks.QUANTUM_COMPUTER.get().asItem(), Commission.WIDTH, false));
        int free = desk.freeSlots();
        if (free <= 3 && desk.state() != StateCode.STOCK) list.add(new Advice(Tip.SPACE, Items.CHEST, free, false));
        // Items the computer kept waiting for deserve a standing stock.
        items.stream().filter(flow -> flow.missed > 0 && !desk.reserves().containsKey(flow.item) && flow.item != hint)
                .max(Comparator.comparingLong(Flow::missed)).ifPresent(flow -> list.add(desk.planner().makes(level, flow.item)
                        && desk.reserves().size() < QuantumComputer.RESERVES
                        ? new Advice(Tip.RESERVE, flow.item, (int) Math.clamp(flow.missed, 4, 64), false)
                        : new Advice(Tip.LOW, flow.item, (int) Math.min(Integer.MAX_VALUE, flow.have), false)));
        long ticks = desk.ledger().ticks;
        if (ticks >= MINUTE / 2) items.stream().filter(flow -> flow.used > flow.made && flow.item != hint
                        && list.stream().noneMatch(entry -> entry.item == flow.item)
                        && flow.have * ticks < (flow.used - flow.made) * RESERVE_TIME)
                .limit(2).forEach(flow -> list.add(new Advice(Tip.LOW, flow.item, (int) Math.min(Integer.MAX_VALUE, flow.have), false)));
        if (splitter) shelf.entrySet().stream().filter(entry -> entry.getValue() >= 64
                        && !desk.ledger().items.containsKey(entry.getKey())
                        && !table.split(entry.getKey(), new ItemStack(entry.getKey()).getMaxStackSize()).isEmpty())
                .max(Map.Entry.comparingByValue()).ifPresent(entry -> list.add(new Advice(Tip.IDLE, entry.getKey(), entry.getValue(), false)));
        if (list.isEmpty()) list.add(new Advice(Tip.GOOD, ModBlocks.QUANTUM_COMPUTER.get().asItem(), 0, false));
        return list.size() > TIPS ? list.subList(0, TIPS) : list;
    }
    private static Item working(ServerLevel level, QuantumComputer desk) {
        var pos = desk.destination();
        return pos == null || !level.hasChunkAt(pos) ? ModBlocks.QUANTUM_COMPUTER.get().asItem()
                : level.getBlockState(pos).getBlock().asItem();
    }

    private static final Type<InsightReport> TYPE = new Type<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "terminal_insight"));
    @Override public Type<InsightReport> type() { return TYPE; }
    private static <T> void list(RegistryFriendlyByteBuf b, List<T> list, BiConsumer<RegistryFriendlyByteBuf, T> writer) {
        b.writeVarInt(list.size());
        for (var entry : list) writer.accept(b, entry);
    }
    private static <T> List<T> list(RegistryFriendlyByteBuf b, Function<RegistryFriendlyByteBuf, T> reader) {
        int size = b.readVarInt();
        if (size < 0 || size > LIMIT) throw new IllegalArgumentException("Insight size");
        var list = new ArrayList<T>(size);
        for (int i = 0; i < size; i++) list.add(reader.apply(b));
        return list;
    }
    private static final StreamCodec<RegistryFriendlyByteBuf, InsightReport> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.menuId);
        b.writeVarLong(p.ticks);
        list(b, p.stations, (o, work) -> {
            o.writeVarInt(Item.getId(work.item));
            o.writeVarLong(work.energy);
            o.writeVarLong(work.batches);
            o.writeVarLong(work.ticks);
        });
        list(b, p.items, (o, flow) -> {
            o.writeVarInt(Item.getId(flow.item));
            o.writeVarLong(flow.used);
            o.writeVarLong(flow.made);
            o.writeVarLong(flow.missed);
            o.writeVarLong(flow.have);
        });
        list(b, p.waits, (o, wait) -> {
            o.writeEnum(wait.code);
            o.writeVarLong(wait.ticks);
        });
        list(b, p.advice, (o, entry) -> {
            o.writeEnum(entry.tip);
            o.writeVarInt(Item.getId(entry.item));
            o.writeVarInt(entry.value);
            o.writeBoolean(entry.urgent);
        });
    }, b -> new InsightReport(b.readVarInt(), b.readVarLong(),
            list(b, i -> new Work(Item.byId(i.readVarInt()), i.readVarLong(), i.readVarLong(), i.readVarLong())),
            list(b, i -> new Flow(Item.byId(i.readVarInt()), i.readVarLong(), i.readVarLong(), i.readVarLong(), i.readVarLong())),
            list(b, i -> new Wait(i.readEnum(StateCode.class), i.readVarLong())),
            list(b, i -> new Advice(i.readEnum(Tip.class), Item.byId(i.readVarInt()), i.readVarInt(), i.readBoolean()))));
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof ComputerMenu menu && menu.containerId == p.menuId) menu.accept(p);
        }));
    }
}
