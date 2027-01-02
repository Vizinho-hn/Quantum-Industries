package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.OrbitalGrid;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.facility.OrbitalStructure.section;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

final class OrbitRestart extends OrbitRig {
    private int phase, since, added;
    private long frozen;
    private BlockState correct;

    OrbitRestart(ServerLevel level) { super(level); }
    @Override protected void start() { bootEnd("Orion"); }
    private void curve() {
        check(brain.efficiency() == 64 && brain.requested() == 2, "two-node baseline");
        check(brain.configure(user, 2) && brain.efficiency() == 91, "four nodes");
        check(brain.configure(user, 3) && !brain.cold() && brain.efficiency() == 91, "no free boost");
        fins(brain);
        check(brain.command(user, Facility.Action.START) && brain.cold() && brain.efficiency() == 100, "cooled");
        check(MatrioshkaBrain.performance(0, true) == 0 && MatrioshkaBrain.performance(1, true) == 44
                && MatrioshkaBrain.performance(3, true) == 88
                && MatrioshkaBrain.performance(99, true) == 100, "physical limits");
        check(!brain.configure(user, 4), "invalid action");
    }
    /** This scene measures the plain economy. OrbitResonanceRestart covers the resonant one. */
    private void holdResonance() throws ReflectiveOperationException {
        var field = MatrioshkaBrain.class.getDeclaredField("lastReroute");
        field.setAccessible(true);
        field.setLong(brain, end.getGameTime());
    }
    @Override protected boolean tick() throws Exception {
        if (brain != null) holdResonance();
        if (ticks > 1100) throw new AssertionError("Orbit stalled " + phase + " " + brain.condition()
                + " " + brain.progress() + " " + brain.grid().online() + " " + brain.problem());
        if (phase == 0) {
            if (!sectorsLoaded() || ticks < 12) return false;
            if (resumed) {
                survey = brain.plan().scan(end, user.getUUID());
                if (!brain.authorized() || brain.condition() != Facility.Condition.ISOLATED) return false;
                br.com.quantumindustries.facility.OrbitalLinkChecks.verify(end, brain, user.getUUID());
                check(brain.commissioned() && brain.reroutes() >= 1, "commission and reroute history");
                check(brain.progress() > 0 && brain.progress() < brain.duration() && brain.cost() > 0, "partial schedule");
                check(brain.workInProgress().getFirst().is(ModItems.CHARACTERIZED_CHIP.get()), "paid carrier");
                check(brain.grid().ready(0) == 0 && brain.activeMask() == 0, "all isolated");
                check(brain.grid().totalFE() + brain.cost() == brain.captured() + 32768, "FE at reload");
                frozen = brain.cost();
                since = ticks;
                phase = 6;
            } else {
                form(player("Station"));
                curve();
                phase = 1;
            }
        } else if (phase == 1) {
            added += charge(512);
            if (added < 32768) return false;
            check(added == 32768, "external FE");
            check(survey.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CHARACTERIZED_CHIP.get())), "four circuits");
            phase = 2;
        } else if (phase == 2 && brain.progress() >= 400) {
            check(brain.activeMask() == 15 && brain.grid().tested() == 4095 && brain.grid().routes() == 15, "three rings");
            check(brain.cost() == 1920 && brain.used() == 160, "four steps on four sectors");
            for (int i = 0; i < 4; i++) {
                check(survey.port(section(1, i), COOLANT_RETURN).product().getCount() == 1
                        && survey.port(section(1, i), CRYOGENIC_INLET).product().isEmpty(), "separate return");
            }
            signal(0, true);
            phase = 3;
        } else if (phase == 3 && brain.activeMask() == 14) {
            check(brain.grid().state(0, 0) == OrbitalGrid.State.ISOLATED && brain.reroutes() == 1
                    && brain.efficiency() == 88, "degraded");
            var pos = brain.node(1, 1);
            correct = end.getBlockState(pos);
            end.setBlockAndUpdate(pos, correct.setValue(HORIZONTAL_FACING, Direction.WEST));
            phase = 4;
        } else if (phase == 4 && brain.activeMask() == 12) {
            check(!brain.complete() && brain.operational() && brain.faults() == 1 && brain.efficiency() == 70,
                    "one radiator turned");
            end.setBlockAndUpdate(brain.node(1, 1), correct);
            for (int i = 1; i < 4; i++) signal(i, true);
            frozen = brain.cost();
            phase = 5;
            since = ticks;
        } else if (phase == 5 && ticks - since > 35) {
            check(brain.condition() == Facility.Condition.ISOLATED && brain.cost() == frozen, "full outage");
            return true;
        } else if (phase == 6 && ticks - since > 30) {
            check(brain.cost() == frozen && brain.complete(), "wait without charges");
            for (int i = 0; i < 4; i++) signal(i, false);
            var pos = brain.node(2, 3);
            end.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            since = ticks;
            phase = 7;
        } else if (phase == 7 && ticks - since > 45) {
            check(brain.activeMask() == 15 && brain.grid().state(2, 3) != OrbitalGrid.State.INCOMPLETE,
                    "a running console keeps its branches loaded " + brain.activeMask());
            br.com.quantumindustries.facility.OrbitalLinkChecks.hold(end, brain, false);
            phase = 70;
        } else if (phase == 70 && brain.activeMask() == 7) {
            check(brain.grid().state(2, 3) == OrbitalGrid.State.INCOMPLETE, "sleeping energy branch");
            var pos = brain.node(2, 3);
            end.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
            br.com.quantumindustries.facility.OrbitalLinkChecks.hold(end, brain, true);
            phase = 8;
        } else if (phase == 8 && brain.cycles() == 1) {
            check(brain.complete() && brain.grid().routes() == 15 && brain.boards() == 4, "restored");
            check(survey.port(MATERIAL_OUTLET).takeProduct(64).getCount() == 4, "four circuits");
            check(brain.grid().totalFE() + brain.cost() == brain.captured() + 32768, "FE conserved");
            check(brain.grid().totalGas() + brain.used() == 16000 && brain.cost() == brain.used() * 12, "nitrogen conserved");
            check(brain.workInProgress().getFirst().isEmpty() && survey.port(MATERIAL_INLET).stock().isEmpty(), "no extra");
            check(survey.port(MATERIAL_INLET).supply(new ItemStack(ModItems.PHASE_CHIP.get())), "single circuit");
            phase = 9;
        } else if (phase == 9 && brain.cycles() == 2) {
            check(brain.boards() == 5 && survey.port(MATERIAL_OUTLET).takeProduct(64).getCount() == 1, "phase route");
            return true;
        }
        return false;
    }
}
