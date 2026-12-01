package br.com.quantumindustries.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Interaction checks for legacy processing bindings. Automation itself runs server-side. */
final class ProcessingAuthorization {
    private ProcessingAuthorization() {}
    static boolean permitted(Level level, String operator, String research) {
        return level instanceof ServerLevel;
    }
    static boolean canBind(Level level, BlockPos pos, Player player, String research) {
        return level instanceof ServerLevel server && player.level() == level && player.mayBuild()
                && player.distanceToSqr(pos.getCenter()) <= 64 && server.mayInteract(player, pos);
    }
}
