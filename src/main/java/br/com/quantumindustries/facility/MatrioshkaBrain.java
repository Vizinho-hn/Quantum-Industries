package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.QuantumArmor;
import br.com.quantumindustries.item.personal.SuitMind;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** A Minecraft model of distributed computing. Panels collect a limited End flux, not a real star. */
public final class MatrioshkaBrain extends Facility implements OperatingCurve.Instrument {
    public static final int ALL = 15, STEP = 10, RESONANCE_STABLE_TICKS = 200, RESONANCE_SPEED = 8,
            COLD_LANES_PER_SECTOR = 4;
    private final OrbitalGrid grid = new OrbitalGrid();
    private final int[] remoteLanes = new int[4];
    private ItemStack carrier = ItemStack.EMPTY, planCopy = ItemStack.EMPTY;
    private boolean activeCooling, commissioned, central, authorized, clientResonant;
    private int active, cursor, reroutes, boards;
    private long captured, nextPulse, remoteUntil, lastReroute = -1L;
    private long flux;

    MatrioshkaBrain(BlockPos pos, BlockState state) { super(pos, state); }
    @Override protected Blueprint layout() { return OrbitalStructure.plan(worldPosition, front()); }
    public OrbitalGrid grid() { return grid; }
    public BlockPos node(int band, int card) { return OrbitalStructure.node(worldPosition, front(), band, card); }
    public int requested() { return mode + 2; }
    private long publishedAt = -1;
    private final StellarTransit fleet = new StellarTransit();
    public int localBuilders() { return fleet.local(); }
    public int orbitalBuilders() { return fleet.orbital(); }

    @Override public void tick() {
        super.tick();
        if (level instanceof ServerLevel server) {
            fleet.advance(clock);
            if (commissioned && complete() && publishedAt < StellarProgress.FINISHED && clock != publishedAt) {
                StellarProgress.publish(server, clock, running());
                publishedAt = running() && clock < StellarProgress.FINISHED ? -1 : clock;
            }
            if (lastReroute > server.getGameTime()) {
                lastReroute = server.getGameTime();
                changed();
            }
            if (commissioned) StellarProgress.publishResonance(server, resonant());
        }
    }

