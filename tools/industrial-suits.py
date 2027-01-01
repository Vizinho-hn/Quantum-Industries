"""Models and textures of the diving suit, the reactor suit, the exoskeleton and the cryogenic suit.

Every piece is a real box on a player joint, painted at two pixels per model unit. One run writes:
  assets/quantumindustries/suits/<kind>.json          boxes read by IndustrialSuitModel
  textures/entity/equipment/<kind>_suit.png           atlas of those boxes
  textures/entity/equipment/humanoid*/<kind>.png      flat copy for armor stands and mobs
  textures/item/<kind>_<piece>.png                    inventory icons
Run: python tools/industrial-suits.py [--preview out.png]
Coordinates are the player model's: y grows down, the front is -z and the player's right is -x.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/quantumindustries"
RAMPS = {k: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in v.split()], float) for k, v in dict(
    steel="CFD7DC B8C2C9 9CA7B0 828D97 6C7780", iron="7D8790 5F6872 4C545D 3E454E 2C3239", dark="4C545D 3E454E 31373F 23282E 14171B",
    copper="EDA878 D18552 B5663A 8F4A28 642F19", brass="F0D98A D9B65B BD9336 926D27 6B4D1F",
    canvas="56805F 456C4F 385A42 2D4A36 22392A", leather="93654A 7A5039 623E2C 4B2E21 352017",
    lead="F4CB4E E3B435 CB9B29 A97D20 7F5C19", rubber="5D646C 484E56 393E45 2C3036 1E2125",
    suit="565A66 444854 363A45 2A2D37 1E2028", glass="A9DDE6 74B7C8 4C8DA3 35697F 264C5F",
    amber="FFC766 F29A35 D97720 B0571A 7E3B14", cyan="D6FFFF 8FF4FA 4FDCEB 2DB3CC 1F86A0",
    white="FBF9F2 EFEBE0 DDD8CB BEB8AA 938E83", navy="5D74AC 3D528C 2B3B6B 1E2A4F 131B35", gold="FFE9A0 F6C95A D9A136 A87423 744C17",
    sky="DDF6FD B2E1F1 86C5DE 5C9DBE 3F7596", shine="FFFFFF FFFFFF F4FDFF DDF6FD B2E1F1",
    green="D6FFC4 90F788 4FDE5B 30B247 1F7D36").items()}
GLOW = {"cyan", "green"}
AXES = {"east": (2, 1), "west": (2, 1), "north": (0, 1), "south": (0, 1), "up": (0, 2), "down": (0, 2)}
SIDES = ("west", "north", "east", "south", "up", "down")
JOINTS = {"head": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-5, 2, 0), "left_arm": (5, 2, 0),
          "right_leg": (-1.9, 12, 0), "left_leg": (1.9, 12, 0)}
PIECES = ("helmet", "chestplate", "leggings", "boots")


# ---- Painting: shades 0 (light) to 4 (dark), lit from above and from the left ----
def panel(w, h, side):
    n = np.full((h, w), 2)
    if h > 1: n[0], n[-1] = 1, 3
    if h > 5 and w > 5: n[0], n[-1] = 0, 4
    if w > 3: n[1:-1, 0], n[1:-1, -1] = 1, 3
    return n
def flat(w, h, side): return np.full((h, w), 2)
def deep(w, h, side):
    n = np.full((h, w), 3); n[0] = 4; return n
def shine(w, h, side):
    """Glass: dark rim, lighter middle and a short reflection."""
    n = np.full((h, w), 2)
    if w > 3 and h > 3: n[0] = n[-1] = 3; n[:, 0] = n[:, -1] = 3
    if w > 4 and h > 4:
        for i in range(min(w, h) // 2): n[min(h - 2, h // 2 + 1 - i), 1 + i] = 1
        n[1, min(w - 2, w // 2)] = 0
    return n
def lamp(w, h, side):
    n = np.full((h, w), 1)
    if w > 2: n[:, 0] = n[:, -1] = 2
    if w > 2 and h > 2: n[1:-1, w // 2] = 0
    return n
def cloth(w, h, side):
    """Thick fabric: soft vertical light and a few folds, never noise."""
    n = np.full((h, w), 2)
    if side in ("up", "down"): return n
    n[:, -1] = 3
    if w > 6: n[:, 0] = 1
    for y, x0, size in ((h * .22, .1, .45), (h * .45, .5, .4), (h * .66, .15, .5), (h * .86, .45, .45)):
        y = int(y); a = int(x0 * w); b = min(w, a + max(2, int(size * w)))
        if 0 < y < h - 1: n[y, a:b] = 3; n[y - 1, a:max(a + 1, b - 2)] = 1
    return n
def ribs(w, h, side):
    n = np.full((h, w), 2); n[::2] = 1; n[1::2] = 3; return n
def rod(w, h, side):
    n = np.full((h, w), 2)
    if h >= w: n[:, 0] = 1; n[:, -1] = 3 if w > 1 else 2
    else: n[0] = 1; n[-1] = 3 if h > 1 else 2
    return n


def quilt(w, h, side):
    """Padded fabric: a stitched grid with a light on each cushion."""
    n = np.full((h, w), 2)
    for y in range(h):
        for x in range(w):
            if y % 5 == 4 or x % 5 == 4: n[y, x] = 3
            elif y % 5 == 0 or x % 5 == 0: n[y, x] = 1
            elif y % 5 == 1 and x % 5 == 1: n[y, x] = 0
    return n
def bottle(w, h, side):
    """Painted cylinder: a narrow reflection on the left and shade on the right."""
    n = np.full((h, w), 2)
    if h >= w and w > 2: n[:, 0] = 1; n[:, 1] = 0; n[:, -1] = 3
    if h >= w and w > 5: n[:, -2] = 3; n[:, -1] = 4
    return n


class Suit:
    def __init__(self, kind):
        self.kind, self.boxes = kind, []

    def box(self, piece, joint, a, b, mat, paint=panel, faces=None):
        a, b = [min(p, q) for p, q in zip(a, b)], [max(p, q) for p, q in zip(a, b)]
        assert all(q - p > .05 for p, q in zip(a, b)), (piece, joint, a, b)
        art = {}
        for side in SIDES:
            m, p = (faces or {}).get(side, (mat, paint))
            i, j = AXES[side]
            w, h = max(1, round(2 * (b[i] - a[i]))), max(1, round(2 * (b[j] - a[j])))
            art[side] = RAMPS[m][np.clip(p(w, h, side), 0, 4)].astype(np.uint8)
        self.boxes.append(dict(piece=piece, joint=joint, a=a, b=b, art=art, glow=mat in GLOW))

    def limb(self, piece, joint, a, b, mat, paint=panel, faces=None):
        """Draws on the right limb and mirrors it on the left one."""
        self.box(piece, "right_" + joint, a, b, mat, paint, faces)
        # A hair of difference keeps both legs from sharing a plane where they touch.
        k = .015
        swap = {"west": "east", "east": "west"}
        self.box(piece, "left_" + joint, (-a[0], a[1], a[2] - k), (-b[0], b[1], b[2] + k), mat, paint,
                 {swap.get(s, s): v for s, v in (faces or {}).items()})

    def round(self, piece, joint, axis, c, r, lo, hi, mat, paint=panel, face=None, limb=False):
        """Stepped circle made of three crossed boxes. c is the centre on the other two axes."""
        o = [i for i in range(3) if i != axis]
        steps = ((r, r - 1.25), (r - 1.25, r), (r - .5, r - .5)) if r > 3.5 else ((r, r * .5), (r * .5, r), (r * .78, r * .78))
        for n, (p, q) in enumerate(steps):
            a, b = [0] * 3, [0] * 3
            a[axis], b[axis] = lo + .02 * n, hi - .02 * n
            for i, half, mid in ((o[0], p, c[0]), (o[1], q, c[1])): a[i], b[i] = mid - half, mid + half
            ends = {0: ("west", "east"), 1: ("up", "down"), 2: ("north", "south")}[axis]
            (self.limb if limb else self.box)(piece, joint, a, b, mat, paint, {e: face for e in ends} if face else {e: (mat, flat) for e in ends})

    def disc(self, piece, joint, axis, c, r, lo, hi, mat, paint=flat, face=flat):
        """Rounder circle than round(): five crossed boxes."""
        o = [i for i in range(3) if i != axis]
        for n, (p, q) in enumerate(((1, .36), (.92, .58), (.76, .76), (.58, .92), (.36, 1))):
            a, b = [0] * 3, [0] * 3; a[axis], b[axis] = lo + .02 * n, hi - .02 * n
            for i, half, mid in ((o[0], p * r, c[0]), (o[1], q * r, c[1])): a[i], b[i] = mid - half, mid + half
            ends = {0: ("west", "east"), 1: ("up", "down"), 2: ("north", "south")}[axis]
            self.box(piece, joint, a, b, mat, paint, {e: (mat, face) for e in ends})

    def porthole(self, side, cu, cv, r, base, glass="glass", ring="brass", grille=True):
        """Round window on the helmet: a raised ring of bolted segments around recessed glass."""
        def put(u0, v0, u1, v1, d0, d1, mat, paint=panel):
            if side == "north": a, b = (u0, v0, -d0), (u1, v1, -d1)
            elif side == "south": a, b = (u0, v0, d0), (u1, v1, d1)
            elif side == "west": a, b = (-d0, v0, u0), (-d1, v1, u1)
            else: a, b = (d0, v0, u0), (d1, v1, u1)
            self.box("helmet", "head", a, b, mat, paint)
        k, t = r * .5, r * .3
        put(cu - r + t, cv - r + t, cu + r - t, cv + r - t, base - .5, base + .35, glass, shine)
        for s in (-1, 1):
            put(cu - k, cv + s * r, cu + k, cv + s * (r - t), base - .5, base + .9, ring)
            put(cu + s * r, cv - k, cu + s * (r - t), cv + k, base - .5, base + .9, ring)
            for z in (-1, 1): put(cu + s * k * .95, cv + z * k * .95, cu + s * r * .78, cv + z * r * .78, base - .5, base + .8, ring)
        if grille:
            put(cu - .25, cv - r + t, cu + .25, cv + r - t, base, base + .6, ring, rod)
            put(cu - r + t, cv - .25, cu + r - t, cv + .25, base, base + .62, ring, rod)

    def hose(self, piece, joint, path, size, mat):
        """Ribbed hose: small cubes walking along the path, every second one a little thinner."""
        path = [np.array(p, float) for p in path]; spots, left = [], 0.
        for p, q in zip(path, path[1:]):
            long = np.linalg.norm(q - p)
            while left < long: spots.append(p + (q - p) * left / long); left += .62
            left -= long
        for n, p in enumerate(spots):
            h = size / 2 - (.14 if n % 2 else 0)
            self.box(piece, joint, p - h, p + h, mat, flat if n % 2 else panel)

    def base(self, mat, glove, boot):
        """Closed fabric under everything. Each piece hides the player's skin by itself."""
        self.box("chestplate", "body", (-4.3, -.3, -2.3), (4.3, 11.9, 2.3), mat, cloth)
        self.limb("chestplate", "arm", (-3.26, -2.26, -2.26), (1.2, 9.9, 2.26), mat, cloth)
        self.box("leggings", "body", (-4.2, 8.5, -2.2), (4.2, 12.2, 2.2), mat, flat)
        self.limb("leggings", "leg", (-2.24, -.1, -2.24), (2.1, 11.9, 2.24), mat, cloth)
        self.limb("chestplate", "arm", (-3.45, 5.6, -2.45), (1.4, 10.3, 2.45), glove)
        self.limb("boots", "leg", (-2.45, 7.2, -2.45), (2.3, 12.1, 2.45), boot)


