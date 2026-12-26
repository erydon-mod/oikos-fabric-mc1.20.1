# ERYDON Oikos

[![Verify](https://github.com/erydon-mod/oikos/actions/workflows/verify.yml/badge.svg)](https://github.com/erydon-mod/oikos/actions/workflows/verify.yml)

A furniture mod for **Minecraft 1.20.1 on Fabric**. Combine tables, chairs, wall panelling, decorative cabinets, double-sided bookshelves and hidden doors in polished walnut and oak. Choose dark leather or pale alum-tawed bindings for the books.

[Tables](docs/tables.png) · [Chairs](docs/chairs.png) · [Wall panelling](docs/panelling.png) · [Cabinets](docs/cabinets.png) · [Tall cupboards](docs/cabinet-stacks.png) · [Displays](docs/cabinet-displays.png) · [Leather shelves](docs/bookshelf.png) · [Alum-tawed shelves](docs/alum-tawed-library.png) · [Hidden doors](docs/alum-tawed-doors.png) · [Report an issue](https://github.com/erydon-mod/oikos/issues)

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

## Upgrading to 1.0.15

**Back up your world before updating.** The old `*_plain_cabinet` and `*_antique_cabinet` identifiers have changed to `*_modern_cabinet` and `*_georgian_cabinet`. Replace those blocks and items in a test copy. They have no automatic migration and can disappear on save. Glazed cabinet IDs are unchanged.

Chairs retain their IDs. Break and replace any old chairs to add their taller backs.

## Building a table

Search for **Table** in Creative. Each section stands one block high. Place matching sections side by side to lengthen a table, add another row to widen it, or turn a corner. Use the same wood and style at the same height. The legs sit about three pixels in from each edge on the 64-pixel grid. A rectangle has four legs at any size. An L has six, including a shared post where the two inner rails meet. Fill in that corner and the extra post disappears. Remove a section to move the legs and trim back to the new edges.

| Style | Detail | Walnut | Oak |
| --- | --- | --- | --- |
| Modern | Plain top, a thin line at the edge and tapered legs | `oikos:walnut_modern_table` | `oikos:oak_modern_table` |
| Georgian | Turned legs and a star on the reeded apron | `oikos:walnut_georgian_table` | `oikos:oak_georgian_table` |
| Gothic | Chamfered posts and a continuous band of open arches | `oikos:walnut_gothic_table` | `oikos:oak_gothic_table` |

The Gothic apron has three pierced arches per block. Its lozenges meet at each joint. The moulding and the inlay both turn the corner on L-shaped layouts.

![Single walnut tables and joined oak pairs](docs/tables.png)

## Choosing a chair

Search for **Chair** in Creative. All five designs come in oak and walnut. They face you when placed on the floor. Allow a one-block footprint and two clear blocks of height. The four period chairs stand **1.5 blocks** tall with seats at **45/64** of a block. The Shell has a lower, reclined back that reaches **79/64 of a block** (about 1.23 m). Breaking either half in Survival drops one chair. The chairs are decorative and have no sitting action.

**To tuck a chair in**, place it against the side of a table so it faces the table. Empty both hands and right-click the seat or back. Click again to pull it out. This works with every chair and either wood. The Klismos, Shell, Georgian and Gothic chairs slide 26/64 of a block (about 41 cm). The Thronos moves 5/64 (about 8 cm) so its arms clear the edge.

If two chairs face the same table section at right angles, pull one out before tucking the other in. The Thronos stops short enough to share that corner. Removing the table in front of a tucked chair pulls it back out.

| Design | Creative search | Walnut | Oak |
| --- | --- | --- | --- |
| [Klismos](docs/klismos.png) | `#style:greek` | `oikos:walnut_klismos_chair` | `oikos:oak_klismos_chair` |
| Thronos | `#style:greek` | `oikos:walnut_thronos_chair` | `oikos:oak_thronos_chair` |
| Georgian | `#style:georgian` | `oikos:walnut_georgian_chair` | `oikos:oak_georgian_chair` |
| Gothic | `#style:gothic` | `oikos:walnut_gothic_chair` | `oikos:oak_gothic_chair` |
| [Shell](docs/shell.png) | `#style:modern` | `oikos:walnut_shell_chair` | `oikos:oak_shell_chair` |

The klismos has sabre legs and a bowed back with a scalloped crest. The broader thronos has curved arms and a seven-leaf palmette beneath a raised, gilded Greek key. Gilt bands wrap the leg capitals and feet. A narrow strip of contrasting wood runs around the seat.

The Georgian chair has cabriole legs and a pierced vase splat. The star on its crest matches the Georgian wall panels. The Gothic chair repeats the twin lancets and quatrefoil of the Gothic panels above three diamond inlays. In each design with inlay, walnut takes oak and oak takes walnut.

The Shell has a dished wooden seat sized to pass between the table legs with a downturned front edge. Two bentwood arches support the seat. A single curved spine carries the wraparound back. Look for the contrasting ply along both edges and two wooden pins on the back.

![Klismos, thronos, Georgian, Gothic and Shell chairs in walnut above and oak below](docs/chairs.png)

## Building a panelled wall

**Upgrading from 1.0.12 or earlier** — All six panelling identifiers have changed. Back up your world first. Existing panels and stored panelling items can disappear when an older world is saved. Square becomes Modern and Antique becomes Georgian. Gothic replaces Raised and Fielded. There is no automatic migration.

Type `#style:modern`, `#style:georgian` or `#style:gothic` in Creative search to find the panelling alongside matching ERYDON blocks. Use `#style:greek` for the klismos and thronos. These searches also work with Oikos alone.

Search for **Panelling** in Creative. Each panel starts at **1/8** of a block and has the same carving on both sides.

- **Flush with a cabinet or bookcase** — Click its top, underside or side near the front edge. The first layer lines up with the front trim and leaves **7/8** of a block clear behind it. Click near the rear edge to line up with the back instead.
- **On a wall** — Click the wall to fit the panel against it. Sneak while placing to put the panel at the far edge of the new block space, leaving a gap behind it.
- **On the floor or ceiling** — Face the run and click the nearer or farther half to choose the edge. Click a thin edge of an existing panel to continue the same line.

**Right-click either broad face with a matching panel** to add another eighth. The first edge stays fixed as the panel thickens. Each layer adds exactly **2/16** of a block, including the moulding. At **8/8** both edges line up with a full block. You can walk through a wide enough gap, but the panel occupies the block space for placement.

Use the debug stick to cycle `layers` on a single block. Mining a panel in Survival returns one item per layer.

| Profile | Walnut | Oak |
| --- | --- | --- |
| Modern | `/give @s oikos:walnut_modern_panelling` | `/give @s oikos:oak_modern_panelling` |
| Gothic | `/give @s oikos:walnut_gothic_panelling` | `/give @s oikos:oak_gothic_panelling` |
| Georgian | `/give @s oikos:walnut_georgian_panelling` | `/give @s oikos:oak_georgian_panelling` |

Match the wood, profile, edge and thickness to join panels. At full depth, opposite edges on the same axis also join. A single row makes a low dado. Stack two rows to give the Gothic and Georgian designs a tall centre panel. A third row adds a separate dado below it. Taller walls repeat the lower panels beneath the crown. Modern panelling keeps its regular grid. Adjacent panels share the upright where their frames line up.

Gothic panelling and tall Gothic cupboards share one pointed arch over twin lancets. The four lobes of the quatrefoil and the diamonds are inlaid with oak on walnut or walnut on oak. Single wall panels have solid diamonds and two-block panels have pairs of outlined diamonds. The separate dado on taller walls repeats the inlay under three narrow arches.

Georgian panelling and cabinets share a cornice with 19 dentils across each block. The spacing continues across the join, even where one panel above a bookcase meets a tall arch. Modern and Gothic panels share the stepped trim of Modern, Gothic and Glazed cabinets.

To hide or restore the Gothic inlay or Georgian star, sneak and right-click either face with both hands empty. This changes both faces of the selected panel, including both halves of a tall arch. The Gothic dado can be changed separately. You can also use the debug stick's `inlay` property.

![Modern, Gothic and Georgian panelling in walnut and oak with four example thicknesses](docs/panelling.png)

## Using cabinets

Search for **Cabinet** in Creative. Place a single cabinet under a bookshelf, or put a matching cabinet directly on top to form a pair of full-height doors. You can place blocks against the top or bottom without sneaking. A matching cabinet inherits the facing even when placed from the opposite side.

**Right-click the front** of either half with an empty hand or any item except the debug stick to swing the doors open or closed. The doors stay where you leave them. Clicking the back, sides, top or bottom leaves the doors alone.

Cabinets are decorative and have no inventory. Items and display settings from the 1.0.5 test build do not transfer.

![Modern, Gothic, Georgian and Glazed cabinets in walnut and oak](docs/cabinets.png)

| Front | Walnut | Oak |
| --- | --- | --- |
| Modern | `/give @s oikos:walnut_modern_cabinet` | `/give @s oikos:oak_modern_cabinet` |
| Georgian | `/give @s oikos:walnut_georgian_cabinet` | `/give @s oikos:oak_georgian_cabinet` |
| Gothic | `/give @s oikos:walnut_gothic_cabinet` | `/give @s oikos:oak_gothic_cabinet` |
| Glazed | `/give @s oikos:walnut_glazed_cabinet` | `/give @s oikos:oak_glazed_cabinet` |

Match both the wood and the style. Modern doors have long panels and brass handles. Georgian fronts have star inlays and ring pulls. Single Gothic cupboards have paired lozenges in a square frame with brass pendants. On tall Gothic cupboards the arch and its inlaid quatrefoil split down the middle as the doors open. Both carved designs take oak inlay on walnut and walnut on oak. Glazed doors have arched frames. In a stack of three or more, the top two blocks share a pair of tall doors. Every block below them has single cupboard doors and opens independently. The rails between cupboards line up with the wall panelling. Only the top carries a cornice.

For example, a four-block stack has two single cupboards below a double. Add another block on top and the double moves up one row. Each display stays in its original block.

![Tall walnut pairs and three-block oak stacks with single cupboards at the base](docs/cabinet-stacks.png)

### Choosing a display

Use the vanilla debug stick in Creative with operator permissions (`/give @s minecraft:debug_stick`). **Left-click** any face to select a property, then **right-click** to cycle its values. Sneak to cycle backwards.

- Select `display` on the block you want to change. The action bar shows the room and the [arrangement name](docs/cabinet-displays.png), such as **Kitchen · Glassware**, even behind closed doors. Each click changes only the targeted block.
- Each half of a tall cabinet can have its own contents. Try putting glasses above a set of blue willow dishes. When you stack a new block it starts with a complementary arrangement. Removing a neighbour or opening the doors preserves each block’s selection.
- Only the two halves of a double cupboard share `open`, `facing` and any `inlay`. Placement normally sets `part` automatically. To toggle the inlay on Georgian or Gothic cabinets, you can also sneak and right-click with both hands empty.

| Room | Arrangements |
| --- | --- |
| Kitchen | Blue willow, The larder, Copper & pewter, Glassware |
| Office | The writing desk, The map room, The counting house |
| Bedroom | House linen, The dressing table, The milliner |

## Building a hidden door

Search for **Hidden Bookshelf Door** in Creative. Use the ordinary shelf for the fixed wall and the matching door blocks for the part that opens. The bookcase and its frame sit flush with the front of the wall and take up **1/4 of a block** in depth.

| Finish | Give command |
| --- | --- |
| Walnut, leather | `/give @s oikos:walnut_leather_bookshelf_door` |
| Oak, leather | `/give @s oikos:oak_leather_bookshelf_door` |
| Walnut, alum-tawed | `/give @s oikos:walnut_alum_tawed_bookshelf_door` |
| Oak, alum-tawed | `/give @s oikos:oak_alum_tawed_bookshelf_door` |

1. Stand on the side you want the door to open towards and place the first door block. Click the top or underside to stack more door blocks without sneaking. The new block follows the clicked door even when you stand side-on. Sneak to place a block against a vertical face. A standing player needs an opening at least one block wide and two high.
2. Leave a block of space in front of the door and beside its hinges on the swing side. Nearby furniture can overlap the open bookcases. Right-click the front or back of a closed section from either room. The door always opens into the same room.
3. Step clear and right-click the frame or the open bookcase to close it. You can aim all the way out to the free edge, including the part that swings into the next block. The panel stays open while a player or mob would be caught in the closing bookcase.

**To make a hidden side passage**, place two rows of panelling flush with the door front and build them up to **2/8**. Run them along either side of the doorway for as far as you want to walk. Even with a solid wall directly behind the door and panelling, **3/4 of a block** stays clear. Step over the sill and turn left or right. You can close the door from behind once you are clear of its frame. Ordinary bookshelves are full depth and stop the passage.

A single column opens 90° on the left as seen from the swing side. The full 58/64 of a block between the jambs stays clear, about 91 cm.

![A one-block-wide walnut door opening fully to the left](docs/single-door.png)

Two or more columns open as a pair at 60°, leaving any middle columns clear. Each bookcase is 25 cm deep and projects just under a block. The hinged cases swing over seven ticks. On wider openings the middle columns clear immediately. The plan views show an alternative to the full-depth shelves in the front views. The side panels and backing wall are placed separately.

![The same walnut library with a two-by-two door closed and open](docs/hidden-door.png)

The [alum-tawed doors](docs/alum-tawed-doors.png) open the same way. Touching door blocks with matching wood and binding in the same wall plane form one panel. For older or pasted doors with mixed facings, the northernmost or westernmost block in the bottom row sets the swing direction. Open and close the door once to align all sections to that edge. A corner or a strip of ordinary shelves separates panels. There is no fixed width or height limit. The whole panel and its bordering cells must be loaded, and the player needs permission to modify every door block. Door blocks drop themselves and only ordinary shelves supply enchanting power.

## Materials

Walnut has a deep chocolate grain and oak is light honey. Each collection uses one flat gold colour for lettering and ornament. A [LabPBR](https://shaderlabs.org/wiki/LabPBR_Material_Standard) shader supplies the reflections on the gold, soft sheen on the bindings and polish on the wood. The pages stay matte. Select LabPBR in your shader's resource pack settings to see these reflections.

Cabinet sides, tops, doors and inlays use the same 6×6 Synapheia grain maps as the bookshelves. The grain stays on the boards as the doors move. The brass fittings and glass use flat colours and LabPBR maps. Moulding, angled shoulders, ring pulls and facets are modelled in the mesh. The panes use translucent rendering.

The specular and normal maps use the same texel grid as the colour artwork. The normals round the book spines and pick out the ribs and tooling. The height channel stays flat to keep the lettering and grain aligned. A namespace-specific atlas filter keeps the shader maps out of the base colour atlas.

## Requirements

- Minecraft 1.20.1, Java 17, Fabric Loader 0.16.10 or later and Fabric API 0.92.11+1.20.1 or later for the same game version.
- The 64× textures and Synapheia logic are included. ERYDON and the Collection packs are optional. If ERYDON, Themelios or Daedalon are installed, use compatible generation 2 builds.
- For Sodium 0.5, we recommend a compatible Indium build for the Fabric Renderer API. We test Sodium 0.5.13 with Indium 1.0.36. Plain Fabric uses Indigo. Inventory icons use simplified models.

## Building with Axiom

Oikos checks the edited cabinet and panelling columns when Axiom finishes writing a block buffer. This covers Stack and bulk removals. The server selects the new fronts from the height of each run and keeps each cabinet’s own display. Each connected run is processed once, even across vertical section boundaries. Shelves and hidden doors already select their visible joins from neighbouring blocks when the chunk mesh is built.

Axiom is optional. For multiplayer, install the matching Oikos build on the server and clients. Existing misaligned stacks can be refreshed by removing and replacing a block in the affected column.

## How it works

Both woods share 12 book models per binding collection, baked in four rotations. The two collections share wooden panels, hinged cases and brass pulls across each resource reload. Four shelf types and four facings give 16 ordinary shelf states. Doors also store whether they are open and which way they swung, giving 64 door states. During a chunk rebuild, the renderer checks above, below and to either side. A matching side neighbour gets up to two diagonal checks so the shelf heights line up. Bookshelves and hidden doors have no saved join flags, block entities or ticks.

On Sodium 0.5.13 without Indium, Oikos uses the render worker’s block position and world view for connected textures. Each worker borrows up to 1,024 arrays of vertex data for one block at a time, including its translucent glass pass. Positionless previews and inventory models keep their own data. These compatibility hooks are disabled when Indium is installed and on other versions of Sodium. They only cover Oikos furniture.

Nearby hidden doors briefly draw their hinged sections between the two baked poses. The open doors share rotated book rows across timbers. Each pose is built on demand and expires when resources reload. Changing direction mid-swing reverses the motion. Server collision and clearance checks use the original block states.

Cabinet cases, resting doors and visible contents use shared meshes in the chunk buffers. The independent cupboards below a pair reuse the single doors in both poses, with separate frames for the base and intermediate rails. Closed glazed cabinets use a reduced display mesh. Closed solid cabinets skip the display entirely. An opaque full block immediately in front of a closed cabinet hides its doors and contents. During the seven-tick swing only the moving doors need per-frame drawing. The block state stores the stack position, open state, display and optional inlay. Cabinets have no block entities, inventory screens or tickers.

Each half of a chair design shares four rotated meshes across both woods per resource reload. The frame, inlay and contrasting Shell edges follow the same Synapheia grid as the panelling. Moving a chair translates the same mesh and its hitbox together. Smaller meshes supply the inventory icons. Chairs have no entities or tickers.

Table sections read four neighbours and check diagonals only between two connected sides. Collision and rendering use the same 47 layouts so the inlay, mitred rails and corner legs move together. A fully surrounded section needs just two quads, one each for the top and underside. Both woods share the same baked rails and legs. Table joins use no saved properties, entities or ticking.

Brass and gilt use ERYDON’s flat bronze colour (`#e5a01d`) and LabPBR specular map (`255, 255, 0, 255`). With a compatible ERYDON metal renderer and Complementary Unbound in LabPBR mode, Oikos registers its sprites for the same coloured reflections as ERYDON bronze. The lookup is built at atlas upload. Standalone fittings, pulls and the Thronos crest use the bronze profile. Both book collections use the embedded profile with a mask for the gold leaf. A separate sprite keeps cabinet brass independent of copper, glass and silver. Oikos also works without ERYDON, using the shader pack’s native response.

Breaking a piece of Oikos furniture creates up to 16 dust particles, regardless of how many boxes make up its outline. Each half of a chair gets eight. Ordinary mining hits and other mods’ particles are unchanged.

Panelling uses static chunk geometry and the same 6×6 Synapheia wood maps and LabPBR finish. The renderer caches each profile on first use and shares the geometry across both woods. Both faces come from the same carving, with a single surface around each exposed edge. An opaque full block against a face hides its carving. Layers one and two compress the deepest grooves to make room for both faces. The cornice keeps its full relief at every thickness. All eight depths use the grain tile at the panel’s position. Collision and selection follow the chosen thickness in all four directions. Vertical joins use neighbour updates, with no block entities or tickers.

Closed doors have a shallow case. Both book banks and the brass pulls are fitted to that depth at resource reload, with the same layouts and textures as ordinary shelves. The back remains visible from the passage. At the edge of a doorway, a narrow volume fills the adjoining shelf up to the jamb and a double-sided end board closes the gap behind the binding. Synapheia projects the wood at the leaf's physical dimensions before the hinge rotation, so the UVs stay on the wood and books outside the block. Fully enclosed open sections emit no geometry. The server walks the connected panel only on interaction and checks for unloaded edges and permissions before changing blocks. When closing, it checks the front quarter of the panel for occupants. A rectangle takes one check. Irregular panels still check each cell. Collision uses one precomputed cuboid for a fully open single leaf and stepped shapes for angled leaves.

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
- `tools/gothic.cjs` draws the shared tracery and inlay. After changing it, rebuild both the cabinet and panelling meshes. `tools/moulding.cjs` gives their bevels the same mitred corners.
- `node tools/cabinets/generate.cjs` rebuilds the shared cabinet meshes, palette, LabPBR maps and inventory models using Node.js without additional packages.
- `python tools/cabinets/preview.py` renders the cabinet and interior illustrations.
- `node tools/tables/generate.cjs` rebuilds the table tops, legs and edging.
- `python tools/tables/preview.py` renders the single and paired table views.
- `node tools/chairs/generate.cjs` rebuilds all five chair designs and their inventory silhouettes.
- `python tools/chairs/preview.py` renders the chair views.
- `node tools/panelling/generate.cjs` rebuilds the shared panelling meshes.
- `python tools/panelling/preview.py` renders the panelling and thickness examples.
- `python tools/preview.py` renders the illustrations from the generated assets.
- `python tools/alum_tawed.py` renders the alum-tawed shelves, connected library and hidden doors from the generated assets.

## Licence

The source and original artwork are available under [Oliver’s Minecraft Mods Restricted License 1.0](LICENSE). See the [notices](THIRD_PARTY_NOTICES.md) for the Gradle wrapper and the earlier MIT grant covering parts of Synapheia.
