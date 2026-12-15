package br.com.quantumindustries.fluid;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import java.util.function.Supplier;

/** Industrial liquid carried in machines and pipes. */
public final class Biofuel {
    private static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, "quantumindustries");
    private static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, "quantumindustries");
    private static final Supplier<FluidType> TYPE = TYPES.register("biofuel", () -> new FluidType(
            FluidType.Properties.create().descriptionId("fluid.quantumindustries.biofuel").canConvertToSource(false)));
    public static final Supplier<Fluid> SOURCE = FLUIDS.register("biofuel", () -> new BaseFlowingFluid.Source(properties()));
    public static final Supplier<Fluid> FLOWING = FLUIDS.register("flowing_biofuel", () -> new BaseFlowingFluid.Flowing(properties()));

    private Biofuel() {}

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING);
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
    }
}
