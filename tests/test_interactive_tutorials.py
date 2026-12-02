import json
import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
CLIENT_CODEX = ROOT / "src/client/java/br/com/quantumindustries/client/codex"
SCREEN = ROOT / "src/client/java/br/com/quantumindustries/client/QuantumGuidebookScreen.java"


class InteractiveTutorialContracts(unittest.TestCase):
    def test_pilot_runtime_is_client_only_and_isolated(self):
        runtime = (CLIENT_CODEX / "CodexTutorialRuntime.java").read_text(encoding="utf-8")
        screen = SCREEN.read_text(encoding="utf-8")

        self.assertIn("KineticDynamics", runtime)
        self.assertIn("HydraulicTorque.evaluateRim", runtime)
        self.assertIn("MediumWaterWheelBlockEntity.INERTIA", runtime)
        self.assertIn("MediumWaterWheelBlockEntity.WET_DRAG", runtime)
        self.assertIn("STEP_COUNT = 4", runtime)
        self.assertIn("mechanicalPilot.close()", screen)
        for forbidden in (
            "ServerLevel",
            "SimpleContainer",
            "setChanged",
            "FakePlayer",
            "PacketDistributor",
            "new MediumWaterWheelBlockEntity(",
        ):
            self.assertNotIn(forbidden, runtime)

    def test_pilot_uses_existing_qks_models(self):
        renderer = (CLIENT_CODEX / "CodexMachinePreviewRenderer.java").read_text(encoding="utf-8")
        runtime = (CLIENT_CODEX / "CodexTutorialRuntime.java").read_text(encoding="utf-8")
        self.assertIn('get("medium_water_wheel")', renderer)
        self.assertIn('get("mechanical_shaft_block")', renderer)
        self.assertIn("QksModelCache", renderer)
        self.assertIn("renderMechanicalPilot", renderer)
        self.assertIn("tutorialReversed", renderer)
        self.assertIn("getFluidStateModelSet()", renderer)
        self.assertIn("PILOT_MODEL_YAW", renderer)
        self.assertIn("PILOT_SUPPORTS", renderer)
        self.assertIn("for (int segment = 0; segment < 5; segment++)", renderer)
        self.assertIn("Direction.Axis.X", runtime)
        self.assertIn("tutorialStepProgress", renderer)
        code = re.sub(r"/\*.*?\*/|//[^\n]*", "", renderer, flags=re.S)
        self.assertNotRegex(code, r"\bBlockEntity\b")
        for forbidden in ("ServerLevel", "ClientLevel", "setBlock("):
            self.assertNotIn(forbidden, renderer)

    def test_pilot_has_pt_br_and_en_us_strings(self):
        keys = [
            "gui.quantumindustries.codex.tutorial.play",
            "gui.quantumindustries.codex.tutorial.pause",
            "gui.quantumindustries.codex.tutorial.back",
            "gui.quantumindustries.codex.tutorial.isolated",
            "gui.quantumindustries.codex.tutorial.step_counter",
            "gui.quantumindustries.codex.tutorial.demo_rpm",
            "gui.quantumindustries.codex.tutorial.input_um",
            "gui.quantumindustries.codex.tutorial.target_rpm",
            "gui.quantumindustries.codex.tutorial.direction.forward",
            "gui.quantumindustries.codex.tutorial.direction.reverse",
            "gui.quantumindustries.codex.tutorial.reverse",
            "gui.quantumindustries.codex.tutorial.reset_camera",
            "gui.quantumindustries.codex.tutorial.camera_hint",
            "gui.quantumindustries.codex.tutorial.telemetry",
            "gui.quantumindustries.codex.tutorial.pilot.0.title",
            "gui.quantumindustries.codex.tutorial.pilot.3.body",
        ]
        for locale in ("pt_br.json", "en_us.json"):
            lang = json.loads((ASSETS / "lang" / locale).read_text(encoding="utf-8"))
            for key in keys:
                self.assertIn(key, lang, (locale, key))

    def test_codex_exposes_pilot_controls(self):
        screen = SCREEN.read_text(encoding="utf-8")
        for marker in (
            "mechanicalPilot.togglePlaying()",
            "mechanicalPilot.previous()",
            "mechanicalPilot.next()",
            "mechanicalPilot.restart()",
            "mechanicalPilot.goToStep(step)",
            "mechanicalPilot.setTargetRpm",
            "mechanicalPilot.toggleDirection()",
            "drawMechanicalSimulationBackground(g)",
            "drawMechanicalSimulationOverlay(g, current, mouseX, mouseY)",
            "handleMechanicalTutorialClick(event)",
            "public void onClose()",
        ):
            self.assertIn(marker, screen)
        background = screen.index("drawMechanicalSimulationBackground(g);")
        scene = screen.index("submit3dPreview(g, current);", background)
        overlay = screen.index("drawMechanicalSimulationOverlay(g, current, mouseX, mouseY);", scene)
        self.assertLess(background, scene)
        self.assertLess(scene, overlay)

    def test_tutorial_uses_full_screen_canvas_and_isolated_scene_geometry(self):
        screen = SCREEN.read_text(encoding="utf-8")
        renderer = (CLIENT_CODEX / "CodexMachinePreviewRenderer.java").read_text(encoding="utf-8")
        self.assertIn("int sx0 = pilot ? 0 :", screen)
        self.assertIn("int sx1 = pilot ? width :", screen)
        self.assertIn("TUTORIAL_HORIZON", screen)
        self.assertTrue((ASSETS / "textures/gui/codex/tutorial_horizon.png").is_file())
        self.assertIn("renderWaterFlow(mc, pose, reversed)", renderer)
        self.assertIn("flowingMaterial()", renderer)
        self.assertIn("renderStageFloor(pose)", renderer)
        code = re.sub(r"/\*.*?\*/|//[^\n]*", "", renderer, flags=re.S)
        self.assertNotRegex(code, r"\bBlockEntity\b")
        for forbidden in ("ServerLevel", "ClientLevel", "setBlock("):
            self.assertNotIn(forbidden, renderer)


if __name__ == "__main__":
    unittest.main()
