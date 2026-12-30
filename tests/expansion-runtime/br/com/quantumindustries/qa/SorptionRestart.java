package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.EnderinVial;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.facility.SorptionColumn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** Pressure, heat sinks, finite samples, pause, world restart and the survival landing contract. */
final class SorptionRestart extends PlantRestart {
    private static final BlockPos BASE = ORIGIN.south(4);
    private static final BlockPos SMALL = BASE.above(12);
    private SorptionColumn unit, small;
    private ServiceHatch inlet, output, gas, battery, other;
    private int phase, since;
    SorptionRestart(ServerLevel level) { super(level); }

    @Override protected void start() {
        user = player("Solute");
        user.setPos(BASE.south(2).getCenter());
        if (!resumed) {
            small = build(SMALL, ModBlocks.SORPTION_COLUMN.get(), SorptionColumn.class, 0, false);
            check(small.batchLimit() == 1 && small.efficiency() == 64 && small.workGas() == 0, "ordinary");
            var basic = small.plan().scan(level, user.getUUID());
            check(basic.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CHORUS_SAMPLE.get())), "basic sample");
            unit = build(BASE, ModBlocks.SORPTION_COLUMN.get(), SorptionColumn.class, 2, true);
            check(unit.fins() == 6 && unit.batchLimit() == 4, "capacity");
            check(unit.configure(user, unit.settings()) && unit.configure(user, 6), "warm setting");
            check(unit.efficiency() == 91 && unit.workGas() == 0, "pressure only");
            check(unit.configure(user, unit.settings()) && unit.efficiency() == 100, "pressure and cooling");
            var scale = unit.curve();
            check(scale.at(-1) == 0 && scale.at(999) == 100 && scale.marker() == 1 && scale.percent() == 100, "limits");
            for (int i = 1; i <= 40; i++) check(scale.sample(i, 40) >= scale.sample(i - 1, 40), "monotone");
            check(!unit.configure(user, -1) && !unit.configure(user, 8) && !unit.configure(player("Other"), 0), "access");
        } else {
            small = (SorptionColumn) level.getBlockEntity(SMALL);
            unit = (SorptionColumn) level.getBlockEntity(BASE);
        }
        var survey = unit.plan().scan(level, user.getUUID());
        inlet = survey.port(MATERIAL_INLET);
        output = survey.port(MATERIAL_OUTLET);
        battery = survey.port(FE_INLET);
        gas = survey.port(CRYOGENIC_INLET);
        other = small.plan().scan(level, user.getUUID()).port(FE_INLET);
        if (!resumed) {
            check(inlet.supply(new ItemStack(ModItems.CHORUS_SAMPLE.get(), 5)), "feed");
        } else {
            check(unit.samples() == 4 && unit.progress() == 500 && unit.pressure() == 400 && unit.coolingEnabled(), "restored");
            check(unit.cost() == 400 && unit.used() == 90 && gas.coolant() == 910, "billing");
            check(inlet.stock().getCount() == 1 && output.product().isEmpty() && unit.total() == 0, "no duplicate");
            check(unit.command(user, STOP) && !unit.command(user, SMALLER) && unit.command(user, START), "reserved size");
        }
    }
    private void drink() {
        var anchor = BASE.south().east(3);
        place(anchor, Blocks.LODESTONE);
        var vial = ModItems.ENDERIN_VIAL.get();
        var doses = output.takeProduct(5);
        user.setItemInHand(InteractionHand.MAIN_HAND, doses);
        var click = new UseOnContext(user, InteractionHand.MAIN_HAND,
                new BlockHitResult(anchor.getCenter(), Direction.UP, anchor, false));
        check(vial.useOn(click) == InteractionResult.SUCCESS, "bind");
        check(doses.getCount() == 4 && output.product().isEmpty(), "one dose");
        var dose = user.getInventory().getItem(1);
        check(dose.is(vial) && dose.getCount() == 1 && EnderinVial.issue(level, user, dose) == null, "ready");
        check(EnderinVial.issue(level, player("Visitor"), dose) != null, "bound to player");
        var feet = anchor.above();
        place(feet.above(), Blocks.STONE);
        check(vial.finishUsingItem(dose, level, user) == dose && dose.getCount() == 1, "blocked, keep dose");
        level.removeBlock(feet.above(), false);
        level.removeBlock(anchor, false);
        check(EnderinVial.issue(level, user, dose) != null, "missing anchor");
        place(anchor, Blocks.LODESTONE);
        user.setPos(feet.east(97).getBottomCenter());
        check(EnderinVial.issue(level, user, dose) != null, "range");
        user.setPos(BASE.south(2).getCenter());
        var result = vial.finishUsingItem(dose, level, user);
        // NeoForge's FakePlayerNetHandler.teleport is a no-op. Verify that a cancelled move is free.
        // The corresponding successful jump uses the actual connected player in SorptionPreview.
        check(result == dose && dose.getCount() == 1 && !user.blockPosition().equals(feet), "move refused");
    }
    @Override protected boolean tick() {
        battery.receiveEnergy(512);
        other.receiveEnergy(512);
        if (!resumed) {
            if (phase == 0 && unit.condition() == Facility.Condition.COOLANT) {
                check(unit.progress() == 0 && unit.cost() == 0 && inlet.stock().getCount() == 5, "supply held");
                check(gas.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "gas");
                phase++;
            }
            if (unit.progress() == 500) {
                check(unit.samples() == 4 && unit.used() == 90 && unit.cost() == 400, "reserved four");
                return true;
            }
        } else if (phase == 0 && unit.cycles() == 2 && small.cycles() == 1) {
            check(unit.total() == 5 && unit.used() == 720 && unit.cost() == 3200, "scaled two batches");
            check(small.total() == 1 && small.used() == 0 && small.cost() == 512, "baseline batch");
            check(output.product().getCount() == 5 && gas.product().getCount() == 1 && gas.coolant() == 280, "products");
            since = ticks;
            phase++;
        } else if (phase == 1 && ticks - since >= 12) {
            check(unit.total() == 5 && unit.cycles() == 2 && unit.cost() == 3200, "idle");
            drink();
            return true;
        }
        return false;
    }
}
