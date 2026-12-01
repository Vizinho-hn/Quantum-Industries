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
        self.assertIn("STEP_COUNT = 5", runtime)
        self.assertIn("mechanicalPilot.close()", screen)
        for forbidden in (
            "ServerLevel",
            "BlockEntity",
            "SimpleContainer",
            "setChanged",
            "FakePlayer",
            "PacketDistributor",
        ):
            self.assertNotIn(forbidden, runtime)

    def test_pilot_uses_existing_qks_models(self):
        renderer = (CLIENT_CODEX / "CodexMachinePreviewRenderer.java").read_text(encoding="utf-8")
        self.assertIn('get("primitive_water_wheel")', renderer)
        self.assertIn('get("mechanical_shaft_block")', renderer)
        self.assertIn('get("mechanical_sawmill")', renderer)
        self.assertIn("QksModelCache", renderer)
        self.assertIn("renderMechanicalPilot", renderer)
        self.assertIn("Blocks.BLUE_CONCRETE", renderer)
        self.assertIn("pilotPlatform()", renderer)
        self.assertIn("collectPlacedQksBounds(shaft, 0.0f, 0.0f, 1.0f", renderer)
        self.assertIn("collectPlacedQksBounds(sawmill, 0.0f, 0.0f, 2.0f", renderer)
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
            "gui.quantumindustries.codex.tutorial.scene_order",
            "gui.quantumindustries.codex.tutorial.camera_hint",
            "gui.quantumindustries.codex.tutorial.pilot.0.title",
            "gui.quantumindustries.codex.tutorial.pilot.4.body",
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
            "drawMechanicalSimulation(g, current, mouseX, mouseY)",
            "handleMechanicalTutorialClick(event)",
            "public void onClose()",
        ):
            self.assertIn(marker, screen)

    def test_tutorial_uses_full_screen_canvas_and_isolated_scene_geometry(self):
        screen = SCREEN.read_text(encoding="utf-8")
        renderer = (CLIENT_CODEX / "CodexMachinePreviewRenderer.java").read_text(encoding="utf-8")
        self.assertIn("int sx0 = pilot ? 0 :", screen)
        self.assertIn("int sx1 = pilot ? width :", screen)
        self.assertIn("drawPerspectiveLine", screen)
        self.assertIn("renderBlockStates(mc, pilotPlatform(), pose, false)", renderer)
        code = re.sub(r"/\*.*?\*/|//[^\n]*", "", renderer, flags=re.S)
        self.assertNotRegex(code, r"\bBlockEntity\b")
        for forbidden in ("ServerLevel", "ClientLevel", "setBlock("):
            self.assertNotIn(forbidden, renderer)


if __name__ == "__main__":
    unittest.main()
