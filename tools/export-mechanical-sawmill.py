"""Export the Era I sawmill and its original pixel atlas (requires Pillow)."""
import base64
import json
import math
from pathlib import Path
import uuid

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
NAME = "mechanical_sawmill"
ATLAS_SIZE = 128
FACES = ("north", "south", "east", "west", "up", "down")
PIVOT = [8, 8, 8]


def write_json(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def asset_id(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f"quantumindustries/{NAME}/{name}"))


def paint_atlas():
    # Five-value material ramps from docs/ERA1_VISUAL_STYLE_GUIDE.md, §2.1.
    timber = ("#3a2414", "#52341e", "#6b4528", "#845735", "#9c6a43")
    wrought_iron = ("#111214", "#1c1e22", "#2b2e33", "#3e4249", "#545963")
    palettes = {
        "beam": timber,
        "end": timber,
        "oak": ["#1a0f08", "#2b1a0f", "#3d2617", "#523522", "#69462f"],
        "iron": wrought_iron,
        "steel": ["#36383b", "#4d5054", "#66696e", "#85898f", "#a8acb3"],
        "bronze": ["#2e2212", "#4a381d", "#6b532d", "#8a6e3e", "#a68952"],
        "bed": ["#0f1012", "#181a1e", "#24272c", "#33373e", "#454a54"],
        "bolt": wrought_iron,
    }
    atlas = Image.new("RGBA", (ATLAS_SIZE, ATLAS_SIZE))
    regions = {}
    for index, (name, colors) in enumerate(palettes.items()):
        x, y = (index % 4) * 32, (index // 4) * 32
        # Keep the raised rivets readable against their darker iron backing.
        tile = Image.new("RGBA", (32, 32), colors[3 if name == "bolt" else 2])
        draw = ImageDraw.Draw(tile)
        draw.line((1, 30, 30, 30), fill=colors[1], width=2)
        draw.line((1, 1, 30, 1), fill=colors[4])
        draw.line((1, 2, 1, 29), fill=colors[3])
        draw.line((30, 2, 30, 29), fill=colors[1])
        if name in ("beam", "oak"):
            for y0, offset, length in [(5, 3, 21), (9, 13, 15), (13, 3, 14), (17, 7, 21),
                                       (21, 17, 11), (24, 2, 18), (27, 13, 16)]:
                draw.line((offset, y0, offset + length, y0), fill=colors[3 if y0 % 3 else 1])
                draw.line((offset + 3, y0 + 1, offset + length - 3, y0 + 1), fill=colors[1])
            draw.polygon([(6, 15), (10, 14), (19, 15), (10, 17)], fill=colors[1])
            draw.line((9, 15, 13, 15), fill=colors[0])
        elif name == "end":
            for inset in range(4, 15, 2):
                draw.rounded_rectangle((inset, inset, 31 - inset, 31 - inset), radius=3,
                                       outline=colors[1 if inset % 4 == 0 else 3])
            draw.line((16, 15, 22, 15), fill=colors[0])
        else:
            for px, py in [(5, 8), (21, 5), (11, 17), (24, 22), (5, 25), (18, 28)]:
                draw.line((px, py, px + 4, py), fill=colors[4 if name == "bolt" else 3])
                draw.line((px + 1, py + 1, px + 3, py + 1), fill=colors[1])
            if name in ("bolt", "bronze"):
                draw.line((4, 3, 27, 3), fill=colors[2 if name == "bolt" else 3], width=2)
            draw.line((4, 28, 27, 28), fill=colors[0])
        atlas.paste(tile, (x, y))
        regions[name] = (x + 1, y + 1, x + 31, y + 31)

    # Narrow annular bands and short machining marks on a single UV projection across all blade strips.
    for y in range(64):
        for x in range(64):
            dx, dy = x - 31.5, y - 31.5
            radius, angle = math.hypot(dx, dy), math.atan2(dy, dx)
            shade = 2
            if radius > 25:
                shade = 4 if int((angle + math.pi) * 13) % 4 == 0 else 3
            elif 13 < radius < 15 or 21 < radius < 22:
                shade = 3
            elif radius < 5:
                shade = 0
            elif radius < 9 or 17 < radius < 18:
                shade = 1
            atlas.putpixel((x, y + 64), tuple(bytes.fromhex(palettes["steel"][shade][1:])) + (255,))
    return atlas, regions


def sawmill(regions):
    parts = []

    def box(name, start, end, material, group="base", *, turn=None, faces=None):
        uv = {face: regions[material] for face in FACES}
        uv.update(faces or {})
        parts.append({"name": name, "from": list(start), "to": list(end), "group": group,
                      "uv": uv, **({"rotation": turn} if turn else {})})

    for x, side in ((1.2, "west"), (12.2, "east")):
        for z, end in ((.9, "inlet"), (11.8, "outlet")):
            name = f"{side} {end}"
            box(f"{name} shoe", (x-.4, 0, z-.35), (x+3, 1.25, z+3.65), "iron")
            box(f"{name} leg", (x, 1.25, z), (x+2.6, 9.25, z+3.3), "oak",
                faces={"up": regions["end"]})
            box(f"{name} strap", (x-.22, 8.5, z-.2), (x+2.8, 10.6, z+3.5), "iron")
            for dz in (.48, 2.75):
                bx = x-.32 if side == "west" else x+2.58
                box(f"{name} rivet {dz}", (bx, 9.15, z+dz), (bx+.48, 9.84, z+dz+.62), "bolt")
        box(f"{side} lower stretcher", (x+.33, 2, 3.6), (x+2.32, 4.15, 12.35), "beam")
        for start, stop in ((.4, 4.91), (11.09, 15.6)):
            box(f"{side} apron {start}", (x+.12, 9.05, start), (x+2.48, 11.15, stop), "beam",
                faces={"north": regions["end"], "south": regions["end"]})
        box(f"{side} feed guide", (x+.05, 11.15, .08), (x+2.55, 12.95, 15.92), "oak")
        for z in (.1, 13.95):
            box(f"{side} iron guide end {z}", (x-.12, 11.5, z), (x+2.72, 13.15, z+1.95), "iron")
            box(f"{side} guide rivet {z}", (x+.98, 13.15, z+.66),
                (x+1.67, 13.42, z+1.33), "bolt")

    for z in (.55, 13.25):
        box(f"oak crossbar {z}", (1.34, 7.45, z), (14.66, 9.1, z+2.2), "beam")
    # The axle's 6x6 clearance is open through each stationary bearing.
    for x, side in ((1.05, "west"), (12.8, "east")):
        box(f"{side} bearing saddle", (x, 3.95, 4.55), (x+2.15, 5, 11.45), "iron")
        box(f"{side} bearing bridge", (x, 11, 4.55), (x+2.15, 13.15, 11.45), "iron")
        for z, end in ((4.05, "front"), (11, "rear")):
            box(f"{side} {end} bearing post", (x, 5, z), (x+2.15, 11, z+.95), "iron")
            bx = x-.2 if side == "west" else x+2.05
            box(f"{side} {end} bearing bolt", (bx, 7.55, z+.17),
                (bx+.3, 8.45, z+.77), "bolt")
        bx = x-.32 if side == "west" else x+2.15
        for y in (4.55, 11):
            box(f"{side} bronze bridge {y}", (bx, y, 5), (bx+.32, y+.45, 11), "bronze")
        for z in (4.55, 11):
            box(f"{side} bronze cheek {z}", (bx, 5, z), (bx+.32, 11, z+.45), "bronze")
    for index, (z, end, height) in enumerate([(0, .98, 12), (1.06, 2.1, 11.81),
            (2.18, 3.3, 11.59), (3.38, 4.55, 11.38), (4.63, 6.0, 11.25),
            (6.08, 7.44, 11.25), (7.52, 8.48, 11.25), (8.56, 9.92, 11.25),
            (10, 11.37, 11.25), (11.45, 12.62, 11.38), (12.7, 13.82, 11.59),
            (13.9, 14.94, 11.81), (15.02, 16, 12)]):
        for x, x1, side in ((3.25, 7.5, "west"), (8.5, 12.75, "east")):
            box(f"{side} feed roller {index}", (x, height-.9, z), (x1, height, end),
                "steel" if index in (0, 12) else "bed", "carriage")

    # An open timber arch and compact iron crown guard span the kerf over the middle of the bed.
    for z, end in ((5.45, "front"), (8.8, "rear")):
        for x, side in ((1.55, "west"), (12.45, "east")):
            box(f"{end} {side} guard column", (x, 12.75, z), (x+2, 14.65, z+1.8), "beam")
        for x, angle, side in ((3.65, 22.5, "west"), (12.35, -22.5, "east")):
            pivot = [x, 14.34, 8]
            box(f"{end} {side} knee", (x-1.6, 13.61, z), (x+1.6, 15.07, z+1.8), "beam",
                turn={"origin": pivot, "axis": "z", "angle": angle})
            box(f"{end} {side} knee clamp", (x-.42, 15.07, z-.14), (x+.42, 15.43, z+1.94), "iron",
                turn={"origin": pivot, "axis": "z", "angle": angle})
        box(f"{end} lintel", (5.0, 14.65, z), (11, 15.89, z+1.8), "beam")
    box("bent iron crown guard", (6.72, 15.37, 6.85), (9.28, 16, 9.13), "iron")
    for z in (5.9, 9.25):
        for x in (5.2, 10.1):
            box(f"guard cap rivet {x} {z}", (x, 15.89, z), (x+.7, 16, z+.65), "bolt")

    for x, name in ((0, "west"), (13.4, "east")):
        box(f"{name} 4x4 coupling", (x, 6, 6), (x+2.6, 10, 10), "iron", "rotor")
    box("continuous steel arbor", (2.6, 6.9, 6.9), (13.4, 9.1, 9.1), "steel", "rotor")
    for x in (2.42, 12.98):
        box(f"arbor thrust collar {x}", (x, 6.2, 6.2), (x+.60, 9.8, 9.8), "bronze", "rotor")
    radius = 5.77
    for row in range(-8, 8):
        y0, y1 = row * .71, (row+1) * .71
        half = round(math.sqrt(radius**2 - max(abs(y0), abs(y1))**2), 3)
        uv = (32-half*4.4, 96-y1*4.4, 32+half*4.4, 96-y0*4.4)
        box(f"blade web {row:+d}", (7.69, 8+y0, 8-half), (8.31, 8+y1, 8+half), "steel", "rotor",
            faces={"west": uv, "east": uv})
    for index in range(16):
        # Each tooth's remaining rotation is legal for the rest-pose vanilla item model.
        quadrant, step = divmod(index + 1, 4)
        angle = (step-1)*22.5
        corners = [(y, z) for y in (5.08, 6.6) for z in (-.47, .50)]
        for _ in range(quadrant):
            corners = [(-z, y) for y, z in corners]
        y0, z0 = (min(point[k] for point in corners) for k in (0, 1))
        y1, z1 = (max(point[k] for point in corners) for k in (0, 1))
        box(f"set tooth {index+1:02}", (7.6, 8+y0, 8+z0), (8.4, 8+y1, 8+z1), "steel", "rotor",
            turn={"origin": PIVOT, "axis": "x", "angle": angle} if angle else None)
    for x in (7.12, 8.31):
        box(f"blade flange {x}", (x, 6.62, 6.62), (x+.57, 9.38, 9.38), "iron", "rotor")
    box("removable crank arm", (.13, 7.44, 7.52), (.61, 8.56, 12.65), "bronze", "crank")
    box("removable timber grip", (0, 7.22, 11.72), (.72, 8.78, 13.15), "beam", "crank",
        faces={"east": regions["end"], "west": regions["end"]})
    return parts


def vanilla_element(part):
    return {"name": part["name"], "from": part["from"], "to": part["to"],
            **({"rotation": part["rotation"]} if "rotation" in part else {}),
            "faces": {face: {"uv": [round(p / 8, 5) for p in uv], "texture": "#sawmill"}
                      for face, uv in part["uv"].items()}}


def bedrock_element(part):
    a, b = part["from"], part["to"]
    cube = {"origin": [8-b[0], a[1], a[2]-8], "size": [round(high-low, 6) for low, high in zip(a, b)],
            "uv": {{"east": "west", "west": "east"}.get(face, face):
                   {"uv": [uv[0], uv[1]], "uv_size": [uv[2]-uv[0], uv[3]-uv[1]]}
                   for face, uv in part["uv"].items()}}
    if "rotation" in part:
        rotation = part["rotation"]
        x, y, z = rotation["origin"]
        cube["pivot"] = [8-x, y, z-8]
        cube["rotation"] = [rotation["angle"] * (1 if axis == "x" else -1)
                            if axis == rotation["axis"] else 0 for axis in "xyz"]
    return cube


def export():
    atlas, regions = paint_atlas()
    atlas_path = ASSETS / f"textures/block/{NAME}.png"
    atlas.save(atlas_path)
    parts = sawmill(regions)
    groups = ("base", "rotor", "carriage", "crank")
    parents = {"carriage": "base", "crank": "rotor"}
    display = json.loads((ASSETS / f"models/item/{NAME}.json").read_text())["display"]
    common = {"parent": "minecraft:block/block",
              "textures": {key: f"quantumindustries:block/{NAME}" for key in ("sawmill", "particle")},
              "display": display}
    for location, visible in (("block", ("base",)), ("item", groups[:3])):
        write_json(ASSETS / f"models/{location}/{NAME}.json", {
            **common, "elements": [vanilla_element(part) for part in parts if part["group"] in visible],
        })

    write_json(ASSETS / f"geckolib/models/block/{NAME}.geo.json", {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{NAME}", "texture_width": 128, "texture_height": 128,
                            "visible_bounds_width": 2, "visible_bounds_height": 2,
                            "visible_bounds_offset": [0, .5, 0]},
            "bones": [{"name": group, "pivot": [0, 8, 0], **({"parent": parents[group]} if group in parents else {}),
                       "cubes": [bedrock_element(part) for part in parts if part["group"] == group]}
                      for group in groups],
        }],
    })
    elements = []
    for part in parts:
        e = vanilla_element(part)
        e.pop("rotation", None)
        turn = part.get("rotation")
        elements.append({**e, "type": "cube", "uuid": asset_id(part["name"]), "box_uv": False, "autouv": 0,
                         "origin": turn["origin"] if turn else PIVOT,
                         "rotation": [turn["angle"] if turn and turn["axis"] == axis else 0 for axis in "xyz"],
                         "faces": {face: {"uv": uv, "texture": 0} for face, uv in part["uv"].items()}})

    def group_node(group):
        return {"name": group, "origin": PIVOT, "uuid": asset_id(group), "export": True, "isOpen": True,
                "children": [e["uuid"] for e, part in zip(elements, parts) if part["group"] == group]
                + [group_node(child) for child, parent in parents.items() if parent == group]}

    write_json(ROOT / f"design/mechanical/{NAME}.bbmodel", {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": NAME, "resolution": {"width": 128, "height": 128}, "elements": elements,
        "outliner": [group_node(group) for group in groups if group not in parents], "display": display,
        "textures": [{"name": atlas_path.name, "folder": "block", "namespace": "quantumindustries",
                      "id": "0", "width": 128, "height": 128, "uv_width": 128, "uv_height": 128, "particle": True,
                      "source": "data:image/png;base64," + base64.b64encode(atlas_path.read_bytes()).decode()}],
    })
    manifest_path = ASSETS / "mechanical/parts.json"
    manifest = json.loads(manifest_path.read_text())
    manifest[NAME] = [{k: v for k, v in part.items() if k != "uv"} for part in parts]
    write_json(manifest_path, manifest)


if __name__ == "__main__":
    export()
