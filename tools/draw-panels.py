#!/usr/bin/env python3
"""Draw the sheets of the machine panels, pixel by pixel. Needs Pillow.

python tools/draw-panels.py [--check]

The empty panel starts at (0, 0). The loose pieces sit to its right and below it, at the places read by PanelScreen.
"""
import sys
from pathlib import Path
from PIL import Image

OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/quantumindustries/textures/gui/panel"
SIZE, WIDTH, HEIGHT = 256, 180, 180

# Blueprint: white pencil on blue paper. The inventory uses a weaker pencil, so the items stay in front.
PAPER, PAPER_WORN, GRID = "1c4c7a", "1b4974", "245784"
EDGE, EDGE_LIGHT, EDGE_DARK, WELL = "0c2440", "3f73a3", "153a5e", "183f67"
PENCIL = ("f3f8fc", "f3f8fc", "e3ecf4", "d0deea", "b3c8dc")
FAINT = ("7fa3c6", "7fa3c6", "7195ba", "6489ae")
RED = ("cf2f36", "c1272f", "a8222b")
ORANGE = ("eca13a", "dd9230", "c47e28")

PLUG = """
...#....#...
...#....#...
...#....#...
.##########.
.#........#.
.#........#.
.#........#.
..#......#..
...######...
.....##.....
.....##.....
.....##.....
"""
GEAR = """
.....##.....
.#..####..#.
..########..
..##....##..
.##......##.
###......###
###......###
.##......##.
..##....##..
..########..
.#..####..#.
.....##.....
"""
BOOK = """
............
.####..####.
#....##....#
#.##.##.##.#
#....##....#
#.##.##.##.#
#....##....#
#.##.##.##.#
#....##....#
#.###..###.#
##...##...##
............
"""
THERMOMETER = """
...###...
..#...#..
..#...#..
..#...#..
..#.#.#..
..#.#.#..
..#.#.#..
..#.#.#..
..#.#.#..
.#..#..#.
#..###..#
#.#####.#
#.#####.#
#..###..#
.#.....#.
..#####..
"""
IN = """
....#....
....#....
....#....
.#..#..#.
..#.#.#..
...###...
....#....
.........
#########
"""
OUT = """
....#....
...###...
..#.#.#..
.#..#..#.
....#....
....#....
....#....
.........
#########
"""
BOTH = """
..#...#..
.###..#..
#.#.#.#..
..#...#..
..#...#..
..#...#..
..#.#.#.#
..#..###.
..#...#..
"""
PLUS = """
.....
.....
..#..
..#..
#####
..#..
..#..
.....
.....
"""
SHUT = """
.........
.#.....#.
..#...#..
...#.#...
....#....
...#.#...
..#...#..
.#.....#.
.........
"""


def grain(x, y, seed=0):
    """Stable noise. The same pixel always gets the same pressure of the pencil."""
    n = (x * 374761393 + y * 668265263 + seed * 1274126177) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1103515245) & 0xFFFFFFFF
    return (n ^ (n >> 16)) & 0xFFFF


