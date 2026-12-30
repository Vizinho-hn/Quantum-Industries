package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.FissionPlant;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Survival sizes, thermal bounds, loss of water, persisted hold, shutdown circuit and cask. */
final class FissionRestart extends PlantRestart {
    private static final BlockPos BASE = ORIGIN.south(5);
    private FissionPlant plant, small;
    private ServiceHatch feed, spent, cask, tank, output;
    private int phase, since, sent;

    FissionRestart(ServerLevel level) { super(level); }

    private void water(ServiceHatch port, int amount) {
        try (var tx = Transaction.openRoot()) {
            var pipe = port.fluid(port.face());
            check(pipe.insert(FluidResource.of(Fluids.LAVA), 100, tx) == 0, "reject lava");
            check(pipe.insert(FluidResource.of(Fluids.WATER), amount, tx) == amount, "water supply");
            tx.commit();
        }
    }
    private void buildPlants() {
        small = build(BASE.above(21), ModBlocks.FISSION_PLANT.get(), FissionPlant.class, 0, false);
        check(small.efficiency() == 65 && small.ratedPower() == 104 * ServiceHatch.REACTOR_SCALE && small.fluidCost() == 25, "baseline");
        var basic = small.plan().scan(level, user.getUUID());
        water(basic.port(WATER_INLET), 1500);
        check(basic.port(MATERIAL_INLET).supply(new ItemStack(ModItems.FUEL_BUNDLE.get())), "basic");
        var medium = build(BASE.above(12), ModBlocks.FISSION_PLANT.get(), FissionPlant.class, 1, true);
        check(medium.fins() == 6 && medium.extra() == 4 && medium.configure(user, 6), "medium cooling");
        check(medium.ratedPower() == 320 * ServiceHatch.REACTOR_SCALE && medium.fluidCost() == 70, "medium output");
        plant = build(BASE, ModBlocks.FISSION_PLANT.get(), FissionPlant.class, 2, true);
        check(plant.plan().width() == 11 && plant.plan().height() == 9, "vessel");
        check(plant.configure(user, 7) && plant.configure(user, 6) && plant.efficiency() == 90, "hot side");
        check(plant.configure(user, 7) && plant.cold() == 296 && plant.efficiency() == 100, "peak");
        check(plant.curve().at(296) == 0 && plant.curve().at(999) == 100 && plant.idealLimit() == 56, "Carnot limits");
        check(plant.ratedPower() == 480 * ServiceHatch.REACTOR_SCALE && plant.fluidCost() == 95, "design values");
    }
    @Override protected void start() {
        user = player("Turbine");
        if (!resumed) buildPlants();
        else {
            small = (FissionPlant) level.getBlockEntity(BASE.above(21));
            plant = (FissionPlant) level.getBlockEntity(BASE);
        }
        user.setPos(BASE.south(2).getCenter());
        var ports = plant.plan().scan(level, user.getUUID());
        feed = ports.port(MATERIAL_INLET);
        spent = ports.port(MATERIAL_OUTLET);
        output = ports.port(FE_OUTLET);
        tank = ports.port(WATER_INLET);
        var bin = spent.getBlockPos().south();
        if (!resumed) {
            level.setBlockAndUpdate(bin, ModBlocks.DRY_CASK.get().defaultBlockState().setValue(HORIZONTAL_FACING, NORTH));
            check(feed.supply(new ItemStack(ModItems.FUEL_BUNDLE.get(), 2)), "fuel");
            water(tank, 475);
        }
        cask = (ServiceHatch) level.getBlockEntity(bin);
        if (!resumed) {
            cask.assign(user.getUUID());
            check(!cask.supply(new ItemStack(ModItems.SPENT_MATRIX.get())) && !cask.supply(new ItemStack(ModItems.FUEL_BUNDLE.get())),
                    "only sealed used bundles");
        } else {
            check(plant.needsReset() && plant.trips() == 1 && !plant.enabled() && plant.progress() == 25, "locked restart");
            check(plant.generated() == 12000L * ServiceHatch.REACTOR_SCALE && plant.used() == 475 && tank.water() == 0, "debits");
            check(output.energy() == 12000 * ServiceHatch.REACTOR_SCALE && feed.stock().getCount() == 1 && spent.product().isEmpty(), "hold balances");
            check(!plant.command(user, SMALLER), "fuel in use");
            water(tank, 7125);
        }
    }
    @Override protected boolean tick() {
        if (!resumed) {
            if (plant.needsReset() && ticks > 39) {
                check(plant.used() == 475 && plant.generated() == 12000L * ServiceHatch.REACTOR_SCALE && !plant.enabled(), "water interruption");
                return true;
            }
        } else {
            sent += output.extractEnergy(ServiceHatch.OUTLET_RATE);
            if (phase == 0 && ticks > 12) {
                check(plant.progress() == 25 && plant.command(user, START), "resume");
                phase++;
            } else if (phase == 1 && plant.progress() == 50) {
                place(BASE.south(), Blocks.REDSTONE_BLOCK);
                phase++;
            } else if (phase == 2 && plant.needsReset()) {
                check(plant.progress() == 50 && plant.generated() == 24000L * ServiceHatch.REACTOR_SCALE && plant.trips() == 2, "redstone shutdown");
                check(!plant.command(user, START), "latched signal");
                level.removeBlock(BASE.south(), false);
                check(plant.command(user, START), "explicit restart");
                phase++;
            } else if (phase == 3 && plant.cycles() == 1) {
                since = ticks;
                phase++;
            } else if (phase == 4 && ticks - since > 17) {
                check(small.cycles() == 1 && small.generated() == 31200L * ServiceHatch.REACTOR_SCALE && small.used() == 1500, "basic total");
                check(plant.generated() == 192000L * ServiceHatch.REACTOR_SCALE && plant.used() == 7600 && sent + output.energy() == 192000L * ServiceHatch.REACTOR_SCALE, "power and water");
                check(plant.condition() == Facility.Condition.WATER && feed.stock().getCount() == 1, "no second fuel");
                check(cask.stock().is(ModItems.SPENT_BUNDLE.get()) && cask.stock().getCount() == 1 &&
                        spent.product().isEmpty() && cask.comparator() == 1, "captured once");
                return true;
            }
        }
        if (ticks > 650) throw new AssertionError("stalled " + phase + " " + plant.condition() + " " + plant.progress());
        return false;
    }
}
