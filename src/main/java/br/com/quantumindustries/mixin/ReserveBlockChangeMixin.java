package br.com.quantumindustries.mixin;

import br.com.quantumindustries.world.prospecting.ReserveFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class ReserveBlockChangeMixin {
    @Inject(method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("RETURN"))
    private void quantumindustries$removeNaturalOre(BlockPos position, BlockState state, int flags,
            CallbackInfoReturnable<BlockState> result) {
        var old = result.getReturnValue();
        if (old == null || old.getBlock() == state.getBlock()) return;
        var chunk = (LevelChunk) (Object) this;
        var index = chunk.getExistingDataOrNull(ReserveFeature.INDEX.get());
        if (index == null) return;
        var changed = index.remove(position);
        if (changed != index) chunk.setData(ReserveFeature.INDEX.get(), changed);
    }
}
