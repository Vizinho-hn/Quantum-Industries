package br.com.quantumindustries.facility;

import java.util.Arrays;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A wave holds positions, never items. Only successful landings draw parts from the dock. */
public final class ConstructionCrew {
    public enum State { IDLE, FLIGHT, RESTOCK, CLEAR, DOCK, OWNER, DENIED }
    public static final int DRONES = 4, FLIGHT = 14;
    private static final int[] NONE = {};
    private final Facility core;
    private State state = State.IDLE;
    private boolean creative;
    private int[] from = NONE, targets = NONE;
    private long due;
    private int issue = -1;

    ConstructionCrew(Facility core) { this.core = core; }
    public boolean active() { return state != State.IDLE && state != State.DENIED; }
    public State state() { return state; }
    public int capacity() { return core.plan().width() <= 5 ? 2 : DRONES; }
    public Direction approach(int drone) {
        return switch (drone) {
            case 0 -> core.front().getCounterClockWise();
            case 1 -> core.front().getClockWise();
            case 2 -> core.front().getOpposite();
            default -> core.front();
        };
    }
    public int size() { return targets.length; }
    public float fraction(float partial) {
        return Math.clamp(1f - (due - core.getLevel().getGameTime() - partial) / FLIGHT, 0f, 1f);
    }
    private Blueprint.Cell cell(int i) {
        var cells = core.plan().cells();
        return i < 0 || i >= cells.size() ? null : cells.get(i);
    }
    public Blueprint.Cell target(int drone) { return cell(targets[drone]); }
    public Blueprint.Cell origin(int drone) { return drone < from.length ? cell(from[drone]) : null; }
    public Component message() {
        var at = cell(issue);
        String key = "crew." + state.name().toLowerCase(Locale.ROOT);
        return switch (state) {
            case FLIGHT -> Facility.tr(key, size(), at == null ? core.layer() : at.layer());
            case RESTOCK -> at == null ? Facility.tr("crew.dock") : Facility.tr(key, at.block().getName());
            case CLEAR, DENIED -> Facility.tr(key, at == null ? core.getBlockPos().toShortString() : at.pos().toShortString());
            default -> Facility.tr(key);
        };
    }

    ConstructionDock dock() {
        var level = core.getLevel();
        var below = core.getBlockPos().below();
        return level != null && level.hasChunkAt(below) && level.getBlockEntity(below) instanceof ConstructionDock bay
                && !bay.isRemoved() ? bay : null;
    }

    public ConstructionDock accessibleDock(ServerPlayer user) {
        var bay = dock();
        return bay != null && !bay.isLocked() && bay.stillValid(user) ? bay : null;
    }

    private boolean operator(ServerPlayer user) {
        return user != null && user.isAlive() && user.mayBuild() && !user.isSpectator()
                && core.ownedBy(user.getUUID()) && core.getLevel() == user.level() && !core.isRemoved()
                && (!creative || user.isCreative()) && !core.enabled()
                && user.distanceToSqr(core.getBlockPos().getCenter()) <= 64 * 64
                && user.level().mayInteract(user, core.getBlockPos());
    }
    boolean authorized(ServerPlayer user, Container source, boolean free) {
        if (!active() || free != creative || !operator(user)) return false;
        return free ? source == null : source instanceof ConstructionDock bay && bay == dock()
                && bay.permits(user) && !bay.isLocked();
    }

    boolean start(ServerPlayer user, ServerLevel server) {
        if (active() || core.enabled() || core.complete()) return false;
        creative = user.isCreative();
        state = State.DOCK;
        core.projected = false;
        due = 0;
        advance(server, user);
        return true;
    }
    void stop() {
        state = State.IDLE;
        from = targets = NONE;
        issue = -1;
        due = 0;
        creative = false;
    }

    boolean due(long now) { return active() && now >= due; }
    void tick(ServerLevel server) {
        var player = core.owner == null ? null : server.getPlayerByUUID(core.owner);
        advance(server, player instanceof ServerPlayer user ? user : null);
    }

    private void hold(State reason, int at, long now) {
        if (state != reason || issue != at) core.changed();
        state = reason;
        issue = at;
        targets = from = NONE;
        due = now + 20;
    }

