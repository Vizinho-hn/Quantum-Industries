import json
import struct
import unittest
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/quantumindustries"
JOINTS = {
    "helmet": {"head": ((-4, -8, -4), (4, 0, 4))},
    "chestplate": {"body": ((-4, 0, -2), (4, 11, 2)), "right_arm": ((-3, -2, -2), (1, 10, 2)), "left_arm": ((-1, -2, -2), (3, 10, 2))},
    "leggings": {"body": ((-4, 9, -2), (4, 12, 2)), "right_leg": ((-2, 0, -2), (2, 11, 2)), "left_leg": ((-2, 0, -2), (2, 11, 2))},
    "boots": {"right_leg": ((-2, 8, -2), (2, 12, 2)), "left_leg": ((-2, 8, -2), (2, 12, 2))},
}


def size(path):
    return struct.unpack(">II", path.read_bytes()[16:24])


class IndustrialSuitsTest(unittest.TestCase):
    def test_boxes_textures_and_icons(self):
        for kind in ("scuba", "hazmat", "exoskeleton", "cryo"):
            with self.subTest(kind=kind):
                suit = json.loads((ASSETS / f"suits/{kind}.json").read_text(encoding="utf-8"))
                side = suit["texture_size"]
                self.assertEqual((side, side), size(ASSETS / f"textures/entity/equipment/{kind}_suit.png"))
                for box in suit["boxes"]:
                    self.assertIn(box["joint"], JOINTS[box["piece"]])
                    self.assertTrue(all(a < b for a, b in zip(box["from"], box["to"])), box)
                    self.assertEqual(6, len(box["uv"]))
                    for x, y, w, h in box["uv"]:
                        self.assertTrue(x >= 0 and y >= 0 and w > 0 and h > 0 and x + w <= side and y + h <= side, box)
                for piece in JOINTS:
                    self.assertEqual((16, 16), size(ASSETS / f"textures/item/{kind}_{piece}.png"))

    def test_each_piece_hides_the_skin_alone(self):
        for kind in ("scuba", "hazmat", "exoskeleton", "cryo"):
            boxes = json.loads((ASSETS / f"suits/{kind}.json").read_text(encoding="utf-8"))["boxes"]
            for piece, joints in JOINTS.items():
                for joint, (low, high) in joints.items():
                    with self.subTest(kind=kind, piece=piece, joint=joint):
                        mine = [b for b in boxes if b["piece"] == piece and b["joint"] == joint]
                        # Samples just inside the corners and centre of the skin box.
                        for x in (low[0] + .1, 0, high[0] - .1):
                            for y in (low[1] + .1, (low[1] + high[1]) / 2, high[1] - .1):
                                for z in (low[2] + .1, 0, high[2] - .1):
                                    self.assertTrue(any(all(b["from"][i] <= p <= b["to"][i] for i, p in enumerate((x, y, z)))
                                                        for b in mine), (x, y, z))


if __name__ == "__main__":
    unittest.main()
