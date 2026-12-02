package br.com.quantumindustries.client.audio;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;

/** Positional looping sound with smooth start-up gain/pitch ramp and inertia fade-out. */
public final class MachineLoopSoundInstance extends AbstractTickableSoundInstance {
    private static final int HEARTBEAT_TIMEOUT_TICKS = 40;

    private final MachineAudioProfile profile;
    private float gain;
    private float targetPitch;
    private boolean stopping;
    private int ticksSinceHeartbeat;

    public MachineLoopSoundInstance(BlockPos pos, MachineAudioProfile profile, float initialIntensity) {
        super(profile.loopEvent(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.profile = profile;
        this.x = pos.getX() + 0.5;
        this.y = pos.getY() + 0.5;
        this.z = pos.getZ() + 0.5;
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.LINEAR;
        this.gain = 0.02f;
        this.volume = 0.01f;
        this.targetPitch = profile.pitchFor(initialIntensity);
        this.pitch = Math.max(0.5f, this.targetPitch * 0.84f);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    public void heartbeat(float intensity) {
        this.ticksSinceHeartbeat = 0;
        this.stopping = false;
        this.targetPitch = profile.pitchFor(intensity);
    }

    public void beginFadeOut() {
        this.stopping = true;
    }

    public void forceStop() {
        this.stopping = true;
        this.gain = 0.0f;
        this.volume = 0.0f;
        stop();
    }

    @Override
    public void tick() {
        if (++ticksSinceHeartbeat > HEARTBEAT_TIMEOUT_TICKS) {
            stopping = true;
        }
        if (stopping) {
            gain -= 1.0f / Math.max(1, profile.rampDownTicks);
            pitch = Math.max(0.52f, pitch - 0.018f);
            if (gain <= 0.0f) {
                volume = 0.0f;
                stop();
                return;
            }
        } else {
            gain = Math.min(1.0f, gain + 1.0f / Math.max(1, profile.rampUpTicks));
            pitch += (targetPitch - pitch) * 0.14f;
        }
        volume = Math.max(0.01f, profile.loopVolume * gain);
    }
}
