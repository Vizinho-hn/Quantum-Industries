package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.facility.SuitTerminal;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** A sixteen-batch group stopped at 2/5 must survive a real server restart, charged once. */
final class QuantumRestart extends RestartScene {
    private static final BlockPos HUB = new BlockPos(6, 148, 10), OUTLET = new BlockPos(6, 149, 5), LATHE = OUTLET.east(),
            VAULT = new BlockPos(12, 148, 10), EDGE = HUB.offset(32, 0, 32);
    private FakePlayer user;
    private Cabinet hub;
    private QuantumComputer cpu;
    private PlantBlockEntity lathe;
    private ServiceHatch power;
    private int phase;

    QuantumRestart(ServerLevel level) { super(level); }
    private int stock(Item item) { return cpu.inventory().countItem(item); }
    private void attach() {
        hub = (Cabinet) level.getBlockEntity(HUB);
        cpu = hub.computer();
        lathe = (PlantBlockEntity) level.getBlockEntity(LATHE);
        power = hub.plan().scan(level, user.getUUID()).port(FE_INLET);
    }
    private void held() {
        check(cpu.accelerated() && cpu.batches() == 16 && cpu.inFlight() == 1, "one group of 16, " + cpu.batches());
        check(cpu.owns(lathe.commission(), LATHE) && lathe.commission().parallel() == 16, "reservation");
        check(lathe.progress() == 2 && lathe.duration() == 5 && lathe.energy() == 2, "held at 2/5, " + lathe.progress());
        check(lathe.stack(0).getCount() == 32 && lathe.stack(1).getCount() == 16, "ingredients in the lathe");
        check(stock(RequestPart.BRONZE_INGOT.item()) == 0 && stock(RequestPart.BRONZE_GEAR.item()) == 0, "no copy in stock");
        check(cpu.fees() == 16L * (32 + 5) + hub.cost(), "dispatch charged once " + cpu.fees());
    }
    private void wear(ItemStack plate) {
        user.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        user.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        user.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
        user.setItemSlot(EquipmentSlot.CHEST, plate);
    }
    /** The pairing lives in the save. The chestplate waits in a barrel between the two servers. */
    private void remote(boolean pair) {
        if (pair) {
            wear(new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()));
            user.setPos(HUB.south(3).getBottomCenter());
            user.setYRot(180);
            user.setYHeadRot(180);
            user.setXRot(18);
            SuitTerminal.press(user, true);
            place(VAULT, Blocks.BARREL);
            ((BarrelBlockEntity) level.getBlockEntity(VAULT)).setItem(0, user.getItemBySlot(EquipmentSlot.CHEST).copy());
        }
        user.setPos(HUB.south(40).getCenter());
        wear(new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()));
        SuitTerminal.press(user, false);
        check(!cpu.serves(user), "unpaired suit");
        wear(((BarrelBlockEntity) level.getBlockEntity(VAULT)).getItem(0).copy());
        SuitTerminal.press(user, false);
        check(!cpu.canUse(user) && cpu.serves(user), "paired suit 40 blocks away");
        user.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        check(!cpu.serves(user), "missing helmet");
        user.setPos(HUB.south(2).getCenter());
    }
    @Override protected void start() {
        user = player("Cabinetmaker");
        user.setPos(HUB.south(2).getCenter());
        if (resumed) {
            attach();
            held();
            return;
        }
        place(HUB, ModBlocks.CABINET_CONSOLE.get());
        hub = (Cabinet) level.getBlockEntity(HUB);
        check(hub.bind(user), "claim");
        for (var e : hub.plan().materials().entrySet())
            for (int left = e.getValue(); left > 0; left -= 64)
                check(user.getInventory().add(new ItemStack(e.getKey(), Math.min(64, left))), "space");
        for (int i = 0; i < hub.plan().height(); i++) check(hub.plan().build(user, i, false, 256) > 0, "layer " + i);
        place(OUTLET, ModBlocks.DATA_BUS.get());
        place(LATHE, Station.PRECISION_LATHE.block());
        attach();
        check(hub.plan().scan(level, user.getUUID()).port(CRYOGENIC_INLET)
                .supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "nitrogen");
        check(hub.command(user, START), "start");
        check(cpu.supply(new ItemStack(RequestPart.BRONZE_INGOT.item(), 32))
                && cpu.supply(new ItemStack(ModItems.PLANT_GREASE.get(), 16)), "ingredients");
        lathe.receiveEnergy(12);
    }
    @Override protected boolean tick() {
        power.receiveEnergy(512);
        if (ticks > 600) throw new AssertionError(hub.condition() + " / " + cpu.state() + " / " + phase + " / " + cpu.inFlight());
        if (!resumed) {
            if (phase == 0 && cpu.workAllowed() && cpu.energy() >= 16 * 37) {
                check(cpu.toggleAcceleration(), "quantum mode");
                check(cpu.request(RequestPart.BRONZE_GEAR, 16), "order");
                phase++;
            }
            if (phase == 0 || lathe.progress() < 2) return false;
            if (phase++ < 20) return false;
            held();
            check(level.isPositionEntityTicking(EDGE), "area kept");
            remote(true);
            return true;
        }
        if (phase == 0 && ticks > 20 && cpu.workAllowed()) {
            held();
            check(level.isPositionEntityTicking(EDGE), "area reloaded with the save");
            remote(false);
            lathe.receiveEnergy(13);
            phase++;
        }
        if (phase == 9) return !level.isPositionEntityTicking(EDGE);
        if (phase == 0 || cpu.queued() > 0 || cpu.occupied()) return false;
        check(stock(RequestPart.BRONZE_GEAR.item()) == 16 && stock(ModItems.PLANT_GREASE.get()) == 0
                && stock(RequestPart.BRONZE_INGOT.item()) == 0 && lathe.inventory().isEmpty(), "sixteen gears once");
        check(lathe.energy() == 0, "25 FE across both processes " + lathe.energy());
        check(hub.command(user, STOP), "stop");
        phase = 9;
        return false;
    }
}