    // The visual build runs once, even when the looping machinery clock wraps.
    public float constructionTime(float partial) { return clock >= StellarProgress.FINISHED ? StellarProgress.FINISHED : Math.min(StellarProgress.FINISHED, motion(partial)); }
    public int activeMask() { return running() ? active : 0; }
    public int available() { return Integer.bitCount(grid.routes()); }
    public int reroutes() { return reroutes; }
    public boolean commissioned() { return commissioned; }
    public boolean authorized() { return authorized; }
    public long captured() { return captured; }
    public int boards() { return boards; }
    public boolean cold() { return activeCooling && fins() == 4; }
    public int nitrogen() { return resonant() ? 2 : cold() ? 10 : 6; }
    public static int settingsCount() { return 3; }
    @Override protected boolean keepsLoaded() { return true; }
    @Override public int settings() { return settingsCount(); }
    @Override protected int interval() { return enabled ? STEP : 20; }
    @Override public int duration() { return 3200; }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return activeCooling; }
    @Override public List<ItemStack> workInProgress() { return List.of(carrier.copy()); }
    @Override public boolean hasClear() { return !enabled && !carrier.isEmpty(); }
    @Override public boolean operational() {
        return complete() || commissioned && central && grid.structure() != 0;
    }

    /** Amdahl's law with a serial fraction of one quarter. Normalize against four cooled nodes. */
    public static double speedup(int nodes) {
        return nodes <= 0 ? 0 : 1.0 / (.25 + .75 / Math.min(4, nodes));
    }
    public static int performance(int nodes, boolean cold) {
        return (int) Math.round((cold ? 100 : 91) * speedup(nodes) / speedup(4));
    }
    public static OperatingCurve model(int nodes, boolean cold) {
        int n = Math.clamp(nodes, 1, 4);
        return new OperatingCurve(1, 4, n, tr("orbit.nodes", n), count -> performance(count, cold));
    }
    public int workers() {
        int n = Integer.bitCount(activeMask());
        return n == 0 ? requested() : n;
    }
    public int efficiency() { return performance(workers(), cold()); }
    @Override public OperatingCurve curve() { return model(workers(), cold()); }
    @Override protected boolean option(ServerPlayer user, int code) {
        if (code == 13) {
            if (!QuantumArmor.complete(user)) { user.sendOverlayMessage(PhaseDrive.tr("incomplete")); return false; }
            if (SuitMind.read(user).trained()) { user.sendOverlayMessage(PhaseDrive.tr("trained")); return false; }
            refresh(user.level());
            if (!enabled || !complete() || !commissioned || !cold() || requested() != 4
                    || grid.routes() != ALL || user.level().dimension() != Level.END) {
                user.sendOverlayMessage(PhaseDrive.tr("orbit"));
                return false;
            }
            if (!spend(ALL)) return false;
            sample();
            return SuitMind.train(user);
        }
        if (code >= 10 && code <= 12) {
            layer = OrbitalStructure.level(code - 10);
            projected = true;
            return true;
        }
        if (code == settings()) activeCooling = !activeCooling;
        else if (code < settings()) mode = code;
        else return false;
        return true;
    }

    /** The local calculation is always available. A confirmed copy only authorizes the remote link. */
    public boolean importPlan(ServerPlayer user, ItemStack held) {
        if (!(level instanceof ServerLevel server) || !bind(user)) return false;
        if (level.dimension() != Level.END || !OrbitalPlanItem.valid(server, held)) {
            user.sendOverlayMessage(tr("orbit.invalid"));
            return false;
        }
        var links = OrbitalLinks.get(server);
        if (user.isShiftKeyDown()) {
            links.revoke(linkKey(), owner, worldPosition);
            OrbitalPlanItem.stamp(held, null);
        } else {
            OrbitalPlanItem.stamp(held, links.publish(linkKey(), owner, worldPosition));
        }
        planCopy = user.isShiftKeyDown() ? ItemStack.EMPTY : held.copyWithCount(1);
        authorized = !planCopy.isEmpty();
        changed();
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        user.sendOverlayMessage(tr(authorized ? "orbit.accept" : "orbit.revoke"));
        return true;
    }
    UUID linkKey() { return OrbitalPlanItem.key(planCopy); }

    boolean relays() {
        return enabled && authorized && commissioned && central && operational() && available() > 0;
    }

    private int lanesPerSector() { return cold() ? COLD_LANES_PER_SECTOR : 1; }
    private boolean stable(long now) {
        return lastReroute < 0 || now >= lastReroute && now - lastReroute >= RESONANCE_STABLE_TICKS;
    }

    int remoteCapacity() {
        var inlet = port(MATERIAL_INLET);
        if (!enabled || !authorized || !commissioned || !central || !operational()
                || !carrier.isEmpty() || inlet == null || yieldOf(inlet.stock(), false) > 0) return 0;
        return Math.min(requested(), available()) * lanesPerSector();
    }

    public boolean resonant() {
        if (level == null || level.isClientSide()) return clientResonant;
        return enabled && commissioned && central && complete() && cold() && grid.routes() == ALL
                && stable(level.getGameTime());
    }
    OrbitalPowerSnapshot power() {
        return new OrbitalPowerSnapshot(linkKey(), relays(), relays() && resonant(), available(), remoteCapacity(),
                flux, grid.totalGas());
    }
    boolean drawFlux(long amount) {
        if (amount <= 0 || !relays() || flux < amount) return false;
        flux -= amount;
        changed();
        return true;
    }
    boolean pulse() {
        if (!(level instanceof ServerLevel server) || server.dimension() != Level.END) return false;
        refresh(server);
        if (!relays() || !spend(grid.select(1, cursor, ALL))) return false;
        sample();
        return true;
    }

    // All linked desks share the same ten-tick window. Local chip production takes priority.
    boolean dispatchRemote(BooleanSupplier submit) {
        if (!(level instanceof ServerLevel server) || server.dimension() != Level.END) return false;
        refresh(server);
        long now = server.getGameTime();
        if (now >= remoteUntil || remoteUntil > now + STEP) {
            remoteUntil = now + STEP;
            Arrays.fill(remoteLanes, 0);
        }
        int perSector = lanesPerSector();
        int cap = requested() * perSector;
        int totalUsed = 0, allowed = 0;
        for (int i = 0; i < 4; i++) {
            totalUsed += remoteLanes[i];
            if (remoteLanes[i] < perSector) allowed |= 1 << i;
        }
        if (remoteCapacity() == 0 || totalUsed >= cap) return false;
        int node = grid.select(1, cursor, allowed);
        // Submission and debit run synchronously on the server in disjoint inventories.
        if (node == 0 || !submit.getAsBoolean()) return false;
        if (!spend(node)) throw new IllegalStateException("Orbital route changed during dispatch");
        remoteLanes[Integer.numberOfTrailingZeros(node)]++;
        sample();
        return true;
    }

    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(carrier);
        carrier = ItemStack.EMPTY;
        progress = 0;
        return true;
    }
    @Override protected void sample() {
        if (!(level instanceof ServerLevel server)) return;
        if (lastReroute > server.getGameTime()) {
            lastReroute = server.getGameTime();
            changed();
        }
        boolean verified = !planCopy.isEmpty() && level.dimension() == Level.END && OrbitalPlanItem.valid(server, planCopy);
        if (grid.scan(server, this, survey) || central != survey.intact(0) || verified != authorized) changed();
        authorized = verified;
        central = survey.intact(0);
        setReadings(grid.totalFE(), grid.totalGas(), grid.returns());
    }
    @Override protected boolean eligible(ServerLevel server) {
        if (server.dimension() != Level.END) {
            condition = Condition.DIMENSION;
            return false;
        }
        if (complete()) commissioned = true;
        return commissioned;
    }

    private Condition blocked() {
        if (grid.ready(0) == 0) return Condition.ISOLATED;
        if (grid.ready(1) == 0) {
            for (int i = 0; i < 4; i++) if (grid.state(1, i) == OrbitalGrid.State.BACKED_UP) return Condition.RETURNS;
            return Condition.COOLANT;
        }
        if (grid.ready(2) == 0) {
            for (int i = 0; i < 4; i++) if (grid.state(2, i) == OrbitalGrid.State.LOW_POWER) return Condition.POWER;
            return Condition.PANELS;
        }
        return Condition.NO_ROUTE;
    }
    private boolean spend(int selected) {
        int n = Integer.bitCount(selected);
        int gas = nitrogen();
        if (n == 0 || !grid.pay(survey, selected, gas)) return false;
        if ((active & ~grid.routes()) != 0 && (active & ~selected) != 0) {
            reroutes++;
            if (level != null) lastReroute = level.getGameTime();
        }
        active = selected;
        cursor = (cursor + Math.max(1, n)) & 3;
        cost += (long) n * OrbitalGrid.POWER;
        used += (long) n * gas;
        load = n;
        cooling = cold() ? 4 : n;
        heat = 200 + 85 * n - (cold() ? 110 : 0);
        changed();
        return true;
    }

    private static int yieldOf(ItemStack chip, boolean resonant) {
        if (chip.is(ModItems.PHASE_CHIP.get())) return resonant ? 2 : 1;
        return chip.is(ModItems.CHARACTERIZED_CHIP.get()) ? (resonant ? 8 : 4) : 0;
    }
    @Override protected Condition operate(ServerLevel server) {
        if (server.dimension() != Level.END) return Condition.DIMENSION;
        if (!commissioned || !central) return Condition.BLUEPRINT;
        long now = server.getGameTime();
        if (nextPulse > now && nextPulse <= now + STEP) return condition;
        nextPulse = now + STEP;
        var harvested = grid.harvest(survey);
        if (harvested.accepted() > 0) {
            captured += harvested.accepted();
            changed();
            grid.scan(server, this, survey);
        }
        boolean res = resonant();
        if (res && harvested.overflow() > 0) {
            long nextFlux = Math.min(OrbitalPowerSnapshot.FLUX_CAPACITY, flux + harvested.overflow());
            if (nextFlux != flux) {
                flux = nextFlux;
                changed();
            }
        }
        var input = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        if (input == null || output == null) return Condition.BLUEPRINT;
        var chip = carrier.isEmpty() ? input.stock() : carrier;
        int count = yieldOf(chip, res);
        if (count == 0) return cycles > 0 && chip.isEmpty() ? Condition.COMPLETE : Condition.INPUT;
        var result = new ItemStack(ModItems.ORBITAL_BOARD.get(), count);
        if (!output.fits(result)) return Condition.OUTPUT;
        if (carrier.isEmpty() || progress < duration()) {
            if (grid.routes() == 0) return blocked();
            int selected = grid.select(requested(), cursor, ALL);
            if (!spend(selected)) return Condition.NO_ROUTE;
            if (carrier.isEmpty()) {
                carrier = input.pull(1);
                if (carrier.isEmpty()) throw new IllegalStateException("Orbital chip reservation changed");
                progress = 0;
            }
            progress += performance(Integer.bitCount(selected), cold()) * (res ? RESONANCE_SPEED : 1);
            if (progress < duration()) return Condition.RUNNING;
        }
        if (!output.put(result)) throw new IllegalStateException("Orbital circuit outlet changed");
        carrier = ItemStack.EMPTY;
        progress = duration();
        boards += count;
        cycles++;
        return Condition.COMPLETE;
    }
    @Override public Component statusDetail() {
        if (problem() != null && !operational()) return super.statusDetail();
        boolean res = resonant();
        return switch (condition) {
            case INPUT -> tr("orbit.feed");
            case OUTPUT -> tr("orbit.clear");
            case POWER -> tr("orbit.power");
            case COOLANT, RETURNS -> tr("orbit.refill");
            case ISOLATED, NO_ROUTE, PANELS -> tr("orbit.restore");
            case RUNNING -> res ? tr("orbit.live_resonant", yieldOf(carrier, true), grouped(flux))
                    : tr("orbit.live", Integer.bitCount(active), requested(), yieldOf(carrier, false), reroutes);
            case COMPLETE -> res ? tr("orbit.done_resonant", boards, grouped(flux))
                    : tr("orbit.done", boards, captured);
            default -> super.statusDetail();
        };
    }
    @Override public Component line(int line) {
        return switch (line) {
            case 0 -> tr("orbit.lanes", available(), requested());
            case 1 -> tr("orbit.draw", OrbitalGrid.POWER, nitrogen());
            case 2 -> tr("orbit.fins", fins(), Integer.bitCount(grid.tested()));
            case 3 -> tr(authorized ? "orbit.paired" : "orbit.local", boards);
            default -> activeCooling && !cold() ? tr("orbit.add")
                    : resonant() ? tr("orbit.resonant", grouped(flux))
                    : flux > 0 ? tr("orbit.flux", grouped(flux), grouped(OrbitalPowerSnapshot.FLUX_CAPACITY))
                    : tr("orbit.tip");
        };
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server && server.dimension() == Level.END) {
            StellarProgress.publishResonance(server, false);
            if (!planCopy.isEmpty()) OrbitalLinks.get(server).revoke(linkKey(), owner, worldPosition);
        }
        super.preRemoveSideEffects(pos, state);
        if (!carrier.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, carrier);
            carrier = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        grid.save(out);
        if (!carrier.isEmpty()) out.store("chip", ItemStack.CODEC, carrier);
        if (!planCopy.isEmpty()) out.store("orbital_plan", ItemStack.CODEC, planCopy);
        out.putBoolean("active_cooling", activeCooling);
        out.putBoolean("commissioned", commissioned);
        out.putBoolean("central", central);
        out.putInt("active", active);
        out.putInt("cursor", cursor);
        out.putInt("reroutes", reroutes);
        out.putInt("boards", boards);
        out.putLong("captured", captured);
        out.putLong("flux", flux);
        out.putLong("pulse_due", nextPulse);
        out.putLong("remote_until", remoteUntil);
        out.putLong("last_reroute", lastReroute);
        out.putIntArray("remote_lanes", remoteLanes);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        fleet.restore(clock);
        grid.load(in);
        carrier = in.read("chip", ItemStack.CODEC).filter(s -> yieldOf(s, false) > 0 && s.getCount() == 1).orElse(ItemStack.EMPTY);
        planCopy = in.read("orbital_plan", ItemStack.CODEC).filter(s -> s.is(ModItems.ORBITAL_PLAN.get())).orElse(ItemStack.EMPTY);
        progress = carrier.isEmpty() ? (cycles > 0 && progress > 0 ? duration() : 0) : Math.clamp(progress, 0, duration() - 1);
        activeCooling = in.getBooleanOr("active_cooling", false);
        commissioned = in.getBooleanOr("commissioned", false);
        central = in.getBooleanOr("central", false);
        boolean display = in.getBooleanOr("display", false);
        authorized = display && in.getBooleanOr("linked", false);
        clientResonant = display && in.getBooleanOr("resonant", false);
        active = in.getIntOr("active", 0) & ALL;
        cursor = in.getIntOr("cursor", 0) & 3;
        reroutes = Math.max(0, in.getIntOr("reroutes", 0));
        boards = Math.max(0, in.getIntOr("boards", 0));
        captured = Math.max(0, in.getLongOr("captured", 0));
        flux = Math.clamp(in.getLongOr("flux", 0), 0L, OrbitalPowerSnapshot.FLUX_CAPACITY);
        nextPulse = in.getLongOr("pulse_due", 0);
        remoteUntil = in.getLongOr("remote_until", 0);
        lastReroute = Math.max(-1L, in.getLongOr("last_reroute", -1L));
        var lanes = in.getIntArray("remote_lanes").orElse(null);
        if (lanes != null && lanes.length == 4) {
            for (int i = 0; i < 4; i++) remoteLanes[i] = Math.clamp(lanes[i], 0, COLD_LANES_PER_SECTOR);
        } else {
            int mask = in.getIntOr("remote_mask", 0) & ALL;
            for (int i = 0; i < 4; i++) remoteLanes[i] = (mask >> i) & 1;
        }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.remove("orbital_plan");
        tag.putBoolean("linked", authorized);
        tag.putBoolean("resonant", resonant());
        return tag;
    }
}
