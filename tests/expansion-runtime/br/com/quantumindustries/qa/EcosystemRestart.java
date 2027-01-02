package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.DeepCoreMinerBlockEntity;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.entity.HydroponicChamberBlockEntity;
import br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity;
import br.com.quantumindustries.block.entity.SlagReprocessorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.gas.IndustrialGas;
import br.com.quantumindustries.logistics.ConnectionMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Real tubes and pipes feed the farm, drill and recycler. Each phase pays for exactly one cycle of each. */
final class EcosystemRestart extends RestartScene {
    private static final FluidResource WATER = FluidResource.of(Fluids.WATER);
    private static final BlockPos SLAG = new BlockPos(4, 148, 2), FARM = new BlockPos(4, 148, 5),
            DRILL = new BlockPos(4, 148, 8), TOWER = new BlockPos(4, 148, 11),
            PIPED = new BlockPos(10, 148, 11), BOTTLED = new BlockPos(13, 148, 11), SPARE = new BlockPos(12, 148, 4);
    private static final int SLAG_FE = SlagReprocessorBlockEntity.CYCLE_TICKS * SlagReprocessorBlockEntity.FE_PER_TICK,
            FARM_FE = HydroponicChamberBlockEntity.CYCLE_TICKS * HydroponicChamberBlockEntity.FE_PER_TICK,
            DRILL_FE = DeepCoreMinerBlockEntity.CYCLE_TICKS * DeepCoreMinerBlockEntity.FE_PER_TICK;
    private int slagPaid, farmPaid, drillPaid, farmPoured, drillPoured, towerPoured, settled;

    EcosystemRestart(ServerLevel level) { super(level); }

    private <T> T at(BlockPos pos, Class<T> type) { return type.cast(level.getBlockEntity(pos)); }
    private SlagReprocessorBlockEntity slag() { return at(SLAG, SlagReprocessorBlockEntity.class); }
    private HydroponicChamberBlockEntity farm() { return at(FARM, HydroponicChamberBlockEntity.class); }
    private DeepCoreMinerBlockEntity drill() { return at(DRILL, DeepCoreMinerBlockEntity.class); }
    private ServiceHatch hatch(BlockPos pos) { return at(pos, ServiceHatch.class); }

    private void tube(BlockPos pos) {
        place(pos, ModBlocks.PNEUMATIC_TUBE.get());
        var tube = at(pos, PneumaticTubeBlockEntity.class);
        tube.connectionModes().set(Direction.WEST, ConnectionMode.PULL);
        tube.connectionChanged();
    }
    private int stored(BlockPos barrel) {
        var box = (Container) level.getBlockEntity(barrel);
        int n = 0;
        for (int i = 0; i < box.getContainerSize(); i++) n += box.getItem(i).getCount();
        return n;
    }
    private int stored(BlockPos barrel, ItemStack wanted) {
        return ((Container) level.getBlockEntity(barrel)).countItem(wanted.getItem());
    }

    private void ports(BlockPos pos, boolean items, boolean water, boolean power) {
        String name = level.getBlockState(pos).getBlock().toString();
        for (Direction face : Direction.values()) {
            check((level.getCapability(Capabilities.Item.BLOCK, pos, face) != null) == items, name + " items " + face);
            check((level.getCapability(Capabilities.Energy.BLOCK, pos, face) != null) == power, name + " FE " + face);
            var inlet = level.getCapability(Capabilities.Fluid.BLOCK, pos, face);
            check((inlet != null) == water, name + " water " + face);
            if (inlet == null) continue;
            try (var tx = Transaction.openRoot()) {
                check(inlet.insert(FluidResource.of(Fluids.LAVA), 100, tx) == 0, name + " refuses lava");
                check(inlet.insert(WATER, 100, tx) == 100 && inlet.extract(WATER, 100, tx) == 0, name + " input only");
            }
        }
    }

    /** Several sources in one tick share the drill's rate, and nothing can drain its battery. */
    private void powerLimit() {
        place(SPARE, ModBlocks.DEEP_CORE_MINER.get());
        var spare = at(SPARE, DeepCoreMinerBlockEntity.class);
        var port = level.getCapability(Capabilities.Energy.BLOCK, SPARE, Direction.UP);
        int rate = DeepCoreMinerBlockEntity.RECEIVE_RATE;
        check(spare.receiveEnergy(rate - 56) == rate - 56, "first source");
        try (var tx = Transaction.openRoot()) {
            check(port.insert(rate, tx) == 56, "a capability shares the tick budget");
            tx.commit();
        }
        check(spare.receiveEnergy(rate) == 0 && spare.energy() == rate, "tick limit");
        try (var tx = Transaction.openRoot()) {
            check(port.extract(64, tx) == 0, "the drill is not a battery");
        }
        var inlet = level.getCapability(Capabilities.Fluid.BLOCK, SPARE, Direction.UP);
        level.setBlockAndUpdate(SPARE, Blocks.AIR.defaultBlockState());
        try (var tx = Transaction.openRoot()) {
            check(inlet.insert(WATER, 100, tx) == 0 && port.insert(100, tx) == 0, "stale ports consume nothing");
        }
    }

