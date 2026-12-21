#!/usr/bin/env python3
"""Generate deterministic 64x64 Blockbench models, item sprites, blockstates, and item definitions for the Particle Accelerator."""
import base64
import io
import json
import uuid
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
DESIGN = ROOT / "design/industrial"

# Section D advanced dark-metal + single cyan accent palette
PALETTE = {
    "gun_dark": (28, 34, 40, 255),
    "gun_mid": (46, 55, 64, 255),
    "gun_light": (72, 84, 96, 255),
    "gun_hi": (98, 112, 126, 255),
    "ebonite": (20, 24, 29, 255),
    "ebonite_hi": (35, 41, 48, 255),
    "invar_dark": (84, 96, 94, 255),
    "invar": (122, 138, 134, 255),
    "invar_hi": (156, 173, 168, 255),
    "copper_dark": (140, 74, 43, 255),
    "copper": (184, 107, 67, 255),
    "copper_hi": (226, 157, 112, 255),
    "brass": (196, 158, 78, 255),
    "brass_dark": (138, 110, 51, 255),
    "cyan_dark": (28, 120, 136, 255),
    "cyan": (44, 198, 218, 255),
    "cyan_hi": (152, 248, 255, 255),
    "screen_bg": (14, 28, 36, 255),
    "amethyst": (176, 108, 224, 255),
    "amethyst_hi": (218, 170, 250, 255),
    "quartz": (226, 222, 214, 255),
    "quartz_hi": (248, 245, 240, 255),
}


def deterministic_uuid(seed: str) -> str:
    return str(uuid.uuid5(uuid.NAMESPACE_DNS, f"quantumindustries.accel.{seed}"))


def fill_rect(img: Image.Image, x0: int, y0: int, w: int, h: int, color: tuple[int, int, int, int]):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            if 0 <= x < img.width and 0 <= y < img.height:
                img.putpixel((x, y), color)


def border_rect(img: Image.Image, x0: int, y0: int, w: int, h: int,
                inner: tuple[int, int, int, int], edge: tuple[int, int, int, int],
                hi: tuple[int, int, int, int] | None = None):
    fill_rect(img, x0, y0, w, h, edge)
    if w > 2 and h > 2:
        fill_rect(img, x0 + 1, y0 + 1, w - 2, h - 2, inner)
    if hi is not None and w > 2 and h > 2:
        for x in range(x0 + 1, x0 + w - 1):
            img.putpixel((x, y0 + 1), hi)
        for y in range(y0 + 1, y0 + h - 1):
            img.putpixel((x0 + 1, y), hi)


def to_base64_png(img: Image.Image) -> str:
    buf = io.BytesIO()
    img.save(buf, format="PNG", optimize=False)
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")


def make_cube(name: str, frm: list[float], to: list[float], face_uvs: dict[str, list[int]],
              origin: list[float] | None = None) -> dict:
    return {
        "name": name,
        "from": frm,
        "to": to,
        "faces": {side: {"uv": uv, "texture": 0} for side, uv in face_uvs.items()},
        "type": "cube",
        "uuid": deterministic_uuid(f"cube:{name}:{frm}:{to}"),
        "box_uv": False,
        "autouv": 0,
        "origin": origin or [8, 8, 8],
    }


def uniform_uv(u0: int, v0: int, frm: list[float], to: list[float]) -> dict[str, list[int]]:
    dx = int(round((to[0] - frm[0]) * 2))
    dy = int(round((to[1] - frm[1]) * 2))
    dz = int(round((to[2] - frm[2]) * 2))
    return {
        "north": [u0, v0, u0 + dx, v0 + dy],
        "south": [u0, v0, u0 + dx, v0 + dy],
        "east": [u0, v0, u0 + dz, v0 + dy],
        "west": [u0, v0, u0 + dz, v0 + dy],
        "up": [u0, v0, u0 + dx, v0 + dz],
        "down": [u0, v0, u0 + dx, v0 + dz],
    }


