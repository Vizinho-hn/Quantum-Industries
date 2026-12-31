"""Contract between the mine's bill of materials, the workshop and its in-world mechanism."""
import itertools
import json
import math
import re
import unittest
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/quantumindustries"
DATA = RES / "data/quantumindustries"
BLOCKS = ("mining_winch", "mine_trestle", "mine_rail")
MODELS = (*BLOCKS, "mine_bridge", "mine_skip")


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def groups(name):
    project = read(ROOT / f"design/mechanical/{name}.bbmodel")
    by_id = {e["uuid"]: e for e in project["elements"]}
    names = {g["uuid"]: g["name"] for g in project["groups"]}
    return {names[g["uuid"]]: [by_id[k] for k in g["children"]] for g in project["outliner"]}


def bounds(boxes, axis):
    return min(b["from"][axis] for b in boxes), max(b["to"][axis] for b in boxes)


class MiningWinch(unittest.TestCase):
    def test_pack_and_recovery(self):
        axe = read(RES / "data/minecraft/tags/block/mineable/axe.json")["values"]
        for name in BLOCKS:
            key = f"quantumindustries:{name}"
            recipe = read(DATA / f"recipe/{name}.json")
            self.assertEqual(recipe["result"], {"id": key, "count": 1 if name == "mining_winch" else 4})
            self.assertEqual(set(recipe["key"]), set("".join(recipe["pattern"])) - {" "})
            self.assertIn(key, axe)
            table = read(DATA / f"loot_table/blocks/{name}.json")
            self.assertEqual([e["name"] for p in table["pools"] for e in p["entries"]], [key])
            definition = read(ASSETS / f"items/{name}.json")["model"]
            model = definition.get("fallback", definition)["model"].split(":")[1]
            self.assertTrue(read(ASSETS / f"models/{model}.json")["elements"])
            variants = read(ASSETS / f"blockstates/{name}.json")["variants"]
            if name == "mine_trestle":
                self.assertEqual(list(variants), [""])
            else:
                for i, direction in enumerate(("north", "east", "south", "west")):
                    self.assertEqual(variants[f"facing={direction}"]["y"], i * 90)
            for variant in variants.values():
                self.assertEqual(variant["model"], "quantumindustries:block/" + name)
        for part in ("mine_bridge", "mine_skip"):
            self.assertFalse((ASSETS / f"items/{part}.json").exists(), "moving parts must not grant more items")

    def test_inventory_icon_and_held_winch(self):
        definition = read(ASSETS / "items/mining_winch.json")["model"]
        gui, = definition["cases"]
        self.assertEqual(gui["when"], "gui")
        self.assertEqual(gui["model"]["model"], "quantumindustries:item/mining_winch_gui")
        self.assertEqual(definition["fallback"]["model"], "quantumindustries:item/mining_winch")
        self.assertEqual(read(ASSETS / "models/item/mining_winch_gui.json")["textures"]["layer0"],
                         "quantumindustries:item/mining_winch")
        with Image.open(ASSETS / "textures/item/mining_winch.png") as image:
            self.assertEqual(image.size, (32, 32))
            colors = {pixel for _, pixel in image.convert("RGBA").getcolors(1024)}
            self.assertEqual({c[3] for c in colors}, {0, 255})
            self.assertNotIn((0, 0, 0, 255), colors)

    def test_new_workshop_palette(self):
        text = (ROOT / "docs/ERA1_VISUAL_STYLE_GUIDE.md").read_text(encoding="utf-8")
        section = text.split("### 2.2 ", 1)[1].split("### ", 1)[0]
        palette = {v.lower() for v in re.findall(r"#([0-9a-fA-F]{6})", section)}
        self.assertGreaterEqual(len(palette), 30)
        for name in MODELS:
            with Image.open(ASSETS / f"textures/block/{name}.png") as image:
                self.assertEqual(image.size, (64, 64))
                colors = {bytes(pixel[:3]).hex() for _, pixel in image.convert("RGBA").getcolors(4096) if pixel[3]}
                self.assertFalse(colors - palette, (name, colors - palette))

    def test_shaft_and_rail_contacts(self):
        drum = groups("mining_winch")["drum"]
        for end, coord in [("from", 0), ("to", 16)]:
            shaft, = [box for box in drum if box[end][0] == coord]
            self.assertEqual(shaft["from"][1:], [6, 6])
            self.assertEqual(shaft["to"][1:], [10, 10])
        bridge = groups("mine_bridge")
        rail = groups("mine_rail")["rail"]
        self.assertEqual(bounds(rail, 1)[1], bounds(bridge["bogie"], 1)[0])
        self.assertEqual(bounds(bridge["girder"], 0), (0, 16))
        self.assertEqual(bounds(bridge["bogie"], 0), (16, 32))
        self.assertEqual(bounds(bridge["traveller"], 1)[1], bounds(bridge["girder"], 1)[0])
        self.assertEqual(bounds(bridge["traveller"], 1)[0], 1)
        skip = groups("mine_skip")
        for line in skip["lines"]:
            centre = [(i + j) / 2 for i, j in zip(line["from"], line["to"])]
            self.assertEqual(bounds([line], 1), (0, 16))
            for group, end, y in [(skip["suspension"], "to", 16), (bridge["traveller"], "from", 1)]:
                self.assertTrue(any(b[end][1] == y and b["from"][0] <= centre[0] - 16 <= b["to"][0]
                                    and b["from"][2] <= centre[2] <= b["to"][2] for b in group))

    def test_clearance_inside_one_block_bore(self):
        skip = groups("mine_skip")
        self.assertEqual(bounds(skip["cutter"], 1)[0], 0)
        for box in skip["cutter"]:
            for x, z in itertools.product(*[(box["from"][i], box["to"][i]) for i in (0, 2)]):
                self.assertLess(math.hypot(x - 8, z - 8), 8, box["name"])
        for part in ("bucket", "suspension"):
            for axis in (0, 2):
                lo, hi = bounds(skip[part], axis)
                self.assertTrue(0 < lo < hi < 16)

    def test_ground_allowlist(self):
        entries = read(DATA / "tags/block/winch_mineable.json")["values"]
        self.assertIn("#minecraft:base_stone_overworld", entries)
        self.assertIn("#minecraft:diamond_ores", entries)
        self.assertIn({"id": "#c:ores", "required": False}, entries)
        self.assertTrue({"minecraft:bedrock", "minecraft:chest", "minecraft:water", "minecraft:lava",
                         "#minecraft:mineable/pickaxe"}.isdisjoint(e for e in entries if isinstance(e, str)))
        geology = [e.split(":", 1)[1] for e in entries if isinstance(e, str) and e.startswith("#quantumindustries:")]
        self.assertGreaterEqual(len(geology), 5)
        for tag in geology:
            self.assertTrue(read(DATA / f"tags/block/{tag}.json")["values"])

    def test_localized_diagnostics(self):
        tables = [read(ASSETS / f"lang/{lang}.json") for lang in ("pt_br", "en_us")]
        text = (ROOT / "src/main/java/br/com/quantumindustries/production/MiningFrame.java").read_text(encoding="utf-8")
        faults = re.search(r"enum Fault\s*\{([^}]+)}", text)[1].lower().replace(",", " ").split()
        flags = (set(faults) - {"none"}) | {"owner", "locked", "pick", "working", "drive", "brake",
                                           "drops", "done", "unload"}
        keys = ["message.quantumindustries.mine." + f for f in flags]
        keys += ["guidebook.quantumindustries.mining_winch." + k for k in
                 ("title", "subtitle", "paragraph_0", "paragraph_1", "paragraph_2", "operation")]
        for key in keys:
            pt, en = (table[key] for table in tables)
            self.assertTrue(pt and en, key)
            self.assertCountEqual(re.findall(r"%\d+\$s", pt), re.findall(r"%\d+\$s", en), key)