def scuba():
    s = Suit("scuba"); H, C, L, B = PIECES
    s.base("canvas", "leather", "leather")
    # Stepped copper sphere. Every layer is wider than the head inside it.
    for r, lo, hi in ((4.8, -1.9, -.05), (5.3, -3.1, -1.9), (5.75, -6.9, -3.1), (5.3, -7.9, -6.9), (4.8, -8.8, -7.9), (3.9, -9.5, -8.8), (2.6, -10, -9.5)):
        s.round(H, "head", 1, (0, 0), r, lo, hi, "copper")
    s.round(H, "head", 1, (0, 0), 1.9, -10.7, -10, "brass")
    s.round(H, "head", 1, (0, 0), 1.2, -11.1, -10.7, "copper")
    s.porthole("north", 0, -4.9, 3.2, 5.75, grille=False)
    for side in ("west", "east"): s.porthole(side, 0, -4.9, 2.6, 5.75)
    s.round(H, "head", 2, (1.5, -4.6), 1.3, 5.7, 6.5, "brass")
    for x in (-3.6, 3.6): s.box(H, "head", (x - .5, -1.9, -5.4), (x + .5, -.9, -4.4), "brass")
    # Collar: neck ring, shoulder yoke and a breastplate that narrows towards the belt.
    s.round(C, "body", 1, (0, 0), 5.3, -1.1, -.25, "brass")
    s.box(C, "body", (-6.4, -.75, -3), (6.4, -.28, 3), "brass")
    s.box(C, "body", (-5.6, -.95, -2.6), (5.6, -.7, 2.6), "copper")
    for z in (-1, 1):
        f = lambda x0, y0, x1, y1, d0, d1, m, p=panel: s.box(C, "body", (x0, y0, z * d0), (x1, y1, z * d1), m, p)
        f(-4.5, -.4, 4.5, 1.6, 2.2, 2.95, "copper"); f(-3.4, 1.6, 3.4, 2.9, 2.2, 2.9, "copper"); f(-2.1, 2.9, 2.1, 3.8, 2.2, 2.85, "copper")
        for m in (-1, 1):
            f(m * 4.5, -.4, m * 5.4, 2.2, 2.2, 3.25, "brass"); f(m * 3.2, 1.5, m * 4.6, 2.5, 2.2, 3.2, "brass")
            f(m * 3.1, 2.4, m * 3.9, 3.5, 2.2, 3.15, "brass"); f(m * 1.9, 3.2, m * 3.2, 4.2, 2.2, 3.2, "brass")
            for x, y in ((4.95, .4), (4.95, 1.6), (3.75, 2), (2.5, 3.7)): f(m * x - .25, y - .25, m * x + .25, y + .25, 3, 3.5, "steel", flat)
            f(m * 2.6 - .25, .3, m * 2.6 + .25, .8, 2.9, 3.15, "brass", flat)
        f(-2, 3.8, 2, 4.7, 2.2, 3.15, "brass"); f(-.25, 4, .25, 4.5, 3, 3.45, "steel", flat)
    # Belt, glove cuffs and weighted boots.
    s.box(C, "body", (-4.6, 9.4, -2.6), (4.6, 10.9, 2.6), "leather")
    s.box(C, "body", (-1, 9.2, -3), (1, 11.1, -2.5), "steel"); s.box(C, "body", (-.5, 9.7, -3.1), (.5, 10.6, -2.9), "iron", flat)
    for x in (-3, 3): s.box(C, "body", (x - .35, 9.2, -2.85), (x + .35, 11.1, -2.5), "leather", rod)
    s.limb(C, "arm", (-3.75, 5, -2.75), (1.65, 6.3, 2.75), "leather")
    s.limb(C, "arm", (-3.8, 7.2, -.6), (-3.3, 8.4, .6), "brass")
    s.limb(B, "leg", (-2.8, 6.6, -2.8), (2.4, 7.9, 2.8), "leather")
    s.limb(B, "leg", (-2.75, 9, -2.75), (2.38, 9.7, 2.75), "leather", rod)
    s.limb(B, "leg", (-.6, 8.9, -3.05), (.6, 9.8, -2.7), "brass")
    s.limb(B, "leg", (-2.7, 11.2, -2.6), (2.42, 12.2, 2.75), "iron"); s.limb(B, "leg", (-2.6, 11.25, -3.9), (1.45, 12.15, -2.5), "iron")
    s.limb(B, "leg", (-2.35, 9.9, -3.65), (1.3, 11.3, -2.4), "steel")
    # Two bottles, held by leather straps, and the hose to the back of the helmet.
    for m in (-1, 1):
        x, z = m * 2.45, 4.75
        s.round(C, "body", 1, (x, z), 1.95, 2.1, 9.6, "copper")
        s.round(C, "body", 1, (x, z), 1.6, 1.4, 2.1, "copper"); s.round(C, "body", 1, (x, z), 1.6, 9.6, 10.3, "copper")
        s.round(C, "body", 1, (x, z), .8, .4, 1.4, "brass")
        for y in (3.3, 7.6): s.round(C, "body", 1, (x, z), 2.2, y, y + .9, "leather", rod)
        for y in (2.6, 4.9, 5.9, 6.9, 8.9): s.box(C, "body", (x - .25, y - .25, 6.55), (x + .25, y + .25, 6.9), "brass", flat)
    s.box(C, "body", (-2.2, .5, 4.3), (2.2, 1.1, 5.2), "brass", rod)
    s.box(C, "body", (-3.6, 2.6, 2.2), (3.6, 9, 3.2), "leather", deep)
    s.hose(C, "body", [(1.5, -4.6, 7), (3, -5, 7.6), (4.7, -4.6, 7.6), (5.7, -3.2, 7.2), (5.6, -1.6, 6.5), (4.4, -.4, 5.8), (2.35, .2, 4.9)], 1.35, "leather")
    return s


