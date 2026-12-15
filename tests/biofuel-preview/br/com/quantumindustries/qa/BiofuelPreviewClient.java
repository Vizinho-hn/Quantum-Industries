package br.com.quantumindustries.qa;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class BiofuelPreviewClient {
    private static int captured;
    private static boolean capturedAccumulator;
    private static int pending, delay, lastFrame;
    private static SoundInstance pressLoop;

    @SubscribeEvent
    public static void sound(PlaySoundEvent event) {
        if (!Boolean.getBoolean("quantumindustries.biofuelPreview") || event.getSound() == null) return;
        var sound = event.getSound();
        if (!sound.getIdentifier().getNamespace().equals("quantumindustries")) return;
        System.out.println("MACHINE_AUDIO " + BiofuelPreview.tick + " " + sound.getIdentifier());
        if (sound.getIdentifier().getPath().equals("electromechanical_press.loop")) pressLoop = sound;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) throws java.io.IOException {
        if (!Boolean.getBoolean("quantumindustries.biofuelPreview")) return;
        var game = Minecraft.getInstance();
        int stage = BiofuelPreview.stage;
        if (game.player == null) return;
        if (stage == BiofuelPreview.DONE) {
            java.nio.file.Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS biofuel and combustion cycle");
            game.stop();
            return;
        }
        int tick = BiofuelPreview.tick;
        if (!capturedAccumulator && tick >= 1000 && tick < 1040) {
            capturedAccumulator = true;
            Screenshot.grab(game.gameDirectory, "07-acumulador.png", game.getMainRenderTarget(), 1,
                    result -> System.out.println("BIOFUEL_CAPTURE 07-acumulador.png " + result.getString()));
        }
        if (Boolean.getBoolean("quantumindustries.captureFrames") && tick >= 60 && tick - lastFrame >= 2) {
            lastFrame = tick;
            String frame = String.format(java.util.Locale.ROOT, "frame-%04d.png", tick);
            long bytes = new java.io.File(game.gameDirectory, "game.wav").length();
            System.out.println("MACHINE_FRAME " + tick + " " + bytes + " " + System.nanoTime());
            Screenshot.grab(game.gameDirectory, frame, game.getMainRenderTarget(), 1, result -> {});
        }
        if (stage <= captured) return;
        if (stage != pending) {
            pending = stage;
            delay = 4;
        }
        if (--delay > 0) return;
        captured = stage;
        if (stage == 8) {
            System.out.println("PRESS_PAUSE_AUDIO observed=" + (pressLoop != null)
                    + " playing=" + (pressLoop != null && game.getSoundManager().isActive(pressLoop)));
        }
        String name = String.format(java.util.Locale.ROOT, "%02d-biocombustivel.png", stage);
        Screenshot.grab(game.gameDirectory, name, game.getMainRenderTarget(), 1,
                result -> System.out.println("BIOFUEL_CAPTURE " + name + " " + result.getString()));
    }
}
