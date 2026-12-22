package br.com.quantumindustries.orders;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.menu.ComputerMenu;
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

/** A small, independent ME update so changing machine progress never retransmits the ME inventory. */
public record TerminalLink(int menuId, State state, int channels, int channelLimit, int cpus, int busy, long bytes,
                           boolean partial, Map<Item, Long> stock, Route route) implements CustomPacketPayload {
    public record Route(boolean controller, BlockPos cable, int used, int capacity) {}
    public static boolean cycleCable(ServerPlayer user, QuantumComputer desk, int step) {
        return ModList.get().isLoaded("ae2") && MeInterface.cycle(user,desk,step);
    }
    public enum State { ABSENT, DISCONNECTED, OFFLINE, AMBIGUOUS, ONLINE }
    /** STORE uses the carried stack. WATCH and PREVIEW only choose what the server reports back. */
    public enum Action { WITHDRAW, SUPPLY, PAUSE, RESUME, PANEL, TAKE, STORE, CRAFT, ATOMS, DISMANTLE, RESERVE, WATCH, PREVIEW }
    public static final int LIMIT = 2048;
    public TerminalLink { stock = Map.copyOf(stock); }
    public static TerminalLink empty(int id, State state) {
        return new TerminalLink(id, state, 0, 0, 0, 0, 0, false, Map.of(), new Route(false,null,0,0));
    }
    public static TerminalLink read(int id, ServerPlayer player, QuantumComputer desk) {
        return ModList.get().isLoaded("ae2") ? MeInterface.read(id, player, desk) : empty(id, State.ABSENT);
    }
    public static int extract(ServerPlayer user, QuantumComputer desk, Item item, int count) {
        return ModList.get().isLoaded("ae2") ? MeInterface.extract(user, desk, item, count) : 0;
    }
    public static int insert(ServerPlayer user, QuantumComputer desk, Item item, int count) {
        return ModList.get().isLoaded("ae2") ? MeInterface.insert(user, desk, item, count) : 0;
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
        b.writeVarInt(p.stock.size());
        p.stock.forEach((item, count) -> {
            b.writeVarInt(Item.getId(item));
            b.writeVarLong(count);
        });
    }, b -> {
        int id = b.readVarInt();
        var state = b.readEnum(State.class);
        int channels = b.readVarInt(), channelLimit = b.readVarInt(), cpus = b.readVarInt(), busy = b.readVarInt();
        long bytes = b.readVarLong();
        var route = new Route(b.readBoolean(),b.readBoolean() ? b.readBlockPos() : null,b.readVarInt(),b.readVarInt());
        boolean partial = b.readBoolean();
        int count = b.readVarInt();
        if (count < 0 || count > LIMIT) throw new IllegalArgumentException("ME stock size");
        var items = new LinkedHashMap<Item, Long>();
        for (int i = 0; i < count; i++) items.put(Item.byId(b.readVarInt()), b.readVarLong());
        return new TerminalLink(id, state, channels, channelLimit, cpus, busy, bytes, partial, items, route);
    });

    public record Request(int menuId, Action action, Item item, int amount, BlockPos target) implements CustomPacketPayload {
        private static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(
                QuantumIndustries.MODID, "terminal_request"));
        @Override public Type<Request> type() { return TYPE; }
        private static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, p) -> {
            b.writeVarInt(p.menuId);
            b.writeEnum(p.action);
            b.writeVarInt(Item.getId(p.item));
            b.writeVarInt(p.amount);
            b.writeBlockPos(p.target);
        }, b -> new Request(b.readVarInt(), b.readEnum(Action.class), Item.byId(b.readVarInt()),
                b.readVarInt(), b.readBlockPos()));
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        var reg = event.registrar("2");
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