    private void advance(ServerLevel level, ServerPlayer user) {
        long now = level.getGameTime();
        if (!operator(user)) { hold(State.OWNER, -1, now); return; }
        var bay = creative ? null : dock();
        if (!authorized(user, bay, creative)) { hold(State.DOCK, -1, now); return; }
        if (bay != null) bay.assign(user);
        var plan = core.plan();
        int[] previous = targets;
        for (int i : previous) {
            var part = cell(i);
            if (part == null || part.test(level) != Blueprint.Fault.MISSING) continue;
            int slot = creative ? -1 : find(bay, new ItemStack(part.block()), null);
            if (!creative && slot < 0) continue; // Stock changed while the drone was airborne.
            if (!plan.place(user, core, part, bay, slot, creative)) {
                hold(State.DENIED, i, now);
                core.refresh(level);
                return;
            }
            level.playSound(null, part.pos(), SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, .35f, 1.15f + .08f * (i % DRONES));
        }
        core.refresh(level);
        if (core.complete()) {
            stop();
            core.changed();
            user.sendOverlayMessage(Facility.tr("crew.finished", plan.required()));
            level.playSound(null, core.getBlockPos(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, .65f, 1.25f);
            return;
        }

        // Stay on the first unfinished floor. A missing type does not block the other work on that floor.
        var fault = core.problem();
        if (fault == null) { hold(State.CLEAR, -1, now); return; }
        core.layer = fault.layer();
        if (core.fault() != Blueprint.Fault.MISSING) {
            hold(State.CLEAR, plan.cells().indexOf(fault), now);
            return;
        }
        int[] reserved = creative ? null : new int[bay.getContainerSize()];
        int[] next = new int[capacity()];
        int count = 0;
        // Start on opposite edges, then keep a vehicle near its previous joint. The shared blueprint order stays fixed.
        int first = plan.cells().indexOf(fault);
        for (; count < next.length; count++) {
            BlockPos start = count < previous.length ? cell(previous[count]).pos()
                    : core.getBlockPos().relative(approach(count), plan.width());
            int best = -1, slot = -1;
            double score = Double.MAX_VALUE;
            candidate: for (int i = first; i < plan.cells().size(); i++) {
                var part = plan.cells().get(i);
                if (part.layer() != core.layer) break;
                if (part.optional() || part.block() == Blocks.AIR) continue;
                double distance = part.pos().distSqr(start);
                for (int j = 0; j < count; j++) {
                    if (next[j] == i) continue candidate;
                    if (part.pos().distSqr(cell(next[j]).pos()) < 3) distance += 8;
                }
                if (distance >= score || part.test(level) != Blueprint.Fault.MISSING) continue;
                int source = creative ? -1 : find(bay, new ItemStack(part.block()), reserved);
                if (!creative && source < 0) continue;
                best = i;
                slot = source;
                score = distance;
            }
            if (best < 0) break;
            if (!creative) reserved[slot]++;
            next[count] = best;
        }
        if (count == 0) { hold(State.RESTOCK, first, now); return; }
        state = State.FLIGHT;
        targets = Arrays.copyOf(next, count);
        from = previous;
        due = now + FLIGHT;
        issue = targets[0];
        core.changed();
    }

    private static int find(ConstructionDock bay, ItemStack cost, int[] reserved) {
        for (int i = 0; i < bay.getContainerSize(); i++) {
            var stack = bay.getItem(i);
            if (stack.getCount() > (reserved == null ? 0 : reserved[i])
                    && ItemStack.isSameItemSameComponents(stack, cost)) return i;
        }
        return -1;
    }

    // Restart from the actual world after a reload. A packet or a save can never prescribe a placement.
    void save(ValueOutput out) {
        if (active()) {
            out.putBoolean("assembling", true);
            out.putBoolean("creativeAssembly", creative);
        }
    }
    void load(ValueInput in, boolean display) {
        stop();
        if (!display) {
            if (!core.enabled() && in.getBooleanOr("assembling", false)) {
                state = State.OWNER;
                creative = in.getBooleanOr("creativeAssembly", false);
            }
            return;
        }
        state = State.values()[Math.clamp(in.getIntOr("crew", 0), 0, State.values().length - 1)];
        issue = in.getIntOr("crewIssue", -1);
        if (state == State.FLIGHT) {
            due = in.getLongOr("landAt", 0);
            targets = in.getIntArray("landings").orElse(NONE);
            from = in.getIntArray("departures").orElse(NONE);
        }
    }
    void display(CompoundTag tag) {
        if (state == State.IDLE) return;
        tag.putInt("crew", state.ordinal());
        tag.putInt("crewIssue", issue);
        if (state == State.FLIGHT) {
            tag.putLong("landAt", due);
            tag.putIntArray("landings", targets);
            tag.putIntArray("departures", from);
        }
    }
}
