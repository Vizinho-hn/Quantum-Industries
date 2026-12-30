#!/usr/bin/env python3
"""Draw the sheets of the machine panels, pixel by pixel. Needs Pillow.

python tools/draw-panels.py [--check]

The empty panel starts at (0, 0). The loose pieces sit to its right and below it, at the places read by PanelScreen.
"""
import sys
from dataclasses import dataclass
from pathlib import Path
from PIL import Image

OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/quantumindustries/textures/gui/panel"
SIZE, WIDTH, HEIGHT = 256, 180, 180



@dataclass(frozen=True)
class Look:
    """Paper and pencils of one sheet. The inventory uses a weaker pencil, so the items stay in front."""
    paper: str
    worn: str
    grid: str
    edge: str
    edge_light: str
    edge_dark: str
    well: str
    lit: str
    pencil: tuple
    faint: tuple
    red: tuple = ("cf2f36", "c1272f", "a8222b")
    orange: tuple = ("eca13a", "dd9230", "c47e28")
    lava: tuple = ("f0742a", "e0601f", "c24d18")
    water: tuple = ("4f9fdc", "4390cc", "387db4")
    steam: tuple = ("c9d6e0", "b9c8d4", "a5b6c4")


# Electric machines: white pencil on blue paper with a grid.
BLUEPRINT = Look("1c4c7a", "1b4974", "245784", "0c2440", "3f73a3", "153a5e", "183f67", "2f6699",
                 ("f3f8fc", "f3f8fc", "e3ecf4", "d0deea", "b3c8dc"), ("7fa3c6", "7fa3c6", "7195ba", "6489ae"))
