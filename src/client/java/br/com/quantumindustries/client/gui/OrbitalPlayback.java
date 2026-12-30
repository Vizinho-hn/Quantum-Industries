package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.facility.StellarProgress;

/** Screen-local transport. Server time corrections must never unpause or rewind a replay. */
final class OrbitalPlayback {
    private boolean live = true, paused;
    private int limit, selected = -1;
    private float position, time;
    private int ticks;
    private double last;

    boolean live() { return live; }
    boolean paused() { return paused; }
    int limit() { return limit; }
    float position() { return position; }
    float time() { return time; }
    int selected() { return selected; }

    void tick() { ticks++; }

    void observe(int confirmed, float interpolated, float skyTime, float partial) {
        int next = Math.clamp(confirmed, 0, StellarProgress.FINISHED);
        if (next < limit) follow();
        limit = next;
        double clock = Math.max(last, (double) ticks + Math.clamp(partial, 0f, 1f));
        if (live) {
            position = Math.clamp(interpolated, 0f, (float) limit);
            time = skyTime;
        } else if (!paused) {
            moveTo(position + (float) (clock - last));
            if (position >= limit) paused = true;
        }
        last = clock;
    }
    void follow() { live = true; paused = false; selected = -1; }
    void replay() {
        if (limit == 0) return;
        selected = -1;
        playFrom(0);
    }
    /** Choose a builder already seen in this End. An earlier pass can be replayed without rewinding the world. */
    void select(int id, int arrival, int start, double finish) {
        if (selected == id) {
            selected = -1;
            return;
        }
        if (limit <= arrival) return;
        boolean switching = !live && selected >= 0;
        selected = id;
        if (switching || position <= arrival || position > finish + 4)
            playFrom(Math.min(start - 6, arrival + 10));
    }
    private void playFrom(int requested) {
        live = paused = false;
        position = time = Math.min(limit, requested);
    }
    private void moveTo(float target) {
        float next = Math.clamp(target, 0f, (float) limit);
        // The sky repeats every 24,000 ticks. Its particle phases require a nonnegative time.
        time += next - position;
        if (time < 0) time += 24000;
        if (time >= 24000) time -= 24000;
        position = next;
    }
    void seek(int delta) { scrub(position + delta); }
    void scrub(float target) {
        moveTo(target);
        live = false;
        paused = true;
    }
    void toggle() {
        live = false;
        paused = !paused || position >= limit;
    }
}
