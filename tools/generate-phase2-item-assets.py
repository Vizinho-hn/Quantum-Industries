#!/usr/bin/env python3
"""Generate 16x16 RGBA pixel-art sprites and item/model JSONs for the 11 Phase 2 intermediate items."""
import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"


def h(color: str) -> tuple[int, int, int, int]:
    c = color.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), 255)


def write_item_jsons(name: str) -> None:
    items_dir = ASSETS / "items"
    models_dir = ASSETS / "models/item"
    items_dir.mkdir(parents=True, exist_ok=True)
    models_dir.mkdir(parents=True, exist_ok=True)
    (items_dir / f"{name}.json").write_text(
        json.dumps({"model": {"type": "minecraft:model", "model": f"quantumindustries:item/{name}"}}, indent=2) + "\n",
        encoding="utf-8",
    )
    (models_dir / f"{name}.json").write_text(
        json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"quantumindustries:item/{name}"}}, indent=2) + "\n",
        encoding="utf-8",
    )


def make_sprites() -> None:
    tex_dir = ASSETS / "textures/item"
    tex_dir.mkdir(parents=True, exist_ok=True)

    # 1. ceramic_insulator: ribbed porcelain spool with brass end caps
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([5, 1, 10, 2], fill=h("#b87d4b"))
    d.rectangle([5, 13, 10, 14], fill=h("#8f592c"))
    d.rectangle([4, 3, 11, 5], fill=h("#e8dfd1"), outline=h("#8a7e6e"))
    d.rectangle([5, 6, 10, 7], fill=h("#cfc3b2"))
    d.rectangle([4, 8, 11, 10], fill=h("#e8dfd1"), outline=h("#8a7e6e"))
    d.rectangle([5, 11, 10, 12], fill=h("#cfc3b2"))
    d.line([5, 4, 5, 9], fill=h("#fffaf0"))
    img.save(tex_dir / "ceramic_insulator.png")
    write_item_jsons("ceramic_insulator")

    # 2. steel_bearing: steel outer ring, bronze cage, shiny steel balls
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([2, 2, 13, 13], fill=h("#7c8591"), outline=h("#2b3036"))
    d.ellipse([4, 4, 11, 11], fill=h("#b57c43"), outline=h("#4a3118"))
    d.ellipse([6, 6, 9, 9], fill=(0, 0, 0, 0), outline=h("#2b3036"))
    for px, py in [(7, 3), (12, 7), (7, 12), (3, 7)]:
        d.point((px, py), fill=h("#e5ebf2"))
    img.save(tex_dir / "steel_bearing.png")
    write_item_jsons("steel_bearing")

    # 3. industrial_piston: heavy steel cylinder + bronze collar + polished rod
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([6, 1, 9, 6], fill=h("#cfd6de"), outline=h("#3a4047"))
    d.rectangle([4, 2, 11, 3], fill=h("#9aa3ad"), outline=h("#2b3036"))
    d.rectangle([3, 6, 12, 13], fill=h("#4d545e"), outline=h("#1c2026"))
    d.rectangle([3, 7, 12, 8], fill=h("#c77b43"))
    d.line([4, 9, 4, 12], fill=h("#848e99"))
    img.save(tex_dir / "industrial_piston.png")
    write_item_jsons("industrial_piston")

    # 4. basic_circuit_board: dark green/ebonite PCB with copper/electrum traces & redstone chip
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], fill=h("#244a38"), outline=h("#10241b"))
    d.line([3, 4, 6, 4], fill=h("#e3b857"))
    d.line([9, 11, 12, 11], fill=h("#e3b857"))
    d.line([4, 4, 4, 11], fill=h("#c77b43"))
    d.rectangle([6, 6, 9, 9], fill=h("#1f2428"), outline=h("#9aa3ad"))
    d.rectangle([7, 7, 8, 8], fill=h("#d93829"))
    for px in (4, 7, 10):
        d.point((px, 13), fill=h("#f5d16c"))
    img.save(tex_dir / "basic_circuit_board.png")
    write_item_jsons("basic_circuit_board")

    # 5. molten_salt_mix: crucible dish/pile with glowing amber-white salt & fluorite crystal flecks
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(3, 11), (6, 5), (10, 5), (13, 11), (11, 13), (5, 13)], fill=h("#d98b38"), outline=h("#4a250d"))
    d.polygon([(5, 10), (7, 6), (9, 6), (11, 10)], fill=h("#ffd470"))
    d.point((6, 9), fill=h("#7ee8dd"))
    d.point((10, 9), fill=h("#e6f2f0"))
    d.point((8, 7), fill=h("#fff8dc"))
    img.save(tex_dir / "molten_salt_mix.png")
    write_item_jsons("molten_salt_mix")

    # 6. lead_steel_shielding: thick layered lead-steel armor plate with corner bolts
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], fill=h("#484f59"), outline=h("#181b20"))
    d.rectangle([3, 3, 12, 12], fill=h("#656e7a"), outline=h("#2d3238"))
    d.line([4, 11, 11, 4], fill=h("#343942"), width=2)
    for rx, ry in [(3, 3), (12, 3), (3, 12), (12, 12)]:
        d.point((rx, ry), fill=h("#b8c2cc"))
    img.save(tex_dir / "lead_steel_shielding.png")
    write_item_jsons("lead_steel_shielding")

    # 7. uranium_pellet: dark sintered UO2 cylinder with subtle emerald-lime rim
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([4, 3, 11, 12], fill=h("#2b362b"), outline=h("#111711"))
    d.ellipse([4, 2, 11, 5], fill=h("#59854c"), outline=h("#192618"))
    d.line([5, 6, 5, 11], fill=h("#73b35f"))
    d.rectangle([6, 7, 9, 10], fill=h("#41593c"))
    img.save(tex_dir / "uranium_pellet.png")
    write_item_jsons("uranium_pellet")

    # 8. quantum_control_module: titanium housing + optic mint core + platinum pins
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([2, 2, 13, 13], fill=h("#122738"), outline=h("#071018"))
    d.rectangle([3, 3, 12, 12], outline=h("#2c7d96"))
    d.rectangle([5, 5, 10, 10], fill=h("#091822"), outline=h("#4fd1c5"))
    d.rectangle([6, 6, 9, 9], fill=h("#5eead4"))
    for px in (4, 7, 11):
        d.point((px, 1), fill=h("#e5ebf2"))
        d.point((px, 14), fill=h("#e5ebf2"))
    img.save(tex_dir / "quantum_control_module.png")
    write_item_jsons("quantum_control_module")

    # 9. vacuum_tube: tinted glass cylinder with invar collars & glowing filament
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([4, 1, 11, 3], fill=h("#5a636e"), outline=h("#1d2126"))
    d.rectangle([4, 12, 11, 14], fill=h("#5a636e"), outline=h("#1d2126"))
    d.rectangle([4, 4, 11, 11], fill=h("#1d3142"), outline=h("#6394ad"))
    d.line([7, 5, 7, 10], fill=h("#67e8f9"))
    d.line([8, 6, 8, 9], fill=h("#e0f7ff"))
    img.save(tex_dir / "vacuum_tube.png")
    write_item_jsons("vacuum_tube")

    # 10. superconducting_coil: cryo-blue/mint heavy toroidal coil with platinum terminals
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([2, 3, 13, 12], fill=h("#256d85"), outline=h("#0c2430"))
    d.ellipse([5, 5, 10, 10], fill=(0, 0, 0, 0), outline=h("#67e8f9"))
    for x in (4, 7, 10):
        d.line([x, 3, x, 5], fill=h("#a5f3fc"))
        d.line([x, 10, x, 12], fill=h("#a5f3fc"))
    d.rectangle([1, 7, 3, 8], fill=h("#e5ebf2"))
    d.rectangle([12, 7, 14, 8], fill=h("#e5ebf2"))
    img.save(tex_dir / "superconducting_coil.png")
    write_item_jsons("superconducting_coil")

    # 11. magnetic_containment_cell: refractory frame + cyan magnetic rings + hollow plasma core
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([3, 1, 12, 14], fill=h("#283038"), outline=h("#101418"))
    d.rectangle([4, 3, 11, 12], fill=h("#0e1f2d"), outline=h("#4fd1c5"))
    d.rectangle([5, 5, 10, 10], fill=h("#1a4f5e"))
    d.rectangle([6, 6, 9, 9], fill=h("#fb7185"))
    d.rectangle([7, 7, 8, 8], fill=h("#ffe4e6"))
    img.save(tex_dir / "magnetic_containment_cell.png")
    write_item_jsons("magnetic_containment_cell")


if __name__ == "__main__":
    make_sprites()
    print("Generated 11 Phase 2 item sprites and JSONs.")
