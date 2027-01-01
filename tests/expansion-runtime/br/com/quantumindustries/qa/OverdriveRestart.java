package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.OrbitalPowerSnapshot;
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.OrbitalJump;
import br.com.quantumindustries.item.personal.SuitMind;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.item.personal.SuitMind.Task.*;

/** Orbital suit and chamber. FakePlayer never changes position, so travel between dimensions stays a manual check. */
final class OverdriveRestart extends OrbitRig {
    private ReconstructionChamber chamber;
    private int phase, since;
    private long before;

    OverdriveRestart(ServerLevel level) { super(level); }

    @Override protected void start() {
        if (!resumed) {
            user = player("Mira");
            chamber = build(ORIGIN, ModBlocks.RECONSTRUCTION_CHAMBER.get(), ReconstructionChamber.class, 0, false);
        } else chamber = (ReconstructionChamber) level.getBlockEntity(ORIGIN);
        bootEnd("Mira");
        if (resumed) wear();
    }
    private void wear() {
        user.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        user.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()));
        user.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        user.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
    }
    private long flux() { return OrbitalPowerSnapshot.best(end, user.getUUID()).flux(); }
    private void flux(long value) throws Exception {
        var field = MatrioshkaBrain.class.getDeclaredField("flux");
        field.setAccessible(true);
        field.setLong(brain, value);
    }
    private void master() throws Exception {
        var profile = SuitMind.read(user);
        long now = 200;
        for (var task : SuitMind.Task.values()) for (int i = 0; i < 600; i++) profile = profile.observe(user.getUUID(), task, now += 40);
        var save = SuitMind.class.getDeclaredMethod("save", net.minecraft.server.level.ServerPlayer.class, SuitMind.Profile.class);
        save.setAccessible(true);
        save.invoke(null, user, profile);
        for (var task : SuitMind.Task.values()) check(SuitMind.read(user).rank(task) == 3, "mastery of " + task);
    }
    private int destinations() throws Exception {
        var get = OrbitalJump.class.getDeclaredMethod("get", ServerLevel.class);
        get.setAccessible(true);
        var entries = OrbitalJump.class.getDeclaredField("entries");
        entries.setAccessible(true);
        return ((List<?>) ((Map<?, ?>) entries.get(get.invoke(null, level))).get(user.getUUID())).size();
    }
    private void pulse(int ticks) {
        user.tickCount = ticks;
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(user));
    }
    private void shoot() {
        var arrow = EntityType.ARROW.create(end, EntitySpawnReason.COMMAND);
        arrow.setPos(user.position().add(0, 1, 3));
        arrow.setDeltaMovement(0, 0, -2);
        var impact = new ProjectileImpactEvent(arrow, new EntityHitResult(user));
        NeoForge.EVENT_BUS.post(impact);
        check(impact.isCanceled() && arrow.getDeltaMovement().z > 0 && arrow.getOwner() == user, "arrow goes back to the shooter");
        arrow = EntityType.ARROW.create(end, EntitySpawnReason.COMMAND);
        arrow.setPos(user.position().add(0, 1, 3));
        arrow.setDeltaMovement(0, 0, -2);
        impact = new ProjectileImpactEvent(arrow, new EntityHitResult(user));
        NeoForge.EVENT_BUS.post(impact);
        check(!impact.isCanceled(), "deflection has a cooldown");
    }
    @Override protected boolean tick() throws Exception {
        if (!sectorsLoaded() || ticks < 12) return false;
        if (resumed) {
            check(chamber.stored() == 9, "nine rescues survive restart");
            check(destinations() == 8, "eight destinations survive restart");
            if (!OrbitalPowerSnapshot.best(end, user.getUUID()).online()) return false;
            check(flux() > 0 && SuitMind.effectiveRank(user, TRAVEL) == 4, "overdrive returns after restart");
            return true;
        }
        if (phase == 0) {
            form(player("Station"));
            wear();
            check(brain.configure(user, 2) && brain.configure(user, 3), "four cooled nodes");
            fins(brain);
            check(brain.command(user, Facility.Action.START), "start");
            charge(512);
            check(brain.configure(user, 13), "train");
            master();
            flux(0);
            phase = 1;
            since = ticks;
        } else if (phase == 1 && ticks - since > 6) {
            check(SuitMind.effectiveRank(user, GUARD) == 3, "no flux, rank three");
            check(!SuitMind.payOverdrive(user), "nothing to pay with");
            flux(1000);
            phase = 2;
            since = ticks;
        } else if (phase == 2 && ticks - since > 25) {
            check(SuitMind.effectiveRank(user, GUARD) == 4, "overdrive");
            shoot();
            check(flux() == 980, "one second costs 20 " + flux());
            NaniteSwarm.refillForRescue(user);
            var boots = user.getItemBySlot(EquipmentSlot.FEET);
            boots.setDamageValue(100);
            pulse(20);
            check(boots.getDamageValue() == 92, "orbital repair " + boots.getDamageValue());
            check(NaniteSwarm.read(user.getItemBySlot(EquipmentSlot.CHEST)).units() == NaniteSwarm.CAPACITY, "no nanites spent");
            user.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_PICKAXE));
            for (var pos : BlockPos.betweenClosed(vein().offset(-1, -1, -1), vein().offset(1, 1, 1)))
                end.setBlockAndUpdate(pos, Blocks.DIAMOND_ORE.defaultBlockState());
            check(user.gameMode.destroyBlock(vein()), "first ore");
            phase = 3;
            since = ticks;
        } else if (phase == 3) {
            pulse(1);
            if (ticks - since < 12) return false;
            int left = 0;
            for (var pos : BlockPos.betweenClosed(vein().offset(-1, -1, -1), vein().offset(1, 1, 1)))
                if (!end.getBlockState(pos).isAir()) left++;
            check(left == 0, "whole vein in twelve ticks, left " + left);
            user.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            var home = BASE.south(3).above();
            end.setBlockAndUpdate(home.below(), Blocks.STONE.defaultBlockState());
            user.setPos(home.getBottomCenter());
            for (int i = 0; i < 8; i++) check(OrbitalJump.save(user, "p" + i), "destination " + i);
            check(!OrbitalJump.save(user, "p8") && OrbitalJump.save(user, "p0") && destinations() == 8, "eight at most");
            check(!OrbitalJump.save(user, "bad name"), "name rule");
            before = flux();
            check(!OrbitalJump.go(user, "missing"), "unknown destination");
            end.setBlockAndUpdate(home.above(), Blocks.STONE.defaultBlockState());
            check(!OrbitalJump.go(user, "p1") && flux() == before, "blocked destination costs nothing");
            end.removeBlock(home.above(), false);
            check(OrbitalJump.go(user, "p1") && flux() == before - OrbitalJump.PRICE, "paid arrival on the saved spot");
            check(!OrbitalJump.go(user, "p2") && flux() == before - OrbitalJump.PRICE, "cooldown");
            check(!OrbitalJump.save(player("Nova"), "x"), "no suit, no jump");
            flux(300_000);
            check(chamber.command(player("Mira"), Facility.Action.START), "chamber on");
            phase = 4;
            since = ticks;
        } else if (phase == 4 && chamber.stored() == 9) {
            check(flux() == 300_000 - 9 * ReconstructionChamber.ORBITAL_PRICE, "nine paid rescues " + flux());
            check(chamber.comparator() <= 15, "comparator range");
            phase = 5;
            since = ticks;
        } else if (phase == 5 && ticks - since > 20) {
            check(chamber.stored() == 9 && flux() == 120_000, "stops at nine");
            return true;
        }
        if (ticks > 900) throw new AssertionError("stalled " + phase + " " + chamber.condition() + " " + chamber.stored() + " " + flux());
        return false;
    }
    private BlockPos vein() { return BASE.south(4).above(2); }
}
