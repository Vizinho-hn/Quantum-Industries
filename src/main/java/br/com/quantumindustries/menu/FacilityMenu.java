package br.com.quantumindustries.menu;

import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.orders.RemotePanel;
import br.com.quantumindustries.facility.ConstructionDock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.OperatingCurve;
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.SuitMind;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class FacilityMenu extends PortConfigurationMenu {
    public static final int DOWN = 121, UP = 122, OPTION = 1024;
    private final Facility machine;
    private final Player viewer;
    private final RemotePanel remote;
    private int device;
    // One count per material in blueprint order, with the current tier in slot zero.
    private final SimpleContainerData stock = new SimpleContainerData(ConstructionDock.SIZE + 1);
    private final int[] learned = new int[4];

    public FacilityMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, pos, null);
    }
    private final DataSlot distant = DataSlot.standalone();
    public boolean remote() { return distant.get() != 0; }

    public FacilityMenu(int id, Inventory inv, BlockPos pos, RemotePanel remote) {
        super(ModMenuTypes.FACILITY_MENU.get(), id, pos);
        this.remote = remote;
        distant.set(remote == null ? 0 : 1);
        addDataSlot(distant);
        addDataSlots(stock);
        viewer = inv.player;
        machine = viewer.level().hasChunkAt(pos) && viewer.level().getBlockEntity(pos) instanceof Facility it ? it : null;
        if (machine instanceof ReconstructionChamber chamber) addDataSlot(new DataSlot() {
            @Override public int get() {
                if (!(viewer instanceof ServerPlayer user)) return device;
                var stack = PhaseDrive.select(user);
                return PhaseDrive.charge(stack) | (switch (PhaseDrive.capacity(stack)) {
                    case PhaseDrive.SUIT -> 512;
                    case PhaseDrive.BRACER -> 256;
                    default -> 0;
                }) | (chamber.wearsLinkedSuit(user) ? 1024 : 0);
            }
            @Override public void set(int value) { device = value; }
        });
        if (machine instanceof ReconstructionChamber) for (int j = 0; j < learned.length; j++) {
            int index = j;
            addDataSlot(new DataSlot() {
                @Override public int get() {
                    if (!(viewer instanceof ServerPlayer user)) return learned[index];
                    var p = SuitMind.read(user);
                    return index < 3 ? p.counts().get(index) : (p.trained() ? 8 : 0) | (p.prediction() + 1);
                }
                @Override public void set(int value) { learned[index] = value; }
            });
        }
    }
    public boolean docked() { return !remote() && machine != null && stock.get(0) == machine.tier() + 1; }
    public int stocked(int index) {
        return docked() && index >= 0 && index < ConstructionDock.SIZE ? stock.get(index + 1) : 0;
    }
    @Override public void broadcastChanges() {
        if (remote == null && viewer instanceof ServerPlayer user && machine != null) {
            var bay = machine.canUse(user) ? machine.crew().accessibleDock(user) : null;
            stock.set(0, bay == null ? 0 : machine.tier() + 1);
            if (bay != null) {
                int i = 1;
                for (var part : machine.plan().materials().keySet()) {
                    if (i >= stock.getCount()) break;
                    stock.set(i++, bay.stored(new ItemStack(part)));
                }
            }
        }
        super.broadcastChanges();
    }
    public int experience(SuitMind.Task task) { return learned[task.ordinal()]; }
    public int forecast() { return (learned[3] & 7) - 1; }
    public boolean trained() { return (learned[3] & 8) != 0; }
    public boolean linkedSuit() { return (device & 1024) != 0; }
    public int capacity() { return (device & 512) != 0 ? PhaseDrive.SUIT : (device & 256) != 0 ? PhaseDrive.BRACER : 0; }
    public int battery() { return device & 255; }
    public Facility machine() { return machine; }
    @Override public boolean stillValid(Player player) {
        if (remote != null) return player == viewer && player instanceof ServerPlayer user
                && machine == remote.target() && remote.valid(user);
        return viewer == player && canUseMachine(player, machine)
                && (player.level().isClientSide() || player instanceof ServerPlayer user && machine.canUse(user));
    }
    @Override public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer user) || player.containerMenu != this || !stillValid(player)) return false;
        if (remote != null) {
            if (action != Facility.Action.START.ordinal() && action != Facility.Action.STOP.ordinal()) return false;
            return machine.remoteCommand(user, Facility.Action.values()[action], remote);
        }
        if (action == OPEN_CODEX) return super.clickMenuButton(player, action);
        // Apply deltas to the authoritative value, including several clicks in the same round trip.
        if (action == DOWN || action == UP) {
            int next = machine.mode() + (action == DOWN ? -1 : 1);
            return machine instanceof OperatingCurve.Instrument && next >= 0 && next < machine.settings()
                    && machine.configure(user, next);
        }
        if (action >= OPTION) return machine.configure(user, action - OPTION);
        if (action < 0 || action >= Facility.Action.values().length) return false;
        return machine.command(user, Facility.Action.values()[action]);
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
