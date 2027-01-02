#!/usr/bin/env python3
"""Export the workshop's Blockbench projects with optional one-axis cube rotations. Run with --check in CI."""
import argparse
import base64
import json
import math
import re
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
# Groups in this list are submitted by the block entity renderer only, never baked twice.
PROJECTS = {
    "industrial/gas_bottler": (),
    "industrial/pressure_relief_valve": (),
    "industrial/gas_compressor": (),
    "industrial/pressure_regulator": (),
    "industrial/fusion_plant": ("dial",),
    "industrial/particle_converter": (),
    "industrial/tokamak_solenoid": (),
    "industrial/plasma_wall": (),
    "industrial/toroidal_coil": (),
    "industrial/isotope_cascade": ("dial",),
    "industrial/wind_collector": (),
    "industrial/mass_stage": (),
    "industrial/precision_line": ("dial",),
    "industrial/acoustic_probe": (),
    "industrial/bonding_head": ("die", "guide_rod"),
    "industrial/indexing_bed": (),
    "industrial/reconstruction_chamber": ("dial",),
    "industrial/echo_emitter": (),
    "industrial/phase_coil": (),
    "industrial/return_pad": (),
    "industrial/radiator_vane": (),
    "industrial/coolant_return": (),
    "industrial/orbital_receiver": (),
    "industrial/matrioshka_brain": ("dial",),
    "industrial/coordinator_core": (),
    "industrial/collector_wing": (),
    "industrial/orbital_processor": (),
    "industrial/orbital_radiator": (),
    "industrial/heat_loop": (),
    "industrial/light_bus": (),
    "industrial/orbital_truss": (),
    "industrial/fuel_channel": (),
    "industrial/dry_cask": (),
    "industrial/turbine_stage": ("wheel",),
    "industrial/fission_plant": ("dial",),
    "industrial/steam_return": (),
    "industrial/steam_drum": (),
    "industrial/graduated_liner": (),
    "industrial/positron_trap": ("dial",),
    "industrial/gamma_detector": (),
    "industrial/pair_target": (),
    "industrial/trap_electrode": (),
    "industrial/trap_solenoid": (),
    "industrial/vacuum_cell": (),
    "industrial/synchrotron": ("dial",),
    "industrial/beam_monitor": (),
    "industrial/pulse_chamber": (),
    "industrial/rf_cavity": (),
    "industrial/bend_magnet": (),
    "industrial/pulse_guide": (),
    "industrial/sorption_column": ("valve",),
    "industrial/fraction_head": (),
    "industrial/sorption_bed": (),
    "industrial/crystal_reactor": ("prism",),
    "industrial/geothermal_plant": ("wheel",),
    "industrial/prism_head": (),
    "industrial/resonant_strut": (),
    "industrial/core_reactor": ("regulator",),
    "industrial/fe_outlet": (),
    "industrial/water_inlet": (),
    "industrial/converter_core": (),
    "industrial/pulse_window": (),
    "industrial/containment_band": (),
    "industrial/kiln_casing": (),
    "industrial/dispatch_track": (),
    "industrial/dispatch_yard": ("drive",),
    "industrial/gantry_trolley": (),
    "industrial/gantry_rail": (),
    "industrial/construction_dock": (),
    "industrial/stock_reader": (),
    "industrial/calibration_chamber": ("turret",),
    "industrial/cabinet_console": ("drive",),
    "industrial/material_outlet": (),
    "industrial/material_inlet": (),
    "industrial/cryogenic_inlet": (),
    "industrial/fe_inlet": (),
    "industrial/optical_cradle": (),
    "industrial/data_socket": (),
    "industrial/cooling_fin": (),
    "industrial/memory_rack": (),
    "industrial/cryo_wall": (),
    "industrial/cryo_wall_formed": (),
    "industrial/cryo_glass": (),
    "industrial/cryo_glass_frame": (),
    "industrial/cryo_heat_exchanger": ("fan",),
    "industrial/cryo_door_lower": (),
    "industrial/cryo_door_lower_open": (),
    "industrial/cryo_door_upper": (),
    "industrial/cryo_door_upper_locked": (),
    "industrial/cryo_door_upper_open": (),
    "industrial/cryo_door_upper_open_locked": (),
    "industrial/invar_frame": (),
    "industrial/return_antenna": ("polarizer",),
    "industrial/return_station": ("takeup", "supply"),
    "industrial/resonance_pylon": ("collar",),
    "industrial/origin_beacon": ("azimuth", "planetary", "zenith"),
    "industrial/data_bus_core": (),
    "industrial/data_bus_side": (),
    "industrial/data_bus": (),
    "industrial/circuit_engraver": ("carriage", "tip", "shine"),
    "industrial/induction_crucible": ("rotor", "metal_pool", "fill_0", "fill_1", "fill_2"),
    "industrial/quantum_computer": ("takeup", "supply", "indicator"),
    "industrial/matter_assembler": ("needle_l", "needle_r", "clamp"),
    "industrial/matter_decomposer": ("mill_a", "mill_b"),
    "industrial/atomic_bank": ("vault",),
    "industrial/material_analyzer": ("turret",),
    "industrial/electrolytic_cell": ("electrodes", "electrolyte"),
    "industrial/reflux_head": (),
    "industrial/cryogenic_column": ("float",),
    "industrial/heat_exchanger": ("fan",),
    "industrial/air_compressor": ("crank", "piston_0", "rod_0", "piston_1", "rod_1"),
    "industrial/atmospheric_collector": ("impeller",),
    "industrial/precision_lathe": ("chuck", "toolslide"),
    "mechanical/freight_lift": ("drum", "tray", "counterweight", "crown"),
    "mechanical/mining_winch": ("drum", "semaphore", "depth_mark"),
    "mechanical/mine_trestle": (),
    "mechanical/mine_rail": (),
    "mechanical/lift_guide": (),
    "mechanical/batch_scale": ("pan", "needle", "gate", "weight", "stop"),
    "mechanical/sorting_turntable": ("carrier", "selector", "stop"),
    "mechanical/screw_press": ("tommy_bar", "spindle", "follower"),
    "mechanical/stone_mill": ("runner",),
    "mechanical/mechanical_harvester": ("hub",),
    "industrial/water_intake": (),
    "industrial/solar_panel": (),
    "industrial/penstock_core": (),
    "industrial/penstock_side": (),
    "industrial/penstock": (),
    "industrial/filling_pump": (),
    "industrial/filling_pump_tall": (),
    "industrial/temporal_anchor": (),
    "industrial/grid_battery": (),
    "mechanical/fluid_pipe": (),
    "mechanical/fluid_pipe_core": (),
    "mechanical/fluid_pipe_joint": (),
    "mechanical/fluid_pipe_side": (),
    "mechanical/fluid_pipe_reducer": (),
    "mechanical/glass_pipe": (),
    "mechanical/glass_pipe_core": (),
    "mechanical/glass_pipe_joint": (),
    "mechanical/glass_pipe_side": (),
    "mechanical/glass_pipe_reducer": (),
    "mechanical/refractory_pipe": (),
    "mechanical/refractory_pipe_core": (),
    "mechanical/refractory_pipe_joint": (),
    "mechanical/refractory_pipe_side": (),
    "mechanical/refractory_pipe_reducer": (),
    "mechanical/closed_refractory_pipe": (),
    "mechanical/closed_refractory_pipe_core": (),
    "mechanical/closed_refractory_pipe_joint": (),
    "mechanical/closed_refractory_pipe_side": (),
    "mechanical/closed_refractory_pipe_reducer": (),
    "mechanical/gas_pipe": (),
    "mechanical/gas_pipe_core": (),
    "mechanical/gas_pipe_joint": (),
    "mechanical/gas_pipe_side": (),
    "mechanical/pneumatic_tube": (),
    "mechanical/pneumatic_tube_core": (),
    "mechanical/pneumatic_tube_joint": (),
    "mechanical/pneumatic_tube_side": (),
    "industrial/copper_busbar_core": (),
    "industrial/copper_busbar_joint": (),
    "industrial/copper_busbar_side": (),
    "industrial/copper_busbar": (),
    "industrial/insulated_conduit_core": (),
    "industrial/insulated_conduit_joint": (),
    "industrial/insulated_conduit_side": (),
    "industrial/insulated_conduit": (),
    "industrial/high_voltage_cable_core": (),
    "industrial/high_voltage_cable_joint": (),
    "industrial/high_voltage_cable_side": (),
    "industrial/high_voltage_cable": (),
    "industrial/hydro_turbine": ("runner",),
    "industrial/hydro_generator": ("rotor",),
    "industrial/hydro_turbine_large": ("runner",),
    "industrial/hydro_generator_large": ("rotor",),
    "industrial/industrial_circuit_switch": (),
    "industrial/industrial_circuit_switch_closed": (),
    "industrial/bellows_ejector": ("folds_top", "folds_low", "plate_top", "plate_low"),
    "mechanical/gravitational_sorter": (),
    "mechanical/mechanical_conveyor": (),
    "mechanical/mechanical_conveyor_run": (),
    "mechanical/mechanical_conveyor_front": (),
    "mechanical/mechanical_conveyor_back": (),
    "mechanical/mechanical_conveyor_front_join": (),
    "mechanical/mechanical_conveyor_back_join": (),
    "mechanical/mechanical_conveyor_drive_left": (),
    "mechanical/mechanical_conveyor_drive_right": (),
    "mechanical/mechanical_conveyor_ramp": (),
    "industrial/load_relay": ("bridge",),
    "industrial/piezo_switch": ("tread",),
    "industrial/lead_acid_accumulator": ("level",),
    "industrial/peristaltic_pump": ("fan",),
    "industrial/peristaltic_pump_long": ("fan",),
    "industrial/submersible_pump": ("impeller",),
    "mechanical/biofuel_generator": ("impeller",),
    "mechanical/biomass_vat": ("agitator",),
    "industrial/steam_boiler_head": (),
    "industrial/steam_engine_head": ("governor",),
    "industrial/thermoelectric_generator": ("copper", "aluminum", "cooler"),
    "mechanical/combustion_generator": ("pulley", "lava"),
    "thermal_generator": ("fire",),
    "industrial/electromagnetic_generator": ("rotor",),
    "industrial/electric_motor": ("rotor",),
    "industrial/motor_governor": ("arm", "weight_left", "weight_right", "lamp_0", "lamp_1", "lamp_2", "lamp_3"),
    "models/electric_sawmill": ("sash",),
    "mechanical/electric_alloy_smelter": ("agitator",),
    "mechanical/electromechanical_press": ("ram",),
    "mechanical/wire_drawing_bench": ("feed", "takeup", "feed_coil", "takeup_coil", "wire"),
    "mechanical/electric_furnace": ("fan",),
    "mechanical/manual_grain_mill": ("runner",),
    "mechanical/forming_bench": (),
    "mechanical/bellows_alloy_kiln": ("bellows_leather", "bellows_lid", "bellows_handle", "molten_metal", "embers", "pour"),
    "mechanical/hand_crank": (),
    "mechanical/manual_hammer": (),
    "mechanical/workshop_tongs": (),
    "mechanical/setting_gauge": (),
    "industrial/steam_engine": ("crankshaft", "link_left", "link_right"),
    "industrial/steam_boiler": ("water", "embers"),
    "models/voltaic_pile": (),
}
# An open leaf swings out in front of its own frame.
SWINGING = {f"industrial/cryo_door_{half}": ((0, 16), (0, 16), (-16, 16))
            for half in ("lower_open", "upper_open", "upper_open_locked")}
