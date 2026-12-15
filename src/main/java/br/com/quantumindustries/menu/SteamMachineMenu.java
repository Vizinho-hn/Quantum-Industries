package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.SteamHeadBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;

/** Set an explicit height so duplicate requests never toggle the assembly back. */
public abstract class SteamMachineMenu extends PortConfigurationMenu {
    public static final int COMPACT = 123, EXTENDED = 124;

    protected SteamMachineMenu(MenuType<?> type, int id, BlockPos position) {
        super(type, id, position);
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (action != COMPACT && action != EXTENDED) return super.clickMenuButton(player, action);
        if (!(player instanceof ServerPlayer operator) || player.containerMenu != this || !stillValid(player)) return false;
        boolean extend = action == EXTENDED;
        if (SteamHeadBlock.hasHead(operator.level(), position) == extend) return true;
        if (SteamHeadBlock.setExtended(operator.level(), position, operator, extend)) return true;
        operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.wrench.steam.blocked"));
        return false;
    }
}
