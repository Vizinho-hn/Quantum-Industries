import json
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "src/main/resources"
ASSETS = RESOURCES / "assets/quantumindustries"
DATA = RESOURCES / "data/quantumindustries"
EQUIPMENT = (
    "mining_hammer", "mechanical_excavator", "impact_pickaxe", "geological_hammer",
    "ore_pouch", "mining_helmet", "modular_backpack", "portable_workbench",
    "mechanical_scythe", "portable_saw", "retractable_grappling_hook",
)


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


class PersonalEngineeringTest(unittest.TestCase):
    def test_regular_crafts_and_models(self):
        for item in (*EQUIPMENT, "backpack_expansion"):
            with self.subTest(item=item):
                recipe = read(DATA / f"recipe/{item}.json")
                self.assertEqual(recipe["type"], "minecraft:crafting_shaped")
                self.assertEqual(recipe["result"]["id"], f"quantumindustries:{item}")
                self.assertTrue(read(ASSETS / f"items/{item}.json")["model"])
                self.assertTrue(read(ASSETS / f"models/item/{item}.json")["elements"])
                self.assertTrue(read(ROOT / f"design/personal-engineering/{item}.bbmodel")["elements"])

    def test_all_equipment_chapters_are_readable_and_localized(self):
        catalog = (ROOT / "src/main/java/br/com/quantumindustries/research/GuidebookCatalog.java").read_text(
            encoding="utf-8"
        )
        languages = [read(ASSETS / f"lang/{lang}.json") for lang in ("pt_br", "en_us")]
        for item in EQUIPMENT:
            self.assertIn(f'chapter("{item}", null, 0,', catalog)
            for language in languages:
                self.assertTrue(language[f"item.quantumindustries.{item}"])
                for key in ("title", "subtitle", "paragraph_0", "paragraph_1", "operation"):
                    self.assertTrue(language[f"guidebook.quantumindustries.{item}.{key}"])
