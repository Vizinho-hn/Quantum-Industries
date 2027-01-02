"""Check the exported resources and sweep the working parts in Blockbench coordinates."""
import itertools
import json
import math
import re
import runpy
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EXPORTER = runpy.run_path(str(ROOT / "tools/export-workshop.py"))
ASSETS = EXPORTER["ASSETS"]
PROJECTS = EXPORTER["PROJECTS"]
AXES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}
EPS = 1e-6
# The machines with tilted parts are in test_tilted_machines.py.
ROTATIONS = {
    "freight_lift": (0, {"drum"}),
    "mining_winch": (0, {"drum"}),
    "mine_rail": (1, set()),
    "lift_guide": (0, set()),
    "workshop_tongs": (2, set()),
    "setting_gauge": (2, set()),
    "batch_scale": (2, {"needle"}),
    "sorting_turntable": (1, {"carrier"}),
    "fusion_plant": (2, {"dial"}),
    "particle_converter": (1, set()),
    "tokamak_solenoid": (1, set()),
    "plasma_wall": (1, set()),
    "toroidal_coil": (1, set()),
    "isotope_cascade": (2, {"dial"}),
    "wind_collector": (1, set()),
    "mass_stage": (1, set()),
    "precision_line": (2, {"dial"}),
    "acoustic_probe": (1, set()),
    "bonding_head": (1, set()),
    "indexing_bed": (1, set()),
    "reconstruction_chamber": (2, {"dial"}),
    "echo_emitter": (1, set()),
    "phase_coil": (1, set()),
    "return_pad": (1, set()),
    "radiator_vane": (1, set()),
    "coolant_return": (1, set()),
    "orbital_receiver": (1, set()),
    "matrioshka_brain": (2, {"dial"}),
    "coordinator_core": (1, set()),
    "collector_wing": (1, set()),
    "orbital_processor": (1, set()),
    "orbital_radiator": (1, set()),
    "heat_loop": (1, set()),
    "light_bus": (1, set()),
    "orbital_truss": (1, set()),
    "fuel_channel": (1, set()),
    "dry_cask": (1, set()),
    "turbine_stage": (2, {"wheel"}),
    "fission_plant": (2, {"dial"}),
    "steam_return": (1, set()),
    "steam_drum": (1, set()),
    "graduated_liner": (1, set()),
    "positron_trap": (2, {"dial"}),
    "gamma_detector": (1, set()),
    "pair_target": (1, set()),
    "trap_electrode": (1, set()),
    "trap_solenoid": (1, set()),
    "vacuum_cell": (1, set()),
    "synchrotron": (2, {"dial"}),
    "beam_monitor": (1, set()),
    "pulse_chamber": (1, set()),
    "rf_cavity": (1, set()),
    "bend_magnet": (1, set()),
    "pulse_guide": (1, set()),
    "sorption_column": (2, {"valve"}),
    "fraction_head": (1, set()),
    "sorption_bed": (1, set()),
    "crystal_reactor": (1, {"prism"}),
    "geothermal_plant": (2, {"wheel"}),
    "prism_head": (1, set()),
    "resonant_strut": (1, set()),
    "core_reactor": (2, {"regulator"}),
    "fe_outlet": (2, set()),
    "water_inlet": (2, set()),
    "converter_core": (1, set()),
    "pulse_window": (1, set()),
    "containment_band": (1, set()),
    "kiln_casing": (1, set()),
    "dispatch_track": (1, set()),
    "dispatch_yard": (1, {"drive"}),
    "gantry_trolley": (1, set()),
    "gantry_rail": (1, set()),
    "construction_dock": (1, set()),
    "stock_reader": (1, set()),
    "calibration_chamber": (1, {"turret"}),
    "cabinet_console": (2, {"drive"}),
    "material_outlet": (2, set()),
    "material_inlet": (2, set()),
    "cryogenic_inlet": (2, set()),
    "fe_inlet": (2, set()),
    "optical_cradle": (1, set()),
    "data_socket": (2, set()),
    "cooling_fin": (1, set()),
    "memory_rack": (1, set()),
    "cryo_wall": (1, set()),
    "cryo_wall_formed": (1, set()),
    "cryo_heat_exchanger": (2, {"fan"}),
    "cryo_door_lower": (2, set()),
    "cryo_door_upper": (2, set()),
    "cryo_door_upper_locked": (2, set()),
    "invar_frame": (1, set()),
    "return_antenna": (2, {"polarizer"}),
    "return_station": (2, {"takeup", "supply"}),
    "resonance_pylon": (1, {"collar"}),
    "origin_beacon": (1, {"azimuth", "planetary"}),
    "data_bus_core": (1, set()),
    "data_bus_side": (1, set()),
    "data_bus": (1, set()),
    "circuit_engraver": (1, set()),
    "induction_crucible": (1, {"rotor"}),
    "quantum_computer": (2, {"takeup", "supply"}),
    "matter_assembler": (1, set()),
    "matter_decomposer": (0, {"mill_a", "mill_b"}),
    "atomic_bank": (1, {"vault"}),
    "material_analyzer": (1, {"turret"}),
    "electrolytic_cell": (1, set()),
    "reflux_head": (1, set()),
    "cryogenic_column": (1, set()),
    "heat_exchanger": (2, {"fan"}),
    "air_compressor": (2, {"crank"}),
    "atmospheric_collector": (1, {"impeller"}),
    "precision_lathe": (0, {"chuck"}),
    "stone_mill": (1, {"runner"}),
    "mechanical_harvester": (1, {"hub"}),
    "water_intake": (1, set()),
    "filling_pump": (1, set()),
    "grid_battery": (1, set()),
    "fluid_pipe": (1, set()),
    "fluid_pipe_core": (1, set()),
    "fluid_pipe_joint": (1, set()),
    "fluid_pipe_side": (1, set()),
    "fluid_pipe_reducer": (1, set()),
    "glass_pipe": (1, set()),
    "glass_pipe_core": (1, set()),
    "glass_pipe_joint": (1, set()),
    "glass_pipe_side": (1, set()),
    "glass_pipe_reducer": (1, set()),
    "refractory_pipe": (1, set()),
    "refractory_pipe_core": (1, set()),
    "refractory_pipe_joint": (1, set()),
    "refractory_pipe_side": (1, set()),
    "refractory_pipe_reducer": (1, set()),
    "closed_refractory_pipe": (1, set()),
    "closed_refractory_pipe_core": (1, set()),
    "closed_refractory_pipe_joint": (1, set()),
    "closed_refractory_pipe_side": (1, set()),
    "closed_refractory_pipe_reducer": (1, set()),
    "gas_pipe": (1, set()),
    "gas_pipe_core": (1, set()),
    "gas_pipe_joint": (1, set()),
    "gas_pipe_side": (1, set()),
    "pneumatic_tube": (1, set()),
    "pneumatic_tube_core": (1, set()),
    "pneumatic_tube_joint": (1, set()),
    "pneumatic_tube_side": (1, set()),
    "copper_busbar_core": (1, set()),
    "copper_busbar_joint": (1, set()),
    "copper_busbar_side": (1, set()),
    "copper_busbar": (1, set()),
    "insulated_conduit_core": (1, set()),
    "insulated_conduit_joint": (1, set()),
    "insulated_conduit_side": (1, set()),
    "insulated_conduit": (1, set()),
    "high_voltage_cable_core": (1, set()),
    "high_voltage_cable_joint": (1, set()),
    "high_voltage_cable_side": (1, set()),
    "high_voltage_cable": (1, set()),
    "hydro_turbine": (1, {"runner"}),
    "hydro_generator": (1, {"rotor"}),
    "screw_press": (1, {"tommy_bar"}),
    "bellows_ejector": (1, set()),
    "gravitational_sorter": (0, set()),
    "conveyor_drum": (0, {"drum"}),
    "piezo_switch": (2, set()),
    "biofuel_generator": (2, {"impeller"}),
    "biomass_vat": (1, {"agitator"}),
    "motor_governor": (2, {"arm", "weight_left", "weight_right"}),
    "electric_sawmill": (1, set()),
    "electric_alloy_smelter": (1, {"agitator"}),
    "electric_furnace": (1, {"fan"}),
    "electromechanical_press": (1, set()),
}


