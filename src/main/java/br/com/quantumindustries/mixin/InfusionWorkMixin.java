package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachineBoosts;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionCraftJob;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Run the original stability, offering and essentia checks for every extra step of the same job. */
@Pseudo
@Mixin(targets = "com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix", remap = false)
abstract class InfusionWorkMixin {
    @Shadow private InfusionCraftJob job;
    @Shadow private void tickServer(ServerLevel level) { throw new AssertionError(); }

    @Inject(method = "serverTick", at = @At("RETURN"))
    private static void quantumindustries$advance(Level world, BlockPos pos, BlockState state,
            @Coerce Object machine, CallbackInfo ci) {
        if (!(world instanceof ServerLevel level) || !(machine instanceof MachineBoosts.Target target)
                || target.qiChannel() == null) return;
        var matrix = (InfusionWorkMixin) machine;
        var job = matrix.job;
        if (job == null || job.player().isEmpty()) return;
        int speed = target.qiChannel().lineSpeed(job.player().get());
        for (int i = 1; i < speed && matrix.job == job; i++) matrix.tickServer(level);
    }
}
