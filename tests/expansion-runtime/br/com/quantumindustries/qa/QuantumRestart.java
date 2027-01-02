package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.facility.SuitTerminal;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.SuitAdaptation;
import br.com.quantumindustries.item.personal.SuitAdaptation.Piece;
import br.com.quantumindustries.item.personal.SuitAdaptation.Need;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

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
    private ItemStack plate() { return user.getItemBySlot(EquipmentSlot.CHEST); }
    private int left(Need need) { return SuitAdaptation.reserve(plate(), need); }
    /** Runs one tick of the suit in the given block. The fake player does not tick by itself. */
    private void alone(Mob threat, Vec3 offset, Piece piece, String name) {
        user.getPersistentData().remove("suit_awake");
        threat.setPos(user.position().add(offset));
        dip(Blocks.AIR, 14);
        check(SuitAdaptation.pieces(plate()) == 1 << piece.ordinal(), name + " " + SuitAdaptation.pieces(plate()));
    }
    /** An arrow flying straight at the wearer's front, at the given height. */
    private void shoot(double height, Piece piece) {
        user.getPersistentData().remove("suit_awake");
        var arrow = EntityType.ARROW.create(level, EntitySpawnReason.COMMAND);
        arrow.setPos(user.position().add(0, height, 8));
        arrow.setDeltaMovement(0, 0, -2);
        level.addFreshEntity(arrow);
        dip(Blocks.AIR, 14);
        arrow.discard();
        check(SuitAdaptation.pieces(plate()) == (piece == null ? 0 : 1 << piece.ordinal()),
                "arrow at " + height + " " + SuitAdaptation.pieces(plate()));
    }
    private void dip(Block block, int clock) {
        var at = user.blockPosition();
        for (int y = 0; y < 2; y++) level.setBlock(at.above(y), block.defaultBlockState(), 2);
        user.tickCount = clock;
        user.baseTick();
        SuitAdaptation.tick(new PlayerTickEvent.Post(user));
        NaniteSwarm.tick(new PlayerTickEvent.Post(user));
        for (int y = 0; y < 2; y++) level.setBlock(at.above(y), Blocks.AIR.defaultBlockState(), 2);
    }
    private void retry() { for (var need : Need.values()) user.getPersistentData().remove("suit_retry" + need); }
    private void adapt() {
        wear(((BarrelBlockEntity) level.getBlockEntity(VAULT)).getItem(0).copy());
        user.setInvulnerable(false);
        user.connection.markClientLoaded();
        user.setPos(HUB.south(40).getBottomCenter());
        var swim = user.getAttribute(NeoForgeMod.SWIM_SPEED);
        double pace = swim.getValue();
        check(cpu.serves(user), "link for supplies");
        check(!SuitAdaptation.hidden(plate()), "visible at first");
        SuitAdaptation.camouflage(user);
        dip(Blocks.AIR, 4);
        check(SuitAdaptation.hidden(plate()), "camouflage");
        var hunter = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
        hunter.setPos(user.position().add(6, 0, 0));
        level.addFreshEntity(hunter);
        dip(Blocks.AIR, 8);
        check(SuitAdaptation.hidden(plate()), "a calm monster is no danger");
        hunter.setTarget(user);
        dip(Blocks.AIR, 12);
        check(hunter.getTarget() == user && SuitAdaptation.pieces(plate()) == 1 << Piece.LEFT_GAUNTLET.ordinal(), "only the side under attack");
        user.getPersistentData().remove("suit_awake");
        hunter.setPos(user.position().add(0, 0, 4));
        dip(Blocks.AIR, 14);
        check(SuitAdaptation.pieces(plate()) == 1 << Piece.CHEST.ordinal(), "the chest faces the front");
        user.getPersistentData().remove("suit_awake");
        hunter.setPos(user.position().add(0, 0, 12));
        dip(Blocks.AIR, 14);
        check(SuitAdaptation.hidden(plate()), "too far to hit");
        alone(hunter, new Vec3(0, 3, 1), Piece.HELMET, "an attack from above");
        hunter.discard();
        var bug = EntityType.SILVERFISH.create(level, EntitySpawnReason.COMMAND);
        level.addFreshEntity(bug);
        bug.setTarget(user);
        alone(bug, new Vec3(0, 0, 2), Piece.BOOTS, "a small monster");
        bug.discard();
        shoot(1.7, Piece.HELMET);
        shoot(1, Piece.CHEST);
        shoot(.2, Piece.BOOTS);
        shoot(4, null);
        user.getPersistentData().remove("suit_awake");
        user.fallDistance = 5;
        dip(Blocks.AIR, 14);
        user.fallDistance = 0;
        check(SuitAdaptation.pieces(plate()) == 1 << Piece.BOOTS.ordinal(), "boots before the landing");
        var creeper = EntityType.CREEPER.create(level, EntitySpawnReason.COMMAND);
        level.addFreshEntity(creeper);
        creeper.setTarget(user);
        user.getPersistentData().remove("suit_awake");
        creeper.setPos(user.position().add(0, 0, 4));
        dip(Blocks.AIR, 14);
        check(SuitAdaptation.pieces(plate()) == SuitAdaptation.WHOLE, "the whole suit against a blast");
        creeper.discard();
        hunter.discard();
        user.getPersistentData().remove("suit_awake");
        dip(Blocks.AIR, 16);
        check(SuitAdaptation.hidden(plate()), "calm again");
        dip(Blocks.WATER, 1);
        check(SuitAdaptation.active(plate()) == Need.NONE && left(Need.WATER) == 0, "no cylinder in stock");
        check(cpu.supply(new ItemStack(ModItems.OXYGEN_CYLINDER.get(), 3))
                && cpu.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 2))
                && cpu.supply(new ItemStack(ModItems.NANITE_CELL.get(), 2)), "supplies");
        dip(Blocks.WATER, 2);
        check(left(Need.WATER) == 0, "waits before asking again");
        retry();
        user.setAirSupply(20);
        dip(Blocks.WATER, 20);
        check(SuitAdaptation.active(plate()) == Need.WATER && left(Need.WATER) == 59, "one cylinder, one second " + left(Need.WATER));
        check(SuitAdaptation.pieces(plate()) == (1 << Piece.HELMET.ordinal() | 1 << Piece.TANKS.ordinal()) && user.getAirSupply() == user.getMaxAirSupply() && swim.getValue() == pace * 1.5, "air and speed");
        dip(Blocks.WATER, 21);
        dip(Blocks.WATER, 22);
        check(left(Need.WATER) == 119 && stock(ModItems.OXYGEN_CYLINDER.get()) == 1
                && left(Need.FLIGHT) == 120 && stock(ModItems.EMPTY_CYLINDER.get()) == 3, "never above the reserve, empties returned");
        dip(Blocks.AIR, 40);
        check(SuitAdaptation.active(plate()) == Need.NONE && left(Need.WATER) == 119 && swim.getValue() == pace, "dry");

        user.getPersistentData().remove("suit_awake");
        dip(Blocks.AIR, 23);
        check(SuitAdaptation.hidden(plate()), "hidden after the dive");
        // One unit came from the air during the dry tick at clock 40.
        user.hurtServer(level, user.damageSources().lava(), 4);
        check(SuitAdaptation.pieces(plate()) == SuitAdaptation.WHOLE && user.getHealth() == user.getMaxHealth() && left(Need.HEAT) == 31
                && SuitAdaptation.active(plate()) == Need.HEAT, "coolant " + left(Need.HEAT));
        dip(Blocks.LAVA, 60);
        check(user.getHealth() == user.getMaxHealth() && left(Need.HEAT) == 30
                && stock(ModItems.NITROGEN_CYLINDER.get()) == 0 && stock(ModItems.EMPTY_CYLINDER.get()) == 4, "lava");
        dip(Blocks.AIR, 61);
        check(!user.isOnFire(), "fire put out");

        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NANITE_CELL.get()));
        dip(Blocks.AIR, 100);
        check(NaniteSwarm.read(plate()).units() == 0 && stock(ModItems.NANITE_CELL.get()) == 2, "swarm not installed");
        check(NaniteSwarm.load(user, InteractionHand.MAIN_HAND), "first capsule");
        dip(Blocks.AIR, 101);
        dip(Blocks.AIR, 140);
        dip(Blocks.AIR, 180);
        check(NaniteSwarm.read(plate()).units() == 128 && stock(ModItems.NANITE_CELL.get()) == 1, "one capsule when low");
        var body = user.getAbilities();
        user.getPersistentData().remove("suit_until");
        user.setOnGround(false);
        body.flying = true;
        dip(Blocks.AIR, 240);
        check(user.getAttributeValue(NeoForgeMod.CREATIVE_FLIGHT) == 1 && left(Need.FLIGHT) == 119
                && SuitAdaptation.lift(plate()) == SuitAdaptation.Lift.FIELD && SuitAdaptation.active(plate()) == Need.FLIGHT, "gravity core");
        user.setSprinting(true);
        dip(Blocks.AIR, 260);
        check(left(Need.FLIGHT) == 116 && SuitAdaptation.lift(plate()) == SuitAdaptation.Lift.THRUST
                && body.getFlyingSpeed() == .1f, "thrusters");
        user.setSprinting(false);
        dip(Blocks.AIR, 261);
        check(body.getFlyingSpeed() == .05f, "normal speed");
        check(!user.causeFallDamage(30, 1, user.damageSources().fall()) && user.getHealth() == user.getMaxHealth()
                && NaniteSwarm.read(plate()).units() == 128, "no fall under the field");
        for (int i = 0; i < 116; i++) dip(Blocks.AIR, 280);
        check(left(Need.FLIGHT) == 0 && body.flying, "last second");
        dip(Blocks.AIR, 281);
        check(!body.flying && user.getAttributeValue(NeoForgeMod.CREATIVE_FLIGHT) == 0
                && SuitAdaptation.lift(plate()) == SuitAdaptation.Lift.NONE, "out of nitrogen");
        user.hurtServer(level, user.damageSources().fall(), 30);
        check(user.getHealth() == user.getMaxHealth() && NaniteSwarm.read(plate()).units() == 128, "covered landing");
        user.setOnGround(true);
        dip(Blocks.AIR, 282);
        user.hurtServer(level, user.damageSources().fall(), 8);
        check(user.getHealth() == user.getMaxHealth() && NaniteSwarm.read(plate()).units() == 124, "fall");

        retry();
        user.setPos(HUB.south(2).getCenter());
        check(hub.command(user, STOP), "stop");
        user.setPos(HUB.south(40).getBottomCenter());
        check(!cpu.serves(user), "chamber off");
        // The whole check runs in one game tick, so the cooling time has to be ended by hand.
        user.getPersistentData().remove("suit_until");
        for (int i = 0; i < 119; i++) dip(Blocks.WATER, 200);
        check(left(Need.WATER) == 0 && stock(ModItems.OXYGEN_CYLINDER.get()) == 1, "own reserve only " + left(Need.WATER));
        dip(Blocks.WATER, 201);
        check(SuitAdaptation.active(plate()) == Need.NONE && swim.getValue() == pace, "reserve spent");
        user.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        int coolant = left(Need.HEAT);
        user.hurtServer(level, user.damageSources().lava(), 4);
        check(coolant > 0 && user.getHealth() < user.getMaxHealth() && left(Need.HEAT) == coolant, "incomplete suit burns");
        user.setPos(HUB.south(2).getCenter());
    }
    private boolean expansionChecked;
    @Override protected void start() {
        user = player("Cabinetmaker");
        user.setPos(HUB.south(2).getCenter());
        EndgameExpansionChecks.verifyLegacyQuantumValues(this::check);
        if (resumed) {
            attach();
            EndgameExpansionChecks.checkSavedDisk(hub, this::check);
            held();
            return;
        }
        place(HUB, ModBlocks.CABINET_CONSOLE.get());
        hub = (Cabinet) level.getBlockEntity(HUB);
        Chamber.compact(hub);
        check(hub.bind(user), "claim");
        for (var e : hub.plan().materials().entrySet())
            for (int left = e.getValue(); left > 0; left -= 64)
                check(user.getInventory().add(new ItemStack(e.getKey(), Math.min(64, left))), "space");
        for (int i = 0; i < hub.plan().height(); i++) check(hub.plan().build(user, i, false, 256) > 0, "layer " + i);
        Chamber.assemble(this, user, hub);
        place(OUTLET, ModBlocks.DATA_BUS.get());
        place(LATHE, Station.PRECISION_LATHE.block());
        attach();
        EndgameExpansionChecks.exerciseCartridges(hub, user, this::check);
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
            if (!expansionChecked && cpu.workAllowed()) {
                check(hub.memoryRackCount() == 14, "small cabinet counts its intact layout racks");
                check(cpu.maxOrder() == 512, "small cabinet scales order amount below the largest cabinet");
                check(cpu.capacity() == 248533 && cpu.receiveRate() == 32768,
                        "small cabinet scales storage and transfer from rack count");
                expansionChecked = true;
            }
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
        adapt();
        phase = 9;
        return false;
    }
}