# Full cubes drop the faces they share with a neighbour.
TILED = {"industrial/cryo_wall", "industrial/cryo_wall_formed", "industrial/cryo_glass",
         "industrial/cryo_glass_frame"}
# Each group is a loose part, joined by the multipart state of a connected block.
CONNECTED = {"industrial/cryo_glass_frame"}
# Renderer-only parts have no standalone block or item. Bounds are relative to the controller.
ASSEMBLIES = {
    # The second cell holds an independently repeated rail shoe or pair of rope segments.
    "mechanical/mine_bridge": (("girder", "traveller", "sheave", "bogie"), ((0, 32), (0, 16), (0, 16))),
    "mechanical/mine_skip": (("suspension", "bucket", "cutter", "lines"), ((0, 32), (0, 16), (0, 16))),
    "industrial/diffraction_detector": (("sensor", "clasp", "girder"), ((0, 16),) * 3),
    "industrial/penning_coil": (("yoke", "pilot", "stay"), ((0, 16),) * 3),
    "industrial/penning_frame": (("skirt", "cleat", "bezel", "gauge"), ((0, 16),) * 3),
    "industrial/tokamak_jacket": (("winding", "shoe", "band", "indicator", "flange", "window"), ((0, 16),) * 3),
    "industrial/steam_gallery": (("pipe", "collar", "crown", "header", "sill", "dial", "needle", "signal", "hatch", "lock"), ((0, 16),) * 3),
    "industrial/coincidence_head": (("spine", "pickup", "crystal"), ((0, 16),) * 3),
    "industrial/matter_link": (("chassis", "field", "east", "west", "seed", "packet"),
                               ((-16, 32), (0, 32), (0, 16))),
    # Reaches the fourth block from the mast. The renderer slides the tip out over the corners.
    "mechanical/harvester_boom": (("boom", "reel", "tip"), ((-16, 80), (13, 30), (0, 16))),
    "mechanical/jaw_crusher_compact": (("frame", "rotor", "roller"), ((0, 16), (0, 16), (0, 16))),
    # Metal lying in a machine. The renderer gives it the colour of the item.
    "mechanical/metal_stock": (("bar", "heap", "sheet"), ((0, 16), (0, 16), (0, 16))),
    # Turns under the belt of the conveyor.
    "mechanical/conveyor_drum": (("drum",), ((0, 16),) * 3),
}
# Models longer than a block: the ramp of the conveyor, tilted by 45 degrees, and the machines that take several blocks.
LONG = {"mechanical/mechanical_conveyor_ramp": ((0, 16), (-4, 16), (-4, 25)),
        "industrial/peristaltic_pump_long": ((0, 16), (0, 16), (-16, 16)),
        "industrial/filling_pump_tall": ((0, 16), (0, 32), (0, 16)),
        "industrial/hydro_turbine_large": ((-16, 32), (0, 16), (-16, 32)),
        "industrial/hydro_generator_large": ((-16, 32), (0, 16), (-16, 32))}
