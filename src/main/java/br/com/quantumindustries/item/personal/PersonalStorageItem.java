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
    private enum MineralFilter {
        ALL, ORES, GEMS, PROCESSED;

        private static final TagKey<Item> RAW = common("raw_materials");
        private static final TagKey<Item> ORE = common("ores");
        private static final TagKey<Item> GEM = common("gems");
        private static final TagKey<Item> DUST = common("dusts");
        private static final TagKey<Item> NUGGET = common("nuggets");

        private static TagKey<Item> common(String path) {
            return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
        }

        static MineralFilter of(ItemStack stack) {
            var value = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("mineral_filter", 0);
            return values()[Math.clamp(value, 0, values().length - 1)];
        }

        static MineralFilter forSample(ItemStack sample) {
            if (ORES.accepts(sample)) return ORES;
            if (GEMS.accepts(sample)) return GEMS;
            if (PROCESSED.accepts(sample)) return PROCESSED;
            return ALL;
        }

        boolean accepts(ItemStack stack) {
            return switch (this) {
                case ALL -> true;
                case ORES -> stack.is(RAW) || stack.is(ORE);
                case GEMS -> stack.is(GEM);
                case PROCESSED -> stack.is(DUST) || stack.is(NUGGET);
            };
        }

        Component label() {
            return Component.translatable("message.quantumindustries.personal.filter." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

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
        if (mineralsOnly) {
            output.accept(Component.translatable("message.quantumindustries.personal."
                    + (property(stack, "collect") ? "collect_on" : "collect_off")));
            output.accept(MineralFilter.of(stack).label());
        }
    }

    @Override public boolean canFitInsideContainerItems() { return false; }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (mineralsOnly) {
                var sample = player.getOffhandItem();
                if (sample.is(MINERALS)) {
                    MineralFilter filter = MineralFilter.forSample(sample);
                    if (filter == MineralFilter.of(stack)) filter = MineralFilter.ALL;
                    int ordinal = filter.ordinal();
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putInt("mineral_filter", ordinal));
                    server.sendOverlayMessage(filter.label());
                    return InteractionResult.SUCCESS;
                }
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
            if (module.isEmpty() && property(stack, "expanded")) {
                removeExpansion(server, stack);
                return InteractionResult.SUCCESS;
            }
        }
        open(server, stack, server.getInventory().getSelectedSlot(), mineralsOnly);
        return InteractionResult.SUCCESS;
    }

    public static void openEquipped(ServerPlayer player) {
        var stack = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        if (stack.is(ModItems.MODULAR_BACKPACK.get()) && player.containerMenu == player.inventoryMenu) {
            open(player, stack, -1, false);
        }
    }

    private static void open(ServerPlayer player, ItemStack stack, int boundSlot, boolean mineralsOnly) {
        if (!player.isAlive() || player.isSpectator()) return;
        Storage storage = new Storage(stack, mineralsOnly);
        player.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                new StorageMenu(id, inventory, storage, boundSlot), stack.getHoverName()));
    }

    static boolean removeExpansion(ServerPlayer player, ItemStack backpack) {
        if (!backpack.is(ModItems.MODULAR_BACKPACK.get()) || !property(backpack, "expanded")) return false;
        var contents = NonNullList.withSize(27, ItemStack.EMPTY);
        backpack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(contents);
        for (int slot = 18; slot < 27; slot++) {
            if (!contents.get(slot).isEmpty()) {
                notice(player, "expansion_occupied");
                return false;
            }
        }
        var module = new ItemStack(ModItems.BACKPACK_EXPANSION.get());
        if (!player.getInventory().add(module)) {
            notice(player, "expansion_inventory_full");
            return false;
        }
        setProperty(backpack, "expanded", false);
        notice(player, "expansion_removed");
        return true;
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
            if (!pouch.is(ModItems.ORE_POUCH.get()) || !property(pouch, "collect")
                    || !MineralFilter.of(pouch).accepts(incoming)) continue;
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
            ItemStack active = boundSlot < 0 ? player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)
                    : player.getInventory().getItem(boundSlot);
            return player.isAlive() && active == storage.owner;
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
