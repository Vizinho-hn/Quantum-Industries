package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class PersonalStorageItem extends Item {
    private static final TagKey<Item> MINERALS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath("quantumindustries", "pouch_minerals"));
    private final boolean mineralsOnly;

    public PersonalStorageItem(Properties properties, boolean mineralsOnly) {
        super(properties);
        this.mineralsOnly = mineralsOnly;
    }

    private static int capacity(ItemStack item, boolean mineralsOnly) {
        return mineralsOnly ? 9 : property(item, "expanded") ? 27 : 18;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                          Consumer<Component> output, TooltipFlag flag) {
        long used = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .nonEmptyItemCopyStream().count();
        output.accept(Component.translatable("message.quantumindustries.personal.storage_capacity",
                used, capacity(stack, mineralsOnly)));
        if (mineralsOnly) output.accept(Component.translatable("message.quantumindustries.personal."
                + (property(stack, "collect") ? "collect_on" : "collect_off")));
    }

    @Override public boolean canFitInsideContainerItems() { return false; }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (mineralsOnly) {
                boolean collect = !property(stack, "collect");
                setProperty(stack, "collect", collect);
                notice(server, collect ? "collect_on" : "collect_off");
                return InteractionResult.SUCCESS;
            }
            ItemStack module = player.getOffhandItem();
            if (module.is(ModItems.BACKPACK_EXPANSION.get()) && !property(stack, "expanded")) {
                setProperty(stack, "expanded", true);
                module.consume(1, player);
                notice(server, "expanded");
                return InteractionResult.SUCCESS;
            }
        }
        Storage storage = new Storage(stack, mineralsOnly);
        server.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                new StorageMenu(id, inventory, storage, inventory.getSelectedSlot()),
                Component.translatable(getDescriptionId())));
        return InteractionResult.SUCCESS;
    }

    private static boolean property(ItemStack stack, String key) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(key, false);
    }

    private static void setProperty(ItemStack stack, String key, boolean value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putBoolean(key, value));
    }

    private static void notice(ServerPlayer player, String suffix) {
        player.sendOverlayMessage(Component.translatable("message.quantumindustries.personal." + suffix));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pickUp(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || event.canPickup() == TriState.FALSE) return;
        var entity = event.getItemEntity();
        ItemStack incoming = entity.getItem();
        if (!incoming.is(MINERALS) || entity.hasPickUpDelay() || entity.getTarget() != null && !entity.getTarget().equals(player.getUUID()) || player.containerMenu instanceof StorageMenu) return;
        for (int index = 0; index < player.getInventory().getContainerSize(); index++) {
            ItemStack pouch = player.getInventory().getItem(index);
            if (!pouch.is(ModItems.ORE_POUCH.get()) || !property(pouch, "collect")) continue;
            incoming = new Storage(pouch, true).addItem(incoming);
            if (incoming.isEmpty()) {
                player.take(entity, entity.getItem().getCount());
                entity.discard();
                event.setCanPickup(TriState.FALSE);
                return;
            }
        }
        if (incoming.getCount() != entity.getItem().getCount()) entity.setItem(incoming);
    }

    static final class Storage extends SimpleContainer {
        private final ItemStack owner;
        private final boolean mineralsOnly;
        private boolean loading = true;

        Storage(ItemStack owner, boolean mineralsOnly) {
            super(capacity(owner, mineralsOnly));
            this.owner = owner;
            this.mineralsOnly = mineralsOnly;
            var saved = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
            owner.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(saved);
            for (int slot = 0; slot < saved.size(); slot++) setItem(slot, saved.get(slot));
            loading = false;
        }

        boolean accepts(ItemStack item) {
            return item.getItem().canFitInsideContainerItems() && !item.has(DataComponents.CONTAINER)
                    && !item.has(DataComponents.BUNDLE_CONTENTS) && (!mineralsOnly || item.is(MINERALS));
        }

        @Override public void setChanged() {
            super.setChanged();
            if (loading) return;
            var contents = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
            for (int slot = 0; slot < contents.size(); slot++) contents.set(slot, getItem(slot));
            owner.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        }
    }

    private static final class StorageMenu extends ChestMenu {
        private final Storage storage;
        private final int boundSlot;

        StorageMenu(int id, Inventory inventory, Storage storage, int boundSlot) {
            super(switch (storage.getContainerSize()) {
                case 9 -> MenuType.GENERIC_9x1;
                case 18 -> MenuType.GENERIC_9x2;
                default -> MenuType.GENERIC_9x3;
            }, id, inventory, storage, storage.getContainerSize() / 9);
            this.storage = storage;
            this.boundSlot = boundSlot;
        }

        @Override protected Slot addSlot(Slot slot) {
            if (slot.container instanceof Storage storage) {
                return super.addSlot(new Slot(storage, slot.getContainerSlot(), slot.x, slot.y) {
                    @Override public boolean mayPlace(ItemStack stack) { return storage.accepts(stack); }
                });
            }
            return super.addSlot(slot);
        }

        @Override public boolean stillValid(Player player) {
            return player.isAlive() && player.getInventory().getItem(boundSlot) == storage.owner;
        }

        @Override public void clicked(int slot, int button, ContainerInput type, Player player) {
            if (!stillValid(player) || type == ContainerInput.SWAP && button == boundSlot
                    || slot >= 0 && slot < slots.size() && getSlot(slot).getItem() == storage.owner) return;
            super.clicked(slot, button, type, player);
        }

        @Override public ItemStack quickMoveStack(Player player, int slot) {
            if (getSlot(slot).getItem() == storage.owner) return ItemStack.EMPTY;
            return super.quickMoveStack(player, slot);
        }
    }
}
