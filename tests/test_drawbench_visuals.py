"""Keep the editable Blockbench source, Minecraft model and block states in sync."""
import base64
import itertools
import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class MachineVisuals:
    folder = "mechanical"
    moving = set()
    # Groups seen only while the machine works, so the item leaves them out.
    hidden = set()
    # Tilted parts are checked in test_tilted_machines.py.
    tilted = False
    side = 64

    def setUp(self):
        self.block = "quantumindustries:block/" + self.name
        self.frame = read(ASSETS / f"models/block/{self.name}.json")
        self.model = read(ASSETS / f"models/item/{self.name}.json") if self.moving else self.frame
        self.source = read(ROOT / f"design/{self.folder}/{self.name}.bbmodel")
        names = {g["uuid"]: g["name"] for g in self.source["groups"]}
        self.group = {child: names[g["uuid"]] for g in self.source["outliner"] for child in g["children"]}
        # The item shows a closed machine, so its ports are only in the models of the sides.
        self.parts = [e for e in self.source["elements"] if not self.group[e["uuid"]].startswith("port_") and self.group[e["uuid"]] not in self.hidden]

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
        for src, box in zip(self.parts, self.model["elements"], strict=True):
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
        fixed = [b for a, b in zip(self.parts, self.model["elements"], strict=True)
                 if a["uuid"] not in moving and not self.group[a["uuid"]].startswith("lid_")]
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
        for a, b in () if self.tilted else itertools.combinations(boxes, 2):
            if all(min(a["to"][i], b["to"][i]) - max(a["from"][i], b["from"][i]) > 1e-6
                   for i in range(3)):
                for key in ("from", "to"):
                    self.assertFalse(any(x == y for x, y in zip(a[key], b[key])), (a["name"], b["name"]))


class PortedVisuals:
    """A machine that shows the port of a side only while that side is open."""
    copper = ("port_",)
    glowing = False
    lights = ("false", "true")
    lit_texture = False
    sides = ("north", "east", "south", "west", "up", "down")
    sealed = ("north",)

    def setUp(self):
        super().setUp()
        self.ports = {side: read(ASSETS / f"models/block/{self.name}_port_{side}.json")["elements"]
                      for side in self.sides if side not in self.sealed}
        lid = ASSETS / f"models/block/{self.name}_lid_up.json"
        self.lid = read(lid)["elements"] if lid.exists() else []
        # With every side open, the ports take the place of the lid.
        self.opened = [b for b in self.model["elements"] if b not in self.lid] + sum(self.ports.values(), [])

    def named(self, prefix):
        return [b for b in self.opened if b["name"].startswith(prefix)]

    def test_a_closed_machine_shows_no_port(self):
        """A side shows its port only after the player opens it."""
        self.assertFalse([b["name"] for b in self.model["elements"] if b["name"].startswith(self.copper)])
        self.assertFalse([b["name"] for b in self.frame["elements"] if b["name"].startswith(self.copper + (("lid_",) if self.lid else ()))])

    def test_open_machine_geometry(self):
        self.model = {"elements": self.opened}
        self.test_geometry()

    def test_lit_variant_uses_animated_texture(self):
        """The block turns with its front, but an open side stays on its side of the world."""
        cases = read(ASSETS / f"blockstates/{self.name}.json")["multipart"]
        expected = self.block.replace(":block/", ":item/") if self.moving else self.block
        self.assertEqual(read(ASSETS / f"items/{self.name}.json")["model"]["model"], expected)
        compass, step = self.sides[:4], {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}

        def shown(facing, lit, opened):
            state = {"facing": facing, "lit": lit} | {side: str(side in opened).lower() for side in self.sides}
            return [c["apply"] for c in cases if all(state[k] == v for k, v in c["when"].items())]
        for turn, facing in enumerate(compass):
            for lit in self.lights:
                body = {"model": self.block + ("_lit" if self.lit_texture and lit == "true" else "")} | ({"y": turn * 90} if turn else {})
                closed = shown(facing, lit, ())
                self.assertEqual([c["model"] for c in closed], [body["model"]] + [self.block + "_lid_up"] * bool(self.lid))
                self.assertEqual(closed[0], body)
                for side in self.sides:
                    extra = [c for c in shown(facing, lit, (side,)) if "_port_" in c["model"]]
                    if side in compass and compass[(compass.index(side) - turn) % 4] in self.sealed:
                        self.assertFalse(extra, (facing, side))
                        continue
                    self.assertEqual(len(extra), 1, (facing, side))
                    port = extra[0]["model"]
                    self.assertEqual(port.endswith("_lit"), self.glowing and lit == "true")
                    drawn = port.removesuffix("_lit").rsplit("_", 1)[1]
                    if port.endswith("_lit"):
                        glow = read(ASSETS / f"models/block/{port.split('/')[1]}.json")
                        self.assertEqual((glow["parent"], glow["textures"]["atlas"]),
                                         (port.removesuffix("_lit"), self.block + "_running"))
                    self.assertEqual(extra[0].get("y", 0), turn * 90)
                    if side in compass:
                        x, z = step[drawn]
                        for _ in range(turn):
                            x, z = -z, x
                        self.assertEqual((x, z), step[side], (facing, side))
                    else:
                        self.assertEqual(drawn, side)
                    self.assertEqual(bool(self.lid) and side != "up",
                                     any("_lid_" in c["model"] for c in shown(facing, lit, (side,))))

    def test_every_side_shows_its_copper_contact(self):
        """Every side can be opened, and each open side must show where the cable goes."""
        for (axis, end), prefix in self.contacts.items():
            boxes = self.named(prefix)
            self.assertTrue(boxes, prefix)
            for box in boxes:
                self.assertEqual((box["to"] if end else box["from"])[axis], end, box["name"])
            # The flange of the cable covers 5.25 to 10.75 and must rest on every corner of the contact.
            others = [i for i in range(3) if i != axis]
            for edge in itertools.product((5.4, 10.6), repeat=2):
                self.assertTrue(any(all(b["from"][i] < n < b["to"][i] for i, n in zip(others, edge)) for b in boxes), (prefix, edge))


