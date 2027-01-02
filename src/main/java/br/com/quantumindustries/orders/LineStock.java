package br.com.quantumindustries.orders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** Stock is never mirrored. A barrel opts in by name and a data bus or an authorized radio link. */
public final class LineStock {
    private interface Source {
        ItemStack current();
        void write(ItemStack next);
    }
    private record Physical(Container inventory, int slot) implements Source {
        public ItemStack current() { return inventory.getItem(slot); }
        public void write(ItemStack next) {
            inventory.setItem(slot, next);
            inventory.setChanged();
        }
    }
    private record Digital(StorageRack.Drive drive, Item item) implements Source {
        public ItemStack current() { return new ItemStack(item, drive.count(item)); }
        public void write(ItemStack next) { drive.set(item, next.getCount()); }
    }
    private final List<Source> sources = new ArrayList<>();
    private final Map<Item, List<Source>> byItem = new HashMap<>();

    LineStock(ServerLevel level, ServerPlayer owner, QuantumComputer desk, WorkshopNetwork network) {
        if (desk != null) add(desk.inventory(), QuantumComputer.INPUT_END);
        for (var rack : racks(level, owner, network))
            for (var drive : rack.drives())
                for (var item : drive.items()) index(item, new Digital(drive, item));
        for (var barrel : barrels(level, owner, network)) add(barrel, barrel.getContainerSize());
    }
    static List<StorageRack> racks(ServerLevel level, ServerPlayer owner, WorkshopNetwork network) {
        if (owner == null || network.conflict() || network.oversized()) return List.of();
        var racks = new ArrayList<StorageRack>();
        for (var pos : network.supply()) {
            if (level.hasChunkAt(pos) && level.mayInteract(owner, pos)
                    && level.getBlockEntity(pos) instanceof StorageRack rack && rack.ownedBy(owner.getUUID())) racks.add(rack);
        }
        return racks;
    }

    static boolean accessible(BarrelBlockEntity barrel, ServerPlayer owner) {
        return barrel.getCustomName() != null && "QI".equalsIgnoreCase(barrel.getCustomName().getString())
                && barrel.getLootTable() == null && !barrel.isLocked() && barrel.canOpen(owner);
    }
    static List<BarrelBlockEntity> barrels(ServerLevel level, ServerPlayer owner, WorkshopNetwork network) {
        if (owner == null) return List.of();
        var result = new ArrayList<BarrelBlockEntity>();
        for (var pos : network.supply()) {
            if (!level.hasChunkAt(pos) || !level.mayInteract(owner, pos)
                    || !(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)
                    || !accessible(barrel, owner)) continue;
            result.add(barrel);
        }
        return result;
    }

    /** The terminal reads its own shelf separately, including the delivery slots. */
    public static int withdraw(ServerPlayer user, QuantumComputer desk, Item item, int wanted) {
        return desk.serves(user) ? fetch(user, desk, item, wanted) : 0;
    }

    /** Shelf, linked storage, then external networks. The caller owns every unit returned here. */
    public static int pull(ServerPlayer user, QuantumComputer desk, Item item, int wanted, boolean external) {
        if (!desk.serves(user)) return 0;
        int moved = 0;
        var sample = new ItemStack(item);
        for (int i = QuantumComputer.SLOT_COUNT - 1; i >= 0 && moved < wanted; i--)
            if (ItemStack.isSameItemSameComponents(desk.inventory().getItem(i), sample))
                moved += desk.inventory().removeItem(i, wanted - moved).getCount();
        if (moved < wanted) moved += withdraw(user, desk, item, wanted - moved);
        if (moved < wanted && external) moved += TerminalLink.extract(user, desk, item, wanted - moved);
        return moved;
    }

    private static LineStock storage(ServerPlayer user, QuantumComputer desk) {
        if (!(desk.getLevel() instanceof ServerLevel level)) return null;
        var net = WorkshopNetwork.scan(level, desk.getBlockPos());
        return net.conflict() || net.oversized() || net.supply().isEmpty() ? null : new LineStock(level, user, null, net);
    }

    /** Adds the shelf of the computer and the linked storage to the counts. */
    public static void count(ServerPlayer user, QuantumComputer desk, Map<Item, Long> counts) {
        if (!desk.serves(user)) return;
        for (int i = 0; i < QuantumComputer.SLOT_COUNT; i++) {
            var stack = desk.inventory().getItem(i);
            if (OrderStock.plain(stack)) counts.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
        }
        countStorage(user, desk, counts);
    }

    static void countStorage(ServerPlayer user, QuantumComputer desk, Map<Item, Long> counts) {
        var stock = storage(user, desk);
        if (stock == null) return;
        for (var source : stock.sources) {
            var stack = source.current();
            if (OrderStock.plain(stack)) counts.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
        }
    }