    private void nitrogen() {
        place(PIPED, ModBlocks.CRYOGENIC_INLET.get());
        place(BOTTLED, ModBlocks.CRYOGENIC_INLET.get());
        int full = ServiceHatch.PIPED_GAS_CAPACITY;
        check(hatch(PIPED).receiveGas(IndustrialGas.NITROGEN, full + 500, Direction.SOUTH, 400) == full, "fills by duct");
        check(hatch(PIPED).available(full), "a full tank covers a large payment");
        check(hatch(BOTTLED).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 2)), "cylinders");
        check(hatch(BOTTLED).available(ServiceHatch.CYLINDER) && !hatch(BOTTLED).available(ServiceHatch.CYLINDER + 1),
                "one cylinder cannot pay for more than it holds");
    }

    @Override protected void start() {
        if (resumed) {
            check(hatch(PIPED).coolant() == ServiceHatch.PIPED_GAS_CAPACITY, "nitrogen kept: " + hatch(PIPED).coolant());
            check(hatch(BOTTLED).coolant() == 2 * ServiceHatch.CYLINDER, "cylinders kept");
            totals(1);
            return;
        }
        for (BlockPos machine : new BlockPos[] {SLAG, FARM, DRILL}) {
            Block block = machine == SLAG ? ModBlocks.SLAG_REPROCESSOR.get()
                    : machine == FARM ? ModBlocks.HYDROPONIC_CHAMBER.get() : ModBlocks.DEEP_CORE_MINER.get();
            place(machine, block);
            level.setBlockAndUpdate(machine.east(2), Blocks.BARREL.defaultBlockState());
            tube(machine.east());
            if (machine == DRILL) continue;
            level.setBlockAndUpdate(machine.west(2), Blocks.BARREL.defaultBlockState());
            tube(machine.west());
        }
        place(TOWER, ModBlocks.COOLING_TOWER.get());
        ports(SLAG, true, false, true);
        ports(FARM, true, true, true);
        ports(DRILL, true, true, true);
        ports(TOWER, false, true, false);
        for (BlockPos machine : new BlockPos[] {FARM, DRILL, TOWER}) place(machine.above(), ModBlocks.FLUID_PIPE.get());
        powerLimit();
        nitrogen();
        // Dirt shares the first slot. A tube must pass over what the recycler refuses.
        var waste = (Container) level.getBlockEntity(SLAG.west(2));
        waste.setItem(0, new ItemStack(Items.DIRT));
        waste.setItem(1, new ItemStack(ModItems.SPENT_MATRIX.get(), 2));
        ((Container) level.getBlockEntity(FARM.west(2))).setItem(0, new ItemStack(ModItems.PHOSPHATE_FERTILIZER.get(), 3));
        var seeds = new ItemStack(Items.WHEAT_SEEDS);
        check(farm().touch(player("farmer"), seeds, InteractionHand.MAIN_HAND) && seeds.isEmpty(), "seed planted by hand");
    }

    private int pour(BlockPos machine, int left) {
        var pipe = at(machine.above(), FluidPipeBlockEntity.class);
        if (left <= 0) return 0;
        try (var tx = Transaction.openRoot()) {
            int n = pipe.sidedTank(Direction.UP).insert(WATER, Math.min(left, 50), tx);
            tx.commit();
            return n;
        }
    }

    @Override protected boolean tick() {
        farmPoured += pour(FARM, HydroponicChamberBlockEntity.WATER_PER_CYCLE - farmPoured);
        drillPoured += pour(DRILL, DeepCoreMinerBlockEntity.WATER_PER_CYCLE - drillPoured);
        if (!resumed) towerPoured += pour(TOWER, 200 - towerPoured);
        // The fertilizer has to arrive first, or the cycle would finish at the plain yield.
        if (farm().fertilizer().getCount() + (resumed ? 1 : 0) >= 3)
            farmPaid += farm().receiveEnergy(FARM_FE - farmPaid);
        slagPaid += slag().receiveEnergy(SLAG_FE - slagPaid);
        drillPaid += drill().receiveEnergy(DRILL_FE - drillPaid);
        int cycles = resumed ? 2 : 1;
        if (!level.getCapability(Capabilities.Fluid.BLOCK, TOWER, null).getResource(0).isEmpty()) settled |= 1;
        if (stored(SLAG.east(2)) < cycles || stored(FARM.east(2)) < 4 * cycles || stored(DRILL.east(2)) < cycles
                || (settled & 1) == 0 && !resumed) return false;
        // Leave time for a duplicate to show up before counting.
        settled += 2;
        if (settled < 80) return false;
        check(slagPaid == SLAG_FE && farmPaid == FARM_FE && drillPaid == DRILL_FE, "one cycle paid");
        totals(cycles);
        return true;
    }

    private void totals(int cycles) {
        check(slag().input().getCount() == 2 - cycles && slag().output().isEmpty()
                && stored(SLAG.east(2), new ItemStack(ModItems.REFRACTORY_BRICK.get())) == cycles, "waste conserved");
        check(stored(SLAG.west(2)) == 1 && stored(SLAG.west(2), new ItemStack(Items.DIRT)) == 1, "dirt stays in the barrel");
        check(farm().fertilizer().getCount() == 3 - cycles && farm().output().isEmpty() && farm().storedWater() == 0
                && stored(FARM.east(2), new ItemStack(Items.WHEAT)) == 4 * cycles, "harvest and water conserved");
        check(drill().cycleCount() == cycles && drill().water() == 0 && drill().product().isEmpty()
                && stored(DRILL.east(2)) == cycles, "ore conserved");
        check(slag().energy() == 0 && farm().energy() == 0 && drill().energy() == 0, "energy spent exactly");
    }
}
