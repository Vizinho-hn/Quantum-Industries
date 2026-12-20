package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.facility.ReconstructionChamber;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class QuantumRescue {
    private QuantumRescue() {}

    /** Vanilla has already tried a totem. Cancel death only after a confirmed arrival. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer user) || event.getSource().is(DamageTypes.GENERIC_KILL)
                || !ReconstructionChamber.recall(user, true)) return;
        event.setCanceled(true);
        user.setHealth(user.getMaxHealth());
        user.deathTime = 0;
        user.invulnerableTime = 60;
        user.clearFire();
        user.setTicksFrozen(0);
        user.setAirSupply(user.getMaxAirSupply());
        user.removeEffect(MobEffects.WITHER);
        user.removeEffect(MobEffects.POISON);
        user.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 160));
        user.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 4));
    }
}
