package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ParticleAccelerator;
import br.com.quantumindustries.facility.PulseWitnessItem;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

final class AcceleratorRestart extends RestartScene {
    private static final BlockPos ACC = new BlockPos(8, 148, 14);
    private FakePlayer user;
    private ParticleAccelerator acc;
    private ServiceHatch power, cold, input, output;
    private int phase;
    private BlockPos brokenGuide;
    private long savedCost, savedUsed;

    AcceleratorRestart(ServerLevel level) { super(level); }

    private void supplyMaterials(Facility core) {
        for (var e : core.plan().materials().entrySet()) {
            int left = e.getValue();
            while (left > 0) {
                int n = Math.min(64, left);
                check(user.getInventory().add(new ItemStack(e.getKey(), n)), "space " + e.getKey());
                left -= n;
            }
        }
    }

    private void attach() {
        acc = (ParticleAccelerator) level.getBlockEntity(ACC);
        var survey = acc.plan().scan(level, user.getUUID());
        check(survey.ready(), "ring ready");
        power = survey.port(FE_INLET);
        cold = survey.port(CRYOGENIC_INLET);
        input = survey.port(MATERIAL_INLET);
        output = survey.port(MATERIAL_OUTLET);
        brokenGuide = acc.plan().cells().stream()
                .filter(c -> c.block() == ModBlocks.ACCELERATOR_GUIDE.get())
                .findFirst().orElseThrow().pos();
        user.setPos(ACC.south(2).getCenter());
    }

    @Override
    protected void start() {
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        user = player("AcceleratorEngineer");
        if (resumed) {
            attach();
            check(acc.hasCartridge() && acc.completedQuadrants() == 2, "resumed at quadrant 2");
            check(acc.cost() == 2400 && acc.used() == 300, "cumulative cost preserved across restart");
            check(power.energy() == 0, "power still cut on restart");
            return;
        }

        // Verify rotated placement (EAST) blueprint dimensions
        BlockPos rotTest = new BlockPos(8, 160, 8);
        level.setBlockAndUpdate(rotTest, ModBlocks.PARTICLE_ACCELERATOR.get().defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.EAST));
        var rotAcc = (ParticleAccelerator) level.getBlockEntity(rotTest);
        check(rotAcc.plan().width() == 15 && rotAcc.plan().depth() == 15 && rotAcc.plan().height() == 5, "15x15x5 plan");
        level.setBlockAndUpdate(rotTest, Blocks.AIR.defaultBlockState());

        // Place main SOUTH-facing Particle Accelerator
        place(ACC, ModBlocks.PARTICLE_ACCELERATOR.get());
        acc = (ParticleAccelerator) level.getBlockEntity(ACC);
        user.setPos(ACC.south(2).getCenter());
        check(acc.bind(user), "bind owner");

        // Build all 5 layers
        supplyMaterials(acc);
        for (int layer = 0; layer < 5; layer++) {
            check(acc.plan().build(user, layer, false, 256) > 0, "build layer " + layer);
        }
        check(acc.plan().build(user, 0, false, 256) == 0, "no double bill");
        for (var k : acc.plan().materials().keySet()) {
            check(user.getInventory().countItem(k.asItem()) == 0, "exact material consumption " + k);
        }
        attach();

        // Check default efficiency (66%) -> tune to 80 MHz (90%) -> install 8 fins (100%)
        check(acc.frequencyMHz() == 50 && acc.efficiencyPercent() == 66, "default 50 MHz = 66%");
        check(acc.command(user, TUNE_UP) && acc.command(user, TUNE_UP) && acc.command(user, TUNE_UP), "tune to 80 MHz");
        check(acc.frequencyMHz() == 80 && acc.efficiencyPercent() == 90, "tuned 80 MHz = 90%");
        user.getInventory().add(new ItemStack(ModItems.COOLING_FIN.get(), 8));
        check(acc.command(user, ABOVE) && acc.command(user, ABOVE) && acc.command(user, ABOVE), "select layer 3");
        check(acc.command(user, FINS), "install 8 cooling fins");
        check(acc.fins() == 8 && acc.efficiencyPercent() == 100, "optimized 100%");