# The item shows the whole machine. The model of a single block stays for older worlds.
ITEM_OF = {"filling_pump_tall": "filling_pump", "hydro_turbine_large": "hydro_turbine",
           "hydro_generator_large": "hydro_generator"}
WITHOUT_ITEM = {"steam_engine_head", "motor_governor", "peristaltic_pump_long", *ITEM_OF.values()}
# Assemblies that are a whole machine also have an item.
ASSEMBLY_ITEMS = {"jaw_crusher_compact": "jaw_crusher"}
# Static baked parts use Minecraft's animation clock while the machine is running.
LIT_TEXTURES = {"electric_furnace", "electric_alloy_smelter"}
# Blocks that draw a port only on the sides opened by the player. Each "port_<side>" group becomes
# its own model, and "lid_<side>" fills the same place while that side is closed.
PORTED = {"electric_furnace", "electric_alloy_smelter", "electromechanical_press", "electric_sawmill",
          "wire_drawing_bench", "thermal_generator", "combustion_generator"}
# Ports that show the bath have a second model with the running texture.
GLOWING_PORTS = {"electric_alloy_smelter"}
SIDES = ("north", "east", "south", "west")
# An inventory item has no consumables, installed modules or running lights.
ACTIVE_ONLY = {
    "thermal_generator": {"fire"},
    "mechanical/bellows_alloy_kiln": {"molten_metal", "embers", "pour"},
    "mechanical/combustion_generator": {"lava"},
    "industrial/electrolytic_cell": {"electrolyte"},
    "industrial/load_relay": {"alarm"},
    "industrial/steam_boiler": {"water", "embers"},
    "industrial/lead_acid_accumulator": {"level"},
    "industrial/thermoelectric_generator": {"copper", "aluminum", "cooler"},
}


