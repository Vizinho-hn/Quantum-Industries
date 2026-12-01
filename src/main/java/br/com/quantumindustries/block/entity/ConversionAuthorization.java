package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.IndustrialConversionBlock.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

final class ConversionAuthorization {
    private ConversionAuthorization() {}
    static boolean permitted(Level level, String owner, Kind kind) {
        return level instanceof ServerLevel;
    }
    static boolean canBind(Level level, BlockPos pos, Player player, Kind kind) {
        return level instanceof ServerLevel server && player.level()==level && player.mayBuild()
                && player.distanceToSqr(pos.getCenter())<=64 && server.mayInteract(player,pos);
    }
}
