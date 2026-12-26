package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.CoreReactor;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** One small batch, a partially processed tall furnace across restart, then a shared export budget. */
final class ReactorRestart extends RestartScene {
    private static final BlockPos BASE = ORIGIN.south(5).west();
    private static final BlockPos SMALL = BASE.above(12);
    private CoreReactor unit, small;
    private FakePlayer user;
    private ServiceHatch inlet, tank, outlet, residue, sink;
    private int phase, timer, taken, previous;
    private boolean fedByCable;

    ReactorRestart(ServerLevel level) { super(level); }
    private CoreReactor build(BlockPos pos, int tier) {
        user.setPos(pos.south(2).getCenter());
        place(pos, ModBlocks.CORE_REACTOR.get());
        CoreReactor site = (CoreReactor) level.getBlockEntity(pos);
        for (int i = 0; i <= tier; i++) {
            if (i > 0) check(site.command(user, LARGER), "select tier");
            check(site.plan().width() == 7 + i * 2 && site.plan().height() == 5 + i * 2, "scale");
            check(site.pulseFE() * site.pulses() == ServiceHatch.REACTOR_SCALE * new int[]{32000, 52200, 76800}[i], "yield");
        }
        for (var line : site.plan().materials().entrySet()) {
            int left = line.getValue();
            while (left > 0) {
                check(user.getInventory().add(new ItemStack(line.getKey(), Math.min(left, 64))), "parts");
                left -= 64;
            }
        }
        for (int y = 0; y < site.plan().height(); y++) check(site.plan().build(user, y, false, 256) > 0, "assemble " + y);
        check(site.command(user, START), "formation");
        check(user.getInventory().isEmpty(), "exact bill in survival");
        return site;
    }
    private void fill(ServiceHatch port, int amount) {
        var pipe = level.getCapability(Capabilities.Fluid.BLOCK, port.getBlockPos(), WEST);
        check(pipe != null && level.getCapability(Capabilities.Fluid.BLOCK, port.getBlockPos(), EAST) == null, "oriented plumbing");
        int before = port.water();
        try (var tx = Transaction.openRoot()) {
            check(pipe.insert(FluidResource.of(Fluids.LAVA), amount, tx) == 0, "reject lava");
            check(pipe.insert(FluidResource.of(Fluids.WATER), amount, tx) == amount, "simulate");
        }
        check(port.water() == before, "simulation restored");
        try (var tx = Transaction.openRoot()) {
            check(pipe.insert(FluidResource.of(Fluids.WATER), amount, tx) == amount, "supply water");
            check(pipe.extract(FluidResource.of(Fluids.WATER), 1, tx) == 0, "one way");
            tx.commit();
        }
    }
    @Override protected void start() {
        user = player("KilnKeeper");
        user.setPos(BASE.south(2).getCenter());
        if (resumed) {
            unit = (CoreReactor) level.getBlockEntity(BASE);
            small = (CoreReactor) level.getBlockEntity(SMALL);
        } else {
            small = build(SMALL, 0);
            var ports = small.plan().scan(level, user.getUUID());
            check(ports.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CORE_CHARGE.get())), "small charge");
            fill(ports.port(WATER_INLET), 1000);
            unit = build(BASE, 2);
            check(unit.fins() == 4 && unit.pulseTicks() == 10 && unit.ratedPower() == 240 * ServiceHatch.REACTOR_SCALE, "throttling");
            check(unit.command(user, MODE), "demand full");
        }
        var ports = unit.plan().scan(level, user.getUUID());
        inlet = ports.port(MATERIAL_INLET);
        tank = ports.port(WATER_INLET);
        outlet = ports.port(FE_OUTLET);
        residue = ports.port(MATERIAL_OUTLET);
        if (!resumed) {
            check(inlet.supply(new ItemStack(ModItems.CORE_CHARGE.get(), 2)), "feed");
            fill(tank, 451);
        } else {
            check(unit.needsReset() && !unit.enabled() && unit.progress() == 20 && unit.used() == 400, "preserved stop");
            check(tank.water() == 51 && outlet.energy() == 9600 * ServiceHatch.REACTOR_SCALE && unit.generated() == 9600L * ServiceHatch.REACTOR_SCALE, "persisted supplies");
            check(inlet.stock().getCount() == 1 && residue.product().isEmpty(), "no duplicate");
            check(!unit.command(user, SMALLER), "in-flight size locked");
            var other = player("Intruder");
            other.setPos(BASE.getCenter());
            check(!unit.command(other, START), "ownership");
            fill(tank, 2800);
        }
    }

    private boolean initial() {
        if (phase == 0 && ticks >= 15) {
            check(unit.condition() == Facility.Condition.DISSIPATION && unit.progress() == 0 && inlet.stock().getCount() == 2,
                    "inadequate fins preserve both charges");
            check(user.getInventory().add(new ItemStack(ModBlocks.COOLING_FIN.get(), 4)), "extra fins");
            check(unit.plan().build(user, 8, true, 8) == 4, "full assembly");
            phase++;
        }
        if (phase == 1 && unit.needsReset()) {
            check(unit.progress() == 20 && unit.used() == 400 && unit.generated() == 9600L * ServiceHatch.REACTOR_SCALE && tank.water() == 51, "four pulses");
            check(!unit.enabled() && unit.fins() == 8 && unit.ratedPower() == 480 * ServiceHatch.REACTOR_SCALE && unit.heat() > 0, "full cooling");
            phase++;
        }
        if (phase < 2 || small.cycles() == 0) return false;
        check(unit.progress() == 20 && unit.used() == 400 && unit.generated() == outlet.energy(), "frozen");
        var p = small.plan().scan(level, user.getUUID());
        check(small.used() == 1000 && small.generated() == 32000L * ServiceHatch.REACTOR_SCALE && p.port(FE_OUTLET).energy() == 32000 * ServiceHatch.REACTOR_SCALE, "small batch measured");
        check(p.port(MATERIAL_OUTLET).takeProduct(1).is(ModItems.SPENT_MATRIX.get()), "single residue");
        check(p.port(MATERIAL_INLET).stock().isEmpty() && p.port(MATERIAL_OUTLET).product().isEmpty(), "small batch accounted");
        return true;
    }

    @Override protected boolean tick() {
        if (!resumed) return initial();
        if (phase == 0 && ticks >= 15) {
            check(unit.progress() == 20 && unit.needsReset() && unit.condition() == Facility.Condition.RESUME, "manual rearm only");
            check(unit.command(user, START), "manual rearm");
            phase++;
        } else if (phase == 1 && unit.progress() >= 35) {
            place(BASE.north(3).above(2), Blocks.COBBLESTONE);
            phase++;
        } else if (phase == 2 && unit.needsReset()) {
            check(unit.problem().pos().equals(BASE.north(3).above(2)), "interior obstruction");
            int progress = unit.progress();
            check(!unit.command(user, START) && unit.progress() == progress, "unsafe start rejected");
            level.removeBlock(BASE.north(3).above(2), false);
            check(unit.command(user, START), "clear obstruction");
            phase++;
        } else if (phase == 3 && unit.needsReset()) {
            check(outlet.energy() == 62400 * ServiceHatch.REACTOR_SCALE && unit.used() == 2600 && tank.water() == 651 && unit.progress() == 130, "saturation before debit");
            var output = outlet.getBlockPos();
            check(outlet.electric(WEST) == null && outlet.electric(EAST) != null, "oriented outlet");
            try (var tx = Transaction.openRoot()) {
                check(outlet.electric(EAST).insert(128, tx) == 0, "no reverse flow");
                check(outlet.electric(EAST).extract(Integer.MAX_VALUE, tx) == ServiceHatch.OUTLET_RATE, "simulate budget");
            }
            taken = outlet.extractEnergy(430);
            check(taken == 430, "budget restored");
            level.setBlockAndUpdate(output.east(2), ModBlocks.FE_INLET.get().defaultBlockState().setValue(HORIZONTAL_FACING, WEST));
            sink = (ServiceHatch) level.getBlockEntity(output.east(2));
            place(output.east(), ModBlocks.INSULATED_CONDUIT.get());
            outlet.tick();
            int rest = outlet.extractEnergy(ServiceHatch.OUTLET_RATE);
            taken += rest;
            check(62400 * ServiceHatch.REACTOR_SCALE - outlet.energy() == ServiceHatch.OUTLET_RATE && outlet.extractEnergy(1) == 0, "cable and capability share one tick");
            check(sink.energy() <= 82, "no double spend");
            timer = ticks;
            phase++;
        } else if (phase == 4) {
            if (sink.energy() > previous) fedByCable = true;
            previous = sink.energy();
            taken += outlet.extractEnergy(ServiceHatch.OUTLET_RATE);
            if (ticks - timer < 60) return false;
            check(fedByCable && previous > 0 && outlet.energy() == 62400 * ServiceHatch.REACTOR_SCALE - 61 * ServiceHatch.OUTLET_RATE, "cabled transfer " + previous + " " + outlet.energy());
            check(unit.command(user, START), "restart after export");
            phase++;
        } else if (phase == 5 && unit.cycles() == 1) {
            check(unit.generated() == 76800L * ServiceHatch.REACTOR_SCALE && unit.used() == 3200 && tank.water() == 51, "final balance");
            check(outlet.energy() + sink.energy() + taken <= unit.generated(), "transport cannot manufacture FE");
            check(residue.product().getCount() == 1 && residue.takeProduct(1).is(ModItems.SPENT_MATRIX.get()), "one spent matrix");
            check(inlet.stock().getCount() == 1 && unit.progress() == 0, "one feed left");
            check(unit.command(user, MODE), "redstone profile");
            timer = ticks;
            phase++;
        } else if (phase == 6 && ticks - timer >= 12) {
            check(unit.condition() == Facility.Condition.IDLE && !unit.needsReset() && inlet.stock().getCount() == 1, "idle before consumption");
            return true;
        }
        return false;
    }
}
