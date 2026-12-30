#!/usr/bin/env python3
"""Draw the panels and the machines that move behind their glass. Needs Pillow and NumPy.

python tools/render-machine-view.py [--check]

Each machine has 24 frames of 94 x 94, six per row, and the last frame leads back to the first.
"""
import math
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/quantumindustries/textures/gui"
SIZE, FRAMES, COLUMNS, TURN = 94, 24, 6, 2 * math.pi


def ramp(*colors, steps=12):
    stops = np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in colors], float)
    at = np.linspace(0, len(stops) - 1, steps)
    return np.stack([np.interp(at, range(len(stops)), stops[:, k]) for k in range(3)], 1).astype(int)


STEEL = ramp("141820", "2a313d", "4a5464", "7c899c", "b9c5d3")
COPPER = ramp("32170f", "6e3520", "a85d38", "d99866", "f4cdaa")
VERDIGRIS = ramp("10292a", "1f4a47", "347069", "5a9e90", "a3d6c8")
BRASS = ramp("3c2a12", "7d5a22", "b98f3c", "e6c872", "fff2c6")
WATER = ramp("10263a", "1c4c70", "2f7ba6", "6bb9d8", "d2f1f8")
PLASMA = ramp("1a1028", "482056", "96407f", "e07fae", "ffe9ec")
GLOW = ramp("0c1c33", "12406e", "1f86b8", "66d0e6", "e2fbff")
EMBER = ramp("2a1510", "6b2c14", "c2571c", "f2a641", "fff0b5")
VIOLET = ramp("1b1330", "46307a", "8a55c4", "cf98ee", "f8e9ff")
Y, X = np.mgrid[0:SIZE, 0:SIZE]
DX, DY = X - SIZE / 2 + .5, Y - SIZE / 2 + .5
R, ANGLE = np.hypot(DX, DY), np.arctan2(DY, DX)
LIT = (-DX - DY) / (R + 1e-6) / math.sqrt(2)


class Frame:
    def __init__(self):
        self.pixels = np.zeros((SIZE, SIZE, 4), "uint8")

    def paint(self, colors, value, mask):
        index = np.clip(np.round(np.broadcast_to(value, R.shape) * (len(colors) - 1)), 0, len(colors) - 1).astype(int)
        self.pixels[mask, :3] = colors[index][mask]
        self.pixels[mask, 3] = 255


