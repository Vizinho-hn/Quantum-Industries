#!/usr/bin/env python3
"""Rebuild sprites that must be told apart. Needs Pillow: python tools/refine-sprites.py [--check]

A heated bar cools from both ends, so its tips keep the colour of the metal. Four ores and their raw lumps
use the colour of the real mineral. Refined metals keep one tint each on the ingot, the nugget and the dust,
otherwise seven of them are the same white bar.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

TEXTURES = Path(__file__).resolve().parents[1] / "src/main/resources/assets/quantumindustries/textures"
ITEMS, BLOCKS = TEXTURES / "item", TEXTURES / "block"
# Outline, shaded metal, metal, lit metal.
METALS = {
    "iron": ("241c1e", "5d5a5f", "8b888c", "c4c1c1"),
    "copper": ("35130a", "8a3d20", "bd5f35", "eb9364"),
    "bronze": ("2b1a0c", "694021", "946236", "c8925a"),
    "brass": ("302508", "86681c", "bd9a35", "ecd070"),
    "steel": ("11141d", "343c4e", "4f5b73", "8290aa"),
}
HEAT = ("9c2410", "d8430f", "f57a1c", "ffab33", "ffdb63", "fff6bd")
TOP = [(3, 13), (20, 6), (28, 11), (11, 19)]
SIDE = [(11, 19), (28, 11), (28, 17), (11, 26)]
END = [(3, 13), (11, 19), (11, 26), (3, 19)]
# Same pile as the other dusts, repainted with the ramp of the ore.
CINNABAR = {(109, 114, 114): "7d0f31", (134, 139, 140): "a61a3a", (172, 178, 179): "c4243c", (209, 216, 216): "dd3334",
            (210, 217, 217): "e23b33", (212, 218, 219): "e64a34", (230, 236, 237): "f8583a", (232, 238, 239): "ff8a4c"}
# From shadow to glint: iron-stained clay, brown tinstone, adamantine red and honey blende.
MINERALS = {
    "bauxite": ("aluminum", ("5e2416", "8f3d22", "b85a34", "d98656", "f2bf97")),
    "cassiterite": ("tin", ("24160f", "45291a", "6e4427", "a56f3c", "e6bd7c")),
    "rutile": ("titanium", ("3a0a12", "681420", "962331", "c94a4a", "ff9d8a")),
    "sphalerite": ("zinc", ("4a2a08", "7d4a0e", "b0741c", "dba23a", "ffdf86")),
}

# From shadow to glint. Silver stays the only pure white, and steel matches its dark sheet.
REFINED = {
    "silver": ("5a638c", "93a1c9", "c9d4ee", "eaf0fd", "ffffff"),
    "aluminum": ("43586a", "6b8599", "93adbf", "bcd0dc", "e6f1f6"),
    "tin": ("574639", "8a7462", "b8a28d", "dccbb8", "fbf1e1"),
    "titanium": ("2d2740", "534a70", "7d739b", "aca3c8", "e3ddf4"),
    "zinc": ("26403c", "46706a", "74a39a", "a8d0c5", "e0f7ee"),
    "invar": ("23281c", "444b37", "697257", "969f82", "d3dbc2"),
    "steel": ("141824", "2f3749", "505d78", "7f8fae", "c3d0e6"),
}
COMPOST = ("1d120b", "38230f", "573818", "7a5324", "a37a3a")
# Straw and leaf bits on the pile, by position.
SCRAPS = {"d9b65c": ((7, 5), (8, 5), (4, 9), (5, 8), (11, 10), (12, 11)), "7f9a3c": ((9, 7), (6, 11), (10, 8)), "55702a": ((9, 8), (7, 11))}


def rgb(code):
    return tuple(int(code[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def mask(shape):
    image = Image.new("1", (32, 32))
    ImageDraw.Draw(image).polygon(shape, fill=1, outline=1)
    return image


def ingot(metal):
    dark, shaded, body, lit = (rgb(c) for c in METALS[metal])
    heat = [rgb(c) for c in HEAT]
    image = Image.new("RGBA", (32, 32))
    faces = [("end", mask(END)), ("side", mask(SIDE)), ("top", mask(TOP))]
    silhouette = {(x, y) for _, m in faces for x in range(32) for y in range(32) if m.getpixel((x, y))}
    for name, face in faces:
        for x in range(32):
            for y in range(32):
                if not face.getpixel((x, y)):
                    continue
                # Position along the bar, corrected for the slant of the top face.
                along = (x - 11) / 17 if name == "side" else (x - 3 + (y - 13) * -.5) / 23
                warm = 1 - abs(along - .5) * 2
                level = warm * 6.7 - {"top": 1.0, "side": 1.9, "end": 9}[name] + (.45 if (x + y) % 2 else 0)
                if name == "side":
                    level -= max(0, y - (26 - (x - 11) * .5) + 2) * .9
                cold = {"top": lit, "side": body, "end": shaded}[name]
                image.putpixel((x, y), cold if level < 0 else heat[min(5, int(level))])
    for x, y in silhouette:
        if any((x + a, y + b) not in silhouette for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            image.putpixel((x, y), dark)
    for x, y in ((4, 14), (5, 14), (6, 15)):
        image.putpixel((x, y), lit)
    return image


def cinnabar():
    image = Image.open(ITEMS / "iron_dust.png").convert("RGBA")
    for x in range(image.width):
        for y in range(image.height):
            pixel = image.getpixel((x, y))
            if pixel[3]:
                image.putpixel((x, y), rgb(CINNABAR[pixel[:3]]))
    return image


def light(pixel):
    return pixel[0] * 3 + pixel[1] * 6 + pixel[2]


def shades(ramp, count=9):
    """The same ramp in finer steps, so that the relief of the donor is not flattened."""
    colours = [rgb(c) for c in ramp]
    out = []
    for i in range(count):
        at = i * (len(ramp) - 1) / (count - 1)
        low, high = colours[int(at)], colours[min(int(at) + 1, len(ramp) - 1)]
        out.append("%02x%02x%02x" % tuple(round(a + (b - a) * (at - int(at))) for a, b in zip(low[:3], high[:3])))
    return out


def compost():
    image = repaint(ITEMS / "iron_dust.png", shades(COMPOST))
    for colour, spots in SCRAPS.items():
        for spot in spots:
            if image.getpixel(spot)[3]:
                image.putpixel(spot, rgb(colour))
    return image


def repaint(donor, ramp, base=None, even=True):
    """Keep the relief of the donor. With a base, only the pixels where the two differ belong to the ore.
    Even steps bring out the facets of a bar. A dust keeps the soft contrast of the donor instead."""
    donor = Image.open(donor).convert("RGBA")
    base = Image.open(base).convert("RGBA") if base else Image.new("RGBA", donor.size)
    image = base.copy()
    grains = [(x, y) for x in range(16) for y in range(16) if donor.getpixel((x, y)) != base.getpixel((x, y))]
    tones = sorted({light(donor.getpixel(p)) for p in grains})
    for p in grains:
        tone = light(donor.getpixel(p))
        rank = tones.index(tone) / max(1, len(tones) - 1) if even else (tone - tones[0]) / (tones[-1] - tones[0])
        image.putpixel(p, rgb(ramp[round(rank * (len(ramp) - 1))]))
    return image


def main():
    sprites = {ITEMS / f"heated_{metal}_ingot.png": ingot(metal) for metal in METALS}
    sprites[ITEMS / "cinnabar_dust.png"] = cinnabar()
    for ore, (metal, ramp) in MINERALS.items():
        for rock in ("", "deepslate_"):
            sprites[BLOCKS / f"{rock}{ore}_ore.png"] = repaint(BLOCKS / f"{rock}uraninite_ore.png", ramp,
                                                               BLOCKS / f"{rock}silver_ore.png")
        sprites[ITEMS / f"raw_{metal}.png"] = repaint(ITEMS / "raw_uranium.png", ramp)
    for metal, ramp in REFINED.items():
        for form, donor in (("ingot", "uranium"), ("nugget", "uranium"), ("dust", "iron")):
            path = ITEMS / f"{metal}_{form}.png"
            if path.is_file():
                sprites[path] = repaint(ITEMS / f"{donor}_{form}.png", shades(ramp), even=form != "dust")
    sprites[ITEMS / "organic_residue.png"] = compost()
    stale = []
    for path, image in sprites.items():
        if "--check" not in sys.argv:
            image.save(path)
        elif Image.open(path).convert("RGBA").tobytes() != image.tobytes():
            stale.append(path.stem)
    if stale:
        sys.exit("Outdated sprites: " + ", ".join(stale))


if __name__ == "__main__":
    main()
