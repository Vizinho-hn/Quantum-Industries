package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.item.personal.SuitMind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.item.personal.SuitMind.Task.*;

final class MindRestart extends OrbitRig {
    MindRestart(ServerLevel level) { super(level); }

    @Override protected void start() { bootEnd("Mira"); }

    private void wear() {
        user.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        user.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()));
        user.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        user.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
    }
    private void samples() {
        user.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        var rock = BASE.south(3).above();
        for (int i = 0; i < 16; i++) {
            end.setBlockAndUpdate(rock, Blocks.DIAMOND_ORE.defaultBlockState());
            check(user.gameMode.destroyBlock(rock), "ore " + i);
        }
        var p = SuitMind.read(user);
        check(p.count(MINING) == 16 && p.rank(MINING) == 1 && p.speed() == 75, "natural drop observations " + p);
        user.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        end.setBlockAndUpdate(rock, Blocks.DIAMOND_ORE.defaultBlockState());
        check(user.gameMode.destroyBlock(rock) && p.equals(SuitMind.read(user)), "incomplete suit");
        wear();
        for (int i = 0; i < 6; i++) {
            var enemy = EntityType.HUSK.create(end, EntitySpawnReason.COMMAND);
            enemy.setPos(rock.getCenter());
            end.addFreshEntity(enemy);
            enemy.hurtServer(end, user.damageSources().playerAttack(user), 1000f);
            check(!enemy.isAlive(), "live mob defeat");
        }
        p = SuitMind.read(user);
        check(p.count(GUARD) == 6 && p.protection() == 20 && p.speed() == 25, "prediction switched");
    }

    @Override protected boolean tick() {
        if (!sectorsLoaded() || ticks < 12) return false;
        if (resumed) {
            wear();
            var saved = SuitMind.read(user);
            check(saved.trained() && saved.speed() == 25 && saved.protection() == 20, "saved weights");
            check(SuitMind.effectiveRank(user, TRAVEL) == saved.rank(TRAVEL), "overdrive needs mastery");
            check(!brain.configure(user, 13) && brain.cost() == 480, "no double debit");
            check(!SuitMind.read(player("Nova")).trained(), "per player");
            var next = saved.observe(user.getUUID(), TRAVEL, 200);
            check(next == next.observe(user.getUUID(), TRAVEL, 239), "rate limit");
            for (int i = 1; i < 96; i++) next = next.observe(user.getUUID(), TRAVEL, 200 + 40L * i);
            check(next.range() == 128 && next.delay() == 4 && next.rank(TRAVEL) == 3, "mastery");
            check(next.matrix().get(0) <= 24 && next.matrix().get(0) > 10, "decay");
            check(next.protection() == 10 && next.speed() == 25, "only current prediction is boosted");
            check(GUARD.rank(72, false) == 2 && GUARD.rank(72, true) == 3, "unlock");
            return true;
        }
        form(player("Station"));
        check(!brain.configure(user, 13), "armor required");
        brain.configure(user, 2);
        brain.configure(user, 3);
        fins(brain);
        wear();
        check(brain.command(user, Facility.Action.START), "retune");
        check(!brain.configure(user, 13), "no FE");
        check(charge(512) == 2048, "power");
        signal(2, true);
        check(!brain.configure(user, 13) && brain.cost() == 0, "one offline sector");
        signal(2, false);
        // Four cooled sectors on line resonate, and a resonant sector spends 2 mB instead of 10.
        check(brain.configure(user, 13) && brain.cost() == 480 && brain.used() == 8,
                "four paid sectors " + brain.cost() + " FE, " + brain.used() + " mB");
        check(brain.resonant(), "resonance with four cooled sectors");
        check(SuitMind.read(user).trained() && !brain.configure(user, 13), "only once");
        samples();
        return true;
    }
}
