package br.com.quantumindustries.mixin;

import appeng.api.networking.pathing.ChannelMode;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.MeCapacity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Do not use setForcedChannelMode: AE2 persists that administrative override on every node.
@Pseudo
@Mixin(targets = "appeng.me.service.PathingService", remap = false)
abstract class MePathingMixin implements MeCapacity {
    @Shadow private boolean channelModeLocked;
    @Shadow private ChannelMode channelMode;
    @Unique private IndustrialController quantumindustries$provider;

    @Override public IndustrialController qiProvider() { return quantumindustries$provider; }
    @Override public void qiProvider(IndustrialController provider) { quantumindustries$provider = provider; }
    @Override public boolean qiAvailable() { return !channelModeLocked && channelMode == ChannelMode.DEFAULT; }

    @Inject(method = "getChannelMode", at = @At("RETURN"), cancellable = true)
    private void quantumindustries$cables(CallbackInfoReturnable<ChannelMode> result) {
        if (quantumindustries$provider != null && qiAvailable()) result.setReturnValue(ChannelMode.INFINITE);
    }

    // Controller-free grids read the field directly instead of going through getChannelMode().
    @ModifyExpressionValue(method = "calculateAdHocChannels", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/pathing/ChannelMode;getAdHocNetworkChannels()I"))
    private int quantumindustries$adHoc(int original) {
        return quantumindustries$provider != null && qiAvailable() ? ChannelMode.INFINITE.getAdHocNetworkChannels() : original;
    }
}
