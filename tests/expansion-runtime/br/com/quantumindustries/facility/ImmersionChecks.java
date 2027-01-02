package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Exercises ImmersionChamber rules directly inside expansion-runtime using a FakePlayer. */
public final class ImmersionChecks {
    private ImmersionChecks() {}

    private static void equip(ServerPlayer user, Item head, Item chest, Item legs, Item feet) {
        user.setItemSlot(EquipmentSlot.HEAD, head == null ? ItemStack.EMPTY : new ItemStack(head));
        user.setItemSlot(EquipmentSlot.CHEST, chest == null ? ItemStack.EMPTY : new ItemStack(chest));
        user.setItemSlot(EquipmentSlot.LEGS, legs == null ? ItemStack.EMPTY : new ItemStack(legs));
        user.setItemSlot(EquipmentSlot.FEET, feet == null ? ItemStack.EMPTY : new ItemStack(feet));
    }

    public static void verifyFlooded(ServerLevel level, Cabinet chamber, ServerPlayer user,
            BiConsumer<Boolean, String> check) {
        check.accept(chamber.flooded(), "chamber must be flooded");
        check.accept(chamber.superconducting() && chamber.cooling() == 4 * chamber.fins() + 4,
                "superconducting coil adds +4 cooling");
        var home = user.position();
        var inside = chamber.interior().getCenter();
        boolean wasInvulnerable = user.isInvulnerable();
        int maxAir = user.getMaxAirSupply();
        try {
            user.setInvulnerable(false);
            user.setPos(inside.x, chamber.getBlockPos().getY() + 1, inside.z);

            // 1. Naked: soaked, freezes, loses air.
            equip(user, null, null, null, null);
            user.setAirSupply(maxAir);
            user.setTicksFrozen(0);
            ImmersionChamber.affect(level, chamber, user);
            check.accept(ImmersionChamber.soaked(user), "naked player is soaked");
            check.accept(user.getTicksFrozen() > 0, "naked player freezes in nitrogen");
            check.accept(user.getAirSupply() < maxAir, "naked player loses air in nitrogen");

            // 2. Complete cryo suit: stays warm and breathes bottled air.
            equip(user, ModItems.CRYO_HELMET.get(), ModItems.CRYO_CHESTPLATE.get(),
                    ModItems.CRYO_LEGGINGS.get(), ModItems.CRYO_BOOTS.get());
            int startAir = IndustrialSuitArmor.charge(user.getItemBySlot(EquipmentSlot.CHEST));
            user.setAirSupply(maxAir);
            user.setTicksFrozen(0);
            ImmersionChamber.affect(level, chamber, user);
            check.accept(user.getTicksFrozen() == 0, "cryo suit blocks freezing");
            check.accept(user.getAirSupply() == maxAir, "cryo suit maintains air");
            check.accept(IndustrialSuitArmor.charge(user.getItemBySlot(EquipmentSlot.CHEST)) == startAir - 1,
                    "cryo suit consumes one tick of bottled air");

            // 3. Complete scuba suit: keeps air but still freezes.
            equip(user, ModItems.SCUBA_HELMET.get(), ModItems.SCUBA_CHESTPLATE.get(),
                    ModItems.SCUBA_LEGGINGS.get(), ModItems.SCUBA_BOOTS.get());
            user.setAirSupply(maxAir);
            user.setTicksFrozen(0);
            ImmersionChamber.affect(level, chamber, user);
            check.accept(user.getAirSupply() == maxAir, "scuba suit maintains air");
            check.accept(user.getTicksFrozen() > 0, "scuba suit still freezes in nitrogen");

            // 4. Complete quantum armor: safe from both cold and vacuum/bath.
            equip(user, ModItems.QUANTUM_HELMET.get(), ModItems.QUANTUM_CHESTPLATE.get(),
                    ModItems.QUANTUM_LEGGINGS.get(), ModItems.QUANTUM_BOOTS.get());
            user.setAirSupply(maxAir);
            user.setTicksFrozen(0);
            ImmersionChamber.affect(level, chamber, user);
            check.accept(user.getAirSupply() == maxAir, "quantum armor maintains air");
            check.accept(user.getTicksFrozen() == 0, "quantum armor blocks freezing");
        } finally {
            // Restore player outside the chamber; SOAKED modifier stays until leave runs >2 ticks later.
            equip(user, null, null, null, null);
            user.setAirSupply(maxAir);
            user.setTicksFrozen(0);
            user.setInvulnerable(wasInvulnerable);
            user.setPos(home.x, home.y, home.z);
        }
    }

    public static void verifyLeft(ServerPlayer user, BiConsumer<Boolean, String> check) {
        ImmersionChamber.leave(new PlayerTickEvent.Post(user));
        check.accept(!ImmersionChamber.soaked(user), "soaked modifier removed after leaving chamber");
    }
}
