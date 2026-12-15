package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class DrawbenchPreview {
    private static final BlockPos CENTER = new BlockPos(8, 100, 8);
    private static final Direction[] FACING = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static volatile int stage, applied;
    private static int ticks, frames;
    private static boolean started, stopped, resumed;
    private static final String[] NAMES = {"", "front", "running", "side", "rear", "top", "row", "held", "idle", "restart"};

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.previewDrawbench") || !(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        if (++ticks == 1) player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
        if (ticks == 40) {
            for (int x = -5; x <= 21; x++) for (int z = -5; z <= 21; z++) {
                var tile = ((x + z) & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE;
                level.setBlock(new BlockPos(x, 99, z), tile.defaultBlockState(), 3);
            }
            for (int i = 0; i < 4; i++) {
                level.setBlock(CENTER.east(2 * i), ModBlocks.WIRE_DRAWING_BENCH.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, FACING[i]), 3);
            }
            level.setBlock(CENTER.east(7), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
            level.setBlock(CENTER.east(5), ModBlocks.COPPER_BUSBAR.get().defaultBlockState(), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WIRE_DRAWING_BENCH.get()));
            stage = 1;
        }
        if (stage < 1) return;
        var bench = (WireDrawingBenchBlockEntity) level.getBlockEntity(CENTER);
        if ((stage >= 2 && stage <= 6) || stage == 9) {
            if (bench.input().isEmpty()) bench.insert(new ItemStack(ModItems.COPPER_SHEET.get()));
            bench.receiveEnergy(3);
            if (stage != 6 && !bench.output().isEmpty()) bench.extractOutput(64);
        }
        if (stage == applied || stage > 9) return;
        double[][] cameras = {{}, {7.96,99.58,7.26,-23.5,26}, {7.96,99.58,7.26,-23.5,26},
                {6.68,99.57,8.5,-90,18}, {9.43,99.86,10.18,151,26},
                {8.5,101.25,8.48,0,89.5}, {11.96,100.68,1.2,0,15},
                {11.96,100,4,0,13}, {7.96,99.58,7.26,-23.5,26}, {7.96,99.58,7.26,-23.5,26}};
        double[] c = cameras[stage];
        if (stage == 7) player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        if (stage == 8) player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
        player.connection.teleport(c[0], c[1], c[2], (float)c[3], (float)c[4]);
        applied = stage;
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.previewDrawbench")) return;
        var game = Minecraft.getInstance();
        if (game.player == null || stage < 1 || stage != applied) return;
        game.options.hideGui = stage != 7;
        ++frames;
        if (stage == 9 && frames >= 25 && frames < 105 && frames % 2 == 1) {
            Screenshot.grab(game.gameDirectory, String.format(java.util.Locale.ROOT, "cycle-%02d.png", (frames - 25) / 2),
                    game.getMainRenderTarget(), 1, message -> {});
        }
        if (frames < (stage == 1 ? 100 : stage == 9 ? 108 : 35)) return;
        boolean lit = game.level.getBlockState(CENTER).getValue(BlockStateProperties.LIT);
        if (stage == 2) started = lit;
        if (stage == 6) for (int i = 0; i < FACING.length; i++) {
            if (game.level.getBlockState(CENTER.east(2 * i)).getValue(BlockStateProperties.HORIZONTAL_FACING) != FACING[i])
                throw new IllegalStateException("Missing drawbench facing " + FACING[i]);
        }
        if (stage == 8) stopped = !lit;
        if (stage == 9) resumed = lit;
        Screenshot.grab(game.gameDirectory, NAMES[stage] + ".png", game.getMainRenderTarget(), 1, message -> {});
        if (stage == 9) {
            boolean ok = started && stopped && resumed;
            Files.writeString(game.gameDirectory.toPath().resolve("result.txt"), ok
                    ? "PASS real powered cycle, stop and restart on client" : "FAIL lit transition");
            game.stop();
        }
        frames = 0;
        stage++;
    }
}
