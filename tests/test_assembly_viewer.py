"""Keep the portable assembly viewer consistent without requiring a local Minecraft save."""
from collections import Counter
import json
from pathlib import Path
import runpy
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
EXPORT = runpy.run_path(str(ROOT / "tools/export-maquetes.py"))


class AssemblyViewerTest(unittest.TestCase):
    def test_embedded_drawings(self):
        html = EXPORT["VIEWER"].read_text(encoding="utf-8")
        rows = json.loads(html.split('<script id="plantas" type="application/json">')[1].split("</script>")[0])
        self.assertEqual(tuple(row["id"] for row in rows), EXPORT["STRUCTURES"])
        for row in rows:
            for tier, drawing in enumerate(row["versions"]):
                with self.subTest(machine=row["id"], tier=tier):
                    occupied = {(0, 0, 0), *map(tuple, drawing["air"])}
                    self.assertEqual(len(occupied), len(drawing["air"]) + 1)
                    counts = Counter()
                    for x, y, z, index, front, optional in drawing["cells"]:
                        self.assertNotIn((x, y, z), occupied)
                        self.assertIn(front, range(-1, 4))
                        self.assertIn(index, range(len(drawing["materials"])))
                        self.assertIn(optional, (0, 1))
                        occupied.add((x, y, z))
                        counts[index, optional] += 1
                    self.assertEqual([[min(a), max(a)] for a in zip(*occupied)], drawing["bounds"])
                    for index, (name, _, need, extra, stack, item) in enumerate(drawing["materials"]):
                        self.assertEqual(name, EXPORT["name"](item))
                        self.assertGreater(stack, 0)
                        self.assertEqual((need, extra), (counts[index, 0], counts[index, 1]))
                    self.assertEqual(drawing["blocks"], sum(n for (_, opt), n in counts.items() if not opt))
                    self.assertEqual(drawing["options"], sum(n for (_, opt), n in counts.items() if opt))

    def test_four_facings_keep_service_port_and_clearance_aligned(self):
        sides = ("north", "east", "south", "west")
        with tempfile.TemporaryDirectory() as temp:
            layout = Path(temp) / "test.txt"
            for i, (x, z) in enumerate(((2, -1), (1, 2), (-2, 1), (-1, -2))):
                layout.write_text(f"{sides[i]}\n{x} 1 {z} quantumindustries:material_inlet {sides[(i + 1) % 4]} 0 64\n"
                                  f"{-x} 1 {-z} minecraft:air - 0 0\n0 2 0 quantumindustries:cooling_fin - 1 64\n",
                                  encoding="utf-8")
                plan = EXPORT["version"](layout)
                self.assertEqual(plan["cells"], [[2, 1, -1, 0, 1, 0], [0, 2, 0, 1, -1, 1]])
                self.assertEqual(plan["air"], [[-2, 1, 1]])
                self.assertEqual((plan["blocks"], plan["options"]), (1, 1))
