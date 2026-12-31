"""Machines drawn with tilted parts: nothing overlaps, leaves its block or hits a neighbour while it turns."""
import itertools
import json
import math
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SIDES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}
EDGES = {"west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16), "south": (2, 16)}
WIDE = ((-16, 32), (0, 16), (-16, 32))
BACK, WIRE = {"south": (2, 16)}, {"west": (0, 0)}
STEPS = 16
# Throw of the crank and length of the rods, as in ConversionMachineRenderer.
CRANK, ROD = 1.5, 4.5
# Turning groups with their axis and speed. A shaft ends on the east side of the block.
# Loose groups are drawn apart: flames, liquids, wire and modules of one slot.
# A group that tips goes from rest to an angle in degrees. Bounds are given for machines of several blocks.
MACHINES = {
    "mechanical/mining_winch": {"turn": {"drum": (0, 1)}, "shaft": "drum"},
    "mechanical/mine_trestle": {},
    "mechanical/mine_bridge": {"turn": {"sheave": (0, 1)}, "bounds": ((0, 32), (0, 16), (0, 16))},
    "mechanical/mine_skip": {"turn": {"cutter": (1, 1)}, "tip": {"bucket": (0, -62)},
                             "bounds": ((0, 32), (0, 16), (0, 16))},
    "mechanical/jaw_crusher_compact": {"turn": {"rotor": (0, 1), "roller": (0, -1)}, "shaft": "rotor"},
    "mechanical/wire_drawing_bench": {"turn": dict.fromkeys(("feed", "feed_coil", "takeup", "takeup_coil"), (2, 1)),
                                      "loose": {"wire"}, "ports": EDGES},
    "thermal_generator": {"loose": {"fire"}, "ports": EDGES},
    "mechanical/combustion_generator": {"turn": {"pulley": (2, 1)}, "loose": {"lava"}, "ports": EDGES},
    "industrial/thermoelectric_generator": {"loose": {"copper", "aluminum", "cooler"}, "ports": BACK},
    "industrial/steam_boiler": {"loose": {"water", "embers"}, "ports": BACK},
    "industrial/steam_boiler_head": {},
    "models/voltaic_pile": {},
    "industrial/lead_acid_accumulator": {"loose": {"level"}},
    "industrial/steam_engine": {"turn": {"crankshaft": (0, 1)}, "rods": {"link_left": 0, "link_right": math.pi},
                                "shaft": "crankshaft", "ports": BACK},
    "industrial/steam_engine_head": {"turn": {"governor": (1, 1)}},
    "industrial/electric_motor": {"turn": {"rotor": (0, 1)}, "shaft": "rotor", "ports": WIRE},
    "industrial/electromagnetic_generator": {"turn": {"rotor": (0, 1)}, "shaft": "rotor", "ports": WIRE},
    "industrial/load_relay": {"loose": {"alarm"}, "tip": {"bridge": (0, 11)}},
    "industrial/industrial_circuit_switch": {},
    "industrial/industrial_circuit_switch_closed": {},
    "industrial/penstock": {},
    "industrial/penstock_side": {},
    "industrial/penstock_core": {},
    "industrial/filling_pump_tall": {"bounds": ((0, 16), (0, 32), (0, 16))},
    "industrial/hydro_turbine_large": {"turn": {"runner": (1, 1)}, "bounds": WIDE},
    "industrial/hydro_generator_large": {"turn": {"rotor": (1, 1)}, "bounds": WIDE},
}


def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def spin(vector, axis, angle):
    i, j = (axis + 1) % 3, (axis + 2) % 3
    out = list(vector)
    out[i] = vector[i] * math.cos(angle) - vector[j] * math.sin(angle)
    out[j] = vector[i] * math.sin(angle) + vector[j] * math.cos(angle)
    return out


class Part:
    """An oriented box: centre, half sizes and its three directions."""

    def __init__(self, name, group, centre, half, axes, tilted):
        self.name, self.group, self.centre, self.half, self.axes, self.tilted = name, group, centre, half, axes, tilted
        self.radius = math.hypot(*half)

    @classmethod
    def read(cls, element, group):
        low, high = element["from"], element["to"]
        centre = [(a + b) / 2 for a, b in zip(low, high)]
        axes = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        angles = element.get("rotation") or [0, 0, 0]
        part = cls(element["name"], group, centre, [(b - a) / 2 for a, b in zip(low, high)], axes, any(angles))
        for axis, angle in enumerate(angles):
            if angle:
                part = part.turned(element["origin"], axis, math.radians(angle))
        return part

    def turned(self, pivot, axis, angle):
        centre = [p + q for p, q in zip(pivot, spin([c - p for c, p in zip(self.centre, pivot)], axis, angle))]
        return Part(self.name, self.group, centre, self.half, [spin(a, axis, angle) for a in self.axes], self.tilted)

    def reach(self, direction):
        return sum(h * abs(dot(a, direction)) for h, a in zip(self.half, self.axes))

    def hits(self, other, margin):
        between = [b - a for a, b in zip(self.centre, other.centre)]
        if math.hypot(*between) >= self.radius + other.radius:
            return False
        ways = self.axes + other.axes
        for a, b in itertools.product(self.axes, other.axes):
            way = cross(a, b)
            size = math.hypot(*way)
            if size > 1e-6:
                ways = ways + [[n / size for n in way]]
        return all(abs(dot(between, way)) < self.reach(way) + other.reach(way) - margin for way in ways)


def swing(part, pivot, angle):
    """The foot goes around with the crank and the head stays above the shaft."""
    y, z = CRANK * math.cos(angle), CRANK * math.sin(angle)
    tilted = part.turned(pivot, 0, -math.asin(z / ROD))
    tilted.centre = [c + d for c, d in zip(tilted.centre, (0, 8 + y - pivot[1], 8 + z - pivot[2]))]
    return tilted


def load(path):
    model = json.loads((ROOT / "design" / (path + ".bbmodel")).read_text(encoding="utf-8"))
    groups = {g["uuid"]: g for g in model["groups"]}
    owner = {child: groups[row["uuid"]]["name"] for row in model["outliner"] for child in row["children"]}
    return model, owner, {g["name"]: g["origin"] for g in model["groups"]}


class TiltedMachines(unittest.TestCase):
    def test_pixels_and_tilt(self):
        for path in MACHINES:
            model, _, _ = load(path)
            self.assertIn(model["resolution"], [{"width": n, "height": n} for n in (64, 128)])
            for box in model["elements"]:
                size = [b - a for a, b in zip(box["from"], box["to"])]
                self.assertGreaterEqual(min(size), .5, (path, box["name"]))
                self.assertLessEqual(sum(bool(n) for n in box.get("rotation") or ()), 1, (path, box["name"]))
                for side, (i, j) in SIDES.items():
                    u, v, U, V = box["faces"][side]["uv"]
                    # A large machine has parts of a quarter of a unit, which round to the next pixel.
                    slack = .75 if "bounds" in MACHINES[path] else 0
                    for drawn, wanted in ((abs(U - u), 2 * size[i]), (abs(V - v), 2 * size[j])):
                        self.assertLessEqual(abs(drawn - wanted), slack, (path, box["name"], side))

    def test_working_parts_have_room(self):
        for path, rules in MACHINES.items():
            with self.subTest(path=path):
                model, owner, pivots = load(path)
                turn, loose, rods = rules.get("turn", {}), rules.get("loose", set()), rules.get("rods", {})
                tip = rules.get("tip", {})
                self.assertLessEqual(set(turn) | loose | set(rods) | set(tip), set(pivots))
                parts = [Part.read(e, owner[e["uuid"]]) for e in model["elements"]]
                still = [p for p in parts if p.group not in turn and p.group not in loose and p.group not in rods and p.group not in tip]
                for part in parts:
                    for axis in range(3):
                        way = [int(axis == i) for i in range(3)]
                        low, high = rules.get("bounds", ((0, 16),) * 3)[axis]
                        self.assertLessEqual(abs(part.centre[axis] - (low + high) / 2) + part.reach(way), (high - low) / 2 + .01, part.name)
                for a, b in itertools.combinations([p for p in still if not p.tilted], 2):
                    # The casings of a large machine go through each other.
                    self.assertFalse("bounds" not in rules and a.hits(b, 1e-4), (a.name, b.name))
                for step in range(STEPS):
                    angle = math.tau * step / STEPS
                    moved = [p.turned(pivots[p.group], turn[p.group][0], turn[p.group][1] * angle) for p in parts if p.group in turn]
                    moved += [swing(p, pivots[p.group], angle + rods[p.group]) for p in parts if p.group in rods]
                    moved += [p.turned(pivots[p.group], tip[p.group][0], math.radians(tip[p.group][1]) * step / (STEPS - 1)) for p in parts if p.group in tip]
                    for a in moved:
                        for b in still:
                            self.assertFalse(a.hits(b, .02), (step, a.name, b.name))
                    for a, b in itertools.combinations(moved, 2):
                        # The feet of the rods hold the pins of the crank.
                        if pivots[a.group] != pivots[b.group] and not rods:
                            self.assertFalse(a.hits(b, .02), (step, a.name, b.name))

    def test_shafts_and_ports_reach_the_neighbour(self):
        for path, rules in MACHINES.items():
            model, owner, pivots = load(path)
            boxes = [(e, owner[e["uuid"]]) for e in model["elements"]]
            if "shaft" in rules:
                self.assertEqual(pivots[rules["shaft"]], [8, 8, 8], path)
                self.assertTrue(any(g == rules["shaft"] and e["to"][0] == 16 and max(e["from"][1:]) <= 7 and min(e["to"][1:]) >= 9
                                    for e, g in boxes), path)
            for side, (axis, end) in rules.get("ports", {}).items():
                ring = [e for e, g in boxes if g in ("port_" + side, "boca_" + side) and e["name"].startswith("port_")]
                others = [i for i in range(3) if i != axis]
                for box in ring:
                    self.assertEqual((box["to"] if end else box["from"])[axis], end, (path, box["name"]))
                for edge in itertools.product((5.4, 10.6), repeat=2):
                    self.assertTrue(any(all(b["from"][i] < n < b["to"][i] for i, n in zip(others, edge)) for b in ring), (path, side, edge))


if __name__ == "__main__":
    unittest.main()
