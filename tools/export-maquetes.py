#!/usr/bin/env python3
"""Refresh the standalone viewer from the blueprints test scene, without a Minecraft save."""
import argparse
from base64 import b64encode
from collections import Counter
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
VIEWER = ROOT / "docs/maquetes.html"
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
LANG = json.loads((ASSETS / "lang/pt_br.json").read_text(encoding="utf-8"))
DIRECTIONS = ("north", "east", "south", "west")
VANILLA = {
    "polished_blackstone_bricks": "Tijolos de pedra-negra polida",
    "glass": "Vidro",
    "obsidian": "Obsidiana",
    "purpur_block": "Bloco de púrpura",
    "end_stone_bricks": "Tijolos de pedra do End",
}
STRUCTURES = (
    "matrioshka_brain", "fusion_plant", "synchrotron", "positron_trap", "cabinet_console",
    "fission_plant", "core_reactor", "crystal_reactor", "geothermal_plant", "dispatch_yard",
    "isotope_cascade", "precision_line", "sorption_column", "reconstruction_chamber", "calibration_chamber",
)
PALETTE = {
    "#7790ad": {"plasma_wall", "invar_frame", "orbital_truss", "kiln_casing", "polished_blackstone_bricks"},
    "#f49c59": {"trap_solenoid", "toroidal_coil", "rf_cavity", "light_bus", "tokamak_solenoid", "phase_coil", "orbital_processor"},
    "#51baf0": {"cooling_fin", "orbital_radiator", "heat_loop", "radiator_vane"},
    "#5688bb": {"collector_wing", "containment_band", "pulse_guide"},
    "#b699d7": {"quantum_computer", "coordinator_core", "vacuum_cell", "optical_cradle"},
}


def name(item):
    namespace, key = item.split(":")
    return VANILLA[key] if namespace == "minecraft" else LANG[f"block.{namespace}.{key}"]


def color(item):
    block = item.split(":")[1]
    if block.endswith(("inlet", "outlet", "return", "socket")):
        return "#67d7b1"
    return next((ink for ink, group in PALETTE.items() if block in group), "#c1d6e1")


def version(path):
    """Normalise to north and retain even the air cells required by the server."""
    front, *lines = path.read_text(encoding="utf-8").splitlines()
    turns = DIRECTIONS.index(front)
    occupied = {(0, 0, 0)}
    ids, caps, cells, air = {}, {}, [], []
    required, extras = Counter(), Counter()
    for line in lines:
        x, y, z, item, facing, optional, stack = line.split()
        x, y, z, stack = int(x), int(y), int(z), int(stack)
        for _ in range(turns):
            x, z = z, -x
        if y < 0 or (x, y, z) in occupied or optional not in ("0", "1"):
            raise ValueError(f"Invalid position or flag in {path}: {line}")
        occupied.add((x, y, z))
        if item == "minecraft:air":
            air.append([x, y, z])
            continue
        if stack < 1 or caps.setdefault(item, stack) != stack:
            raise ValueError(f"Invalid stack size in {path}: {line}")
        index = ids.setdefault(item, len(ids))
        face = (DIRECTIONS.index(facing) - turns) % 4 if facing != "-" else -1
        (extras if int(optional) else required)[index] += 1
        cells.append([x, y, z, index, face, int(optional)])
    bounds = [[min(axis), max(axis)] for axis in zip(*occupied)]
    materials = [[name(key), color(key), required[i], extras[i], caps[key], key] for key, i in ids.items()]
    return dict(blocks=sum(required.values()), options=sum(extras.values()), bounds=bounds,
                cells=cells, air=air, materials=materials)


def miniatures(keys):
    """Only our own static models. Keep vanilla pieces schematic and the PNGs byte-for-byte."""
    files, models = {}, {}
    for key in sorted(keys):
        if not re.fullmatch("[a-z0-9_]+", key):
            raise ValueError(f"Unexpected part {key}")
        # Inventory models include the moving parts at rest. Several block models are just the base.
        for kind in ("item", "block"):
            path = ASSETS / f"models/{kind}/{key}.json"
            if path.exists():
                model = json.loads(path.read_text(encoding="utf-8"))
                if model.get("elements"):
                    break
        else:
            raise ValueError(f"No static model for {key}")
        parts = []
        for element in model["elements"]:
            rot = element.get("rotation")
            if rot:
                if set(rot) != {"axis", "angle", "origin"}:
                    raise ValueError(f"Unsupported rotation in {path}")
                rot = ["xyz".index(rot["axis"]), rot["angle"], *rot["origin"]]
            part = [*element["from"], *element["to"], rot]
            for side in (*DIRECTIONS, "up", "down"):
                face = element["faces"][side]
                if set(face) != {"uv", "texture"}:
                    raise ValueError(f"Unsupported face in {path}")
                tex = model["textures"][face["texture"].removeprefix("#")]
                sprite = tex["sprite"] if isinstance(tex, dict) else tex
                if not re.fullmatch("quantumindustries:block/[a-z0-9_]+", sprite):
                    raise ValueError(f"Only local block textures are supported. Found {sprite} in {path}")
                part.append([files.setdefault(sprite, len(files)), *face["uv"]])
            parts.append(part)
        models[key] = parts
    images = []
    for sprite in files:
        path = ASSETS / "textures" / (sprite.split(":")[1] + ".png")
        if path.with_suffix(".png.mcmeta").exists():
            raise ValueError(f"Unsupported animated texture {path}")
        images.append(b64encode(path.read_bytes()).decode("ascii"))
    return dict(parts=models, images=images)


def embed(document, key, records):
    marker = f'<script id="{key}" type="application/json">'
    before, after = document.split(marker)
    _, tail = after.split("</script>", 1)
    return before + marker + "\n" + records.replace("<", r"\u003c") + "\n    </script>" + tail


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="assembly-plans directory from the blueprints scene")
    parser.add_argument("--check", action="store_true", help="fail if the embedded plans are outdated")
    args = parser.parse_args()
    rows = []
    parts = set(STRUCTURES)
    consumed = set()
    for key in STRUCTURES:
        paths = sorted(args.directory.glob(f"{key}_[0-9].txt"))
        if len(paths) not in (1, 3) or any(path.stem != f"{key}_{i}" for i, path in enumerate(paths)):
            raise SystemExit(f"Missing or unexpected tiers for {key}")
        consumed.update(paths)
        entry = dict(id=key, title=name("quantumindustries:" + key), versions=[version(p) for p in paths])
        parts.update(item[5].split(":")[1] for v in entry["versions"] for item in v["materials"]
                     if item[5].startswith("quantumindustries:"))
        rows.append(json.dumps(entry, ensure_ascii=False, separators=(",", ":")))
    if len(consumed) != 39 or consumed != set(args.directory.glob("*.txt")):
        raise SystemExit("Unexpected drawings. Check the structure list and the viewer labels.")
    document = VIEWER.read_text(encoding="utf-8")
    models = miniatures(parts)
    assets = json.dumps(models, separators=(",", ":"))
    updated = embed(document, "pecas", assets)
    updated = embed(updated, "plantas", "[\n" + ",\n".join(rows) + "\n]")
    if args.check:
        if updated != document:
            raise SystemExit("Offline viewer is stale. Run the command without --check to update it.")
    else:
        VIEWER.write_text(updated, encoding="utf-8")
    print(f"OK · {len(rows)} structures, {len(consumed)} layouts, {len(parts)} local models")


if __name__ == "__main__":
    main()
