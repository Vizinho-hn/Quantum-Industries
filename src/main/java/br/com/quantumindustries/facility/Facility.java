package br.com.quantumindustries.facility;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public abstract class Facility extends BlockEntity implements MachineStatusInspectable {
    public enum Action { START, STOP, SMALLER, LARGER, PROJECT, BELOW, ABOVE, FIND, BUILD, FINS, MODE, ACCESS, CLEAR, DEPLOY, PAUSE, DOCK, SUPPLY }
    public enum Condition {
        BLUEPRINT, HALTED, IDLE, INPUT, OUTPUT, POWER, COOLANT, RETURNS, TEMP, RUNNING, COMPLETE, OWNER, LOST, LIMIT, NO_NETWORK, EXPORT, NO_RULE, ORDERING, WATER, SATURATED, DISSIPATION, RESUME, DIMENSION, CRYSTAL, AMBIGUOUS,
        NO_BEAM, ARMED, RESERVE, DISCHARGED, TRIPPED, ISOLATED, NO_ROUTE, PANELS, EVACUATING, CHILLING, STABILIZING, MAGMA;
        public Component text() { return tr("state." + name().toLowerCase(Locale.ROOT)); }
    }
    protected UUID owner;
    protected boolean enabled, projected;
    private boolean held, holdKnown;
    protected int tier, layer, mode;
    protected int progress, cycles, heat, load, cooling;
    protected long cost, used, clock;
    protected Condition condition = Condition.BLUEPRINT;
    protected Blueprint.Survey survey;
    private Blueprint plan;
    private final ConstructionCrew crew = new ConstructionCrew(this);
    public ConstructionCrew crew() { return crew; }
    private Direction orientation;
    private int matched, faults, fins, first = -1, charge, supply, empty, signal = -1;
    private Blueprint.Fault fault = Blueprint.Fault.OK;
    private long last = Long.MIN_VALUE, lastSend;
    private int wait;
    private boolean dirty;

    protected Facility(BlockPos pos, BlockState state) { super(ModBlocks.FACILITY_ENTITY.get(), pos, state); }
    public static Facility create(BlockPos pos, BlockState state) {
        return switch (((ConsoleBlock) state.getBlock()).type()) {
            case CALIBRATION_CHAMBER -> new Calibration(pos, state);
            case CABINET_CONSOLE -> new Cabinet(pos, state);
            case DISPATCH_YARD -> new DispatchYard(pos, state);
            case CORE_REACTOR -> new CoreReactor(pos, state);
            case CRYSTAL_REACTOR -> new CrystalReactor(pos, state);
            case GEOTHERMAL_PLANT -> new GeothermalPlant(pos, state);
            case SYNCHROTRON -> new Synchrotron(pos, state);
            case POSITRON_TRAP -> new PositronTrap(pos, state);
            case FISSION_PLANT -> new FissionPlant(pos, state);
            case MATRIOSHKA_BRAIN -> new MatrioshkaBrain(pos, state);
            case RECONSTRUCTION_CHAMBER -> new ReconstructionChamber(pos, state);
            case PRECISION_LINE -> new PrecisionLine(pos, state);
            case ISOTOPE_CASCADE -> new IsotopeCascade(pos, state);
            case FUSION_PLANT -> new FusionPlant(pos, state);
            case SORPTION_COLUMN -> new SorptionColumn(pos, state);
        };
    }
    public static Component tr(String key, Object... args) {
        return Component.translatable("gui.quantumindustries.facility." + key, args);
    }
    public boolean canUse(ServerPlayer player) {
        return !isRemoved() && player.isAlive() && player.mayBuild() && !player.isSpectator()
                && player.level() == level && player.distanceToSqr(worldPosition.getCenter()) <= 64
                && player.level().mayInteract(player, worldPosition) && (owner == null || player.getUUID().equals(owner));
    }
    public boolean bind(ServerPlayer user) {
        if (!canUse(user)) return false;
        if (owner == null) { owner = user.getUUID(); changed(); }
        return true;
    }
    public boolean ownedBy(UUID actor) { return actor != null && actor.equals(owner); }
    public Direction front() { return getBlockState().getValue(HORIZONTAL_FACING); }
    public String id() { return ((ConsoleBlock) getBlockState().getBlock()).type().name().toLowerCase(Locale.ROOT); }
    public int tier() { return tier; }
    public int layer() { return layer; }
    public int mode() { return mode; }
    public int matched() { return matched; }
    public int faults() { return faults; }
    public int fins() { return fins; }
    public int charge() { return charge; }
    /** Groups of three digits with a space, which reads the same in both languages. */
    public static String grouped(long value) { return String.format(java.util.Locale.ROOT, "%,d", value).replace(',', ' '); }
    public int supply() { return supply; }
    public int returns() { return empty; }
    public int heat() { return heat; }
    public int cooling() { return cooling; }
    public int load() { return load; }
    public int progress() { return progress; }
    public int cycles() { return cycles; }
    public long cost() { return cost; }
    public long used() { return used; }
    public Condition condition() { return condition; }
    public boolean complete() { return faults == 0 && matched == plan().required(); }
    public boolean enabled() { return enabled; }
    public boolean projected() { return projected; }
    /** Items held inside the controller, separate from the physical service hatches. */
    public java.util.List<ItemStack> workInProgress() { return java.util.List.of(); }
    public boolean running() { return condition == Condition.RUNNING; }
    public int comparator() { return running() ? 1 + (int) (13 * statusProgress()) : condition == Condition.COMPLETE ? 15 : 0; }
    public float displayStep(float partial) {
        return progress + (running() && level != null && level.isClientSide()
                ? Math.clamp(level.getGameTime() - lastSend + partial, 0, interval()) : 0);
    }
    public float motion(float partial) {
        return (clock % 7200) + (running() && level != null && level.isClientSide()
                ? Math.clamp(level.getGameTime() - lastSend + partial, 0, 10) : 0);
    }
    /** A layout change also invalidates any client-side selection of a cell in that layout. */
    protected final void invalidatePlan() { plan = null; }
    public Blueprint plan() {
        if (plan == null || orientation != front()) {
            orientation = front();
            plan = layout();
        }
        return plan;
    }
    public Blueprint.Cell problem() {
        return first < 0 || first >= plan().cells().size() ? null : plan().cells().get(first);
    }
    public Blueprint.Fault fault() { return fault; }
    public int tiers() { return 1; }
    public int settings() { return 1; }
    public boolean locked() { return enabled || progress > 0; }
    public boolean hasAccess() { return false; }
    public boolean hasClear() { return false; }
    public int duration() { return 100; }
    public abstract Component line(int index);
    protected abstract Blueprint layout();
    protected abstract Condition operate(ServerLevel server);
    protected boolean access(ServerPlayer user) { return false; }
    protected boolean clear(ServerPlayer user) { return false; }
    public final boolean configure(ServerPlayer user, int code) {
        if (!(level instanceof ServerLevel server) || code < 0 || code > 65535 || !bind(user) || !option(user, code)) return false;
        changed();
        send(server);
        return true;
    }
    protected boolean option(ServerPlayer user, int code) { return false; }
    protected void stopped() { }
    protected Condition resting() { return Condition.HALTED; }
    protected boolean eligible(ServerLevel server) { return true; }
    /** A commissioned redundant installation may run with individual modules isolated. */
    public boolean operational() { return complete(); }
    protected boolean allowed(ServerPlayer user, Action action) { return true; }
    protected void changed() { setChanged(); dirty = true; }
    protected ServiceHatch port(HatchBlock.Type type) { return survey == null ? null : survey.port(type); }

    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component statusDetail() {
        var error = problem();
        return error == null ? condition.text() : faultMessage(error, fault);
    }
    public static Component faultMessage(Blueprint.Cell error, Blueprint.Fault fault) {
        if (fault == Blueprint.Fault.OCCUPIED && error.block() == Blocks.AIR)
            return tr("fault.clearance", error.pos().toShortString());
        return tr("fault." + fault.name().toLowerCase(Locale.ROOT),
                error.block().getName(), error.pos().toShortString());
    }
    @Override public State statusState() {
        return switch (condition) {
            case RUNNING, EVACUATING, CHILLING, STABILIZING -> State.WORKING;
            case COMPLETE -> State.READY;
            case HALTED, IDLE, BLUEPRINT, ORDERING, ARMED -> State.IDLE;
            default -> State.BLOCKED;
        };
    }
    @Override public float statusProgress() { return Math.clamp(progress / (float) Math.max(1, duration()), 0f, 1f); }

    /** The client selects an action and a layer. Only the server determines blocks, poses, costs and positions. */
    public boolean command(ServerPlayer user, Action action) {
        if (!(level instanceof ServerLevel server) || !bind(user)) return false;
        return execute(user, action, server);
    }

    public boolean reactor() {
        return switch (((ConsoleBlock) getBlockState().getBlock()).type()) {
            case CORE_REACTOR, CRYSTAL_REACTOR, FUSION_PLANT, FISSION_PLANT, GEOTHERMAL_PLANT -> true;
            default -> false;
        };
    }

    public boolean remoteCommand(ServerPlayer user, Action action, br.com.quantumindustries.orders.RemotePanel remote) {
        if (!(level instanceof ServerLevel server) || remote.target() != this || !ownedBy(user.getUUID())
                || !reactor() || (action != Action.START && action != Action.STOP) || !remote.valid(user)) return false;
        return execute(user, action, server);
    }

    private boolean execute(ServerPlayer user, Action action, ServerLevel server) {
        if (action != Action.START && !allowed(user, action)) return false;
        if (crew.active() && switch (action) {
            case START, SMALLER, LARGER, BUILD, FINS, DEPLOY -> true;
            default -> false;
        }) return false;
        switch (action) {
            case DOCK -> {
                var bay = crew.dock();
                if (bay != null && bay.open(user)) return true;
                user.sendOverlayMessage(tr(bay == null ? "crew.dock" : "crew.private"));
                return false;
            }
            case SUPPLY -> {
                var bay = crew.accessibleDock(user);
                if (bay == null || complete()) return false;
                int moved = bay.supply(user, plan());
                user.sendOverlayMessage(tr("crew.transferred", moved));
                return moved > 0;
            }
            case DEPLOY -> {
                refresh(server);
                if (!crew.start(user, server)) return false;
            }
            case PAUSE -> {
                if (!crew.active()) return false;
                crew.stop();
            }
            case START -> {
                rescan();
                refresh(server);
                if (!operational() || !allowed(user, action) || !eligible(server)) { send(server); return false; }
                enabled = true;
                projected = false;
            }
            case STOP -> { enabled = false; stopped(); }
            case SMALLER, LARGER -> {
                int next = tier + (action == Action.LARGER ? 1 : -1);
                if (locked() || next < 0 || next >= tiers()) return false;
                tier = next;
                invalidatePlan();
                layer = 0;
            }
            case PROJECT -> projected = !projected;
            case BELOW, ABOVE -> layer = Math.floorMod(layer + (action == Action.ABOVE ? 1 : -1), plan().height());
            case FIND -> {
                rescan();
                refresh(server);
                if (problem() != null) layer = problem().layer();
                projected = true;
            }
            case BUILD, FINS -> {
                int made = plan().build(user, layer, action == Action.FINS, 256);
                user.sendOverlayMessage(tr("placed", made, layer));
            }
            case MODE -> mode = (mode + 1) % settings();
            case ACCESS -> { return access(user); }
            case CLEAR -> { if (!clear(user)) return false; }
        }
        wait = 0;
        refresh(server);
        if (operational() && !enabled) condition = resting();
        changed();
        send(server);
        return true;
    }

    protected Blueprint.Survey inspect(ServerLevel server) { return plan().scan(server, owner); }
    /** Drops any remembered topology before the next survey. */
    protected void rescan() { }
    protected final void refresh(ServerLevel server) {
        survey = inspect(server);
        int index = survey.problem() == null ? -1 : plan().cells().indexOf(survey.problem());
        dirty |= first != index || matched != survey.matched() || fins != survey.fins()
                || faults != survey.faults() || fault != survey.fault();
        first = index;
        matched = survey.matched();
        faults = survey.faults();
        fins = survey.fins();
        fault = survey.fault();
        if (!survey.ready()) condition = Condition.BLUEPRINT;
        sample();
    }
    protected void sample() {
        var battery = port(FE_INLET);
        var tank = port(CRYOGENIC_INLET);
        setReadings(battery == null ? 0 : battery.energy(), tank == null ? 0 : tank.coolant(),
                tank == null ? 0 : tank.product().getCount());
    }
    protected final void setReadings(int fe, int amount, int returns) {
        dirty |= charge != fe || supply != amount || empty != returns;
        charge = fe;
        supply = amount;
        empty = returns;
    }
    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        long now = server.getGameTime();
        if (last == now) return;
        last = now;
        if (keepsLoaded() && (!holdKnown || held != enabled)) {
            ChunkKeeper.hold(server, worldPosition, enabled);
            held = enabled;
            holdKnown = true;
        }
        var before = condition;
        if (crew.due(now)) crew.tick(server);
        if (wait-- <= 0 || survey == null) {
            refresh(server);
            if (operational()) {
                if (!enabled) condition = resting();
                else condition = operate(server);
            }
            if (!running()) stopped();
            sample();
            wait = interval() - 1;
        }
        if (running()) clock++;
        if (heat > 0 && !running() && !leaking()) { heat = Math.max(0, heat - 2); changed(); }
        if (condition != before || (dirty || running()) && now - lastSend >= 5) send(server);
    }
    /** Passive cooling stops while warm air enters. */
    protected boolean leaking() { return false; }
    /** While enabled, the console keeps its own area running without a player nearby. */
    protected boolean keepsLoaded() { return false; }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (keepsLoaded() && level instanceof ServerLevel server) ChunkKeeper.hold(server, pos, false);
    }
    protected int interval() { return enabled ? 5 : 15; }
    private void send(ServerLevel server) {
        lastSend = server.getGameTime();
        dirty = false;
        int next = comparator();
        if (next != signal) {
            signal = next;
            server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** All consuming steps check both devices first. Never count a cylinder before its empty has room. */
    protected final Condition payment(int fe, int nitrogen) {
        var battery = port(FE_INLET);
        var tank = port(CRYOGENIC_INLET);
        if (fe > 0 && (battery == null || battery.energy() < fe)) return Condition.POWER;
        if (nitrogen > 0 && (tank == null || !tank.available(nitrogen)))
            return tank != null && tank.coolant() >= nitrogen ? Condition.RETURNS : Condition.COOLANT;
        return null;
    }
    protected final void pay(int fe, int nitrogen) {
        if (fe > 0) port(FE_INLET).draw(fe);
        if (nitrogen > 0) port(CRYOGENIC_INLET).cool(nitrogen);
        cost += fe;
        used += nitrogen;
        changed();
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.store("owner", UUIDUtil.CODEC, owner);
        crew.save(out);
        out.putBoolean("enabled", enabled);
        out.putBoolean("projected", projected);
        out.putInt("tier", tier);
        out.putInt("layer", layer);
        out.putInt("mode", mode);
        out.putInt("progress", progress);
        out.putInt("cycles", cycles);
        out.putInt("heat", heat);
        out.putLong("cost", cost);
        out.putLong("used", used);
        out.putLong("clock", clock);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        // Progress packets carry a full display tag even when the drawing has not changed.
        boolean display = in.getBooleanOr("display", false);
        int nextTier = Math.clamp(in.getIntOr("tier", 0), 0, tiers() - 1);
        if (!display || nextTier != tier) invalidatePlan();
        survey = null;
        wait = 0;
        enabled = in.getBooleanOr("enabled", false);
        projected = in.getBooleanOr("projected", false);
        tier = nextTier;
        layer = Math.clamp(in.getIntOr("layer", 0), 0, plan().height() - 1);
        mode = Math.clamp(in.getIntOr("mode", 0), 0, settings() - 1);
        progress = Math.max(0, in.getIntOr("progress", 0));
        cycles = Math.max(0, in.getIntOr("cycles", 0));
        heat = Math.clamp(in.getIntOr("heat", 0), 0, 1000);
        cost = Math.max(0, in.getLongOr("cost", 0));
        used = Math.max(0, in.getLongOr("used", 0));
        clock = in.getLongOr("clock", 0);
        crew.load(in, display);
        if (!display) {
            owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
            return;
        }
        matched = in.getIntOr("matched", 0);
        faults = in.getIntOr("faults", 0);
        first = in.getIntOr("first", -1);
        fault = Blueprint.Fault.values()[Math.clamp(in.getIntOr("fault", 0), 0, Blueprint.Fault.values().length - 1)];
        condition = Condition.values()[Math.clamp(in.getIntOr("condition", 0), 0, Condition.values().length - 1)];
        fins = in.getIntOr("fins", 0);
        charge = in.getIntOr("charge", 0);
        supply = in.getIntOr("supply", 0);
        empty = in.getIntOr("empty", 0);
        load = in.getIntOr("load", 0);
        cooling = in.getIntOr("cooling", 0);
        lastSend = in.getLongOr("sample", 0);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = saveCustomOnly(registry);
        tag.remove("owner");
        tag.putBoolean("display", true);
        crew.display(tag);
        tag.putInt("matched", matched);
        tag.putInt("faults", faults);
        tag.putInt("first", first);
        tag.putInt("fault", fault.ordinal());
        tag.putInt("condition", condition.ordinal());
        tag.putInt("fins", fins);
        tag.putInt("charge", charge);
        tag.putInt("supply", supply);
        tag.putInt("empty", empty);
        tag.putInt("load", load);
        tag.putInt("cooling", cooling);
        tag.putLong("sample", lastSend);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
