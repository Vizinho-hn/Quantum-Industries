package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.core.ModMenuTypes;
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

/** Both stations have fixed connections. Only the vat exposes item slots. */
public final class BiofuelMenu extends PortConfigurationMenu {
    public static final int PAUSE = 123, RESUME = 124;
    private static final int COUNT = 7;
    private final BiofuelMachineBlockEntity machine;
    private final Player viewer;
    private final ContainerData data;
    public final boolean generator;

    public BiofuelMenu(int id, Inventory inv, BlockPos pos, boolean generator) {
        super(ModMenuTypes.BIOFUEL_MENU.get(), id, pos);
        this.generator = generator;
        viewer = inv.player;
        machine = viewer.level() instanceof ServerLevel level && level.hasChunkAt(pos)
                && level.getBlockEntity(pos) instanceof BiofuelMachineBlockEntity unit
                && unit.generator() == generator ? unit : null;
        if (!generator) {
            var storage = machine == null ? new SimpleContainer(2) : machine.menuInventory();
            for (int i = 0; i < 2; i++) {
                boolean input = i == 0;
                addSlot(new Slot(storage, i, input ? 16 : 276, 63) {
                    @Override public boolean isActive() { return !showingFaces; }
                    @Override public boolean mayPlace(ItemStack stack) {
                        return input && BiofuelMachineBlockEntity.acceptsBiomass(stack);
                    }
                    @Override public void setChanged() {
                        super.setChanged();
                        if (machine != null) machine.inventoryChanged();
                    }
                });
            }
        }
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inv, (i + 9) % 36, 128 + i % 9 * 18, i < 27 ? 200 + i / 9 * 18 : 258));
        }
        data = machine == null ? new SimpleContainerData(COUNT) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.waterAmount();
                    case 1 -> machine.storedFluid();
                    case 2 -> machine.progress();
                    case 3 -> machine.energy();
                    case 4 -> machine.working() ? 1 : 0;
                    case 5 -> machine.paused() ? 1 : 0;
                    case 6 -> machine.sentToNetwork();
                    default -> 0;
                };
            }
            @Override public int getCount() { return COUNT; }
            @Override public void set(int index, int value) {}
        };
        addDataSlots(data);
    }

    public int water() { return data.get(0); }
    public int fuel() { return data.get(1); }
    public int progress() { return data.get(2); }
    public int energy() { return data.get(3); }
    public boolean working() { return data.get(4) != 0; }
    public boolean paused() { return data.get(5) != 0; }
    public int sentToNetwork() { return data.get(6); }

    @Override public boolean stillValid(Player player) {
        return player == viewer && canUseMachine(player, machine)
                && (player.level().isClientSide() || generator == machine.generator());
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (action != PAUSE && action != RESUME) return super.clickMenuButton(player, action);
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)) return false;
        machine.setPaused(action == PAUSE);
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        if (showingFaces) return moveWithinInventory(player, index);
        Slot slot = getSlot(index);
        ItemStack stack = slot.getItem();
        if (!slot.isActive() || stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        int firstPlayer = generator ? 0 : 2;
        if (index < firstPlayer) {
            if (!moveItemStackTo(stack, firstPlayer, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!generator && getSlot(0).isActive() && getSlot(0).mayPlace(stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (index < firstPlayer + 27) {
            if (!moveItemStackTo(stack, firstPlayer + 27, slots.size(), false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, firstPlayer, firstPlayer + 27, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }
}
