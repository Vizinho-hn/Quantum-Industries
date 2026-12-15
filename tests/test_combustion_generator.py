"""Contract tests for the Era II Combustion Generator."""
import json
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
ASSETS = REPO / "src/main/resources/assets/quantumindustries"
DATA = REPO / "src/main/resources/data/quantumindustries"
JAVA_MAIN = REPO / "src/main/java/br/com/quantumindustries"
JAVA_CLIENT = REPO / "src/client/java/br/com/quantumindustries"


class CombustionGeneratorContractTest(unittest.TestCase):
    def test_registrations_capabilities_and_menu(self):
        blocks = (JAVA_MAIN / "core/ModBlocks.java").read_text(encoding="utf-8")
        items = (JAVA_MAIN / "ModItems.java").read_text(encoding="utf-8")
        menus = (JAVA_MAIN / "core/ModMenuTypes.java").read_text(encoding="utf-8")
        client_menus = (JAVA_CLIENT / "client/ClientMenus.java").read_text(encoding="utf-8")
        caps = (JAVA_MAIN / "fluid/ModFluidCapabilities.java").read_text(encoding="utf-8")
        faces = (JAVA_MAIN / "logistics/MachineFaces.java").read_text(encoding="utf-8")
        routing = (JAVA_MAIN / "logistics/ItemRouting.java").read_text(encoding="utf-8")

        self.assertIn("COMBUSTION_GENERATOR =", blocks)
        self.assertIn("COMBUSTION_GENERATOR_ENTITY =", blocks)
        self.assertIn("registerSimpleBlockItem(ModBlocks.COMBUSTION_GENERATOR)", items)
        self.assertIn("COMBUSTION_GENERATOR_MENU =", menus)
        self.assertIn("COMBUSTION_GENERATOR_MENU.get()", client_menus)
        self.assertIn("COMBUSTION_GENERATOR_ENTITY.get(), CombustionGeneratorBlockEntity::energyPort", caps)
        self.assertIn("Capabilities.Fluid.BLOCK, ModBlocks.COMBUSTION_GENERATOR_ENTITY.get()", caps)
        self.assertIn("Capabilities.Item.BLOCK, ModBlocks.COMBUSTION_GENERATOR_ENTITY.get()", caps)
        self.assertIn("CombustionGeneratorBlockEntity", faces)
        self.assertIn("CombustionGeneratorBlockEntity", routing)

    def test_models_bbmodel_bounds_and_variants(self):
        blockstate = json.loads((ASSETS / "blockstates/combustion_generator.json").read_text(encoding="utf-8"))
        variants = blockstate["variants"]
        for rotation, facing in enumerate(("north", "east", "south", "west")):
            for lit in ("false", "true"):
                key = f"facing={facing},lit={lit}"
                self.assertIn(key, variants)
                self.assertEqual(variants[key].get("y", 0), rotation * 90)
                suffix = "_lit" if lit == "true" else ""
                self.assertEqual(variants[key]["model"], f"quantumindustries:block/combustion_generator{suffix}")

        bbmodel = json.loads((REPO / "design/mechanical/combustion_generator.bbmodel").read_text(encoding="utf-8"))
        self.assertEqual(bbmodel["name"], "combustion_generator")
        original = {el["name"]: (el["from"], el["to"]) for el in bbmodel["elements"]}
        self.assertEqual(len(original), len(bbmodel["elements"]))
        moving = {"high_rod", "low_rod", "high_piston", "low_piston"}
        self.assertTrue(moving.issubset(original))
        self.assertEqual(max(hi[1] for lo, hi in original.values()), 16)
        for cube in bbmodel["elements"]:
            self.assertEqual(set(cube["faces"]), {"north", "east", "south", "west", "up", "down"}, cube["name"])
        enabled = {cube["name"]: {side for side, face in cube["faces"].items() if face["texture"] is not None}
                   for cube in bbmodel["elements"]}

        for suffix in ("", "_lit"):
            model_path = ASSETS / f"models/block/combustion_generator{suffix}.json"
            self.assertTrue(model_path.exists(), str(model_path))
            model = json.loads(model_path.read_text(encoding="utf-8"))
            self.assertGreaterEqual(len(model["elements"]), 20)
            # Running pistons are drawn by ProcessAssembly and must not also be baked in.
            expected = {name: box for name, box in original.items() if not suffix or name not in moving}
            self.assertEqual(len(model["elements"]), len(expected))
            self.assertEqual({el["name"]: (el["from"], el["to"]) for el in model["elements"]}, expected)
            for el in model["elements"]:
                self.assertEqual(set(el["faces"]), enabled[el["name"]], el["name"])
                for axis, limit in enumerate((16.0, 16.0, 16.0)):
                    lo, hi = el["from"][axis], el["to"][axis]
                    self.assertGreaterEqual(lo, 0.0, f"{el['name']} axis {axis}")
                    self.assertLessEqual(hi, limit, f"{el['name']} axis {axis}")
                    self.assertGreaterEqual(hi - lo, 0.5, f"sliver on {el['name']} axis {axis}")

        item_def = json.loads((ASSETS / "items/combustion_generator.json").read_text(encoding="utf-8"))
        self.assertEqual(item_def["model"]["model"], "quantumindustries:block/combustion_generator")

    def test_recipe_loot_pickaxe_codex_and_catalog(self):
        recipe = json.loads((DATA / "recipe/combustion_generator.json").read_text(encoding="utf-8"))
        self.assertEqual(recipe, {"type": "quantumindustries:foundations", "craft": "combustion_generator"})

        loot = json.loads((DATA / "loot_table/blocks/combustion_generator.json").read_text(encoding="utf-8"))
        self.assertEqual(loot["pools"][0]["entries"][0]["name"], "quantumindustries:combustion_generator")

        pickaxe = json.loads((REPO / "src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json").read_text(encoding="utf-8"))
        self.assertIn("quantumindustries:combustion_generator", pickaxe["values"])

        codex = (JAVA_MAIN / "research/GuidebookCatalog.java").read_text(encoding="utf-8")
        catalog = (JAVA_MAIN / "engineering/TechnologyCatalog.java").read_text(encoding="utf-8")
        self.assertIn('machine("combustion_generator"', codex)
        self.assertIn('"combustion_generator"', catalog)
        self.assertIn('"combustion_generator>copper_busbar"', catalog)
        self.assertIn('"refractory_pipe>combustion_generator"', catalog)

    def test_localization_parity(self):
        en = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
        pt = json.loads((ASSETS / "lang/pt_br.json").read_text(encoding="utf-8"))
        required = (
            "block.quantumindustries.combustion_generator",
            "item.quantumindustries.combustion_generator",
            "message.quantumindustries.combustion_generator.status",
            "message.quantumindustries.combustion_generator.fluid",
            "guidebook.quantumindustries.combustion_generator.title",
            "guidebook.quantumindustries.combustion_generator.operation",
            "gui.quantumindustries.qui.comb.fuels",
            "gui.quantumindustries.qui.comb.lava_card",
            "gui.quantumindustries.qui.comb.solid_card",
        )
        for key in required:
            self.assertIn(key, en, f"Missing in en_us: {key}")
            self.assertIn(key, pt, f"Missing in pt_br: {key}")


if __name__ == "__main__":
    unittest.main()