    static int fetch(ServerPlayer user, QuantumComputer desk, Item item, int wanted) {
        if (wanted <= 0 || !desk.ownedBy(user.getUUID())) return 0;
        var stock = storage(user, desk);
        if (stock == null) return 0;
        int amount = 0;
        for (var source : stock.byItem.getOrDefault(item, List.of())) {
            var stack = source.current();
            if (OrderStock.plain(stack)) amount += Math.min(wanted - amount, stack.getCount());
            if (amount == wanted) break;
        }
        if (amount <= 0 || !stock.submit(List.of(new ItemStack(item, amount)), () -> true)) return 0;
        desk.invalidateRemoteStock();
        return amount;
    }

    public static int store(ServerPlayer user, QuantumComputer desk, ItemStack stack) {
        if (!OrderStock.plain(stack) || !desk.serves(user) || !(desk.getLevel() instanceof ServerLevel level)) return 0;
        var net = WorkshopNetwork.scan(level, desk.getBlockPos());
        if (net.conflict() || net.oversized()) return 0;
        var after = new LinkedHashMap<Source, ItemStack>();
        int moved = plan(level, user, net, stack, after);
        apply(after);
        if (moved > 0) desk.invalidateRemoteStock();
        return moved;
    }

    /** Production needs an all-or-nothing deposit. Manual deposits may be partial. */
    static Runnable overflow(ServerLevel level, ServerPlayer owner, WorkshopNetwork network, ItemStack product) {
        var after = new LinkedHashMap<Source, ItemStack>();
        return plan(level, owner, network, product, after) == product.getCount() ? () -> apply(after) : null;
    }
    private static int plan(ServerLevel level, ServerPlayer owner, WorkshopNetwork network, ItemStack product,
            Map<Source, ItemStack> after) {
        int left = product.getCount();
        for (var rack : racks(level, owner, network)) for (var drive : rack.drives()) {
            int n = Math.min(left, drive.room(product));
            if (n <= 0) continue;
            after.put(new Digital(drive, product.getItem()), product.copyWithCount(drive.count(product.getItem()) + n));
            left -= n;
            if (left == 0) return product.getCount();
        }
        var destinations = barrels(level, owner, network);
        for (int pass = 0; pass < 2; pass++) for (var barrel : destinations) {
            for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
                var entry = barrel.getItem(slot);
                if ((pass == 1) != entry.isEmpty() || !barrel.canPlaceItem(slot, product)) continue;
                if (!entry.isEmpty() && !ItemStack.isSameItemSameComponents(product, entry)) continue;
                int space = Math.min(barrel.getMaxStackSize(), product.getMaxStackSize()) - entry.getCount();
                if (space <= 0) continue;
                int amount = Math.min(space, left);
                after.put(new Physical(barrel, slot), product.copyWithCount(entry.getCount() + amount));
                left -= amount;
                if (left == 0) return product.getCount();
            }
        }
        return product.getCount() - left;
    }
    private void index(Item item, Source source) {
        sources.add(source);
        byItem.computeIfAbsent(item, key -> new ArrayList<>()).add(source);
    }
    private void add(Container inventory, int size) {
        for (int slot = 0; slot < size; slot++) {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            index(stack.getItem(), new Physical(inventory, slot));
        }
    }
    ItemStack fuel() {
        for (var item : List.of(net.minecraft.world.item.Items.COAL, net.minecraft.world.item.Items.CHARCOAL))
            for (var source : byItem.getOrDefault(item, List.of())) {
                var stack = source.current();
                if (stack.is(item) && OrderStock.plain(stack)) return stack.copyWithCount(1);
            }
        return ItemStack.EMPTY;
    }

    List<ItemStack> snapshot() {
        var items = new ArrayList<ItemStack>(sources.size());
        for (var source : sources) items.add(source.current().copy());
        return items;
    }
    /** Validate every source before feeding any destination. All operations run on the server thread. */
    boolean submit(List<ItemStack> feed, java.util.function.BooleanSupplier start) {
        var after = new LinkedHashMap<Source, ItemStack>();
        for (var part : feed) {
            if (part.isEmpty()) continue;
            int left = part.getCount();
            for (var source : byItem.getOrDefault(part.getItem(), List.of())) {
                var stack = after.getOrDefault(source, source.current());
                if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(part, stack)) continue;
                int n = Math.min(left, stack.getCount());
                after.put(source, stack.copyWithCount(stack.getCount() - n));
                left -= n;
                if (left == 0) break;
            }
            if (left > 0) return false;
        }
        if (!start.getAsBoolean()) return false;
        apply(after);
        return true;
    }
    private static void apply(Map<Source, ItemStack> after) {
        after.forEach((source, stack) -> source.write(stack.isEmpty() ? ItemStack.EMPTY : stack));
    }
}
