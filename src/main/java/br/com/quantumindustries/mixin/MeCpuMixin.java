package br.com.quantumindustries.mixin;

import appeng.api.networking.IGridNode;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.helpers.MachineSource;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.MeCapacity;
import br.com.quantumindustries.orders.MeCpuPool;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "appeng.me.cluster.implementations.CraftingCPUCluster", remap = false)
abstract class MeCpuMixin implements MeCapacity, MeCpuPool.Virtual {
    @Shadow private MachineSource machineSrc;
    @Shadow private Component myName;
    @Unique private MeCpuPool quantumindustries$pool;

    @Override public void qiBind(MeCpuPool host, Component name) {
        quantumindustries$pool = host;
        machineSrc = new MachineSource(host);
        myName = name;
        storage = BYTES;
    }

    @Inject(method = "getNode", at = @At("HEAD"), cancellable = true)
    private void quantumindustries$node(CallbackInfoReturnable<IGridNode> result) {
        if (quantumindustries$pool != null) result.setReturnValue(quantumindustries$pool.getActionableNode());
    }

    @Inject(method = "getLevel", at = @At("HEAD"), cancellable = true)
    private void quantumindustries$level(CallbackInfoReturnable<ServerLevel> result) {
        if (quantumindustries$pool != null) result.setReturnValue((ServerLevel)quantumindustries$pool.desk().getLevel());
    }

    @Inject(method = "markDirty", at = @At("HEAD"), cancellable = true)
    private void quantumindustries$dirty(CallbackInfo ci) {
        if (quantumindustries$pool != null) {
            quantumindustries$pool.desk().setChanged();
            ci.cancel();
        }
    }

    @Shadow private long storage;
    @Unique private boolean quantumindustries$socket;

    @Inject(method = "addBlockEntity", at = @At("TAIL"))
    private void quantumindustries$identify(CraftingBlockEntity unit, CallbackInfo ci) {
        quantumindustries$socket = unit.getPersistentData().getBooleanOr(SOCKET, false);
    }

    @Unique private IndustrialController quantumindustries$provider;
    @Override public IndustrialController qiProvider() { return quantumindustries$provider; }
    @Override public void qiProvider(IndustrialController provider) { quantumindustries$provider = provider; }
    @Override public boolean qiAvailable() { return quantumindustries$socket && storage == 0; }

    @Inject(method = "isActive", at = @At("RETURN"), cancellable = true)
    private void quantumindustries$suspend(CallbackInfoReturnable<Boolean> result) {
        if (quantumindustries$pool != null && !quantumindustries$pool.enabled(this)) result.setReturnValue(false);
        else if (qiAvailable() && quantumindustries$provider == null) result.setReturnValue(false);
    }

    @Inject(method = "getAvailableStorage", at = @At("RETURN"), cancellable = true)
    private void quantumindustries$memory(CallbackInfoReturnable<Long> result) {
        if (qiAvailable() && quantumindustries$provider != null) result.setReturnValue((long) BYTES);
    }
}
