package br.com.quantumindustries.logistics.preview;

import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.ConnectionTarget;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ConnectionPreviewClient {
    private static int ticks;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.previewConnections")) return;
        var game = Minecraft.getInstance();
        org.lwjgl.glfw.GLFW.glfwHideWindow(game.getWindow().handle());
        if (game.player == null || ConnectionPreviewSetup.stage == 0) return;
        ticks++;
        if (ticks >= 160 && ticks <= 280 && (ticks - 160) % 40 == 0) {
            int index = (ticks - 160) / 40 + 1;
            var expected = switch (index) { case 1 -> ConnectionMode.PULL; case 2 -> ConnectionMode.PUSH; case 3 -> ConnectionMode.NONE; default -> ConnectionMode.AUTO; };
            var hit = (BlockHitResult) game.player.pick(6, 0, false);
            if (!hit.getBlockPos().equals(ConnectionPreviewSetup.PIPE)
                    || ConnectionTarget.face(hit.getBlockPos(), hit.getLocation(), hit.getDirection()) != Direction.EAST
                    || ((ConfigurableConduit) game.level.getBlockEntity(hit.getBlockPos())).connectionMode(Direction.EAST) != expected) {
                Files.writeString(game.gameDirectory.toPath().resolve("preview-result.txt"), "FAIL: client port/mode selection");
                game.stop();
                return;
            }
            Screenshot.grab(game.gameDirectory, "connection-" + expected.name().toLowerCase() + ".png", game.getMainRenderTarget(), 1, message -> {});
            ConnectionPreviewSetup.stage++;
        }
        if (ticks >= 320 && ticks <= 400 && ticks % 40 == 0) {
            var pos = ConnectionPreviewSetup.target();
            int stage = ConnectionPreviewSetup.stage;
            var target = game.level.getBlockEntity(pos);
            var hit = game.player.pick(6, 0, false);
            boolean valid = hit instanceof BlockHitResult block && block.getBlockPos().equals(pos);
            if (stage < 7) {
                var expected = stage == 5 ? br.com.quantumindustries.logistics.ItemRouting.Blockage.NO_EXIT
                        : br.com.quantumindustries.logistics.ItemRouting.Blockage.REJECTED;
                valid &= target instanceof br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity tube
                        && tube.packet().getCount() == 3 && tube.blockage() == expected;
            } else {
                valid &= target instanceof br.com.quantumindustries.block.entity.LoadRelayBlockEntity relay
                        && relay.energy() == 32 && relay.outputPaused();
            }
            Screenshot.grab(game.gameDirectory, "inspection-" + stage + ".png", game.getMainRenderTarget(), 1, message -> {});
            if (!valid || stage == 7) {
                Files.writeString(game.gameDirectory.toPath().resolve("preview-result.txt"), valid
                        ? "PASS: four face modes, two tube diagnostics and low-battery cutoff"
                        : "FAIL: inspection stage " + stage);
                if (!valid) game.stop();
            } else ConnectionPreviewSetup.stage++;
        }
        if (ticks == 430) game.stop();
    }
}
