package br.com.quantumindustries.orders;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.menu.ComputerMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** External storage updates are independent from machine progress. */
public record TerminalLink(int menuId, State state, int channels, int channelLimit, int cpus, int busy, long bytes,
                           boolean partial, Map<Item, Long> stock, Route route, Refined refined) implements CustomPacketPayload {
    public record Refined(State state, boolean partial, Map<Item, Long> stock) {
        public Refined { stock = Map.copyOf(stock); }
    }
    private static final Refined NO_RS = new Refined(State.ABSENT, false, Map.of());
    public TerminalLink(int menuId, State state, int channels, int channelLimit, int cpus, int busy, long bytes,
                        boolean partial, Map<Item, Long> stock, Route route) {
        this(menuId, state, channels, channelLimit, cpus, busy, bytes, partial, stock, route, NO_RS);
    }
    public boolean online() { return state == State.ONLINE || refined.state == State.ONLINE; }
    /** Refined Storage lends items. Channels and virtual CPUs only exist on an ME grid. */
    public boolean supports(int industrialFlag) {
        return state != State.ABSENT || industrialFlag == IndustrialController.AUTO && refined.state != State.ABSENT;
    }
    public long available(Item item) {
        return sum(stock.getOrDefault(item, 0L), refined.stock.getOrDefault(item, 0L));
    }
    static long sum(long a, long b) { return a + Math.min(Long.MAX_VALUE - a, b); }
    public Map<Item, Long> combined() {
        if (refined.stock.isEmpty()) return stock;
        if (stock.isEmpty()) return refined.stock;
        var all = new LinkedHashMap<>(stock);
        refined.stock.forEach((item, count) -> all.merge(item, count, TerminalLink::sum));
        return Map.copyOf(all);
    }
    private static boolean hasRefined() { return ModList.get().isLoaded("refinedstorage"); }
    public record Route(boolean controller, BlockPos cable, int used, int capacity) {}
    public static boolean cycleCable(ServerPlayer user, QuantumComputer desk, int step) {
        return ModList.get().isLoaded("ae2") && MeInterface.cycle(user,desk,step);
    }
    public enum State { ABSENT, DISCONNECTED, OFFLINE, AMBIGUOUS, ONLINE }
    /** STORE uses the carried stack. WATCH and PREVIEW only choose what the server reports back. */
    public enum Action { WITHDRAW, SUPPLY, PAUSE, RESUME, PANEL, TAKE, STORE, CRAFT, ATOMS, DISMANTLE, RESERVE, WATCH, PREVIEW, UPGRADE, OPEN_MACHINE, INSTALL_SPEED, INSTALL_ENERGY, LAYOUT }
    public static final int LIMIT = 2048;
    public TerminalLink { stock = Map.copyOf(stock); }
    public static TerminalLink empty(int id, State state) {
        return new TerminalLink(id, state, 0, 0, 0, 0, 0, false, Map.of(), new Route(false,null,0,0));
    }
    public static TerminalLink read(int id, ServerPlayer player, QuantumComputer desk) {
        var me = ModList.get().isLoaded("ae2") ? MeInterface.read(id, player, desk) : empty(id, State.ABSENT);
        if (!hasRefined()) return me;
        return new TerminalLink(id, me.state, me.channels, me.channelLimit, me.cpus, me.busy, me.bytes,
                me.partial, me.stock, me.route, RefinedInterface.read(player, desk));
    }
    static boolean canSupply(ServerPlayer user, QuantumComputer desk, CascadeReport.Option option) {
        return (!option.usesRefined() || hasRefined() && RefinedInterface.canSupply(user, desk, option))
                && (!option.usesMe() || ModList.get().isLoaded("ae2") && MeInterface.canSupply(user, desk, option));
    }
    public static int extract(ServerPlayer user, QuantumComputer desk, Item item, int count) {
        desk.invalidateRemoteStock();
        int moved = hasRefined() ? RefinedInterface.transfer(user, desk, item, count, false) : 0;
        if (moved < count && ModList.get().isLoaded("ae2")) moved += MeInterface.extract(user, desk, item, count - moved);
        return moved;
    }
    public static int insert(ServerPlayer user, QuantumComputer desk, Item item, int count) {
        desk.invalidateRemoteStock();
        int moved = hasRefined() ? RefinedInterface.transfer(user, desk, item, count, true) : 0;
        if (moved < count && ModList.get().isLoaded("ae2")) moved += MeInterface.insert(user, desk, item, count - moved);
        return moved;
    }
    private static final Type<TerminalLink> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
            QuantumIndustries.MODID, "me_status"));
    @Override public Type<TerminalLink> type() { return TYPE; }
    private static final StreamCodec<RegistryFriendlyByteBuf, TerminalLink> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.menuId);
        b.writeEnum(p.state);
        b.writeVarInt(p.channels);
        b.writeVarInt(p.channelLimit);
        b.writeVarInt(p.cpus);
        b.writeVarInt(p.busy);
        b.writeVarLong(p.bytes);
        b.writeBoolean(p.route.controller());
        b.writeBoolean(p.route.cable()!=null);
        if (p.route.cable()!=null) b.writeBlockPos(p.route.cable());
        b.writeVarInt(p.route.used());
        b.writeVarInt(p.route.capacity());
        b.writeBoolean(p.partial);
        writeStock(b, p.stock);
        b.writeEnum(p.refined.state);
        b.writeBoolean(p.refined.partial);
        writeStock(b, p.refined.stock);
    }, b -> {
        int id = b.readVarInt();
        var state = b.readEnum(State.class);
        int channels = b.readVarInt(), channelLimit = b.readVarInt(), cpus = b.readVarInt(), busy = b.readVarInt();
        long bytes = b.readVarLong();
        var route = new Route(b.readBoolean(),b.readBoolean() ? b.readBlockPos() : null,b.readVarInt(),b.readVarInt());
        boolean partial = b.readBoolean();
        var me = readStock(b);
        var refined = new Refined(b.readEnum(State.class), b.readBoolean(), readStock(b));
        return new TerminalLink(id, state, channels, channelLimit, cpus, busy, bytes, partial, me, route, refined);
    });
    private static void writeStock(RegistryFriendlyByteBuf b, Map<Item, Long> stock) {
        b.writeVarInt(stock.size());
        stock.forEach((item, count) -> {
            b.writeVarInt(Item.getId(item));
            b.writeVarLong(count);
        });
    }
    private static Map<Item, Long> readStock(RegistryFriendlyByteBuf b) {
        int count = b.readVarInt();
        if (count < 0 || count > LIMIT) throw new IllegalArgumentException("ME stock size");
        var items = new LinkedHashMap<Item, Long>();
        for (int i = 0; i < count; i++) items.put(Item.byId(b.readVarInt()), b.readVarLong());
        return items;
    }

    public record Upgrades(int menuId, List<MachineBoosts.Entry> entries) implements CustomPacketPayload {
        public Upgrades { entries = List.copyOf(entries); }
        private static final Type<Upgrades> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
                QuantumIndustries.MODID, "machine_upgrades"));
        @Override public Type<Upgrades> type() { return TYPE; }
        private static final StreamCodec<RegistryFriendlyByteBuf, Upgrades> CODEC = StreamCodec.of((b, report) -> {
            b.writeVarInt(report.menuId);
            b.writeVarInt(report.entries.size());
            for (var row : report.entries) {
                b.writeBlockPos(row.pos());
                b.writeVarInt(Item.getId(row.item()));
                b.writeByte(row.tier());
                b.writeEnum(row.state());
                b.writeVarInt(row.draw());
                b.writeVarInt(row.rpm());
            }
        }, b -> {
            int id = b.readVarInt(), count = b.readVarInt();
            if (count < 0 || count > MachineBoosts.VISIBLE) throw new IllegalArgumentException("Machine count");
            var entries = new ArrayList<MachineBoosts.Entry>(count);
            for (int i = 0; i < count; i++) {
                var pos = b.readBlockPos();
                var item = Item.byId(b.readVarInt());
                int tier = b.readUnsignedByte();
                if (tier > MachineBoosts.MAX_TIER) throw new IllegalArgumentException("Upgrade tier");
                entries.add(new MachineBoosts.Entry(pos, item, tier, b.readEnum(MachineBoosts.State.class), b.readVarInt(), b.readVarInt()));
            }
            return new Upgrades(id, entries);
        });
    }

    public record Request(int menuId, Action action, Item item, int amount, BlockPos target, String route,
                          int revision) implements CustomPacketPayload {
        public Request(int menuId, Action action, Item item, int amount, BlockPos target, String route) {
            this(menuId, action, item, amount, target, route, 0);
        }
        public Request(int menuId, Action action, Item item, int amount, BlockPos target) {
            this(menuId, action, item, amount, target, "");
        }
        private static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
                QuantumIndustries.MODID, "terminal_request"));
        @Override public Type<Request> type() { return TYPE; }
        private static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.menuId);
            b.writeEnum(p.action);
            b.writeVarInt(Item.getId(p.item));
            b.writeVarInt(p.amount);
            b.writeBlockPos(p.target);
            b.writeUtf(p.route, 256);
            b.writeVarInt(p.revision);
        }, b -> new Request(b.readVarInt(), b.readEnum(Action.class), Item.byId(b.readVarInt()),
                b.readVarInt(), b.readBlockPos(), b.readUtf(256), b.readVarInt()));
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        var reg = event.registrar("6");
        reg.playToClient(Upgrades.TYPE, Upgrades.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof ComputerMenu menu && menu.containerId == p.menuId)
                menu.accept(p);
        }));
        reg.playToClient(TYPE, CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof ComputerMenu menu && menu.containerId == p.menuId)
                menu.accept(p);
        }));
        reg.playToServer(Request.TYPE, Request.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer user && user.containerMenu instanceof ComputerMenu menu)
                menu.execute(user, p);
        }));
    }
}
