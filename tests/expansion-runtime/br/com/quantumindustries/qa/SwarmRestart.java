package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.SuitMind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class SwarmRestart extends PlantRestart {
    private ItemStack chest;
    private final BlockPos vault = ORIGIN.west(4);
    private final BlockPos rock = ORIGIN.south();
    SwarmRestart(ServerLevel level) { super(level); }
    private int units() { return NaniteSwarm.read(chest).units(); }
    private void mode(NaniteSwarm.Mode mode) {
        NaniteSwarm.control(user, false);
        check(NaniteSwarm.read(chest).mode() == mode, "expected " + mode);
    }
    private void step() { NaniteSwarm.tick(new PlayerTickEvent.Post(user)); }
    @Override protected void start() {
        user = player("Ari");
        user.setInvulnerable(false);
        user.connection.markClientLoaded();
        if (!resumed) place(vault, Blocks.BARREL);
        var storage = (BarrelBlockEntity) level.getBlockEntity(vault);
        chest = resumed ? storage.removeItemNoUpdate(0) : new ItemStack(ModItems.QUANTUM_CHESTPLATE.get());
        var cells = new ItemStack(ModItems.NANITE_CELL.get(), 5);
        user.setItemInHand(InteractionHand.MAIN_HAND, cells);
        check(!NaniteSwarm.load(user, InteractionHand.MAIN_HAND) && cells.getCount() == 5, "incomplete");
        wear();
        if (resumed) {
            check(units() == 249 && NaniteSwarm.read(chest).mode() == NaniteSwarm.Mode.REPAIR, "persisted " + units());
            check(chest.getDamageValue() == 8 && PhaseDrive.charge(chest) == 26, "other components");
            mode(NaniteSwarm.Mode.OFF);
            user.setOnGround(true);
            user.tickCount = 80;
            step();
            check(units() == 249 && chest.getDamageValue() == 8, "off");
            mode(NaniteSwarm.Mode.AUTO);
            step();
            check(units() == 248 && !chest.isDamaged(), "auto repair");
            return;
        }
        PhaseDrive.charge(chest, 26);
        for (int i = 1; i <= 4; i++) check(NaniteSwarm.load(user, InteractionHand.MAIN_HAND)
                && units() == i * 64 && cells.getCount() == 5 - i, "capsule " + i);
        check(!NaniteSwarm.load(user, InteractionHand.MAIN_HAND) && cells.getCount() == 1, "capacity");
        check(PhaseDrive.charge(chest) == 26, "phase power separate");
        NaniteSwarm.control(user, true);
        check(NaniteSwarm.read(chest).mode() == NaniteSwarm.Mode.AUTO, "query");
        mode(NaniteSwarm.Mode.VEIN);
        user.setPos(ORIGIN.south(3).getBottomCenter());
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        user.setItemSlot(EquipmentSlot.MAINHAND, pick);
        for (int i = 0; i <= 4; i++) place(rock.east(i), i == 3 ? Blocks.GOLD_ORE : Blocks.DIAMOND_ORE);
        place(rock.west(), Blocks.DIAMOND_ORE);
        user.setShiftKeyDown(true);
        check(user.gameMode.destroyBlock(rock.west()), "ordinary break");
        step();
        check(units() == 256 && level.getBlockState(rock).is(Blocks.DIAMOND_ORE), "sneak");
        user.setShiftKeyDown(false);
        check(user.gameMode.destroyBlock(rock), "vein");
        step();
        step();
        step();
        check(units() == 254 && level.isEmptyBlock(rock.east(2)) && pick.getDamageValue() == 4,
                "two secondary breaks " + units() + " / " + pick.getDamageValue());
        check(level.getBlockState(rock.east(3)).is(Blocks.GOLD_ORE)
                && level.getBlockState(rock.east(4)).is(Blocks.DIAMOND_ORE), "no leap");
        mode(NaniteSwarm.Mode.BARRIER);
        var enemy = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
        enemy.setPos(rock.getCenter());
        user.hurtServer(level, user.damageSources().mobAttack(enemy), 8);
        check(units() == 250 && user.getHealth() == user.getMaxHealth(), "absorbed " + units() + " hp " + user.getHealth() + " of " + user.getMaxHealth());
        user.hurtServer(level, user.damageSources().mobAttack(enemy), 8);
        check(units() == 250 && user.getHealth() < user.getMaxHealth(), "cooldown");
        user.hurtTime = 0;
        user.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        user.setOnGround(true);
        user.tickCount = 40;
        mode(NaniteSwarm.Mode.REPAIR);
        chest.setDamageValue(16);
        step();
        check(units() == 249 && chest.getDamageValue() == 8, "repaired " + units() + " dmg " + chest.getDamageValue());
        user.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        storage.setItem(0, chest);
        trainedSwarm();
    }
    private void wear() {
        user.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        user.setItemSlot(EquipmentSlot.CHEST, chest);
        user.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        user.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
    }
    private void trainedSwarm() {
        user = player("Iara");
        user.setInvulnerable(false);
        user.connection.markClientLoaded();
        chest = new ItemStack(ModItems.QUANTUM_CHESTPLATE.get());
        wear();
        user.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NANITE_CELL.get()));
        check(NaniteSwarm.load(user, InteractionHand.MAIN_HAND) && SuitMind.train(user), "trained");
        for (int i = 0; i < 6; i++) {
            var enemy = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
            enemy.setPos(rock.getCenter());
            level.addFreshEntity(enemy);
            enemy.hurtServer(level, user.damageSources().playerAttack(user), 1000);
        }
        check(SuitMind.read(user).predicts(SuitMind.Task.GUARD), "guard prediction");
        var attacker = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
        attacker.setPos(rock.getCenter());
        user.hurtServer(level, user.damageSources().mobAttack(attacker), 20);
        check(units() == 61 && user.getHealth() == user.getMaxHealth()
                && NaniteSwarm.read(chest).ready() == level.getGameTime() + 50, "adaptive shield");
        var tool = new ItemStack(Items.DIAMOND_PICKAXE);
        user.setItemSlot(EquipmentSlot.MAINHAND, tool);
        for (int i = 0; i < 6; i++) {
            place(rock, Blocks.DIAMOND_ORE);
            check(user.gameMode.destroyBlock(rock), "training ore");
            step();
        }
        check(SuitMind.read(user).predicts(SuitMind.Task.MINING), "ore prediction");
        for (int y = 0; y < 4; y++) for (int x = -2; x <= 2; x++) place(rock.offset(x, y, 0), Blocks.DIAMOND_ORE);
        int initial = units();
        check(user.gameMode.destroyBlock(rock), "dig");
        for (int i = 0; i < 17; i++) step();
        check(initial - units() == 15, "adaptive limit " + (initial - units()));
        place(rock, Blocks.DIAMOND_ORE);
        place(rock.east(), Blocks.DIAMOND_ORE);
        check(user.gameMode.destroyBlock(rock), "start then switch");
        user.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        step();
        check(level.getBlockState(rock.east()).is(Blocks.DIAMOND_ORE), "tool switch cancels");
    }
    @Override protected boolean tick() { return true; }
}
