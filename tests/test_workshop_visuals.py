"""Check the exported resources and sweep the working parts in Blockbench coordinates."""
import itertools
import json
import math
import re
import runpy
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EXPORTER = runpy.run_path(str(ROOT / "tools/export-workshop.py"))
ASSETS = EXPORTER["ASSETS"]
PROJECTS = EXPORTER["PROJECTS"]
AXES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}
EPS = 1e-6
ROTATIONS = {
    "steam_engine_head": (1, {"governor"}),
    "steam_boiler_head": (2, set()),
    "thermoelectric_generator": (1, {"cooler"}),
    "thermal_generator": (1, set()),
    "combustion_generator": (1, set()),
    "steam_engine": (0, {"flywheel"}),
    "steam_boiler": (2, {"needle"}),
    "electric_motor": (0, {"rotor"}),
    "electromagnetic_generator": (0, {"rotor"}),
    "electric_sawmill": (0, {"rotor"}),
    "electric_alloy_smelter": (1, {"agitator"}),
    "electric_furnace": (1, {"fan"}),
    "wire_drawing_bench": (2, {"feed", "takeup"}),
    "electromechanical_press": (1, set()),
}


def project_data(path):
    data = json.loads((ROOT / "design" / (path + ".bbmodel")).read_text(encoding="utf-8"))
    groups = {g["uuid"]: g for g in data["groups"]}
    owners = {child: groups[row["uuid"]] for row in data["outliner"] for child in row["children"]}
    return data, owners


def transform(box, owner, name, phase):
    """Represent each part by an interval along the shaft and a rotated rectangle across it."""
    axis, rotors = ROTATIONS[name]
    group = owner["name"]
    i, j = (axis + 1) % 3, (axis + 2) % 3
    low, high = box["from"], box["to"]
    center = [(a + b) / 2 for a, b in zip(low, high)]
    ext = [(b - a) / 2 for a, b in zip(low, high)]
    theta = 0
    if any(box.get("rotation", ())):
        angles = box["rotation"]
        if angles[i] or angles[j]:
            raise AssertionError("Sweep requires a common shaft axis")
        theta = math.radians(angles[axis])
        pivot = box["origin"]
        dx, dy = center[i] - pivot[i], center[j] - pivot[j]
        center[i] = pivot[i] + dx * math.cos(theta) - dy * math.sin(theta)
        center[j] = pivot[j] + dx * math.sin(theta) + dy * math.cos(theta)
    if group in rotors:
        turns = phase * {"steam_boiler": .5, "electric_sawmill": 4}.get(name, 1)
        delta = turns * math.tau
        theta += delta
        pivot = owner["origin"]
        dx, dy = center[i] - pivot[i], center[j] - pivot[j]
        center[i] = pivot[i] + dx * math.cos(delta) - dy * math.sin(delta)
        center[j] = pivot[j] + dx * math.sin(delta) + dy * math.cos(delta)
    elif group in ("crosshead", "crankpin"):
        center[1] += 1.5 * (math.cos(math.tau * phase) - 1)
        if group == "crankpin":
            center[2] += 1.5 * math.sin(math.tau * phase)
    elif group in ("high", "low"):
        center[1] += (1 if group == "low" else -1) * (1 - math.cos(phase * math.tau))
    elif group == "ram":
        center[1] -= phase * 4
    elif group == "carriage":
        center[2] += 8 * min(phase / .8, (1 - phase) / .2)
    # The maximum height covers every possible level of water and flame.
    return (center[axis], ext[axis], center[i], center[j], ext[i], ext[j], theta)


def intersects(a, b):
    """Separating axis test. A shared face is a valid contact, positive volume is not."""
    if abs(a[0] - b[0]) >= a[1] + b[1] - EPS:
        return False
    cos, sin = abs(math.cos(a[6] - b[6])), abs(math.sin(a[6] - b[6]))
    for p, q in ((a, b), (b, a)):
        dx, dy = q[2] - p[2], q[3] - p[3]
        x, y = math.cos(p[6]), math.sin(p[6])
        if abs(x * dx + y * dy) >= p[4] + cos * q[4] + sin * q[5] - EPS:
            return False
        if abs(x * dy - y * dx) >= p[5] + cos * q[5] + sin * q[4] - EPS:
            return False
    return True


