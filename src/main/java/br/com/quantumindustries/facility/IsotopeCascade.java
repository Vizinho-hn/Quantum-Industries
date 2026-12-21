package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** Parallel collectors. Wind in the End is fictional. The peaks illustrate nominal mass resolution. */
public final class IsotopeCascade extends Facility implements OperatingCurve.Instrument {
    public static final int WATER = 12, WIND = 13;
    private static final int[] OFFSET = {-25, -20, -15, -10, -5, 0, 5, 10, 15, 20, 25};
    private boolean wind, coolingEnabled;
    private int cylinders, batch, water, madeWater, madeWind, exposed;
    private long consumedWater;

    IsotopeCascade(BlockPos pos, BlockState state) { super(pos, state); }
    public static int settingsCount() { return OFFSET.length; }
    public int lanes() { return tier + 1; }
    public int collectors() { return exposed; }
    public boolean stellar() { return wind; }
    public int batch() { return batch; }
    public int water() { return water; }
    public long consumedWater() { return consumedWater; }
    public int produced(boolean helium) { return helium ? madeWind : madeWater; }
    public int finLimit() { return 2 * lanes(); }
    public boolean cold() { return coolingEnabled && fins() == finLimit(); }
    @Override public boolean adjustableCooling() { return true; }
    @Override public boolean coolingEnabled() { return coolingEnabled; }
    @Override public int settings() { return settingsCount(); }
    @Override public int tiers() { return 3; }
    @Override public int duration() { return wind ? 9600 : 2400; }
    @Override public boolean locked() { return enabled || batch != 0; }
    @Override public boolean hasClear() { return !enabled && batch > 0; }
    @Override public List<ItemStack> workInProgress() {
        return batch == 0 ? List.of() : List.of(new ItemStack(ModItems.EMPTY_CYLINDER.get(), batch));
    }
    public static ItemStack product(boolean helium, int count) {
        return new ItemStack(helium ? ModItems.HELIUM3_CYLINDER.get() : ModItems.DEUTERIUM_CYLINDER.get(), count);
    }
    public int energyStep(int n) { return 72 + (wind ? 112 : 64) * n; }
    public int coolantStep(int n) { return (wind ? 4 : 2) * n * (cold() ? 2 : 1); }
    public int waterStep(int n) { return wind ? 0 : 125 * n; }
    public int steps() { return Math.ceilDiv(duration(), curve().percent()); }
    // Approximate a single peak by a Gaussian. All abscissae are hundredths of nominal m/z.
    public static int response(int delta, boolean cold) {
        double x = delta / (cold ? 23d : 31d);
        return (int) Math.round((cold ? 100 : 90) * Math.exp(-.5 * x * x));
    }
    public static OperatingCurve model(int index, boolean cold, boolean wind) {
        int peak = wind ? 300 : 200;
        int x = peak + OFFSET[Math.clamp(index, 0, OFFSET.length - 1)];
        return new OperatingCurve(peak - 75, peak + 75, x, tr("iso.mass", x), v -> response(v - peak, cold));
    }
    @Override public OperatingCurve curve() { return model(mode, cold(), wind); }
    @Override protected boolean option(ServerPlayer user, int code) {
        if (code < settings()) mode = code;
        else if (code == settings()) coolingEnabled = !coolingEnabled;
        else if ((code == WATER || code == WIND) && batch == 0) {
            wind = code == WIND;
            progress = 0;
        } else return false;
        return true;
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        var empties = workInProgress().getFirst();
        batch = progress = 0;
        user.getInventory().placeItemBackInInventory(empties);
        return true;
    }

