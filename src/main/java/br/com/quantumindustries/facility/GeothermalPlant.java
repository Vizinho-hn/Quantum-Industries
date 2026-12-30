package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** Wells over the lava sea of the Nether. The lake sets the power and is never spent, and the water goes around. */
public final class GeothermalPlant extends GeneratorFacility {
    private static final int DEPTH = 8, REACH = 2, SURVEY = 100, MINIMUM = 25;
    private int lava;
    private long measured = -1;
    private boolean homed;

    GeothermalPlant(BlockPos pos, BlockState state) { super(pos, state); }
    @Override public int fullCooling() { return 2 << tier; }
    @Override public int pulseFE() {
        return ServiceHatch.REACTOR_SCALE * switch (tier) { case 0 -> 300; case 1 -> 700; default -> 1400; } * percent() / 100;
    }
    /** Volume of the closed circuit. */
    @Override public int fluidCost() { return 4000 << tier; }
    @Override protected int fluidLoss() { return 0; }
    @Override public boolean locked() { return enabled; }
    @Override public int duration() { return 100; }
    @Override protected boolean keepsLoaded() { return level != null && level.dimension().equals(Level.NETHER); }
    public int lava() { return lava; }
    public int lake() { return 128 << tier; }
    public int percent() { return Math.min(100, 100 * lava / lake()); }
    public boolean homed() { return homed; }

    @Override protected Blueprint layout() {
        int r = 2 + tier, top = tier + 3;
        var b = new Blueprint.Builder(worldPosition, front(), 2 * r + 1, top + 1);
        var casing = ModBlocks.KILN_CASING.get();
        var band = ModBlocks.CONTAINMENT_BAND.get();
        var frame = ModBlocks.INVAR_FRAME.get();
        var fin = ModBlocks.COOLING_FIN.get();
        b.add(-r, 0, r, ModBlocks.WATER_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.FE_OUTLET.get(), EAST);
        for (int x = -r; x <= r; x++) for (int z = 0; z <= 2 * r; z++) {
            if (!b.free(x, 0, z)) continue;
            boolean edge = Math.abs(x) == r || z == 0 || z == 2 * r;
            b.add(x, 0, z, edge ? casing : x == 0 && z == r ? band : Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        // One turbine train for each size, stacked over the well.
        b.add(-1, 1, r, band);
        b.add(0, 1, r, casing);
        b.add(1, 1, r, band);
        for (int y = 2; y <= 2 + tier; y++) {
            b.add(-1, y, r, ModBlocks.STEAM_DRUM.get(), SOUTH);
            b.add(0, y, r, ModBlocks.TURBINE_STAGE.get(), SOUTH);
            b.add(1, y, r, ModBlocks.STEAM_RETURN.get(), SOUTH);
        }
        for (int z : new int[]{0, 2 * r}) {
            for (int side : new int[]{-r, r}) for (int y = 1; y <= top; y++) b.add(side, y, z, frame);
            for (int x = 1 - r; x < r; x++) b.add(x, top, z, frame);
        }
        for (int z = 1; z < 2 * r; z++) b.add(0, top, z, z == r ? band : frame);
        for (int side : new int[]{-r, r}) for (int z : new int[]{r - 1, r + 1}) {
            if (z < r || tier == 2) b.add(side, 1, z, fin);
            else b.extra(side, 1, z, fin);
            if (tier == 2) b.extra(side, 2, z, fin);
        }
        return b.build();
    }

    /** Sources below the platform and around it. */
    private int measure(ServerLevel server) {
        if (!server.dimension().equals(Level.NETHER)) return 0;
        int r = 2 + tier, reach = r + REACH, found = 0;
        var center = worldPosition.relative(front().getOpposite(), r);
        for (var pos : BlockPos.betweenClosed(center.offset(-reach, -DEPTH, -reach), center.offset(reach, -1, reach))) {
            if (!server.hasChunkAt(pos)) continue;
            var fluid = server.getFluidState(pos);
            if (fluid.is(FluidTags.LAVA) && fluid.isSource()) found++;
        }
        return found;
    }
    @Override protected void sample() {
        super.sample();
        if (!(level instanceof ServerLevel server)) return;
        long now = server.getGameTime();
        if (measured >= 0 && now >= measured && now - measured < SURVEY) return;
        measured = now;
        int found = measure(server);
        boolean link = HomeGrid.linked(server, owner);
        if (found != lava || link != homed) {
            lava = found;
            homed = link;
            changed();
        }
    }
    @Override public boolean command(net.minecraft.server.level.ServerPlayer user, Action action) {
        // A new size or a new start reads another lake.
        if (action == Action.START || action == Action.SMALLER || action == Action.LARGER) measured = -1;
        return super.command(user, action);
    }
    @Override protected Condition pulse(ServerLevel server) {
        if (!server.dimension().equals(Level.NETHER)) return Condition.DIMENSION;
        if (percent() < MINIMUM) return Condition.MAGMA;
        var block = checkSupply(server);
        if (block != null) return block;
        generate();
        if (progress >= duration()) { cycles++; progress = 0; }
        return Condition.RUNNING;
    }
    @Override public Component statusDetail() {
        if (problem() == null && condition == Condition.DIMENSION) return tr("geothermal.nether");
        if (problem() == null && condition == Condition.MAGMA) return tr("geothermal.shallow", lava, lake() * MINIMUM / 100);
        if (problem() == null && condition == Condition.WATER) return tr("geothermal.fill", fluidCost() / 1000);
        return super.statusDetail();
    }
    @Override public Component line(int i) {
        return switch (i) {
            case 0 -> tr("geothermal.lake", Math.min(lava, lake()), lake(), percent());
            case 1 -> tr("geothermal.loop", fluidCost() / 1000);
            case 2 -> tr(homed ? "geothermal.home" : "geothermal.no_home");
            case 3 -> tr("geothermal.total", grouped(generated()));
            default -> tr("geothermal.help");
        };
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("lava", lava);
        out.putBoolean("homed", homed);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        lava = Math.max(0, in.getIntOr("lava", 0));
        homed = in.getBooleanOr("homed", false);
        measured = -1;
        progress = Math.clamp(progress / 5, 0, duration() / 5 - 1) * 5;
    }
}
