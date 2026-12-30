package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.IsotopeCascade;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

final class IsotopeRestart extends PlantRestart {
    private static final BlockPos LID = ORIGIN.north(2).above(7);
    private IsotopeCascade column;
    private ServiceHatch feed, gas, power, water, outlet;
    private int phase, moment, frozen;
    private long cost;
    IsotopeRestart(ServerLevel overworld) { super(overworld.getServer().getLevel(Level.END)); }
    @Override protected void start() { level.setChunkForced(0, 0, true); }
    private void fill(int mb) {
        check(water.fluid(Direction.SOUTH) == null, "inlet face");
        try (var tx = Transaction.openRoot()) {
            var pipe = water.fluid(water.face());
            check(pipe.insert(FluidResource.of(Fluids.WATER), mb, tx) == mb, "water");
            tx.commit();
        }
    }
    private void setup() {
        user = player("Lia");
        if (!resumed) {
            var small = build(ORIGIN.south(6), ModBlocks.ISOTOPE_CASCADE.get(), IsotopeCascade.class, 0, false);
            check(small.curve().percent() == 65 && small.lanes() == 1 && small.steps() == 37, "starting point");
            check(small.configure(user, 5) && small.curve().percent() == 90, "standard peak");
            check(small.configure(user, 11) && !small.cold(), "no fins");
            check(small.configure(user, 10) && small.curve().percent() == 65, "far limit");
            column = build(ORIGIN, ModBlocks.ISOTOPE_CASCADE.get(), IsotopeCascade.class, 2, true);
            check(column.plan().width() == 9 && column.plan().height() == 7, "largest tier");
            check(column.configure(user, 5) && column.configure(user, column.settings())
                    && column.curve().percent() == 100 && column.steps() == 24, "cold peak");
            check(!column.configure(player("Nico"), 7) && !column.configure(user, 14), "permissions");
        } else column = (IsotopeCascade)level.getBlockEntity(ORIGIN);
        var ports = column.plan().scan(level, user.getUUID());
        feed = ports.port(MATERIAL_INLET);
        gas = ports.port(CRYOGENIC_INLET);
        power = ports.port(FE_INLET);
        water = ports.port(WATER_INLET);
        outlet = ports.port(MATERIAL_OUTLET);
        if (!resumed) {
            check(feed.supply(new ItemStack(ModItems.EMPTY_CYLINDER.get(), 6)), "6 empties");
            check(gas.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 5)), "refrigerant");
        } else {
            check(column.stellar() && column.batch() == 3 && column.cold(), "batch persists");
            check(column.produced(false) == 3 && column.produced(true) == 0, "history");
            check(column.condition() == Facility.Condition.ISOLATED || column.collectors() < 3, "roof");
            check(column.consumedWater() == 9000 && water.water() == 0, "flow");
            frozen = column.progress();
            moment = ticks;
            phase = 5;
        }
    }
    @Override protected boolean tick() {
        if (!level.isPositionEntityTicking(ORIGIN) || ticks < 12) return false;
        if (column == null) setup();
        power.receiveEnergy(512);
        if (ticks > 1250) throw new AssertionError("phase " + phase + " " + column.condition() + " " + column.progress());
        if (phase == 0 && column.condition() == Facility.Condition.WATER) {
            check(column.cost() == 0 && feed.stock().getCount() == 6, "dry start");
            fill(375);
            phase++;
        } else if (phase == 1 && column.condition() == Facility.Condition.WATER && column.batch() > 0) {
            check(column.progress() == 100 && column.consumedWater() == 375 && column.cost() == 264, "one step");
            check(!column.configure(user, IsotopeCascade.WIND) && !column.command(user, LARGER), "locked mode");
            fill(8625);
            phase++;
        } else if (phase == 2 && column.produced(false) == 3) {
            check(column.cost() == 24 * 264 && column.used() == 288 && water.water() == 0, "water batch");
            check(column.configure(user, IsotopeCascade.WIND) && column.curve().setting() == 300, "wind route");
            phase++;
        } else if (phase == 3 && column.condition() == Facility.Condition.OUTPUT) {
            check(feed.stock().getCount() == 3 && column.cost() == 24 * 264, "no mixing");
            var cylinders = outlet.takeProduct(64);
            check(cylinders.is(ModItems.DEUTERIUM_CYLINDER.get()) && cylinders.getCount() == 3, "D x3");
            phase++;
        } else if (phase == 4 && column.progress() == 1900) {
            place(LID, Blocks.GLASS);
            phase++;
            moment = ticks;
            frozen = column.progress();
            cost = column.cost();
        } else if (phase == 5 && ticks - moment >= 30) {
            check(column.condition() == Facility.Condition.ISOLATED && column.collectors() == 2, "one obstructed");
            check(column.progress() == 1900 && column.progress() == frozen && column.batch() == 3, "stable reservation");
            if (!resumed) {
                check(column.cost() == cost && column.used() == 288 + 19 * 24, "no hidden draw");
                return true;
            }
            place(LID, Blocks.AIR);
            phase++;
        } else if (phase == 6 && column.produced(true) == 3) {
            check(column.consumedWater() == 9000 && column.cost() == 24 * 264 + 96 * 408, "bill");
            check(column.used() == 288 + 96 * 24 && gas.product().getCount() == 3, "gas");
            var cylinders = outlet.takeProduct(64);
            check(cylinders.is(ModItems.HELIUM3_CYLINDER.get()) && cylinders.getCount() == 3, "He x3");
            place(LID, Blocks.IRON_BLOCK);
            check(feed.supply(new ItemStack(ModItems.EMPTY_CYLINDER.get(), 3)), "refill");
            phase++;
        } else if (phase == 7 && column.batch() > 0) {
            check(column.batch() == 2 && feed.stock().getCount() == 1, "reduced capacity");
            check(column.command(user, STOP) && column.command(user, CLEAR) && !column.command(user, CLEAR),
                    "refund once");
            check(user.getInventory().countItem(ModItems.EMPTY_CYLINDER.get()) == 2 && column.progress() == 0, "empties");
            return true;
        }
        return false;
    }
}