    @Override protected Blueprint layout() {
        int r = 2 + tier, cap = 4 + tier;
        var b = new Blueprint.Builder(worldPosition, front(), 2 * r + 1, 5, cap + 1, 0);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        b.add(0, 0, 4, ModBlocks.WATER_INLET.get(), NORTH);
        b.add(-r, 0, 2, ModBlocks.FE_INLET.get(), WEST);
        b.add(r, 0, 2, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        for (int x = -r; x <= r; x++) {
            for (int z = 0; z <= 4; z++)
                if (b.free(x, 0, z) && (z == 0 || z >= 2 || Math.abs(x) == r || Math.abs(x) <= tier)) b.add(x, 0, z, frame);
            if (Math.abs(x) != r) b.add(x, cap - 1, 3, frame);
        }
        for (int side : new int[]{-1, 1}) {
            for (int y = 1; y < cap; y++) {
                b.add(side * r, y, 3, frame);
                if (y <= lanes()) b.extra(side * r, y, 2, ModBlocks.COOLING_FIN.get());
            }
        }
        for (int i = 0; i < lanes(); i++) {
            int x = 2 * i - tier;
            for (int y = 1; y < cap; y++) {
                b.add(x, y, 2, ModBlocks.MASS_STAGE.get(), SOUTH);
                b.air(x, y, 1);
            }
            b.add(x, cap, 2, ModBlocks.WIND_COLLECTOR.get(), SOUTH);
        }
        return b.build();
    }
    private int countSky(ServerLevel server) {
        if (server.dimension() != Level.END) return 0;
        int available = 0;
        var center = worldPosition.relative(front().getOpposite(), 2).above(4 + tier);
        for (int i = 0; i < lanes(); i++) {
            var p = center.relative(front().getCounterClockWise(), 2 * i - tier);
            if (server.hasChunkAt(p) && server.getBlockState(p).is(ModBlocks.WIND_COLLECTOR.get())
                    && server.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) == p.getY() + 1) available++;
        }
        return available;
    }
    @Override protected void sample() {
        super.sample();
        var tank = port(WATER_INLET);
        var input = port(MATERIAL_INLET);
        int w = tank == null ? 0 : tank.water();
        int n = input == null ? 0 : input.stock().getCount();
        int sky = level instanceof ServerLevel server ? countSky(server) : 0;
        if (w != water || n != cylinders || sky != exposed) {
            water = w;
            cylinders = n;
            exposed = sky;
            changed();
        }
    }
    @Override protected Condition operate(ServerLevel server) {
        if (server.hasNeighborSignal(worldPosition)) return Condition.HALTED;
        if (wind && server.dimension() != Level.END) return Condition.DIMENSION;
        if (wind && exposed < Math.max(1, batch)) return Condition.ISOLATED;
        var feed = port(MATERIAL_INLET);
        if (batch == 0 && !feed.stock().is(ModItems.EMPTY_CYLINDER.get()))
            return progress == duration() && cylinders == 0 ? Condition.COMPLETE : Condition.INPUT;
        int n = batch == 0 ? Math.min(wind ? exposed : lanes(), cylinders) : batch;
        var result = product(wind, n);
        var outlet = port(MATERIAL_OUTLET);
        if (!outlet.fits(result)) return Condition.OUTPUT;
        int fe = energyStep(n), gas = coolantStep(n), flow = waterStep(n);
        if (water < flow) return Condition.WATER;
        var hold = payment(fe, gas);
        if (hold != null) return hold;
        if (batch == 0) {
            if (feed.pull(n).isEmpty()) return Condition.INPUT;
            batch = n;
            progress = 0;
            changed();
        }
        if (flow > 0 && !port(WATER_INLET).consumeWater(flow)) return Condition.WATER;
        consumedWater += flow;
        pay(fe, gas);
        progress = Math.min(duration(), progress + curve().percent());
        if (progress < duration()) return Condition.RUNNING;
        if (!outlet.put(result)) throw new IllegalStateException("Cylinder output changed");
        if (wind) madeWind += n;
        else madeWater += n;
        cycles++;
        batch = 0;
        return Condition.COMPLETE;
    }
    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        return switch (condition) {
            case HALTED -> enabled ? tr("line.signal") : super.statusDetail();
            case INPUT -> tr("iso.empty");
            case OUTPUT -> tr("iso.blocked");
            case WATER -> tr("iso.dry");
            case ISOLATED -> tr("iso.sky", exposed, Math.max(1, batch));
            case DIMENSION -> tr("iso.end");
            case RUNNING -> tr(wind ? "iso.capture" : "iso.separate", batch,
                    Math.ceilDiv(duration() - progress, curve().percent()) * interval());
            default -> super.statusDetail();
        };
    }
    @Override public Component line(int index) {
        int n = batch == 0 ? lanes() : batch;
        return switch (index) {
            case 0 -> tr(wind ? "iso.he" : "iso.d", batch, lanes());
            case 1 -> tr(wind ? "iso.wind" : "iso.water", wind ? exposed : water, cylinders);
            case 2 -> tr("iso.step", energyStep(n), coolantStep(n), waterStep(n));
            case 3 -> tr("iso.yield", madeWater, madeWind, fins(), finLimit());
            default -> tr("iso.tip", wind ? 300 : 200);
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && batch > 0) {
            Block.popResource(server, pos, workInProgress().getFirst());
            batch = 0;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("stellar", wind);
        out.putBoolean("refrigerated", coolingEnabled);
        out.putInt("batch", batch);
        out.putInt("empty_cylinders", cylinders);
        out.putInt("reservoir", water);
        out.putInt("exposed", exposed);
        out.putInt("deuterium", madeWater);
        out.putInt("helium3", madeWind);
        out.putLong("water_used", consumedWater);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        wind = in.getBooleanOr("stellar", false);
        coolingEnabled = in.getBooleanOr("refrigerated", false);
        batch = Math.clamp(in.getIntOr("batch", 0), 0, lanes());
        cylinders = Math.clamp(in.getIntOr("empty_cylinders", 0), 0, 64);
        water = Math.clamp(in.getIntOr("reservoir", 0), 0, WaterFeed.CAPACITY);
        exposed = Math.clamp(in.getIntOr("exposed", 0), 0, lanes());
        madeWater = Math.max(0, in.getIntOr("deuterium", 0));
        madeWind = Math.max(0, in.getIntOr("helium3", 0));
        consumedWater = Math.max(0, in.getLongOr("water_used", 0));
        progress = batch == 0 ? (progress == duration() ? duration() : 0) : Math.clamp(progress, 0, duration() - 1);
    }
}
