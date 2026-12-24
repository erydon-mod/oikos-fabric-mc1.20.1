# ERYDON Oikos

A furniture mod for **Minecraft 1.20.1 on Fabric**. The first collection is a double-sided bookshelf filled with leather-bound books.

![Polished walnut, mahogany and oak shelves with all twelve bindings](docs/bookshelf.png)

## Building a library

Look for **ERYDON Oikos** or **Functional Blocks** in Creative. Search for `bookshelf` or the name of the wood. The first two rows face you when you place the shelf. The other side has two rows in a different arrangement. The top, bottom and ends are solid polished wood.

| Finish | Give command |
| --- | --- |
| Walnut | `/give @s oikos:walnut_leather_bookshelf` |
| Mahogany | `/give @s oikos:mahogany_leather_bookshelf` |
| Oak | `/give @s oikos:oak_leather_bookshelf` |

All three styles count towards enchanting power. The books are decorative. There is no book storage or crafting recipe in this first version. An axe mines the shelf quickly and it drops intact.

Each of the [twelve arrangements](docs/arrangements.png) combines individual 3D books, with varying spine widths, heights, gilding and page edges. Some include horizontal stacks. Place several shelves together to build a book wall. A block keeps its layout when you reload the world. Reversing its facing swaps which arrangement you see from each side.

![Front and reverse of six connected walnut shelves](docs/library.png)

The illustrations are offline renders of the actual models with simulated lighting. This divider uses north-facing shelves at X 11–13, Y 64–65, Z 3 to show all twelve arrangements across six blocks.

## Requirements

- Minecraft 1.20.1, Java 17, Fabric Loader 0.16.10 or later and Fabric API 0.92.11+1.20.1 or later for the same game version.
- The 64× textures and Synapheia logic are included. ERYDON and the Collection packs are optional. If ERYDON, Themelios or Daedalon are installed, use compatible generation 2 builds.
- For Sodium 0.5 on this game version, include a compatible Indium build for the Fabric Renderer API. Positionless previews and clients with no Fabric renderer use fixed 3D arrangements and the first wood tile.

## How it works

The cabinet and book banks are separate. All three cases share 12 north-facing book models, baked in four rotations. The 12 placed states are just the three wood choices and four facings. The book layout adds no block states, block entities, neighbour searches or ticking.

Oikos uses the single-cell portion of ERYDON's Synapheia code. `SynapheiaRepeatSelection.STAGGERED_RANDOM` selects between two pools of six by position. One hash selects a precomputed pair of distinct layouts from the chosen pool. Adjacent blocks along any axis use opposite pools, including when one is reversed. The 60 possible ordered pairs reuse the same baked models.

Each wood starts as one continuous 384×384 grain map cut into 36 tiles. The world-aligned grid and surface projection from ERYDON's `ErydonCtmService` and `SpiralStairCtmGeometry` operate on the final rotated cabinet. The texture phase follows the world, including at negative coordinates. Book covers keep their own UVs.

The model loader builds and shares immutable meshes for each resource reload. The cabinet uses 22 quads, each bank uses 55–62, and a complete shelf uses 134–142 before neighbour culling. A fully occluded bank can be skipped. The generation tools discard covered book ends and keep exposed page edges.

## Development

Use a JDK 17 toolchain and the Gradle wrapper. Run `./gradlew check` or `.\gradlew.bat check` on Windows. If a sync client locks temporary results, add `-PoikosBuildDir=<local-folder>` to use a different build directory. Tests use Fabric Loader, Minecraft's model parser and quad baker, and Indigo in a headless test process.

The checked-in resources are ready to use. To edit the native artwork and geometry, use Python with NumPy and Pillow as listed in `tools/requirements.txt`.

- `tools/materials.py` defines the bindings and the three periodic wood grains.
- `tools/bookshelf.py` defines the cabinet, book shapes and shelf layouts.
- `python tools/generate.py` rebuilds the block textures, models, states, tags and loot.
- `python tools/preview.py` renders the illustrations from the generated assets.

The art is original to Oikos. See [licence](LICENSE) and [notices](THIRD_PARTY_NOTICES.md).