PORT_CONTACTS = {(0, 0): "port_west", (0, 16): "port_east", (1, 0): "port_down", (1, 16): "port_up", (2, 16): "port_south"}


class DrawbenchVisuals(PortedVisuals, MachineVisuals, unittest.TestCase):
    name = "wire_drawing_bench"
    moving = {"feed", "feed_coil", "takeup", "takeup_coil", "wire"}
    copper = ("port_", "core_", "sleeve_")
    contacts = PORT_CONTACTS
    tilted = True


class ThermalVisuals(PortedVisuals, MachineVisuals, unittest.TestCase):
    folder = "."
    name = "thermal_generator"
    moving = hidden = {"fire"}
    copper = ("port_", "core_", "sleeve_")
    contacts = PORT_CONTACTS
    tilted = True


class CombustionVisuals(PortedVisuals, MachineVisuals, unittest.TestCase):
    name = "combustion_generator"
    side = 128
    moving = {"pulley", "lava"}
    hidden = {"lava"}
    copper = ("port_", "core_", "sleeve_")
    contacts = PORT_CONTACTS
    tilted = True


class FurnaceVisuals(PortedVisuals, MachineVisuals, unittest.TestCase):
    name = "electric_furnace"
    lit_texture = True
    moving = {"fan"}
    copper = ("port_", "contact_", "bezel_", "bus_", "insulator_", "spoke_")
    contacts = {(0, 0): "port_west", (0, 16): "port_east", (1, 0): "port_floor", (1, 16): "contact_top",
                (2, 16): "port_back"}

    def test_silhouette_is_not_a_cube(self):
        shell = [p for p in itertools.product([n + .5 for n in range(16)], repeat=3) if {0, 15} & set(map(int, p))]
        filled = sum(any(all(b["from"][i] < p[i] < b["to"][i] for i in range(3)) for b in self.opened)
                     for p in shell)
        self.assertLess(filled / len(shell), .55)

    def test_cable_touches_the_closed_sides(self):
        for axis, end in ((0, 0), (0, 16), (1, 0), (1, 16), (2, 16)):
            others = [i for i in range(3) if i != axis]
            touching = [b for b in self.opened if (b["to"] if end else b["from"])[axis] == end]
            for edge in itertools.product((5.5, 10.5), repeat=2):
                self.assertTrue(any(all(b["from"][i] <= n <= b["to"][i] for i, n in zip(others, edge))
                                    for b in touching), (axis, end, edge))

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


class SmelterVisuals(PortedVisuals, MachineVisuals, unittest.TestCase):
    name = "electric_alloy_smelter"
    lit_texture = True
    moving = {"agitator"}
    glowing = True
    copper = ("port_", "core_")
    contacts = {(0, 0): "port_west", (0, 16): "port_east", (1, 0): "port_down", (1, 16): "port_up", (2, 16): "port_south"}

    def test_the_bath_is_seen_from_the_front(self):
        """The melt stays inside the machine, below the rim, and nothing closes the front."""
        bath, = self.named("bath")
        rim = min(b["to"][1] for b in self.named("crucible_") if b["name"] != "crucible_floor")
        self.assertLess(bath["to"][1], rim)
        for x, y in itertools.product((3, 8, 13), (rim + .25, 10.5, 13)):
            blocked = [b["name"] for b in self.frame["elements"] if b["from"][2] < bath["from"][2]
                       and b["from"][0] < x < b["to"][0] and b["from"][1] < y < b["to"][1] and not b["name"].startswith("coil")]
            self.assertFalse(blocked, (x, y))

    def test_the_paddle_reaches_the_bath_and_clears_the_crucible(self):
        bath, = self.named("bath")
        paddle, = self.named("paddle")
        self.assertEqual(paddle["from"][1], bath["to"][1])
        reach = max(abs(paddle[k][0] - 8) for k in ("from", "to"))
        self.assertLess(reach + 1, bath["to"][0] - 8)