def hazmat():
    s = Suit("hazmat"); H, C, L, B = PIECES
    s.base("lead", "rubber", "rubber")
    # Soft squared hood, larger than the head, with an amber visor that turns the corners.
    for r, lo, hi in ((5, -1.4, .2), (5.35, -8.4, -1.4), (5, -9.1, -8.4), (4.4, -9.6, -9.1)):
        s.round(H, "head", 1, (0, .25), r, lo, hi, "lead", cloth if hi - lo > 2 else panel)
    s.box(H, "head", (-4.9, -7.9, -5.7), (4.9, -2.9, -.6), "rubber")
    s.box(H, "head", (-5.65, -7.3, -4.6), (5.65, -3.5, -.9), "rubber")
    s.box(H, "head", (-4.2, -7.1, -5.95), (4.2, -3.7, -5.3), "amber", shine)
    for m in (-1, 1): s.box(H, "head", (m * 5.2, -6.8, -4.3), (m * 5.85, -4, -1.4), "amber", shine)
    s.box(H, "head", (-4.5, -7.9, -6.15), (4.5, -7.1, -5.4), "rubber"); s.box(H, "head", (-4.5, -3.7, -6.15), (4.5, -3, -5.4), "rubber")
    for m in (-1, 1): s.box(H, "head", (m * 4.1, -7.5, -6.1), (m * 4.95, -3.4, -4.6), "rubber")
    # Respirator: valve in the middle and one round filter on each side.
    s.box(H, "head", (-1.9, -3.2, -6.3), (1.9, -.6, -4.8), "rubber")
    s.round(H, "head", 2, (0, -1.8), 1, -7, -6.2, "steel", face=("iron", ribs))
    for m in (-1, 1):
        s.round(H, "head", 2, (m * 2.9, -1.7), 1.55, -7, -5, "steel")
        s.round(H, "head", 2, (m * 2.9, -1.7), 1.05, -7.35, -6.9, "iron", face=("dark", ribs))
    # Sealed neck, harness and belt.
    s.round(C, "body", 1, (0, 0), 5, -.8, .1, "rubber")
    s.box(C, "body", (-5, -.6, -2.7), (5, .4, 2.7), "lead")
    for z in (-1, 1):
        f = lambda x0, y0, x1, y1, d0, d1, m, p=panel: s.box(C, "body", (x0, y0, z * d0), (x1, y1, z * d1), m, p)
        for m in (-1, 1): f(m * 1.9, .2, m * 3.1, 9.6, 2.2, 2.75, "rubber", rod)
    for m in (-1, 1):
        s.box(C, "body", (m * 1.9, -.85, -2.85), (m * 3.1, -.5, 2.85), "rubber", rod)
        for y in (2.4, 7.2): s.box(C, "body", (m * 1.75, y, -3), (m * 3.25, y + 1, -2.6), "steel")
    s.box(C, "body", (-2, 4.3, -2.72), (2, 5.4, -2.2), "rubber"); s.box(C, "body", (-.9, 4, -3.05), (.9, 5.7, -2.6), "steel")
    s.box(C, "body", (-.4, 5.7, -2.7), (.4, 9.5, -2.2), "iron", rod)
    s.box(C, "body", (-4.6, 9.5, -2.65), (4.6, 10.9, 2.65), "rubber"); s.box(C, "body", (-1.1, 9.3, -3), (1.1, 11.1, -2.55), "steel")
    for m in (-1, 1): s.box(C, "body", (m * 2.6, 9.7, -3.2), (m * 4.3, 11.6, -2.5), "rubber")
    # Folds on sleeves and knees, sealed cuffs and heavy rubber boots.
    s.limb(C, "arm", (-3.55, -2.5, -2.5), (1, .6, 2.5), "lead", cloth)
    s.limb(C, "arm", (-3.5, 3.9, -2.5), (1.35, 4.9, 2.5), "lead")
    s.limb(C, "arm", (-3.75, 5, -2.75), (1.65, 6.1, 2.75), "rubber"); s.limb(C, "arm", (-3.8, 6.4, -.9), (-3.3, 7.2, .9), "steel")
    s.limb(L, "leg", (-2.5, 2.4, -2.65), (1.9, 3.4, 2.4), "lead"); s.limb(L, "leg", (-2, 3.9, -2.8), (1.7, 6.3, -2), "lead")
    s.limb(L, "leg", (-2.85, 1.2, -1.6), (-2.1, 4.3, 1.6), "lead"); s.limb(L, "leg", (-3, 1.1, -1.7), (-2.2, 2, 1.7), "rubber")
    s.limb(B, "leg", (-2.8, 6.6, -2.8), (2.4, 7.8, 2.8), "rubber"); s.limb(B, "leg", (-2.35, 9.8, -3.6), (1.3, 11.3, -2.3), "rubber")
    s.limb(B, "leg", (-2.75, 11.2, -2.6), (2.42, 12.2, 2.75), "dark"); s.limb(B, "leg", (-2.6, 11.25, -3.85), (1.45, 12.15, -2.5), "dark"); s.limb(B, "leg", (-1.1, 8.3, -2.8), (1.1, 9.1, -2.4), "steel")
    # Coolant canister: glowing column inside a steel cage.
    z = 5
    s.box(C, "body", (-2.6, 1.9, 2.2), (2.6, 9.4, 3.2), "rubber", deep)
    s.round(C, "body", 1, (0, z), 1.75, 2.9, 8.6, "cyan", lamp)
    for y0, y1, r in ((1.9, 2.9, 2.4), (8.6, 9.7, 2.4), (1.3, 1.9, 1.7), (9.7, 10.2, 1.7)): s.round(C, "body", 1, (0, z), r, y0, y1, "steel" if r > 2 else "iron")
    for x in (-1, 1):
        for d in (-1, 1): s.box(C, "body", (x * 1.45, 2.8, z + d * 1.45), (x * 2, 8.7, z + d * 2), "steel", rod)
    s.round(C, "body", 1, (0, z), 2.15, 5.4, 6.1, "iron", rod)
    s.box(C, "body", (-.5, .3, z - .5), (.5, 1.4, z + .5), "steel")
    s.hose(C, "body", [(0, .3, z), (.8, -.1, z), (2, -.1, z), (2.9, .5, z), (3.1, 1.8, z), (2.6, 2.5, z)], .9, "cyan")
    return s


