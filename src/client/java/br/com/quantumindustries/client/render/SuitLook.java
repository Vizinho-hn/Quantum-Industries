package br.com.quantumindustries.client.render;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.SuitAdaptation;
import java.util.WeakHashMap;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** The colors the nanites are giving the suit right now. A change spreads from the chest. */
enum SuitLook {
    NORMAL(""), WATER("_water"), HEAT("_heat"), SHIELD("_shield"),
    /** Folded away. The avatar keeps its own skin. */
    HIDDEN("");
    private static final float TICKS = 12, REACH = 28;
    private static final int PULSE = 18;
    private static final WeakHashMap<LivingEntity, Shift> SHIFTS = new WeakHashMap<>();
    final Texture wide, slim, core;

    SuitLook(String suffix) {
        wide = new Texture("wide" + suffix);
        slim = new Texture("slim" + suffix);
        core = new Texture("core" + suffix);
    }
    record Texture(ClientAsset.ResourceTexture skin, Identifier color, Identifier glow) {
        Texture(String name) {
            this(new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID,
                    "entity/equipment/eclipse_" + name)), KnightOrnaments.texture(name), KnightOrnaments.texture(name + "_glow"));
        }
    }
    Texture suit(boolean narrow) { return narrow ? slim : wide; }

    private record Shift(SuitLook from, SuitLook to, float since) {}
    /** Everything within the radius of the chest, in model pixels, already has the new look. */
    record Blend(SuitLook from, SuitLook to, float radius, boolean narrow) {
        boolean complete() { return from == to || radius >= REACH; }
        SuitLook at(float distance) { return complete() || distance <= radius ? to : from; }
    }

    private static SuitLook wanted(LivingEntity actor) {
        return SuitAdaptation.pieces(actor.getItemBySlot(EquipmentSlot.CHEST)) == SuitAdaptation.WHOLE ? tone(actor) : HIDDEN;
    }
    static SuitLook tone(LivingEntity actor) {
        var plate = actor.getItemBySlot(EquipmentSlot.CHEST);
        var swarm = NaniteSwarm.read(plate);
        long age = actor.level().getGameTime() - swarm.started();
        if (age >= 0 && age < PULSE && swarm.effect() == NaniteSwarm.Mode.BARRIER) return SHIELD;
        return switch (SuitAdaptation.active(plate)) { case WATER -> WATER; case HEAT -> HEAT; default -> NORMAL; };
    }
    static boolean cooled(LivingEntity actor) {
        return SuitAdaptation.active(actor.getItemBySlot(EquipmentSlot.CHEST)) == SuitAdaptation.Need.HEAT;
    }
    static Blend blend(LivingEntity actor, float partial, boolean narrow) {
        var look = wanted(actor);
        float time = actor.tickCount + partial;
        var shift = SHIFTS.get(actor);
        if (shift == null) SHIFTS.put(actor, shift = new Shift(look, look, time));
        else if (shift.to != look) SHIFTS.put(actor, shift = new Shift(shift.to, look, time));
        // A hit has to light up at once.
        float speed = look == SHIELD ? 3 : shift.from == HIDDEN ? 2 : 1;
        return new Blend(shift.from, shift.to, Math.max(0, time - shift.since) * speed * REACH / TICKS, narrow);
    }
    static void forget(LivingEntity actor) {
        SHIFTS.remove(actor);
        SuitGear.forget(actor);
    }
}