class PressVisuals(PortedVisuals, MachineVisuals, unittest.TestCase):
    name = "electromechanical_press"
    moving = {"ram"}
    lights = ("false",)
    copper = ("port_", "core_", "sleeve_")
    contacts = {(0, 0): "port_west", (0, 16): "port_east", (1, 0): "port_down", (1, 16): "port_up", (2, 16): "port_south"}

    def test_the_die_stops_one_sheet_above_the_anvil(self):
        """The heights in the renderer follow the model, and a bar fits under the raised die."""
        client = ROOT / "src/client/java/br/com/quantumindustries/client/render"
        renderer = (client / "ElectromechanicalPressRenderer.java").read_text(encoding="utf-8")
        stroke = float(re.search(r"PRESS_STROKE = ([\d.]+)", (client / "ProcessAssembly.java").read_text(encoding="utf-8"))[1])
        anvil, die, bar = (float(re.search(name + r" = ([\d.]+)", renderer)[1]) for name in ("ANVIL", "DIE", "BAR"))
        self.assertEqual(self.named("anvil")[0]["to"][1], anvil)
        self.assertEqual(self.named("die")[0]["from"][1], die)
        self.assertEqual(die - stroke, anvil + .5)
        self.assertGreater(die - anvil, bar)

    def test_the_winding_is_seen_from_the_front(self):
        for coil in self.named("winding"):
            self.assertFalse([b["name"] for b in self.frame["elements"] if b["to"][2] <= coil["from"][2]
                              and all(b["from"][i] < coil["to"][i] and b["to"][i] > coil["from"][i] for i in (0, 1))], coil["name"])


class SawmillVisuals(PortedVisuals, MachineVisuals, unittest.TestCase):
    folder = "models"
    name = "electric_sawmill"
    moving = {"sash"}
    lights = ("false",)
    copper = ("port_", "core_", "sleeve_")
    contacts = {(0, 0): "port_west", (0, 16): "port_east", (1, 0): "port_down", (1, 16): "port_up", (2, 16): "port_south"}
    client = ROOT / "src/client/java/br/com/quantumindustries/client/render"

    def test_the_cut_follows_the_model(self):
        """The log lies on the rollers, and the gaps between its boards are the blades."""
        renderer = (self.client / "ElectricSawmillRenderer.java").read_text(encoding="utf-8")
        timber = (self.client / "TimberStock.java").read_text(encoding="utf-8")
        stroke = float(re.search(r"SASH_STROKE = ([\d.]+)", (self.client / "ProcessAssembly.java").read_text(encoding="utf-8"))[1])
        bed, cut, waiting, done = (float(re.search(name + r" = ([\d.]+)f?", renderer)[1]) for name in ("BED", "BLADES", "WAITING", "DONE"))
        left, width, height, length = (float(re.search(name + r" = ([\d.]+)f?", timber)[1]) for name in ("LEFT", "WIDTH", "HEIGHT", "LENGTH"))
        body = re.search(r"BOARDS = \{(.*)\};", timber)[1]
        edges = [float(n) for n in re.findall(r"[\d.]+", body)]
        blades = sorted(self.named("blade"), key=lambda b: b["from"][0])
        self.assertEqual([(b["from"][0], b["to"][0]) for b in blades], list(zip(edges[1:-1:2], edges[2::2])))
        self.assertEqual((edges[0], edges[-1]), (left, left + width))
        for blade in blades:
            self.assertEqual((blade["from"][2] + blade["to"][2]) / 2, cut)
            self.assertTrue(blade["from"][1] + stroke <= bed and blade["to"][1] >= bed + height)
        self.assertEqual(max(b["to"][1] for b in self.named("roller")), bed)
        # Nothing but the blades and their teeth stands in the way of the log.
        for lift in (0, stroke):
            for box in self.opened:
                if box["name"].startswith(("blade", "tooth")):
                    continue
                y = lift if box["name"] in self.sash() else 0
                inside = (box["from"][0] < left + width and box["to"][0] > left and box["from"][1] + y < bed + height
                          and box["to"][1] + y > bed and box["from"][2] < waiting + length and box["to"][2] > done)
                self.assertFalse(inside, (box["name"], lift))

    def sash(self):
        return {e["name"] for e in self.parts if self.group[e["uuid"]] == "sash"}

    def test_the_blades_are_seen_from_the_front(self):
        for blade in self.named("blade"):
            x = (blade["from"][0] + blade["to"][0]) / 2
            for y in (5, 6, 7, 8):
                self.assertFalse([b["name"] for b in self.frame["elements"] if b["to"][2] <= blade["from"][2]
                                  and b["from"][0] < x < b["to"][0] and b["from"][1] < y < b["to"][1]], (x, y))
