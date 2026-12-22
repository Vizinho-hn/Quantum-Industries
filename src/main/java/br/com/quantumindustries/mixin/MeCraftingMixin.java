package br.com.quantumindustries.mixin;

import appeng.crafting.CraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import br.com.quantumindustries.orders.MeCpuPool;
import java.util.HashSet;
import java.util.Set;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "appeng.me.service.CraftingService", remap = false)
abstract class MeCraftingMixin implements MeCpuPool.Registry {
    @Shadow @Final private Set<CraftingCPUCluster> craftingCPUClusters;
    @Shadow public abstract void addLink(CraftingLink link);
    @Unique private final Set<CraftingCPUCluster> quantumindustries$virtual = new HashSet<>();

    @Override public void qiRegister(CraftingCPUCluster cpu) {
        quantumindustries$virtual.add(cpu);
        craftingCPUClusters.add(cpu);
        if (cpu.craftingLogic.getLastLink() instanceof CraftingLink link) addLink(link);
    }

    @Override public void qiUnregister(CraftingCPUCluster cpu) {
        quantumindustries$virtual.remove(cpu);
        craftingCPUClusters.remove(cpu);
    }

    // AE2 clears the set and re-scans physical block entities after topology changes.
    @Inject(method = "updateCPUClusters", at = @At("TAIL"))
    private void quantumindustries$restore(CallbackInfo ci) {
        craftingCPUClusters.addAll(quantumindustries$virtual);
    }
}
