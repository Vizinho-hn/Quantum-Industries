package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.radiation.RadiationSystem;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Gameplay perks for Scuba (F), Hazmat/Reactor (G), Exoskeleton (B) and Cryogenic suits. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class IndustrialSuitEffects {
    private static final Identifier SCUBA_SWIM = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "scuba_swim");
    private static final Identifier EXO_STEP = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "exo_step");
    private static final Identifier EXO_SPEED = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "exo_speed");
    private static final Identifier EXO_STRENGTH = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "exo_strength");
    private static final Identifier EXO_MINE = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "exo_mine");

    private IndustrialSuitEffects() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);

        // 1. F — Escafandro (Scuba): underwater breathing, vision, and swim boost using compressed air/O2
        boolean scubaActive = IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.SCUBA)
                && player.isEyeInFluid(FluidTags.WATER);
        if (scubaActive) {
            int air = IndustrialSuitArmor.charge(chest);
            if (air < 200) air = autoRefillAir(player, chest, air);
            if (air > 0) {
                player.setAirSupply(player.getMaxAirSupply());
                player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 60, 0, true, false));
                setModifier(player, NeoForgeMod.SWIM_SPEED, SCUBA_SWIM, 0.45, AttributeModifier.Operation.ADD_VALUE);
                if (!player.isCreative()) {
                    IndustrialSuitArmor.setCharge(chest, air - 1);
                }
            } else {
                removeModifier(player, NeoForgeMod.SWIM_SPEED, SCUBA_SWIM);
            }
        } else {
            removeModifier(player, NeoForgeMod.SWIM_SPEED, SCUBA_SWIM);
        }

        // The cryogenic suit carries its own oxygen, so it also works under water, without the swimming boost.
        if (player.isEyeInFluid(FluidTags.WATER) && IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.CRYO)) breathe(player);

        // 2. B — Exoesqueleto (Exoskeleton): step-assist, speed, strength, mining speed using FE
        boolean exoFull = IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.EXOSKELETON);
        if (exoFull) {
            int fe = IndustrialSuitArmor.charge(chest);
            if (fe < 500) fe = autoRefillFe(player, chest, fe);
            if (fe > 0) {
                setModifier(player, Attributes.STEP_HEIGHT, EXO_STEP, 0.6, AttributeModifier.Operation.ADD_VALUE);
                setModifier(player, Attributes.MOVEMENT_SPEED, EXO_SPEED, 0.18, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                setModifier(player, Attributes.ATTACK_DAMAGE, EXO_STRENGTH, 3.0, AttributeModifier.Operation.ADD_VALUE);
                setModifier(player, Attributes.BLOCK_BREAK_SPEED, EXO_MINE, 0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                boolean moving = player.getDeltaMovement().horizontalDistanceSqr() > 0.0025 || player.swinging;
                if (moving && !player.isCreative()) {
                    IndustrialSuitArmor.setCharge(chest, fe - 2);
                }
            } else {
                clearExo(player);
            }
        } else {
            clearExo(player);
        }

        // 3. G — Reator (Hazmat): light durability wear under heavy radiation (passive 100% shielding via tag)
        if (!player.isCreative() && player.tickCount % 400 == 0
                && RadiationSystem.rate(player) >= 40.0
                && IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.HAZMAT)) {
            chest.hurtAndBreak(1, player, EquipmentSlot.CHEST);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.EXOSKELETON)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) return;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        int fe = IndustrialSuitArmor.charge(chest);
        float incoming = event.getAmount();
        float blocked = incoming * 0.35f;
        int cost = Math.max(10, Math.round(blocked * 25.0f));
        if (fe >= cost) {
            event.setAmount(incoming - blocked);
            if (!player.isCreative()) IndustrialSuitArmor.setCharge(chest, fe - cost);
        }
    }

    /** Spends one tick of bottled air from a complete sealed suit. False means the wearer has nothing to breathe. */
    public static boolean breathe(ServerPlayer player) {
        if (!IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.CRYO)
                && !IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.SCUBA)) return false;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        int air = IndustrialSuitArmor.charge(chest);
        if (air < 200) air = autoRefillAir(player, chest, air);
        if (air <= 0) return false;
        player.setAirSupply(player.getMaxAirSupply());
        if (!player.isCreative()) IndustrialSuitArmor.setCharge(chest, air - 1);
        if (air == 600 || air == 200) player.sendOverlayMessage(
                net.minecraft.network.chat.Component.translatable("message.quantumindustries.suit.low_air", air / 20));
        return true;
    }

    private static void clearExo(ServerPlayer player) {
        removeModifier(player, Attributes.STEP_HEIGHT, EXO_STEP);
        removeModifier(player, Attributes.MOVEMENT_SPEED, EXO_SPEED);
        removeModifier(player, Attributes.ATTACK_DAMAGE, EXO_STRENGTH);
        removeModifier(player, Attributes.BLOCK_BREAK_SPEED, EXO_MINE);
    }

    private static int autoRefillAir(ServerPlayer player, ItemStack chest, int current) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(ModItems.OXYGEN_CYLINDER.get()) || st.is(ModItems.COMPRESSED_AIR.get())) {
                if (IndustrialSuitArmor.tryRefill(player, chest, st)) {
                    return IndustrialSuitArmor.charge(chest);
                }
            }
        }
        return current;
    }

    private static int autoRefillFe(ServerPlayer player, ItemStack chest, int current) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(ModItems.VOLTAIC_PILE.get())) {
                if (IndustrialSuitArmor.tryRefill(player, chest, st)) {
                    return IndustrialSuitArmor.charge(chest);
                }
            }
        }
        return current;
    }

    private static void setModifier(ServerPlayer player, Holder<Attribute> attr, Identifier id,
                                    double value, AttributeModifier.Operation op) {
        var inst = player.getAttribute(attr);
        if (inst == null) return;
        var existing = inst.getModifier(id);
        if (existing != null && existing.amount() == value) return;
        inst.removeModifier(id);
        inst.addTransientModifier(new AttributeModifier(id, value, op));
    }

    private static void removeModifier(ServerPlayer player, Holder<Attribute> attr, Identifier id) {
        var inst = player.getAttribute(attr);
        if (inst != null) inst.removeModifier(id);
    }
}
