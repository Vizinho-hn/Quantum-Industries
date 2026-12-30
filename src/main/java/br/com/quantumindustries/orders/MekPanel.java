package br.com.quantumindustries.orders;

import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;

/** Mekanism is optional. Only call its public security, menu and input-slot APIs, never its upgrade counters. */
final class MekPanel {
    private MekPanel() {}

    static boolean allowed(ServerPlayer user, BlockEntity tile) {
        try {
            var api = Class.forName("mekanism.api.security.IBlockSecurityUtils");
            return (boolean)api.getMethod("canAccess", Player.class, Level.class, BlockPos.class, BlockEntity.class)
                    .invoke(api.getField("INSTANCE").get(null), user, user.level(), tile.getBlockPos(), tile);
        } catch (ReflectiveOperationException | LinkageError unavailable) { return false; }
    }

    static boolean open(ServerPlayer user, BlockEntity tile) {
        try {
            tile.getClass().getMethod("openGui", Player.class).invoke(tile, user);
            return true;
        } catch (ReflectiveOperationException | LinkageError unavailable) { return false; }
    }

    static BooleanSupplier insertion(BlockEntity tile, ItemStack one, boolean speed) {
        try {
            var component = tile.getClass().getMethod("getComponent").invoke(tile);
            if (component == null) return null;
            var type = component.getClass();
            var upgrade = Class.forName("mekanism.api.Upgrade");
            var kind = upgrade.getField(speed ? "SPEED" : "ENERGY").get(null);
            if (!(boolean)type.getMethod("supports", upgrade).invoke(component, kind)
                    || (int)type.getMethod("getUpgrades", upgrade).invoke(component, kind)
                    >= (int)upgrade.getMethod("getMax").invoke(kind)) return null;
            var slot = type.getMethod("getUpgradeSlot").invoke(component);
            if (slot == null || !(boolean)slot.getClass().getMethod("isEmpty").invoke(slot)) return null;
            var action = Class.forName("mekanism.api.Action");
            var automation = Class.forName("mekanism.api.AutomationType");
            var manual = automation.getField("MANUAL").get(null);
            var execute = action.getField("EXECUTE").get(null);
            var insert = slot.getClass().getMethod("insertItem", ItemStack.class, action, automation);
            if (!((ItemStack)insert.invoke(slot, one.copy(), action.getField("SIMULATE").get(null), manual)).isEmpty())
                return null;
            return () -> {
                try {
                    return !tile.isRemoved() && ((ItemStack)insert.invoke(slot, one.copy(), execute, manual)).isEmpty();
                } catch (ReflectiveOperationException | LinkageError unavailable) { return false; }
            };
        } catch (ReflectiveOperationException | LinkageError unavailable) { return null; }
    }
}
