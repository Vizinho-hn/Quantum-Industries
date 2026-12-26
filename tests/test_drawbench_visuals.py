"""Keep the editable Blockbench source, Minecraft model and running variant in sync."""
import base64
import itertools
import json
import struct
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class DrawbenchVisuals(unittest.TestCase):
    folder = "mechanical"
    name = "wire_drawing_bench"
    moving = {"feed", "takeup"}
    side = 64

    def setUp(self):
        self.block = "quantumindustries:block/" + self.name
        self.frame = read(ASSETS / f"models/block/{self.name}.json")
        self.model = read(ASSETS / f"models/item/{self.name}.json") if self.moving else self.frame
        self.source = read(ROOT / f"design/{self.folder}/{self.name}.bbmodel")

    def test_source_matches_game(self):
        self.assertEqual(self.source["meta"]["model_format"], "java_block")
        side = self.source["resolution"]["width"]
        self.assertEqual(side, self.side)
        self.assertEqual(self.source["resolution"]["height"], side)
        self.assertEqual(self.model["textures"]["atlas"], self.block)
        texture = self.source["textures"][0]
        self.assertEqual(texture["name"], self.name + ".png")
        self.assertEqual(base64.b64decode(texture["source"].split(",")[1]),
                         (ASSETS / f"textures/block/{self.name}.png").read_bytes())
        grouped = [child for group in self.source["outliner"] for child in group["children"]]
        self.assertCountEqual(grouped, [e["uuid"] for e in self.source["elements"]])
        names = {g["uuid"]: g["name"] for g in self.source["groups"]}
        glass = {child for g in self.source["outliner"] if names[g["uuid"]] == "glass" for child in g["children"]}
        for src, box in zip(self.source["elements"], self.model["elements"], strict=True):
            for key in ("name", "from", "to"):
                self.assertEqual(src[key], box[key])
            for direction, face in box["faces"].items():
                original = src["faces"][direction]
                self.assertEqual(face["texture"], "#glass" if src["uuid"] in glass else "#atlas")
                self.assertEqual(original["texture"], 0)
                self.assertEqual(face.get("rotation", 0), original.get("rotation", 0))
                self.assertEqual([n * side / 16 for n in face["uv"]], original["uv"])
                self.assertTrue(all(0 <= n <= 16 for n in face["uv"]))

    def test_parts_are_drawn_once(self):
        names = {g["uuid"]: g["name"] for g in self.source["groups"]}
        moving = {key for g in self.source["outliner"] if names[g["uuid"]] in self.moving
                  for key in g["children"]}
        fixed = [b for a, b in zip(self.source["elements"], self.model["elements"], strict=True)
                 if a["uuid"] not in moving]
        self.assertEqual(self.frame["elements"], fixed)
        if self.moving:
            geo = read(ASSETS / f"geckolib/models/block/{self.name}.geo.json")
            bones = geo["minecraft:geometry"][0]["bones"]
            self.assertEqual({bone["name"] for bone in bones}, self.moving)
            self.assertEqual(sum(len(bone["cubes"]) for bone in bones), len(moving))

    def test_geometry(self):
        boxes = self.model["elements"]
        for box in boxes:
            for start, end in zip(box["from"], box["to"]):
                self.assertTrue(0 <= start < end <= 16 and end - start >= .5 - 1e-6, box["name"])
        for a, b in itertools.combinations(boxes, 2):
            if all(min(a["to"][i], b["to"][i]) - max(a["from"][i], b["from"][i]) > 1e-6
                   for i in range(3)):
                for key in ("from", "to"):
                    self.assertFalse(any(x == y for x, y in zip(a[key], b[key])), (a["name"], b["name"]))

    def test_lit_variant_uses_animated_texture(self):
        variants = read(ASSETS / f"blockstates/{self.name}.json")["variants"]
        for i, facing in enumerate(("north", "east", "south", "west")):
            for lit in ("false", "true"):
                state = variants[f"facing={facing},lit={lit}"]
                self.assertEqual(state["model"], self.block + ("_lit" if lit == "true" else ""))
                self.assertEqual(state.get("y", 0), i * 90)
        expected = self.block.replace(":block/", ":item/") if self.moving else self.block
        self.assertEqual(read(ASSETS / f"items/{self.name}.json")["model"]["model"], expected)
        self.assertEqual(self.frame["textures"]["atlas"], self.block)
        active = read(ASSETS / f"models/block/{self.name}_lit.json")
        self.assertEqual(active["parent"], self.block)
        self.assertNotIn("elements", active)
        self.assertEqual(active["textures"]["atlas"], self.block + "_running")
        png = ASSETS / f"textures/block/{self.name}_running.png"
        side = self.source["resolution"]["width"]
        self.assertEqual(struct.unpack(">II", png.read_bytes()[16:24]), (side, side * 8))
        self.assertEqual(read(Path(str(png) + ".mcmeta"))["animation"]["frametime"], 2)
        self.assertFalse((ASSETS / f"textures/block/{self.name}.png.mcmeta").exists())