def exoskeleton():
    s = Suit("exoskeleton"); H, C, L, B = PIECES
    s.base("suit", "copper", "suit")
    # Helmet: dark lining, rounded steel shell, brow over a green slit and a jaw guard.
    s.box(H, "head", (-4.3, -8.3, -4.3), (4.3, .1, 4.3), "suit")
    for r, lo, hi in ((5, -7.4, -3.4), (4.75, -8.4, -7.4), (4.3, -9, -8.4), (3.2, -9.4, -9)): s.round(H, "head", 1, (0, 0), r, lo, hi, "steel")
    s.box(H, "head", (-4.9, -3.5, -1.5), (4.9, -2, 4.9), "steel")
    s.box(H, "head", (-.6, -9.7, -4.2), (.6, -8.9, 4.2), "iron", rod)
    s.box(H, "head", (-4.7, -6.9, -5.35), (4.7, -6.1, -4.5), "steel")
    s.box(H, "head", (-4.3, -6.1, -5.15), (4.3, -4.6, -4.4), "dark", deep)
    s.box(H, "head", (-3.7, -5.85, -5.3), (3.7, -4.85, -4.9), "green", lamp)
    s.box(H, "head", (-3.9, -4.6, -5.4), (3.9, -2.2, -4.2), "steel"); s.box(H, "head", (-2.9, -2.2, -5.25), (2.9, -.5, -4.2), "steel")
    s.box(H, "head", (-1.1, -3.9, -5.7), (1.1, -.9, -5.1), "iron", ribs)
    for m in (-1, 1):
        s.round(H, "head", 0, (-4.1, .3), 1.9, *sorted((m * 4.9, m * 5.6)), "copper"); s.round(H, "head", 0, (-4.1, .3), 1, *sorted((m * 5.6, m * 6)), "brass")
        s.box(H, "head", (m * 4, -3.4, -4.9), (m * 5.1, -1.4, -.6), "steel")
    # Harness and breastplate over the dark suit.
    s.box(C, "body", (-4.5, -.55, -2.5), (4.5, .5, 2.5), "leather")
    for m in (-1, 1):
        s.box(C, "body", (m * 2.3, .4, -2.65), (m * 3.5, 9.6, -2.2), "leather", rod); s.box(C, "body", (m * 2.1, -.8, -2.8), (m * 3.7, .4, 2.8), "copper")
        s.box(C, "body", (m * 3.6, 6.3, -2.6), (m * 4.55, 7.2, 2.6), "iron", rod)
    s.box(C, "body", (-3, 2, -3.05), (3, 5.2, -2.2), "steel"); s.box(C, "body", (-2, 5.2, -2.95), (2, 6.4, -2.2), "steel")
    for x in (-2.4, 2.4):
        for y in (2.6, 4.6): s.box(C, "body", (x - .25, y - .25, -3.3), (x + .25, y + .25, -2.9), "iron", flat)
    s.box(C, "body", (-1.2, 2.9, -3.3), (1.2, 4.2, -2.9), "iron")
    s.box(C, "body", (-4.65, 9.5, -2.65), (4.65, 11, 2.65), "leather"); s.box(C, "body", (-1.1, 9.3, -3), (1.1, 11.2, -2.5), "steel")
    # Arm frame: two bars outside the arm, tied at the copper joints.
    s.limb(C, "arm", (-3.5, -2.5, -2.5), (1, -1.5, 2.5), "steel")
    s.round(C, "arm", 0, (-.6, 0), 1.7, -4.9, -3.2, "copper", limb=True); s.round(C, "arm", 0, (4, 0), 1.45, -4.9, -3.2, "copper", limb=True)
    for z in (-1, 1):
        s.limb(C, "arm", (-4.7, -1.2, z * 1.7), (-4, 8.9, z * 2.4), "steel", rod)
        s.limb(C, "arm", (-4.6, 3.5, z * 1.5), (-2.9, 4.5, z * 2.9), "copper")
        s.limb(C, "arm", (-4.6, -1.3, z * 1.5), (-2.9, -.4, z * 2.8), "iron")
    s.limb(C, "arm", (-4.95, 7.9, -2.8), (-3.1, 9.1, 2.8), "steel"); s.limb(C, "arm", (-3.85, 5.3, -2.85), (1.75, 6.4, 2.85), "leather")
    # Leg frame, with pistons beside the knees.
    s.round(L, "leg", 0, (.9, 0), 1.6, -3.3, -2.1, "copper", limb=True); s.round(L, "leg", 0, (5.6, 0), 1.6, -3.4, -2.1, "copper", limb=True)
    for z in (-1, 1): s.limb(L, "leg", (-3.1, .9, z * 1.4), (-2.45, 10.5, z * 2.1), "steel", rod)
    s.limb(L, "leg", (-.8, 1.2, -3), (.6, 4.7, -2.3), "steel", rod)
    s.limb(L, "leg", (-2.6, 2.2, -2.6), (2.25, 3, 2.6), "leather", rod)
    s.limb(L, "leg", (-2, 4.6, -3.1), (1.8, 6.6, -2), "copper"); s.limb(L, "leg", (-1, 5.1, -3.4), (.8, 6.1, -3), "brass")
    s.limb(B, "leg", (-.6, 6.9, -2.95), (.4, 10, -2.3), "brass", rod)
    s.limb(B, "leg", (-2.7, 9.2, -2.7), (2.36, 10.1, 2.7), "copper")
    s.limb(B, "leg", (-2.75, 10.1, -2.75), (2.38, 11.3, 2.75), "steel"); s.limb(B, "leg", (-2.9, 11.2, -2.9), (2.42, 12.2, 2.9), "iron")
    s.limb(B, "leg", (-2.4, 9.9, -3.7), (1.3, 11.3, -2.6), "steel"); s.limb(B, "leg", (-2.65, 11.25, -3.95), (1.45, 12.15, -2.8), "iron")
    # Battery rack with four green cells.
    s.box(C, "body", (-4.2, 1.9, 2.2), (4.2, 8.6, 3.4), "iron")
    for y in (1.6, 7.9): s.box(C, "body", (-4.5, y, 2.4), (4.5, y + 1.1, 5), "leather")
    for i in range(4):
        x = -3.15 + i * 2.1
        s.box(C, "body", (x - .6, 2.7, 3.3), (x + .6, 7.9, 5.1), "green", lamp)
        for y0, y1 in ((1.3, 2.8), (7.7, 9)): s.box(C, "body", (x - .78, y0, 3.2), (x + .78, y1, 5.3), "copper")
        s.box(C, "body", (x - .35, .8, 3.9), (x + .35, 1.3, 4.6), "brass", flat)
    s.box(C, "body", (-4.3, 5, 3.3), (4.3, 5.6, 4.3), "iron", rod)
    return s


