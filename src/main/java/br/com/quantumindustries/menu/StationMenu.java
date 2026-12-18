package br.com.quantumindustries.menu;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.relay.ReturnStation;
import br.com.quantumindustries.relay.ReturnStation.Command;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class StationMenu extends PortConfigurationMenu {
    private final ReturnStation station;
    private final Player viewer;

    public StationMenu(int id, Inventory inv, BlockPos pos) {
        super(ModMenuTypes.RETURN_MENU.get(), id, pos);
        viewer = inv.player;
        station = viewer.level().hasChunkAt(pos) && viewer.level().getBlockEntity(pos) instanceof ReturnStation it ? it : null;
    }
    public ReturnStation station() { return station; }
    @Override public boolean stillValid(Player player) {
        return viewer == player && canUseMachine(player, station)
                && (player.level().isClientSide() || player instanceof ServerPlayer user && station.canUse(user));
    }
    @Override public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer user) || player.containerMenu != this || !stillValid(player)) return false;
        if (action == OPEN_CODEX) return super.clickMenuButton(player, action);
        return action >= 0 && action < Command.values().length && station.control(user, Command.values()[action]);
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
