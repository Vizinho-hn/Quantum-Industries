import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/quantumindustries"
DATA = ROOT / "src/main/resources/data/quantumindustries"
JAVA = ROOT / "src/main/java/br/com/quantumindustries"
CLIENT = ROOT / "src/client/java/br/com/quantumindustries/client"


class ParticleAcceleratorContractTest(unittest.TestCase):
    def test_registrations_and_declaration_order(self):
        blocks = (JAVA / "core/ModBlocks.java").read_text(encoding="utf-8")
        items = (JAVA / "ModItems.java").read_text(encoding="utf-8")
        tabs = (JAVA / "core/ModCreativeTabs.java").read_text(encoding="utf-8")
        console = (JAVA / "facility/ConsoleBlock.java").read_text(encoding="utf-8")
        facility = (JAVA / "facility/Facility.java").read_text(encoding="utf-8")

        for name in ("ACCELERATOR_GUIDE", "ACCELERATOR_CORNER", "PARTICLE_ACCELERATOR"):
            self.assertIn(name + " =", blocks)
            self.assertIn(name + " =", items)
            self.assertIn(f"ModItems.{name}.get()", tabs)
        self.assertLess(blocks.index("PARTICLE_ACCELERATOR ="), blocks.index("FACILITY_ENTITY ="))
        self.assertIn("PARTICLE_ACCELERATOR.get()", blocks)
        self.assertIn("MINERAL_CARTRIDGE", items)
        self.assertIn("PULSE_WITNESS", items)
        self.assertIn("PARTICLE_ACCELERATOR", console)
        self.assertIn("new ParticleAccelerator(pos, state)", facility)

    def test_assets_recipes_loot_and_tags(self):
        for rel in (
            "blockstates/particle_accelerator.json",
            "blockstates/accelerator_guide.json",
            "blockstates/accelerator_corner.json",
            "models/block/particle_accelerator.json",
            "models/block/accelerator_guide.json",
            "models/block/accelerator_corner.json",
            "models/item/particle_accelerator.json",
            "models/item/mineral_cartridge.json",
            "models/item/pulse_witness.json",
            "items/particle_accelerator.json",
            "items/accelerator_guide.json",
            "items/accelerator_corner.json",
            "items/mineral_cartridge.json",
            "items/pulse_witness.json",
            "textures/block/particle_accelerator.png",
            "textures/block/accelerator_guide.png",
            "textures/block/accelerator_corner.png",
            "textures/item/mineral_cartridge.png",
            "textures/item/pulse_witness.png",
            "geckolib/models/block/particle_accelerator.geo.json",
        ):
            self.assertTrue((ASSETS / rel).is_file(), f"Missing asset {rel}")

        for rec in (
            "particle_accelerator.json",
            "accelerator_guide.json",
            "accelerator_corner.json",
            "mineral_cartridge.json",
            "calibrated_core_from_witness.json",
        ):
            self.assertTrue((DATA / "recipe" / rec).is_file(), f"Missing recipe {rec}")

        for block in ("particle_accelerator", "accelerator_guide", "accelerator_corner"):
            self.assertTrue((DATA / "loot_table/blocks" / f"{block}.json").is_file())

        pickaxe = json.loads((ROOT / "src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json").read_text(encoding="utf-8"))
        for block in ("particle_accelerator", "accelerator_guide", "accelerator_corner"):
            self.assertIn(f"quantumindustries:{block}", pickaxe["values"])

    def test_catalogs_jei_and_client_hooks(self):
        guide = (JAVA / "research/GuidebookCatalog.java").read_text(encoding="utf-8")
        tech = (JAVA / "engineering/TechnologyCatalog.java").read_text(encoding="utf-8")
        jei = (CLIENT / "jei/QuantumJeiPlugin.java").read_text(encoding="utf-8")
        assembly = (CLIENT / "render/ProcessAssembly.java").read_text(encoding="utf-8")

        self.assertIn('"particle_accelerator"', guide)
        self.assertIn('"particle_accelerator"', tech)
        self.assertIn('"accelerator_guide:particle_accelerator"', tech)
        self.assertIn('"accelerator_corner:particle_accelerator"', tech)
        self.assertIn('"mineral_cartridge:-"', tech)
        self.assertIn('"pulse_witness:-"', tech)
        self.assertIn('"particle_accelerator"', jei)
        self.assertIn("PARTICLE_ACCELERATOR", assembly)

    def test_localization_parity(self):
        en = json.loads((ASSETS / "lang/en_us.json").read_text(encoding="utf-8"))
        pt = json.loads((ASSETS / "lang/pt_br.json").read_text(encoding="utf-8"))
        for key in (
            "block.quantumindustries.particle_accelerator",
            "block.quantumindustries.accelerator_guide",
            "block.quantumindustries.accelerator_corner",
            "item.quantumindustries.mineral_cartridge",
            "item.quantumindustries.pulse_witness",
            "guidebook.quantumindustries.particle_accelerator.title",
            "gui.quantumindustries.engineering.chain.accelerator",
        ):
            self.assertTrue(en.get(key), key)
            self.assertTrue(pt.get(key), key)


if __name__ == "__main__":
    unittest.main()
