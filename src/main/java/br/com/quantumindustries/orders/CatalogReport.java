package br.com.quantumindustries.orders;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.matter.AtomicTable;
import br.com.quantumindustries.menu.ComputerMenu;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** What the terminal may offer for each item, plus the stock rules. Sent once and again only when it changes. */
public record CatalogReport(int menuId, Map<Item, Integer> flags, Map<Item, Integer> reserves) implements CustomPacketPayload {
    public static final int CRAFT = 1, LEARNED = 2, ATOMS = 4, SEPARABLE = 8, LIMIT = 16384;
    public CatalogReport {
        flags = Map.copyOf(flags);
        reserves = Map.copyOf(reserves);
    }
    public boolean has(Item item, int flag) { return (flags.getOrDefault(item, 0) & flag) != 0; }

    public static CatalogReport read(int menu, QuantumComputer desk) {
        var level = (ServerLevel) desk.getLevel();
        var table = AtomicTable.of(level);
        var made = desk.planner().products(level);
        var all = new LinkedHashSet<>(desk.learned());
        all.addAll(made);
        var flags = new LinkedHashMap<Item, Integer>();
        for (var item : all) {
            if (flags.size() >= LIMIT) break;
            boolean known = desk.knows(item), formula = table.known(item);
            flags.put(item, (made.contains(item) ? CRAFT : 0) | (known ? LEARNED : 0) | (known && formula ? ATOMS : 0)
                    | (formula && !table.split(item, new ItemStack(item).getMaxStackSize()).isEmpty() ? SEPARABLE : 0));
        }
        return new CatalogReport(menu, flags, desk.reserves());
    }

    private static final Type<CatalogReport> TYPE = new Type<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "terminal_catalog"));
    @Override public Type<CatalogReport> type() { return TYPE; }
    private static void write(RegistryFriendlyByteBuf b, Map<Item, Integer> map) {
        b.writeVarInt(map.size());
        map.forEach((item, n) -> {
            b.writeVarInt(Item.getId(item));
            b.writeVarInt(n);
        });
    }
    private static Map<Item, Integer> read(RegistryFriendlyByteBuf b) {
        int size = b.readVarInt();
        if (size < 0 || size > LIMIT) throw new IllegalArgumentException("Terminal catalog size");
        var map = new LinkedHashMap<Item, Integer>();
        for (int i = 0; i < size; i++) map.put(Item.byId(b.readVarInt()), b.readVarInt());
        return map;
    }
    private static final StreamCodec<RegistryFriendlyByteBuf, CatalogReport> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.menuId);
        write(b, p.flags);
        write(b, p.reserves);
    }, b -> new CatalogReport(b.readVarInt(), read(b), read(b)));
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof ComputerMenu menu && menu.containerId == p.menuId) menu.accept(p);
        }));
    }
}
