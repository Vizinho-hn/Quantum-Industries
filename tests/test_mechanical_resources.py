import base64
import itertools
import json
import math
import struct
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/quantumindustries'
DATA = ROOT / 'src/main/resources/data/quantumindustries'
NAMES = ('mechanical_sawmill', 'mechanical_shaft_block', 'primitive_water_wheel')


class MechanicalResourcesTest(unittest.TestCase):
    def test_every_vanilla_log_family_has_a_species_preserving_process(self):
        files = list((DATA / 'recipe/sawing').glob('*.json'))
        self.assertEqual(len(files), 11)
        seen = set()
        for file in files:
            recipe = json.loads(file.read_text(encoding='utf8'))
            self.assertEqual(recipe['type'], 'quantumindustries:mechanical_processing')
            self.assertEqual(recipe['result'], {'id': 'minecraft:' + file.stem + '_planks', 'count': 6})
            self.assertEqual(recipe['mechanical_load'], 6)
            self.assertEqual(recipe['ticks'], 100)
            self.assertEqual(recipe['research'], 'mechanical_transmission')
            self.assertEqual(len(recipe['inputs']), 4)
            self.assertTrue(seen.isdisjoint(recipe['inputs']))
            seen.update(recipe['inputs'])
        self.assertEqual(len(seen), 44)

    def test_static_and_animated_geometry_are_not_drawn_twice(self):
        parts = json.loads((ASSETS / 'mechanical/parts.json').read_text(encoding='utf8'))
        for name in NAMES:
            boxes = parts[name]
            base = json.loads((ASSETS / f'models/block/{name}.json').read_text(encoding='utf8'))
            item = json.loads((ASSETS / f'models/item/{name}.json').read_text(encoding='utf8'))
            self.assertEqual(len(base['elements']), sum(b['group'] == 'base' for b in boxes))
            self.assertEqual(len(item['elements']), sum(b['group'] in (('rotor',) if 'shaft' in name else ('base', 'rotor', 'carriage')) for b in boxes))
            for box in boxes:
                self.assertTrue(all(0 <= a < b <= 16 for a, b in zip(box['from'], box['to'])))
            bb = json.loads((ROOT / f'design/mechanical/{name}.bbmodel').read_text(encoding='utf8'))
            self.assertEqual(len(bb['elements']), len(boxes))
            embedded = base64.b64decode(bb['textures'][0]['source'].split(',', 1)[1])
            texture_name, size = ('mechanical_shaft_a', 32) if 'shaft' in name else ('mechanical_workshop', 128)
            if name == "mechanical_sawmill":
                texture_name = name
            if name == "primitive_water_wheel":
                texture_name = "water_wheel_d"
            self.assertEqual(embedded, (ASSETS / f'textures/block/{texture_name}.png').read_bytes())
            self.assertEqual(struct.unpack('>II', embedded[16:24]), (size, size))
    def test_sawmill_belt_deck_and_coaxial_ports(self):
        boxes = json.loads((ASSETS / 'mechanical/parts.json').read_text())['mechanical_sawmill']
        ports = [box for box in boxes if '4x4 coupling' in box['name']]
        self.assertEqual(len(ports), 2)
        self.assertEqual([ports[0]['from'][0], ports[1]['to'][0]], [0, 16])
        for port in ports:
            self.assertEqual(port['group'], 'rotor')
            self.assertEqual(port['from'][1:], [6, 6])
            self.assertEqual(port['to'][1:], [10, 10])
        self.assertEqual(sum('set tooth' in box['name'] for box in boxes), 16)
        for edge in (0, 16):
            rollers = [box for box in boxes if box['group'] == 'carriage'
                       and edge in (box['from'][2], box['to'][2])]
            self.assertEqual(len(rollers), 2)
            self.assertTrue(all(box['to'][1] == 12 for box in rollers))
        geo = json.loads((ASSETS / 'geckolib/models/block/mechanical_sawmill.geo.json').read_text())
        bones = {bone['name']: bone for bone in geo['minecraft:geometry'][0]['bones']}
        self.assertEqual(bones['rotor']['pivot'], [0, 8, 0])
        self.assertEqual(bones['crank']['parent'], 'rotor')
        for part in boxes:
            for x, y, z in itertools.product(*zip(part['from'], part['to'])):
                rotation = part.get('rotation')
                if rotation:
                    px, py, pz = rotation['origin']
                    angle = math.radians(rotation['angle'])
                    c, s = math.cos(angle), math.sin(angle)
                    if rotation['axis'] == 'x':
                        y, z = py + (y - py) * c - (z - pz) * s, pz + (y - py) * s + (z - pz) * c
                    else:
                        x, y = px + (x - px) * c - (y - py) * s, py + (x - px) * s + (y - py) * c
                self.assertTrue(all(-.0001 <= coordinate <= 16.0001 for coordinate in (x, y, z)), part['name'])
                if part['group'] in ('rotor', 'crank'):
                    self.assertLessEqual(math.hypot(y - 8, z - 8), 8, part['name'])

    def test_orientations_loot_and_item_definitions(self):
        for name in NAMES:
            states = json.loads((ASSETS / f'blockstates/{name}.json').read_text(encoding='utf8'))['variants']
            self.assertEqual(set(states), {'axis=x', 'axis=y', 'axis=z'} if 'shaft' in name else
                             {'facing=north','facing=east','facing=south','facing=west'})
            definition = json.loads((ASSETS / f'items/{name}.json').read_text(encoding='utf8'))
            self.assertEqual(definition['model']['model'], 'quantumindustries:item/'+name)
            loot = json.loads((DATA / f'loot_table/blocks/{name}.json').read_text(encoding='utf8'))
            self.assertEqual(loot['pools'][0]['entries'][0]['name'], 'quantumindustries:'+name)

    def test_new_machine_translations_exist_on_both_sides(self):
        for locale in ('pt_br', 'en_us'):
            lang = json.loads((ASSETS / f'lang/{locale}.json').read_text(encoding='utf8'))
            for name in NAMES:
                self.assertTrue(lang['block.quantumindustries.'+name].strip())
            for key in ('sawmill.help','sawmill.status','mechanical.help','mechanical.running',
                        'mechanical.stopped','mechanical.network','wheel.status'):
                self.assertTrue(lang['gui.quantumindustries.'+key].strip())


if __name__ == '__main__':
    unittest.main()
