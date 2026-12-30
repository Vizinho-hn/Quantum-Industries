package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.PositronTrap;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.facility.Synchrotron;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.NORTH;

/** Four paid deliveries. One recovery, one long outage, one physical breach and one clean assay. */
final class TrapRestart extends PlantRestart {
    private static final BlockPos BASE = ORIGIN.south(6);
    private Synchrotron ring;
    private PositronTrap trap, other;
    private ServiceHatch feed, outlet, battery, accelerator, witnesses;
    private BlockPos pane;
    private BlockState glass;
    private int phase;
    TrapRestart(ServerLevel level) { super(level); }

    private boolean record(BlockPos pos, boolean save) {
        user.setPos(pos.north(2).getCenter());
        user.setShiftKeyDown(save);
        var ctx = new UseOnContext(user, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter(), NORTH, pos, false));
        return ModItems.SETUP_RECORDER.get().useOn(ctx).consumesAction();
    }
    private void assemble() {
        var small = build(BASE.above(13), ModBlocks.SYNCHROTRON.get(), Synchrotron.class, 0, false);
        var owner = user;
        user = player("Uninvited");
        other = build(small.trapPosition(), ModBlocks.POSITRON_TRAP.get(), PositronTrap.class, 0, false, NORTH);
        check(!other.paired() && other.plan().width() == 5 && other.efficiency() == 65, "no foreign link");
        user = owner;
        var mid = build(BASE.above(24), ModBlocks.POSITRON_TRAP.get(), PositronTrap.class, 1, false, NORTH);
        check(mid.plan().width() == 7 && mid.curve().at(-1) == 0 && mid.curve().at(710) == 91, "middle limits");
        ring = build(BASE, ModBlocks.SYNCHROTRON.get(), Synchrotron.class, 2, true);
        check(ring.configure(user, 9), "best phase");
        trap = build(ring.trapPosition(), ModBlocks.POSITRON_TRAP.get(), PositronTrap.class, 2, true, NORTH);
        check(trap.paired() && trap.plan().width() == 9 && trap.ringPosition().equals(BASE), "physical docking");
        check(trap.configure(user, 9) && trap.configure(user, 10) && trap.efficiency() == 91, "long gate");
        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SETUP_RECORDER.get()));
        check(record(trap.getBlockPos(), true) && record(mid.getBlockPos(), false), "copy to another size");
        check(mid.mode() == 9 && !mid.coolingEnabled() && mid.confined() == 0 && mid.cost() == 0, "profile only");
        check(!record(other.getBlockPos(), false) && !record(ring.getBlockPos(), false), "private and wrong type");
        check(other.mode() == 0 && ring.mode() == 9, "no change");
        user.setPos(trap.getBlockPos().north(2).getCenter());
        user.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(trap.configure(user, 10) && trap.efficiency() == 100 && trap.fins() == 6, "cooled");
        check(trap.curve().percent() == 100 && trap.curve().at(120) == 63, "exponential");
    }
    @Override protected void start() {
        for (int x = -1; x <= 1; x++) for (int z = -2; z <= 0; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        user = player("Vacuum");
        if (!resumed) assemble();
        else {
            ring = (Synchrotron) level.getBlockEntity(BASE);
            trap = (PositronTrap) level.getBlockEntity(ring.trapPosition());
            user.setPos(trap.getBlockPos().north(2).getCenter());
        }
        var line = ring.plan().scan(level, user.getUUID());
        var site = trap.plan().scan(level, user.getUUID());
        accelerator = line.port(FE_INLET);
        witnesses = line.port(MATERIAL_OUTLET);
        battery = site.port(FE_INLET);
        feed = site.port(MATERIAL_INLET);
        outlet = site.port(MATERIAL_OUTLET);
        if (!resumed) {
            check(line.port(MATERIAL_INLET).supply(new ItemStack(ModItems.MINERAL_CARTRIDGE.get(), 16)), "cartridges");
            check(line.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4)), "cool ring");
            check(site.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4)), "cool trap");
            check(feed.supply(new ItemStack(ModItems.PHASE_CHIP.get(), 8)), "chips");
            check(battery.receiveEnergy(480) == 480, "exact capture reserve");
        } else {
            check(trap.confined() == 4 && trap.cost() == 480 && trap.used() == 80 && trap.admitted() == 4, "paid field restored");
            check(trap.reserve() > 30 && trap.reserve() <= 55 && trap.lost() == 0 && feed.stock().getCount() == 8, "retained deadline");
        }
    }

    @Override protected boolean tick() {
        accelerator.receiveEnergy(500);
        if (!resumed) {
            if (trap.condition() == Facility.Condition.RESERVE && trap.reserve() <= 50) {
                check(trap.reserve() > 40 && trap.confined() == 4 && trap.cost() == 480 && trap.used() == 80, "countdown");
                check(witnesses.product().getCount() == 4 && other.confined() == 0, "one delivery");
                return true;
            }
        } else if (phase == 0) {
            if (trap.analyzed() < 4 && battery.energy() < 324) battery.receiveEnergy(360);
            if (trap.analyzed() == 4) {
                check(outlet.product().getCount() == 4 && trap.confined() == 0 && trap.lost() == 0, "survived short interruption");
                phase++;
            }
        } else if (phase == 1) {
            int secondBudget = 480 + 3 * (trap.guardEnergy() + trap.workEnergy());
            if (trap.admitted() == 4 && battery.energy() < secondBudget)
                battery.receiveEnergy(Math.min(512, secondBudget - battery.energy()));
            if (trap.admitted() == 8 && trap.condition() == Facility.Condition.RESERVE) {
                check(trap.progress() > 0 && trap.reservedChips() == 4, "assay paused");
                phase++;
            }
        } else if (phase == 2 && trap.lost() == 4) {
            check(trap.progress() == 0 && trap.reservedChips() == 4 && trap.confined() == 0, "retain only samples");
            check(feed.stock().isEmpty() && outlet.product().getCount() == 4 && trap.cycles() == 1, "no reward for loss");
            phase++;
        } else if (phase >= 3) {
            battery.receiveEnergy(512);
            if (phase == 3 && trap.admitted() == 12 && trap.running()) {
                pane = trap.plan().cells().stream().filter(c -> c.block() == ModBlocks.VACUUM_CELL.get()).findFirst().orElseThrow().pos();
                glass = level.getBlockState(pane);
                level.removeBlock(pane, false);
                phase++;
            } else if (phase == 4 && trap.lost() == 8) {
                check(trap.faults() == 1 && trap.reservedChips() == 4 && trap.progress() == 0, "physical breach");
                level.setBlockAndUpdate(pane, glass);
                phase++;
            } else if (phase == 5 && trap.analyzed() == 8) {
                check(trap.confined() == 0 && trap.admitted() == 16 && trap.lost() == 8, "particle balance");
                check(trap.cycles() == 2 && trap.reservedChips() == 0 && outputIsChips(), "chip balance");
                check(ring.completed() == 16 && witnesses.product().getCount() == 16, "one packet per witness");
                return true;
            }
        }
        if (ticks > 1100) throw new AssertionError("stalled " + phase + " " + ring.condition() + " " + trap.condition()
                + " admitted " + trap.admitted() + " stored " + trap.confined() + " gas " + trap.supply() + " lost " + trap.lost());
        return false;
    }
    private boolean outputIsChips() {
        return outlet.product().is(ModItems.CHARACTERIZED_CHIP.get()) && outlet.product().getCount() == 8;
    }
}