class FurnaceVisuals(DrawbenchVisuals):
    name = "electric_furnace"
    moving = {"fan"}

    def named(self, prefix):
        return [b for b in self.model["elements"] if b["name"].startswith(prefix)]

    def test_silhouette_is_not_a_cube(self):
        shell = [p for p in itertools.product([n + .5 for n in range(16)], repeat=3) if {0, 15} & set(map(int, p))]
        filled = sum(any(all(b["from"][i] < p[i] < b["to"][i] for i in range(3)) for b in self.model["elements"])
                     for p in shell)
        self.assertLess(filled / len(shell), .55)

    def test_cable_touches_the_closed_sides(self):
        for axis, end in ((0, 0), (0, 16), (1, 0), (1, 16), (2, 16)):
            others = [i for i in range(3) if i != axis]
            touching = [b for b in self.model["elements"] if (b["to"] if end else b["from"])[axis] == end]
            for edge in itertools.product((5.5, 10.5), repeat=2):
                self.assertTrue(any(all(b["from"][i] <= n <= b["to"][i] for i, n in zip(others, edge))
                                    for b in touching), (axis, end, edge))

    def test_every_side_shows_its_copper_contact(self):
        """The machine takes cables on all six sides, so no side may look closed."""
        fronts = {(0, 0): "port_west", (0, 16): "port_east", (1, 0): "port_floor", (1, 16): "contact_top",
                  (2, 0): "contact_front", (2, 16): "port_back"}
        for (axis, end), prefix in fronts.items():
            boxes = self.named(prefix)
            self.assertTrue(boxes, prefix)
            for box in boxes:
                self.assertEqual((box["to"] if end else box["from"])[axis], end, box["name"])
            # The flange of the cable covers 5.25 to 10.75 and must rest on every corner of the contact.
            others = [i for i in range(3) if i != axis]
            for edge in itertools.product((5.4, 10.6), repeat=2):
                self.assertTrue(any(all(b["from"][i] < n < b["to"][i] for i, n in zip(others, edge)) for b in boxes), (prefix, edge))

    def test_firebrick_stays_inside(self):
        lining = self.named("lining")
        self.assertEqual(len(lining), 5)
        for box in lining:
            for axis, low, high in ((0, 3, 13), (1, 3, 14), (2, 2, 13)):
                self.assertTrue(low <= box["from"][axis] and box["to"][axis] <= high, box["name"])

    def test_coils_are_seen_through_the_window(self):
        pane, = self.named("window")
        self.assertEqual(len(self.named("coil")), 3)
        for coil in self.named("coil"):
            self.assertGreater(coil["from"][2], pane["to"][2])
            self.assertTrue(pane["from"][1] < coil["from"][1] and coil["to"][1] < pane["to"][1], coil["name"])


class SmelterVisuals(DrawbenchVisuals):
    name = "electric_alloy_smelter"
    moving = {"agitator"}


class SawmillVisuals(DrawbenchVisuals):
    folder = "models"
    name = "electric_sawmill"
    moving = {"rotor", "carriage"}