def project_data(path):
    data = json.loads((ROOT / "design" / (path + ".bbmodel")).read_text(encoding="utf-8"))
    groups = {g["uuid"]: g for g in data["groups"]}
    owners = {child: groups[row["uuid"]] for row in data["outliner"] for child in row["children"]}
    return data, owners


def transform(box, owner, name, phase):
    """Represent each part by an interval along the shaft and a rotated rectangle across it."""
    axis, rotors = ROTATIONS[name]
    group = owner["name"]
    i, j = (axis + 1) % 3, (axis + 2) % 3
    low, high = box["from"], box["to"]
    center = [(a + b) / 2 for a, b in zip(low, high)]
    ext = [(b - a) / 2 for a, b in zip(low, high)]
    theta = 0
    if any(box.get("rotation", ())):
        angles = box["rotation"]
        if angles[i] or angles[j]:
            raise AssertionError("Sweep requires a common shaft axis")
        theta = math.radians(angles[axis])
        pivot = box["origin"]
        dx, dy = center[i] - pivot[i], center[j] - pivot[j]
        center[i] = pivot[i] + dx * math.cos(theta) - dy * math.sin(theta)
        center[j] = pivot[j] + dx * math.sin(theta) + dy * math.cos(theta)
    if name == "mining_winch" and group == "semaphore":
        center[1] += 1.5 * phase
    if name == "mining_winch" and group == "depth_mark":
        center[1] -= 4 * phase
    if name == "motor_governor" and group.startswith("weight_"):
        center[0] += (.8 if group == "weight_right" else -.8) * phase
    if name == "batch_scale":
        if group == "pan":
            center[1] -= 1.5 * phase
        if group == "weight":
            center[0] += 7.5 * phase
        if group == "gate":
            center[0] += 2.5 * phase
        if group == "stop":
            center[1] = 4 + (center[1] - 4) * (1 + phase)
            ext[1] *= 1 + phase
    if name == "sorting_turntable" and group == "stop":
        center[1] = 11 + (center[1] - 11) * (1 + phase)
        ext[1] *= 1 + phase
    if group in rotors:
        turns = phase
        if name == "batch_scale":
            turns = (phase - .5) * .25
        if name == "screw_press":
            turns = .5 * (1 - math.cos(phase * math.tau))
        if name == "origin_beacon" and group == "planetary":
            turns *= -2
        if name == "matter_decomposer" and group == "mill_b":
            turns = -turns
        delta = turns * math.tau
        theta += delta
        pivot = owner["origin"]
        dx, dy = center[i] - pivot[i], center[j] - pivot[j]
        center[i] = pivot[i] + dx * math.cos(delta) - dy * math.sin(delta)
        center[j] = pivot[j] + dx * math.sin(delta) + dy * math.cos(delta)
    elif group == "sash":
        center[1] += .75 * (1 - math.cos(math.tau * phase))
    elif group == "toolslide":
        center[0] += 3 * (1 - abs(phase * 2 - 1))
    elif name == "air_compressor" and group.startswith(("piston_", "rod_")):
        travel = .75 * (1 - math.cos(phase * math.tau + int(group[-1]) * math.pi))
        if group.startswith("rod_"):
            center[1] += travel / 2
            ext[1] += travel / 2
        else:
            center[1] += travel
    elif name == "cryogenic_column" and group == "float":
        center[1] += phase * 8
    elif name == "electrolytic_cell" and group == "electrodes":
        center[1] -= 2 * phase
    elif name == "matter_assembler" and group in ("needle_l", "needle_r"):
        center[0] += (1 if group == "needle_l" else -1) * 1.5 * phase
    elif name == "matter_assembler" and group == "clamp":
        center[1] -= .5 * phase
    elif name == "quantum_computer" and group == "indicator":
        center[1] += 5.5 * phase
    elif name == "induction_crucible" and group == "metal_pool":
        center[1] += 2.5 * phase
    elif name == "circuit_engraver" and group in ("carriage", "tip", "shine"):
        center[2] += 5 * phase
        if group != "carriage":
            center[0] += 5 * (1 - math.cos(phase * 8 * math.pi)) / 2
    elif name == "bonding_head" and group == "die":
        center[1] -= phase * 20
    elif name == "bonding_head" and group == "guide_rod":
        pivot = owner["origin"][1]
        scale = 1 + phase * 10
        center[1] = pivot + (center[1] - pivot) * scale
        ext[1] *= scale
    elif group == "ram":
        center[1] -= phase * 2.5
    elif name == "screw_press" and group in ("spindle", "follower"):
        travel = 3 * (1 - math.cos(phase * math.tau)) / 2
        if group == "spindle":
            pivot = owner["origin"][1]
            scale = 1 + travel / 2
            center[1] = pivot + (center[1] - pivot) * scale
            ext[1] *= scale
        else:
            center[1] -= travel
    elif group in ("folds_top", "folds_low"):
        pivot = owner["origin"][1]
        scale = 1 - 2 * phase / 3
        center[1] = pivot + (center[1] - pivot) * scale
        ext[1] *= scale
    elif group in ("plate_top", "plate_low"):
        center[1] += (-2 if group == "plate_top" else 2) * phase
    elif group == "tread":
        center[1] -= phase * .5
    # The maximum height covers every possible level of water and flame.
    return (center[axis], ext[axis], center[i], center[j], ext[i], ext[j], theta)


