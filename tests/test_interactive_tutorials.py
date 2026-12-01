import json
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

    def test_pilot_has_pt_br_and_en_us_strings(self):
        keys = [
            "gui.quantumindustries.codex.tutorial.play",
            "gui.quantumindustries.codex.tutorial.pause",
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
            "public void onClose()",
        ):
            self.assertIn(marker, screen)


if __name__ == "__main__":
    unittest.main()
