package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachineBoosts;
import me.jddev0.ep.block.entity.base.WorkerFluidMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leave redstone, auto-pull and auto-eject on the real clock. Each recipe step still draws its own FE. */
@Pseudo
@Mixin(targets = "me.jddev0.ep.block.entity.base.WorkerFluidMachineBlockEntity", remap = false)
abstract class FluidWorkerMixin {
    @Shadow @Final protected int[] progress;
    @Shadow @Final protected boolean[] hasEnoughEnergy;
    @Shadow private static void tickRecipe(Level level, BlockPos pos, BlockState state, WorkerFluidMachineBlockEntity<?> machine) {
        throw new AssertionError();
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lme/jddev0/ep/block/entity/base/WorkerFluidMachineBlockEntity;tickRecipe(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lme/jddev0/ep/block/entity/base/WorkerFluidMachineBlockEntity;)V"))
    private static void quantumindustries$advance(Level level, BlockPos pos, BlockState state,
            WorkerFluidMachineBlockEntity<?> machine, CallbackInfo ci) {
        if (!(machine instanceof MachineBoosts.Target target) || target.qiChannel() == null) return;
        var worker = (FluidWorkerMixin) (Object) machine;
        if (worker.progress.length != 1 || worker.progress[0] <= 0 || !worker.hasEnoughEnergy[0]) return;
        int speed = target.qiChannel().lineSpeed(null);
        for (int i = 1; i < speed; i++) {
            int before = worker.progress[0];
            tickRecipe(level, pos, state, machine);
            if (worker.progress[0] <= before || !worker.hasEnoughEnergy[0]) break;
        }
    }
}
