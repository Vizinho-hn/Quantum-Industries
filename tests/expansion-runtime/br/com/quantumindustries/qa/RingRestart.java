package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.facility.Synchrotron;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Interrupt one third passage, restart without power, then discharge exactly once. */
final class RingRestart extends PlantRestart {
    private static final BlockPos BASE = ORIGIN.south(6);
    private static final BlockPos SMALL = BASE.above(18);
    private static final BlockPos GUIDE = BASE.east(3).above(3);
    private Synchrotron unit, small;
    private ServiceHatch inlet, output, battery, tank, auxiliary;
    private int phase, left, since;
    private BlockState aligned;

    RingRestart(ServerLevel level) { super(level); }
    @Override protected void start() {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 0; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        user = player("Orbit");
        user.setPos(BASE.south().getCenter());
        if (!resumed) {
            small = build(SMALL, ModBlocks.SYNCHROTRON.get(), Synchrotron.class, 0, false);
            check(small.plan().width() == 9 && small.plan().height() == 3 && small.capacity() == 1, "small");
            check(small.efficiency() == 64 && small.curve().at(-1) == 0, "initial field");
            var medium = build(BASE.above(10), ModBlocks.SYNCHROTRON.get(), Synchrotron.class, 1, true);
            check(medium.plan().width() == 15 && medium.plan().height() == 5 && medium.capacity() == 2, "laboratory");
            check(medium.plan().materials().get(ModBlocks.PULSE_GUIDE.get()) == 48, "closed ring");
            unit = build(BASE, ModBlocks.SYNCHROTRON.get(), Synchrotron.class, 2, true);
            check(unit.plan().width() == 21 && unit.plan().height() == 7 && unit.capacity() == 4, "large");
            check(unit.configure(user, 9) && unit.configure(user, 10) && unit.efficiency() == 91, "phase only");
            check(unit.configure(user, 10) && unit.efficiency() == 100 && unit.curve().at(999) == 100, "phase with cooling");
            check(unit.curve().at(30) >= 49 && unit.curve().at(30) <= 50 && unit.curve().at(60) == 86, "sinusoid");
            check(!unit.configure(user, 11) && !unit.configure(player("Visitor"), 0), "access");
            left = 9280;
        } else {
            small = (Synchrotron) level.getBlockEntity(SMALL);
            unit = (Synchrotron) level.getBlockEntity(BASE);
        }
        var basic = small.plan().scan(level, user.getUUID());
        var site = unit.plan().scan(level, user.getUUID());
        inlet = site.port(MATERIAL_INLET);
        output = site.port(MATERIAL_OUTLET);
        battery = site.port(FE_INLET);
        tank = site.port(CRYOGENIC_INLET);
        auxiliary = basic.port(FE_INLET);
        if (!resumed) {
            check(inlet.supply(new ItemStack(ModItems.MINERAL_CARTRIDGE.get(), 5)), "load");
            check(tank.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "cooling");
            check(basic.port(MATERIAL_INLET).supply(new ItemStack(ModItems.MINERAL_CARTRIDGE.get())), "basic");
            check(basic.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "basic cooling");
        } else {
            check(unit.samples() == 4 && unit.marks() == 3 && unit.progress() == 3000 && unit.scans() == 4, "saved third mark");
            check(unit.resets() == 1 && unit.interruptions() == 1 && unit.cost() == 9280 && unit.used() == 800, "ledger");
            check(inlet.stock().getCount() == 1 && output.product().isEmpty() && tank.coolant() == 200, "saved stocks");
            check(unit.command(user, STOP) && !unit.command(user, SMALLER) && unit.command(user, START), "size held");
        }
    }
    @Override protected boolean tick() {
        auxiliary.receiveEnergy(512);
        if (!resumed) {
            if (left > 0) left -= battery.receiveEnergy(Math.min(512, left));
            if (phase == 0 && unit.marks() == 1) {
                check(unit.progress() == 1000 && unit.cost() == 2320 && unit.samples() == 4, "first arc");
                aligned = level.getBlockState(GUIDE);
                check(aligned.is(ModBlocks.PULSE_GUIDE.get()), "guide");
                level.setBlockAndUpdate(GUIDE, aligned.setValue(HORIZONTAL_FACING, NORTH));
                phase++;
            } else if (phase == 1 && unit.condition() == Facility.Condition.BLUEPRINT) {
                check(unit.problem().pos().equals(GUIDE) && unit.progress() == 0 && unit.resets() == 1, "identify disturbed sector");
                check(unit.samples() == 4 && unit.cost() == 2320 && unit.used() == 200 && unit.scans() == 1, "accounting");
                level.setBlockAndUpdate(GUIDE, aligned);
                phase++;
            } else if (phase == 2 && unit.condition() == Facility.Condition.POWER && unit.marks() == 3 && small.cycles() == 1) {
                check(small.completed() == 1 && small.cost() == 5120 && small.used() == 256, "9-block baseline");
                check(unit.interruptions() == 1 && unit.cost() == 9280 && unit.samples() == 4, "power loss");
                return true;
            }
        } else {
            if (ticks > 12) battery.receiveEnergy(512);
            if (phase == 0 && unit.condition() == Facility.Condition.COOLANT) {
                check(unit.completed() == 4 && unit.cycles() == 1 && unit.scans() == 5 && unit.resets() == 1, "four ordered marks");
                check(unit.cost() == 11600 && unit.used() == 1000 && tank.product().getCount() == 1, "exact balance");
                check(output.product().getCount() == 4 && output.product().is(ModItems.PULSE_WITNESS.get()), "result");
                check(inlet.stock().getCount() == 1 && unit.samples() == 0, "no phantom debit");
                check(tank.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "refill");
                phase++;
            } else if (phase == 1 && unit.samples() == 1) {
                check(unit.command(user, STOP) && unit.command(user, CLEAR) && !unit.command(user, CLEAR), "return reserved cartridge once");
                check(user.getInventory().getItem(0).is(ModItems.MINERAL_CARTRIDGE.get()), "unchanged input");
                since = ticks;
                phase++;
            } else if (phase == 2 && ticks - since > 16) {
                check(unit.samples() == 0 && unit.progress() == 0 && output.product().getCount() == 4 && unit.cycles() == 1, "no duplication");
                return true;
            }
        }
        if (ticks > 700) throw new AssertionError("stalled " + unit.statusDetail().getString() + " at " + phase);
        return false;
    }
}
