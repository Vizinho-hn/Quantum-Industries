package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.FusionPlant;
import br.com.quantumindustries.facility.ServiceHatch;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.Facility.Condition.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

final class FusionRestart extends PlantRestart {
    private static final BlockPos BASE = ORIGIN.south(5);
    private static final int PULSE = 19200 * ServiceHatch.REACTOR_SCALE, FIRST = PULSE * 26;
    private FusionPlant plant;
    private ServiceHatch d, h, ash, shells, cryo, input;
    private List<ServiceHatch> terminals;
    private int phase, marker;
    private long delivered;
    FusionRestart(ServerLevel level) { super(level); }
    @Override protected void start() {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 0; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
    }
    private void setup() {
        user = player("Tori");
        if (!resumed) {
            var a = build(BASE.above(18), ModBlocks.FUSION_PLANT.get(), FusionPlant.class, 0, false);
            check(a.curve().percent() == 65 && a.power() == 416 * ServiceHatch.REACTOR_SCALE && a.plan().width() == 11, "minimum");
            check(a.configure(user, 6) && a.curve().percent() == 92 && a.power() == 588 * ServiceHatch.REACTOR_SCALE, "nominal");
            check(!a.configure(user, 8) && a.configure(user, 7) && !a.cold(), "limit and fins");
            check(a.command(user, STOP), "stop");
            var b = build(BASE.above(31), ModBlocks.FUSION_PLANT.get(), FusionPlant.class, 1, true);
            check(b.plan().width() == 15 && b.outlets() == 4 && b.fins() == 8, "medium structure");
            check(b.command(user, STOP), "stop");
            plant = build(BASE, ModBlocks.FUSION_PLANT.get(), FusionPlant.class, 2, true);
            check(plant.configure(user, 6) && plant.configure(user, 7) && plant.power() == 3840 * ServiceHatch.REACTOR_SCALE, "peak");
            check(plant.plan().width() == 19 && plant.plan().height() == 9 && plant.fins() == 12, "large structure");
            check(!plant.configure(player("Rodrigo"), 2), "ownership");
        } else {
            plant = (FusionPlant)level.getBlockEntity(BASE);
            check(plant.generated() == FIRST && plant.pulse() == 26 && !plant.charged(), "interrupted burn");
            check(plant.starts() == 1 && plant.cost() == 20480 && plant.used() == 3480, "bill persisted");
            phase = 6;
        }
        var ports = plant.plan().scan(level, user.getUUID());
        check(ports.ready() && ports.all(FE_OUTLET).size() == 8, "eight ports");
        d = ports.port(1, MATERIAL_INLET);
        h = ports.port(2, MATERIAL_INLET);
        ash = ports.port(1, MATERIAL_OUTLET);
        shells = ports.port(2, MATERIAL_OUTLET);
        input = ports.port(FE_INLET);
        cryo = ports.port(CRYOGENIC_INLET);
        terminals = ports.all(FE_OUTLET);
        user.setPos(BASE.south(2).getCenter());
        marker = ticks;
    }
    private long stored() {
        return terminals.stream().mapToLong(ServiceHatch::energy).sum();
    }
    @Override protected boolean tick() {
        if (ticks < 16 || !level.isPositionEntityTicking(BASE.north(18).east(9))
                || !level.isPositionEntityTicking(BASE.west(9))) return false;
        if (plant == null) setup();
        if (phase >= 2) input.receiveEnergy(512);
        if (phase >= 7) {
            for (int i = phase == 7 ? 1 : 0; i < terminals.size(); i++)
                delivered += terminals.get(i).extractEnergy(ServiceHatch.OUTLET_RATE);
            if (plant.generated() != stored() + delivered) throw new AssertionError("energy imbalance");
        }
        var state = plant.condition();
        if (ticks > 1740) throw new AssertionError("stalled " + phase + " " + state + " at " + plant.pulse());
        if (phase == 0 && state == INPUT) {
            check(d.supply(new ItemStack(ModItems.DEUTERIUM_CYLINDER.get(), 2)), "deuterium");
            phase++;
        } else if (phase == 1 && ticks - marker > 15) {
            check(d.stock().getCount() == 2 && plant.cost() == 0 && state == INPUT, "no separate debit");
            check(h.supply(new ItemStack(ModItems.HELIUM3_CYLINDER.get(), 2)), "helium");
            check(plant.command(user, STOP), "stop");
            place(BASE.south(), Blocks.REDSTONE_BLOCK);
            check(plant.command(user, START), "arm");
            phase++;
            marker = ticks;
        } else if (phase == 2 && ticks - marker > 10) {
            check(state == HALTED && plant.warmup() == 0, "inhibit");
            place(BASE.south(), Blocks.AIR);
            phase++;
        } else if (phase == 3 && state == COOLANT) {
            check(plant.cost() == 0 && h.stock().getCount() == 2, "no nitrogen");
            check(cryo.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 20)), "cryogen");
            phase++;
        } else if (phase == 4 && plant.warmup() > 0) {
            marker = ticks;
            check(plant.generated() == 0 && plant.cost() == 640 && d.stock().getCount() == 2, "igniting");
            phase++;
        } else if (phase == 5 && ticks - marker < 34) {
            check(plant.command(user, ABOVE) && plant.warmup() == 1 + (ticks - marker) / 5, "menu pulse timing");
        } else if (phase == 5 && state == SATURATED) {
            check(!plant.charged() && plant.pulse() == 26 && plant.generated() == FIRST, "quench");
            check(plant.generated() == stored() && plant.buffer() == FIRST, "no lost FE");
            check(h.stock().getCount() == 1 && d.stock().getCount() == 1 && ash.product().isEmpty(), "one pair only");
            return true;
        } else if (phase == 6 && ticks - marker > 12) {
            check(state == SATURATED && stored() == FIRST && plant.generated() == FIRST, "held");
            phase++;
        } else if (phase == 7 && plant.pulse() == 40) {
            check(terminals.getFirst().energy() == ServiceHatch.OUTLET_CAPACITY && plant.generated() == 40L * PULSE, "redistributed");
            phase++;
        } else if (phase == 8 && plant.cycles() == 1) {
            check(plant.starts() == 2 && plant.charged() && plant.generated() == 1_920_000L * ServiceHatch.REACTOR_SCALE, "ready for next pair");
            phase++;
        } else if (phase == 9 && state == INPUT && stored() == 0) {
            check(plant.cycles() == 2 && delivered == 3_840_000L * ServiceHatch.REACTOR_SCALE && delivered == plant.generated(), "all power exported");
            check(plant.starts() == 2 && plant.cost() == 40960 && plant.used() == 15840, "no third ignition");
            check(ash.product().is(ModItems.HELIUM4_CYLINDER.get()) && ash.product().getCount() == 2, "He-4");
            check(shells.product().is(ModItems.EMPTY_CYLINDER.get()) && shells.product().getCount() == 2, "returned");
            check(cryo.product().getCount() == 16 && cryo.coolant() == 4160, "all nitrogen accounted");
            return true;
        }
        return false;
    }
}
