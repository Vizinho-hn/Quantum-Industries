package br.com.quantumindustries.relay;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModSounds;
import br.com.quantumindustries.production.PoweredMachine;
import br.com.quantumindustries.relay.ArrivalArchive.Operator;
import br.com.quantumindustries.relay.ArrivalArchive.Packet;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.relay.ArrivalArchive.LABEL;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Only the original emitter clocks the pair, including the reverse leg. */
public final class ReturnStation extends PoweredMachine {
    public static final int CAPACITY = 8000, TICKS = 120, SEND = 12, RECEIVE = 4, MAX_DISTANCE = 32;
    public enum Mode { CLOSED, TX, RX }
    public enum Phase { IDLE, OUT, READ, BACK, DONE }
    public enum Command { MODE, PREVIOUS, NEXT, TRANSMIT, REPLY, RESET, PRINT, RESTORE }
    public enum Signal {
        OFF, WORLD, MAST, BLOCKED, UNLOADED, NO_PEER, TOO_CLOSE, TURN, CHANNEL,
        ROLE, UNKNOWN, RANGE, BUSY, BROKEN, CHARGE, PEER_CHARGE, READY, ARCHIVED;
        public Component text() { return Component.translatable(LABEL + "signal." + name().toLowerCase(Locale.ROOT)); }
    }
    private UUID owner, call;
    private BlockPos peer;
    private Operator operator;
    private Packet packet;
    private int channel = 1, elapsed;
    private Mode mode = Mode.CLOSED;
    private Phase phase = Phase.IDLE;
    private Signal signal = Signal.OFF;
    private int distance;
    private boolean located, mayPrint;
    private long syncTick;

    public ReturnStation(BlockPos pos, BlockState state) {
        super(ModBlocks.RETURN_STATION_ENTITY.get(), pos, state, CAPACITY, 128);
    }
    public boolean bind(ServerPlayer player) {
        if (owner == null && present(player)) {
            owner = player.getUUID();
            changed();
        }
        return canUse(player);
    }
    private boolean present(ServerPlayer user) {
        return user.level() == level && !isRemoved() && user.isAlive() && user.mayBuild()
                && !user.isSpectator() && user.level().mayInteract(user, worldPosition)
                && user.distanceToSqr(worldPosition.getCenter()) <= 64;
    }
    public boolean canUse(ServerPlayer user) { return user.getUUID().equals(owner) && present(user); }
    public boolean ownedBy(UUID uuid) { return uuid != null && uuid.equals(owner); }
    public int channel() { return channel; }
    public int distance() { return distance; }
    public int elapsed() { return elapsed; }
    public Mode mode() { return mode; }
    public Phase phase() { return phase; }
    public Signal signal() { return signal; }
    public boolean located() { return located; }
    public boolean mayPrint() { return mayPrint; }
    public boolean moving() { return phase == Phase.OUT || phase == Phase.BACK; }
    public boolean broadcasting() { return mode == Mode.TX && phase == Phase.OUT || mode == Mode.RX && phase == Phase.BACK; }
    public boolean live() { return moving() && signal == Signal.READY; }
    public float position(float partial) {
        if (!live() || level == null || !level.isClientSide()) return elapsed;
        return Math.min(TICKS, elapsed + Math.clamp(level.getGameTime() - syncTick + partial, 0, 5));
    }
    @Override public State statusState() {
        if (live()) return State.WORKING;
        if (phase == Phase.DONE || phase == Phase.READ) return State.READY;
        return signal == Signal.OFF || signal == Signal.READY ? State.IDLE : State.BLOCKED;
    }
    @Override public float statusProgress() { return elapsed / (float) TICKS; }
    @Override public Component statusDetail() { return signal.text(); }

    private boolean aerial() {
        var head = level.getBlockState(worldPosition.above());
        return head.is(ModBlocks.RETURN_ANTENNA.get()) && head.getValue(HORIZONTAL_FACING) == front();
    }

