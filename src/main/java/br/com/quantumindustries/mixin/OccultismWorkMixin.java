package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachineBoosts;
import java.util.UUID;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.klikli_dev.occultism.common.blockentity.GoldenSacrificialBowlBlockEntity", remap = false)
abstract class OccultismWorkMixin {
    @Shadow public int currentTime;
    @Shadow public UUID castingPlayerId;
    @Shadow public RecipeHolder<?> currentRitualRecipe;
    @Shadow public abstract void tick();
    @Unique private int quantumindustries$before;
    @Unique private boolean quantumindustries$stepping;

    @Inject(method = "tick", at = @At("HEAD"))
    private void quantumindustries$sample(CallbackInfo ci) {
        if (!quantumindustries$stepping) quantumindustries$before = currentTime;
    }

    // Only a craft initiated by the controller's owner. Keep every offering and validation step native.
    @Inject(method = "tick", at = @At("TAIL"))
    private void quantumindustries$advance(CallbackInfo ci) {
        if (quantumindustries$stepping || currentTime <= quantumindustries$before
                || castingPlayerId == null || currentRitualRecipe == null) return;
        var channel = ((MachineBoosts.Target) this).qiChannel();
        if (channel == null) return;
        var id = currentRitualRecipe.id().identifier();
        if (!id.getNamespace().equals("occultism") || !id.getPath().startsWith("ritual/craft_")) return;
        int speed = channel.speed(castingPlayerId);
        var recipe = currentRitualRecipe;
        quantumindustries$stepping = true;
        try {
            for (int i = 1; i < speed; i++) {
                int previous = currentTime;
                tick();
                if (recipe != currentRitualRecipe || currentTime <= previous) break;
            }
        } finally {
            quantumindustries$stepping = false;
        }
    }
}