def build_bbmodel(name: str, img: Image.Image, groups_spec: list[tuple[str, list[float], list[dict]]]) -> dict:
    elements = []
    groups = []
    outliner = []
    for idx, (gname, gorigin, cubes) in enumerate(groups_spec):
        guuid = deterministic_uuid(f"{name}:group:{gname}")
        groups.append({
            "name": gname,
            "uuid": guuid,
            "export": True,
            "locked": False,
            "scope": 0,
            "selected": False,
            "visibility": True,
            "_static": {"properties": {}, "temp_data": {}},
            "name_regex": None,
            "origin": gorigin,
            "rotation": [0, 0, 0],
            "color": idx,
            "children": [],
            "reset": False,
            "shade": True,
            "mirror_uv": False,
            "autouv": 0,
            "isOpen": False,
            "primary_selected": False,
        })
        children = []
        for cube in cubes:
            elements.append(cube)
            children.append(cube["uuid"])
        outliner.append({"uuid": guuid, "isOpen": False, "children": children})

    return {
        "meta": {"format_version": "5.0", "backup": None, "model_format": "java_block", "box_uv": False},
        "name": name,
        "parent": "minecraft:block/block",
        "java_block_version": "1.21.11",
        "ambientocclusion": True,
        "front_gui_light": False,
        "visible_box": [1, 1, 0],
        "variable_placeholders": "",
        "multi_file_ruleset": "",
        "variable_placeholder_buttons": [],
        "unhandled_root_fields": {},
        "resolution": {"width": 64, "height": 64},
        "elements": elements,
        "groups": groups,
        "outliner": outliner,
        "textures": [{
            "name": f"{name}.png",
            "path": "",
            "relative_path": "",
            "folder": "block",
            "namespace": "quantumindustries",
            "id": "atlas",
            "group": "",
            "scope": 0,
            "width": 64,
            "height": 64,
            "uv_width": 64,
            "uv_height": 64,
            "particle": True,
            "use_as_default": False,
            "layers_enabled": False,
            "sync_to_project": "",
            "file_format": "png",
            "render_mode": "default",
            "render_sides": "auto",
            "wrap_mode": "limited",
            "pbr_channel": "color",
            "fps": 7,
            "force_translucent": False,
            "frame_time": 1,
            "frame_order_type": "loop",
            "frame_order": "",
            "frame_interpolate": False,
            "visible": True,
            "internal": True,
            "saved": False,
            "uuid": deterministic_uuid(f"{name}:texture"),
            "source": to_base64_png(img),
        }],
        "display": {
            "gui": {"rotation": [26, 212, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
        },
    }


def generate_particle_accelerator():
    img = Image.new("RGBA", (64, 64), PALETTE["gun_mid"])
    # (0, 0, 32, 32): gunmetal base & deck
    border_rect(img, 0, 0, 32, 32, PALETTE["gun_mid"], PALETTE["gun_dark"], PALETTE["gun_light"])
    # (32, 0, 32, 32): ebonite panel + cyan screen frame
    border_rect(img, 32, 0, 32, 32, PALETTE["ebonite"], PALETTE["gun_dark"], PALETTE["ebonite_hi"])
    border_rect(img, 36, 4, 20, 10, PALETTE["screen_bg"], PALETTE["cyan_dark"], PALETTE["cyan"])
    # (0, 32, 32, 32): invar trim & brass
    border_rect(img, 0, 32, 32, 32, PALETTE["invar"], PALETTE["invar_dark"], PALETTE["invar_hi"])
    # (32, 32, 16, 16): copper coil
    border_rect(img, 32, 32, 16, 16, PALETTE["copper"], PALETTE["copper_dark"], PALETTE["copper_hi"])
    for y in range(34, 46, 3):
        fill_rect(img, 33, y, 14, 1, PALETTE["copper_hi"])
    # (48, 32, 16, 16): cyan emitter glow
    border_rect(img, 48, 32, 16, 16, PALETTE["cyan"], PALETTE["cyan_dark"], PALETTE["cyan_hi"])
    # (32, 48, 16, 16): brass bezel
    border_rect(img, 32, 48, 16, 16, PALETTE["brass"], PALETTE["brass_dark"], PALETTE["brass"])

    console_cubes = [
        make_cube("plinth", [0, 0, 0], [16, 2, 16], uniform_uv(0, 0, [0, 0, 0], [16, 2, 16])),
        make_cube("body", [1, 2, 2], [15, 10, 15], uniform_uv(0, 0, [1, 2, 2], [15, 10, 15])),
        make_cube("front_panel", [1, 2, 1], [15, 10, 2], {
            "north": [32, 0, 60, 16], "south": [32, 0, 60, 16],
            "east": [32, 0, 34, 16], "west": [32, 0, 34, 16],
            "up": [32, 0, 60, 2], "down": [32, 0, 60, 2],
        }),
        make_cube("screen_bezel", [3, 4, 0.5], [13, 9, 1], {
            "north": [36, 4, 56, 14], "south": [36, 4, 56, 14],
            "east": [36, 4, 37, 14], "west": [36, 4, 37, 14],
            "up": [36, 4, 56, 5], "down": [36, 4, 56, 5],
        }),
        make_cube("led_q1", [2, 2.5, 0.5], [4, 3.5, 1], uniform_uv(48, 32, [2, 2.5, 0.5], [4, 3.5, 1])),
        make_cube("led_q2", [5, 2.5, 0.5], [7, 3.5, 1], uniform_uv(48, 32, [5, 2.5, 0.5], [7, 3.5, 1])),
        make_cube("led_q3", [9, 2.5, 0.5], [11, 3.5, 1], uniform_uv(48, 32, [9, 2.5, 0.5], [11, 3.5, 1])),
        make_cube("led_q4", [12, 2.5, 0.5], [14, 3.5, 1], uniform_uv(48, 32, [12, 2.5, 0.5], [14, 3.5, 1])),
        make_cube("top_deck", [0, 10, 0], [16, 11, 16], uniform_uv(0, 32, [0, 10, 0], [16, 11, 16])),
        make_cube("pedestal_ring", [5, 11, 5], [11, 12.5, 11], uniform_uv(32, 48, [5, 11, 5], [11, 12.5, 11])),
    ]

    # Moving emitter group rotating around [8, 12.5, 8], max XZ radius <= 4 (bounds 4..12)
    emitter_cubes = [
        make_cube("emitter_hub", [6.5, 12.5, 6.5], [9.5, 15.5, 9.5], uniform_uv(32, 32, [6.5, 12.5, 6.5], [9.5, 15.5, 9.5]), [8, 12.5, 8]),
        make_cube("arm_north", [7, 13, 4], [9, 14.5, 6.5], uniform_uv(48, 32, [7, 13, 4], [9, 14.5, 6.5]), [8, 12.5, 8]),
        make_cube("arm_south", [7, 13, 9.5], [9, 14.5, 12], uniform_uv(48, 32, [7, 13, 9.5], [9, 14.5, 12]), [8, 12.5, 8]),
        make_cube("arm_west", [4, 13, 7], [6.5, 14.5, 9], uniform_uv(48, 32, [4, 13, 7], [6.5, 14.5, 9]), [8, 12.5, 8]),
        make_cube("arm_east", [9.5, 13, 7], [12, 14.5, 9], uniform_uv(48, 32, [9.5, 13, 7], [12, 14.5, 9]), [8, 12.5, 8]),
    ]

    bb = build_bbmodel("particle_accelerator", img, [
        ("console", [8, 8, 8], console_cubes),
        ("emitter", [8, 12.5, 8], emitter_cubes),
    ])
    (DESIGN / "particle_accelerator.bbmodel").write_text(json.dumps(bb, indent=2) + "\n", encoding="utf-8")


def generate_accelerator_guide():
    img = Image.new("RGBA", (64, 64), PALETTE["gun_mid"])
    border_rect(img, 0, 0, 32, 32, PALETTE["gun_mid"], PALETTE["gun_dark"], PALETTE["gun_light"])
    border_rect(img, 32, 0, 32, 32, PALETTE["invar"], PALETTE["invar_dark"], PALETTE["invar_hi"])
    border_rect(img, 0, 32, 32, 32, PALETTE["copper"], PALETTE["copper_dark"], PALETTE["copper_hi"])
    for x in range(2, 30, 4):
        fill_rect(img, x, 33, 2, 30, PALETTE["copper_hi"])
    border_rect(img, 32, 32, 32, 32, PALETTE["cyan"], PALETTE["cyan_dark"], PALETTE["cyan_hi"])

    frame_cubes = [
        # Left and right flush end flanges (X=0..1 and X=15..16, YZ=3..13)
        make_cube("flange_west", [0, 3, 3], [1, 13, 13], uniform_uv(32, 0, [0, 3, 3], [1, 13, 13])),
        make_cube("flange_east", [15, 3, 3], [16, 13, 13], uniform_uv(32, 0, [15, 3, 3], [16, 13, 13])),
        # Main vacuum beamline tube (segmented between coils so cubes never overlap)
        make_cube("tube_west", [1, 4, 4], [3, 12, 12], uniform_uv(0, 0, [1, 4, 4], [3, 12, 12])),
        make_cube("tube_mid", [6, 4, 4], [10, 12, 12], uniform_uv(0, 0, [6, 4, 4], [10, 12, 12])),
        make_cube("tube_east", [13, 4, 4], [15, 12, 12], uniform_uv(0, 0, [13, 4, 4], [15, 12, 12])),
        # Quadrupole copper coils wrapped around tube
        make_cube("coil_left", [3, 3, 3], [6, 13, 13], uniform_uv(0, 32, [3, 3, 3], [6, 13, 13])),
        make_cube("coil_right", [10, 3, 3], [13, 13, 13], uniform_uv(0, 32, [10, 3, 3], [13, 13, 13])),
        # Center cyan inspection slit on north (outward) face
        make_cube("slit_north", [6, 6, 3.5], [10, 10, 4], uniform_uv(32, 32, [6, 6, 3.5], [10, 10, 4])),
        # Top and bottom invar yoke mounts
        make_cube("mount_bottom", [5, 0, 5], [11, 3, 11], uniform_uv(32, 0, [5, 0, 5], [11, 3, 11])),
        make_cube("mount_top", [5, 13, 5], [11, 16, 11], uniform_uv(32, 0, [5, 13, 5], [11, 16, 11])),
    ]

    bb = build_bbmodel("accelerator_guide", img, [("guide", [8, 8, 8], frame_cubes)])
    (DESIGN / "accelerator_guide.bbmodel").write_text(json.dumps(bb, indent=2) + "\n", encoding="utf-8")


def generate_accelerator_corner():
    img = Image.new("RGBA", (64, 64), PALETTE["gun_mid"])
    border_rect(img, 0, 0, 32, 32, PALETTE["gun_mid"], PALETTE["gun_dark"], PALETTE["gun_light"])
    border_rect(img, 32, 0, 32, 32, PALETTE["invar"], PALETTE["invar_dark"], PALETTE["invar_hi"])
    border_rect(img, 0, 32, 32, 32, PALETTE["copper"], PALETTE["copper_dark"], PALETTE["copper_hi"])
    border_rect(img, 32, 32, 32, 32, PALETTE["cyan"], PALETTE["cyan_dark"], PALETTE["cyan_hi"])

    # Facing=NORTH: connects EAST (x=16) and SOUTH (z=16)
    corner_cubes = [
        make_cube("flange_east", [15, 3, 3], [16, 13, 13], uniform_uv(32, 0, [15, 3, 3], [16, 13, 13])),
        make_cube("flange_south", [3, 3, 15], [13, 13, 16], uniform_uv(32, 0, [3, 3, 15], [13, 13, 16])),
        make_cube("dipole_core", [3, 3, 3], [13, 13, 13], uniform_uv(0, 0, [3, 3, 3], [13, 13, 13])),
        make_cube("branch_east", [13, 4, 4], [15, 12, 12], uniform_uv(0, 32, [13, 4, 4], [15, 12, 12])),
        make_cube("branch_south", [4, 4, 13], [12, 12, 15], uniform_uv(0, 32, [4, 4, 13], [12, 12, 15])),
        make_cube("cyan_beacon_n", [6, 6, 2.5], [10, 10, 3], uniform_uv(32, 32, [6, 6, 2.5], [10, 10, 3])),
        make_cube("cyan_beacon_w", [2.5, 6, 6], [3, 10, 10], uniform_uv(32, 32, [2.5, 6, 6], [3, 10, 10])),
        make_cube("mount_bottom", [4, 0, 4], [12, 3, 12], uniform_uv(32, 0, [4, 0, 4], [12, 3, 12])),
        make_cube("mount_top", [4, 13, 4], [12, 16, 12], uniform_uv(32, 0, [4, 13, 4], [12, 16, 12])),
    ]

    bb = build_bbmodel("accelerator_corner", img, [("dipole", [8, 8, 8], corner_cubes)])
    (DESIGN / "accelerator_corner.bbmodel").write_text(json.dumps(bb, indent=2) + "\n", encoding="utf-8")


def generate_item_sprites():
    # Mineral Cartridge (16x16)
    cart = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    border_rect(cart, 3, 2, 10, 12, PALETTE["gun_mid"], PALETTE["gun_dark"], PALETTE["invar_hi"])
    border_rect(cart, 5, 4, 6, 8, PALETTE["ebonite"], PALETTE["invar_dark"], None)
    fill_rect(cart, 6, 5, 4, 3, PALETTE["quartz"])
    fill_rect(cart, 6, 5, 2, 2, PALETTE["quartz_hi"])
    fill_rect(cart, 6, 8, 4, 3, PALETTE["amethyst"])
    fill_rect(cart, 7, 8, 2, 1, PALETTE["amethyst_hi"])
    fill_rect(cart, 5, 1, 6, 1, PALETTE["copper"])
    fill_rect(cart, 5, 14, 6, 1, PALETTE["copper_dark"])
    cart.save(ASSETS / "textures/item/mineral_cartridge.png")

    # Pulse Witness (16x16)
    wit = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    border_rect(wit, 2, 2, 12, 12, PALETTE["ebonite"], PALETTE["invar_hi"], PALETTE["gun_hi"])
    border_rect(wit, 4, 4, 8, 8, PALETTE["screen_bg"], PALETTE["cyan_dark"], PALETTE["cyan"])
    # Four quadrant marks inside screen
    fill_rect(wit, 5, 5, 2, 2, PALETTE["cyan_hi"])
    fill_rect(wit, 9, 5, 2, 2, PALETTE["cyan"])
    fill_rect(wit, 5, 9, 2, 2, PALETTE["cyan"])
    fill_rect(wit, 9, 9, 2, 2, PALETTE["brass"])
    fill_rect(wit, 6, 1, 4, 1, PALETTE["brass"])
    wit.save(ASSETS / "textures/item/pulse_witness.png")


def generate_supporting_jsons():
    for name in ("particle_accelerator", "accelerator_guide", "accelerator_corner"):
        bs = {
            "variants": {
                "facing=north": {"model": f"quantumindustries:block/{name}", "y": 0},
                "facing=east": {"model": f"quantumindustries:block/{name}", "y": 90},
                "facing=south": {"model": f"quantumindustries:block/{name}", "y": 180},
                "facing=west": {"model": f"quantumindustries:block/{name}", "y": 270},
            }
        }
        (ASSETS / f"blockstates/{name}.json").write_text(json.dumps(bs, indent=2) + "\n", encoding="utf-8")

    for name in ("accelerator_guide", "accelerator_corner"):
        (ASSETS / f"items/{name}.json").write_text(json.dumps({
            "model": {"type": "minecraft:model", "model": f"quantumindustries:block/{name}"}
        }, indent=2) + "\n", encoding="utf-8")

    for name in ("mineral_cartridge", "pulse_witness"):
        (ASSETS / f"models/item/{name}.json").write_text(json.dumps({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"quantumindustries:item/{name}"}
        }, indent=2) + "\n", encoding="utf-8")
        (ASSETS / f"items/{name}.json").write_text(json.dumps({
            "model": {"type": "minecraft:model", "model": f"quantumindustries:item/{name}"}
        }, indent=2) + "\n", encoding="utf-8")


def main():
    DESIGN.mkdir(parents=True, exist_ok=True)
    (ASSETS / "textures/item").mkdir(parents=True, exist_ok=True)
    (ASSETS / "models/item").mkdir(parents=True, exist_ok=True)
    (ASSETS / "items").mkdir(parents=True, exist_ok=True)
    (ASSETS / "blockstates").mkdir(parents=True, exist_ok=True)
    generate_particle_accelerator()
    generate_accelerator_guide()
    generate_accelerator_corner()
    generate_item_sprites()
    generate_supporting_jsons()


if __name__ == "__main__":
    main()