    /** The first obstruction wins. Never load a chunk to diagnose an antenna. */
    private ReturnStation survey(ServerLevel server) {
        var archive = ArrivalArchive.get(server);
        boolean near = archive.near(server, worldPosition);
        located = archive.impact() != null;
        mayPrint = server.dimension() == Level.OVERWORLD && archive.confirmed() &&
                (near || archive.receipt().listener().equals(worldPosition));
        distance = 0;
        if (server.dimension() != Level.OVERWORLD) return fail(Signal.WORLD);
        if (!aerial()) return fail(Signal.MAST);
        if (mode == Mode.CLOSED) return fail(Signal.OFF);
        if (phase == Phase.DONE) return fail(mayPrint ? Signal.ARCHIVED : Signal.BROKEN);
        if (mode == Mode.TX && !located) return fail(Signal.UNKNOWN);
        if (mode == Mode.TX && !near) return fail(Signal.RANGE);
        for (int i = 1; i <= MAX_DISTANCE; ++i) {
            BlockPos there = worldPosition.relative(front(), i);
            if (!server.hasChunkAt(there)) return fail(Signal.UNLOADED);
            if (!(server.getBlockEntity(there) instanceof ReturnStation other)) {
                if (!server.isEmptyBlock(there.above())) return fail(Signal.BLOCKED);
                continue;
            }
            distance = i;
            if (i < 4) return fail(Signal.TOO_CLOSE);
            if (!other.aerial() || front() != other.front().getOpposite()) return fail(Signal.TURN);
            if (other.channel != channel) return fail(Signal.CHANNEL);
            if (other.mode == mode || other.mode == Mode.CLOSED) return fail(Signal.ROLE);
            if (mode == Mode.RX && !archive.near(server, there)) return fail(located ? Signal.RANGE : Signal.UNKNOWN);
            if (phase == Phase.IDLE) {
                if (other.phase != Phase.IDLE || other.call != null) return fail(Signal.BUSY);
            } else if (!paired(other) || phase != other.phase || other.elapsed != elapsed ||
                    !archive.intact(packet) || !packet.equals(other.packet) ||
                    (moving() && elapsed >= TICKS) || (phase == Phase.BACK && (operator == null || other.operator == null))) return fail(Signal.BROKEN);
            boolean send = phase == Phase.READ ? mode == Mode.RX : phase == Phase.IDLE ? mode == Mode.TX : broadcasting();
            if (energy() < (send ? SEND : RECEIVE)) return fail(Signal.CHARGE);
            if (other.energy() < (send ? RECEIVE : SEND)) return fail(Signal.PEER_CHARGE);
            signal = Signal.READY;
            return other;
        }
        return fail(Signal.NO_PEER);
    }

    private ReturnStation fail(Signal reason) { signal = reason; return null; }
    private boolean paired(ReturnStation other) {
        return call != null && call.equals(other.call) && other.worldPosition.equals(peer) && worldPosition.equals(other.peer);
    }

    public boolean control(ServerPlayer player, Command cmd) {
        if (!canUse(player) || !(level instanceof ServerLevel server)) return false;
        var archive = ArrivalArchive.get(server);
        var other = survey(server);
        switch (cmd) {
            case RESTORE -> {
                if (located || phase != Phase.IDLE || player.getInventory().countItem(ModItems.QUANTUM_GUIDEBOOK.get()) < 1
                        || !archive.locate(server, worldPosition)) return false;
            }
            case PRINT -> {
                if (!mayPrint || !aerial()) return false;
                var inventory = player.getInventory();
                int slot = inventory.findSlotMatchingItem(new ItemStack(Items.PAPER));
                if (!player.getAbilities().instabuild && (slot < 0
                        || inventory.getItem(slot).getCount() > 1 && inventory.getFreeSlot() < 0)) {
                    player.sendSystemMessage(Component.translatable(LABEL + "paper"));
                    return false;
                }
                var plan = OrbitalPlanItem.print(archive);
                if (plan.isEmpty()) return false;
                if (!player.getAbilities().instabuild) inventory.removeItem(slot, 1);
                inventory.placeItemBackInInventory(plan);
                chime(server, 1.36f);
            }
            case MODE, PREVIOUS, NEXT -> {
                if (phase != Phase.IDLE) return false;
                if (cmd == Command.MODE) mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
                else channel = 1 + Math.floorMod(channel - 1 + (cmd == Command.NEXT ? 1 : -1), 16);
            }
            case TRANSMIT -> {
                if (mode != Mode.TX || phase != Phase.IDLE || other == null || !archive.intact(archive.first())) return false;
                operator = Operator.of(player);
                other.operator = null;
                peer = other.worldPosition;
                other.peer = worldPosition;
                other.call = call = UUID.randomUUID();
                other.packet = packet = archive.first();
                transition(other, Phase.OUT);
                chime(server, 0.85f);
            }
            case REPLY -> {
                if (mode != Mode.RX || phase != Phase.READ || other == null || !archive.intact(packet)) return false;
                operator = Operator.of(player);
                transition(other, Phase.BACK);
                chime(server, 1.1f);
            }
            case RESET -> {
                if (phase == Phase.IDLE) return false;
                if (peer != null && server.hasChunkAt(peer)
                        && server.getBlockEntity(peer) instanceof ReturnStation bound && paired(bound)) bound.clear();
                clear();
            }
        }
        survey(server);
        changed();
        update(true);
        return true;
    }

