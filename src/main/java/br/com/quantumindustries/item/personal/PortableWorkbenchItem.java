package br.com.quantumindustries.item.personal;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class PortableWorkbenchItem extends Item {
    public PortableWorkbenchItem(Properties properties) { super(properties); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            server.openMenu(new SimpleMenuProvider((id, inventory, owner) -> createMenu(id, inventory, hand),
                    Component.translatable(getDescriptionId())));
        }
        return InteractionResult.SUCCESS;
    }

    CraftingMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory, InteractionHand hand) {
        Player owner = inventory.player;
        return new CraftingMenu(id, inventory, ContainerLevelAccess.create(owner.level(), owner.blockPosition())) {
            @Override public boolean stillValid(Player player) {
                return player.getItemInHand(hand).is(PortableWorkbenchItem.this) && player.isAlive();
            }
        };
    }
}
