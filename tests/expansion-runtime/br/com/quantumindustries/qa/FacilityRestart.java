package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.menu.FacilityMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

final class FacilityRestart extends RestartScene {
    private static final BlockPos HUB = new BlockPos(6, 148, 10), LAB = HUB.east(6);
    private final List<PlantBlockEntity> cells = new ArrayList<>();
    private FakePlayer user;
    private Cabinet hub;
    private Calibration lab;
    private QuantumComputer cpu;
    private ServiceHatch power, cold, labPower, labCold, input, output;
    private int phase, held;
    private BlockPos rack;
    private int[] paused;

    FacilityRestart(ServerLevel level) { super(level); }
    private void supply(Facility core) {
        for (var e : core.plan().materials().entrySet()) {
            int left = e.getValue();
            while (left > 0) {
                int n = Math.min(64, left);
                check(user.getInventory().add(new ItemStack(e.getKey(), n)), "space " + e.getKey());
                left -= n;
            }
        }
    }
    private void make(Facility core) {
        user.setPos(core.getBlockPos().south(2).getCenter());
        check(core.bind(user), "claim");
        supply(core);
        for (int i = 0; i < core.plan().height(); i++)
            check(core.plan().build(user, i, false, 256) > 0, "layer " + i);
        check(core.plan().build(user, 0, false, 256) == 0, "do not double bill");
        for (var e : core.plan().materials().keySet())
            check(user.getInventory().countItem(e.asItem()) == 0, "one charge for " + e);
        var inspection = core.plan().scan(level, user.getUUID());
        check(inspection.ready() && inspection.matched() == core.plan().required(),
                "formed " + inspection.fault() + " " + inspection.problem());
    }
    private void attach() {
        hub = (Cabinet) level.getBlockEntity(HUB);
        lab = (Calibration) level.getBlockEntity(LAB);
        cpu = hub.computer();
        var bay = hub.plan().scan(level, user.getUUID());
        rack = hub.plan().cells().stream().filter(c -> c.block() == ModBlocks.MEMORY_RACK.get()).findFirst().orElseThrow().pos();
        power = bay.port(FE_INLET);
        cold = bay.port(CRYOGENIC_INLET);
        var sample = lab.plan().scan(level, user.getUUID());
        labPower = sample.port(FE_INLET);
        labCold = sample.port(CRYOGENIC_INLET);
        input = sample.port(MATERIAL_INLET);
        output = sample.port(MATERIAL_OUTLET);
        for (int i = 0; i < 4; i++) cells.add((PlantBlockEntity) level.getBlockEntity(new BlockPos(2 + i * 2, 149, 0)));
        user.setPos(HUB.south(2).getCenter());
    }
    @Override protected void start() {
        user = player("Cabinetmaker");
        if (resumed) {
            attach();
            check(cpu.inFlight() == 4 && hub.enabled() && hub.tier() == 2, "four restored runs");
            check(lab.readings() > 0 && lab.cost() == 120L * lab.readings(), "pulse history");
            check(labCold.coolant() == 1000 - 50 * lab.readings() && labCold.product().getCount() == 1, "gas balance");
            for (var cell : cells)
                check(cpu.owns(cell.commission(), cell.getBlockPos()) && cell.stack(0).is(RequestPart.BRONZE_GEAR.item()) && cell.stack(0).getCount() == 1, "reservation retained");
            level.setBlockAndUpdate(rack, Blocks.AIR.defaultBlockState());
            return;
        }
        for (int i = 0; i < 2; i++) {
            var test = HUB.above(8 + 8 * i);
            level.setBlockAndUpdate(test, ModBlocks.CABINET_CONSOLE.get().defaultBlockState()
                    .setValue(HORIZONTAL_FACING, i == 0 ? Direction.WEST : Direction.EAST));
            var small = (Cabinet) level.getBlockEntity(test);
            user.setPos(test.south(2).getCenter());
            if (i == 1) check(small.command(user, LARGER), "medium");
            var footprint = small.plan();
            check(footprint.width() == 5 + 2 * i && footprint.height() == i + 5, "size");
            make(small);
            check(small.limit() == 2 + i && !small.computer().canUse(user), "unprepared core");
        }
        place(LAB, ModBlocks.CALIBRATION_CHAMBER.get());
        lab = (Calibration) level.getBlockEntity(LAB);
        make(lab);
        check(lab.command(user, START), "start calibration");
        place(HUB, ModBlocks.CABINET_CONSOLE.get());
        hub = (Cabinet) level.getBlockEntity(HUB);
        user.setPos(HUB.south(2).getCenter());
        check(hub.command(user, LARGER) && hub.command(user, LARGER) && !hub.command(user, LARGER), "bounds");
        var blocked = hub.plan().cells().getFirst().pos();
        place(blocked, Blocks.CHEST);
        check(hub.plan().build(user, 0, false, 256) == 0 && level.getBlockState(blocked).is(Blocks.CHEST), "keep chest");
        check(!hub.command(user, START) && hub.fault() == Blueprint.Fault.OCCUPIED, "missing detail");
        place(blocked, Blocks.AIR);
        make(hub);
        var other = player("NotOwner");
        other.setPos(user.position());
        var menu = new FacilityMenu(4, user.getInventory(), HUB);
        user.containerMenu = menu;
        check(!menu.clickMenuButton(other, START.ordinal()) && !menu.clickMenuButton(user, -100), "wrong user and command");
        for (int x = 2; x <= 8; x++) place(new BlockPos(x, 149, 1), ModBlocks.DATA_BUS.get());
        for (int i = 0; i < 4; i++) place(new BlockPos(2 + i * 2, 149, 0), Station.PRECISION_LATHE.block());
        attach();
        check(power.electric(power.face()) != null && power.electric(power.face().getOpposite()) == null, "electric orientation");
        check(cold.items(cold.face()) != null && cold.items(cold.face().getOpposite()) == null, "cryo orientation");
        check(!cold.supply(new ItemStack(ModItems.EMPTY_CYLINDER.get())), "wrong cryogen");
        check(input.supply(new ItemStack(ModItems.RAW_CORE.get())) && labCold.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "lab supplies");
        check(cold.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 3)), "cabinet supply");
        check(hub.command(user, START) && !hub.command(user, SMALLER), "lock");
        // A rotor runs long enough to trip after repairing the rack and repeating preparation.
        check(cpu.supply(new ItemStack(RequestPart.BRONZE_GEAR.item(), 4)) &&
                cpu.supply(new ItemStack(RequestPart.PHASE_CHIP.item(), 4)), "feeder");
    }
    @Override protected boolean tick() {
        for (var cell : cells) cell.receiveEnergy(64);
        power.receiveEnergy(512);
        labPower.receiveEnergy(512);
        if (ticks > 780) throw new AssertionError(hub.condition() + " / " + hub.statusDetail() + " / " + cpu.state()
                + " / " + cpu.inFlight() + " / " + phase + " / " + lab.readings());
        if (!resumed) {
            if (phase == 0 && cpu.workAllowed()) {
                check(hub.fins() == 1 && hub.lanes() == 1 && hub.demand() == 16, "undercooled throttle");
                check(hub.command(user, MODE) && hub.command(user, MODE), "turbo");
                check(cpu.request(RequestPart.PHASE_ROTOR, 4), "parallel order");
                phase++;
            }
            if (ticks > 200 && cpu.inFlight() != 4) throw new AssertionError("no parallel work " + cpu.state()
                    + " " + hub.condition() + " " + cpu.inFlight() + " " + cpu.cables());
            return cpu.inFlight() == 4 && cells.getFirst().progress() >= 28;
        }
        switch (phase) {
            case 0 -> {
                if (ticks < 9) return false;
                check(!hub.complete() && hub.problem().pos().equals(rack), "rack diagnostic");
                paused = cells.stream().mapToInt(PlantBlockEntity::progress).toArray();
                phase++;
            }
            case 1 -> {
                for (int i = 0; i < cells.size(); i++) check(cells.get(i).progress() == paused[i], "work while broken");
                if (ticks < 24) return false;
                var part = hub.plan().cells().stream().filter(c -> c.pos().equals(rack)).findFirst().orElseThrow();
                level.setBlockAndUpdate(rack, part.state().setValue(HORIZONTAL_FACING, part.face().getOpposite()));
                check(hub.plan().scan(level, user.getUUID()).fault() == Blueprint.Fault.TURN, "rotated rack");
                level.setBlockAndUpdate(rack, part.state());
                phase++;
            }
            case 2 -> {
                if (hub.condition() != Facility.Condition.TEMP) return false;
                held = cells.getFirst().progress();
                check(held < 120 && cpu.inFlight() == 4, "trip before finishing");
                user.getInventory().add(new ItemStack(ModItems.COOLING_FIN.get(), 3));
                check(hub.plan().build(user, hub.plan().height() - 1, true, 3) == 3, "upgrade");
                check(hub.command(user, MODE), "auto");
                phase++;
            }
            case 3 -> {
                if (hub.condition() == Facility.Condition.TEMP || !hub.ready()) {
                    check(cells.getFirst().progress() == held, "no hot progress");
                    return false;
                }
                check(hub.lanes() == 4 && hub.cooling() == 16, "full capacity");
                phase++;
            }
            default -> {
                if (cpu.queued() > 0 || lab.cycles() == 0) return false;
                check(lab.cost() == 1200 && lab.used() == 500 && lab.readings() == 10, "ten measurements");
                check(labCold.coolant() == 500 && labCold.product().getCount() == 1, "half a cylinder");
                check(output.takeProduct(1).is(ModItems.CALIBRATED_CORE.get()) && output.takeProduct(1).isEmpty(), "one core");
                check(cpu.inFlight() == 0 && cpu.operations() == 4 && cpu.delivered() == 4, "four rotor order");
                check(cpu.inventory().countItem(RequestPart.PHASE_ROTOR.item()) == 4 &&
                        cpu.inventory().countItem(RequestPart.BRONZE_GEAR.item()) == 0 &&
                        cpu.inventory().countItem(RequestPart.PHASE_CHIP.item()) == 0, "no duplicates");
                check(cpu.fees() == 4L * 24 + hub.cost(), "no repeated charge");
                check(hub.used() == 1000 && cold.coolant() == 3000 - hub.used() && cold.product().getCount() == 1, "billing");
                check(hub.command(user, STOP) && hub.command(user, CLEAR), "detach");
                check(!cpu.workAllowed() && !cpu.linkedTo(HUB), "detached core must remain offline");
                return true;
            }
        }
        return false;
    }
}
