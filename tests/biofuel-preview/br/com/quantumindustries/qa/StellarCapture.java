package br.com.quantumindustries.qa;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** A bounded queue avoids saturating a spinning drive with hundreds of full-resolution PNGs. */
final class StellarCapture {
    private final AtomicInteger pending = new AtomicInteger();
    private volatile Throwable failure;
    private final ThreadPoolExecutor writer = new ThreadPoolExecutor(2, 2, 2, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), Thread.ofPlatform().daemon().name("stellar-qa-",0).factory(),
            new ThreadPoolExecutor.CallerRunsPolicy());

    void grab(Minecraft game, int tick) {
        grab(game, "star", tick);
    }

    void grab(Minecraft game, String label, int tick) {
        pending.incrementAndGet();
        Screenshot.takeScreenshot(game.getMainRenderTarget(), image -> writer.execute(() -> {
            try (image) {
                var dir = game.gameDirectory.toPath().resolve("screenshots");
                Files.createDirectories(dir);
                int w=image.getWidth(), h=image.getHeight();
                var rgb = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
                rgb.setRGB(0,0,w,h,image.getPixels(),0,w);
                var jpeg = ImageIO.getImageWritersByFormatName("jpeg").next();
                try (var stream = new MemoryCacheImageOutputStream(Files.newOutputStream(
                        dir.resolve(label+"-"+(1000+tick)+".jpg")))) {
                    jpeg.setOutput(stream);
                    var config = jpeg.getDefaultWriteParam();
                    config.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    config.setCompressionQuality(.96f);
                    jpeg.write(null,new javax.imageio.IIOImage(rgb,null,null),config);
                } finally {
                    jpeg.dispose();
                }
            } catch (IOException | RuntimeException e) {
                failure=e;
            } finally {
                pending.decrementAndGet();
            }
        }));
    }

    boolean finished() {
        if (failure!=null) throw new AssertionError("Video capture failed",failure);
        if (pending.get()!=0) return false;
        writer.shutdown();
        return true;
    }
}
