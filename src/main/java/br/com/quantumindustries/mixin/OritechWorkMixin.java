package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachineBoosts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "rearth.oritech.block.base.entity.MachineBlockEntity", remap = false)
abstract class OritechWorkMixin {
    @Shadow protected abstract void workTick();
    @Shadow public abstract float getProgress();
    @Unique private boolean quantumindustries$stepping;

    // TAIL follows the successful transaction. Neither an early return nor a new recipe can borrow steps.
    @Inject(method = "workTick", at = @At("TAIL"))
    private void quantumindustries$advance(CallbackInfo ci) {
        if (quantumindustries$stepping) return;
        var channel = ((MachineBoosts.Target) this).qiChannel();
        if (channel == null || !(getProgress() > 0)) return;
        int speed = channel.speed(null);
        quantumindustries$stepping = true;
        try {
            for (int i = 1; i < speed; i++) {
                float before = getProgress();
                workTick();
                if (!(getProgress() > before)) break;
            }
        } finally {
            quantumindustries$stepping = false;
        }
    }
}
