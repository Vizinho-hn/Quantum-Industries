package br.com.quantumindustries.client.audio;

import br.com.quantumindustries.core.ModSounds;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;

/** Acoustic profile for a machine's start-up, steady-state loop, and spin-down phases. */
public enum MachineAudioProfile {
    THERMOELECTRIC(
            ModSounds.MACHINE_START,
            ModSounds.THERMOELECTRIC_LOOP,
            ModSounds.MACHINE_STOP,
            0.34f, 0.36f, 0.32f,
            0.84f, 1.18f,
            14, 16, 4, 3
    ),
    ELECTRIC_FURNACE(
            ModSounds.MACHINE_START,
            ModSounds.ELECTRIC_FURNACE_LOOP,
            ModSounds.MACHINE_STOP,
            0.36f, 0.38f, 0.32f,
            0.78f, 1.16f,
            16, 18, 4, 3
    ),
    ELECTRIC_SAWMILL(
            ModSounds.ELECTRIC_SAWMILL_START,
            ModSounds.ELECTRIC_SAWMILL_LOOP,
            ModSounds.ELECTRIC_SAWMILL_STOP,
            0.38f, 0.42f, 0.38f,
            0.92f, 1.12f,
            10, 14, 4, 2
    ),
    BIOMASS_VAT(
            ModSounds.MACHINE_START, ModSounds.BIOMASS_VAT_LOOP, ModSounds.MACHINE_STOP,
            0.30f, 0.09f, 0.08f,
            0.94f, 1.06f,
            8, 9, 4, 2
    ),
    BIOFUEL_GENERATOR(
            ModSounds.MACHINE_START, ModSounds.BIOFUEL_GENERATOR_LOOP, ModSounds.MACHINE_STOP,
            0.26f, 0.21f, 0.20f,
            0.95f, 1.05f,
            12, 12, 6, 2
    ),
    ELECTROMECHANICAL_PRESS(
            ModSounds.MACHINE_START,
            ModSounds.PRESS_LOOP,
            ModSounds.MACHINE_STOP,
            0.32f, 0.34f, 0.30f,
            0.88f, 1.10f,
            8, 12, 8, 3
    );

    private final Supplier<SoundEvent> startSound;
    private final Supplier<SoundEvent> loopSound;
    private final Supplier<SoundEvent> stopSound;
    public final float loopVolume;
    public final float startVolume;
    public final float stopVolume;
    public final float minPitch;
    public final float maxPitch;
    public final int rampUpTicks;
    public final int rampDownTicks;
    /** Grace period before firing stop so rapid back-to-back cycles stay smooth. */
    public final int idleGraceTicks;
    /** Cap identical concurrent loops near the player to avoid factory noise fatigue. */
    public final int maxConcurrent;

    MachineAudioProfile(
            Supplier<SoundEvent> startSound,
            Supplier<SoundEvent> loopSound,
            Supplier<SoundEvent> stopSound,
            float loopVolume,
            float startVolume,
            float stopVolume,
            float minPitch,
            float maxPitch,
            int rampUpTicks,
            int rampDownTicks,
            int idleGraceTicks,
            int maxConcurrent
    ) {
        this.startSound = startSound;
        this.loopSound = loopSound;
        this.stopSound = stopSound;
        this.loopVolume = loopVolume;
        this.startVolume = startVolume;
        this.stopVolume = stopVolume;
        this.minPitch = minPitch;
        this.maxPitch = maxPitch;
        this.rampUpTicks = rampUpTicks;
        this.rampDownTicks = rampDownTicks;
        this.idleGraceTicks = idleGraceTicks;
        this.maxConcurrent = maxConcurrent;
    }

    public SoundEvent startEvent() { return startSound.get(); }
    public SoundEvent loopEvent() { return loopSound.get(); }
    public SoundEvent stopEvent() { return stopSound.get(); }

    public float pitchFor(float intensity) {
        float clamped = Math.clamp(intensity, 0.0f, 1.0f);
        return minPitch + (maxPitch - minPitch) * clamped;
    }
}
