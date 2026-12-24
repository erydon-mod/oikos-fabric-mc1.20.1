"""Rebuild the small Oikos resource set from the authored shelves and materials."""
import json
from pathlib import Path

from alum_tawed import collection as alum_tawed
from bookshelf import (DIRECTIONS, JOINTS, ROWS, bindings, cabinet, doorway, end_books,
                       joint, layout, pull, reverse)
from materials import BOOKS, WOODS, brass, leather, rgb, veneer

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/oikos"


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf8", newline="\n") as out:
        json.dump(obj, out, indent=2, ensure_ascii=False)
        out.write("\n")


def art(folder, index, maps):
    directory = ASSETS / "textures/block" / folder
    directory.mkdir(parents=True, exist_ok=True)
    for suffix, image in maps.items():
        image.save(directory / f"{index}{suffix}.png")


def model(name, parent, textures, elements=None):
    obj = {"parent": parent, "textures": textures}
    if elements is not None:
        obj["elements"] = elements
    write(ASSETS / "models" / (name + ".json"), obj)


def register(name, variants):
    bid = f"oikos:{name}"
    write(ASSETS / "blockstates" / (name+".json"), {"variants": variants})
    write(ROOT / "data/oikos/loot_tables/blocks" / (name+".json"), {
        "type": "minecraft:block", "pools": [{
            "rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
            "entries": [{"type": "minecraft:item", "name": bid}]
        }]
    })
    return bid


def book_models(material, layouts, joints):
    # Keep the original model locations stable for existing resource packs.
    prefix = "block/" if material == "leather" else f"block/{material}/"

    def bank(path, books):
        textures = bindings(books, material)
        textures["particle"] = next(iter(textures.values()))
        model(prefix + path, "minecraft:block/block", textures, books)

    for i, books in enumerate(layouts):
        bank(f"books/{i}", books)
    for (i, side), books in joints.items():
        bank(f"join/{i}_{side}", books)
    for side in ("left", "right"):
        bank(f"join/edge_{side}", end_books(side))

    item = cabinet(placed=False) + layouts[0] + list(reverse(layouts[1]))
    textures = {"particle": "#wood", **bindings(item, material)}
    model(f"block/{material}_bookshelf_inventory", "minecraft:block/block", textures, item)
    model(f"block/{material}_bookshelf_door_inventory", "minecraft:block/block",
          {**textures, "pull": "oikos:block/door_pull"}, item + pull())


def register_cases(material, ids, doors):
    for wood in WOODS:
        name = f"{wood}_{material}_bookshelf"
        texture = {"wood": f"oikos:block/{wood}/0"}
        model("block/" + name, "oikos:block/bookshelf", texture)
        model("item/" + name, f"oikos:block/{material}_bookshelf_inventory", texture)
        variants = {"facing="+side: {"model": "oikos:block/"+name, "y": i*90}
                    for i, side in enumerate(DIRECTIONS)}
        ids.append(register(name, variants))
        door = name + "_door"
        model("block/" + door + "_open", "oikos:block/door_frame", texture)
        model("item/" + door, f"oikos:block/{material}_bookshelf_door_inventory", texture)
        states = {}
        for facing, case in variants.items():
            for swing in ("false", "true"):
                states[f"{facing},open=false,swing_back={swing}"] = case
                states[f"{facing},open=true,swing_back={swing}"] = {
                    "model": case["model"]+"_door_open", "y": case["y"]}
        doors.append(register(door, states))


def generate():
    model("block/bookshelf", "minecraft:block/block", {"particle": "#wood"}, cabinet())
    model("block/door_frame", "minecraft:block/block", {"particle": "#wood"}, doorway())
    art("", "door_pull", brass())
    model("block/door_pull", "minecraft:block/block",
          {"particle": "#pull", "pull": "oikos:block/door_pull"}, pull())
    for wood in WOODS:
        plank = veneer(wood)
        for i in range(36):
            x, y = i % 6 * 64, i // 6 * 64
            art(wood, i, {key: image.crop((x, y, x+64, y+64)) for key, image in plank.items()})

    for i in range(len(BOOKS)):
        art("leather", i, leather(i))
    book_models("leather", [layout(i) for i in range(len(ROWS))],
                {(i, side): joint(i, side) for i in range(len(JOINTS)) for side in ("left", "right")})

    pale = alum_tawed()
    for key, layers in pale.art.items():
        art("alum_tawed", key[2:], {suffix: rgb(layer) for suffix, layer in zip(("", "_s", "_n"), layers)})
    book_models("alum_tawed", pale.layouts, pale.joints)

    ids, doors = [], []
    for material in ("leather", "alum_tawed"):
        register_cases(material, ids, doors)
    for tag in ("minecraft/tags/blocks/mineable/axe", "oikos/tags/blocks/bookshelves",
                "oikos/tags/items/bookshelves"):
        write(ROOT / "data" / (tag+".json"), {"replace": False, "values": ids + doors})
    write(ROOT / "data/minecraft/tags/blocks/enchantment_power_provider.json",
          {"replace": False, "values": ids})


if __name__ == "__main__":
    generate()
