package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachineBoosts;
import me.jddev0.ep.block.entity.FluidTransposerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "me.jddev0.ep.block.entity.FluidTransposerBlockEntity", remap = false)
abstract class TransposerModeMixin implements MachineBoosts.Filler {
    @Shadow private FluidTransposerBlockEntity.Mode mode;
    @Override public boolean qiFilling() { return mode == FluidTransposerBlockEntity.Mode.FILLING; }
}
