package br.com.quantumindustries.menu;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.facility.Facility;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class FacilityMenu extends PortConfigurationMenu {
    public static final int OPTION = 1024;
    private final Facility machine;
    private final Player viewer;

    public FacilityMenu(int id, Inventory inv, BlockPos pos) {
        super(ModMenuTypes.FACILITY_MENU.get(), id, pos);
        viewer = inv.player;
        machine = viewer.level().hasChunkAt(pos) && viewer.level().getBlockEntity(pos) instanceof Facility it ? it : null;
    }
    public Facility machine() { return machine; }
    @Override public boolean stillValid(Player player) {
        return viewer == player && canUseMachine(player, machine)
                && (player.level().isClientSide() || player instanceof ServerPlayer user && machine.canUse(user));
    }
    @Override public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer user) || player.containerMenu != this || !stillValid(player)) return false;
        if (action == OPEN_CODEX) return super.clickMenuButton(player, action);
        if (action >= OPTION) return machine.configure(user, action - OPTION);
        if (action < 0 || action >= Facility.Action.values().length) return false;
        return machine.command(user, Facility.Action.values()[action]);
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
