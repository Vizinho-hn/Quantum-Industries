"""Check the rendered cable reaches exactly its connected block faces."""
import itertools
import json
from pathlib import Path
import unittest

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/quantumindustries"
DIRECTIONS = ("north", "east", "south", "west", "up", "down")


def model_elements(model):
    data = json.loads((ASSETS / "models" / (model.split(":")[1] + ".json")).read_text())
    return data.get("elements") or model_elements(data["parent"])


def rotate(point, x, y):
    a, b, c = (v - 8 for v in point)
    for _ in range(x // 90):
        b, c = c, -b
    for _ in range(y // 90):
        a, c = -c, a
    return a + 8, b + 8, c + 8


def shown(when, state):
    """Resolve a multipart condition, including the OR lists that tell a straight run from a bend."""
    if "OR" in when:
        return any(shown(option, state) for option in when["OR"])
    return all(state[side] in value.split("|") for side, value in when.items())


class CableConnections(unittest.TestCase):
    CABLES = ("copper_busbar", "insulated_conduit", "high_voltage_cable")
    LIQUID = ("false", "true", "reduced")
    PIPES = {"fluid_pipe": LIQUID, "glass_pipe": LIQUID, "refractory_pipe": LIQUID, "closed_refractory_pipe": LIQUID,
             "gas_pipe": LIQUID[:2], "pneumatic_tube": LIQUID[:2]}

    def parts(self, cable, lit="false"):
        data = json.loads((ASSETS / "blockstates" / f"{cable}.json").read_text())
        for mask in itertools.product((False, True), repeat=6):
            state = dict(zip(DIRECTIONS, (str(v).lower() for v in mask)), lit=lit)
            yield mask, [p["apply"] for p in data["multipart"] if shown(p.get("when", {}), state)]

    def test_every_connection_mask_draws_one_middle(self):
        for cable in self.CABLES:
            for mask, parts in self.parts(cable):
                middles = [p["model"] for p in parts if p["model"].endswith(("_core", "_joint"))]
                north, east, south, west, up, down = mask
                straight = sum(mask) == 2 and (north and south or east and west or up and down)
                with self.subTest(cable=cable, connections=mask):
                    self.assertEqual(len(middles), 1)
                    self.assertEqual(middles[0].endswith("_core"), bool(straight))

    def test_energy_shows_only_when_lit_and_stays_inside_the_frame(self):
        for cable in self.CABLES:
            for (mask, dark), (_, lit) in zip(self.parts(cable), self.parts(cable, "true")):
                energy = [p for p in lit if "_energy_" in p["model"]]
                with self.subTest(cable=cable, connections=mask):
                    self.assertFalse(any("_energy_" in p["model"] for p in dark))
                    self.assertEqual(len(energy), 1 + sum(mask))
                    self.assertEqual([p for p in lit if p not in energy], dark)
            glow = model_elements(f"quantumindustries:block/{cable}_energy_core")[0]
            rails = model_elements(f"quantumindustries:block/{cable}_joint")
            self.assertGreater(min(glow["from"]), min(min(e["from"]) for e in rails))
            self.assertLess(max(glow["to"]), max(max(e["to"]) for e in rails))
            self.assertEqual(glow["light_emission"], 15)

    def test_all_connection_masks_reach_only_connected_faces(self):
        for cable in self.CABLES:
            for mask, parts in itertools.chain(self.parts(cable), self.parts(cable, "true")):
                points = [rotate(p, part.get("x", 0), part.get("y", 0))
                          for part in parts for e in model_elements(part["model"])
                          for p in itertools.product(*zip(e["from"], e["to"]))]
                bounds = [(min(p[i] for p in points), max(p[i] for p in points)) for i in range(3)]
                reaches = (bounds[2][0] == 0, bounds[0][1] == 16,
                           bounds[2][1] == 16, bounds[0][0] == 0,
                           bounds[1][1] == 16, bounds[1][0] == 0)
                with self.subTest(cable=cable, connections=mask):
                    self.assertEqual(reaches, mask)

    def test_every_pipe_shape_is_closed_and_reaches_only_its_open_sides(self):
        for pipe, ends in self.PIPES.items():
            data = json.loads((ASSETS / "blockstates" / f"{pipe}.json").read_text())["multipart"]
            for shape in itertools.product(*(ends if side not in ("up", "down") else ("false", "true") for side in DIRECTIONS)):
                state = dict(zip(DIRECTIONS, shape))
                parts = [p["apply"] for p in data if shown(p.get("when", {}), state)]
                names = [p["model"].rsplit("/", 1)[1].removeprefix(pipe + "_") for p in parts]
                opened = [side for side in DIRECTIONS if state[side] != "false"]
                straight = len(opened) == 2 and set(opened) in ({"north", "south"}, {"east", "west"}, {"up", "down"})
                points = [rotate(p, part.get("x", 0), part.get("y", 0)) for part in parts for e in model_elements(part["model"])
                          for p in itertools.product(*zip(e["from"], e["to"]))]
                low, high = ([f(p[i] for p in points) for i in range(3)] for f in (min, max))
                reached = [side for side, hit in zip(DIRECTIONS, (low[2] == 0, high[0] == 16, high[2] == 16, low[0] == 0, high[1] == 16, low[1] == 0)) if hit]
                with self.subTest(pipe=pipe, state=state):
                    self.assertEqual((names.count("core"), names.count("joint")), (1, 0) if straight else (0, 1))
                    self.assertEqual(names.count("side") + names.count("reducer"), len(opened))
                    self.assertEqual(names.count("reducer"), shape.count("reduced"))
                    self.assertEqual(reached, opened)
                    if "pane_side" in {p["apply"]["model"].rsplit("/", 1)[1].removeprefix(pipe + "_") for p in data}:
                        self.assertEqual(names.count("pane_cap"), 0 if straight else 6 - len(opened))

    def test_no_two_visible_faces_share_a_plane(self):
        """Two outward faces on one plane would flicker, in any of the 64 shapes."""
        for cable in (*self.CABLES, *self.PIPES):
            for mask, parts in itertools.chain(self.parts(cable), self.parts(cable, "true")):
                boxes = []
                for part in parts:
                    for e in model_elements(part["model"]):
                        a, b = (rotate(e[k], part.get("x", 0), part.get("y", 0)) for k in ("from", "to"))
                        boxes.append((e["name"], [min(v) for v in zip(a, b)], [max(v) for v in zip(a, b)]))
                for (one, a, b), (two, c, d) in itertools.combinations(boxes, 2):
                    for axis, end in itertools.product(range(3), (0, 1)):
                        plane = (a, b)[end][axis]
                        if plane != (c, d)[end][axis]:
                            continue
                        i, j = (axis + 1) % 3, (axis + 2) % 3
                        low = [max(a[k], c[k]) for k in (i, j)]
                        high = [min(b[k], d[k]) for k in (i, j)]
                        if any(p >= q for p, q in zip(low, high)):
                            continue
                        # Faces at the border of the block meet the neighbour, and buried ones are never seen.
                        buried = plane in (0, 16) or any(
                            f[axis] < plane < g[axis] and all(f[k] <= p and q <= g[k] for k, p, q in zip((i, j), low, high))
                            for _, f, g in boxes) or any(
                            (f, g)[1 - end][axis] == plane and all(f[k] <= p and q <= g[k] for k, p, q in zip((i, j), low, high))
                            for _, f, g in boxes)
                        self.assertTrue(buried, (cable, mask, one, two, "xyz"[axis], plane))


if __name__ == "__main__":
    unittest.main()
