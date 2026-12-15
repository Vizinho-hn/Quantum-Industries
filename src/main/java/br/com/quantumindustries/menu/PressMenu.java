package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.material.FormingMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class PressMenu extends SingleInputMenu<ElectromechanicalPressBlockEntity> {
    private final ContainerData data;

    public PressMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.PRESS_MENU.get(), id, inventory, pos, ModBlocks.ELECTROMECHANICAL_PRESS.get(),
                ElectromechanicalPressBlockEntity.class);
        addInventory(inventory, machine == null ? new SimpleContainer(2) : machine.menuInventory(),
                stack -> !FormingMaterials.pressResult(stack).isEmpty());
        data = machine == null ? new SimpleContainerData(3) : new ContainerData() {
            public int get(int index) {
                return switch (index) {
                    case 0 -> machine.energy();
                    case 1 -> machine.progress();
                    default -> machine.duration();
                };
            }
            public void set(int index, int value) {}
            public int getCount() { return 3; }
        };
        addDataSlots(data);
    }

    @Override protected void inventoryChanged() { machine.menuChanged(); }
    public int energy() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int duration() { return Math.max(1, data.get(2)); }
    @Override public ItemStack result() { return FormingMaterials.pressResult(getSlot(0).getItem()); }
}
