package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class SawmillLinePreviewClient {
    private static final List<String> SHOTS = List.of("01-linha-mecanica.png", "02-corte.png", "03-saida.png");
    private static int ticks, stage = 1, settled;
    private static boolean finished;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.previewSawmillRemodel") || finished) return;
        var game = Minecraft.getInstance();
        var report = game.gameDirectory.toPath().resolve("preview-result.txt");
        try {
            if (++ticks > 6000) throw new AssertionError("preview timed out at " + stage + ": " + state(game));
            if (SawmillLinePreview.failure != null) throw new IllegalStateException(SawmillLinePreview.failure);
            if (game.player == null || game.level == null || SawmillLinePreview.applied != stage) return;
            game.options.hideGui = true;
            if (++settled < 16) return;
            var center = SawmillLinePreview.CENTER;
            if (!(game.level.getBlockEntity(center) instanceof MechanicalSawmillBlockEntity saw)
                    || !(game.level.getBlockEntity(center.north()) instanceof MechanicalConveyorBlockEntity inlet)
                    || !(game.level.getBlockEntity(center.south()) instanceof MechanicalConveyorBlockEntity outlet)) return;
            boolean ready = switch (stage) {
                case 1 -> inlet.packet().is(Items.OAK_LOG) && inlet.fraction() > .12 && inlet.fraction() < .88
                        || saw.input().is(Items.OAK_LOG) && saw.progress() > 12;
                case 2 -> saw.input().is(Items.OAK_LOG) && saw.visualRecipeResult().is(Items.OAK_PLANKS)
                        && saw.processingState() == MechanicalSawmillBlockEntity.ProcessingState.CUTTING
                        && saw.progress() >= 20 && saw.progress() <= 80;
                case 3 -> outlet.packet().is(Items.OAK_PLANKS) && outlet.fraction() > .1 && outlet.fraction() < .9;
                default -> throw new AssertionError("unknown capture");
            };
            if (!ready) return;
            var shots = game.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(shots);
            capture(game, shots.resolve(SHOTS.get(stage - 1)));
            if (stage == SHOTS.size()) {
                Files.writeString(report, "PASS: native Minecraft captures of a live hydraulic sawmill, cut and exit\n");
                finished = true;
                game.stop();
            } else {
                settled = 0;
                SawmillLinePreview.requested = ++stage;
            }
        } catch (Throwable error) {
            error.printStackTrace();
            finished = true;
            try {
                Files.writeString(report, "FAIL: " + error + "\n");
            } catch (Exception writing) {
                error.addSuppressed(writing);
            }
            game.stop();
        }
    }

    private static String state(Minecraft game) {
        if (game.level == null) return "no client world";
        var center = SawmillLinePreview.CENTER;
        var saw = game.level.getBlockEntity(center);
        var inlet = game.level.getBlockEntity(center.north());
        var outlet = game.level.getBlockEntity(center.south());
        if (!(saw instanceof MechanicalSawmillBlockEntity machine)
                || !(inlet instanceof MechanicalConveyorBlockEntity input)
                || !(outlet instanceof MechanicalConveyorBlockEntity output)) return "preview blocks missing";
        return "in=" + input.packet() + "@" + input.fraction() + " saw=" + machine.input() + "/"
                + machine.output() + " progress=" + machine.progress() + " state=" + machine.processingState()
                + " omega=" + machine.angularVelocity() + " out=" + output.packet() + "@" + output.fraction();
    }

    private static void capture(Minecraft game, Path path) {
        Screenshot.takeScreenshot(game.getMainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(path);
            } catch (Exception error) {
                throw new IllegalStateException(error);
            }
        });
    }
}
