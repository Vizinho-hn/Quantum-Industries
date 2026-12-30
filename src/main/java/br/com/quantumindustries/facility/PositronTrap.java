package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** Closed, on-site positron spectroscopy. Only the measured chips can leave through a port. */
public final class PositronTrap extends Facility implements OperatingCurve.Instrument {
    public static final int AUTONOMY = 100;
    private static final int[] WINDOWS = {150, 175, 200, 225, 250, 300, 350, 400, 500, 600};
    public static final int LIFETIME_PS = 120;
    private ItemStack chips = ItemStack.EMPTY;
    private int confined, admitted, analyzed, lost, stock, stored, reserve;
    private long safeUntil, injected, flash;
    private boolean enhanced = true, paired, vented;

    PositronTrap(BlockPos pos, BlockState state) { super(pos, state); }

    public static int settingsCount() { return WINDOWS.length; }
    @Override public int settings() { return settingsCount(); }
    @Override public int tiers() { return 3; }
    @Override public int duration() { return 1800; }
    @Override public boolean locked() { return enabled || confined > 0 || !chips.isEmpty(); }
    @Override public boolean hasClear() { return !enabled && confined == 0 && !chips.isEmpty(); }
    @Override public List<ItemStack> workInProgress() { return List.of(chips.copy()); }
    public int radius() { return tier + 2; }
    public int capacity() { return 1 << tier; }
    public int confined() { return confined; }
    public int admitted() { return admitted; }
    public int analyzed() { return analyzed; }
    public int lost() { return lost; }
    public int reservedChips() { return chips.getCount(); }
    public int reserve() { return reserve; }
    public long injected() { return injected; }
    public long flash() { return flash; }
    public boolean paired() { return paired; }
    public int maxFins() { return 2 + 2 * tier; }
    public int workingFins() { return enhanced ? Math.min(maxFins(), fins()) : 0; }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return enhanced; }
    public int stability() { return 91 + 9 * workingFins() / maxFins(); }
    public int guardEnergy() { return (tier + 1) * 8; }
    public int guardGas() { return tier + 2; }
    public int workEnergy() { return (tier + 1) * (40 + mode * 6); }
    public int workGas() { return tier + 2 + workingFins(); }
    public int window() { return WINDOWS[mode]; }
    public int efficiency() { return performance(window(), stability()); }

    /** Fraction of an exponential lifetime distribution inside an ideal observation window. */
    public static double acceptance(int window) {
        return -Math.expm1(-Math.clamp(window, 0, 600) / (double) LIFETIME_PS);
    }
    public static int performance(int window, int stability) {
        return (int) Math.floor(Math.clamp(stability, 0, 100) * (acceptance(window) / acceptance(600)));
    }
    public static OperatingCurve model(int mode, int stability) {
        return new OperatingCurve(0, 600, WINDOWS[mode], tr("trap.window", WINDOWS[mode]), w -> performance(w, stability));
    }
    @Override public OperatingCurve curve() { return model(mode, stability()); }

    public BlockPos ringPosition() {
        return worldPosition.relative(front().getOpposite(), 13 + 8 * tier);
    }
    Synchrotron source(ServerLevel server) {
        var at = ringPosition();
        if (!server.hasChunkAt(at) || !(server.getBlockEntity(at) instanceof Synchrotron ring)
                || ring.isRemoved() || !ring.ownedBy(owner) || ring.tier() != tier
                || ring.front() != front().getOpposite() || !ring.trapPosition().equals(worldPosition)) return null;
        return ring;
    }
    // Called only by a paid, completed lap. Nothing is queued in a file or sent to an unloaded site.
    static void inject(ServerLevel server, Synchrotron ring, int batch) {
        var dest = ring.trapPosition();
        if (!server.hasChunkAt(dest) || !server.isPositionEntityTicking(dest)
                || !(server.getBlockEntity(dest) instanceof PositronTrap trap) || trap.isRemoved()
                || !trap.enabled || trap.confined > 0 || batch <= 0 || batch > trap.capacity()
                || trap.reservedChips() > batch || trap.source(server) != ring) return;
        trap.refresh(server);
        if (!trap.complete()) return;
        int upfront = AUTONOMY / 5;
        int fe = upfront * trap.guardEnergy(), gas = upfront * trap.guardGas();
        if (trap.payment(fe, gas) != null) return;
        trap.pay(fe, gas);
        trap.confined = batch;
        trap.admitted += batch;
        trap.vented = false;
        trap.injected = server.getGameTime();
        trap.safeUntil = trap.injected + AUTONOMY;
        trap.reserve = AUTONOMY;
        trap.progress = 0;
        trap.changed();
        server.playSound(null, dest, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .8f, .8f);
    }
    @Override protected Blueprint layout() {
        int r = radius(), end = 2 * r;
        var b = new Blueprint.Builder(worldPosition, front(), end + 1, end + 1);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        b.add(-r, 0, r, ModBlocks.FE_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        for (int y : new int[]{0, end}) {
            b.add(0, y, r, ModBlocks.TRAP_ELECTRODE.get(), SOUTH);
            for (int i = -r; i <= r; i++) for (int k = -r; k <= r; k++) {
                if (b.free(i, y, r + k) && (Math.abs(i) == r || Math.abs(k) == r
                        || i == 0 || k == 0 || Math.max(Math.abs(i), Math.abs(k)) == 1))
                    b.add(i, y, r + k, frame);
            }
        }
        for (int y = 1; y < end; y++) {
            b.air(0, y, r);
            for (int side : new int[]{-1, 1}) {
                b.add(side * r, y, 0, frame);
                b.add(side * r, y, end, frame);
                if (y < r) b.extra(side * r, y, r, ModBlocks.COOLING_FIN.get());
            }
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                var face = z == -1 ? SOUTH : z == 1 ? NORTH : x < 0 ? WEST : EAST;
                var part = y == 1 || y == end - 1 ? ModBlocks.TRAP_SOLENOID.get()
                        : x != 0 && z != 0 ? frame
                        : z == 1 ? ModBlocks.GRADUATED_LINER.get()
                        : y == r && z == 0 ? ModBlocks.GAMMA_DETECTOR.get() : ModBlocks.VACUUM_CELL.get();
                b.add(x, y, r + z, part, part == frame ? null : z == 1 ? SOUTH : face);
            }
        }
        for (int y = 1; y < r - 1; y++) b.add(0, y, end, frame);
        for (int z = r + 2; z < end; z++) b.add(0, r - 1, z, ModBlocks.PULSE_GUIDE.get(), WEST);
        b.add(0, r - 1, end, ModBlocks.PAIR_TARGET.get(), NORTH);
        return b.build();
    }

    @Override protected boolean option(ServerPlayer user, int code) {
        if (code == settings()) enhanced = !enhanced;
        else if (code < settings()) mode = code;
        else return false;
        return true;
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(chips);
        chips = ItemStack.EMPTY;
        progress = 0;
        return true;
    }
    private void discharge() {
        if (confined == 0) return;
        lost += confined;
        confined = 0;
        progress = reserve = 0;
        safeUntil = 0;
        vented = true;
        changed();
        if (level instanceof ServerLevel server)
            server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .55f, 1.35f);
    }
    @Override protected void stopped() { if (!enabled) discharge(); }
    @Override protected void sample() {
        super.sample();
        if (!(level instanceof ServerLevel server)) return;
        var feed = port(MATERIAL_INLET);
        var outlet = port(MATERIAL_OUTLET);
        int n = feed == null ? 0 : feed.stock().getCount();
        int o = outlet == null ? 0 : outlet.product().getCount();
        boolean link = source(server) != null;
        if (confined > 0 && (server.getGameTime() >= safeUntil
                || !survey.ready() && survey.fault() != Blueprint.Fault.UNLOADED)) discharge();
        int balance = confined == 0 ? 0 : (int) Math.clamp(safeUntil - server.getGameTime(), 0L, AUTONOMY);
        if (n != stock || o != stored || link != paired || balance != reserve) {
            stock = n;
            stored = o;
            paired = link;
            reserve = balance;
            changed();
        }
    }
    /** Time is measured in world ticks. Restoring a chunk never restores already spent hold time. */
    private boolean maintain(ServerLevel server) {
        long now = server.getGameTime();
        int missing = (int) Math.clamp((now + AUTONOMY - safeUntil) / 5L, 0L, 4L);
        while (missing > 0 && payment(guardEnergy() * missing, guardGas() * missing) != null) missing--;
        if (missing > 0) {
            pay(guardEnergy() * missing, guardGas() * missing);
            safeUntil += 5L * missing;
        }
        return safeUntil - now > AUTONOMY - 5;
    }
    @Override protected Condition operate(ServerLevel server) {
        if (confined == 0) {
            if (vented) return Condition.DISCHARGED;
            if (!paired) return Condition.NO_BEAM;
            var initial = payment(guardEnergy() * (AUTONOMY / 5), guardGas() * (AUTONOMY / 5));
            if (initial != null) return initial;
            return progress >= duration() ? Condition.COMPLETE : Condition.ARMED;
        }
        if (!maintain(server)) return Condition.RESERVE;
        var feed = port(MATERIAL_INLET);
        var outlet = port(MATERIAL_OUTLET);
        if (chips.isEmpty() && !feed.stock().is(ModItems.PHASE_CHIP.get())) return Condition.INPUT;
        int count = chips.isEmpty() ? Math.min(confined, feed.stock().getCount()) : reservedChips();
        if (count > confined) return Condition.INPUT;
        var result = new ItemStack(ModItems.CHARACTERIZED_CHIP.get(), count);
        if (!outlet.fits(result)) return Condition.OUTPUT;
        var hold = payment(workEnergy(), workGas());
        if (hold != null) return hold;
        if (chips.isEmpty()) {
            chips = feed.pull(count);
            if (chips.isEmpty()) return Condition.INPUT;
            progress = 0;
        }
        pay(workEnergy(), workGas());
        progress = Math.min(duration(), progress + efficiency());
        if (progress < duration()) return Condition.RUNNING;
        if (!outlet.put(result)) throw new IllegalStateException("Paired detector output changed");
        confined -= count;
        analyzed += count;
        cycles++;
        flash = server.getGameTime();
        chips = ItemStack.EMPTY;
        if (confined == 0) safeUntil = 0;
        server.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .7f, 1.55f);
        return Condition.COMPLETE;
    }

    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        return switch (condition) {
            case NO_BEAM -> tr("trap.dock", ringPosition().toShortString());
            case ARMED -> tr("trap.armed", capacity());
            case RUNNING -> tr("trap.count", reservedChips(), workingFins(), maxFins());
            case INPUT -> tr("trap.chips");
            case OUTPUT -> tr("trap.out");
            case RESERVE -> tr("trap.critical", reserve(), guardEnergy(), guardGas());
            case DISCHARGED -> tr("trap.dump", reservedChips());
            case COMPLETE -> tr("trap.done", analyzed);
            case POWER, COOLANT -> confined > 0 ? tr("trap.feed", workEnergy(), workGas())
                    : tr("trap.start", guardEnergy() * 20, guardGas() * 20);
            default -> super.statusDetail();
        };
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("trap.packets", confined, capacity(), reserve);
            case 1 -> tr("trap.stock", stock, reservedChips(), stored);
            case 2 -> tr("trap.stats", admitted, analyzed, lost);
            case 3 -> tr("trap.hold", guardEnergy(), guardGas());
            default -> confined > 0 ? tr("trap.risk", confined) : tr("trap.guide");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        discharge();
        if (!chips.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, chips);
            chips = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!chips.isEmpty()) out.store("specimens", ItemStack.CODEC, chips);
        out.putInt("confined", confined);
        out.putInt("admitted", admitted);
        out.putInt("analyzed", analyzed);
        out.putInt("lost", lost);
        out.putInt("stock", stock);
        out.putInt("stored", stored);
        out.putInt("reserve", reserve);
        out.putLong("safe_until", safeUntil);
        out.putLong("injected", injected);
        out.putLong("flash", flash);
        out.putBoolean("enhanced", enhanced);
        out.putBoolean("vented", vented);
        out.putBoolean("paired", paired);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        chips = in.read("specimens", ItemStack.CODEC)
                .filter(s -> s.is(ModItems.PHASE_CHIP.get()) && s.getCount() <= capacity()).orElse(ItemStack.EMPTY);
        confined = Math.clamp(in.getIntOr("confined", 0), 0, capacity());
        admitted = Math.max(0, in.getIntOr("admitted", 0));
        analyzed = Math.max(0, in.getIntOr("analyzed", 0));
        lost = Math.max(0, in.getIntOr("lost", 0));
        stock = Math.clamp(in.getIntOr("stock", 0), 0, 64);
        stored = Math.clamp(in.getIntOr("stored", 0), 0, 64);
        reserve = Math.clamp(in.getIntOr("reserve", 0), 0, AUTONOMY);
        safeUntil = in.getLongOr("safe_until", 0);
        injected = in.getLongOr("injected", 0);
        flash = in.getLongOr("flash", 0);
        enhanced = in.getBooleanOr("enhanced", true);
        vented = in.getBooleanOr("vented", false);
        paired = in.getBooleanOr("paired", false);
        progress = Math.clamp(progress, 0, chips.isEmpty() ? duration() : duration() - 1);
    }
}
