package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.QuantumArmor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.facility.ReconstructionChamber.*;

public final class PhaseRestart extends PlantRestart {
    private static final BlockPos VAULT = ORIGIN.west(3);
    private ReconstructionChamber chamber;
    private ServiceHatch feed, battery, gas;
    private int phase;
    private ItemStack plate;

    PhaseRestart(ServerLevel level) { super(level); }
    private void suit(ServerPlayer actor, ItemStack chest) {
        actor.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        actor.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        actor.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
        actor.setItemSlot(EquipmentSlot.CHEST, chest);
        check(QuantumArmor.complete(actor), "full suit");
    }
    private void bracer() {
        var wrist = new ItemStack(ModItems.PHASE_BRACER.get());
        user.setItemInHand(InteractionHand.MAIN_HAND, wrist);
        check(PhaseDrive.select(user) == wrist && PhaseDrive.charge(wrist) == 32, "held bracer priority");
        var base = ORIGIN.east(4);
        place(base, Blocks.LODESTONE);
        var click = new UseOnContext(user, InteractionHand.MAIN_HAND,
                new BlockHitResult(base.getCenter(), Direction.UP, base, false));
        check(wrist.getItem().useOn(click) == InteractionResult.SUCCESS, "stone recorded");
        check(PhaseDrive.tag(wrist).getLongOr("lodestone", 0) == base.asLong(), "stone address");
        var visitor = player("Gadget");
        visitor.setItemInHand(InteractionHand.MAIN_HAND, wrist.copy());
        check(!PhaseDrive.jump(visitor, true), "foreign bracer");
        place(base.above(2), Blocks.STONE);
        check(!PhaseDrive.jump(user, true) && PhaseDrive.charge(wrist) == 32, "stone blocked no charge");
        level.removeBlock(base.above(2), false);
        check(PhaseDrive.safe(user, level, base.above()), "clear platform");
        place(base, Blocks.MAGMA_BLOCK);
        check(!PhaseDrive.safe(user, level, base.above()), "magma");
        place(base, Blocks.STONE);
        for (int i = 1; i < 6; i++) place(base.south(i), Blocks.STONE);
        user.setPos(base.south(5).above().getBottomCenter());
        user.setYRot(180);
        user.setXRot(20);
        check(PhaseDrive.aim(user, 32) != null, "found floor by sight");
        place(base.south(3).above(2), Blocks.STONE);
        place(base.south(4).above(), Blocks.STONE);
        var near = PhaseDrive.aim(user, 32);
        check(near == null || near.getZ() > base.south(3).getZ(), "cannot pass through wall");
        user.setPos(ORIGIN.south(2).getCenter());
        var vial = new ItemStack(ModItems.ENDERIN_VIAL.get(), 2);
        user.setItemInHand(InteractionHand.OFF_HAND, vial);
        user.setShiftKeyDown(true);
        PhaseDrive.charge(wrist, -99);
        check(PhaseDrive.charge(wrist) == 0 && !PhaseDrive.jump(user, false), "empty");
        wrist.getItem().use(level, user, InteractionHand.MAIN_HAND);
        check(PhaseDrive.charge(wrist) == 32 && vial.getCount() == 1
                && user.getInventory().countItem(Items.GLASS_BOTTLE) == 1, "refill returns glass");
        wrist.getItem().use(level, user, InteractionHand.MAIN_HAND);
        check(vial.getCount() == 1, "full avoids waste");
        user.setShiftKeyDown(false);
        user.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        user.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        user.getInventory().setItem(15, wrist);
        check(PhaseDrive.select(user) == plate, "suit preferred");
        user.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        check(PhaseDrive.select(user) == wrist, "use from inventory");
        user.setItemSlot(EquipmentSlot.CHEST, plate);
    }
    @Override protected void start() {
        user = player("Tess");
        if (resumed) {
            chamber = (ReconstructionChamber) level.getBlockEntity(ORIGIN);
            plate = ((BarrelBlockEntity) level.getBlockEntity(VAULT)).removeItemNoUpdate(0);
            suit(user, plate);
            check(chamber.wearsLinkedSuit(user), "chamber, serial and world survived restart");
            check(chamber.enabled() && chamber.stored() == 1 && chamber.progress() == 600 && chamber.coolingEnabled(), "partial restore");
            check(chamber.command(user, START) && chamber.coupled(), "resurvey fins");
        } else {
            chamber = build(ORIGIN, ModBlocks.RECONSTRUCTION_CHAMBER.get(), ReconstructionChamber.class, 0, false);
            check(chamber.curve().percent() == 65 && response(320, false) == 91 && response(320, true) == 100
                    && response(360, false) == 65 && response(480, true) < 20, "resonance");
            check(!chamber.configure(user, BIND), "missing armor");
            plate = new ItemStack(ModItems.QUANTUM_CHESTPLATE.get());
            suit(user, plate);
            check(PhaseDrive.charge(plate) == 128 && plate.getMaxDamage() == 720, "late armor");
            check(chamber.configure(user, BIND) && chamber.wearsLinkedSuit(user), "activate");
            check(!chamber.getUpdateTag(level.registryAccess()).contains("phase_link"), "private");
            var guest = player("Ion");
            suit(guest, plate.copy());
            check(!chamber.configure(guest, UNBIND) && !chamber.wearsLinkedSuit(guest) && !recall(guest, true), "owner");
            var old = plate.copy();
            check(chamber.configure(user, BIND), "replace");
            user.setItemSlot(EquipmentSlot.CHEST, old);
            check(!chamber.wearsLinkedSuit(user), "old serial");
            user.setItemSlot(EquipmentSlot.CHEST, plate);
            check(!recall(user, true), "no rescue if not paid");
            check(chamber.configure(user, 4) && chamber.configure(user, settingsCount())
                    && chamber.curve().percent() == 91, "peak needs fins");
            fins(chamber);
            check(chamber.command(user, START) && chamber.curve().percent() == 100, "cold");
            bracer();
            place(VAULT, Blocks.BARREL);
        }
        var ports = chamber.plan().scan(level, user.getUUID());
        feed = ports.port(MATERIAL_INLET);
        gas = ports.port(CRYOGENIC_INLET);
        battery = ports.port(FE_INLET);
        if (!resumed) {
            check(feed.supply(new ItemStack(ModItems.ECHO_MATRIX.get(), 5)), "feed");
        } else {
            check(chamber.cost() == 7200 && chamber.used() == 360 && gas.coolant() == 1640, "paid");
            check(feed.stock().getCount() == 3 && chamber.workInProgress().getFirst().getCount() == 1, "matrix");
        }
    }
    @Override protected boolean tick() {
        battery.receiveEnergy(512);
        if (!resumed) {
            if (phase == 0 && chamber.condition() == Facility.Condition.COOLANT) {
                check(chamber.cost() == 0 && feed.stock().getCount() == 5, "hold before nitrogen");
                check(gas.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 2)), "coolant");
                phase++;
            }
            if (chamber.stored() == 1 && chamber.progress() == 600) {
                check(chamber.cost() == 7200 && chamber.used() == 360, "30 steps");
                user.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                ((BarrelBlockEntity) level.getBlockEntity(VAULT)).setItem(0, plate);
                return true;
            }
            return false;
        }
        if (phase == 0 && chamber.stored() == 2 && chamber.progress() == 300) {
            check(chamber.command(user, STOP) && chamber.command(user, CLEAR) && !chamber.command(user, CLEAR)
                    && user.getInventory().countItem(ModItems.ECHO_MATRIX.get()) == 1, "refund once");
            check(chamber.command(user, START), "restart");
            phase++;
        }
        if (chamber.stored() < LIMIT) return false;
        check(chamber.cost() == 75 * 240 && chamber.used() == 75 * 12 && chamber.cycles() == LIMIT, "three plus three steps");
        check(feed.stock().getCount() == 1 && chamber.comparator() == 15, "saturates");
        var exit = chamber.landing();
        check(PhaseDrive.safe(user, level, exit), "open landing");
        place(exit.above(), Blocks.STONE);
        check(!recall(user, true) && chamber.stored() == LIMIT, "blocked pad");
        level.removeBlock(exit.above(), false);
        PhaseDrive.charge(plate, 0);
        check(!PhaseDrive.jump(user, true) && !recall(user, true) && chamber.stored() == LIMIT,
                "fake connection refuses teleport, keep emergency reserve");
        int before = battery.energy();
        check(chamber.configure(user, RECHARGE) && PhaseDrive.charge(plate) == 128
                && before - battery.energy() == PRICE * 128, "paid charge");
        check(!chamber.configure(user, RECHARGE), "no double charge");
        check(chamber.configure(user, UNBIND) && !chamber.wearsLinkedSuit(user)
                && !chamber.linked() && !recall(user, true), "revoked");
        check(chamber.configure(user, BIND) && chamber.command(user, STOP) && !recall(user, true), "power switch");
        level.removeBlock(ORIGIN, false);
        check(!recall(user, true), "removed");
        return true;
    }
}