def intersects(a, b):
    """Separating axis test. A shared face is a valid contact, positive volume is not."""
    if abs(a[0] - b[0]) >= a[1] + b[1] - EPS:
        return False
    cos, sin = abs(math.cos(a[6] - b[6])), abs(math.sin(a[6] - b[6]))
    for p, q in ((a, b), (b, a)):
        dx, dy = q[2] - p[2], q[3] - p[3]
        x, y = math.cos(p[6]), math.sin(p[6])
        if abs(x * dx + y * dy) >= p[4] + cos * q[4] + sin * q[5] - EPS:
            return False
        if abs(x * dy - y * dx) >= p[5] + cos * q[5] + sin * q[4] - EPS:
            return False
    return True


class WorkshopVisuals(unittest.TestCase):
    def test_one_renderer_per_station(self):
        sources = ROOT / "src/client/java/br/com/quantumindustries/client"
        registrations = {}
        pattern = re.compile(r"registerBlockEntityRenderer\(\s*ModBlocks\.(\w+)\.get\(\)")
        for source in sources.rglob("*.java"):
            for entity in pattern.findall(source.read_text(encoding="utf-8")):
                registrations.setdefault(entity, []).append(source.name)
        for entity in ("MINING_WINCH_ENTITY", "COMBUSTION_GENERATOR_ENTITY", "THERMOELECTRIC_GENERATOR_ENTITY", "BIOFUEL_MACHINE_ENTITY",
                       "PERISTALTIC_PUMP_ENTITY", "LEAD_ACID_ACCUMULATOR_ENTITY", "LOAD_RELAY_ENTITY", "PIEZO_SWITCH_ENTITY"):
            self.assertEqual(len(registrations.get(entity, [])), 1, (entity, registrations.get(entity)))

    def test_checked_in_resources_match_export(self):
        projects = PROJECTS | {k: v[0] for k, v in EXPORTER["ASSEMBLIES"].items()}
        for path, bones in projects.items():
            for resource, expected in EXPORTER["export"](path, bones):
                with self.subTest(resource=resource):
                    self.assertEqual((ASSETS / resource).read_bytes(), expected)

    def test_inventory_contains_all_idle_parts(self):
        for path, moving in PROJECTS.items():
            name = Path(path).name
            if name not in EXPORTER["ITEM_OF"] and (not moving or name in EXPORTER["WITHOUT_ITEM"]):
                continue
            with self.subTest(path=path):
                source, owners = project_data(path)
                hidden = EXPORTER["ACTIVE_ONLY"].get(path, set())
                idle = [box["name"] for box in source["elements"] if owners[box["uuid"]]["name"] not in hidden
                        and not (name in EXPORTER["PORTED"] and owners[box["uuid"]]["name"].startswith("port_"))]
                definition = json.loads((ASSETS / f"items/{EXPORTER['ITEM_OF'].get(name, name)}.json").read_text())["model"]
                if name == "mining_winch":
                    self.assertEqual(definition["property"], "minecraft:display_context")
                    self.assertEqual([case["when"] for case in definition["cases"]], ["gui"])
                    definition = definition["fallback"]
                target = definition["model"]
                self.assertTrue(target.startswith("quantumindustries:"))
                item = json.loads((ASSETS / ("models/" + target.split(":")[1] + ".json")).read_text())
                self.assertCountEqual([e["name"] for e in item["elements"]], idle)
                self.assertTrue(item["elements"])

    def test_supply_line_pivots_and_one_copy_of_each_part(self):
        pivots = {
            "industrial/peristaltic_pump": ("fan", [0, 8, -7]),
            "industrial/peristaltic_pump_long": ("fan", [0, 8, -22]),
            "industrial/submersible_pump": ("impeller", [0, 7.5, 0]),
            "mechanical/biomass_vat": ("agitator", [0, 8, .5]),
            "mechanical/biofuel_generator": ("impeller", [1.5, 7, 7]),
        }
        for path, (bone, pivot) in pivots.items():
            with self.subTest(path=path):
                name = Path(path).name
                source, owners = project_data(path)
                moving = [b for b in source["elements"] if owners[b["uuid"]]["name"] == bone]
                fixed = [b["name"] for b in source["elements"] if b not in moving]
                frame = json.loads((ASSETS / f"models/block/{name}.json").read_text())
                geo = json.loads((ASSETS / f"geckolib/models/block/{name}.geo.json").read_text())
                part, = geo["minecraft:geometry"][0]["bones"]
                self.assertCountEqual([b["name"] for b in frame["elements"]], fixed)
                self.assertEqual(part["name"], bone)
                self.assertEqual(part["pivot"], pivot)
                self.assertEqual(len(part["cubes"]), len(moving))
                self.assertTrue(moving)

    def test_relay_alarm_and_outer_plate_shape(self):
        def model(stem):
            return json.loads((ASSETS / f"models/block/{stem}.json").read_text())["elements"]

        source, owners = project_data("industrial/load_relay")
        by_state = {b["name"] for b in source["elements"] if owners[b["uuid"]]["name"] == "alarm"}
        moving = {b["name"] for b in source["elements"] if owners[b["uuid"]]["name"] == "bridge"}
        rest = {b["name"] for b in model("load_relay")}
        powered = {b["name"] for b in model("load_relay_powered")}
        self.assertTrue(by_state and moving)
        self.assertEqual(powered, rest | by_state)
        self.assertTrue(rest.isdisjoint(by_state))
        self.assertTrue(powered.isdisjoint(moving))
        plate, owners = project_data("industrial/piezo_switch")
        for b in plate["elements"]:
            for i, (lower, upper) in enumerate(((1, 15), (0, 2), (1, 15))):
                self.assertGreaterEqual(b["from"][i], lower)
                self.assertLessEqual(b["to"][i], upper)
            if owners[b["uuid"]]["name"] == "tread":
                self.assertEqual(b["to"][1], 2)

    def test_only_the_sight_glass_uses_a_translucent_sprite(self):
        for path in ("mechanical/biomass_vat", "mechanical/biofuel_generator"):
            with self.subTest(path=path):
                name = Path(path).name
                source, owners = project_data(path)
                glass = {b["name"] for b in source["elements"] if owners[b["uuid"]]["name"] == "glass"}
                self.assertTrue(glass)
                for kind in ("block", "item"):
                    model = json.loads((ASSETS / f"models/{kind}/{name}.json").read_text())
                    atlas = model["textures"]["atlas"]
                    self.assertEqual(model["textures"]["glass"], {"sprite": atlas + "_glass", "force_translucent": True})
                    for box in model["elements"]:
                        material = "#glass" if box["name"] in glass else "#atlas"
                        self.assertEqual({f["texture"] for f in box["faces"].values()}, {material}, box["name"])

    MODULES = {
        "mechanical/mine_bridge": {"girder", "traveller", "sheave", "bogie"},
        "mechanical/mine_skip": {"suspension", "bucket", "cutter", "lines"},
        "industrial/diffraction_detector": {"sensor", "clasp", "girder"},
        "industrial/penning_coil": {"yoke", "pilot", "stay"},
        "industrial/penning_frame": {"skirt", "cleat", "bezel", "gauge"},
        "industrial/tokamak_jacket": {"winding", "shoe", "band", "indicator", "flange", "window"},
        "industrial/steam_gallery": {"pipe", "collar", "crown", "header", "sill", "dial", "needle", "signal", "hatch", "lock"},
        "industrial/coincidence_head": {"spine", "pickup", "crystal"},
    }

    def test_multiblock_modules(self):
        for path, groups in self.MODULES.items():
            with self.subTest(path=path):
                model, owners = project_data(path)
                self.assertEqual({g["name"] for g in owners.values()}, groups)
                for a, b in itertools.combinations(model["elements"], 2):
                    overlap = [min(i, j) - max(x, y) for i, j, x, y in zip(a["to"], b["to"], a["from"], b["from"])]
                    self.assertLessEqual(min(overlap), EPS, (a["name"], b["name"]))

    def test_tokamak_window_leaves_the_monitor_visible(self):
        model, owners = project_data("industrial/tokamak_jacket")
        frame = [box for box in model["elements"] if owners[box["uuid"]]["name"] == "window"]
        # Project the four sides onto the monitor face at half-unit texture resolution.
        for u, v in itertools.product(range(32), repeat=2):
            x, y = (u + .5) / 2, (v + .5) / 2
            covered = any(part["from"][0] <= x < part["to"][0] and part["from"][1] <= y < part["to"][1]
                          for part in frame)
            self.assertEqual(covered, not (3 <= x < 13 and 3 <= y < 13), (u, v))

    def test_steam_gallery_mounts_and_needle_pivot(self):
        model, owners = project_data("industrial/steam_gallery")
        source = ROOT / "src/client/java/br/com/quantumindustries/client/facility/SteamGallery.java"
        mounts = dict(re.findall(r'\b[A-Z]+\("([a-z]+)",\s*([\d.,\s]+)\)', source.read_text(encoding="utf-8")))
        self.assertEqual(set(mounts), self.MODULES["industrial/steam_gallery"])
        for name, values in mounts.items():
            with self.subTest(part=name):
                boxes = [b for b in model["elements"] if owners[b["uuid"]]["name"] == name]
                low = [min(b["from"][i] for b in boxes) for i in range(3)]
                high = [max(b["to"][i] for b in boxes) for i in range(3)]
                size = [b - a for a, b in zip(low, high)]
                anchor = [(a + b) / 2 for a, b in zip(low, high)]
                if name == "needle":
                    anchor[1] = low[1]  # Rotate at the foot of the pointer, not its midpoint.
                self.assertEqual([float(n) for n in values.split(",")], anchor + size)

    def test_pixel_scale(self):
        for path in (*PROJECTS, *self.MODULES):
            if Path(path).name not in ROTATIONS and path not in self.MODULES and path != "mechanical/mine_trestle":
                continue
            with self.subTest(path=path):
                model, _ = project_data(path)
                self.assertEqual(model["resolution"], {"width": 64, "height": 64})
                for box in model["elements"]:
                    size = [b - a for a, b in zip(box["from"], box["to"])]
                    self.assertGreaterEqual(min(size), .5, box["name"])
                    for face, (i, j) in AXES.items():
                        u, v, U, V = box["faces"][face]["uv"]
                        self.assertEqual((abs(U - u), abs(V - v)), (2 * size[i], 2 * size[j]), (box["name"], face))
                        self.assertTrue(all(x == int(x) for x in (u, v, U, V)), (box["name"], face))

    def test_motion_clearance(self):
        for path, moving in PROJECTS.items():
            name = Path(path).name
            # Cables and pipes never move. test_cable_connections.py checks their overlapping boxes in every shape.
            if name not in ROTATIONS or name.startswith(("copper_busbar", "insulated_conduit", "high_voltage_cable",
                                                                  "fluid_pipe", "glass_pipe", "refractory_pipe", "closed_refractory_pipe", "gas_pipe", "pneumatic_tube")):
                continue
            with self.subTest(name=name):
                data, owners = project_data(path)
                boxes = data["elements"]
                groups = [owners[b["uuid"]] for b in boxes]
                # The lid of a side and its port never appear together.
                pairs = [(i, j) for i, j in itertools.combinations(range(len(boxes)), 2)
                         if {groups[i]["name"].split("_")[0], groups[j]["name"].split("_")[0]} != {"lid", "port"}
                         or groups[i]["name"].split("_")[1] != groups[j]["name"].split("_")[1]]
                dynamic = [(i, j) for i, j in pairs if groups[i] != groups[j] and
                           any(groups[k]["name"] in moving for k in (i, j))]
                steps = 72
                for step in range(steps + 1):
                    poses = [transform(box, group, name, step / steps) for box, group in zip(boxes, groups)]
                    for index, (z, d, x, y, w, h, angle) in enumerate(poses):
                        cos, sin = abs(math.cos(angle)), abs(math.sin(angle))
                        # The head requires two empty cells beneath its shaft, checked by PrecisionLine.
                        axial = abs(z - 8) + d
                        if name == "bonding_head" and groups[index]["name"] in ("guide_rod", "die"):
                            self.assertGreaterEqual(z - d, -20 * step / steps - EPS)
                            axial = z + d - 8
                        over = max(axial, abs(x - 8) + w * cos + h * sin,
                                   abs(y - 8) + w * sin + h * cos)
                        self.assertLessEqual(over, 8 + EPS, (boxes[index]["name"], step))
                    for i, j in (dynamic if step else pairs):
                        if intersects(poses[i], poses[j]):
                            self.fail(f"{name} {step}/{steps}: {boxes[i]['name']} intersects {boxes[j]['name']}")

    def test_hermetic_door_opens_clear_of_its_frame(self):
        """An open leaf swings outside the block, so its boxes are checked here instead of in the sweep."""
        for name in ("lower_open", "upper_open", "upper_open_locked"):
            with self.subTest(name=name):
                data, owners = project_data("industrial/cryo_door_" + name)
                self.assertEqual(data["resolution"], {"width": 64, "height": 64})
                for a, b in itertools.combinations(data["elements"], 2):
                    self.assertTrue(any(a["to"][i] <= b["from"][i] + EPS or b["to"][i] <= a["from"][i] + EPS for i in range(3)),
                                    (a["name"], b["name"]))
                for box in data["elements"]:
                    size = [b - a for a, b in zip(box["from"], box["to"])]
                    self.assertGreaterEqual(min(size), .5, box["name"])
                    for face, (i, j) in AXES.items():
                        u, v, U, V = box["faces"][face]["uv"]
                        self.assertEqual((abs(U - u), abs(V - v)), (2 * size[i], 2 * size[j]), (box["name"], face))
                    if owners[box["uuid"]]["name"] in ("leaf", "glass"):
                        self.assertLessEqual(box["to"][2], 3, "the doorway behind the frame must stay open")
        states = json.loads((ASSETS / "blockstates/cryo_door.json").read_text())["variants"]
        self.assertEqual(len(states), 4 * (2 + 4))

    def test_connected_glass_frames_only_the_rim_of_a_window(self):
        for name in ("cryo_glass", "cryo_glass_frame"):
            data, owners = project_data("industrial/" + name)
            for box in data["elements"]:
                for face, (i, j) in AXES.items():
                    u, v, U, V = box["faces"][face]["uv"]
                    size = [b - a for a, b in zip(box["from"], box["to"])]
                    self.assertEqual((abs(U - u), abs(V - v)), (2 * size[i], 2 * size[j]), (name, box["name"], face))
        # Loose parts include alternatives for the same place, so only the assembled window is checked for overlaps.
        data, owners = project_data("industrial/cryo_glass")
        bars = [box for box in data["elements"] if owners[box["uuid"]]["name"] != "glass"]
        for a, b in itertools.combinations(bars, 2):
            self.assertTrue(any(a["to"][i] <= b["from"][i] + EPS or b["to"][i] <= a["from"][i] + EPS for i in range(3)),
                            (a["name"], b["name"]))

        parts = json.loads((ASSETS / "blockstates/cryo_glass.json").read_text())["multipart"]

        def drawn(**joined):
            state = {side: "true" if joined.get(side) else "false" for side in AXES}
            found = [p["apply"]["model"].rsplit("/")[1].removeprefix("cryo_glass_frame_") for p in parts
                     if all(state[k] == v for k, v in p.get("when", {}).items())]
            for name in found:
                self.assertTrue((ASSETS / f"models/block/cryo_glass_frame_{name}.json").is_file(), name)
            return found

        alone = drawn()
        self.assertEqual(sum(name.endswith("corner") for name in alone), 8)
        self.assertEqual(sum(name in ("top", "low", "side") for name in alone), 12)
        self.assertEqual(drawn(north=True, south=True, east=True, west=True, up=True, down=True), ["glass"])
        # The middle of a window in a wall: glass on four sides, air in front and behind.
        self.assertEqual(drawn(east=True, west=True, up=True, down=True), ["glass"])
        edge = drawn(east=True, west=True, down=True)
        self.assertFalse(any("corner" in name or name in ("low", "side") for name in edge), edge)
        self.assertEqual(edge.count("top"), 2)
        self.assertEqual(sum("corner" in name for name in drawn(east=True, down=True)), 2)

    def test_only_full_cryogenic_cubes_cull_shared_faces(self):
        for name in ("cryo_wall", "cryo_wall_formed", "cryo_glass_frame_glass"):
            box, = json.loads((ASSETS / f"models/block/{name}.json").read_text())["elements"]
            self.assertEqual({side: face["cullface"] for side, face in box["faces"].items()}, {s: s for s in AXES})
