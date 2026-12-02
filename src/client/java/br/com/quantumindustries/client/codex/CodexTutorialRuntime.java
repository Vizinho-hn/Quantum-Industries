package br.com.quantumindustries.client.codex;

import br.com.quantumindustries.block.entity.MediumWaterWheelBlockEntity;
import br.com.quantumindustries.mechanical.HydraulicTorque;
import br.com.quantumindustries.mechanical.KineticDynamics;
import java.util.List;
import net.minecraft.core.Direction;

/** Client-only timeline for isolated 3D tutorials inside the Quantum Codex. */
public final class CodexTutorialRuntime {
    public static final int STEP_COUNT = 4;
    public static final int MAX_DEMO_RPM = 16;
    private static final HydraulicTorque.RimResult WATER_INPUT = HydraulicTorque.evaluateRim(
            Direction.Axis.X,
            List.of(
                    new HydraulicTorque.Sample(0, -1, -1, 0, 0, -1),
                    new HydraulicTorque.Sample(0, -1, 0, 0, 0, -1),
                    new HydraulicTorque.Sample(0, -1, 1, 0, 0, -1)),
            MediumWaterWheelBlockEntity.RADIUS,
            MediumWaterWheelBlockEntity.CAPACITY);
    private static final double STEP_SECONDS = 4.0;
    private static final double FIXED_STEP_SECONDS = 0.05;
    private static final double[] CAMERA_THETA = {-0.62, 0.52, 0.78, 0.58};
    private static final double[] CAMERA_PHI = {1.08, 1.05, 1.02, 1.02};
    private static final double[] CAMERA_RADIUS = {11.2, 10.6, 11.8, 13.0};

    private boolean active;
    private boolean playing;
    private int step;
    private double stepElapsed;
    private double accumulator;
    private long lastFrameNanos;
    private int targetRpm = MAX_DEMO_RPM;
    private boolean reversed;
    private KineticDynamics.State kinetic = KineticDynamics.State.atRest();

    public void start() {
        active = true;
        playing = true;
        step = 0;
        stepElapsed = 0;
        accumulator = 0;
        targetRpm = MAX_DEMO_RPM;
        reversed = false;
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
        targetRpm = MAX_DEMO_RPM;
        reversed = false;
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

    public void setTargetRpm(int rpm) {
        targetRpm = Math.clamp(rpm, 0, MAX_DEMO_RPM);
    }

    public void toggleDirection() {
        reversed = !reversed;
    }

    public void tickFrame() {
        if (!active || !playing) return;
        long now = System.nanoTime();
        double delta = lastFrameNanos == 0 ? 0 : (now - lastFrameNanos) / 1_000_000_000d;
        lastFrameNanos = now;
        delta = Math.clamp(delta, 0d, 0.1d);
        stepElapsed += delta;
        accumulator += delta;

        while (accumulator >= FIXED_STEP_SECONDS) {
            accumulator -= FIXED_STEP_SECONDS;
            double drive = WATER_INPUT.torque() * targetRpm / MAX_DEMO_RPM;
            if (reversed) drive = -drive;
            kinetic = KineticDynamics.advanceDetailed(kinetic,
                    drive,
                    0.0,
                    MediumWaterWheelBlockEntity.INERTIA,
                    MediumWaterWheelBlockEntity.WET_DRAG,
                    MAX_DEMO_RPM * Math.PI / 30.0,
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
    public int targetRpm() { return targetRpm; }
    public int inputCapacity() { return WATER_INPUT.capacity(); }
    public boolean reversed() { return reversed; }
    public float stepProgress() { return (float) Math.clamp(stepElapsed / STEP_SECONDS, 0.0, 1.0); }
    public double angleRadians() { return kinetic.angleRadians(); }
    public double rpm() { return KineticDynamics.toRpm(kinetic.angularVelocityRadiansPerSecond()); }
    public float cameraYawDegrees() { return (float) -Math.toDegrees(CAMERA_THETA[step]); }
    public float cameraPitchDegrees() { return (float) (90.0 - Math.toDegrees(CAMERA_PHI[step])); }
    public float cameraZoom() { return (float) (12.6 / CAMERA_RADIUS[step]); }
    public String titleKey() {
        return "gui.quantumindustries.codex.tutorial.pilot." + step + ".title";
    }
    public String bodyKey() {
        return "gui.quantumindustries.codex.tutorial.pilot." + step + ".body";
    }
}
