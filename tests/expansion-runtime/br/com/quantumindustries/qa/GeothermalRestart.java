package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.GeothermalPlant;
import br.com.quantumindustries.facility.HomeGrid;
import br.com.quantumindustries.facility.ServiceHatch;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** A lava lake in the Nether, a battery in the overworld and nobody near either of them. */
final class GeothermalRestart extends RestartScene {
    private static final BlockPos BASE = new BlockPos(408, 90, 408), HOME = new BlockPos(1000, 140, 1000);
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;
    private static final UUID ENGINEER = UUID.nameUUIDFromBytes("Magma".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private final ServerLevel nether;
    private GeothermalPlant site, copy;
    private FakePlayer user, resident;
    private ServiceHatch loop, outlet;
    private GridBatteryBlockEntity battery;
    private int phase, since;
    private long mark;

    GeothermalRestart(ServerLevel level) { super(level); nether = level.getServer().getLevel(Level.NETHER); }

    private FakePlayer engineer(ServerLevel world, BlockPos base) {
        var maker = new FakePlayer(world, new GameProfile(ENGINEER, "Magma"));
        maker.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        maker.setPos(base.south(2).getCenter());
        return maker;
    }
    private GeothermalPlant build(ServerLevel world, BlockPos base, int size) {
        var maker = engineer(world, base);
        world.setBlockAndUpdate(base, ModBlocks.GEOTHERMAL_PLANT.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var plant = (GeothermalPlant) world.getBlockEntity(base);
        check(plant.bind(maker), "owner");
        for (int s = 0; s <= size; s++) {
            if (s > 0) check(plant.command(maker, LARGER), "expand");
            check(plant.plan().width() == 5 + 2 * s && plant.plan().height() == 4 + s, "dimensions");
        }
        for (var e : plant.plan().materials().entrySet())
            check(maker.getInventory().add(new ItemStack(e.getKey(), e.getValue())), "inventory");
        for (int layer = 0; layer < plant.plan().height(); layer++)
            check(plant.plan().build(maker, layer, false, 256) > 0, "layer " + layer);
        check(plant.command(maker, START), "ready " + plant.problem());
        check(maker.getInventory().isEmpty(), "consumed bill");
        return plant;
    }
    /** Fills the basin with this many sources. The reach of the largest plant is 13 by 13. */
    private void lake(int sources) {
        var center = BASE.north(4);
        int left = sources;
        for (var pos : BlockPos.betweenClosed(center.offset(-7, -5, -7), center.offset(7, -1, 7))) {
            boolean wall = Math.abs(pos.getX() - center.getX()) == 7 || Math.abs(pos.getZ() - center.getZ()) == 7 || pos.getY() == BASE.getY() - 5;
            var block = wall || left <= 0 ? Blocks.BASALT : Blocks.LAVA;
            if (!wall) left--;
            nether.setBlock(pos, block.defaultBlockState(), QUIET);
        }
    }
    @Override protected void start() {
        for (int x = -1; x <= 1; x++) for (int z = -2; z <= 1; z++) nether.setChunkForced((BASE.getX() >> 4) + x, (BASE.getZ() >> 4) + z, true);
        nether.getChunkAt(BASE);
        user = engineer(nether, BASE);
        resident = engineer(level, HOME);
        if (!resumed) {
            copy = build(level, ORIGIN, 0);
            var center = BASE.north(4);
            for (var pos : BlockPos.betweenClosed(center.offset(-9, -14, -9), center.offset(9, 9, 9)))
                nether.setBlock(pos, (pos.getY() < BASE.getY() ? Blocks.BASALT : Blocks.AIR).defaultBlockState(), QUIET);
            lake(100);
            site = build(nether, BASE, 2);
        } else {
            site = (GeothermalPlant) nether.getBlockEntity(BASE);
            battery = (GridBatteryBlockEntity) level.getBlockEntity(HOME);
            check(site != null && battery != null, "saved blocks");
        }
        var layout = site.plan().scan(nether, ENGINEER);
        check(layout.ready(), "layout " + layout.problem());
        loop = layout.port(WATER_INLET);
        outlet = layout.port(FE_OUTLET);
    }
    private void water(int amount) {
        var pipe = nether.getCapability(Capabilities.Fluid.BLOCK, loop.getBlockPos(), Direction.WEST);
        try (var tx = Transaction.openRoot()) {
            check(pipe.insert(FluidResource.of(Fluids.WATER), amount, tx) == amount, "water");
            tx.commit();
        }
    }
    private void next() { phase++; since = ticks; }
    private long total() { return outlet.energy() + (long) (battery == null ? 0 : battery.energy()); }
    private boolean initial() {
        int age = ticks - since;
        if (phase == 0 && age >= 25) {
            check(copy.condition() == Facility.Condition.DIMENSION && copy.generated() == 0, "Nether only " + copy.condition());
            check(site.condition() == Facility.Condition.MAGMA && site.lava() == 100 && site.generated() == 0, "shallow lake " + site.condition() + " " + site.lava());
            lake(676);
            next();
        } else if (phase == 1 && site.condition() == Facility.Condition.WATER) {
            check(site.lava() == 676 && site.percent() == 100, "deep lake");
            water(15000);
            next();
        } else if (phase == 2 && age >= 20) {
            check(site.condition() == Facility.Condition.WATER && site.generated() == 0, "the circuit has to be full");
            water(1000);
            next();
        } else if (phase == 3 && site.generated() > 0) {
            check(site.fins() == 4 && site.pulseTicks() == 10 && site.ratedPower() == 140 * ServiceHatch.REACTOR_SCALE, "half cooling " + site.ratedPower());
            check(user.getInventory().add(new ItemStack(ModBlocks.COOLING_FIN.get(), 4)), "upgrade");
            check(site.plan().build(user, 2, true, 4) == 4, "add fins");
            next();
        } else if (phase == 4 && site.condition() == Facility.Condition.SATURATED) {
            check(site.fins() == 8 && site.ratedPower() == 280 * ServiceHatch.REACTOR_SCALE, "full power " + site.ratedPower());
            check(outlet.energy() == site.generated() && loop.water() == 16000 && site.used() == 0, "closed circuit");
            check(!site.homed(), "no destination yet");
            level.setBlockAndUpdate(HOME, ModBlocks.GRID_BATTERY.get().defaultBlockState());
            battery = (GridBatteryBlockEntity) level.getBlockEntity(HOME);
            check(HomeGrid.toggle(resident, battery), "home");
            // From here on only the plant and the battery may keep their chunks.
            for (int x = -1; x <= 1; x++) for (int z = -2; z <= 1; z++) nether.setChunkForced((BASE.getX() >> 4) + x, (BASE.getZ() >> 4) + z, false);
            next();
        } else if (phase == 5 && age >= 400) {
            check(level.isPositionEntityTicking(HOME) && nether.isPositionEntityTicking(BASE), "both ends awake");
            check(site.homed() && site.running(), "sending " + site.condition());
            check(total() == site.generated(), "nothing lost on the way");
            check(battery.energy() > outlet.capacity() / 2, "arrived " + battery.energy());
            mark = site.generated();
            next();
        } else if (phase == 6 && age == 200) {
            check(site.generated() - mark == 200L * 280 * ServiceHatch.REACTOR_SCALE, "steady power " + (site.generated() - mark) / 200);
            lake(256);
            next();
        } else if (phase == 7 && age > 105) {
            check(site.percent() == 50 && site.ratedPower() == 140 * ServiceHatch.REACTOR_SCALE, "half a lake " + site.percent());
            lake(676);
            next();
        } else if (phase == 8 && age > 120) {
            check(site.percent() == 100 && total() == site.generated(), "balance before the restart");
            return true;
        }
        return false;
    }
    @Override protected boolean tick() {
        if (!resumed) return initial();
        int age = ticks - since;
        if (phase == 0 && age >= 60) {
            check(site.running() && site.homed() && loop.water() == 16000, "running again " + site.condition());
            check(battery.energy() > 0 && total() == site.generated(), "saved balance");
            check(level.isPositionEntityTicking(HOME), "battery woke with the save");
            // Letting it go stops the line without losing what is waiting.
            check(!HomeGrid.toggle(resident, battery), "let go");
            mark = battery.energy();
            next();
        } else if (phase == 1 && site.condition() == Facility.Condition.SATURATED && age > 110) {
            check(battery.energy() == mark && !site.homed() && total() == site.generated(), "line closed");
            check(HomeGrid.toggle(resident, battery), "home again");
            next();
        } else if (phase == 2 && age > 110) {
            // Its chunk was free to unload while it was not home.
            battery = (GridBatteryBlockEntity) level.getBlockEntity(HOME);
            check(site.homed() && site.running() && battery.energy() > mark && total() == site.generated(), "line open "
                    + site.homed() + " " + site.condition() + " " + (battery.energy() - mark) + " " + (total() - site.generated()));
            check(user.isAlive() && site.command(user, MODE) && site.command(user, STOP), "stop");
            next();
        } else if (phase == 3 && outlet.energy() == 0) {
            check(battery.energy() == site.generated(), "everything arrived");
            level.removeBlock(HOME, false);
            check(site.command(user, START), "start");
            battery = null;
            next();
        } else if (phase == 4 && age > 110) {
            check(!site.homed() && outlet.energy() > 0, "the link leaves with the battery");
            return true;
        }
        return false;
    }
}
