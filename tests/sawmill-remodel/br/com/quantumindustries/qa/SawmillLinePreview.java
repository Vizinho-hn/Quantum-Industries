package br.com.quantumindustries.qa;

import br.com.quantumindustries.research.WorldResearchData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class SawmillLinePreview {
    static final BlockPos CENTER = new BlockPos(8, 110, 8);
    static volatile int requested = 1, applied;
    static volatile Throwable failure;
    private static SawmillLine line;

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.previewSawmillRemodel")
                || !(event.getEntity() instanceof ServerPlayer player) || failure != null) return;
        try {
            if (line == null) {
                var level = player.level();
                player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.setPos(8.5, 110, 8.5);
                WorldResearchData.get(level).unlockAll(player);
                for (int x = -4; x <= 20; x++) for (int z = -4; z <= 20; z++) {
                    level.setBlockAndUpdate(new BlockPos(x, 108, z), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(x, 109, z), Blocks.GRASS_BLOCK.defaultBlockState());
                }
                for (int x = 2; x <= 14; x++) for (int y = 110; y <= 115; y++)
                    for (int z = 3; z <= 14; z++)
                        level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                line = new SawmillLine(level, CENTER, Direction.NORTH, Direction.WEST, 1);
                line.build(player);
                line.chest(Direction.NORTH).setItem(0, new ItemStack(Items.OAK_LOG, 28));
            }
            if (applied == requested) return;
            switch (requested) {
                case 1 -> camera(player, 11.45, 112.6, 2.1, 7.45, 110.65, 8.15);
                case 2 -> camera(player, 11.45, 110.35, 5.58, 8.48, 110.72, 8.45);
                case 3 -> camera(player, 11.55, 110.5, 11.45, 8.48, 110.73, 8.95);
                default -> throw new AssertionError("unknown capture");
            }
            applied = requested;
        } catch (Throwable error) {
            failure = error;
        }
    }

    private static void camera(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dz = tz - z;
        player.connection.teleport(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)),
                (float) Math.toDegrees(Math.atan2(y + player.getEyeHeight() - ty, Math.hypot(dx, dz))));
    }
}