def cryo():
    s = Suit("cryo"); H, C, L, B = PIECES
    s.base("white", "white", "white")
    # Padded hood behind a large round window. The sphere is wider than the head at every step.
    s.box(H, "head", (-4.3, -8.3, -4.3), (4.3, -.1, 4.3), "white")
    for r, lo, hi in ((5.1, -1.6, -.1), (5.7, -2.9, -1.6), (6.1, -6.9, -2.9), (5.7, -8.1, -6.9), (5, -9, -8.1), (4, -9.7, -9), (2.6, -10.2, -9.7)):
        s.disc(H, "head", 1, (0, .5), r, lo, hi, "white", quilt if hi - lo > 2 else panel)
    for r, z0, z1, mat in ((5.4, -5.7, -3.9, "gold"), (4.9, -6.3, -5.6, "gold"), (4.35, -6.6, -6.1, "sky"), (3.6, -7.1, -6.5, "sky"), (2.5, -7.5, -7, "sky")):
        s.disc(H, "head", 2, (0, -4.7), r, z0, z1, mat, rod)
    # Two reflections on the dome.
    s.box(H, "head", (1.1, -7, -7.62), (2.1, -6, -7.3), "shine", flat); s.box(H, "head", (2.5, -6.2, -7.2), (3, -5.7, -6.9), "shine", flat)
    for m in (-1, 1):
        s.disc(H, "head", 0, (-4.5, -.9), 1.8, *sorted((m * 5.3, m * 6.6)), "gold", rod); s.disc(H, "head", 0, (-4.5, -.9), 1, *sorted((m * 6.5, m * 7)), "navy", rod)
    # Quilted jacket, zip and the blue harness in a V.
    s.round(C, "body", 1, (0, 0), 4.9, -.7, .15, "navy")
    s.box(C, "body", (-4.75, -.2, -2.75), (4.75, 9.4, 2.75), "white", quilt)
    s.box(C, "body", (-4.5, 9.4, -2.6), (4.5, 11.6, 2.6), "white", quilt)
    s.box(C, "body", (-.3, .2, -3), (.3, 9.2, -2.6), "steel", rod)
    for z in (-1, 1):
        for m in (-1, 1):
            s.box(C, "body", (m * 3, -.5, z * 2.6), (m * 4.1, 3.4, z * 3.1), "navy", rod)
            for k in range(5): s.box(C, "body", (m * (4.75 - k * .95), 8.3 + k * .62, z * 2.6), (m * (3.6 - k * .95) if k < 4 else 0, 9.25 + k * .62, z * (3.12 + .01 * k)), "navy", flat)
    for m in (-1, 1): s.box(C, "body", (m * 3, -.75, -3.1), (m * 4.1, -.25, 3.1), "navy", rod); s.box(C, "body", (m * 4.5, 8.1, -2.9), (m * 4.95, 9.1, 2.9), "navy", rod)
    # Cushioned sleeves with blue bands, elbow pads and a thick glove.
    s.limb(C, "arm", (-3.7, -2.7, -2.7), (1.05, 2.2, 2.7), "white", quilt)
    s.limb(C, "arm", (-3.5, 2.9, -2.55), (1.25, 6.4, 2.55), "white", quilt)
    for y in (2.1, 6.3): s.limb(C, "arm", (-3.8, y, -2.8), (1.3, y + .95, 2.8), "navy", rod)
    s.limb(C, "arm", (-4.05, 3.3, -1.3), (-3.3, 5.7, 1.3), "navy")
    s.limb(C, "arm", (-3.65, 7.25, -2.6), (1.2, 10.5, 2.6), "white")
    s.limb(C, "arm", (-1.9, 8, -3.15), (-.6, 9.8, -2.5), "white")
    # Trousers in the same rhythm, with knee pads.
    s.limb(L, "leg", (-2.6, .2, -2.65), (1.85, 3.6, 2.6), "white", quilt); s.limb(L, "leg", (-2.55, 4.7, -2.55), (1.95, 7.7, 2.55), "white", quilt)
    for y in (3.7, 7.5): s.limb(L, "leg", (-2.7, y, -2.72), (2, y + .9, 2.7), "navy", rod)
    s.limb(L, "leg", (-1.5, 3.1, -3.25), (1.3, 5.3, -2.5), "navy")
    # Moon boots with a dark sole.
    s.limb(B, "leg", (-2.75, 7.9, -2.75), (2.36, 9.2, 2.75), "white"); s.limb(B, "leg", (-2.65, 9.1, -2.65), (2.34, 9.8, 2.65), "navy", rod)
    s.limb(B, "leg", (-2.75, 9.8, -2.75), (2.38, 11.5, 2.75), "white"); s.limb(B, "leg", (-2.4, 9.9, -3.8), (1.35, 11.5, -2.6), "white")
    s.limb(B, "leg", (-2.85, 11.45, -2.85), (2.42, 12.2, 2.85), "navy"); s.limb(B, "leg", (-2.65, 11.45, -4), (1.45, 12.15, -2.7), "navy")
    # Two sky-blue oxygen bottles with steel valves.
    s.box(C, "body", (-3.4, 2.4, 2.5), (3.4, 9.3, 3.4), "navy", deep)
    for m in (-1, 1):
        x, z = m * 2.4, 5
        s.round(C, "body", 1, (x, z), 2.05, 1.9, 9.8, "sky", bottle); s.round(C, "body", 1, (x, z), 1.6, 1.1, 1.9, "sky"); s.round(C, "body", 1, (x, z), 1.6, 9.8, 10.5, "sky")
        s.round(C, "body", 1, (x, z), .7, -.6, 1.1, "steel")
        s.box(C, "body", (x - 1.35, -.5, z - .4), (x + 1.35, .25, z + .4), "iron", rod); s.box(C, "body", (x + m * 1.3, -.8, z - .6), (x + m * 1.8, .55, z + .6), "dark")
        for y in (3.2, 7.3): s.round(C, "body", 1, (x, z), 2.28, y, y + 1.1, "navy", rod)
    s.hose(C, "body", [(1.3, .1, 4.9), (.2, -.9, 5.6), (-.9, -1.3, 5.4), (-1.5, -1.2, 4.4)], .9, "iron")
    return s