class WorkshopVisuals(unittest.TestCase):
    def test_one_renderer_per_generator(self):
        sources = ROOT / "src/client/java/br/com/quantumindustries/client"
        registrations = {}
        pattern = re.compile(r"registerBlockEntityRenderer\(\s*ModBlocks\.(\w+)\.get\(\)")
        for source in sources.rglob("*.java"):
            for entity in pattern.findall(source.read_text(encoding="utf-8")):
                registrations.setdefault(entity, []).append(source.name)
        for entity in ("COMBUSTION_GENERATOR_ENTITY", "THERMOELECTRIC_GENERATOR_ENTITY", "BIOFUEL_MACHINE_ENTITY"):
            self.assertEqual(len(registrations.get(entity, [])), 1, (entity, registrations.get(entity)))

    def test_checked_in_resources_match_export(self):
        for path, bones in PROJECTS.items():
            for resource, expected in EXPORTER["export"](path, bones):
                with self.subTest(resource=resource):
                    self.assertEqual((ASSETS / resource).read_bytes(), expected)

    def test_inventory_contains_all_idle_parts(self):
        for path, moving in PROJECTS.items():
            if not moving or path == "industrial/steam_engine_head":
                continue
            with self.subTest(path=path):
                name = Path(path).name
                source, owners = project_data(path)
                hidden = EXPORTER["ACTIVE_ONLY"].get(path, set())
                idle = [box["name"] for box in source["elements"] if owners[box["uuid"]]["name"] not in hidden]
                target = json.loads((ASSETS / f"items/{name}.json").read_text())["model"]["model"]
                self.assertTrue(target.startswith("quantumindustries:"))
                item = json.loads((ASSETS / ("models/" + target.split(":")[1] + ".json")).read_text())
                self.assertCountEqual([e["name"] for e in item["elements"]], idle)
                self.assertTrue(item["elements"])

    def test_pixel_scale(self):
        for path in PROJECTS:
            if Path(path).name not in ROTATIONS:
                continue
            with self.subTest(path=path):
                model, _ = project_data(path)
                self.assertEqual(model["resolution"], {"width": 64, "height": 64})
                for box in model["elements"]:
                    size = [b - a for a, b in zip(box["from"], box["to"])]
                    self.assertGreaterEqual(min(size), .5, box["name"])
                    for face, (i, j) in AXES.items():
                        u, v, U, V = box["faces"][face]["uv"]
                        self.assertEqual((abs(U - u), abs(V - v)), (2 * size[i], 2 * size[j]), (box["name"], face))
                        self.assertTrue(all(x == int(x) for x in (u, v, U, V)), (box["name"], face))

    def test_motion_clearance(self):
        for path, moving in PROJECTS.items():
            name = Path(path).name
            if name not in ROTATIONS:
                continue
            with self.subTest(name=name):
                data, owners = project_data(path)
                boxes = data["elements"]
                groups = [owners[b["uuid"]] for b in boxes]
                pairs = list(itertools.combinations(range(len(boxes)), 2))
                dynamic = [(i, j) for i, j in pairs if groups[i] != groups[j] and
                           any(groups[k]["name"] in moving for k in (i, j))]
                steps = 288 if name == "electric_sawmill" else 72
                for step in range(steps + 1):
                    poses = [transform(box, group, name, step / steps) for box, group in zip(boxes, groups)]
                    for index, (z, d, x, y, w, h, angle) in enumerate(poses):
                        cos, sin = abs(math.cos(angle)), abs(math.sin(angle))
                        over = max(abs(z - 8) + d, abs(x - 8) + w * cos + h * sin,
                                   abs(y - 8) + w * sin + h * cos)
                        self.assertLessEqual(over, 8 + EPS, (boxes[index]["name"], step))
                    for i, j in (dynamic if step else pairs):
                        if intersects(poses[i], poses[j]):
                            self.fail(f"{name} {step}/{steps}: {boxes[i]['name']} intersects {boxes[j]['name']}")

    def test_rotary_interface(self):
        for name in ("electric_motor", "electromagnetic_generator", "steam_engine"):
            data, owners = project_data("industrial/" + name)
            drive, = (e for e in data["elements"] if e["name"] == "drive")
            self.assertEqual(owners[drive["uuid"]]["origin"][1:], [8, 8])
            self.assertEqual(drive["from"][1:], [6, 6])
            self.assertEqual(drive["to"], [16, 10, 10])
            if name != "steam_engine":
                port, = (e for e in data["elements"] if e["name"] == "socket")
                self.assertEqual(port["from"], [0, 4, 4])
                self.assertEqual(port["to"], [1, 12, 12])