def encode(obj):
    """Keep individual cubes on one line so small geometry edits stay reviewable."""
    def pack(value):
        return json.dumps(value, ensure_ascii=False, separators=(",", ":"))

    if "elements" not in obj:
        return (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode()
    fields = [f'  "{k}": {pack(v)}' for k, v in obj.items() if k != "elements"]
    fields.append('  "elements": [\n    ' + ',\n    '.join(map(pack, obj['elements'])) + '\n  ]')
    return ("{\n" + ",\n".join(fields) + "\n}\n").encode()


def local(point):
    # QksGeoModelLoader reflects X and measures horizontal coordinates from the centre.
    x, y, z = point
    return [8 - x, y, z - 8]


def moving_cube(box):
    x, y, z = box["from"]
    X, Y, Z = box["to"]
    faces = {}
    for side, face in box["faces"].items():
        u, v, U, V = face["uv"]
        if side in ("up", "down"):
            u, v, U, V = U, V, u, v
        name = {"west": "east", "east": "west"}.get(side, side)
        faces[name] = {"uv": [u, v], "uv_size": [U - u, V - v]}
    cube = {"origin": local((X, y, z)), "size": [X - x, Y - y, Z - z], "uv": faces}
    if any(box.get("rotation", ())):
        # Changing handedness around X reverses rotations about Y and Z.
        ax, ay, az = box["rotation"]
        cube.update(pivot=local(box["origin"]), rotation=[ax, -ay, -az])
    return cube


def export(project, animated):
    source = ROOT / "design" / (project + ".bbmodel")
    model = json.loads(source.read_text(encoding="utf-8"))
    name = source.stem
    texture, = model["textures"]
    folder = texture["folder"]
    filename = texture["name"]
    side_px = model["resolution"]["width"]
    if (folder not in ("item", "block") or Path(filename).name != filename
            or not re.fullmatch(r"[a-z0-9_]+\.png", filename) or side_px not in (64, 128)
            or model["resolution"]["height"] != side_px or texture.get("path") or texture.get("relative_path")):
        raise ValueError(f"{project}: expected an embedded 64² or 128² workshop atlas")
    if not texture["source"].startswith("data:image/png;base64,"):
        raise ValueError(f"{project}: missing embedded PNG")
    png = base64.b64decode(texture["source"].split(",", 1)[1], validate=True)
    if (png[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", png[16:24]) != (side_px, side_px)
            or any(texture.get(k, side_px) != side_px for k in ("width", "height", "uv_width", "uv_height"))):
        raise ValueError(f"{project}: PNG, texture and project dimensions differ")
    yield f"textures/{folder}/{filename}", png
    atlas = f"quantumindustries:{folder}/{filename[:-4]}"
    groups = {g["uuid"]: g for g in model["groups"]}
    # Keep the sight glass on its own sprite so that opaque metal still writes depth.
    glazed = any(group["name"] == "glass" for group in groups.values())
    if glazed:
        yield f"textures/{folder}/{filename[:-4]}_glass.png", png
    ids = [entry["uuid"] for entry in model["groups"] + model["elements"] + model["textures"]]
    if len(ids) != len(set(ids)):
        raise ValueError(f"{project}: duplicate UUID")
    if (len({g["name"] for g in groups.values()}) != len(groups)
            or sorted(entry["uuid"] for entry in model["outliner"]) != sorted(groups)):
        raise ValueError(f"{project}: group names and outliner must be unique and complete")
    bones = {}
    membership = {}
    for entry in model["outliner"]:
        group = groups[entry["uuid"]]
        if any(group.get("rotation", [])):
            raise ValueError(f"{project}: bake group rotations first")
        for child in entry["children"]:
            if child in membership:
                raise ValueError(f"{project}: duplicate cube {child}")
            membership[child] = group["name"]
        if group["name"] in animated:
            bones[group["name"]] = {"name": group["name"], "pivot": local(group["origin"]), "cubes": []}
    full, fixed, alarm, parts, levels, loose = [], [], [], {}, {}, {}
    bounds = ASSEMBLIES[project][1] if project in ASSEMBLIES else LONG.get(project, SWINGING.get(project, ((0, 16),) * 3))
    for e in model["elements"]:
        if (e["type"] != "cube" or e["uuid"] not in membership
                or set(e["faces"]) != {"north", "east", "south", "west", "up", "down"}
                or len(e["from"]) != 3 or not e.get("export", True)
                or any(not lo <= a < b <= hi for (lo, hi), a, b in zip(bounds, e["from"], e["to"], strict=True))
                or any(f.get("rotation", 0) or f["texture"] != 0 or len(f["uv"]) != 4
                       or f["uv"][0] == f["uv"][2] or f["uv"][1] == f["uv"][3]
                       or not all(0 <= v <= side_px for v in f["uv"])
                       for f in e["faces"].values())):
            raise ValueError(f"{project}: unsupported cube, bounds or UV in {e['name']}")
        box = {key: e[key] for key in ("name", "from", "to")}
        angles = e.get("rotation", [0, 0, 0])
        if (len(angles) != 3 or not all(math.isfinite(a) for a in angles)
                or sum(a != 0 for a in angles) > 1 or any(angles) and (
                    len(e["origin"]) != 3 or not all(0 <= n <= 16 for n in e["origin"]))):
            raise ValueError(f"{project}: invalid single-axis rotation in {e['name']}")
        if any(angles):
            i = next(i for i, value in enumerate(angles) if value)
            box["rotation"] = {"angle": angles[i], "axis": "xyz"[i], "origin": e["origin"]}
        if e.get("light_emission"):
            box["light_emission"] = e["light_emission"]
        group_name = membership.pop(e["uuid"])
        material = "#glass" if group_name == "glass" else "#atlas"
        box["faces"] = {side: {"uv": [n * 16 / side_px for n in face["uv"]], "texture": material}
                        for side, face in e["faces"].items()}
        if project in TILED and group_name in ("shell", "glass"):
            for side, face in box["faces"].items():
                face["cullface"] = side
        part = name in PORTED and group_name.startswith(("port_", "lid_"))
        if part:
            parts.setdefault(group_name, []).append(box)
        if group_name not in ACTIVE_ONLY.get(project, ()) and not (part and group_name.startswith("port_")):
            full.append(box)
        loose.setdefault(group_name, []).append(box)
        if group_name in bones:
            bones[group_name]["cubes"].append(moving_cube(e))
        elif name == "grid_battery" and group_name.startswith("level_"):
            levels.setdefault(group_name[6:], []).append(box)
        elif name == "load_relay" and group_name == "alarm":
            alarm.append(box)
        elif not part:
            fixed.append(box)
    if membership or any(not bones.get(n, {}).get("cubes") for n in animated):
        raise ValueError(f"{project}: check the outliner and animated groups")
    if project in ASSEMBLIES:
        if fixed:
            raise ValueError(f"{project}: every cube must belong to a rendered bone")
        yield f"geckolib/models/block/{name}.geo.json", geometry_bytes(name, side_px, bones)
        if name in ASSEMBLY_ITEMS:
            yield f"models/item/{ASSEMBLY_ITEMS[name]}.json", encode({"parent": "minecraft:block/block",
                "textures": {"atlas": atlas, "particle": atlas}, "display": model["display"], "elements": full})
        return
    common = {"parent": "minecraft:block/block", "textures": {"atlas": atlas, "particle": atlas},
              "display": model["display"]}
    if glazed:
        common["textures"]["glass"] = {"sprite": atlas + "_glass", "force_translucent": True}
        common["ambientocclusion"] = False
    if project in CONNECTED:
        for group_name, boxes in loose.items():
            yield f"models/block/{name}_{group_name}.json", encode(dict(common, elements=boxes))
        return
    if project in LONG and "large" in name:
        # Smooth lighting would look only at the block in the middle and darken the outer walls.
        common["ambientocclusion"] = False
    yield f"models/{folder}/{name}.json", encode(dict(common, elements=fixed))
    for part, boxes in sorted(parts.items()):
        yield f"models/block/{name}_{part}.json", encode(dict(common, elements=boxes))
        if name in GLOWING_PORTS:
            yield f"models/block/{name}_{part}_lit.json", encode({
                "parent": f"quantumindustries:block/{name}_{part}", "textures": {"atlas": atlas + "_running", "particle": atlas}})
    if name in PORTED:
        yield f"blockstates/{name}.json", encode({"multipart": ported(name, parts)})
    if name == "load_relay":
        if not alarm:
            raise ValueError(f"{project}: missing redstone flag")
        yield f"models/block/{name}_powered.json", encode(dict(common, elements=fixed + alarm))
    for level, boxes in sorted(levels.items()):
        yield f"models/block/{name}_{level}.json", encode(dict(common, elements=boxes))
    if name in LIT_TEXTURES:
        yield f"models/block/{name}_lit.json", encode({
            "parent": f"quantumindustries:block/{name}", "textures": {"atlas": atlas + "_running"}})
    if name in ITEM_OF or animated and name not in WITHOUT_ITEM:
        item = ITEM_OF.get(name, name)
        # Inventory, JEI and the Codex have no block entity to draw the moving assembly.
        yield f"models/item/{item}.json", encode(dict(common, elements=full))
        target = f"quantumindustries:item/{item}"
        definition = {"type": "minecraft:model", "model": target}
        if name == "mining_winch":
            # A single slot shows the whole tower. The held block retains the drum and gauge.
            yield f"models/item/{item}_gui.json", encode({
                "parent": "minecraft:item/generated", "textures": {"layer0": target}})
            definition = {"type": "minecraft:select", "property": "minecraft:display_context",
                          "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": target + "_gui"}}],
                          "fallback": definition}
        yield f"items/{item}.json", encode({"model": definition})
    if animated:
        yield f"geckolib/models/block/{name}.geo.json", geometry_bytes(name, side_px, bones)


