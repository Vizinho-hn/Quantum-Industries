package br.com.quantumindustries.client.render;

import br.com.quantumindustries.item.personal.SuitAdaptation;
import br.com.quantumindustries.item.personal.SuitAdaptation.Piece;
import java.util.WeakHashMap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** Pieces worn over the avatar's own skin while the rest of the suit stays hidden. */
record SuitGear(float[] grown, SuitLook tone, boolean narrow) {
    private static final float TICKS = 7;
    private record Growth(float[] value, float time) {}
    private static final WeakHashMap<LivingEntity, Growth> GROWTHS = new WeakHashMap<>();

    float of(Piece piece) {
        float value = grown[piece.ordinal()];
        return value * value * (3 - 2 * value);
    }

    /** Null when no piece stands alone. They stay under a full suit until it has closed over them. */
    static SuitGear worn(LivingEntity actor, float partial, SuitLook.Blend look) {
        int mask = SuitAdaptation.pieces(actor.getItemBySlot(EquipmentSlot.CHEST));
        boolean whole = mask == SuitAdaptation.WHOLE;
        float time = actor.tickCount + partial;
        var old = GROWTHS.get(actor);
        var value = new float[Piece.values().length];
        float step = old == null ? 1 : Math.clamp((time - old.time) / TICKS, 0, 1);
        boolean any = false;
        for (int i = 0; i < value.length; i++) {
            float before = old == null ? 0 : old.value[i];
            float goal = whole ? look.complete() ? 0 : before : (mask & 1 << i) != 0 ? 1 : 0;
            value[i] = whole ? goal : before + Math.clamp(goal - before, -step, step);
            any |= value[i] > 0;
        }
        GROWTHS.put(actor, new Growth(value, time));
        return any ? new SuitGear(value, SuitLook.tone(actor), look.narrow()) : null;
    }
    static void forget(LivingEntity actor) { GROWTHS.remove(actor); }
}