        // Supply cartridges and nitrogen; FE is fed up to exact budget in tick() (512 FE/t port cap)
        check(input.supply(new ItemStack(ModItems.MINERAL_CARTRIDGE.get(), 3)), "supply 3 cartridges");
        check(cold.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 2)), "supply 2 N2 cylinders");
        power.receiveEnergy(512);
        check(acc.command(user, START), "start accelerator");
    }

    @Override
    protected boolean tick() {
        if (!resumed) {
            if (phase == 0) {
                long rem = 1600 - acc.cost() - power.energy();
                if (rem > 0) power.receiveEnergy((int) Math.min(512, rem));
                if (acc.cycles() == 0) return false;
                ItemStack witness = output.takeProduct(1);
                check(witness.is(ModItems.PULSE_WITNESS.get()), "first pulse witness emitted");
                var stamp = PulseWitnessItem.read(witness);
                check(stamp != null && stamp.efficiencyPct() == 100 && stamp.freqMHz() == 80, "witness stamp 100% @ 80MHz");
                check(stamp.fe() == 1600 && stamp.n2() == 200, "exact first run cost 1600 FE, 200 N2");
                check(stamp.marks()[0] > 0 && stamp.marks()[1] > 0
                        && stamp.marks()[1] > stamp.marks()[0]
                        && stamp.marks()[2] > stamp.marks()[1] && stamp.marks()[3] > stamp.marks()[2],
                        "four ordered quadrant marks");
                phase = 1;
                return false;
            }
            long rem = 2400 - acc.cost() - power.energy();
            if (rem > 0) power.receiveEnergy((int) Math.min(512, rem));
            if (acc.completedQuadrants() < 2 || acc.condition() != Facility.Condition.POWER) return false;
            check(acc.failedQuadrant() == 3 && acc.completedQuadrants() == 2, "paused on quadrant 3 due to POWER");
            return true;
        }

        // Resumed server checks
        switch (phase) {
            case 0 -> {
                // Re-supply FE and complete cartridge #2
                power.receiveEnergy(512);
                if (acc.cycles() < 2) return false;
                ItemStack witness = output.product();
                check(witness.is(ModItems.PULSE_WITNESS.get()) && witness.getCount() == 1, "exactly one witness on resume");
                check(acc.cost() == 3200 && acc.used() == 400, "exact total 3200 FE, 400 N2");
                // Leave witness in output to test Condition.OUTPUT on cartridge #3
                phase = 1;
                return false;
            }
            case 1 -> {
                if (acc.condition() != Facility.Condition.OUTPUT) return false;
                ItemStack taken = output.takeProduct(1);
                check(taken.is(ModItems.PULSE_WITNESS.get()), "collect witness #2");
                phase = 2;
                return false;
            }
            case 2 -> {
                power.receiveEnergy(512);
                if (acc.completedQuadrants() < 1) return false;
                savedCost = acc.cost();
                savedUsed = acc.used();
                level.setBlockAndUpdate(brokenGuide, Blocks.AIR.defaultBlockState());
                phase = 3;
                return false;
            }
            case 3 -> {
                if (acc.condition() != Facility.Condition.BLUEPRINT) return false;
                check(acc.fault() == Blueprint.Fault.MISSING, "missing guide diagnostic");
                check(acc.hasCartridge() && acc.completedQuadrants() == 0, "cartridge kept, lap reset on break");
                check(acc.cost() == savedCost && acc.used() == savedUsed, "cumulative history kept on break");
                level.setBlockAndUpdate(brokenGuide, ModBlocks.ACCELERATOR_GUIDE.get().defaultBlockState()
                        .setValue(HORIZONTAL_FACING, Direction.SOUTH));
                phase = 4;
                return false;
            }
            default -> {
                power.receiveEnergy(512);
                if (acc.cycles() < 3) return false;
                ItemStack w3 = output.takeProduct(1);
                check(w3.is(ModItems.PULSE_WITNESS.get()), "witness #3 completed after repair");
                return true;
            }
        }
    }
}
