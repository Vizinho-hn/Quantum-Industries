package br.com.quantumindustries.menu;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.orders.QuantumComputer.*;

public final class ComputerMenu extends PortConfigurationMenu {
    public static final List<Integer> AMOUNTS = List.of(1, 4, 16, 64);
    public static final int ORDER = 1000, KEEP = 2000, FORGET = 301, PAUSE = 302, RESUME = 303,
            OPEN = 304, CLOSE = 305, FACTORY = 306, ROW_ACTION = 16384;
    private static final int METRICS = 22, ORDERS = METRICS + 6, DATA = (ORDERS + QUEUE * 5) * 2;
    private final QuantumComputer desk;
    private final Player viewer;
    private final ContainerData data;

    public ComputerMenu(int id, Inventory inv, BlockPos pos) {
        super(ModMenuTypes.COMPUTER_MENU.get(), id, pos);
        viewer = inv.player;
        desk = viewer.level() instanceof ServerLevel server && server.hasChunkAt(pos)
                && server.getBlockEntity(pos) instanceof QuantumComputer machine ? machine : null;
        var storage = desk == null ? new SimpleContainer(SLOT_COUNT) : desk.inventory();
        for (int i = 0; i < SLOT_COUNT; i++) {
            int lane = i;
            int x = i < INPUT_END ? 15 + 18 * (i % 9) : 103 + 18 * (i - INPUT_END);
            int y = i < INPUT_END ? 49 + 18 * (i / 9) : 94;
            addSlot(new Slot(storage, i, x, y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return lane < INPUT_END && (desk == null || storage.canPlaceItem(lane, stack));
                }
            });
        }
        for (int i = 0; i < 36; i++)
            addSlot(new Slot(inv, (i + 9) % 36, 128 + 18 * (i % 9), i < 27 ? 200 + 18 * (i / 9) : 258));
        data = desk == null ? new SimpleContainerData(DATA) : new ContainerData() {
            @Override public int get(int i) { return metric(i / 2) >>> (16 * (i % 2)) & 0xffff; }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return DATA; }
        };
        addDataSlots(data);
    }
    private int metric(int i) {
        if (i >= ORDERS) {
            var order = desk.order((i - ORDERS) / 5);
            if (order == null) return 0;
            return switch ((i - ORDERS) % 5) {
                case 0 -> order.serial();
                case 1 -> order.part().ordinal();
                case 2 -> order.total();
                case 3 -> order.delivered();
                default -> order.automatic() ? 1 : 0;
            };
        }
        if (i >= METRICS) return desk.balance(i - METRICS);
        return switch (i) {
            case 0 -> desk.energy();
            case 1 -> desk.state().ordinal();
            case 2 -> desk.queued();
            case 3 -> Item.getId(desk.hint());
            case 4 -> desk.deficit();
            case 5 -> desk.progress();
            case 6 -> desk.steps();
            case 7 -> desk.quote();
            case 8 -> desk.delivered();
            case 9 -> desk.operations();
            case 10 -> desk.exporting() ? 1 : 0;
            case 11 -> desk.paused() ? 1 : 0;
            case 12 -> desk.stations();
            case 13 -> desk.cables();
            case 14 -> desk.devices();
            case 15 -> desk.archive();
            case 16 -> desk.keep();
            case 17 -> desk.threshold();
            case 18 -> desk.occupied() ? 1 : 0;
            case 19 -> desk.activeSerial();
            case 20 -> desk.banks();
            case 21 -> desk.dispatchCost();
            default -> 0;
        };
    }
    private int read(int n) { return data.get(2 * n) & 0xffff | data.get(2 * n + 1) << 16; }
    public int fee() { return read(21); }
    public int energy() { return read(0); }
    public StateCode state() { return StateCode.values()[read(1)]; }
    public int queued() { return read(2); }
    public Item hint() { return Item.byId(read(3)); }
    public int deficit() { return read(4); }
    public int progress() { return read(5); }
    public int steps() { return read(6); }
    public int quote() { return read(7); }
    public int delivered() { return read(8); }
    public int operations() { return read(9); }
    public boolean exporting() { return read(10) != 0; }
    public boolean paused() { return read(11) != 0; }
    public int stations() { return read(12); }
    public int cables() { return read(13); }
    public int devices() { return read(14); }
    public int archive() { return read(15); }
    public int keep() { return read(16); }
    public int threshold() { return read(17); }
    public boolean occupied() { return read(18) != 0; }
    public int active() { return read(19); }
    public int banks() { return read(20); }
    public int balance(int i) { return read(METRICS + i); }
    public Order row(int i) {
        int at = ORDERS + i * 5;
        return i < 0 || i >= queued() ? null : new Order(read(at), RequestPart.ALL.get(read(at + 1)),
                read(at + 2), read(at + 3), read(at + 4) != 0);
    }

    @Override public boolean stillValid(Player player) {
        return viewer == player && canUseMachine(player, desk)
                && (player.level().isClientSide() || player instanceof ServerPlayer operator && desk.canUse(operator));
    }
    public static int command(int base, int selection, int qty) { return base + selection * AMOUNTS.size() + qty; }
    // Identify the displayed order, never just a row that can change before the click arrives.
    public static int rowAction(Order order, boolean cancel) {
        return ROW_ACTION + ((order.serial() & 0x1fff_ffff) << 1) + (cancel ? 1 : 0);
    }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)) return false;
        if (id == OPEN_CODEX) return super.clickMenuButton(player, id);
        if (id == FACTORY && getCarried().isEmpty()) {
            ((ServerPlayer) player).openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (index, inv, user) -> new FactoryMenu(index, inv, position),
                    br.com.quantumindustries.orders.FactoryReport.tr("title")), position);
            return true;
        }
        int size = RequestPart.ALL.size() * AMOUNTS.size();
        if (id >= ORDER && id < ORDER + size || id >= KEEP && id < KEEP + size) {
            int slot = id >= KEEP ? id - KEEP : id - ORDER;
            var item = RequestPart.ALL.get(slot / AMOUNTS.size());
            int n = AMOUNTS.get(slot % AMOUNTS.size());
            if (id < KEEP) return desk.request(item, n);
            desk.replenish(item, n);
            return true;
        }
        if (id >= ROW_ACTION) {
            boolean cancel = (id & 1) != 0;
            for (int i = 0; i < desk.queued(); i++)
                if (id == rowAction(desk.order(i), cancel)) return cancel ? desk.cancel(i) : desk.prioritize(i);
            return false;
        }
        if (id == FORGET) desk.replenish(null, 0);
        else if (id == PAUSE || id == RESUME) desk.setPaused(id == PAUSE);
        else if (id == OPEN || id == CLOSE) desk.allowExport(id == OPEN);
        else return false;
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stock = slot.getItem();
        var before = stock.copy();
        if (index < SLOT_COUNT) {
            if (!moveItemStackTo(stock, SLOT_COUNT, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!getSlot(0).mayPlace(stock) || !moveItemStackTo(stock, 0, INPUT_END, false)) {
            return moveWithinInventory(player, index);
        }
        if (stock.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stock);
        return before;
    }
}
