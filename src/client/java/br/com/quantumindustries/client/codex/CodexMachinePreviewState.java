package br.com.quantumindustries.client.codex;

import br.com.quantumindustries.client.render.MachinePose;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.world.item.Item;

/** Render state for a Codex machine preview or isolated tutorial scene. */
public record CodexMachinePreviewState(
        Item item,
        float yawDeg,
        float pitchDeg,
        boolean mechanicalPilot,
        int tutorialStep,
        float tutorialAngleDegrees,
        float tutorialRpm,
        boolean tutorialReversed,
        float tutorialZoom,
        float tutorialStepProgress,
        int x0,
        int y0,
        int x1,
        int y1,
        float scale,
        ScreenRectangle scissorArea,
        ScreenRectangle bounds,
        MachinePose machinePose
) implements PictureInPictureRenderState {
    public CodexMachinePreviewState(Item item, float yawDeg, float pitchDeg, MachinePose pose,
                                    int x0, int y0, int x1, int y1, float scale, ScreenRectangle scissorArea) {
        this(item, yawDeg, pitchDeg, false, 0, 0, 0, false, 1, 1, x0, y0, x1, y1, scale,
                scissorArea, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea), pose);
    }

    public CodexMachinePreviewState(Item item, float yawDeg, float pitchDeg,
                                    int x0, int y0, int x1, int y1, float scale,
                                    ScreenRectangle scissorArea) {
        this(item, yawDeg, pitchDeg, false, 0, 0.0f, 0.0f, false,
                1.0f, 1.0f, x0, y0, x1, y1, scale, scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea), MachinePose.IDLE);
    }

    public CodexMachinePreviewState(Item item, float yawDeg, float pitchDeg,
                                    boolean mechanicalPilot, int tutorialStep,
                                    float tutorialAngleDegrees, float tutorialRpm,
                                    int x0, int y0, int x1, int y1, float scale,
                                    ScreenRectangle scissorArea) {
        this(item, yawDeg, pitchDeg, mechanicalPilot, tutorialStep,
                tutorialAngleDegrees, tutorialRpm, false, 1.0f, 1.0f,
                x0, y0, x1, y1, scale, scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea), MachinePose.IDLE);
    }

    public CodexMachinePreviewState(Item item, float yawDeg, float pitchDeg,
                                    boolean mechanicalPilot, int tutorialStep,
                                    float tutorialAngleDegrees, float tutorialRpm, float tutorialStepProgress,
                                    int x0, int y0, int x1, int y1, float scale,
                                    ScreenRectangle scissorArea) {
        this(item, yawDeg, pitchDeg, mechanicalPilot, tutorialStep,
                tutorialAngleDegrees, tutorialRpm, false, 1.0f, tutorialStepProgress,
                x0, y0, x1, y1, scale, scissorArea);
    }

    public CodexMachinePreviewState(Item item, float yawDeg, float pitchDeg,
                                    boolean mechanicalPilot, int tutorialStep,
                                    float tutorialAngleDegrees, float tutorialRpm, boolean tutorialReversed,
                                    float tutorialStepProgress, int x0, int y0, int x1, int y1, float scale,
                                    ScreenRectangle scissorArea) {
        this(item, yawDeg, pitchDeg, mechanicalPilot, tutorialStep, tutorialAngleDegrees, tutorialRpm,
                tutorialReversed, 1.0f, tutorialStepProgress, x0, y0, x1, y1, scale, scissorArea);
    }

    public CodexMachinePreviewState(Item item, float yawDeg, float pitchDeg,
                                    boolean mechanicalPilot, int tutorialStep,
                                    float tutorialAngleDegrees, float tutorialRpm, boolean tutorialReversed,
                                    float tutorialZoom, float tutorialStepProgress,
                                    int x0, int y0, int x1, int y1, float scale,
                                    ScreenRectangle scissorArea) {
        this(item, yawDeg, pitchDeg, mechanicalPilot, tutorialStep,
                tutorialAngleDegrees, tutorialRpm, tutorialReversed, tutorialZoom, tutorialStepProgress,
                x0, y0, x1, y1, scale,
                scissorArea, PictureInPictureRenderState.getBounds(
                        x0, y0, x1, y1, scissorArea), MachinePose.IDLE);
    }
}
