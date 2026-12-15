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
    public static final int CRANK = 123;
    private static final int DATA_COUNT = 5;
    private final ContainerData data;

    public WireDrawingMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.WIRE_DRAWING_MENU.get(), id, inventory, pos,
                ModBlocks.WIRE_DRAWING_BENCH.get(), WireDrawingBenchBlockEntity.class);
        addInventory(inventory, machine == null ? new SimpleContainer(2) : machine.menuInventory(),
                WireDrawingBenchBlockEntity::isDrawableSheet);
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
