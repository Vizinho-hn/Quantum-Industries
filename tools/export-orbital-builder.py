"""Export the unrotated Blockbench builder and its articulated hierarchy for the native QKS loader."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "design/industrial/orbital_builder.bbmodel"
TARGET = ROOT / "src/main/resources/assets/quantumindustries/geckolib/models/block/orbital_builder.geo.json"


def cube(element):
    start, end = element["from"], element["to"]
    size = [b - a for a, b in zip(start, end, strict=True)]
    if min(size) <= 0 or any(element.get("rotation", [])):
        raise ValueError(f"Expected a positive, unrotated cuboid: {element['name']}")
    faces = {}
    for side, face in element["faces"].items():
        x, y, u, v = face["uv"]
        if face.get("texture") != 0 or face.get("rotation", 0) or not (0 <= x < u <= 128 and 0 <= y < v <= 128):
            raise ValueError(f"Invalid UV for {element['name']} / {side}")
        faces[side] = {"uv": [x, y], "uv_size": [u - x, v - y]}
    return {"origin": [-end[0], start[1], start[2]], "size": size, "uv": faces}


def export():
    model = json.loads(SOURCE.read_text(encoding="utf-8-sig"))
    elements = {e["uuid"]: e for e in model["elements"]}
    groups = {g["uuid"]: g for g in model["groups"]}
    bones = []

    def visit(node, parent=None):
        group = groups[node["uuid"]]
        x, y, z = group["origin"]
        if any(group.get("rotation", [])):
            raise ValueError("Bone rotations are animated in OrbitalBuilder")
        bone = {"name": group["name"], "pivot": [-x, y, z], "cubes": []}
        if parent:
            bone["parent"] = parent
        bones.append(bone)
        for child in node["children"]:
            if isinstance(child, str):
                bone["cubes"].append(cube(elements.pop(child)))
            else:
                visit(child, bone["name"])

    for node in model["outliner"]:
        visit(node)
    if elements:
        raise ValueError("Every cuboid must belong to an animated group")
    description = {"identifier": "geometry.orbital_builder", "texture_width": 128, "texture_height": 128}
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": description, "bones": bones}]}


if __name__ == "__main__":
    TARGET.write_text(json.dumps(export(), separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
    print(TARGET)
