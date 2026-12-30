package br.com.quantumindustries.menu;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.orders.RemotePanel;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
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

public final class PlantMenu extends PortConfigurationMenu {
    public static final int PAUSE = 123, RESUME = 124;
    private static final int DATA = 7;
    private final Player viewer;
    private final RemotePanel remote;
    private final PlantBlockEntity machine;
    private final ContainerData data;
    public final Station station;

    public PlantMenu(int id, Inventory inventory, BlockPos position, Station station) {
        this(id, inventory, position, station, null);
    }
    public PlantMenu(int id, Inventory inventory, BlockPos position, Station station, RemotePanel remote) {
        super(ModMenuTypes.PLANT_MENU.get(), id, position);
        this.remote = remote;
        this.station = station;
        viewer = inventory.player;
        machine = viewer.level() instanceof ServerLevel server && server.hasChunkAt(position)
                && server.getBlockEntity(position) instanceof PlantBlockEntity unit && unit.station() == station ? unit : null;
        SimpleContainer stock = machine == null ? new SimpleContainer(4) : machine.inventory();
        for (int i = 0; i < 4; i++) {
            int lane = i;
            addSlot(new Slot(stock, lane, i < 2 ? 15 : 272, 49 + i % 2 * 29) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return lane < 2 && (machine == null || machine.accepts(lane, stack));
                }
            });
        }
        for (int i = 0; i < 36; i++)
            addSlot(new Slot(inventory, (i + 9) % 36, 128 + 18 * (i % 9), i < 27 ? 200 + 18 * (i / 9) : 258));

        data = machine == null ? new SimpleContainerData(DATA) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.energy();
                    case 1 -> machine.progress();
                    case 2 -> machine.duration();
                    case 3 -> machine.draw();
                    case 4 -> machine.reason().ordinal();
                    case 5 -> machine.paused() ? 1 : 0;
                    case 6 -> machine.linkedBank() != null ? 1 : 0;
                    default -> 0;
                };
            }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return DATA; }
        };
        addDataSlots(data);
    }

    public int energy() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int duration() { return data.get(2); }
    public int draw() { return data.get(3); }
    public PlantBlockEntity.Reason reason() { return PlantBlockEntity.Reason.values()[data.get(4)]; }
    public boolean paused() { return data.get(5) != 0; }

    public boolean linkedBank() { return data.get(6) != 0; }

    @Override public boolean stillValid(Player player) {
        if (remote != null) return player == viewer && player instanceof ServerPlayer user
                && machine == remote.target() && remote.valid(user);
        return viewer == player && canUseMachine(player, machine)
                && (player.level().isClientSide() || player instanceof ServerPlayer operator && machine.canUse(operator));
    }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (id == OPEN_CODEX) return super.clickMenuButton(player, id);
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)
                || (id != PAUSE && id != RESUME)) return false;
        machine.setPaused(id == PAUSE);
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < 4) {
            if (!moveItemStackTo(stack, 4, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            int destination = -1;
            for (int i = 0; i < 2; i++) {
                var input = getSlot(i);
                if (input.mayPlace(stack) && (!input.hasItem() || ItemStack.isSameItemSameComponents(input.getItem(), stack))) {
                    destination = i;
                    break;
                }
            }
            if (destination < 0) return moveWithinInventory(player, index);
            if (!moveItemStackTo(stack, destination, destination + 1, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
