"""Export the mechanical sawmill from its Blockbench project."""
import base64
import json
import runpy
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
NAME = "mechanical_sawmill"
PARENTS = {"carriage": "base", "crank": "rotor"}
moving_cube = runpy.run_path(str(Path(__file__).with_name("export-workshop.py")))["moving_cube"]


def write_json(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")


def baked(cube):
    axis = next((i for i, angle in enumerate(cube.get("rotation", ())) if angle), None)
    turn = {} if axis is None else {"rotation": {
        "origin": cube["origin"], "axis": "xyz"[axis], "angle": cube["rotation"][axis]}}
    return {"name": cube["name"], "from": cube["from"], "to": cube["to"], **turn}


def export():
    project = json.loads((ROOT / f"design/mechanical/{NAME}.bbmodel").read_text(encoding="utf-8"))
    names = {group["uuid"]: group["name"] for group in project["groups"]}
    owner = {cube: names[entry["uuid"]] for entry in project["outliner"] for cube in entry["children"]}
    parts = [(owner[cube["uuid"]], cube) for cube in project["elements"]]
    size = project["resolution"]["width"]
    texture, = project["textures"]
    (ASSETS / f"textures/block/{NAME}.png").write_bytes(base64.b64decode(texture["source"].split(",", 1)[1]))
    common = {"parent": "minecraft:block/block",
              "textures": {key: f"quantumindustries:block/{NAME}" for key in ("sawmill", "particle")},
              "display": project["display"]}
    for location, visible in (("block", ("base",)), ("item", ("base", "rotor", "carriage"))):
        write_json(ASSETS / f"models/{location}/{NAME}.json", {**common, "elements": [
            {**baked(cube), "faces": {side: {"uv": [v * 16 / size for v in face["uv"]], "texture": "#sawmill"}
                                      for side, face in cube["faces"].items()}}
            for group, cube in parts if group in visible]})
    write_json(ASSETS / f"geckolib/models/block/{NAME}.geo.json", {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{NAME}", "texture_width": size, "texture_height": size,
                            "visible_bounds_width": 2, "visible_bounds_height": 2,
                            "visible_bounds_offset": [0, .5, 0]},
            "bones": [{"name": name, "pivot": [0, 8, 0],
                       **({"parent": PARENTS[name]} if name in PARENTS else {}),
                       "cubes": [moving_cube(cube) for group, cube in parts if group == name]}
                      for name in names.values()],
        }],
    })
    manifest_path = ASSETS / "mechanical/parts.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    manifest[NAME] = [{**baked(cube), "group": group} for group, cube in parts]
    write_json(manifest_path, manifest)


if __name__ == "__main__":
    export()