def turbine(t):
    f = Frame()
    coil = ANGLE / TURN * 12
    hot = ((np.floor(coil).astype(int) - t // 4) % 6 == 0) * .22
    f.paint(COPPER, .42 + .16 * LIT + hot - np.abs(R - 41) * .034, (R >= 37.5) & (R < 44.5) & (coil % 1 > .14) & (coil % 1 < .86))
    f.paint(VERDIGRIS, .22 + .36 * (1 - ((R - 29.5) / 5) ** 2) + .20 * LIT, (R >= 24) & (R < 34.5))
    f.paint(WATER, .34 + .42 * np.clip(1 - (ANGLE * 6 / TURN + R * .03 - t / 8) % 1 * 2.4, 0, 1), (R >= 20) & (R < 26.5))
    f.paint(STEEL, .10, R < 21)
    blade = (ANGLE * 8 / TURN - R * .042 - t / 6) % 1
    f.paint(STEEL, np.maximum(.1, .92 - blade * .95 + .12 * LIT), (R < 20) & (blade < .70))
    f.paint(BRASS, .55 + .35 * LIT, R < 7.5)
    f.paint(STEEL, .35 - .2 * LIT, R < 3)
    return f.pixels


def polar(a):
    return DX * math.cos(a) + DY * math.sin(a), -DX * math.sin(a) + DY * math.cos(a)


def tokamak(t, on=True):
    f = Frame()
    f.paint(STEEL, .16 + .04 * LIT, R < 45)
    f.paint(STEEL, .45 + .2 * LIT, (R >= 43.5) & (R < 45))
    f.paint(STEEL, .06, (R >= 18) & (R < 38))
    if on:
        wave = (np.sin(ANGLE * 3 + t * TURN / 24) + np.sin(ANGLE * 5 - t * TURN / 12)) / 2
        glow = 1 - np.abs(R - 28) / (9.5 + 1.2 * wave)
        f.paint(PLASMA, glow * 1.15, glow > 0)
    for i in range(8):
        a = (i + .5) * TURN / 8
        along, across = polar(a)
        shade = .48 - across * (math.cos(a) - math.sin(a)) * .05 + .12 * LIT
        coil, window = (np.abs(across) < 3.2) & (along > 12) & (along < 42), (along > 21.5) & (along < 35)
        f.paint(COPPER, shade, coil & ~window)
        f.paint(COPPER, shade - .12, coil & window & (np.abs(across) >= 2.1))
    f.paint(STEEL, .45 + .3 * LIT, R < 12.5)
    f.paint(STEEL, .12, R < 9)
    if on:
        f.paint(PLASMA, 1 - R / 7, R < 5)
    return f.pixels


def fission(t, on=True):
    """Fuel rods from above, in water that glows blue."""
    f = Frame()
    f.paint(STEEL, .42 + .25 * LIT, R < 45)
    f.paint(STEEL, .10, R < 40)
    pulse = .5 + .5 * np.sin(R * .22 - t * TURN / 24)
    f.paint(GLOW, (.62 - R * .011 + .16 * pulse) if on else .10, R < 38.5)
    for i in range(12):
        along, across = polar(i * TURN / 12)
        f.paint(COPPER, .5 + .2 * LIT, (np.abs(across) < 2.2) & (along > 40) & (along < 45.5))
    for row in range(-3, 4):
        for column in range(-3, 4):
            x, y = column * 9, row * 9
            if math.hypot(x, y) > 31:
                continue
            r = np.hypot(DX - x, DY - y)
            light = (-(DX - x) - (DY - y)) / 5
            if (row + column) % 2:
                f.paint(STEEL, .52 + .30 * light, r < 3.4)
                f.paint(STEEL, .2, r < 1.2)
            else:
                f.paint(BRASS, .40 + .30 * light, r < 3.4)
                heat = .5 + .5 * math.sin(t * TURN / 24 + row + column * 2)
                f.paint(GLOW, .75 + .25 * heat if on else .2, r < 1.6)
    return f.pixels


def core(t, on=True):
    """Column with heated rings that swing around it."""
    f = Frame()
    for y in (-44.5, 40.5):
        f.paint(STEEL, .52 - np.abs(DX + 12) * .006, (np.abs(DX) < 40) & (DY > y) & (DY < y + 5))
    rings = [(-26, 25, 0), (0, 34, 8), (26, 25, 16)]

    def ring(front):
        for y, radius, shift in rings:
            depth = np.sqrt(np.clip(1 - (DX / radius) ** 2, 0, 1)) * radius * .26 * (1 if front else -1)
            tilt = DX * .16 * math.sin((t + shift) * TURN / 24)
            band = np.abs(DY - y - depth - tilt)
            spark = np.clip(np.cos(DX * .10 + (t + shift) * TURN / 24 * (1 if front else -1)), 0, 1)
            if on:
                f.paint(EMBER, .25, (np.abs(DX) < radius) & (band < 3.4))
            f.paint(EMBER, (.55 + .45 * spark if front else .42) if on else .16, (np.abs(DX) < radius) & (band < 1.9))
    ring(False)
    f.paint(COPPER, .62 - np.abs(DX + 3) * .055, (np.abs(DX) < 9) & (np.abs(DY) < 41))
    for y in (-34, -13, 13, 34):
        f.paint(STEEL, .62 - np.abs(DX + 3) * .05, (np.abs(DX) < 11) & (np.abs(DY - y) < 4))
    f.paint(EMBER, (.72 + .28 * math.sin(t * TURN / 24)) if on else .12, (np.abs(DX) < 4) & (np.abs(DY) < 6))
    ring(True)
    return f.pixels


def crystal(t, on=True):
    """End crystal between four pillars that feed it."""
    f = Frame()
    f.paint(STEEL, .12, R < 45)
    f.paint(VIOLET, .26 + .14 * LIT, (R >= 42.5) & (R < 45))
    for i in range(4):
        along, across = polar((i + .5) * TURN / 4)
        if on:
            flow = .5 + .5 * np.sin(along * .5 + t * TURN / 12)
            f.paint(VIOLET, .36, (np.abs(across) < 2.6) & (along > 8) & (along < 34))
            f.paint(VIOLET, .62 + .38 * flow, (np.abs(across) < 1.3) & (along > 8) & (along < 34))
        x, y = 34 * math.cos((i + .5) * TURN / 4), 34 * math.sin((i + .5) * TURN / 4)
        px, py = DX - x, DY - y
        box = np.maximum(np.abs(px), np.abs(py))
        f.paint(STEEL, .5 - (px + py) * .03, box < 6.5)
        f.paint(COPPER, .5 - (px + py) * .05, box < 4)
        f.paint(VIOLET, .9 if on else .2, box < 1.6)
    along, across = polar(t * TURN / 4 / 24)
    cube = np.maximum(np.abs(along), np.abs(across))
    f.paint(BRASS, .55 - (along + across) * .018, (cube < 15.5) & (cube > 13))
    along, across = polar(-t * TURN / 4 / 24 + .4)
    cube = np.maximum(np.abs(along), np.abs(across))
    f.paint(VIOLET, (.95 - cube * .055 + .1 * LIT) if on else .30 - cube * .015, cube < 9.5)
    f.paint(VIOLET, 1 if on else .3, R < 2.4)
    return f.pixels


def geothermal(t, on=True):
    """Wells that go down into the lava and the turbine that their steam turns."""
    f = Frame()
    x, y = DX, DY
    wave = np.sin(x * .22 + t * TURN / 24) * 1.4 + np.sin(x * .47 - t * TURN / 12) * .8
    lake = (y > 21 + wave) & (R < 46)
    f.paint(EMBER, (.88 - (y - 21) * .026 + .10 * np.sin(x * .33 + y * .45 + t * TURN / 24)) if on else .20 - (y - 21) * .004, lake)
    f.paint(EMBER, 1 if on else .3, lake & (y < 23 + wave))
    if on:
        for i in range(5):
            step = (t / 24 + i / 5) % 1
            f.paint(EMBER, 1, lake & (np.hypot(x - (-30 + 15 * i), y - 42 + 18 * step) < 2.4 * (1 - step) + .4))
    for side in (-1, 0, 1):
        pipe = np.abs(x - 20 * side) < (4 if side == 0 else 3)
        f.paint(COPPER, .62 - np.abs(x - 20 * side + 1.4) * .13, pipe & (y > 8) & (y < 38))
        f.paint(STEEL, .55 - np.abs(x - 20 * side + 1.4) * .08, (np.abs(x - 20 * side) < 5.5) & (y > 34) & (y < 38))
        if on:
            pulse = np.clip(np.cos((y + t) * TURN / 12), 0, 1)
            f.paint(EMBER, .55 + .45 * pulse, (np.abs(x - 20 * side) < 1.2) & (y > 10) & (y < 34))
    f.paint(STEEL, .46 - (y - 8) * .05, (np.abs(x) < 42) & (y > 8) & (y < 14))
    f.paint(STEEL, .72, (np.abs(x) < 42) & (y > 8) & (y < 9.5))
    for i in range(-3, 4):
        f.paint(BRASS, .7, (np.abs(x - 12 * i) < 1) & (np.abs(y - 11.5) < 1))
    dx, dy = x, y + 17
    r, angle = np.hypot(dx, dy), np.arctan2(dy, dx)
    lit = (-dx - dy) / (r + 1e-6) / math.sqrt(2)
    f.paint(STEEL, .34 - np.abs(x + 4) * .008, (np.abs(x) < 15) & (y > -8) & (y < 9))
    f.paint(COPPER, .52 + .28 * lit, r < 27)
    f.paint(STEEL, .10, r < 22.5)
    blade = (angle * 9 / TURN - r * .03 - (t / 8 if on else 0)) % 1
    f.paint(STEEL, np.maximum(.12, .95 - blade * .95 + .10 * lit), (r < 21) & (blade < .66))
    f.paint(BRASS, .55 + .35 * lit, r < 6.5)
    f.paint(STEEL, .30 - .2 * lit, r < 2.6)
    for i in range(8):
        a = (i + .5) * TURN / 8
        f.paint(STEEL, .85, np.hypot(dx - 24.8 * math.cos(a), dy - 24.8 * math.sin(a)) < 1.2)
    return f.pixels


def cryostat(t, on=True):
    """Gold stages of the refrigerator, with the signals that go down to the chip."""
    f = Frame()
    x, y = DX, DY + 42
    stages = [(12, 38), (38, 28), (62, 18)]
    f.paint(STEEL, .30, (np.abs(x) < 5) & (y >= 0) & (y < 12))
    f.paint(STEEL, .58, (x > -5) & (x < -2) & (y >= 0) & (y < 12))
    for (top, _), (bottom, radius) in zip(stages, stages[1:]):
        for side in (-1, 1):
            f.paint(BRASS, .62 - (x - side * radius * .8) * .12, (np.abs(x - side * radius * .8) < 1.1) & (y >= top + 2) & (y < bottom))
        f.paint(COPPER, .6, (np.abs(x) < 1) & (y >= top + 4) & (y < bottom))
        if on:
            f.paint(GLOW, .9, (np.abs(x) < 1) & (np.abs(y - top - 5 - (t % 12) * (bottom - top - 6) / 12) < 1.3))
    for center, radius in reversed(stages):
        q = x / radius
        rim = (q ** 2 + ((y - center - 4) / (radius * .16)) ** 2 < 1) | ((np.abs(q) < 1) & (y >= center) & (y < center + 4))
        f.paint(BRASS, .55 - np.abs(q + .3) * .45, rim)
        f.paint(BRASS, .80 - .09 * q, q ** 2 + ((y - center) / (radius * .16)) ** 2 < 1)
    f.paint(COPPER, .7 - np.abs(x / 7 + .3) * .5, (y >= 67) & (y < 78) & (np.abs(x) < 7))
    if on:
        f.paint(GLOW, .75 + .25 * math.sin(t * TURN / 24), (y >= 78) & (y < 80) & (np.abs(x) < 4))
    return f.pixels


def sheet(draw):
    rows = [np.concatenate([draw(row + k) for k in range(COLUMNS)], 1) for row in range(0, FRAMES, COLUMNS)]
    return Image.fromarray(np.concatenate(rows), "RGBA")


def gauge():
    """Half dial of 49 x 30 with its needle on the pixel at 24, 23."""
    image = Image.new("RGBA", (49, 30))
    d = ImageDraw.Draw(image)
    d.pieslice((0, 0, 48, 48), 180, 360, "#12151b")
    d.rectangle((0, 24, 48, 29), "#12151b")
    d.pieslice((1, 1, 47, 47), 180, 360, "#0b1017")
    d.rectangle((1, 24, 47, 28), "#0b1017")
    for i in range(11):
        a = math.pi * (1 + i / 10)
        color = "#f08a78" if i > 8 else "#b9c5d3" if i % 5 == 0 else "#566173"
        for r in range(17 if i % 5 == 0 else 19, 22):
            image.putpixel((round(24 + r * math.cos(a)), round(23.5 + r * math.sin(a))), tuple(int(color[k:k + 2], 16) for k in (1, 3, 5)) + (255,))
    return image


def rpm_dial():
    """Alternator dial of 53 x 53: 270 degrees for 0 to 90 RPM. The bands follow GeneratorModel."""
    size, c = 53, 26
    y, x = np.mgrid[0:size, 0:size]
    dx, dy = x - c, y - c
    r, lit = np.hypot(dx, dy), (-dx - dy) / (np.hypot(dx, dy) + 1e-6) / math.sqrt(2)
    rpm = (np.degrees(np.arctan2(dy, dx)) - 135) % 360 / 3
    out = np.zeros((size, size, 4), "uint8")

    def paint(mask, color):
        out[mask] = [int(color[k:k + 2], 16) for k in (0, 2, 4)] + [255]

    def shade(mask, colors, value):
        index = np.clip(np.round(value * (len(colors) - 1)), 0, len(colors) - 1).astype(int)
        out[mask, :3], out[mask, 3] = colors[index][mask], 255

    side = np.maximum(np.maximum(abs(dx), abs(dy)), (abs(dx) + abs(dy)) / 1.36)
    iron = ramp("1f2021", "2e2f31", "393a3c", "545558", "77787b", steps=5)
    paint(side <= 26, "14110f")
    shade(side <= 25, iron, .45 + .4 * lit)
    shade(side <= 24, iron, np.full(r.shape, .5))
    paint(r <= 23.8, "14110f")
    shade(r <= 22.8, BRASS, .5 + .4 * lit)
    paint(r <= 20.6, "553c16")
    paint(r <= 19.8, "e9dcc0")
    paint((r <= 19.8) & (r > 18.8) & (lit > 0), "c9b893")
    band = (r <= 18.4) & (r >= 15)
    paint(band & (r >= 16.6) & (rpm >= 12) & (rpm < 50), "c79a45")
    paint(band & (rpm >= 50) & (rpm <= 60), "4f9a45")
    paint(band & (rpm > 65) & (rpm <= 90), "c4473a")
    for mark in range(0, 91, 10):
        a = math.radians(135 + 3 * mark)
        for k in np.arange(14.5 if mark % 30 == 0 else 16.5, 19, .5):
            paint((x == round(c + k * math.cos(a))) & (y == round(c + k * math.sin(a))), "2b2320")
    for row, line in enumerate(("110 110 1 1", "101 101 111", "110 110 111", "101 1   1 1", "101 1   1 1")):
        for column, dot in enumerate(line):
            if dot == "1":
                out[c + 13 + row, c - 5 + column] = (0x5A, 0x4C, 0x40, 255)
    return Image.fromarray(out, "RGBA")


if __name__ == "__main__":
    (OUTPUT / "visor").mkdir(parents=True, exist_ok=True)
    stale = []
    drawings = {"visor/turbine": sheet(turbine), "workshop/gauge": gauge(), "workshop/rpm_dial": rpm_dial()}
    for reactor in (tokamak, fission, core, crystal, cryostat, geothermal):
        drawings[f"visor/{reactor.__name__}"] = sheet(reactor)
        drawings[f"visor/{reactor.__name__}_off"] = Image.fromarray(reactor(0, False), "RGBA")
    for name, image in drawings.items():
        path = OUTPUT / f"{name}.png"
        if "--check" not in sys.argv:
            image.save(path, optimize=True)
        elif not path.exists() or Image.open(path).convert("RGBA").tobytes() != image.tobytes():
            stale.append(name)
    if stale:
        sys.exit("Outdated panel textures: " + ", ".join(stale))
