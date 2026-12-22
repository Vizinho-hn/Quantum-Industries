package br.com.quantumindustries.orders;

import br.com.quantumindustries.facility.ServiceHatch;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.fml.ModList;

/** All decisions and payments run on the owning computer's server tick, never on menu refresh. */
public final class IndustrialController {
    public static final int CHANNELS = 1, CPU = 2, AUTO = 4;
    public static final int MAX_CPUS = 64, CPU_COST = 4, CHANNEL_COST = 32;
    private int energyCost(int flags) {
        return ((flags & CHANNELS) != 0 ? CHANNEL_COST : 0) + ((flags & CPU) != 0 ? processors * CPU_COST : 0);
    }
    public int consumption() { return energyCost(active); }
    public enum Status { OFF, ONLINE, NO_OWNER, PAUSED, NO_LINK, POWER, NITROGEN, OUTPUT, CABLE, BUSY, BOOTING }
    private int requested, active, coolant, supplied;
    private Status status = Status.OFF;
    private MeCapacity path, socket;
    private MeCpuPool pool;
    private CompoundTag pendingJobs;
    private BlockPos target;
    private int processors;
    private long nextSupply, retryAfter;

    public int processors() { return processors; }
    public int loadUnits() { return (active & CHANNELS) + ((active & CPU) != 0 ? Math.ceilDiv(processors, 4) : 0); }
    BlockPos target() { return target; }
    void target(QuantumComputer desk, BlockPos cable) {
        releasePath();
        target = cable;
        retryAfter = 0;
        desk.setChanged();
    }
    public boolean canReduce() {
        if (processors <= 0 || pendingJobs != null) return false;
        if (pool == null) return true;
        int remaining = Math.max(0, processors - 1 - (socket == null ? 0 : 1));
        return !pool.busyFrom(remaining);
    }
    public void changeProcessors(QuantumComputer desk, int delta) {
        if (!(desk.getLevel() instanceof ServerLevel)) return;
        if (delta < 0 && !canReduce()) return;
        processors = Math.clamp(processors + delta, 0, MAX_CPUS);
        configure(desk, processors == 0 ? requested & ~CPU : requested | CPU);
    }
    /** Withdraw every idle CPU above the last occupied one. */
    public void removeIdle(QuantumComputer desk) {
        if (!(desk.getLevel() instanceof ServerLevel) || !canReduce()) return;
        int jobs = pool == null ? 0 : pool.occupied();
        if (jobs > 0) processors = Math.min(processors, jobs + (socket == null ? 0 : 1));
        configure(desk, jobs == 0 ? requested & ~CPU : requested);
    }
    void remove() {
        if (pool != null) pool.remove();
        disconnect();
    }

    public int requested() { return requested; }
    public int active() { return active; }
    public int legacyCoolant() { return coolant; }
    public void clearLegacyCoolant(QuantumComputer desk) {
        coolant = 0;
        desk.setChanged();
    }
    public int supplied() { return supplied; }
    public Status status() { return status; }

    public void configure(QuantumComputer desk, int flags) {
        if (!(desk.getLevel() instanceof ServerLevel) || flags < 0 || flags > 7) return;
        if ((flags & CPU) == 0 && (pendingJobs != null || pool != null && pool.busyFrom(0))) return;
        requested = flags;
        processors = (flags & CPU) == 0 ? 0 : Math.max(1,processors);
        retryAfter = 0;
        if ((flags & CPU) == 0) {
            if (socket != null && socket.qiProvider() == this) MeInterface.disassembleIdle(socket);
            releaseCpu();
        }
        if ((flags & CHANNELS) == 0) releasePath();
        desk.setChanged();
    }

