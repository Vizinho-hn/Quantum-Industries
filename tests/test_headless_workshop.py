"""Contratos do inspetor de pilotos. As entradas com defeito vivem em diretórios temporários."""
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
CHECK = ROOT / ".agents/skills/quantum-redesign-visual/scripts/mk.py"
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
GEAR = ASSETS / "geckolib/models/block/compact_gearbox_x.geo.json"
PRESS = ROOT / "design/mechanical/screw_press.bbmodel"
PILLOW = importlib.util.find_spec("PIL") is not None


class HeadlessWorkshopTest(unittest.TestCase):
    def inspect(self, source, *args, error=None):
        result = subprocess.run([sys.executable, CHECK, source, *args], capture_output=True, text=True)
        if error is None:
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertIn("cubos validados", result.stdout)
        else:
            self.assertEqual(result.returncode, 2, result.stderr)
            self.assertIn(error, result.stderr)

    def test_native_geometry(self):
        self.inspect(GEAR)

    def test_reject_bad_native_geometry(self):
        cube = {"origin": [0, 0, 0], "size": [2, 3, 4], "uv": [0, 0]}
        bone = {"name": "shaft", "pivot": [1, 1.5, 2], "cubes": [cube]}
        desc = {"identifier": "geometry.pilot", "texture_width": 128, "texture_height": 128}
        model = {"minecraft:geometry": [{"description": desc, "bones": [bone]}]}
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "pilot.geo.json"
            path.write_text(json.dumps(model), encoding="utf-8")
            self.inspect(path)
            for target, key, bad, message in (
                (desc, "texture_height", 64, "128×128"),
                (cube, "size", [2, 0, 1], "sem volume"),
                (cube, "uv", [126, 0], "fora do atlas"),
                (bone, "pivot", [0, 0], "três valores"),
            ):
                with self.subTest(key=key):
                    original = target[key]
                    target[key] = bad
                    path.write_text(json.dumps(model), encoding="utf-8")
                    self.inspect(path, error=message)
                    target[key] = original

    @unittest.skipUnless(PILLOW, "A leitura de PNG usa o Pillow do perfil headless")
    def test_external_sheet_must_match(self):
        folder = ASSETS / "textures/block"
        self.inspect(GEAR, "--textura", folder / "compact_gearbox.png")
        self.inspect(GEAR, "--textura", folder / "screw_press.png", error="128×128")

    @unittest.skipUnless(PILLOW, "A leitura de PNG usa o Pillow do perfil headless")
    def test_workshop_scale_and_rotation(self):
        self.inspect(PRESS)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "pilot.bbmodel"
            model = json.loads(PRESS.read_bytes())
            cube = model["elements"][0]
            for angles, error in (
                ([0, -45, 0], None), ([45, 0, 0], None),
                ([0, 46, 0], "rotação Java"), ([10, 0, -5], "rotação Java"),
            ):
                with self.subTest(angles=angles):
                    cube["rotation"] = angles
                    path.write_text(json.dumps(model), encoding="utf-8")
                    self.inspect(path, error=error)
            cube.update(rotation=[0, 0, -22.5], origin=[8, 17, 8])
            path.write_text(json.dumps(model), encoding="utf-8")
            self.inspect(path, error="pivô Java")
            cube["rotation"] = [0, 0, 0]
            cube["faces"]["up"]["uv"][0] += 1
            path.write_text(json.dumps(model), encoding="utf-8")
            self.inspect(path, error="2 pixels por unidade")