def ported(name, parts):
    """The machine turns with its front, while each open side belongs to a direction of the world."""
    model = f"quantumindustries:block/{name}"
    if {part[5:] for part in parts if part.startswith("port_")} != {*SIDES[1:], "up", "down"}:
        raise ValueError(f"{name}: draw one port on each side but the front")

    def turned(part, turn):
        return {"model": model + part} | ({"y": turn * 90} if turn else {})
    if name in LIT_TEXTURES:
        cases = [{"when": {"facing": facing, "lit": lit}, "apply": turned("_lit" if lit == "true" else "", turn)}
                 for turn, facing in enumerate(SIDES) for lit in ("false", "true")]
    else:
        cases = [{"when": {"facing": facing}, "apply": turned("", turn)} for turn, facing in enumerate(SIDES)]
    for part in sorted(parts):
        kind, side = part.split("_", 1)
        for turn, facing in enumerate(SIDES):
            world = SIDES[(SIDES.index(side) + turn) % 4] if side in SIDES else side
            when = {"facing": facing, world: "true" if kind == "port" else "false"}
            if name in GLOWING_PORTS:
                cases += [{"when": when | {"lit": lit}, "apply": turned("_" + part + ("_lit" if lit == "true" else ""), turn)}
                          for lit in ("false", "true")]
            else:
                cases.append({"when": when, "apply": turned("_" + part, turn)})
    return cases


def geometry_bytes(name, side_px, bones):
    desc = {"identifier": "geometry." + name, "texture_width": side_px, "texture_height": side_px}
    geometry = {"description": desc, "bones": list(bones.values())}
    return encode({"format_version": "1.12.0", "minecraft:geometry": [geometry]})


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    projects = PROJECTS | {k: v[0] for k, v in ASSEMBLIES.items()}
    parser.add_argument("--project", choices=sorted(projects))
    parser.add_argument("--textures-only", action="store_true")
    args = parser.parse_args()
    stale = []
    generated = {}
    for project, animated in projects.items():
        if args.project and args.project != project:
            continue
        for relative, data in export(project, animated):
            if args.textures_only and not relative.startswith("textures/"):
                continue
            # The crank and hammer intentionally embed the same sheet.
            owner, previous = generated.setdefault(relative, (project, data))
            if previous != data:
                raise ValueError(f"{project} and {owner} export different data for {relative}")
    for relative, (_, data) in generated.items():
        path = ASSETS / relative
        if path.is_file() and path.read_bytes() == data:
            continue
        if args.check:
            stale.append(relative)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    if stale:
        raise SystemExit("Re-export workshop models: " + ", ".join(stale))


if __name__ == "__main__":
    main()