    void save(ValueOutput out) {
        out.putInt("industrial_mode", requested);
        out.putInt("industrial_cpus", processors);
        if (target != null) out.putLong("industrial_cable", target.asLong());
        if (pool != null) pool.save(out.child("industrial_jobs"));
        else if (pendingJobs != null) out.store("industrial_jobs", CompoundTag.CODEC, pendingJobs);
        out.putInt("industrial_n2", coolant);
        out.putInt("industrial_supplied", supplied);
    }
    void load(QuantumComputer desk, ValueInput in) {
        requested = in.getIntOr("industrial_mode", 0) & 7;
        processors = (requested & CPU) == 0 ? 0 : Math.clamp(in.getIntOr("industrial_cpus",1),1,MAX_CPUS);
        long cable = in.getLongOr("industrial_cable", Long.MIN_VALUE);
        target = cable == Long.MIN_VALUE ? null : BlockPos.of(cable);
        disconnect();
        pool = null;
        pendingJobs = in.read("industrial_jobs", CompoundTag.CODEC).orElse(null);
        restoreJobs(desk);
        coolant = Math.clamp(in.getIntOr("industrial_n2", 0), 0, ServiceHatch.CYLINDER - 1);
        supplied = Math.max(0, in.getIntOr("industrial_supplied", 0));
    }
    // Pattern decoders need the server's recipe manager, which is unavailable before setLevel.
    void restoreJobs(QuantumComputer desk) {
        if (pendingJobs == null || !(desk.getLevel() instanceof ServerLevel level) || !ModList.get().isLoaded("ae2")) return;
        pool = new MeCpuPool(desk);
        pool.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), pendingJobs));
        pendingJobs = null;
    }
    public void disconnect() {
        releaseCpu();
        releasePath();
    }
    /** Withdraw the capacity, but let assemblers return finished parts to the jobs that requested them. */
    void suspend() {
        suspendCpu();
        releasePath();
    }
    private void suspendCpu() {
        if (pool != null) pool.suspend();
        if (socket != null && socket.qiProvider() == this) socket.qiProvider(null);
        socket = null;
        active &= ~CPU;
    }
    private void releaseCpu() {
        if (socket != null && socket.qiProvider() == this) socket.qiProvider(null);
        if (pool != null) pool.detach();
        socket = null;
        active &= ~CPU;
    }
    private void releasePath() {
        if (path != null && path.qiProvider() == this) {
            path.qiProvider(null);
            MeInterface.repath(path);
        }
        path = null;
        active &= ~CHANNELS;
    }
    private boolean available(MeCapacity capacity) {
        return capacity != null && capacity.qiAvailable()
                && (capacity.qiProvider() == null || capacity.qiProvider() == this);
    }

    /** ME access always acts for an owner who could reach the computer right now. */
    boolean present(QuantumComputer desk, ServerLevel level, ServerPlayer player) {
        return (player.level() == level || br.com.quantumindustries.facility.SuitTerminal.allows(player, desk)) && player.isAlive()
                && player.mayBuild() && !player.isSpectator() && level.mayInteract(player, desk.getBlockPos());
    }
    void tick(QuantumComputer desk, ServerLevel level, UUID owner) {
        // An order from the terminal fetches its own ingredients. Standing orders still need the automatic mode.
        boolean fetch = (requested & AUTO) != 0 || desk.terminalOrder();
        if (requested == 0) status = Status.OFF;
        if (requested == 0 && !fetch) return;
        var player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (desk.paused() || player == null || !present(desk, level, player)) {
            if (requested == 0) return;
            suspend();
            status = desk.paused() ? Status.PAUSED : Status.NO_OWNER;
            return;
        }
        if (!ModList.get().isLoaded("ae2")) {
            if (requested == 0) return;
            disconnect();
            status = Status.NO_LINK;
            return;
        }
        if (fetch && level.getGameTime() >= nextSupply
                && desk.hasCurrentDeficit() && desk.workAllowed()) {
            nextSupply = level.getGameTime() + 20;
            supplyMissing(desk, player);
        }
        if ((requested & (CHANNELS | CPU)) == 0) { status = Status.OFF; return; }
        // Avoid repeatedly rebooting the entire grid on an intermittent power supply.
        if (level.getGameTime() < retryAfter) {
            status = Status.POWER;
            return;
        }
        var endpoint = MeInterface.endpoint(player, desk, (requested & CPU) != 0, target);
        if (endpoint == null) {
            suspend();
            status = Status.NO_LINK;
            return;
        }
        if (path != endpoint.path()) releasePath();
        if (socket != null && socket != endpoint.socket()) releaseCpu();
        int grant = 0;
        status = Status.ONLINE;
        if ((requested & CHANNELS) != 0) {
            if (available(endpoint.path())) grant |= CHANNELS;
            else status = target != null && endpoint.path() == null ? Status.CABLE : Status.BUSY;
        }
        if ((requested & CPU) != 0) {
            if (!endpoint.ready()) status = Status.BOOTING;
            else if (endpoint.socket() == null || available(endpoint.socket())) grant |= CPU;
            else status = Status.BUSY;
        }
        if ((grant & CPU) == 0) suspendCpu();
        if ((grant & CHANNELS) == 0) releasePath();
        if (grant == 0) return;
        int cost = energyCost(grant);
        if (desk.energy() < cost) {
            suspend();
            retryAfter = level.getGameTime() + 20;
            status = Status.POWER;
            return;
        }
        desk.payIndustrial(cost);
        if ((grant & CHANNELS) != 0 && path == null) {
            path = endpoint.path();
            path.qiProvider(this);
            MeInterface.repath(path);
        }
        if ((grant & CPU) != 0 && socket == null && endpoint.socket() != null) {
            socket = endpoint.socket();
            socket.qiProvider(this);
        }
        if ((grant & CPU) != 0) {
            if (pool == null) pool = new MeCpuPool(desk);
            endpoint.publish(pool, processors - (socket == null ? 0 : 1));
        }
        active = grant;
    }

    private void supplyMissing(QuantumComputer desk, ServerPlayer player) {
        var stack = new ItemStack(desk.hint());
        int room = 0;
        for (int i = 0; i < QuantumComputer.INPUT_END; i++) {
            var old = desk.inventory().getItem(i);
            if (old.isEmpty() || ItemStack.isSameItemSameComponents(stack, old))
                room += stack.getMaxStackSize() - old.getCount();
        }
        int amount = Math.min(room, Math.min(stack.getMaxStackSize(), desk.deficit()));
        if (amount <= 0) return;
        int received = TerminalLink.extract(player, desk, desk.hint(), amount);
        if (received <= 0) return;
        stack.setCount(received);
        while (!stack.isEmpty() && desk.supply(stack)) {}
        if (!stack.isEmpty()) net.minecraft.world.level.block.Block.popResource(desk.getLevel(), desk.getBlockPos(), stack);
        supplied = Math.clamp((long) supplied + received - stack.getCount(), 0, Integer.MAX_VALUE);
        desk.setChanged();
    }
}
