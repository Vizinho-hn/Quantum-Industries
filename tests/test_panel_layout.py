"""Places and sheets of the machine panels."""
import itertools
import re
import subprocess
import sys
import unittest
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
MENUS = ROOT / "src/main/java/br/com/quantumindustries/menu"
SHEETS = ROOT / "src/main/resources/assets/quantumindustries/textures/gui/panel"
PANELS = {"ElectricFurnaceMenu": ("blueprint", ("INPUT", "OUTPUT", "HEATER")),
          "MachineProcessingMenu": ("blueprint", ("METAL_A", "METAL_B", "OUTPUT")),
          "PressMenu": ("blueprint", ("INPUT", "OUTPUT")),
          # Each place is a square of four slots.
          "ElectricSawmillMenu": ("blueprint", ("INPUT", "OUTPUT"), 2),
          "WireDrawingMenu": ("blueprint", ("INPUT", "OUTPUT")),
          "BurnerLayout": ("blueprint", ("FUEL", "LAVA", "EMPTY")),
          "ThermoelectricMenu": ("blueprint", ("MODULE",), 2),
          "RotaryConversionMenu": ("blueprint", ()),
          "MachineProcessingMenu:CrusherLayout": ("paper", ("INPUT", "OUTPUT")),
          "SteamBoilerMenu": ("paper", ("FUEL",)),
          "SteamEngineMenu": ("paper", ())}


def layout(menu):
    menu, _, kind = menu.partition(":")
    kind = kind or ("BurnerLayout" if menu == "BurnerLayout" else "Layout")
    source = (MENUS / f"{menu}.java").read_text(encoding="utf-8")
    body = source[source.index("class " + kind):]
    return {name: int(value) for name, value in re.findall(r"([A-Z_]+) = (\d+)", body[:body.index("private " + kind)])}


def overlaps(a, b):
    return a[0] < b[0] + b[2] and b[0] < a[0] + a[2] and a[1] < b[1] + b[3] and b[1] < a[1] + a[3]


class PanelLayout(unittest.TestCase):
    def panels(self):
        for menu, (sheet, own, *square) in PANELS.items():
            c = layout(menu)
            square = range(*square or (1,))
            slots = [(c[f"{name}_X"] + 18 * i, c[f"{name}_Y"] + 18 * j) for name in own for i in square for j in square]
            slots += [(c["INVENTORY_X"] + 18 * i, c["INVENTORY_Y"] + 18 * j) for j in range(3) for i in range(9)]
            slots += [(c["INVENTORY_X"] + 18 * i, c["HOTBAR_Y"]) for i in range(9)]
            areas = {name[:-2]: (c[name], c[name[:-1] + "Y"], c[name[:-1] + "W"], c.get(name[:-1] + "H", 9))
                     for name in c if name.endswith("_X") and name[:-1] + "W" in c}
            with self.subTest(menu):
                yield sheet, c, slots, areas

    def test_panel_fits_the_smallest_screen(self):
        for _, c, _, _ in self.panels():
            self.assertLessEqual(c["WIDTH"] + 2 * c["TAB_WIDTH"], 320)
            self.assertLessEqual(c["HEIGHT"], 240)

    def test_slots_stay_inside_and_apart(self):
        for _, c, slots, _ in self.panels():
            for (ax, ay), (bx, by) in itertools.combinations(slots, 2):
                self.assertTrue(abs(ax - bx) >= 18 or abs(ay - by) >= 18)
            for x, y in slots:
                self.assertTrue(1 <= x <= c["WIDTH"] - 17 and 1 <= y <= c["HEIGHT"] - 17)

    def test_readings_do_not_cover_slots_or_each_other(self):
        for _, c, slots, areas in self.panels():
            self.assertTrue({"TITLE", "STATUS", "PROGRESS"} <= areas.keys())
            for name, area in areas.items():
                self.assertTrue(area[0] >= 4 and area[0] + area[2] <= c["WIDTH"] - 4, name)
                for x, y in slots:
                    self.assertFalse(overlaps(area, (x - 1, y - 1, 18, 18)), (name, x, y))
            for (a, first), (b, second) in itertools.combinations(areas.items(), 2):
                self.assertFalse(overlaps(first, second), (a, b))

    def test_sheet_is_pixel_art(self):
        for sheet, _, _, _ in self.panels():
            image = Image.open(SHEETS / f"{sheet}.png").convert("RGBA")
            self.assertEqual(image.size, (256, 256))
            colors = image.getcolors(65536)
            self.assertLessEqual({color[3] for _, color in colors}, {0, 255})
            self.assertLessEqual(len(colors), 48)

    def test_sheet_matches_its_program(self):
        done = subprocess.run([sys.executable, str(ROOT / "tools/draw-panels.py"), "--check"], capture_output=True, text=True)
        self.assertEqual(done.returncode, 0, done.stderr)


if __name__ == "__main__":
    unittest.main()
