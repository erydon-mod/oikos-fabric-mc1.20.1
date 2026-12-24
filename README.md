# ERYDON Oikos

[![Verify](https://github.com/erydon-mod/oikos/actions/workflows/verify.yml/badge.svg)](https://github.com/erydon-mod/oikos/actions/workflows/verify.yml)

A furniture mod for **Minecraft 1.20.1 on Fabric**. Double-sided bookshelves and matching hidden doors come in polished walnut and oak, with dark leather or pale alum-tawed bindings.

[Leather shelves](docs/bookshelf.png) · [Alum-tawed shelves](docs/alum-tawed-library.png) · [Hidden doors](docs/alum-tawed-doors.png) · [Report an issue](https://github.com/erydon-mod/oikos/issues)

![Polished walnut and oak shelves with all twelve pairs of leather bindings](docs/bookshelf.png)

## Building a library

Look for **ERYDON Oikos** or **Functional Blocks** in Creative. Search for `bookshelf`, `alum-tawed` or the name of the wood. The first two rows face you when you place the shelf. The other side has two rows in a different arrangement. The top, bottom and ends are solid polished wood.

| Finish | Give command |
| --- | --- |
| Walnut, leather | `/give @s oikos:walnut_leather_bookshelf` |
| Oak, leather | `/give @s oikos:oak_leather_bookshelf` |
| Walnut, alum-tawed | `/give @s oikos:walnut_alum_tawed_bookshelf` |
| Oak, alum-tawed | `/give @s oikos:oak_alum_tawed_bookshelf` |

All four shelves count towards enchanting power. The books are decorative. There is no book storage or crafting recipe. An axe mines the shelf quickly and it drops intact.

The [leather shelves](docs/arrangements.png) mix individual 3D books with short runs of matching volumes. Look for the numbered oxblood pair, the blind-stamped vine on tobacco leather and the crescent on espresso. Each of the twelve designs has a companion binding.

The [24 alum-tawed designs](docs/alum-tawed.png) give the [pale library](docs/alum-tawed-library.png) 48 different spines. Slim volumes, broad folios, small stacks and sets of up to four books break up the rows of ivory and gilt. Both collections keep their arrangements when you reload the world. Reversing a block's facing swaps the two main book selections.

Place shelves with the same wood and binding side by side to build [one continuous case](docs/bookwall.png). Individual books span the joins, even if you place some shelves from the other side. The outer frame is three pixels thick at 64×. Each inner shelf is two pixels thick, including where blocks stack. Break the row and the exposed ends regain their uprights. A change of wood or binding, a corner or a step in the shelf height keeps a solid end where the cases meet.

![Front and reverse of six connected walnut shelves](docs/library.png)

The illustrations render the actual models and textures offline. This divider uses north-facing shelves at X 11–13, Y 64–65, Z 3 to show all twelve upper rows across six blocks.

## Building a hidden door

Search for **Hidden Bookshelf Door** in Creative. Use the ordinary shelf for the fixed wall and the matching door blocks for the part that opens. Each door block fills one space.

| Finish | Give command |
| --- | --- |
| Walnut, leather | `/give @s oikos:walnut_leather_bookshelf_door` |
| Oak, leather | `/give @s oikos:oak_leather_bookshelf_door` |
| Walnut, alum-tawed | `/give @s oikos:walnut_alum_tawed_bookshelf_door` |
| Oak, alum-tawed | `/give @s oikos:oak_alum_tawed_bookshelf_door` |

1. Stand on the side you want the door to open towards and place the first door block. Sneak to add matching door blocks beside it or above it. They inherit its facing, even if you place them from the other room. A standing player needs an opening at least one block wide and two high.
2. Leave a block of space in front of the door and beside its hinges on the swing side. Nearby furniture can overlap the open bookcases. Right-click any closed section from either room. The door always opens into the same room.
3. Step clear and right-click the frame or near a hinge to close it. The brass pulls move with the free edges of the open bookcases, beyond Minecraft's targeting limit for the original block. The panel stays open while a player or mob occupies the doorway.

A single column opens 90° on the left as seen from the swing side. The full 58/64 of a block between the jambs stays clear, about 91 cm.

![A one-block-wide walnut door opening fully to the left](docs/single-door.png)

Two or more columns open as a pair at 60°, leaving any middle columns clear. Each bookcase is 25 cm deep and projects just under a block. The door has fixed open and closed poses. The passage in the illustrations is a backdrop. Build your own room or passage on the far side.

![The same walnut library with a two-by-two door closed and open](docs/hidden-door.png)

The [alum-tawed doors](docs/alum-tawed-doors.png) open the same way. Touching door blocks with matching wood and binding in the same wall plane form one panel. For older or pasted doors with mixed facings, the bottom row sets the swing direction, using the northernmost or westernmost block in that row. A corner or a strip of ordinary shelves separates panels. There is no fixed width or height limit. The whole panel and its bordering cells must be loaded, and the player needs permission to modify every door block. Door blocks drop themselves and only ordinary shelves supply enchanting power.

## Materials

Walnut has a deep chocolate grain and oak is light honey. Each collection uses one flat gold colour for lettering and ornament. A [LabPBR](https://shaderlabs.org/wiki/LabPBR_Material_Standard) shader supplies the reflections on the gold, soft sheen on the bindings and polish on the wood. The pages stay matte. Select LabPBR in your shader's resource pack settings to see these reflections.

The specular and normal maps use the same texel grid as the colour artwork. The normals round the book spines and pick out the ribs and tooling. The height channel stays flat to keep the lettering and grain aligned. A namespace-specific atlas filter keeps the shader maps out of the base colour atlas.

## Requirements

- Minecraft 1.20.1, Java 17, Fabric Loader 0.16.10 or later and Fabric API 0.92.11+1.20.1 or later for the same game version.
- The 64× textures and Synapheia logic are included. ERYDON and the Collection packs are optional. If ERYDON, Themelios or Daedalon are installed, use compatible generation 2 builds.
- For Sodium 0.5 on this game version, include a compatible Indium build for the Fabric Renderer API. Positionless previews and clients with no Fabric renderer show a self-contained case, fixed 3D arrangements and the first wood tile.

## How it works

Both woods share 12 book models per binding collection, baked in four rotations. The two collections share wooden panels, hinged cases and brass pulls across each resource reload. Four shelf types and four facings give 16 ordinary shelf states. Doors also store whether they are open and which way they swung, giving 64 door states. During a chunk rebuild, the renderer checks above, below and to either side. A matching side neighbour gets up to two diagonal checks so the shelf heights line up. There are no saved join flags, block entities or ticks.

Closed doors reuse the ordinary shelf meshes. At the edge of a doorway, a narrow volume fills the adjoining shelf up to the jamb. Synapheia projects the wood at the leaf's physical dimensions before the hinge rotation, so the UVs stay on the wood and books outside the block. Fully enclosed open sections emit no geometry. The server walks the connected panel only on interaction and checks for unloaded edges, permissions and occupants before changing blocks. Collision uses one precomputed cuboid for a fully open single leaf and stepped shapes for angled leaves.

Oikos uses the single-cell portion of ERYDON's Synapheia code. `SynapheiaRepeatSelection.STAGGERED_RANDOM` selects a pair of upper rows from two pools of six by position. The six-cell grid shifts the lower row within the same pool. This gives 72 arrangements per face. Adjacent blocks along any axis use opposite pools. A complete arrangement cannot repeat within a straight six-block run, even when a shelf is reversed.

Each wood starts as one continuous 384×384 grain map cut into 36 tiles. The world-aligned grid and surface projection from ERYDON's `ErydonCtmService` and `SpiralStairCtmGeometry` operate on the final rotated cabinet. The texture phase follows the world, including at negative coordinates. Book covers keep their own UVs.

Each join uses one shared Synapheia selection for both faces. The two neighbours draw matching halves of a book within their own block boundaries. The page edges and spine meet at the same texture coordinates. Upper rows are baked once and lower rows have two heights. The two removable panels use temporary tint indices 1 and 2 in the placed template. The renderer removes these markers from the finished geometry. The inventory template is unmarked.

The case uses 28 quads alone, 21 at the end of a run and 14 in the middle. The two main book selections together use up to 133 quads for leather or 138 for alum-tawed books. Each open end adds 12 quads for the shared books across both faces. A fully occluded bank on a standalone case can be skipped. Joined cases keep both banks visible from adjacent openings.

## Development

Use a JDK 17 toolchain and the Gradle wrapper. Run `./gradlew check` or `.\gradlew.bat check` on Windows. If a sync client locks temporary results, add `-PoikosBuildDir=<local-folder>` to use a different build directory. Tests use Fabric Loader, Minecraft's model parser and quad baker, and Indigo in a headless test process.

The checked-in resources are ready to use. To edit the native artwork and geometry, use Python with NumPy and Pillow as listed in `tools/requirements.txt`.

- `tools/materials.py` defines the dark leather bindings and the two periodic wood grains.
- `tools/alum_tawed.py` defines the pale bindings and their shelf layouts.
- `tools/bookshelf.py` defines the cabinet, book shapes and shelf layouts.
- `python tools/generate.py` rebuilds the block textures, models, states, tags and loot.
- `python tools/preview.py` renders the illustrations from the generated assets.
- `python tools/alum_tawed.py` renders the alum-tawed shelves, connected library and hidden doors from the generated assets.

## Licence

The source and original artwork are available under [Oliver’s Minecraft Mods Restricted License 1.0](LICENSE). See the [notices](THIRD_PARTY_NOTICES.md) for the Gradle wrapper and the earlier MIT grant covering parts of Synapheia.
