package br.com.quantumindustries.menu;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.orders.RemotePanel;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.matter.AtomicBank.*;

public final class BankMenu extends PortConfigurationMenu {
    public static final int ONE = 90, EIGHT = 96, PACK = 102, CANCEL = 103, PAUSE = 104, RESUME = 105;
    private static final int STOCK = 12;
    private final Player viewer;
    private final RemotePanel remote;
    private final AtomicBank bank;
    private final ContainerData data;

    public BankMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, pos, null);
    }
    public BankMenu(int id, Inventory inv, BlockPos pos, RemotePanel remote) {
        super(ModMenuTypes.BANK_MENU.get(), id, pos);
        this.remote = remote;
        viewer = inv.player;
        bank = viewer.level() instanceof ServerLevel server && server.hasChunkAt(pos)
                && server.getBlockEntity(pos) instanceof AtomicBank candidate ? candidate : null;
        var storage = bank == null ? new SimpleContainer(SLOTS) : bank.inventory();
        for (int i = 0; i < SLOTS; i++) {
            int lane = i;
            boolean archive = i >= CARDS && i < PRODUCT;
            int x = archive ? cardX(lane - CARDS) : 78 + 21 * (i % 2);
            int y = archive ? cardY(lane - CARDS) : i < CARDS ? 194 : 216;
            addSlot(new Slot(storage, i, x, y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    if (lane >= PRODUCT) return false;
                    if (bank != null) return bank.accepts(lane, stack);
                    return !archive || MatterMaterial.ARCHIVE.get(lane - CARDS).permits(stack);
                }
            });
        }
        for (int i = 0; i < 36; i++)
            addSlot(new Slot(inv, (i + 9) % 36, 128 + 18 * (i % 9), i < 27 ? 200 + 18 * (i / 9) : 258));
        int size = STOCK + ElementStock.SYMBOLS.size();
        data = bank == null ? new SimpleContainerData(size) : new ContainerData() {
            @Override public int get(int i) {
                return switch (i) {
                    case 0 -> bank.energy();
                    case 1 -> bank.progress();
                    case 2 -> bank.duration();
                    case 3 -> bank.draw();
                    case 4 -> bank.reason().ordinal();
                    case 5 -> bank.paused() ? 1 : 0;
                    case 6 -> bank.pending();
                    case 7 -> bank.target().ordinal();
                    case 8 -> bank.working() == null ? -1 : bank.working().ordinal();
                    case 9 -> bank.layout() | (bank.analyzer() != null ? 4 : 0);
                    case 10 -> bank.assembling() ? 1 : 0;
                    case 11 -> bank.formula().isEmpty() ? 0 : net.minecraft.world.item.Item.getId(bank.formula().getItem());
                    default -> bank.balance(i - STOCK);
                };
            }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return size; }
        };
        addDataSlots(data);
    }
    public static int cardX(int index) { return 329 + 26 * (index % 3); }
    public static int cardY(int index) { return 46 + 40 * (index / 3); }
    public int energy() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int duration() { return data.get(2); }
    public int draw() { return data.get(3); }
    public AtomicBank.Reason reason() { return AtomicBank.Reason.values()[data.get(4)]; }
    public boolean paused() { return data.get(5) != 0; }
    public int pending() { return data.get(6); }
    public int target() { return data.get(7); }
    public int working() { return data.get(8); }
    public int layout() { return data.get(9); }
    public boolean assembling() { return data.get(10) != 0; }
    /** The item handled outside the six cards, or air. */
    public ItemStack formula() { return new ItemStack(net.minecraft.world.item.Item.byId(data.get(11) & 0xffff)); }
    public int balance(int i) { return data.get(STOCK + i); }

    @Override public boolean stillValid(Player player) {
        if (remote != null) return player == viewer && player instanceof ServerPlayer user
                && bank == remote.target() && remote.valid(user);
        return viewer == player && canUseMachine(player, bank)
                && (player.level().isClientSide() || player instanceof ServerPlayer user && bank.canUse(user));
    }
    @Override public boolean clickMenuButton(Player player, int action) {
        if (action == OPEN_CODEX) return super.clickMenuButton(player, action);
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)) return false;
        if (action >= ONE && action < PACK)
            return bank.request(MatterMaterial.ARCHIVE.get((action - ONE) % 6), action < EIGHT ? 1 : 8);
        if (action == PACK) return bank.pack();
        if (action == CANCEL) bank.cancel();
        else if (action == PAUSE || action == RESUME) bank.setPaused(action == PAUSE);
        else return false;
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            int target = -1;
            for (int i = 0; i < PRODUCT; i++) {
                var input = getSlot(i);
                if (input.mayPlace(stack) && (!input.hasItem() || ItemStack.isSameItemSameComponents(input.getItem(), stack))) {
                    target = i;
                    break;
                }
            }
            if (target < 0) return moveWithinInventory(player, index);
            if (!moveItemStackTo(stack, target, target + 1, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
