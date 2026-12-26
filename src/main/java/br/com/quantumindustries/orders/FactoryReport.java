package br.com.quantumindustries.orders;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.menu.FactoryMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only item types and counts cross the wire. Never send the contents of a card, container or custom stack. */
public record FactoryReport(int menuId, BlockPos origin, int wires, int flags, List<Node> nodes,
        List<Lot> stock, List<Bank> banks, List<Task> orders, List<Link> links) implements CustomPacketPayload {
    static final int MAX_NODES = 256, MAX_STOCK = 8192;
    public static final int CONFLICT = 1, TOO_LONG = 2, PARTIAL = 4, NO_WIRE = 8, WIFI = 16;
    public enum Role {
        READY, STORED, WORKING, DELIVERY, INSTALLED, RESERVED;
        public Component text() { return tr("role." + name().toLowerCase(Locale.ROOT)); }
    }
    public record Node(BlockPos pos, Item icon, Component status, int energy, int capacity,
            int coolant, int water, int heat, int progress, int draw, int left, boolean warning) {}
    public enum Kind { WIRE, TERMINAL, READER, STORAGE, LOCAL, WORKSTATION, SUPPLY }
    public record Link(BlockPos pos, BlockPos parent, Kind kind) {}
    public record Lot(int node, Item item, Role role, int amount, boolean variant) {}
    public record Bank(int node, int arms, int designs, List<Integer> balance) {
        public Bank { balance = List.copyOf(balance); }
    }
    public record Task(Item item, int serial, int total, int done, boolean automatic) {}
    public FactoryReport {
        origin = origin.immutable();
        nodes = List.copyOf(nodes);
        stock = List.copyOf(stock);
        banks = List.copyOf(banks);
        orders = List.copyOf(orders);
        links = List.copyOf(links);
    }
    public static Component tr(String key, Object... args) {
        return Component.translatable("gui.quantumindustries.central." + key, args);
    }
    private static final Type<FactoryReport> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "factory_report"));
    @Override public Type<FactoryReport> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4").playToClient(TYPE, CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof FactoryMenu menu) menu.accept(packet);
            if (context.player().containerMenu instanceof br.com.quantumindustries.menu.ComputerMenu menu)
                menu.accept(packet);
        }));
    }
    private static int bounded(RegistryFriendlyByteBuf buf, int bound) {
        int value = buf.readVarInt();
        if (value < 0 || value > bound) throw new IllegalArgumentException("Factory report exceeds limit");
        return value;
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, FactoryReport> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.menuId);
        b.writeBlockPos(p.origin);
        b.writeVarInt(p.wires);
        b.writeVarInt(p.flags);
        b.writeVarInt(p.nodes.size());
        for (var n : p.nodes) {
            b.writeBlockPos(n.pos);
            b.writeVarInt(Item.getId(n.icon));
            ComponentSerialization.STREAM_CODEC.encode(b, n.status);
            b.writeVarInt(n.energy);
            b.writeVarInt(n.capacity);
            b.writeVarInt(n.coolant);
            b.writeVarInt(n.water);
            b.writeVarInt(n.heat);
            b.writeVarInt(n.progress);
            b.writeVarInt(n.draw);
            b.writeVarInt(n.left);
            b.writeBoolean(n.warning);
        }
        b.writeVarInt(p.stock.size());
        for (var s : p.stock) {
            b.writeVarInt(s.node);
            b.writeVarInt(Item.getId(s.item));
            b.writeEnum(s.role);
            b.writeVarInt(s.amount);
            b.writeBoolean(s.variant);
        }
        b.writeVarInt(p.banks.size());
        for (var k : p.banks) {
            b.writeVarInt(k.node);
            b.writeVarInt(k.arms);
            b.writeVarInt(k.designs);
            for (var n : k.balance) b.writeVarInt(n);
        }
        b.writeVarInt(p.orders.size());
        for (var t : p.orders) {
            b.writeVarInt(Item.getId(t.item));
            b.writeVarInt(t.serial);
            b.writeVarInt(t.total);
            b.writeVarInt(t.done);
            b.writeBoolean(t.automatic);
        }
        b.writeVarInt(p.links.size());
        for (var link : p.links) {
            b.writeBlockPos(link.pos);
            b.writeBlockPos(link.parent);
            b.writeEnum(link.kind);
        }
    }, b -> {
        int menu = b.readVarInt();
        var origin = b.readBlockPos();
        int wires = b.readVarInt(), flags = b.readVarInt();
        var nodes = new ArrayList<Node>();
        for (int i = bounded(b, MAX_NODES); i > 0; i--)
            nodes.add(new Node(b.readBlockPos(), Item.byId(b.readVarInt()), ComponentSerialization.STREAM_CODEC.decode(b),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readBoolean()));
        var stock = new ArrayList<Lot>();
        for (int i = bounded(b, MAX_STOCK); i > 0; i--)
            stock.add(new Lot(bounded(b, nodes.size() - 1), Item.byId(b.readVarInt()), b.readEnum(Role.class),
                    b.readVarInt(), b.readBoolean()));
        var banks = new ArrayList<Bank>();
        for (int i = bounded(b, nodes.size()); i > 0; i--) {
            int node = bounded(b, nodes.size() - 1), arms = b.readVarInt(), mask = b.readVarInt();
            var balances = new ArrayList<Integer>();
            for (int j = 0; j < br.com.quantumindustries.matter.ElementStock.SYMBOLS.size(); j++) balances.add(b.readVarInt());
            banks.add(new Bank(node, arms, mask, balances));
        }
        var orders = new ArrayList<Task>();
        for (int i = bounded(b, QuantumComputer.QUEUE); i > 0; i--)
            orders.add(new Task(Item.byId(b.readVarInt()), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean()));
        var links = new ArrayList<Link>();
        for (int i = bounded(b, WorkshopNetwork.MAX_CABLES + 2 * MAX_NODES); i > 0; i--)
            links.add(new Link(b.readBlockPos(), b.readBlockPos(), b.readEnum(Kind.class)));
        return new FactoryReport(menu, origin, wires, flags, nodes, stock, banks, orders, links);
    });
}
