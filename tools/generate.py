"""Rebuild the small Oikos resource set from the authored shelves and materials."""
import json
from pathlib import Path

from bookshelf import (DIRECTIONS, JOINTS, ROWS, bindings, cabinet, doorway, end_books,
                       joint, layout, pull, reverse)
from materials import BOOKS, WOODS, brass, leather, veneer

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


def generate():
    for i in range(len(BOOKS)):
        art("leather", i, leather(i))
    for i in range(len(ROWS)):
        books = layout(i)
        textures = bindings(books)
        textures["particle"] = next(iter(textures.values()))
        model(f"block/books/{i}", "minecraft:block/block", textures, books)
    for i in range(len(JOINTS)):
        for side in ("left", "right"):
            books = joint(i, side)
            textures = bindings(books)
            textures["particle"] = next(iter(textures.values()))
            model(f"block/join/{i}_{side}", "minecraft:block/block", textures, books)
    for side in ("left", "right"):
        books = end_books(side)
        textures = bindings(books)
        textures["particle"] = next(iter(textures.values()))
        model(f"block/join/edge_{side}", "minecraft:block/block", textures, books)
    model("block/bookshelf", "minecraft:block/block", {"particle": "#wood"}, cabinet())
    item = cabinet(placed=False) + layout(0) + list(reverse(layout(1)))
    model("block/leather_bookshelf_inventory", "minecraft:block/block",
          {"particle": "#wood", **bindings(item)}, item)
    art("", "door_pull", brass())
    handle = {"pull": "oikos:block/door_pull"}
    model("block/door_pull", "minecraft:block/block", {"particle": "#pull", **handle}, pull())
    model("block/door_frame", "minecraft:block/block", {"particle": "#wood"}, doorway())
    model("block/leather_bookshelf_door_inventory", "minecraft:block/block",
          {"particle": "#wood", **bindings(item), **handle}, item + pull())
    ids, doors = [], []
    for wood in WOODS:
        plank = veneer(wood)
        for i in range(36):
            x, y = i % 6 * 64, i // 6 * 64
            art(wood, i, {key: image.crop((x, y, x+64, y+64)) for key, image in plank.items()})
        name = f"{wood}_leather_bookshelf"
        texture = {"wood": f"oikos:block/{wood}/0"}
        model("block/" + name, "oikos:block/bookshelf", texture)
        model("item/" + name, "oikos:block/leather_bookshelf_inventory", texture)
        variants = {"facing="+side: {"model": "oikos:block/"+name, "y": i*90}
                    for i, side in enumerate(DIRECTIONS)}
        ids.append(register(name, variants))
        door = name + "_door"
        model("block/" + door + "_open", "oikos:block/door_frame", texture)
        model("item/" + door, "oikos:block/leather_bookshelf_door_inventory", texture)
        states = {}
        for facing, case in variants.items():
            for swing in ("false", "true"):
                states[f"{facing},open=false,swing_back={swing}"] = case
                states[f"{facing},open=true,swing_back={swing}"] = {
                    "model": case["model"]+"_door_open", "y": case["y"]}
        doors.append(register(door, states))
    for tag in ("minecraft/tags/blocks/mineable/axe", "oikos/tags/blocks/bookshelves",
                "oikos/tags/items/bookshelves"):
        write(ROOT / "data" / (tag+".json"), {"replace": False, "values": ids + doors})
    write(ROOT / "data/minecraft/tags/blocks/enchantment_power_provider.json",
          {"replace": False, "values": ids})


if __name__ == "__main__":
    generate()
