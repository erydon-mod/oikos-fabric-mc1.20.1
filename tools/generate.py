"""Rebuild the small Oikos resource set from the authored shelves and materials."""
import json
from pathlib import Path

from bookshelf import DIRECTIONS, JOINTS, ROWS, bindings, cabinet, joint, layout, reverse
from materials import BOOKS, WOODS, leather, veneer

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
    model("block/bookshelf", "minecraft:block/block", {"particle": "#wood"}, cabinet())
    item = cabinet(placed=False) + layout(0) + list(reverse(layout(1)))
    model("block/leather_bookshelf_inventory", "minecraft:block/block",
          {"particle": "#wood", **bindings(item)}, item)
    ids = []
    for wood in WOODS:
        plank = veneer(wood)
        for i in range(36):
            x, y = i % 6 * 64, i // 6 * 64
            art(wood, i, {key: image.crop((x, y, x+64, y+64)) for key, image in plank.items()})
        name = f"{wood}_leather_bookshelf"
        bid = f"oikos:{name}"
        ids.append(bid)
        texture = {"wood": f"oikos:block/{wood}/0"}
        model("block/" + name, "oikos:block/bookshelf", texture)
        model("item/" + name, "oikos:block/leather_bookshelf_inventory", texture)
        variants = {"facing="+side: {"model": "oikos:block/"+name, "y": i*90}
                    for i, side in enumerate(DIRECTIONS)}
        write(ASSETS / "blockstates" / (name+".json"), {"variants": variants})
        write(ROOT / "data/oikos/loot_tables/blocks" / (name+".json"), {
            "type": "minecraft:block", "pools": [{
                "rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": bid}]
            }]
        })
    for tag in ("minecraft/tags/blocks/mineable/axe", "minecraft/tags/blocks/enchantment_power_provider",
                "oikos/tags/blocks/bookshelves", "oikos/tags/items/bookshelves"):
        write(ROOT / "data" / (tag+".json"), {"replace": False, "values": ids})


if __name__ == "__main__":
    generate()
