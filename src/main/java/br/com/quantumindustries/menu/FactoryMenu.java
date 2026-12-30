package br.com.quantumindustries.menu;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.facility.SuitTerminal;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactorySurvey;
import br.com.quantumindustries.orders.QuantumComputer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

/** This menu has no movable slots and accepts no client-supplied target position. */
public final class FactoryMenu extends PortConfigurationMenu {
    public static final int BACK = 1;
    private final Player viewer;
    private final QuantumComputer desk;
    private FactoryReport report;
    private long next;

    public FactoryMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, pos, inv.player.level() instanceof ServerLevel world && world.hasChunkAt(pos)
                && world.getBlockEntity(pos) instanceof QuantumComputer computer ? computer : null);
    }
    FactoryMenu(int id, Inventory inv, QuantumComputer desk) { this(id, inv, desk.getBlockPos(), desk); }
    private FactoryMenu(int id, Inventory inv, BlockPos pos, QuantumComputer desk) {
        super(ModMenuTypes.FACTORY_MENU.get(), id, pos);
        viewer = inv.player;
        this.desk = desk;
    }
    @Override public boolean stillValid(Player player) {
        return viewer == player && (player.level().isClientSide() || desk != null
                && player instanceof ServerPlayer user && (canUseMachine(player, desk) && desk.canUse(user)
                || SuitTerminal.allows(user, desk)));
    }
    @Override protected Block machineBlock(Player player) { return desk.getBlockState().getBlock(); }
    public FactoryReport report() { return report; }
    public void accept(FactoryReport update) {
        if (viewer.level().isClientSide() && update.menuId() == containerId && position.equals(update.origin()))
            report = update;
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer user) || user.containerMenu != this || !stillValid(viewer)) return;
        var now = user.level().getGameTime();
        if (now < next) return;
        next = now + 10;
        var fresh = FactorySurvey.read(containerId, user, desk);
        if (fresh != null && !fresh.equals(report)) {
            report = fresh;
            PacketDistributor.sendToPlayer(user, fresh);
        }
    }
    @Override public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer user) || player.containerMenu != this || !stillValid(player)) return false;
        if (action == OPEN_CODEX) return super.clickMenuButton(player, action);
        if (action != BACK || !getCarried().isEmpty()) return false;
        user.openMenu(new SimpleMenuProvider((id, inv, operator) -> new ComputerMenu(id, inv, desk),
                desk.statusTitle()), position);
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
