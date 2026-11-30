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
        verifyWorkbench(player);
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
