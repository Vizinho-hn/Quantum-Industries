package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.SuitTerminal;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The full suit answers water, heat and height by itself, with cylinders from the paired computer. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class SuitAdaptation {
    /** One cylinder gives half of the reserve kept in the chestplate. */
    public enum Need {
        NONE(0), WATER(120), HEAT(60), FLIGHT(240);
        public final int capacity;
        Need(int capacity) { this.capacity = capacity; }
        public int dose() { return capacity / 2; }
        private String key() { return "suit_" + name().toLowerCase(Locale.ROOT); }
        private Item cylinder() { return this == WATER ? ModItems.OXYGEN_CYLINDER.get() : ModItems.NITROGEN_CYLINDER.get(); }
    }
    /** Weight is cancelled by the core on the back. Sprinting in the air adds the thrusters. */
    public enum Lift { NONE, FIELD, THRUST }
    private static final String LIFT = "suit_lift", LANDING = "suit_landing";
    private static final String CAMOUFLAGE = "suit_camouflage", AWAKE = "suit_awake", PIECES = "suit_pieces", GUARD = "suit_guard";
    private static final int CALM = 30, REACH = 6;
    private static final float HOVER = .05f, FAST = .1f;
    private static final int THRUST_COST = 3;
    private static final Identifier FIELD = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_field");
    private static final String ACTIVE = "suit_need", UNTIL = "suit_until", RETRY = "suit_retry", WARN = "suit_warn_heat";
    private static final int HOLD = 30, LOW = 15;
    private static final int ATMO_WATER_CAP = 30, ATMO_HEAT_CAP = 15, ATMO_FLIGHT_CAP = 20;
    private static final Identifier SWIM = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "suit_swim");
    private SuitAdaptation() {}

    /** Parts that a camouflaged suit can assemble alone. */
    public enum Piece { HELMET, CHEST, CORE, RIGHT_GAUNTLET, LEFT_GAUNTLET, BOOTS, TANKS, FINS }
    /** Every plate, including the ones that never appear alone. */
    public static final int WHOLE = -1;

    /** What is out of hiding, one bit for each piece. The protection itself never stops. */
    public static int pieces(ItemStack plate) {
        var tag = PhaseDrive.tag(plate);
        return tag.getIntOr(CAMOUFLAGE, 0) == 0 ? WHOLE : tag.getIntOr(PIECES, 0);
    }
    public static boolean wears(ItemStack plate, Piece piece) { return (pieces(plate) & bit(piece)) != 0; }
    public static boolean hidden(ItemStack plate) { return pieces(plate) == 0; }
    /** Where the last hit came from: 0 unknown, 1 to 8 around the wearer from the back, 9 below and 10 above. */
    public static int guard(ItemStack plate) { return Math.clamp(PhaseDrive.tag(plate).getIntOr(GUARD, 0), 0, 10); }
    private static int bit(Piece... pieces) {
        int mask = 0;
        for (var piece : pieces) mask |= 1 << piece.ordinal();
        return mask;
    }
    public static void camouflage(ServerPlayer user) {
        if (!PhaseDrive.available(user)) return;
        if (!enabled(user)) { user.sendOverlayMessage(PhaseDrive.tr("incomplete")); return; }
        var plate = user.getItemBySlot(EquipmentSlot.CHEST);
        boolean on = PhaseDrive.tag(plate).getIntOr(CAMOUFLAGE, 0) == 0;
        put(plate, CAMOUFLAGE, on ? 1 : 0);
        put(plate, PIECES, 0);
        put(plate, GUARD, 0);
        user.getPersistentData().remove(AWAKE);
        user.sendOverlayMessage(tr(on ? "hidden" : "shown"));
        deploy(user, on ? .8f : 1.5f);
    }
    private static void deploy(ServerPlayer user, float pitch) {
        user.level().playSound(null, user.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, .8f, pitch);
    }
    /** A hidden suit assembles only what the moment asks for, and each piece folds away on its own. */
    private static void assemble(ServerPlayer user, ItemStack plate) {
        if (PhaseDrive.tag(plate).getIntOr(CAMOUFLAGE, 0) == 0) return;
        int needed = switch (active(plate)) {
            case HEAT -> WHOLE;
            case WATER -> bit(Piece.HELMET, Piece.TANKS) | (user.isSwimming() ? bit(Piece.BOOTS, Piece.FINS) : 0);
            default -> 0;
        };
        needed |= switch (lift(plate)) {
            case FIELD -> bit(Piece.CORE, Piece.BOOTS);
            case THRUST -> bit(Piece.CORE, Piece.BOOTS, Piece.RIGHT_GAUNTLET, Piece.LEFT_GAUNTLET);
            case NONE -> user.fallDistance > 4 ? bit(Piece.BOOTS) : 0;
        };
        if (user.tickCount % 2 == 0) needed |= threats(user);
        hold(user, plate, needed);
    }
    private static void hold(ServerPlayer user, ItemStack plate, int needed) {
        long now = user.level().getGameTime();
        var data = user.getPersistentData();
        var until = data.getLongArray(AWAKE).filter(it -> it.length == Piece.values().length + 1)
                .orElseGet(() -> new long[Piece.values().length + 1]);
        int mask = 0;
        // The last entry keeps the whole suit.
        for (int i = 0; i < until.length; i++) {
            boolean whole = i == until.length - 1;
            if (whole ? needed == WHOLE : (needed & 1 << i) != 0) until[i] = now + CALM;
            if (now < until[i] && until[i] - now <= CALM) mask |= whole ? WHOLE : 1 << i;
        }
        if (needed != 0) data.putLongArray(AWAKE, until);
        if ((mask & ~pieces(plate)) != 0) deploy(user, 1.5f);
        put(plate, PIECES, mask);
    }
    /** Which pieces are about to be hit. */
    private static int threats(ServerPlayer user) {
        var level = user.level();
        var box = user.getBoundingBox();
        int mask = 0;
        for (var mob : level.getEntitiesOfClass(Mob.class, box.inflate(REACH), it -> it.isAlive() && it.getTarget() == user)) {
            // A blast hits the whole body.
            if (mob instanceof Creeper) return WHOLE;
            mask |= bit(mob.getY() > user.getEyeY() ? Piece.HELMET : mob.getBbHeight() < 1 ? Piece.BOOTS : side(user, mob.position()));
        }
        for (var shot : level.getEntitiesOfClass(Projectile.class, box.inflate(14), it -> it.getOwner() != user
                && it.getDeltaMovement().lengthSqr() > .04)) {
            var way = shot.getDeltaMovement();
            double ticks = box.getCenter().subtract(shot.position()).dot(way) / way.lengthSqr();
            var near = shot.position().add(way.scale(ticks));
            if (ticks <= 0 || !box.inflate(1).contains(near)) continue;
            double height = (near.y - user.getY()) / user.getBbHeight();
            mask |= bit(height > .78 ? Piece.HELMET : height < .28 ? Piece.BOOTS : side(user, shot.position()));
        }
        // With little health left there is no room for a mistake.
        return mask != 0 && user.getHealth() <= user.getMaxHealth() * .3f ? WHOLE : mask;
    }
    /** Degrees from the front of the wearer, positive to the right. */
    private static float bearing(ServerPlayer user, Vec3 from) {
        return Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(user.getX() - from.x, from.z - user.getZ())) - user.getYRot());
    }
    private static Piece side(ServerPlayer user, Vec3 from) {
        float turn = bearing(user, from);
        return Math.abs(turn) < 45 || Math.abs(turn) > 135 ? Piece.CHEST : turn > 0 ? Piece.RIGHT_GAUNTLET : Piece.LEFT_GAUNTLET;
    }
    /** The piece that takes a hit comes out even when nothing announced it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void parry(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer user) || !enabled(user) || event.getSource().is(DamageTypeTags.IS_FIRE)) return;
        var plate = user.getItemBySlot(EquipmentSlot.CHEST);
        if (PhaseDrive.tag(plate).getIntOr(CAMOUFLAGE, 0) == 0) return;
        var from = event.getSource().getSourcePosition();
        boolean fall = event.getSource().is(DamageTypeTags.IS_FALL);
        boolean above = from != null && from.y > user.getEyeY() + .5;
        put(plate, GUARD, fall ? 9 : from == null ? 0 : above ? 10 : 1 + Math.floorMod(Math.round((bearing(user, from) + 180) / 45), 8));
        hold(user, plate, event.getSource().is(DamageTypeTags.IS_EXPLOSION) ? WHOLE
                : bit(fall ? Piece.BOOTS : from == null ? Piece.CHEST : above ? Piece.HELMET : side(user, from)));
    }

    /** What the suit is protecting its wearer from. Synchronized with the chestplate. */
    public static Need active(ItemStack plate) {
        int i = PhaseDrive.tag(plate).getIntOr(ACTIVE, 0);
        return i > 0 && i < Need.values().length ? Need.values()[i] : Need.NONE;
    }
    public static Lift lift(ItemStack plate) {
        int i = PhaseDrive.tag(plate).getIntOr(LIFT, 0);
        return i > 0 && i < Lift.values().length ? Lift.values()[i] : Lift.NONE;
    }
    public static int reserve(ItemStack plate, Need need) {
        return Math.clamp(PhaseDrive.tag(plate).getIntOr(need.key(), 0), 0, need.capacity);
    }
    private static Component tr(String key, Object... args) {
        return Component.translatable("item.quantumindustries.suit." + key, args);
    }
    static void describe(ItemStack plate, Consumer<Component> lines) {
        lines.accept(tr("reserve", reserve(plate, Need.WATER), reserve(plate, Need.HEAT), reserve(plate, Need.FLIGHT)));
        lines.accept(tr("fly"));
        lines.accept(tr("camouflage", Component.keybind("key.quantumindustries.camouflage")));
        lines.accept(tr("source"));
    }
    private static boolean enabled(ServerPlayer user) {
        return user.isAlive() && !user.isSpectator() && QuantumArmor.complete(user);
    }
    private static void put(ItemStack plate, String key, int value) {
        if (PhaseDrive.tag(plate).getIntOr(key, 0) != value)
            CustomData.update(DataComponents.CUSTOM_DATA, plate, tag -> { if (value == 0) tag.remove(key); else tag.putInt(key, value); });
    }

    private static boolean diving(ServerPlayer user) { return user.isEyeInFluid(FluidTags.WATER); }
    private static boolean burning(ServerPlayer user) { return user.isInLava() || user.isOnFire(); }

    private static boolean supplied(ServerPlayer user, ItemStack plate, Need need) { return supplied(user, plate, need, true); }
    /** Refills from the computer when a whole cylinder fits. False means there is nothing left to spend.
     * Without urgency only a low reserve is topped up, and an idle Matrioshka is left asleep. */
    private static boolean supplied(ServerPlayer user, ItemStack plate, Need need, boolean urgent) {
        if (user.isCreative()) return true;
        int left = reserve(plate, need);
        long now = user.level().getGameTime();
        if (urgent ? left + need.dose() <= need.capacity : left < need.dose() / 2) {
            var data = user.getPersistentData();
            long retry = data.getLongOr(RETRY + need, 0);
            // The clock can go back after a world is replaced.
            if (now >= retry || retry - now > 100) {
                if (SuitTerminal.draw(user, need.cylinder(), urgent)) {
                    left += need.dose();
                    put(plate, need.key(), left);
                    SuitTerminal.giveBack(user, new ItemStack(ModItems.EMPTY_CYLINDER.get()));
                } else data.putLong(RETRY + need, now + (urgent ? 40 : 100));
            }
        }
        return left > 0;
    }

    private static void begin(ServerPlayer user, ItemStack plate, Need need) {
        if (active(plate) == need) return;
        put(plate, ACTIVE, need.ordinal());
        if (need == Need.NONE) return;
        user.level().playSound(null, user.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, .8f, 1.5f);
        if (!user.isCreative()) user.sendOverlayMessage(tr(need.name().toLowerCase(Locale.ROOT), reserve(plate, need)));
    }

    private static void spend(ServerPlayer user, ItemStack plate, Need need) { spend(user, plate, need, 1); }
    private static void spend(ServerPlayer user, ItemStack plate, Need need, int price) {
        if (user.isCreative()) return;
        int left = reserve(plate, need) - price;
        put(plate, need.key(), Math.max(0, left));
        if (left <= 0) user.sendOverlayMessage(tr("out", need.cylinder().getName(new ItemStack(need.cylinder()))));
        else if (left <= LOW && left % 5 < price) user.sendOverlayMessage(tr("low", left));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer user)) return;
        boolean worn = enabled(user);
        var plate = user.getItemBySlot(EquipmentSlot.CHEST);
        if (!worn) {
            swim(user, false);
            ground(user);
            if (plate.is(ModItems.QUANTUM_CHESTPLATE.get())) {
                put(plate, ACTIVE, 0);
                put(plate, LIFT, 0);
            }
            return;
        }
        long now = user.level().getGameTime();
        var data = user.getPersistentData();
        // Lava matters more than water, and only one suit configuration is worn at a time.
        boolean hot = burning(user) && !user.hasEffect(MobEffects.FIRE_RESISTANCE);
        if (hot && supplied(user, plate, Need.HEAT)) data.putLong(UNTIL, now + HOLD);
        long until = data.getLongOr(UNTIL, 0);
        boolean cooled = now < until && until - now <= HOLD;
        // Bobbing at the surface keeps the diving configuration.
        boolean wet = (diving(user) || active(plate) == Need.WATER && user.isInWater()) && supplied(user, plate, Need.WATER);
        boolean aloft = fly(user, plate);
        begin(user, plate, cooled ? Need.HEAT : wet ? Need.WATER : aloft ? Need.FLIGHT : Need.NONE);
        swim(user, wet && !cooled);
        assemble(user, plate);
        if (cooled) {
            if (user.isOnFire() && !user.isInLava()) user.clearFire();
            if (user.tickCount % 20 == 0) {
                spend(user, plate, Need.HEAT);
                user.level().sendParticles(ParticleTypes.SNOWFLAKE, user.getX(), user.getY() + 1, user.getZ(), 6, .3, .5, .3, .01);
            }
        } else if (!hot && !user.isCreative() && user.tickCount % 40 == 0) {
            int heat = reserve(plate, Need.HEAT);
            if (heat < ATMO_HEAT_CAP) put(plate, Need.HEAT.key(), heat + 1);
        }
        if (wet) {
            boolean spare = user.hasEffect(MobEffects.WATER_BREATHING) || user.hasEffect(MobEffects.CONDUIT_POWER);
            user.setAirSupply(user.getMaxAirSupply());
            if (!spare && diving(user) && user.tickCount % 20 == 0) spend(user, plate, Need.WATER);
        } else if (!user.isInWater() && !user.isCreative() && user.tickCount % 30 == 0) {
            int water = reserve(plate, Need.WATER);
            if (water < ATMO_WATER_CAP) put(plate, Need.WATER.key(), water + 1);
        }
        if (!aloft && user.onGround() && !user.isCreative() && user.tickCount % 40 == 0) {
            int flight = reserve(plate, Need.FLIGHT);
            if (flight < ATMO_FLIGHT_CAP) put(plate, Need.FLIGHT.key(), flight + 1);
        }
    }

    /** Double jump starts the field, as in creative flight. It also catches a wearer who fell out of the world. */
    private static boolean fly(ServerPlayer user, ItemStack plate) {
        var body = user.getAbilities();
        var data = user.getPersistentData();
        if (user.onGround()) data.remove(LANDING);
        if (!supplied(user, plate, Need.FLIGHT, body.flying)) {
            if (body.flying) data.putBoolean(LANDING, true);
            ground(user);
            put(plate, LIFT, 0);
            return false;
        }
        modify(user, NeoForgeMod.CREATIVE_FLIGHT, true, 1, AttributeModifier.Operation.ADD_VALUE);
        if (!body.flying && user.getY() < user.level().getMinY() - 4 && user.getDeltaMovement().y < 0) {
            body.flying = true;
            user.onUpdateAbilities();
            user.setDeltaMovement(user.getDeltaMovement().x, 1.6, user.getDeltaMovement().z);
            user.hurtMarked = true;
        }
        var lift = !body.flying ? Lift.NONE : user.isSprinting() ? Lift.THRUST : Lift.FIELD;
        put(plate, LIFT, lift.ordinal());
        // Creative keeps its own speed.
        if (!user.isCreative()) speed(user, lift == Lift.THRUST ? FAST : HOVER);
        if (lift == Lift.NONE) return false;
        if (user.tickCount % 20 == 0) spend(user, plate, Need.FLIGHT, lift == Lift.THRUST ? THRUST_COST : 1);
        return true;
    }
    private static void ground(ServerPlayer user) {
        var attribute = user.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute == null || !attribute.hasModifier(FIELD)) return;
        attribute.removeModifier(FIELD);
        if (user.isCreative() || user.isSpectator()) return;
        speed(user, HOVER);
        var body = user.getAbilities();
        if (body.flying && !body.mayfly && attribute.getValue() <= 0) {
            body.flying = false;
            user.onUpdateAbilities();
        }
    }
    private static void speed(ServerPlayer user, float value) {
        if (user.getAbilities().getFlyingSpeed() == value) return;
        user.getAbilities().setFlyingSpeed(value);
        user.onUpdateAbilities();
    }

    /** The game ignores falls while the field is up. Once it ran dry in the air, the last landing is still covered. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void brake(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer user && enabled(user) && event.getSource().is(DamageTypeTags.IS_FALL)
                && user.getPersistentData().getBooleanOr(LANDING, false)) event.setCanceled(true);
    }

    /** Runs before the nanites, which would otherwise pay for a fireball the coolant already stopped. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void insulate(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer user) || !enabled(user) || user.isCreative()
                || !event.getSource().is(DamageTypeTags.IS_FIRE)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var plate = user.getItemBySlot(EquipmentSlot.CHEST);
        if (!supplied(user, plate, Need.HEAT)) {
            long now = user.level().getGameTime();
            var data = user.getPersistentData();
            long nextWarn = data.getLongOr(WARN, 0);
            if (now >= nextWarn || nextWarn - now > 60) {
                data.putLong(WARN, now + 30);
                user.sendOverlayMessage(tr("no_heat"));
            }
            return;
        }
        user.getPersistentData().putLong(UNTIL, user.level().getGameTime() + HOLD);
        begin(user, plate, Need.HEAT);
        assemble(user, plate);
        event.setCanceled(true);
    }

    private static void swim(ServerPlayer user, boolean active) {
        modify(user, Attributes.WATER_MOVEMENT_EFFICIENCY, active, 1, AttributeModifier.Operation.ADD_VALUE);
        modify(user, NeoForgeMod.SWIM_SPEED, active, .5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
    private static void modify(ServerPlayer user, Holder<Attribute> type, boolean active, double amount, AttributeModifier.Operation how) {
        var attribute = user.getAttribute(type);
        var id = type == NeoForgeMod.CREATIVE_FLIGHT ? FIELD : SWIM;
        if (attribute == null || attribute.hasModifier(id) == active) return;
        if (active) attribute.addTransientModifier(new AttributeModifier(id, amount, how));
        else attribute.removeModifier(id);
    }
}