# ---- Output ----
def atlas(suit):
    """Equal faces share one place on the smallest sheet."""
    unique = {}
    for box in suit.boxes:
        for im in box["art"].values(): unique.setdefault((im.shape, im.tobytes()), im)
    items = sorted(unique.items(), key=lambda t: (-t[1].shape[0], -t[1].shape[1]))
    for size in (128, 256):
        used, place = np.zeros((size, size), bool), {}
        for key, im in items:
            h, w = im.shape[:2]
            c = np.pad(used.cumsum(0).cumsum(1), ((1, 0), (1, 0)))
            free = np.argwhere(c[h:, w:] - c[:-h, w:] - c[h:, :-w] + c[:-h, :-w] == 0)
            if not len(free): break
            y, x = map(int, free[0]); used[y:y + h, x:x + w] = True; place[key] = (x, y)
        else: break
    else: raise SystemExit("atlas is full")
    sheet = np.zeros((size, size, 4), np.uint8)
    for key, im in items:
        x, y = place[key]; h, w = im.shape[:2]; sheet[y:y + h, x:x + w, :3] = im; sheet[y:y + h, x:x + w, 3] = 255
    return size, place, sheet


def points(box, move=True, n=8):
    """Coloured samples of all faces, for the flat copies and previews."""
    a, b, shift = np.array(box["a"]), np.array(box["b"]), np.array(JOINTS[box["joint"]] if move else (0, 0, 0))
    for side, im in box["art"].items():
        i, j = AXES[side]; k = 3 - i - j; h, w = im.shape[:2]
        u, v = np.meshgrid((np.arange(w * n) + .5) / (w * n), (np.arange(h * n) + .5) / (h * n))
        col = im[(v * h).astype(int), (u * w).astype(int)]
        if side in ("south", "west"): pu = 1 - u
        else: pu = u
        p = np.zeros(u.shape + (3,)); p[..., i] = a[i] + pu * (b[i] - a[i]); p[..., j] = a[j] + v * (b[j] - a[j])
        p[..., k] = b[k] if side in ("east", "south", "down") else a[k]
        normal = np.zeros(3); normal[k] = 1 if side in ("east", "south", "down") else -1
        yield (p + shift).reshape(-1, 3), col.reshape(-1, 3), normal


