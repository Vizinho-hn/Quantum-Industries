package br.com.quantumindustries.core;

import br.com.quantumindustries.QuantumIndustries;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, QuantumIndustries.MODID);
    public static final DeferredHolder<SoundEvent, SoundEvent> SAWMILL_CUT =
            SOUNDS.register("mechanical_sawmill.cut", SoundEvent::createVariableRangeEvent);

    private ModSounds() {}

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
