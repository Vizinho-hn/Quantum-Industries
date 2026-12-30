package br.com.quantumindustries.qa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.LockSupport;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Record the server's actual work and the time between client frames independently. No disk IO while measuring. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class LineTiming {
    private static volatile LineTiming current;
    private final long[] ticks = new long[72_000], frames = new long[240_000];
    private final long[] tickOffsets = new long[ticks.length], frameOffsets = new long[frames.length];
    private final long epochMs = System.currentTimeMillis(), started = System.nanoTime();
    private final ConcurrentLinkedQueue<String> events = new ConcurrentLinkedQueue<>();
    private final Thread server = Thread.currentThread();
    private volatile Thread renderer;
    private volatile long tickStart, lastFrame;
    private int count;
    private volatile int rendered;

    static void begin() {
        var sample = new LineTiming();
        current = sample;
        Thread.ofPlatform().daemon().name("QI slow tick sampler").start(sample::observe);
    }
    /** Capture only unusually long processing stalls in this test JVM. Never inspect other processes. */
    private void observe() {
        int left = 64;
        while (current == this && left > 0) {
            LockSupport.parkNanos(50_000_000L);
            if (current != this) return;
            long now = System.nanoTime();
            if (sample("server", server, tickStart, now)) left--;
            if (sample("frame", renderer, lastFrame, now)) left--;
        }
    }
    private boolean sample(String what, Thread thread, long since, long now) {
        if (thread == null || since == 0 || now - since < 90_000_000L) return false;
        var trace = thread.getStackTrace();
        if (since != (thread == server ? tickStart : lastFrame)) return false;
        var message = new StringBuilder().append(what).append(" atMs=").append((now - started) / 1_000_000)
                .append(" runningMs=").append((now - since) / 1_000_000);
        for (int i = 0; i < Math.min(trace.length, 24); i++)
            message.append("\n  ").append(trace[i].getClassName()).append('.').append(trace[i].getMethodName())
                    .append('(').append(trace[i].getLineNumber()).append(')');
        events.add(message.toString());
        return true;
    }
    @SubscribeEvent public static void save(LevelEvent.Save event) {
        var sample = current;
        if (sample != null && Thread.currentThread() == sample.server)
            sample.events.add("save atMs=" + elapsed() + " sample=" + sample.count);
    }
    @SubscribeEvent public static void start(ServerTickEvent.Pre event) {
        var sample = current;
        if (sample != null) sample.tickStart = System.nanoTime();
    }
    @SubscribeEvent public static void end(ServerTickEvent.Post event) {
        var sample = current;
        if (sample != null && sample.tickStart != 0 && sample.count < sample.ticks.length) {
            sample.tickOffsets[sample.count] = sample.tickStart - sample.started;
            sample.ticks[sample.count++] = System.nanoTime() - sample.tickStart;
            sample.tickStart = 0;
        }
    }
    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        var sample = current;
        if (sample == null) return;
        if (sample.renderer == null) sample.renderer = Thread.currentThread();
        long now = System.nanoTime();
        if (sample.lastFrame > 0 && sample.rendered < sample.frames.length) {
            sample.frameOffsets[sample.rendered] = sample.lastFrame - sample.started;
            sample.frames[sample.rendered] = now - sample.lastFrame;
            sample.rendered++;
        }
        sample.lastFrame = now;
    }
    static long elapsed() { return (System.nanoTime() - current.started) / 1_000_000; }
    static void report(String label) {
        var sample = current;
        long time = elapsed();
        current = null;
        var ticks = Arrays.copyOf(sample.ticks, sample.count);
        var frames = Arrays.copyOf(sample.frames, sample.rendered);
        var csv = new StringBuilder("server_work_ns,client_frame_interval_ns,server_start_ns,client_start_ns\n");
        for (int i=0; i<Math.max(ticks.length,frames.length); i++) {
            if (i < ticks.length) csv.append(ticks[i]);
            csv.append(',');
            if (i < frames.length) csv.append(frames[i]);
            csv.append(',');
            if (i < ticks.length) csv.append(sample.tickOffsets[i]);
            csv.append(',');
            if (i < frames.length) csv.append(sample.frameOffsets[i]);
            csv.append('\n');
        }
        try {
            Files.writeString(Path.of("line-" + label + ".csv"), csv);
            Files.write(Path.of("line-" + label + "-events.txt"), sample.events);
        }
        catch (IOException e) { throw new IllegalStateException(e); }
        System.out.println("QI_TIMING " + label + " wallMs=" + time + " epochMs=" + sample.epochMs + " server=" + stats(ticks) + " frames=" + stats(frames));
    }
    private static String stats(long[] data) {
        if (data.length == 0) return "unobserved";
        Arrays.sort(data);
        return String.format(Locale.ROOT,"n%d mean%.2f p50=%.2f p95=%.2f p99=%.2f max=%.2f over50=%d over100=%d over250=%d",
                data.length, Arrays.stream(data).average().orElse(0)/1e6, data[data.length/2]/1e6,
                data[(int)((data.length-1)*.95)]/1e6, data[(int)((data.length-1)*.99)]/1e6, data[data.length-1]/1e6,
                Arrays.stream(data).filter(n -> n > 50_000_000L).count(),
                Arrays.stream(data).filter(n -> n > 100_000_000L).count(),
                Arrays.stream(data).filter(n -> n > 250_000_000L).count());
    }
}