def splat(samples, size, depth_key=None):
    """samples: (x, y, depth, colour); the smallest depth wins."""
    w, h = size; out = np.zeros((h, w, 4), np.uint8); z = np.full((h, w), np.inf)
    for x, y, d, c in samples:
        xi, yi = np.floor(x).astype(int), np.floor(y).astype(int); ok = (xi >= 0) & (yi >= 0) & (xi < w) & (yi < h)
        xi, yi, d, c = xi[ok], yi[ok], d[ok], c[ok]; order = np.argsort(-d); xi, yi, d, c = xi[order], yi[order], d[order], c[order]
        near = d < z[yi, xi]; xi, yi, d, c = xi[near], yi[near], d[near], c[near]
        z[yi, xi] = d; out[yi, xi, :3] = c; out[yi, xi, 3] = 255
    return out


def view(boxes, yaw, pitch, scale, size, centre):
    t, q = np.radians(yaw), np.radians(pitch); samples = []
    for box in boxes:
        for p, c, n in points(box, n=max(8, int(scale * .7))):
            p = p - centre
            # Camera in front of the player (-z), turned by yaw.
            x = p[:, 0] * np.cos(t) + p[:, 2] * np.sin(t); z = -p[:, 0] * np.sin(t) + p[:, 2] * np.cos(t)
            y = p[:, 1] * np.cos(q) - z * np.sin(q); d = z * np.cos(q) + p[:, 1] * np.sin(q)
            k = 1. if box["glow"] else (1 if n[1] < 0 else .55 if n[1] > 0 else .82 if n[2] else .66)
            samples.append((x * scale + size[0] / 2, y * scale + size[1] / 2, d, (c * k).astype(np.uint8)))
    return splat(samples, size)


def flat_copy(suit, legs):
    """Front, sides and back of each joint, seen straight on, in the layout of vanilla armor."""
    sheet = np.zeros((64, 128, 4), np.uint8)
    parts = [("body", 16, 16, (-4, 0, -2), (8, 12, 4)), ("right_leg", 0, 16, (-2, 0, -2), (4, 12, 4))]
    if not legs: parts += [("head", 0, 0, (-4, -8, -4), (8, 8, 8)), ("right_arm", 40, 16, (-3, -2, -2), (4, 12, 4))]
    for joint, u, v, o, (w, h, d) in parts:
        pick = {"right_leg": "leggings" if legs else "boots", "body": "leggings" if legs else "chestplate"}
        boxes = [b for b in suit.boxes if b["joint"] == joint and b["piece"] == pick.get(joint, b["piece"])]
        spots = dict(west=(u, v + d, d, h), north=(u + d, v + d, w, h), east=(u + d + w, v + d, d, h), south=(u + 2 * d + w, v + d, w, h),
                     up=(u + d, v, w, d), down=(u + d + w, v, w, d))
        for side, (x0, y0, fw, fh) in spots.items():
            i, j = AXES[side]; k = 3 - i - j; near = 1 if side in ("west", "north", "up") else -1; samples = []
            for box in boxes:
                for p, c, n in points(box, False):
                    if n[k] * near >= 0: continue
                    a = (p[:, i] - o[i]) * 2
                    if side in ("west", "south"): a = fw * 2 - a
                    samples.append((a, (p[:, j] - o[j]) * 2, p[:, k] * near, c))
            sheet[y0 * 2:(y0 + fh) * 2, x0 * 2:(x0 + fw) * 2] = splat(samples, (fw * 2, fh * 2))
    return sheet


# Left half of each icon; the right half mirrors it. Helmets come from the model itself.
INK = {"c": ("copper", 1), "C": ("copper", 3), "b": ("brass", 1), "B": ("brass", 3), "l": ("leather", 1), "L": ("leather", 3),
       "s": ("steel", 1), "S": ("steel", 3), "r": ("rubber", 1), "R": ("rubber", 3),
       "n": ("navy", 1), "N": ("navy", 3), "k": ("sky", 1), "K": ("sky", 3)}
