package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

public final class StorageVerification {
    private StorageVerification() {}

    public static void verify(ServerLevel level) {
        var pouch = new ItemStack(ModItems.ORE_POUCH.get());
        var pack = new ItemStack(ModItems.MODULAR_BACKPACK.get());
        var ores = new PersonalStorageItem.Storage(pouch, true);
        check(ores.getContainerSize() == 9 && ores.accepts(new ItemStack(Items.RAW_IRON)), "mineral tag and capacity");
        check(!ores.accepts(new ItemStack(Items.DIRT)), "pouch rejects ordinary blocks");
        var storage = new PersonalStorageItem.Storage(pack, false);
        check(!storage.accepts(pouch) && !storage.accepts(pack) && !storage.accepts(new ItemStack(Items.BUNDLE)),
                "prevents recursively storing containers");
        check(storage.addItem(new ItemStack(Items.OAK_PLANKS, 42)).isEmpty(), "pack accepts general items");
        CustomData.update(DataComponents.CUSTOM_DATA, pack, data -> data.putBoolean("expanded", true));
        var expanded = new PersonalStorageItem.Storage(pack.copy(), false);
        check(expanded.getContainerSize() == 27 && expanded.getItem(0).getCount() == 42,
                "component copy retains contents and expansion");
        expanded.removeItem(0, 9);
        check(new PersonalStorageItem.Storage(pack, false).getItem(0).getCount() == 42, "reload does not alias inventories");
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PersonalStorageQA"));
        player.getInventory().setItem(0, pouch);
        CustomData.update(DataComponents.CUSTOM_DATA, pouch, data -> data.putBoolean("collect", true));
        var item = new ItemEntity(level, 8, 128, 8, new ItemStack(Items.RAW_IRON, 12));
        item.setNoPickUpDelay();
        item.setTarget(UUID.randomUUID());
        PersonalStorageItem.pickUp(new ItemEntityPickupEvent.Pre(player, item));
        check(!item.isRemoved(), "does not take another player's pickup");
        item.setTarget(null);
        PersonalStorageItem.pickUp(new ItemEntityPickupEvent.Pre(player, item));
        check(item.isRemoved() && new PersonalStorageItem.Storage(pouch, true).getItem(0).getCount() == 12,
                "mineral pickup is transferred once to persistent storage");
        verifyExpansionRemoval(player, pack);
        verifyDrumTransfer(level);
        verifyWorkbench(player);
    }

    private static void verifyExpansionRemoval(FakePlayer player, ItemStack pack) {
        var storage = new PersonalStorageItem.Storage(pack, false);
        storage.setItem(18, new ItemStack(Items.STICK));
        check(!PersonalStorageItem.removeExpansion(player, pack), "occupied expansion cannot be removed");
        check(new PersonalStorageItem.Storage(pack, false).getItem(18).is(Items.STICK), "blocked removal preserves contents");
        storage.removeItem(18, 1);
        int before = player.getInventory().countItem(ModItems.BACKPACK_EXPANSION.get());
        check(PersonalStorageItem.removeExpansion(player, pack), "empty expansion is removable");
        check(!PersonalStorageItem.removeExpansion(player, pack), "cannot recover the same module twice");
        check(player.getInventory().countItem(ModItems.BACKPACK_EXPANSION.get()) == before + 1,
                "exactly one module is returned");
        var shrunk = new PersonalStorageItem.Storage(pack, false);
        check(shrunk.getContainerSize() == 18 && shrunk.getItem(0).getCount() == 42, "base storage survives removal");
    }

    private static void verifyDrumTransfer(ServerLevel level) {
        var pos = new net.minecraft.core.BlockPos(3, 128, 3);
        var block = br.com.quantumindustries.core.ModBlocks.MAINSPRING_DRUM.get();
        level.setBlock(pos, block.defaultBlockState(), 3);
        var drum = (br.com.quantumindustries.block.entity.MainspringDrumBlockEntity) level.getBlockEntity(pos);
        var pickaxe = new ItemStack(ModItems.IMPACT_PICKAXE.get());
        check(drum.chargePortableSpring(pickaxe) == 0, "empty and unlocked drum cannot charge");
        var saved = new net.minecraft.nbt.CompoundTag();
        saved.putString("spring_mode", "LOCKED");
        saved.putDouble("spring_tension", .5);
        drum.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved));
        double energy = drum.elasticEnergyJoules();
        int added = drum.chargePortableSpring(pickaxe);
        check(added == ImpactPickaxeItem.CAPACITY && ImpactPickaxeItem.charge(pickaxe) == added,
                "charged drum refills a portable spring");
        check(Math.abs(energy - drum.elasticEnergyJoules() - added * 3) < .000001, "drum debits real stored work");
        check(drum.chargePortableSpring(pickaxe) == 0, "full portable spring takes no more work");
        level.removeBlock(pos, false);
    }

    private static void verifyWorkbench(FakePlayer player) {
        var workbench = (PortableWorkbenchItem) ModItems.PORTABLE_WORKBENCH.get();
        player.getInventory().setItem(0, new ItemStack(workbench));
        var menu = workbench.createMenu(1, player.getInventory(), net.minecraft.world.InteractionHand.MAIN_HAND);
        player.containerMenu = menu;
        var slots = menu.getInputGridSlots();
        check(slots.size() == 9 && menu.stillValid(player), "portable 3x3 menu is available without unlocking research");
        for (int index : new int[]{0, 1, 3, 4}) slots.get(index).set(new ItemStack(Items.OAK_PLANKS));
        menu.slotsChanged(slots.getFirst().container);
        check(menu.getResultSlot().getItem().is(Items.CRAFTING_TABLE), "server computes real recipe result");
        menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        check(menu.getCarried().is(Items.CRAFTING_TABLE), "survival player can take native result");
        slots.getFirst().set(new ItemStack(Items.OAK_PLANKS, 5));
        menu.removed(player);
        player.containerMenu = player.inventoryMenu;
        check(player.getInventory().countItem(Items.OAK_PLANKS) == 5, "unused materials are returned on close");

    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
