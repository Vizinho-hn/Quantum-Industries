package br.com.quantumindustries.client.audio;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Tracks nearby machines on the client to drive start-up, steady-state loop, and spin-down audio
 * along with subtle sensory particles, strictly reading server-synchronized state.
 */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class MachineAudioController {
    private static final double MAX_RANGE_SQ = 14.0 * 14.0;
    private static final int CHUNK_RADIUS = 1;
    private static final int WARMUP_TICKS = 20;

    private static final Map<BlockPos, TrackedMachine> TRACKED = new HashMap<>();
    private static ClientLevel trackedLevel;
    private static int levelTicks;

    private record Observation(MachineAudioProfile profile, boolean active, float intensity, boolean overheat) {}

    private static final class TrackedMachine {
        MachineAudioProfile profile;
        boolean running;
        int idleTicks;
        MachineLoopSoundInstance loop;

        TrackedMachine(MachineAudioProfile profile) {
            this.profile = profile;
        }
    }

    private MachineAudioController() {}

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            clearAll();
            return;
        }
        if (level != trackedLevel) {
            clearAll();
            trackedLevel = level;
            levelTicks = 0;
        }
        levelTicks++;
        if ((levelTicks & 1) != 0) return;

        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        int playerChunkX = mc.player.chunkPosition().x();
        int playerChunkZ = mc.player.chunkPosition().z();
        boolean suppressStartupBurst = levelTicks <= WARMUP_TICKS;

        Map<MachineAudioProfile, Integer> activeLoops = new EnumMap<>(MachineAudioProfile.class);
        for (TrackedMachine tracked : TRACKED.values()) {
            if (tracked.loop != null && !tracked.loop.isStopped() && tracked.running) {
                activeLoops.merge(tracked.profile, 1, Integer::sum);
            }
        }

        Set<BlockPos> seen = new HashSet<>();
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                var chunk = level.getChunkSource().getChunkNow(playerChunkX + dx, playerChunkZ + dz);
                if (chunk == null) continue;
                for (var entry : chunk.getBlockEntities().entrySet()) {
                    BlockPos pos = entry.getKey();
                    double distSq = pos.distToCenterSqr(px, py, pz);
                    if (distSq > MAX_RANGE_SQ) continue;
                    Observation obs = observe(entry.getValue());
                    if (obs == null) continue;
                    seen.add(pos.immutable());
                    updateTracked(mc, level, pos.immutable(), obs, suppressStartupBurst, activeLoops);
                }
            }
        }

        Iterator<Map.Entry<BlockPos, TrackedMachine>> it = TRACKED.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (!seen.contains(entry.getKey())) {
                TrackedMachine tracked = entry.getValue();
                if (tracked.loop != null) tracked.loop.beginFadeOut();
                it.remove();
            }
        }
    }

    private static Observation observe(BlockEntity be) {
        if (be instanceof ThermoelectricGeneratorBlockEntity thermo) {
            int code = thermo.conditionCode();
            boolean generating = code == 6;
            boolean overheat = code == 2;
            float delta = Math.max(0, thermo.hotTemperature() - thermo.coldTemperature());
            float intensity = Math.clamp(delta / 220.0f, 0.25f, 1.0f);
            if (thermo.fanCost() > 0) intensity = Math.min(1.0f, intensity + 0.12f);
            return new Observation(MachineAudioProfile.THERMOELECTRIC, generating, intensity, overheat);
        }
        if (be instanceof ElectricFurnaceBlockEntity furnace) {
            boolean lit = furnace.getBlockState().getValueOrElse(BlockStateProperties.LIT, false)
                    || furnace.isProcessing() || furnace.isHeating();
            float temp = furnace.thermalBody().temperatureC();
            float intensity = Math.clamp((temp - 20.0f) / 340.0f, 0.20f, 1.0f);
            return new Observation(MachineAudioProfile.ELECTRIC_FURNACE, lit, intensity, false);
        }
        if (be instanceof CombustionGeneratorBlockEntity generator) {
            boolean lit = generator.getBlockState().getValueOrElse(BlockStateProperties.LIT, false)
                    || generator.generating();
            float intensity = Math.clamp((generator.temperatureC() - 20.0f) / 915.0f, 0.30f, 1.0f);
            return new Observation(MachineAudioProfile.ELECTRIC_FURNACE, lit, intensity, false);
        }
        if (be instanceof ElectricSawmillBlockEntity sawmill) {
            return new Observation(MachineAudioProfile.ELECTRIC_SAWMILL, sawmill.working(), 0.85f, false);
        }
        if (be instanceof ElectromechanicalPressBlockEntity press) {
            return new Observation(MachineAudioProfile.ELECTROMECHANICAL_PRESS, press.running(),
                    Math.max(0.35f, press.statusProgress()), false);
        }
        if (be instanceof BiofuelMachineBlockEntity machine) {
            return new Observation(machine.generator() ? MachineAudioProfile.BIOFUEL_GENERATOR : MachineAudioProfile.BIOMASS_VAT,
                    machine.working(), 0.5f, false);
        }
        return null;
    }

    private static void updateTracked(
            Minecraft mc,
            ClientLevel level,
            BlockPos pos,
            Observation obs,
            boolean suppressStartupBurst,
            Map<MachineAudioProfile, Integer> activeLoops
    ) {
        TrackedMachine tracked = TRACKED.get(pos);
        if (tracked == null) {
            tracked = new TrackedMachine(obs.profile());
            TRACKED.put(pos, tracked);
            if (obs.active()) {
                tracked.running = true;
                if (!suppressStartupBurst) {
                    playOneShot(mc, pos, obs.profile().startEvent(), obs.profile().startVolume, 0.96f, level.getRandom());
                    spawnTransitionParticles(level, pos, obs.profile(), true);
                }
                ensureLoopPlaying(mc, pos, tracked, obs.intensity(), activeLoops);
            }
            return;
        }

        if (tracked.profile != obs.profile()) {
            if (tracked.loop != null) tracked.loop.forceStop();
            tracked.loop = null;
            tracked.profile = obs.profile();
            tracked.running = false;
            tracked.idleTicks = 0;
        }

        if (obs.active()) {
            tracked.idleTicks = 0;
            if (!tracked.running) {
                tracked.running = true;
                if (!suppressStartupBurst) {
                    playOneShot(mc, pos, obs.profile().startEvent(), obs.profile().startVolume, 0.96f, level.getRandom());
                    spawnTransitionParticles(level, pos, obs.profile(), true);
                }
            }
            ensureLoopPlaying(mc, pos, tracked, obs.intensity(), activeLoops);
            spawnRunningParticles(level, pos, obs);
        } else {
            if (obs.overheat() && level.getRandom().nextInt(5) == 0) {
                level.addParticle(ParticleTypes.SMOKE,
                        pos.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.4,
                        pos.getY() + 1.04,
                        pos.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.4,
                        0.0, 0.035, 0.0);
            }
            if (tracked.running) {
                tracked.idleTicks += 2;
                if (tracked.idleTicks < obs.profile().idleGraceTicks) {
                    if (tracked.loop != null && !tracked.loop.isStopped()) {
                        tracked.loop.heartbeat(obs.intensity());
                    }
                    return;
                }
                tracked.running = false;
                if (tracked.loop != null) {
                    tracked.loop.beginFadeOut();
                }
                if (!suppressStartupBurst) {
                    playOneShot(mc, pos, obs.profile().stopEvent(), obs.profile().stopVolume, 0.98f, level.getRandom());
                    spawnTransitionParticles(level, pos, obs.profile(), false);
                }
            }
        }
    }

    private static void ensureLoopPlaying(
            Minecraft mc,
            BlockPos pos,
            TrackedMachine tracked,
            float intensity,
            Map<MachineAudioProfile, Integer> activeLoops
    ) {
        if (tracked.loop != null && !tracked.loop.isStopped()) {
            tracked.loop.heartbeat(intensity);
            return;
        }
        int current = activeLoops.getOrDefault(tracked.profile, 0);
        if (current >= tracked.profile.maxConcurrent) return;
        MachineLoopSoundInstance loop = new MachineLoopSoundInstance(pos, tracked.profile, intensity);
        tracked.loop = loop;
        mc.getSoundManager().play(loop);
        activeLoops.put(tracked.profile, current + 1);
    }

    private static void playOneShot(Minecraft mc, BlockPos pos, net.minecraft.sounds.SoundEvent event,
                                    float volume, float basePitch, RandomSource random) {
        float jitter = (random.nextFloat() - 0.5f) * 0.08f;
        mc.getSoundManager().play(new SimpleSoundInstance(
                event, SoundSource.BLOCKS, volume, basePitch + jitter,
                SoundInstance.createUnseededRandom(), pos));
    }

    private static void spawnTransitionParticles(ClientLevel level, BlockPos pos, MachineAudioProfile profile, boolean starting) {
        if (profile == MachineAudioProfile.BIOMASS_VAT) return;
        RandomSource r = level.getRandom();
        for (int i = 0; i < (starting ? 3 : 2); i++) {
            double x = pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.55;
            double y = pos.getY() + 0.65 + r.nextDouble() * 0.35;
            double z = pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.55;
            if (starting) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z,
                        (r.nextDouble() - 0.5) * 0.04, 0.03, (r.nextDouble() - 0.5) * 0.04);
            } else {
                level.addParticle(ParticleTypes.SMOKE, x, y + 0.15, z, 0.0, 0.025, 0.0);
            }
        }
    }

    private static void spawnRunningParticles(ClientLevel level, BlockPos pos, Observation obs) {
        RandomSource r = level.getRandom();
        if (obs.profile() == MachineAudioProfile.THERMOELECTRIC) {
            if (r.nextInt(14) == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                        pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.5,
                        pos.getY() + 0.55 + r.nextDouble() * 0.3,
                        pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.5,
                        0.0, 0.015, 0.0);
            } else if (r.nextInt(18) == 0) {
                level.addParticle(ParticleTypes.CLOUD,
                        pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.4,
                        pos.getY() + 1.02,
                        pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.4,
                        0.0, 0.012, 0.0);
            }
        }
    }

    private static void clearAll() {
        for (TrackedMachine tracked : TRACKED.values()) {
            if (tracked.loop != null) tracked.loop.forceStop();
        }
        TRACKED.clear();
        trackedLevel = null;
        levelTicks = 0;
    }
}