MAIN = {"scuba": "canvas", "hazmat": "lead", "exoskeleton": "suit", "cryo": "white"}
ICONS = {
    "scuba_chestplate": "....#### ..##bbbb .#bbBccc #11bBccC #12#bBcc #12#1bBB #12#12bb #12#1222 #23#1222 #lL#1223 #lL#1223 #LL#llSs .##.#LSs ....#122 ....#233 .....###",
    "scuba_leggings": "..###### ..#lLLSs ..#11111 ..#12222 ..#12223 ..#1223# ..#122#. ..#123#. ..#122#. ..#112#. ..#122#. ..#122#. ..#123#. ..#122#. ..#233#. ..####..",
    "scuba_boots": "........ ........ .######. #llllL#. #LLLLL#. .#llL#.. .#llL#.. .#LLL#.. .#bbL#.. .#llL#.. #ssslL#. #sSSLL#. #sSSLL#. #SSSSS#. .#####.. ........",
    "hazmat_chestplate": "....#### ..##rrrr .#11#RRR #112r122 #122s122 #12#r122 #12#rrrs #12#r12S #23#s12S #rR#r12S #rR#r12S #RR#rrrs .##.#RRs ....#122 ....#233 .....###",
    "hazmat_leggings": "..###### ..#rRRSs ..#11111 ..#12222 ..#12223 ..#1223# ..#rRR#. ..#122#. ..#112#. ..#122#. ..#233#. ..#122#. ..#122#. ..#122#. ..#233#. ..####..",
    "hazmat_boots": "........ ........ .######. #rrrrR#. #RRRRR#. .#rrR#.. .#ssR#.. .#rrR#.. .#rrR#.. .#rrR#.. #rrrrR#. #rRRRR#. #rRRRR#. #SSSSS#. .#####.. ........",
    "exoskeleton_chestplate": "....#### .####ccc #sss#l11 #cC2#lss #s12#lsS #s12#lsS #cC2#lss #s12#l1s #s12#l12 #sll#l12 #scC#l22 #ScC#lls .###.#Ls ....#122 ....#233 .....###",
    "exoskeleton_leggings": ".####### .#lLLLSs .#cC1111 .#cC1222 .#s12223 .#s1S23# .#s1S2#. .#s1S2#. .#ccbC#. .#cCBC#. .#s122#. .#s122#. .#s122#. .#s123#. .#S233#. .#####..",
    "cryo_chestplate": "....#### ..##nnnn .#1#11n1 #113#1ns #122#1ns #123#3ns #113#11s #nN##12s #122#12s #123#33s #nN##11s #11##12s #12##n3s .##.#1ns ....#1Nn .....###",
    "cryo_leggings": "..###### ..#11n1s ..#122nn ..#1123n ..#1122# ..#1233# ..#nnN#. ..#nnN#. ..#122#. ..#123#. ..#122#. ..#nnN#. ..#122#. ..#123#. ..#133#. ..####..",
    "cryo_boots": "........ ........ .######. #111123# #122233# .#nnN#.. .#nnN#.. .#112#.. .#122#.. .#122#.. #11123#. #12223#. #12233#. #nnnNN#. .#####.. ........",
    "exoskeleton_boots": "........ ........ .######. #s11b2#. #s12b2#. #s12b2#. #s12b2#. #s12b2#. #s12B2#. #ccccC#. #ssssS#. #sSSSS#. #sSSSS#. #rrrrR#. .#####.. ........",
}
def drawn(kind, name):
    main, out = RAMPS[MAIN[kind]], np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(ICONS[name].split()):
        for x, k in enumerate(row + row[::-1]):
            if k == ".": continue
            color = (RAMPS["navy"][4] if kind == "cryo" else main[4] * .55) if k == "#" else main[int(k)] if k.isdigit() else RAMPS[INK[k][0]][INK[k][1]]
            out[y, x] = (*color.astype(int), 255)
    return out


def icon(suit, piece):
    name = f"{suit.kind}_{piece}"
    return drawn(suit.kind, name) if name in ICONS else front(suit, piece)


def front(suit, piece):
    """Front of the worn piece on a 16x16 grid, with a dark outline of its own colours."""
    boxes = [b for b in suit.boxes if b["piece"] == piece]
    pts = np.concatenate([p for b in boxes for p, _, _ in points(b)]); lo, hi = pts.min(0), pts.max(0)
    scale = 15 / max(hi[0] - lo[0], hi[1] - lo[1]); over = 8
    big = view(boxes, 0, 0, scale * over, (16 * over, 16 * over), (lo + hi) / 2).astype(float)
    cells = big.reshape(16, over, 16, over, 4).transpose(0, 2, 1, 3, 4).reshape(16, 16, -1, 4); out = np.zeros((16, 16, 4), np.uint8)
    # The quilted colours belong to the cryogenic suit only.
    shades = np.concatenate([RAMPS[m] for m in RAMPS if suit.kind == "cryo" or m not in ("white", "navy", "gold", "sky", "shine")])
    for y in range(16):
        for x in range(16):
            cell = cells[y, x]; solid = cell[cell[:, 3] > 0]
            if len(solid) < over * over * .45: continue
            mean = np.median(solid[:, :3], 0); mean = np.clip((mean - 110) * 1.12 + 122, 0, 255)
            out[y, x] = (*shades[np.argmin(((shades - mean) ** 2).sum(1))].astype(int), 255)
    full = out[..., 3] > 0; pad = np.pad(full, 1); inner = pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:]
    edge = full & ~inner; out[edge, :3] = (out[edge, :3] * .5).astype(np.uint8)
    return out


def write(suit):
    size, place, sheet = atlas(suit); data = dict(texture_size=size, boxes=[])
    for box in suit.boxes:
        uv = []
        for side in SIDES:
            im = box["art"][side]; x, y = place[(im.shape, im.tobytes())]; uv.append([x, y, im.shape[1], im.shape[0]])
        entry = dict(piece=box["piece"], joint=box["joint"], **{"from": [round(float(v), 3) for v in box["a"]], "to": [round(float(v), 3) for v in box["b"]]}, uv=uv)
        if box["glow"]: entry["glow"] = True
        data["boxes"].append(entry)
    tex = ASSETS / "textures"; (ASSETS / "suits").mkdir(exist_ok=True)
    lines = ",\n".join("    " + json.dumps(e, separators=(",", ":")) for e in data["boxes"])
    (ASSETS / f"suits/{suit.kind}.json").write_text(f'{{\n  "texture_size": {size},\n  "boxes": [\n{lines}\n  ]\n}}\n', encoding="utf-8", newline="\n")
    Image.fromarray(sheet).save(tex / f"entity/equipment/{suit.kind}_suit.png")
    Image.fromarray(flat_copy(suit, False)).save(tex / f"entity/equipment/humanoid/{suit.kind}.png")
    Image.fromarray(flat_copy(suit, True)).save(tex / f"entity/equipment/humanoid_leggings/{suit.kind}.png")
    for piece in PIECES: Image.fromarray(icon(suit, piece)).save(tex / f"item/{suit.kind}_{piece}.png")
    print(suit.kind, len(suit.boxes), "boxes", size)


def preview(suits, path):
    out = Image.new("RGB", (len(suits) * 2 * 430, 1020), (11, 18, 32))
    for n, suit in enumerate(suits):
        for k, yaw in enumerate((32, 148 + 64)):
            im = Image.fromarray(view(suit.boxes, yaw, 16, 21, (430, 860), np.array([0, 7, 0]))); out.paste(im, ((2 * n + k) * 430, 0), im)
        for k, piece in enumerate(PIECES):
            im = Image.fromarray(icon(suit, piece)).resize((144, 144), 0); out.paste(im, (n * 860 + 90 + k * 170, 868), im)
    out.save(path)


if __name__ == "__main__":
    suits = [scuba(), hazmat(), exoskeleton(), cryo()]
    if "--preview" in sys.argv: preview(suits, sys.argv[sys.argv.index("--preview") + 1])
    else:
        for it in suits: write(it)
