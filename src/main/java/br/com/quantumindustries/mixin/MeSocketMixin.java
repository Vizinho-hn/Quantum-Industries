package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MeCapacity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "appeng.me.cluster.implementations.CraftingCPUCalculator", remap = false)
abstract class MeSocketMixin {
    // Keep the native cluster as the durable owner of unfinished jobs, even while service is suspended.
    @Inject(method = "verifyInternalStructure", at = @At("RETURN"), cancellable = true)
    private void quantumindustries$socket(ServerLevel level, BlockPos min, BlockPos max,
                                          CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue() || !min.equals(max) || !level.hasChunkAt(min)) return;
        var unit = level.getBlockEntity(min);
        if (unit != null && unit.getPersistentData().getBooleanOr(MeCapacity.SOCKET, false)
                && BuiltInRegistries.BLOCK.getKey(unit.getBlockState().getBlock()).toString().equals("ae2:crafting_unit"))
            result.setReturnValue(true);
    }
}
