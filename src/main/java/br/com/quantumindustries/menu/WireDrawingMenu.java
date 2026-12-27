package br.com.quantumindustries.menu;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class WireDrawingMenu extends SingleInputMenu<WireDrawingBenchBlockEntity> {
    /** Places of the panel, shared by the slots and the drawing. */
    public static final class Layout {
        public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
        public static final int INPUT_X = 45, INPUT_Y = 41, OUTPUT_X = 127, OUTPUT_Y = 41;
        public static final int PROGRESS_X = 69, PROGRESS_Y = 40, PROGRESS_W = 50, PROGRESS_H = 18;
        public static final int RESULT_X = 34, RESULT_Y = 26, RESULT_W = 120;
        public static final int CRANK_X = 52, CRANK_Y = 65, CRANK_W = 84, CRANK_H = 14;
        public static final int ENERGY_X = 9, ENERGY_Y = 22, ENERGY_W = 11, ENERGY_H = 44;
        public static final int RATE_X = 9, RATE_Y = 69, RATE_W = 40;
        public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
        public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
        public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;

        private Layout() {}
    }

    public static final int CRANK = 123;
    private static final int DATA_COUNT = 5;
    private final ContainerData data;

    public WireDrawingMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.WIRE_DRAWING_MENU.get(), id, inventory, pos,
                ModBlocks.WIRE_DRAWING_BENCH.get(), WireDrawingBenchBlockEntity.class);
        addInventory(inventory, machine == null ? new SimpleContainer(2) : machine.menuInventory(),
                WireDrawingBenchBlockEntity::isDrawableSheet,
                Layout.INPUT_X, Layout.OUTPUT_X, Layout.INPUT_Y, Layout.INVENTORY_X, Layout.INVENTORY_Y, Layout.HOTBAR_Y);
        data = machine == null ? new SimpleContainerData(DATA_COUNT) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.energy();
                    case 1 -> machine.progress();
                    case 2 -> machine.cooldown();
                    case 3 -> hasCrank(inventory.player) ? 1 : 0;
                    case 4 -> machine.getBlockState().getValue(BlockStateProperties.LIT) ? 1 : 0;
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA_COUNT; }
        };
        addDataSlots(data);
    }

    @Override protected void inventoryChanged() { machine.menuChanged(); }
    @Override public ItemStack result() { return WireDrawingBenchBlockEntity.resultForSheet(getSlot(0).getItem()); }
    public int energy() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int cooldown() { return data.get(2); }
    public boolean equipped() { return data.get(3) != 0; }
    public boolean powered() { return data.get(4) != 0; }

    private boolean hasCrank(Player player) {
        if (player.getOffhandItem().is(ModItems.HAND_CRANK.get())) return true;
        for (int i = 2; i < slots.size(); i++) if (getSlot(i).getItem().is(ModItems.HAND_CRANK.get())) return true;
        return false;
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (id != CRANK) return super.clickMenuButton(player, id);
        if (!(player instanceof ServerPlayer) || player.containerMenu != this || !stillValid(player)
                || !hasCrank(player) || !machine.manualStroke()) return false;
        player.level().playSound(null, position, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .35f, 1.35f);
        return true;
    }
}
