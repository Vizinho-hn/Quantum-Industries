package br.com.quantumindustries.client.codex;

import br.com.quantumindustries.mechanical.KineticDynamics;

/** Client-only timeline for isolated 3D tutorials inside the Quantum Codex. */
public final class CodexTutorialRuntime {
    public static final int STEP_COUNT = 5;
    private static final double STEP_SECONDS = 4.0;
    private static final double FIXED_STEP_SECONDS = 0.05;

    private boolean active;
    private boolean playing;
    private int step;
    private double stepElapsed;
    private double accumulator;
    private long lastFrameNanos;
    private KineticDynamics.State kinetic = KineticDynamics.State.atRest();

    public void start() {
        active = true;
        playing = true;
        step = 0;
        stepElapsed = 0;
        accumulator = 0;
        kinetic = KineticDynamics.State.atRest();
        lastFrameNanos = System.nanoTime();
    }

    public void restart() {
        start();
    }

    public void togglePlaying() {
        if (!active) start();
        else playing = !playing;
        lastFrameNanos = System.nanoTime();
    }

    public void close() {
        active = false;
        playing = false;
        step = 0;
        stepElapsed = 0;
        kinetic = KineticDynamics.State.atRest();
    }

    public void previous() {
        if (!active) return;
        step = Math.max(0, step - 1);
        stepElapsed = 0;
    }

    public void next() {
        if (!active) return;
        step = Math.min(STEP_COUNT - 1, step + 1);
        stepElapsed = 0;
    }

    public void goToStep(int target) {
        if (!active) return;
        step = Math.clamp(target, 0, STEP_COUNT - 1);
        stepElapsed = 0;
        accumulator = 0;
        lastFrameNanos = System.nanoTime();
    }

    public void tickFrame() {
        if (!active || !playing) return;
        long now = System.nanoTime();
        double delta = lastFrameNanos == 0 ? 0 : (now - lastFrameNanos) / 1_000_000_000d;
        lastFrameNanos = now;
        delta = Math.clamp(delta, 0d, 0.1d);
        stepElapsed += delta;
        accumulator += delta;

        boolean driven = step >= 2 && step <= 3;
        while (accumulator >= FIXED_STEP_SECONDS) {
            accumulator -= FIXED_STEP_SECONDS;
            kinetic = KineticDynamics.advanceDetailed(kinetic,
                    driven ? 2.5 : 0.0,
                    driven ? 0.8 : 0.0,
                    2.4,
                    0.08,
                    12.0,
                    FIXED_STEP_SECONDS,
                    0.1).state();
        }
        if (stepElapsed >= STEP_SECONDS && step < STEP_COUNT - 1) {
            step++;
            stepElapsed = 0;
        }
    }

    public boolean active() { return active; }
    public boolean playing() { return playing; }
    public int step() { return step; }
    public float stepProgress() { return (float) Math.clamp(stepElapsed / STEP_SECONDS, 0.0, 1.0); }
    public double angleRadians() { return kinetic.angleRadians(); }
    public double rpm() { return KineticDynamics.toRpm(kinetic.angularVelocityRadiansPerSecond()); }
    public String titleKey() {
        return "gui.quantumindustries.codex.tutorial.pilot." + step + ".title";
    }
    public String bodyKey() {
        return "gui.quantumindustries.codex.tutorial.pilot." + step + ".body";
    }
}
