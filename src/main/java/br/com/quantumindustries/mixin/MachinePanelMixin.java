package br.com.quantumindustries.mixin;

import br.com.quantumindustries.orders.MachinePanel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"me.jddev0.ep.screen.base.EnergyStorageMenu",
        "mekanism.common.inventory.container.tile.MekanismTileContainer"}, remap = false)
abstract class MachinePanelMixin implements MachinePanel.Holder {
    @Unique private MachinePanel quantumindustries$panel;

    @Override public void qiAttach(MachinePanel panel) { quantumindustries$panel = panel; }

    @Inject(method = "stillValid(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("RETURN"), cancellable = true)
    private void quantumindustries$remote(Player player, CallbackInfoReturnable<Boolean> result) {
        if (quantumindustries$panel != null && player instanceof ServerPlayer user) {
            result.setReturnValue(user.containerMenu == (Object)this && quantumindustries$panel.valid(user));
        }
    }
}
