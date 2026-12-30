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
    public static final int CRAFT = 1, LEARNED = 2, ATOMS = 4, SEPARABLE = 8, LIMIT = 32_768;
    public CatalogReport {
        flags = Map.copyOf(flags);
        reserves = Map.copyOf(reserves);
    }
    public boolean has(Item item, int flag) { return (flags.getOrDefault(item, 0) & flag) != 0; }

    /** Prepare the shared indexes while the world is loading. No machine scans or player data here. */
    public static void prepare(ServerLevel level) {
        long start = System.nanoTime();
        AtomicTable.of(level);
        var book = CraftBook.of(level);
        QuantumIndustries.LOGGER.debug("Indexed {} crafting products in {} ms", book.products().size(),
                (System.nanoTime() - start) / 1_000_000);
    }

    public static CatalogReport read(int menu, QuantumComputer desk) {
        return read(menu, desk, WorkshopNetwork.scan((ServerLevel) desk.getLevel(), desk.getBlockPos()));
    }
    public static CatalogReport read(int menu, QuantumComputer desk, WorkshopNetwork network) {
        var level = (ServerLevel) desk.getLevel();
        var table = AtomicTable.of(level);
        var made = desk.planner().products(level);
        var all = new LinkedHashSet<>(desk.learned());
        if (!network.workstations().isEmpty() && !network.conflict() && !network.oversized()) {
            LineRecipe.Book.of(level, network).catalog(network, product -> {
                made.add(product);
                all.add(product);
            });
        }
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
    // Four low bits describe an item. Packing them with its id keeps a large catalog in one bounded packet.
    private static final int FLAG_BITS = 4, FLAG_MASK = (1 << FLAG_BITS) - 1;
    private static void write(RegistryFriendlyByteBuf b, CatalogReport report) {
        b.writeVarInt(report.menuId);
        b.writeVarInt(report.flags.size());
        report.flags.forEach((item, flags) -> {
            int id = Item.getId(item);
            if (id < 0 || id > (Integer.MAX_VALUE >>> FLAG_BITS) || (flags & ~FLAG_MASK) != 0)
                throw new IllegalArgumentException("Invalid terminal catalog entry");
            b.writeVarInt((id << FLAG_BITS) | flags);
        });
        b.writeVarInt(report.reserves.size());
        report.reserves.forEach((item, amount) -> {
            b.writeVarInt(Item.getId(item));
            b.writeVarInt(amount);
        });
    }
    private static CatalogReport decode(RegistryFriendlyByteBuf b) {
        int menu = b.readVarInt(), size = b.readVarInt();
        if (size < 0 || size > LIMIT) throw new IllegalArgumentException("Terminal catalog size");
        var flags = new LinkedHashMap<Item, Integer>();
        for (int i = 0; i < size; i++) {
            int entry = b.readVarInt();
            if (entry < 0) throw new IllegalArgumentException("Invalid terminal catalog id");
            flags.put(Item.byId(entry >>> FLAG_BITS), entry & FLAG_MASK);
        }
        int count = b.readVarInt();
        if (count < 0 || count > QuantumComputer.RESERVES) throw new IllegalArgumentException("Terminal reserve count");
        var reserves = new LinkedHashMap<Item, Integer>();
        for (int i = 0; i < count; i++) reserves.put(Item.byId(b.readVarInt()), b.readVarInt());
        return new CatalogReport(menu, flags, reserves);
    }
    static final StreamCodec<RegistryFriendlyByteBuf, CatalogReport> CODEC =
            StreamCodec.of(CatalogReport::write, CatalogReport::decode);
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToClient(TYPE, CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof ComputerMenu menu && menu.containerId == p.menuId) menu.accept(p);
        }));
    }
}
