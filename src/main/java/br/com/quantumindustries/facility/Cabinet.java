package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** The existing computer remains the only authority over its inventory, reservations and queue. */
public final class Cabinet extends Facility {
    private int lanes, busy, dispatches;
    private boolean attached, tripped;
    private long permitUntil = -1;

    Cabinet(BlockPos pos, BlockState state) { super(pos, state); }
    @Override public int tiers() { return 3; }
    @Override public int settings() { return 3; }
    public int limit() { return tier + 2; }
    public int lanes() { return lanes; }
    public int busy() { return busy; }
    public int fee() { return 32 - 6 * tier + (mode == 2 ? 4 : 0); }
    public int demand() { return (tier + 2) * (mode == 1 ? 1 : limit()); }
    public BlockPos computerPos() { return worldPosition.above().relative(front().getOpposite(), tier + 1); }
    public QuantumComputer computer() {
        var p = computerPos();
        return level != null && level.hasChunkAt(p) && level.getBlockEntity(p) instanceof QuantumComputer desk ? desk : null;
    }
    @Override protected Blueprint layout() {
        int r = tier + 1, top = r + 1;
        var b = new Blueprint.Builder(worldPosition, front(), 2 * r + 1, top + 1);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(0, 1, r, ModBlocks.QUANTUM_COMPUTER.get(), SOUTH);
        b.add(0, 1, 2 * r, ModBlocks.DATA_SOCKET.get(), NORTH);
        for (int z = r + 1; z < 2 * r; z++) b.add(0, 1, z, ModBlocks.DATA_BUS.get());
        b.add(-r, 0, r, ModBlocks.FE_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        b.add(0, top, 2 * r, ModBlocks.COOLING_FIN.get());
        for (int x : new int[]{-r, r}) {
            for (int j = 1; j <= r; j++) {
                b.add(x, j, r, ModBlocks.MEMORY_RACK.get(), x < 0 ? WEST : EAST);
                for (int z : new int[]{0, 2 * r}) b.add(x, j, z, frame);
            }
            for (int z = 1; z < 2 * r; z++) {
                b.extra(x, top, z, ModBlocks.COOLING_FIN.get());
                if (z != r) b.add(x, 1, z, ModBlocks.MEMORY_RACK.get(), x < 0 ? WEST : EAST);
            }
        }
        for (int x = -r; x <= r; x++) for (int z = 0; z <= 2 * r; z++) {
            boolean wall = Math.abs(x) == r || z == 0 || z == 2 * r;
            if ((wall || x == 0) && b.free(x, 0, z)) b.add(x, 0, z, frame);
            if ((wall || z == r) && b.free(x, top, z)) b.add(x, top, z, frame);
            for (int y = 1; y < top; y++) {
                if (!b.free(x, y, z)) continue;
                if (Math.abs(x) == r && y > 1) b.add(x, y, z, frame);
                else if (z == 2 * r && Math.abs(x) == r - 1 && x != 0)
                    b.add(x, y, z, ModBlocks.MEMORY_RACK.get(), NORTH);
                else if (!wall || x == 0) b.air(x, y, z);
            }
        }
        return b.build();
    }
    @Override public boolean locked() { return enabled || attached; }
    @Override public boolean hasAccess() { return true; }
    @Override public boolean hasClear() { return attached && !enabled; }
    @Override protected boolean access(ServerPlayer user) {
        var desk = computer();
        if (desk == null || !desk.bind(user)) return false;
        user.openMenu(new SimpleMenuProvider((id, inv, player) -> new ComputerMenu(id, inv, desk.getBlockPos()),
                desk.statusTitle()), desk.getBlockPos());
        return true;
    }
    @Override protected boolean allowed(ServerPlayer user, Action action) {
        if (action != Action.START) return true;
        var desk = computer();
        if (desk == null || !desk.bind(user)) return false;
        return desk.canLink(this);
    }
    @Override protected boolean eligible(ServerLevel server) {
        var desk = computer();
        if (desk == null || !desk.link(this)) return false;
        attached = true;
        return true;
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear() || !user.level().hasChunkAt(computerPos())) return false;
        var desk = computer();
        if (desk != null && desk.linkedTo(worldPosition) && !desk.unlink(user, this)) return false;
        attached = false;
        return true;
    }
    public boolean permits(QuantumComputer desk) {
        return enabled && !isRemoved() && attached && level instanceof ServerLevel server && server.getGameTime() <= permitUntil
                && desk.getBlockPos().equals(computerPos()) && desk.linkedTo(worldPosition);
    }
    @Override protected void stopped() { if (!running() && condition != Condition.IDLE && condition != Condition.NO_NETWORK) permitUntil = -1; }
    @Override protected Condition operate(ServerLevel server) {
        permitUntil = -1;
        var cpu = computer();
        if (!attached || cpu == null || !cpu.linkedTo(worldPosition)) return Condition.LOST;
        if (!cpu.canLink(this)) return Condition.OWNER;
        cooling = 4 * fins();
        int sustainable = Math.min(limit(), cooling / (tier + 2));
        lanes = mode == 1 ? 1 : mode == 2 ? limit() : sustainable;
        busy = cpu.inFlight();
        progress = cpu.progress();
        cycles = cpu.delivered();
        dispatches = cpu.operations();
        load = busy * (tier + 2);
        var battery = port(FE_INLET);
        int accepted = cpu.receiveEnergy(Math.min(QuantumComputer.RATE, battery.energy()));
        if (accepted > 0) battery.draw(accepted);
        if (tripped && heat > 300) return Condition.TEMP;
        tripped = false;
        if (heat >= 850) {
            tripped = true;
            changed();
            return Condition.TEMP;
        }
        int cryogen = Math.max(1, busy) * (tier + 1);
        if (cpu.queued() == 0 && cpu.keep() < 0 && busy == 0) return Condition.IDLE;
        if (cpu.energy() < (busy == 0 ? fee() : 1) && cpu.queued() > 0) return Condition.POWER;
        var blocked = payment(0, cryogen);
        if (blocked != null) return blocked;
        if (busy > 0) {
            if (!cpu.monitoringFee(this)) return Condition.POWER;
            cost++;
            pay(0, cryogen);
        }
        permitUntil = server.getGameTime() + 5;
        if (busy == 0) return cpu.queued() > 0 && cpu.cables() == 0 ? Condition.NO_NETWORK : Condition.IDLE;
        heat = Math.clamp(heat + 5 * (load - cooling), 0, 1000);
        return Condition.RUNNING;
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("cabinet.lanes", busy, lanes, limit());
            case 1 -> tr("cabinet.cooling", cooling, demand(), fins());
            case 2 -> tr("cabinet.charge", fee(), tier + 1);
            case 3 -> tr("cabinet.output", cycles, dispatches);
            default -> tr("cabinet.help");
        };
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("attached", attached);
        out.putBoolean("tripped", tripped);
        out.putInt("lanes", lanes);
        out.putInt("busy", busy);
        out.putInt("dispatches", dispatches);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        attached = in.getBooleanOr("attached", false);
        tripped = in.getBooleanOr("tripped", false);
        lanes = in.getIntOr("lanes", 0);
        busy = in.getIntOr("busy", 0);
        dispatches = in.getIntOr("dispatches", 0);
        permitUntil = -1;
    }
}
