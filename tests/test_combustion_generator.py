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