# Machines of coal, water and steam: brown pencil on the paper of the research notebook.
NOTEBOOK = Look("fae5bf", "f7dfb5", "fae5bf", "2a1c12", "fff4d9", "d8b684", "e2c99c", "efc27c",
                ("3b2a1c", "3b2a1c", "46331f", "5a4329", "765c3e"), ("ab8d62", "ab8d62", "b6996e", "c1a67c"),
                water=("4a86c0", "3f79b1", "356a9e"), steam=("a9b2b8", "9aa5ad", "8b979f"))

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
FLAME = """
......#......
.....##......
.....#.#.....
....#..#..#..
...#...#.##..
...#....#.#..
..#.......#..
.#.........#.
.#....#....#.
#....#.#....#
#...#...#...#
.#..#...#..#.
..##.....##..
...#######...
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
    def __init__(self, look):
        self.look = look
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

    def art(self, x, y, rows, tones=None):
        for j, row in enumerate(rows.strip("\n").splitlines()):
            for i, mark in enumerate(row):
                if mark == "#":
                    self.draw(x + i, y + j, tones or self.look.pencil)

    def paper(self, x, y, w, h):
        """Sheet with a rounded corner, a light edge above and a dark edge below."""
        for j in range(h):
            for i in range(w):
                left, top = min(i, w - 1 - i), min(j, h - 1 - j)
                if left + top == 0:
                    continue
                if left == 0 or top == 0 or left + top == 2:
                    self.dot(x + i, y + j, self.look.edge)
                elif j == 1 or i == 1:
                    self.dot(x + i, y + j, self.look.edge_light)
                elif j == h - 2 or i == w - 2:
                    self.dot(x + i, y + j, self.look.edge_dark)
                elif (x + i) % 9 == 0 or (y + j) % 9 == 4:
                    self.dot(x + i, y + j, self.look.grid)
                else:
                    self.dot(x + i, y + j, self.look.worn if grain((x + i) // 3, (y + j) // 3, 5) % 4 == 0 else self.look.paper)

    def slot(self, x, y, size, tones):
        self.fill(x, y, size, size, self.look.well)
        self.frame(x, y, size, size, tones)


def arrow(i, j):
    """Inside of a 50 x 18 arrow: 1 on the outline, 2 inside, 0 outside."""
    def solid(a, b):
        return 0 <= a <= 38 and 5 <= b <= 12 or 38 <= a <= 38 + min(b, 17 - b) * 11 // 8 and 0 <= b <= 17
    if not solid(i, j):
        return 0
    return 2 if all(solid(i + a, j + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) else 1


def inside_flame(i, j):
    row = FLAME.strip("\n").splitlines()[j]
    return "#" in row and row.index("#") < i < row.rindex("#")


def sheet(look):
    s = Sheet(look)
    s.paper(0, 0, WIDTH, HEIGHT)
    s.frame(3, 3, WIDTH - 6, HEIGHT - 6, look.pencil)
    for row in range(4):
        for column in range(9):
            s.slot(9 + column * 18, 94 + row * 18 + (4 if row == 3 else 0), 18, look.faint)
    # Tabs. The open one has no edge on the left and joins the panel.
    for x, w in ((184, 22), (208, 25)):
        s.paper(x, 0, w, 22)
        s.frame(x + (3 if w == 22 else 0), 3, w - (6 if w == 22 else 3), 16, look.pencil)
    for j in range(1, 21):
        for i in range(208, 212):
            s.dot(i, j, look.paper)
    for i in range(208, 212):
        for j, color in ((0, look.edge), (1, look.edge_light), (20, look.edge_dark), (21, look.edge)):
            s.dot(i, j, color)
        s.draw(i, 3, look.pencil)
        s.draw(i, 18, look.pencil)
    for x, art in ((184, PLUG), (197, GEAR), (210, BOOK), (224, THERMOMETER)):
        s.art(x, 24, art)
    for x, art in ((184, IN), (194, OUT), (204, BOTH), (214, SHUT), (226, PLUS)):
        s.art(x, 42, art)
    s.slot(184, 74, 22, look.pencil)
    s.slot(208, 74, 18, look.pencil)
    s.fill(184, 98, 11, 44, look.well)
    s.frame(184, 98, 11, 44, look.pencil)
    for x, tones in ((198, look.red), (209, look.lava), (220, look.water)):
        s.hatch(x, 99, 9, 42, tones)
    # Tanks of the machines that move water and steam.
    s.fill(184, 146, 24, 44, look.well)
    s.frame(184, 146, 24, 44, look.pencil)
    s.hatch(210, 147, 22, 42, look.water)
    s.hatch(233, 147, 22, 42, look.steam)
    # Flame of the fuel, unlit and lit.
    s.art(236, 24, FLAME, look.faint)
    s.hatch(236, 42, 13, 14, look.orange, inside_flame)
    s.art(236, 42, FLAME, look.lava)
    for j in range(18):
        for i in range(50):
            part = arrow(i, j)
            if part == 1:
                s.draw(i, 184 + j, look.pencil)
            elif part == 2:
                s.dot(i, 184 + j, look.well)
    s.hatch(52, 184, 50, 18, look.orange, lambda i, j: arrow(i, j) == 2)
    for x, y, w in ((0, 206, 44), (46, 206, 44), (0, 222, 32), (46, 222, 32), (94, 206, 84), (94, 222, 84)):
        lit = x == 46 or x == 94 and y == 222
        s.fill(x, y, w, 14, look.lit if lit else look.well)
        s.frame(x, y, w, 14, look.pencil if lit else look.faint)
    s.fill(0, 238, 14, 14, look.well)
    s.frame(0, 238, 14, 14, look.faint)
    return s.image


if __name__ == "__main__":
    OUTPUT.mkdir(parents=True, exist_ok=True)
    stale = []
    for name, image in {"blueprint": sheet(BLUEPRINT), "paper": sheet(NOTEBOOK)}.items():
        path = OUTPUT / f"{name}.png"
        if "--check" not in sys.argv:
            image.save(path, optimize=True)
        elif not path.exists() or Image.open(path).convert("RGBA").tobytes() != image.tobytes():
            stale.append(name)
    if stale:
        sys.exit("Outdated panel sheets: " + ", ".join(stale))
