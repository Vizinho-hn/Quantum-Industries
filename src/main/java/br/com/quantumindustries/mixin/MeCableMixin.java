package br.com.quantumindustries.mixin;

import appeng.api.networking.IGridNode;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.MeCapacity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "appeng.me.GridNode", remap = false)
abstract class MeCableMixin implements MeCapacity {
    @Unique private IndustrialController quantumindustries$provider;
    @Override public IndustrialController qiProvider() { return quantumindustries$provider; }
    @Override public void qiProvider(IndustrialController provider) { quantumindustries$provider = provider; }

    @Inject(method = "getMaxChannels", at = @At("RETURN"), cancellable = true)
    private void quantumindustries$capacity(CallbackInfoReturnable<Integer> result) {
        if (quantumindustries$provider != null && result.getReturnValueI() == 8
                && ((IGridNode)this).getGrid().getPathingService() instanceof MeCapacity path && path.qiAvailable())
            result.setReturnValue(Integer.MAX_VALUE);
    }
}
