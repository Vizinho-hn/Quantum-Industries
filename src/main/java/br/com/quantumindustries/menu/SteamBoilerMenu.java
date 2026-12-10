package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SteamBoilerMenu extends PortConfigurationMenu {
    private static final int FUEL_SLOT = 0;
    private static final int PLAYER_START = 1;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final SteamBoilerBlockEntity boiler;

    public SteamBoilerMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.STEAM_BOILER_MENU.get(), id, pos);
        var level = inventory.player.level();
        access = ContainerLevelAccess.create(level, pos);
        var machine = !level.isClientSide() && level.getBlockEntity(pos) instanceof SteamBoilerBlockEntity b
                ? b : null;
        boiler = machine;
        var fuel = machine == null ? new SimpleContainer(1) : machine.fuelContainer();
        addSlot(new Slot(fuel, FUEL_SLOT, 356, 47) {
            @Override public boolean isActive() { return !showingFaces; }
            @Override public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.COAL)
                        || stack.is(Items.CHARCOAL);
            }
        });
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inventory, (i + 9) % 36, 128 + i % 9 * 18,
                    i < 27 ? 200 + i / 9 * 18 : 258));
        }
        data = machine == null ? new SimpleContainerData(6) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.storedFluid();
                    case 1 -> machine.steam();
                    case 2 -> machine.fuelCount();
                    case 3 -> machine.burnTicks();
                    case 4 -> machine.statusState().ordinal();
                    case 5 -> machine.outletPressureKpa();
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return 6; }
        };
        addDataSlots(data);
    }

    public int value(int index) { return data.get(index); }

    @Override public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.STEAM_BOILER.get());
    }

    @Override public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size() || !stillValid(player)) return ItemStack.EMPTY;
        Slot slot = getSlot(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        boolean moved;
        if (slotIndex == FUEL_SLOT) {
            moved = moveItemStackTo(stack, PLAYER_START, slots.size(), true);
        } else if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
            moved = moveItemStackTo(stack, FUEL_SLOT, FUEL_SLOT + 1, false);
        } else {
            return ItemStack.EMPTY;
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
