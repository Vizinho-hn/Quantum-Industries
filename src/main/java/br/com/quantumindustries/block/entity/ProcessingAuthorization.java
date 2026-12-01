package br.com.quantumindustries.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Server-side checks for player interaction with processing machines. */
final class ProcessingAuthorization {
    private ProcessingAuthorization() {}
    static boolean canBind(Level level, BlockPos pos, Player player) {
        return level instanceof ServerLevel server && player.level() == level && player.mayBuild()
                && player.distanceToSqr(pos.getCenter()) <= 64 && server.mayInteract(player, pos);
    }
}