class Sheet:
    def __init__(self):
        self.image = Image.new("RGBA", (SIZE, SIZE))

    def dot(self, x, y, color):
        self.image.putpixel((x, y), tuple(bytes.fromhex(color)) + (255,))

    def draw(self, x, y, tones):
        self.dot(x, y, tones[grain(x, y) % len(tones)])

    def fill(self, x, y, w, h, color):
        for j in range(h):
            for i in range(w):
                self.dot(x + i, y + j, color)

    def frame(self, x, y, w, h, tones, overshoot=False):
        for i in range(w):
            self.draw(x + i, y, tones)
            self.draw(x + i, y + h - 1, tones)
        for j in range(h):
            self.draw(x, y + j, tones)
            self.draw(x + w - 1, y + j, tones)

    def hatch(self, x, y, w, h, tones, inside=lambda i, j: True):
        """Pencil strokes at 45 degrees, close together, with a gap here and there."""
        for j in range(h):
            for i in range(w):
                stroke = (i + j) % 4
                if inside(i, j) and (stroke != 3 or grain(x + i, y + j, 7) % 5 == 0):
                    self.dot(x + i, y + j, tones[stroke % len(tones)] if grain(x + i, y + j, 3) % 6 else tones[-1])

    def art(self, x, y, rows, tones=PENCIL):
        for j, row in enumerate(rows.strip("\n").splitlines()):
            for i, mark in enumerate(row):
                if mark == "#":
                    self.draw(x + i, y + j, tones)

    def paper(self, x, y, w, h):
        """Sheet with a rounded corner, a light edge above and a dark edge below."""
        for j in range(h):
            for i in range(w):
                left, top = min(i, w - 1 - i), min(j, h - 1 - j)
                if left + top == 0:
                    continue
                if left == 0 or top == 0 or left + top == 2:
                    self.dot(x + i, y + j, EDGE)
                elif j == 1 or i == 1:
                    self.dot(x + i, y + j, EDGE_LIGHT)
                elif j == h - 2 or i == w - 2:
                    self.dot(x + i, y + j, EDGE_DARK)
                elif (x + i) % 9 == 0 or (y + j) % 9 == 4:
                    self.dot(x + i, y + j, GRID)
                else:
                    self.dot(x + i, y + j, PAPER_WORN if grain((x + i) // 3, (y + j) // 3, 5) % 4 == 0 else PAPER)

    def slot(self, x, y, size, tones):
        self.fill(x, y, size, size, WELL)
        self.frame(x, y, size, size, tones)


def arrow(i, j):
    """Inside of a 50 x 18 arrow: 1 on the outline, 2 inside, 0 outside."""
    def solid(a, b):
        return 0 <= a <= 38 and 5 <= b <= 12 or 38 <= a <= 38 + min(b, 17 - b) * 11 // 8 and 0 <= b <= 17
    if not solid(i, j):
        return 0
    return 2 if all(solid(i + a, j + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) else 1


def blueprint():
    s = Sheet()
    s.paper(0, 0, WIDTH, HEIGHT)
    s.frame(3, 3, WIDTH - 6, HEIGHT - 6, PENCIL)
    for row in range(4):
        for column in range(9):
            s.slot(9 + column * 18, 94 + row * 18 + (4 if row == 3 else 0), 18, FAINT)
    # Tabs. The open one has no edge on the left and joins the panel.
    for x, w in ((184, 22), (208, 25)):
        s.paper(x, 0, w, 22)
        s.frame(x + (3 if w == 22 else 0), 3, w - (6 if w == 22 else 3), 16, PENCIL)
    for j in range(1, 21):
        for i in range(208, 212):
            s.dot(i, j, PAPER)
    for i in range(208, 212):
        for j, color in ((0, EDGE), (1, EDGE_LIGHT), (20, EDGE_DARK), (21, EDGE)):
            s.dot(i, j, color)
        s.draw(i, 3, PENCIL)
        s.draw(i, 18, PENCIL)
    for x, art in ((184, PLUG), (197, GEAR), (210, BOOK), (224, THERMOMETER)):
        s.art(x, 24, art)
    for x, art in ((184, IN), (194, OUT), (204, BOTH), (214, SHUT), (226, PLUS)):
        s.art(x, 42, art)
    s.slot(184, 74, 22, PENCIL)
    s.slot(208, 74, 18, PENCIL)
    s.fill(184, 98, 11, 44, WELL)
    s.frame(184, 98, 11, 44, PENCIL)
    s.hatch(198, 99, 9, 42, RED)
    for j in range(18):
        for i in range(50):
            part = arrow(i, j)
            if part == 1:
                s.draw(i, 184 + j, PENCIL)
            elif part == 2:
                s.dot(i, 184 + j, WELL)
    s.hatch(52, 184, 50, 18, ORANGE, lambda i, j: arrow(i, j) == 2)
    for x, y, w in ((0, 206, 44), (46, 206, 44), (0, 222, 32), (46, 222, 32), (94, 206, 84), (94, 222, 84)):
        lit = x == 46 or x == 94 and y == 222
        s.fill(x, y, w, 14, "2f6699" if lit else WELL)
        s.frame(x, y, w, 14, PENCIL if lit else FAINT)
    return s.image


if __name__ == "__main__":
    OUTPUT.mkdir(parents=True, exist_ok=True)
    stale = []
    for name, image in {"blueprint": blueprint()}.items():
        path = OUTPUT / f"{name}.png"
        if "--check" not in sys.argv:
            image.save(path, optimize=True)
        elif not path.exists() or Image.open(path).convert("RGBA").tobytes() != image.tobytes():
            stale.append(name)
    if stale:
        sys.exit("Outdated panel sheets: " + ", ".join(stale))
