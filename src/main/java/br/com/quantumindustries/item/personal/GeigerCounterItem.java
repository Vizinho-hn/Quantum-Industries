package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.radiation.RadiationSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Handheld Geiger counter: clicks near radiation and prints live mSv/h + accumulated dose on right-click. */
public final class GeigerCounterItem extends Item {
    public GeigerCounterItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer op) {
            op.sendOverlayMessage(RadiationSystem.readout(op));
        }
        return InteractionResult.SUCCESS;
    }
}