    private void clear() {
        mode = Mode.CLOSED;
        phase = Phase.IDLE;
        elapsed = 0;
        peer = null;
        call = null;
        packet = null;
        operator = null;
        signal = Signal.OFF;
        changed();
        update(true);
    }
    private void transition(ReturnStation other, Phase next) {
        other.phase = phase = next;
        other.elapsed = elapsed = moving() ? 0 : TICKS;
        other.signal = signal = next == Phase.DONE ? Signal.ARCHIVED : Signal.READY;
        if (next == Phase.DONE) other.mayPrint = mayPrint = true;
        other.distance = distance;
        changed();
        other.changed();
        update(true);
        other.update(true);
    }
    private void chime(ServerLevel server, float pitch) {
        server.playSound(null, worldPosition, ModSounds.ORIGIN_SIGNAL.get(), SoundSource.BLOCKS, .55f, pitch);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        boolean master = mode == Mode.TX && moving();
        if (!master && (server.getGameTime() + worldPosition.asLong()) % 10 != 0) {
            update(false);
            return;
        }
        var old = signal;
        int last = distance;
        boolean previous = located, printable = mayPrint;
        var other = survey(server);
        if (master && other != null) {
            // Both debits were checked together. No world callbacks or inventories between them.
            spend(phase == Phase.OUT ? SEND : RECEIVE);
            other.spend(phase == Phase.OUT ? RECEIVE : SEND);
            other.elapsed = ++elapsed;
            other.signal = signal;
            if (elapsed == TICKS) {
                if (phase == Phase.OUT) {
                    transition(other, Phase.READ);
                    other.chime(server, 1.18f);
                } else if (ArrivalArchive.get(server).record(server, worldPosition, peer, operator,
                        other.operator, channel, other.packet)) {
                    transition(other, Phase.DONE);
                    server.playSound(null, worldPosition, ModSounds.ORIGIN_RETURN.get(), SoundSource.BLOCKS, .8f, 1f);
                } else {
                    signal = Signal.BROKEN;
                }
            }
        }
        update(old != signal || last != distance || previous != located || printable != mayPrint);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.store("owner", UUIDUtil.CODEC, owner);
        if (call != null) out.store("session", UUIDUtil.CODEC, call);
        if (peer != null) out.store("peer", BlockPos.CODEC, peer);
        if (operator != null) out.store("operator", Operator.CODEC, operator);
        if (packet != null) out.store("packet", Packet.CODEC, packet);
        out.putInt("channel", channel);
        out.putInt("elapsed", elapsed);
        out.putString("mode", mode.name());
        out.putString("phase", phase.name());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        channel = Math.clamp(in.getIntOr("channel", 1), 1, 16);
        elapsed = Math.clamp(in.getIntOr("elapsed", 0), 0, TICKS);
        try {
            mode = Mode.valueOf(in.getStringOr("mode", "CLOSED"));
            phase = Phase.valueOf(in.getStringOr("phase", "IDLE"));
        } catch (IllegalArgumentException bad) {
            mode = Mode.CLOSED;
            phase = Phase.IDLE;
        }
        if (in.getBooleanOr("visual", false)) {
            signal = Signal.values()[Math.clamp(in.getIntOr("signal", 0), 0, Signal.values().length - 1)];
            distance = in.getIntOr("distance", 0);
            located = in.getBooleanOr("located", false);
            mayPrint = in.getBooleanOr("print", false);
            syncTick = in.getLongOr("time", 0);
            return;
        }
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        peer = in.read("peer", BlockPos.CODEC).orElse(null);
        call = in.read("session", UUIDUtil.CODEC).orElse(null);
        operator = in.read("operator", Operator.CODEC).orElse(null);
        packet = in.read("packet", Packet.CODEC).orElse(null);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("visual", true);
        t.putInt("stored_fe", energy());
        t.putInt("channel", channel);
        t.putInt("elapsed", elapsed);
        t.putString("phase", phase.name());
        t.putString("mode", mode.name());
        t.putInt("signal", signal.ordinal());
        t.putInt("distance", distance);
        t.putBoolean("located", located);
        t.putBoolean("print", mayPrint);
        t.putLong("time", level == null ? 0 : level.getGameTime());
        return t;
    }
}
