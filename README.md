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

Each of the [twelve arrangements](docs/arrangements.png) combines individual 3D books. Look for the star and crescent on the indigo spine, the gold vine on green leather and the red label on the buff binding. Some volumes lie flat, exposing their decorated covers. A block keeps its arrangement when you reload the world. Reversing its facing swaps the two sides.

Build a continuous row by placing shelves of the same wood side by side. Only the two outer uprights remain. The books fill the space between them, even if you place some shelves from the other side. Break the row and the exposed ends regain their uprights. Changing wood or turning a corner starts a separate case.

![Front and reverse of six connected walnut shelves](docs/library.png)

The illustrations use the actual models and material maps with simulated studio lighting. This divider uses north-facing shelves at X 11–13, Y 64–65, Z 3 to show all twelve arrangements across six blocks.

## Materials

Walnut has a deep chocolate grain, mahogany is a warmer dark brown and oak is light honey. With a [LabPBR](https://shaderlabs.org/wiki/LabPBR_Material_Standard) shader, the gold lettering and ornament catch the light, the leather has a soft sheen, the wood has a polished surface and the pages stay matte. Select LabPBR in your shader's resource pack settings to see these reflections.

The specular and normal maps use the same texel grid as the colour artwork. The normals round the book spines and pick out the ribs and tooling. The height channel stays flat to keep the lettering and grain aligned. A namespace-specific atlas filter keeps the shader maps out of the base colour atlas.

## Requirements

- Minecraft 1.20.1, Java 17, Fabric Loader 0.16.10 or later and Fabric API 0.92.11+1.20.1 or later for the same game version.
- The 64× textures and Synapheia logic are included. ERYDON and the Collection packs are optional. If ERYDON, Themelios or Daedalon are installed, use compatible generation 2 builds.
- For Sodium 0.5 on this game version, include a compatible Indium build for the Fabric Renderer API. Positionless previews and clients with no Fabric renderer show a self-contained case, fixed 3D arrangements and the first wood tile.

## How it works

The cabinet and book banks are separate. All three cases share 12 north-facing book models, baked in four rotations. The 12 placed states are just the three wood choices and four facings. Synapheia selects the books from the block position alone. During a chunk rebuild, the renderer checks the two immediate side neighbours to choose the uprights and shelf width. There are no saved join flags, block entities or ticks.

Oikos uses the single-cell portion of ERYDON's Synapheia code. `SynapheiaRepeatSelection.STAGGERED_RANDOM` selects between two pools of six by position. One hash selects a precomputed pair of distinct layouts from the chosen pool. Adjacent blocks along any axis use opposite pools, including when one is reversed. The 60 possible ordered pairs reuse the same baked models.

Each wood starts as one continuous 384×384 grain map cut into 36 tiles. The world-aligned grid and surface projection from ERYDON's `ErydonCtmService` and `SpiralStairCtmGeometry` operate on the final rotated cabinet. The texture phase follows the world, including at negative coordinates. Book covers keep their own UVs.

The loader bakes four widths for each book layout and rotation at resource reload. Both sides expand towards the same physical join. The two removable panels use temporary tint indices 1 and 2 in the placed template. The renderer removes these markers from the finished geometry. The inventory template is unmarked.

The case uses 28 quads alone, 21 at the end of a run and 14 in the middle. Each bank uses 57–62 quads. Including both banks, a middle block uses 131–138 quads before ordinary face culling. A fully occluded bank on a standalone case can be skipped. Joined cases keep both banks visible from adjacent openings.

## Development

Use a JDK 17 toolchain and the Gradle wrapper. Run `./gradlew check` or `.\gradlew.bat check` on Windows. If a sync client locks temporary results, add `-PoikosBuildDir=<local-folder>` to use a different build directory. Tests use Fabric Loader, Minecraft's model parser and quad baker, and Indigo in a headless test process.

The checked-in resources are ready to use. To edit the native artwork and geometry, use Python with NumPy and Pillow as listed in `tools/requirements.txt`.

- `tools/materials.py` defines the bindings and the three periodic wood grains.
- `tools/bookshelf.py` defines the cabinet, book shapes and shelf layouts.
- `python tools/generate.py` rebuilds the block textures, models, states, tags and loot.
- `python tools/preview.py` renders the illustrations from the generated assets.

The art is original to Oikos. See [licence](LICENSE) and [notices](THIRD_PARTY_NOTICES.md).
