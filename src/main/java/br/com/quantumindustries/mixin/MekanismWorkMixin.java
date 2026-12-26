package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachineBoosts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Each factory lane has its own monitor. Only advance a lane that progressed normally this tick. */
@Pseudo
@Mixin(targets = "mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor", remap = false)
abstract class MekanismWorkMixin {
    @Shadow public abstract int getSavedOperatingTicks(int index);
    @Shadow public abstract boolean updateAndProcess();
    @Unique private MachineBoosts.Target quantumindustries$machine;
    @Unique private int quantumindustries$lane, quantumindustries$before;
    @Unique private boolean quantumindustries$stepping;

    @Inject(method = "<init>(Lmekanism/common/recipe/lookup/IRecipeLookupHandler;I)V", at = @At("RETURN"))
    private void quantumindustries$bind(@Coerce Object handler, int lane, CallbackInfo ci) {
        if (handler instanceof MachineBoosts.Target machine) {
            quantumindustries$machine = machine;
            quantumindustries$lane = lane;
        }
    }

    @Inject(method = "updateAndProcess()Z", at = @At("HEAD"))
    private void quantumindustries$sample(CallbackInfoReturnable<Boolean> ci) {
        if (!quantumindustries$stepping && quantumindustries$machine != null && quantumindustries$machine.qiChannel() != null)
            quantumindustries$before = getSavedOperatingTicks(quantumindustries$lane);
    }

    @Inject(method = "updateAndProcess()Z", at = @At("RETURN"))
    private void quantumindustries$advance(CallbackInfoReturnable<Boolean> ci) {
        if (quantumindustries$stepping || quantumindustries$machine == null || !ci.getReturnValueZ()) return;
        var channel = quantumindustries$machine.qiChannel();
        if (channel == null || getSavedOperatingTicks(quantumindustries$lane) <= quantumindustries$before) return;
        int speed = channel.speed(null);
        quantumindustries$stepping = true;
        try {
            for (int i = 1; i < speed; i++) {
                int previous = getSavedOperatingTicks(quantumindustries$lane);
                if (!updateAndProcess() || getSavedOperatingTicks(quantumindustries$lane) <= previous) break;
            }
        } finally {
            quantumindustries$stepping = false;
        }
    }
}
