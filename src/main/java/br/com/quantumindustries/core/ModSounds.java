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
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_START =
            SOUNDS.register("machine.start", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> MACHINE_STOP =
            SOUNDS.register("machine.stop", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> THERMOELECTRIC_LOOP =
            SOUNDS.register("thermoelectric_generator.loop", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRIC_FURNACE_LOOP =
            SOUNDS.register("electric_furnace.loop", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRIC_SAWMILL_START =
            SOUNDS.register("electric_sawmill.start", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRIC_SAWMILL_LOOP =
            SOUNDS.register("electric_sawmill.loop", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRIC_SAWMILL_STOP =
            SOUNDS.register("electric_sawmill.stop", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> PRESS_LOOP =
            SOUNDS.register("electromechanical_press.loop", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> BIOMASS_VAT_LOOP =
            SOUNDS.register("biomass_vat.loop", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> BIOFUEL_GENERATOR_LOOP =
            SOUNDS.register("biofuel_generator.loop", SoundEvent::createVariableRangeEvent);

    public static final DeferredHolder<SoundEvent, SoundEvent> ORIGIN_ALIGN =
            SOUNDS.register("origin.align", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ORIGIN_RETURN =
            SOUNDS.register("origin.return", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ORIGIN_SIGNAL =
            SOUNDS.register("origin.signal", SoundEvent::createVariableRangeEvent);

    private ModSounds() {}

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }
}
