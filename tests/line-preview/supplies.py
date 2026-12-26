"""Build the local ATM11 load-test supply list from the installed pack, without running its Groovy files."""
import argparse
import ast
import json
from collections import Counter
from pathlib import Path


def sources(instance: Path) -> Counter:
    scripts = instance / "kubegroovy"
    items = (scripts / "startup_scripts/gametest/atm_star.groovy").read_text(encoding="utf-8")
    recipes = scripts / "data/allthemods/recipe/atm_star"

    def inputs(name):
        body = items.split(f"'{name}': [", 1)[1].split("\n        ]", 1)[0]
        return [spec for spec in ast.literal_eval("[" + body + "]") if spec]

    def recipe(name):
        return json.loads((recipes / (name + ".json")).read_bytes())

    # Only bootstrap the real test's leaf ingredients, including exact component predicates.
    chain = ["allthetweaks:" + item for item in (
        "mini_exit", "mini_nether", "mini_end", "dragon_soul", "oblivion_shard", "withers_compass",
        "improbable_probability_device", "nexium_emitter", "philosophers_fuel", "pulsating_black_hole",
        "dimensional_seed",
    )] + ["mysticalagradditions:creative_essence"]
    stock = Counter()
    for name in chain:
        stock.update(part for part in inputs(name) if part not in chain)
    for index in range(1, 6):
        fragment = recipe(f"fragment_{index}")
        if index == 4:
            stock.update(part for part in fragment["components"] if part not in chain)
        else:
            for part in fragment["ingredients"]:
                if part["ingredient"] not in chain:
                    stock[part["ingredient"]] += part["count"]
    table = recipe("patrick_star")
    stock.update(table["key"][c] for row in table["pattern"] for c in row if c != " ")

    def unpack(block, ingredient, amount=9):
        stock[ingredient] += amount * stock.pop(block)

    for alloy in ("allthemodium", "vibranium"):
        prefix = f"allthemodium:unobtainium_{alloy}"
        unpack(prefix + "_block", prefix + "_alloy_ingot")
    for name in list(stock):
        if name.startswith("allthecompressed:") and name.endswith("x"):
            unpack(name, name[:-2] + str(int(name[-2])-1) + "x")
    unpack("mysticalagradditions:insanium_block", "mysticalagradditions:insanium_essence")
    unpack("mysticalagradditions:insanium_gemstone_block", "mysticalagradditions:insanium_gemstone")
    crystals = stock.pop("minecraft:end_crystal")
    stock["minecraft:glass"] += 7 * crystals
    stock["minecraft:ghast_tear"] += crystals
    eyes = stock.pop("minecraft:ender_eye") + crystals
    stock["minecraft:ender_pearl"] += eyes
    stock["minecraft:blaze_powder"] += eyes
    # Force a nested assembler job before the two alloy blocks can be compressed.
    stock["allthemodium:unobtainium_vibranium_alloy_ingot"] -= 1
    stock["allthemodium:unobtainium_ingot"] += 1
    stock["allthemodium:vibranium_ingot"] += 1
    stock["allthemodium:piglich_heart"] += 2
    stock["evilcraft:dark_gem"] += 4
    if any(n <= 0 or item.startswith(("allthetweaks:", "kubegroovy:atm_star_shard")) or item in chain
           for item, n in stock.items()):
        raise ValueError("Unexpected starting material or pre-crafted intermediate")
    return stock


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("instance", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    items = sources(args.instance)
    with args.output.open("x", encoding="utf-8") as out:
        json.dump(items, out, sort_keys=True, indent=2)
    print(f"{len(items)} input types, {sum(items.values())} items")
