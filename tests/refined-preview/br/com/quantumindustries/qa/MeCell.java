package br.com.quantumindustries.qa;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A second, independent network beside Refined Storage. Loaded only when AE2 is installed. */
final class MeCell {
    private static final BlockPos PORT = ChamberRig.REAR.west(), DRIVE = PORT.west();
    private MeCell() {}
    static void build(ServerLevel level) {
        place(level, PORT, "interface");
        place(level, DRIVE, "drive");
        // The drive faces north and does not connect through its front.
        place(level, DRIVE.above(), "creative_energy_cell");
        ((DriveBlockEntity) level.getBlockEntity(DRIVE)).getInternalInventory().setItemDirect(0, new ItemStack(
                BuiltInRegistries.ITEM.getValue(Identifier.parse("ae2:item_storage_cell_1k"))));
    }
    private static void place(ServerLevel level, BlockPos pos, String name) {
        FactoryScene.place(level, pos, BuiltInRegistries.BLOCK.getValue(Identifier.parse("ae2:" + name)));
    }
    private static MEStorage storage(ServerLevel level) {
        return GridHelper.getNodeHost(level, PORT).getGridNode(Direction.EAST).getGrid().getStorageService().getInventory();
    }
    static void put(ServerPlayer player, Item item, int count) {
        if (storage(player.level()).insert(AEItemKey.of(item), count, Actionable.MODULATE, IActionSource.ofPlayer(player)) != count)
            throw new AssertionError("ME cell refused " + item);
    }
    static long count(ServerLevel level, Item item) { return storage(level).getAvailableStacks().get(AEItemKey.of(item)); }
}
