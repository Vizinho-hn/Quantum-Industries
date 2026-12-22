package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.DispatchYard;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.menu.FacilityMenu;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactorySurvey;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.orders.RequestPart.*;

final class YardRestart extends RestartScene {
    private static final BlockPos HUB = ORIGIN.south(4), GAP = HUB.north(7),
            CPU = ORIGIN.above(6), TURN = Chamber.outlet(CPU).below().west();
    private FakePlayer user;
    private DispatchYard yard;
    private ServiceHatch battery;
    private List<ServiceHatch> exits, inlets;
    private QuantumComputer desk;
    private PlantBlockEntity lathe;
    private int phase, timer, firstBay, firstCount, stop;
    private long paid;

    YardRestart(ServerLevel world) { super(world); }
    private boolean rule(int lane, RequestPart part, int count) {
        return yard.configure(user, DispatchYard.rule(lane, part, DispatchYard.TARGETS.indexOf(count)));
    }
    private void setup() {
        place(HUB, ModBlocks.DISPATCH_YARD.get());
        yard = (DispatchYard) level.getBlockEntity(HUB);
        for (int size = 0; size < 3; size++) {
            if (size > 0) check(yard.command(user, LARGER), "size");
            check(yard.plan().width() == size * 2 + 5 && yard.bays() == 2 + size * 2, "bay count");
        }
        check(yard.command(user, SMALLER), "middle");
        for (var e : yard.plan().materials().entrySet())
            check(user.getInventory().add(new ItemStack(e.getKey(), e.getValue())), "parts");
        for (int i = 0; i < yard.plan().height(); i++) check(yard.plan().build(user, i, false, 256) > 0, "construction");
        // The chamber stands above the yard. A riser brings its data socket down to the gap.
        for (int i = 1; i <= 5; i++) place(GAP.above(i), ModBlocks.DATA_BUS.get());
        place(TURN, Station.PRECISION_LATHE.block());
    }
    @Override protected void start() {
        user = player("Freight");
        user.setPos(HUB.south(2).getCenter());
        if (!resumed) setup();
        chamber = resumed ? Chamber.find(level, user, CPU) : Chamber.build(this, user, CPU);
    }
    @Override protected void begin() {
        yard = (DispatchYard) level.getBlockEntity(HUB);
        desk = chamber.desk();
        lathe = (PlantBlockEntity) level.getBlockEntity(TURN);
        var survey = yard.plan().scan(level, user.getUUID());
        check(survey.ready(), "structure " + survey.problem());
        battery = survey.port(FE_INLET);
        exits = survey.all(MATERIAL_OUTLET);
        inlets = survey.all(MATERIAL_INLET);
        check(exits.size() == 4 && inlets.size() == 4, "hatches");
        for (int i = 0; i < 4; i++) check(exits.get(i).getBlockPos().equals(yard.exit(i)), "orientation " + i);
        user.setPos(CPU.getCenter());
        check(desk.bind(user), "computer");
        user.setPos(HUB.south(2).getCenter());
        if (!resumed) {
            var menu = new FacilityMenu(6, user.getInventory(), HUB);
            user.containerMenu = menu;
            check(!menu.clickMenuButton(player("Other"), FacilityMenu.OPTION), "owner menu");
            check(!menu.clickMenuButton(user, FacilityMenu.OPTION + DispatchYard.rule(4, QUARTZ, 0)), "lane range");
            check(rule(0, PHASE_ROTOR, 1) && rule(1, BRONZE_GEAR, 4) && rule(2, COPPER_INGOT, 8)
                    && rule(3, IRON_INGOT, 1), "set targets");
            check(inlets.get(0).supply(new ItemStack(BRONZE_INGOT.item(), 14))
                    && inlets.get(1).supply(new ItemStack(ModItems.PLANT_GREASE.get(), 7))
                    && inlets.get(2).supply(new ItemStack(Items.COPPER_INGOT, 14))
                    && inlets.get(3).supply(new ItemStack(Items.IRON_INGOT, 2)), "feed");
            check(yard.command(user, START) && !yard.command(user, SMALLER), "enable");
            return;
        }
        firstBay = yard.lane();
        firstCount = yard.cargo().getCount();
        check(firstBay >= 0 && firstCount > 0 && yard.progress() > 0 && yard.sent(firstBay) == 0, "saved in transit");
        check(yard.target(1) == BRONZE_GEAR && yard.goal(1) == 4 && yard.target(2) == COPPER_INGOT, "targets survive");
        check(!rule(firstBay, TIN_INGOT, 1), "hold destination while carrying");
        user.setPos(CPU.getCenter());
        var r = FactorySurvey.read(4, user, desk);
        check(r.nodes().stream().anyMatch(n -> n.pos().equals(HUB)), "yard visible on hub");
        check(r.stock().stream().anyMatch(s -> s.item() == yard.cargo().getItem() && s.role() == FactoryReport.Role.WORKING),
                "carrying visible");
        user.setPos(HUB.south(2).getCenter());
        paid = yard.cost();
        stop = yard.progress();
        place(HUB.above(3), Blocks.AIR);
    }
    @Override protected boolean tick() {
        if (ticks > 1200) throw new AssertionError("stalled " + phase + " " + yard.statusDetail() + " " + desk.statusDetail()
                + " " + yard.ready() + " " + yard.sent(1) + " " + desk.queued() + " " + yard.lane());
        battery.receiveEnergy(512);
        desk.receiveEnergy(96);
        lathe.receiveEnergy(64);
        if (!resumed) {
            if (ticks == 12) {
                check(yard.condition() == Facility.Condition.NO_NETWORK, "broken link");
                place(GAP, ModBlocks.DATA_BUS.get());
            }
            if (ticks == 25) {
                check(yard.condition() == Facility.Condition.EXPORT && yard.supplied() == 0 && desk.queued() == 0,
                        "explicit export permission");
                desk.allowExport(true);
            }
            return yard.lane() >= 0 && yard.progress() >= 10;
        }
        switch (phase) {
            case 0 -> {
                if (ticks < 16) return false;
                check(yard.progress() == stop && !yard.complete() && yard.cost() == paid, "broken bridge holds stack");
                place(HUB.above(3), ModBlocks.GANTRY_RAIL.get());
                phase++;
            }
            case 1 -> {
                if (yard.sent(firstBay) < firstCount) return false;
                check(yard.sent(firstBay) == firstCount && exits.get(firstBay).product().getCount() == firstCount,
                        "exactly one delivery");
                phase++;
            }
            case 2 -> {
                if (yard.ready() < 3 || yard.lane() >= 0) return false;
                check(yard.comparator() == 11 && yard.sent(1) == 4 && yard.sent(2) == 8 && yard.sent(3) == 1,
                        "missing recipe cannot starve three other bays");
                check(rule(3, QUARTZ, 4), "change occupied bay");
                timer = ticks;
                phase++;
            }
            case 3 -> {
                if (ticks - timer < 15) return false;
                check(yard.jam() == 3 && exits.get(3).product().is(Items.IRON_INGOT), "wrong output guarded");
                check(rule(3, IRON_INGOT, 1) && rule(0, null, 1), "correct targets");
                check(yard.command(user, MODE) && yard.command(user, MODE), "redstone mode");
                check(exits.get(1).takeProduct(3).getCount() == 3, "take three");
                timer = ticks;
                phase++;
            }
            case 4 -> {
                if (ticks - timer < 30) return false;
                check(yard.sent(1) == 4 && desk.pending(BRONZE_GEAR) == 0, "wait for positive level");
                check(desk.pending(PHASE_ROTOR) == 0, "withdrawn route revokes backorder");
                place(HUB.south(), Blocks.REDSTONE_BLOCK);
                phase++;
            }
            case 5 -> {
                if (yard.sent(1) != 7) return false;
                check(yard.ready() == 3 && yard.comparator() == 15, "targets reached");
                check(exits.get(1).product().getCount() == 4 && desk.readyForPickup(BRONZE_GEAR) == 0, "only missing amount");
                check(yard.cycles() == 16 && yard.cost() == 2L * yard.supplied() + 4L * yard.cycles(), "metered movements");
                check(desk.stocked(BRONZE_INGOT.item()) == 0 && desk.stocked(ModItems.PLANT_GREASE.get()) == 0, "stock consumed");
                check(rule(0, PHASE_ROTOR, 1), "new blocked route");
                timer = ticks;
                phase++;
            }
            case 6 -> {
                if (desk.pending(PHASE_ROTOR) == 0) return false;
                place(GAP, Blocks.AIR);
                timer = ticks;
                phase++;
            }
            case 7 -> {
                if (ticks - timer < 30) return false;
                check(yard.condition() == Facility.Condition.NO_NETWORK && desk.pending(PHASE_ROTOR) == 0,
                        "cut data cable revokes future batches");
                check(yard.cycles() == 16 && yard.cargo().isEmpty(), "no stock lost");
                return true;
            }
        }
        return false;
    }
}
