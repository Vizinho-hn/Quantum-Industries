#!/usr/bin/env python3
"""Confira um piloto .bbmodel da oficina ou um .geo.json autoral sem alterar arquivos."""
import argparse
import json
from pathlib import Path

from folha import check_png, check_sheet
from pecas import check_cube, vector
from tamanho import check_atlas


def inspect_model(path, texture=None):
    model = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(model, dict):
        raise ValueError("esperado objeto JSON")
    workshop = path.suffix == ".bbmodel"
    if workshop:
        if texture:
            raise ValueError("o .bbmodel já contém a textura")
        check_atlas(model["resolution"]["width"], model["resolution"]["height"], 64)
        check_sheet(model["textures"])
        for group in model["groups"]:
            vector(group["origin"])
            if any(vector(group.get("rotation", (0, 0, 0)))):
                raise ValueError(f"grupo rotacionado na oficina: {group['name']}")
        cubes = model["elements"]
    elif path.name.endswith(".geo.json"):
        cubes = []
        for geometry in model["minecraft:geometry"]:
            desc = geometry["description"]
            check_atlas(desc["texture_width"], desc["texture_height"], 128)
            for bone in geometry["bones"]:
                if any(vector(bone.get("rotation", (0, 0, 0)))) or "pivot" in bone:
                    vector(bone["pivot"])
                cubes.extend(bone.get("cubes", []))
        if texture:
            check_png(texture.read_bytes(), 128)
    else:
        raise ValueError("use um .bbmodel ou .geo.json")
    if not cubes:
        raise ValueError("modelo sem cubos")
    for index, cube in enumerate(cubes, 1):
        if not isinstance(cube, dict):
            raise ValueError(f"cubo {index} inválido")
        try:
            check_cube(cube, workshop=workshop)
        except (ValueError, TypeError, KeyError) as error:
            raise ValueError(f"cubo {index} ({cube.get('name', '?')}): {error}") from error
    return len(cubes)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("model", type=Path)
    parser.add_argument("--textura", type=Path, help="PNG externo do .geo.json")
    args = parser.parse_args()
    try:
        count = inspect_model(args.model, args.textura)
    except ModuleNotFoundError:
        parser.error("ative o ambiente com 'source tools/quantum-headless.sh' para ler PNGs com Pillow")
    except (OSError, KeyError, TypeError, ValueError, OverflowError, SyntaxError) as error:
        parser.error(f"{args.model}: {error}")
    print(f"{args.model}: {count} cubos validados")


if __name__ == "__main__":
    main()
