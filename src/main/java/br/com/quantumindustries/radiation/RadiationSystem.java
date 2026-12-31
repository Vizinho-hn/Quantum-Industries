package br.com.quantumindustries.radiation;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.personal.QuantumArmor;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-authoritative Mekanism-style radiation system with chunk contamination, lead shielding, and Geiger clicks. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class RadiationSystem {
    public static final String DOSE_KEY = "qi_rad_dose";
    public static final String RATE_KEY = "qi_rad_rate";
    public static final double MAX_DOSE = 1000.0;
    public static final TagKey<Item> SHIELDING_TAG = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "radiation_shielding"));
    private static final DustParticleOptions RAD_DUST = new DustParticleOptions(0x66E044, 0.85f);

    private RadiationSystem() {}

    public static void contaminate(ServerLevel level, BlockPos pos, double mSvPerHour, boolean spill) {
        RadiationData.of(level).add(level, pos, mSvPerHour, spill);
    }

    /** Called when a running FissionPlant is broken mid-cycle (rupture!). */
    public static void onReactorBreach(ServerLevel level, BlockPos pos) {
        double shield = leadShieldFactor(level, pos);
        double leak = 140.0 * (1.0 - shield * 0.75);
        contaminate(level, pos, leak, true);
    }

    /** Called during an active FissionPlant pulse; 4+ nearby lead blocks completely shield it. */
    public static void onReactorPulse(ServerLevel level, BlockPos pos) {
        double shield = leadShieldFactor(level, pos);
        if (shield >= 1.0) return;
        contaminate(level, pos, 3.0 * (1.0 - shield), false);
    }

    /** Each ModBlocks.LEAD_BLOCK within 2 blocks absorbs 25% of radiation (4+ blocks = 100% shielded). */
    public static double leadShieldFactor(ServerLevel level, BlockPos center) {
        int lead = 0;
        for (int dx = -2; dx <= 2 && lead < 4; dx++) {
            for (int dy = -2; dy <= 2 && lead < 4; dy++) {
                for (int dz = -2; dz <= 2 && lead < 4; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos p = center.offset(dx, dy, dz);
                    if (level.hasChunkAt(p) && level.getBlockState(p).is(ModBlocks.LEAD_BLOCK.get())) {
                        lead++;
                    }
                }
            }
        }
        return Math.min(1.0, lead * 0.25);
    }

    /** Returns 0.0..1.0 suit protection (Quantum Suit complete = 1.0; radiation_shielding armor = 0.25/piece). */
    public static double suitProtection(ServerPlayer player) {
        if (QuantumArmor.complete(player)) return 1.0;
        int shielded = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!piece.isEmpty() && piece.is(SHIELDING_TAG)) shielded++;
        }
        return Math.min(1.0, shielded * 0.25);
    }

    public static double dose(ServerPlayer player) {
        return player.getPersistentData().getDoubleOr(DOSE_KEY, 0.0);
    }

    public static double rate(ServerPlayer player) {
        return player.getPersistentData().getDoubleOr(RATE_KEY, 0.0);
    }

    public static Component readout(ServerPlayer player) {
        double r = rate(player);
        double d = dose(player);
        int pct = (int) Math.round(suitProtection(player) * 100.0);
        return Component.translatable("message.quantumindustries.geiger.readout",
                String.format(Locale.ROOT, "%.1f", r),
                String.format(Locale.ROOT, "%.0f", d),
                pct);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel server)) return;
        if (server.dimension() == Level.OVERWORLD && server.getGameTime() % 20 == 0) {
            RadiationData.of(server).tickSecond();
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel server = player.level();
        boolean hasGeiger = carriesGeiger(player);
        double lastRate = rate(player);

        if (hasGeiger && lastRate > 0.5) {
            int interval = Math.clamp((int) Math.round(18.0 - Math.min(16.0, lastRate / 7.0)), 2, 16);
            if (player.tickCount % interval == 0) {
                float pitch = 1.75f + (server.getRandom().nextFloat() * 0.45f);
                server.playSound(null, player.blockPosition(), SoundEvents.WOODEN_BUTTON_CLICK_ON,
                        SoundSource.PLAYERS, 0.25f, pitch);
            }
        }

        if (player.tickCount % 20 != 0) return;

        BlockPos pos = player.blockPosition();
        int invSpent = countSpentBundles(player);
        if (invSpent > 0) {
            contaminate(server, pos, invSpent * 4.0, false);
        }
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(10.0))) {
            if (item.getItem().is(ModItems.SPENT_BUNDLE.get())) {
                contaminate(server, item.blockPosition(), item.getItem().getCount() * 8.0, false);
            }
        }

        double chunkRate = RadiationData.of(server).rateAt(server, pos);
        double envShield = leadShieldFactor(server, pos);
        double totalRate = Math.max(0.0, chunkRate * (1.0 - envShield * 0.85)) + invSpent * 18.0;
        player.getPersistentData().putDouble(RATE_KEY, totalRate);

        if (chunkRate >= 10.0) {
            int count = Math.clamp((int) (chunkRate / 12.0), 2, 14);
            server.sendParticles(RAD_DUST,
                    player.getX(), player.getY() + 1.1, player.getZ(),
                    count, 3.5, 1.8, 3.5, 0.01);
        }

        if ((player.getMainHandItem().is(ModItems.GEIGER_COUNTER.get())
                || player.getOffhandItem().is(ModItems.GEIGER_COUNTER.get()))
                && (totalRate > 0.2 || dose(player) > 0.5)) {
            player.sendOverlayMessage(readout(player));
        }

        if (player.isCreative() || player.isSpectator()) return;

        double prot = suitProtection(player);
        double intake = totalRate * (1.0 - prot);
        double currentDose = dose(player);
        if (intake > 0.1) {
            currentDose = Math.min(MAX_DOSE, currentDose + intake / 12.0);
        } else if (currentDose > 0.0) {
            currentDose = Math.max(0.0, currentDose - 1.5);
        }
        player.getPersistentData().putDouble(DOSE_KEY, currentDose);

        if (currentDose >= 80.0) {
            player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, currentDose >= 250.0 ? 1 : 0, true, false));
        }
        if (currentDose >= 200.0) {
            player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 80, 1, true, false));
            if (player.tickCount % 40 == 0) {
                player.hurtServer(server, server.damageSources().magic(), 2.0f);
            }
        }
        if (currentDose >= 400.0) {
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 80, 1, true, false));
            player.hurtServer(server, server.damageSources().magic(), 4.5f);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getPersistentData().putDouble(DOSE_KEY, 0.0);
            player.getPersistentData().putDouble(RATE_KEY, 0.0);
        }
    }

    private static int countSpentBundles(ServerPlayer player) {
        int total = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(ModItems.SPENT_BUNDLE.get())) total += st.getCount();
        }
        return total;
    }

    private static boolean carriesGeiger(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(ModItems.GEIGER_COUNTER.get())) return true;
        }
        return player.getOffhandItem().is(ModItems.GEIGER_COUNTER.get());
    }
}
