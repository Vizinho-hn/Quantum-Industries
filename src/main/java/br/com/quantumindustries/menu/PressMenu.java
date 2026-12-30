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
    /** Places of the panel, shared by the slots and the drawing. */
    public static final class Layout {
        public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
        public static final int INPUT_X = 45, INPUT_Y = 41, OUTPUT_X = 127, OUTPUT_Y = 41;
        public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
        public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
        public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;
        public static final int PROGRESS_X = 69, PROGRESS_Y = 40, PROGRESS_W = 50, PROGRESS_H = 18;
        public static final int RESULT_X = 34, RESULT_Y = 26, RESULT_W = 120;
        public static final int ENERGY_X = 9, ENERGY_Y = 22, ENERGY_W = 11, ENERGY_H = 44;
        public static final int RATE_X = 9, RATE_Y = 69, RATE_W = 60;

        private Layout() {}
    }

    private final ContainerData data;

    public PressMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.PRESS_MENU.get(), id, inventory, pos, ModBlocks.ELECTROMECHANICAL_PRESS.get(),
                ElectromechanicalPressBlockEntity.class);
        addInventory(inventory, machine == null ? new SimpleContainer(2) : machine.menuInventory(),
                stack -> !FormingMaterials.pressResult(stack).isEmpty(),
                Layout.INPUT_X, Layout.OUTPUT_X, Layout.INPUT_Y, Layout.INVENTORY_X, Layout.INVENTORY_Y, Layout.HOTBAR_Y);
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
