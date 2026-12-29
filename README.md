# ERYDON Oikos

[![Verify](https://github.com/erydon-mod/oikos/actions/workflows/verify.yml/badge.svg)](https://github.com/erydon-mod/oikos/actions/workflows/verify.yml)

A furniture mod for **Minecraft 1.20.1 on Fabric**. Combine polished building blocks, lighting, bedroom furniture, mirrors, tables, chairs, wall panelling, decorative cabinets, double-sided bookshelves and hidden doors in polished walnut and oak. Choose dark leather or pale alum-tawed bindings for the books.

**1.0.36** fixes a freeze when loading or leaving a world near picture lights or joined furniture. Lighting can now finish without asking for a neighbouring chunk that is still loading. The furniture retains its connected shape and placement. The in-game name is ERYDON Melia and the mod ID remains `oikos`.

[Lighting](docs/lighting.png) · [Switches](docs/light-switches.png) · [Ceilings](docs/coffered-ceiling.png) · [Cornices](docs/cornices.png) · [Parquet](docs/parquet.png) · [Boards](docs/floorboards.png) · [Inlay](docs/floor-inlays.png) · [Tables](docs/tables.png) · [Chairs](docs/chairs.png) · [Wall panelling](docs/panelling.png) · [Cabinets](docs/cabinets.png) · [Tall cupboards](docs/cabinet-stacks.png) · [Displays](docs/cabinet-displays.png) · [Leather shelves](docs/bookshelf.png) · [Alum-tawed shelves](docs/alum-tawed-library.png) · [Hidden doors](docs/alum-tawed-doors.png) · [Report an issue](https://github.com/erydon-mod/oikos/issues)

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

Search for **Table** in Creative. Place one section for a **half-block coffee table**. Place another of the same kind on top to raise it to **dining height** within the same block. You can also sneak and click the side with the matching item. Breaking a full table section in Survival returns both items. Existing dining tables keep their height.

Click the side to lengthen a table, add another row to widen it, or turn a corner. Each fresh section starts low. Only sections of the same wood, style and height join. The legs sit about three pixels in from each edge on the 64-pixel grid. A rectangle has four legs at any size. An L has six, including a shared post where the two inner rails meet. Fill in that corner and the extra post disappears. Remove a section to move the legs and trim back to the new edges.

| Style | Detail | Walnut | Oak |
| --- | --- | --- | --- |
| Modern | Plain top, a thin line at the edge and tapered legs | `oikos:walnut_modern_table` | `oikos:oak_modern_table` |
| Georgian | Turned legs and a star on the reeded apron | `oikos:walnut_georgian_table` | `oikos:oak_georgian_table` |
| Gothic | Chamfered posts and a continuous band of open arches | `oikos:walnut_gothic_table` | `oikos:oak_gothic_table` |

The Gothic apron has three pierced arches per block. Its lozenges meet at each joint. The moulding and the inlay both turn the corner on L-shaped layouts.

![Walnut dining tables with pairs of oak dining and coffee tables](docs/tables.png)

## Choosing a chair

Search for **Chair** in Creative. All five designs come in oak and walnut. They face you when placed on the floor. Allow a one-block footprint and two clear blocks of height. The four period chairs stand **1.5 blocks** tall with seats at **45/64** of a block. The Shell has a lower, reclined back that reaches **79/64 of a block** (about 1.23 m). Breaking either half in Survival drops one chair. The chairs are decorative and have no sitting action.

**To tuck a chair in**, face it towards the side of a full-height table. Empty both hands and right-click the seat or back. Click again to pull it out. This works with every chair and either wood. The Klismos, Shell, Georgian and Gothic chairs slide 26/64 of a block (about 41 cm). The Thronos moves 5/64 (about 8 cm) so its arms clear the edge.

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

## Furnishing a bedroom

Search for **Four-Poster Bed**, **Bedside Table**, **Dressing Table** or **Mirror** in Creative. Each comes in oak and walnut, in Georgian, Gothic and Modern styles. The matching tall cabinets serve as wardrobes.

**Beds** need two free blocks from foot to head and three blocks of clear height. Place a matching bed against either long side to make a double. Both halves share the canopy, with a separate sleeping place and respawn point on each side. Click a mattress or post to sleep. Remove one side to turn the other back into a single.

**Dressing tables** are two blocks wide. Place a chair against either front half with both chair spaces clear. It centres itself between the drawers. Empty both hands and right-click to slide it under the top. Bedside tables are five eighths of a block tall. The [table lamps](#lighting) sit directly on either surface.

**Mirrors** follow the depth of the panelling behind them. Place matching tiles on the same plane to extend the glass across or upwards. The stepped bronze trim, Georgian shells or Gothic spandrels move to the new perimeter. With Iris 1.7.6 and Complementary Unbound r5, the nearest front-facing mirror within 12 blocks reflects nearby blocks and furniture, including lamps and surfaces behind the camera. Tiles on the same plane share a single view of up to seven blocks across and seven high. The view uses simplified shading and leaves out players, mobs, particles and other mirrors. Uncovered areas and other mirror planes use the shader pack’s own reflections, including ERYDON Silver Gloss when available. Without shaders the glass is plain silver.

## Building in polished oak and walnut

Search for **Polished Oak** or **Polished Walnut** in Creative. Both woods include a full block, horizontal and vertical layers, a square vertical slice, regular stairs and both sections of a shallow stair. They share the 6×6 grain map with the furniture.

- **Layer** — Click above or below a block to lay a horizontal board. On a side face, click high to start at the ceiling or low to start on the floor.
- **Vertical Layer** — Place it against a wall to cover the whole face. Click the exposed face with another layer to thicken it.
- **Vertical Slice** — Aim at a corner of the floor to start a square post. Click either inside face to widen it. To fill the joint between two walls of panelling, start at 1/8, widen to taste, then click the top to continue the post in the same corner. Each segment has its own thickness.
- **Shallow Stairs** — Face uphill. Place the Bottom section, then the Top one block farther along at the same level. Together they rise one block in four quarter-height steps. Repeat the pair one block higher. Both sections turn corners.

The three layer shapes grow in eighths up to 8/8. Click a broad face of a horizontal layer to add another. Sneak and click any face of a matching piece to thicken it in place. Mining returns one item per layer.

## Laying parquet

Search for **Floorboard**, **Herringbone** or **Basketweave** in Creative. Oak, walnut and ebony herringbone use square-ended staves laid parallel to the block edges. They meet at right angles to form a diagonal zigzag. The basketweave has oak ribbons with walnut centres and small oak diamonds set into walnut squares.

With LabPBR shaders, ebony herringbone uses the fine grain relief of plain ebony. The grain follows each stave and the dark joints sit flush, softening reflections along the edges without changing the wood colour.

| Pattern | Block | Layer | Stairs |
| --- | --- | --- | --- |
| Oak floorboards | `oikos:oak_floorboards_block` | `oikos:oak_floorboards_layer` | `oikos:oak_floorboards_stairs` |
| Walnut floorboards | `oikos:walnut_floorboards_block` | `oikos:walnut_floorboards_layer` | `oikos:walnut_floorboards_stairs` |
| Oak herringbone | `oikos:oak_herringbone_block` | `oikos:oak_herringbone_layer` | `oikos:oak_herringbone_stairs` |
| Walnut herringbone | `oikos:walnut_herringbone_block` | `oikos:walnut_herringbone_layer` | `oikos:walnut_herringbone_stairs` |
| Oak and walnut basketweave | `oikos:basketweave_block` | `oikos:basketweave_layer` | `oikos:basketweave_stairs` |

Lay a floor with full blocks or click a horizontal layer with another matching piece to build up in eighths. Stairs turn like ordinary wood stairs. The pattern follows the floor across all three shapes, including the treads of a turning staircase. Each pattern has its own 6×6 Synapheia sheet with matching LabPBR maps.

![Oak and walnut herringbone and two-wood basketweave on blocks, layers and stairs](docs/parquet.png)

Each floorboard is **⅓ m wide and 2 m long**. The boards run east to west. A six-metre square holds eighteen rows of three lengths. The butt joints stagger across the repeat, so a board can start in one block and finish two blocks away.

![Oak and walnut floorboards with staggered joints and all three building shapes](docs/floorboards.png)

### Laying a connected border

Search for **Inlay** in Creative. Choose the Georgian compass rose, Gothic quatrefoil or Modern square key. All three fit polished timber, floorboards, herringbone and basketweave. The line is oak in walnut or walnut in oak. Both basketweave borders meet the same plain two-wood centre.

1. Lay a plain floor. Replace the outer row with inlaid pieces of the same wood and pattern. For example, frame `oikos:walnut_herringbone_block` with `oikos:walnut_herringbone_gothic_block`.
2. Include the inlaid pieces that touch a recess diagonally. The border turns around that inside corner. At a straight edge, a change of wood, pattern, trim or surface height starts a new border.
3. For a 5 × 5 square, use 16 inlaid pieces and 9 plain centre pieces. Filling all 25 with inlaid pieces gives the same appearance and lets the border follow later edits anywhere in the floor.

For a staircase, lay the same timber under the lowest step to continue the floor up to the riser. Put a different material underneath to finish the inlay across the foot of the stairs.

The 6 × 6 repeat selects the timber underneath. A separate 47-tile connected texture follows the perimeter of each upward-facing surface. Eight matching neighbours select transparent tile 26, so the centre draws only the timber. Top-aligned layers and eight-eighths layers meet full blocks. Stair treads use a smaller motif on the half-block grid.

![Georgian, Gothic and Modern borders on walnut and oak herringbone, including inside corners](docs/floor-inlays.png)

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

## Lighting

Find the sixteen fittings in Creative by searching for a style or using the ERYDON Oikos tab.

| Style | Freestanding | Wall | Ceiling |
| --- | --- | --- | --- |
| Modern | Curved desk lamp and polished bronze cube table lamp | Angled picture light and shaded sconce | Flush disc and wide bar pendant |
| Georgian | Brass desk lamp and slim table lamp with a white shade | Bronze picture light and Selenephos uplighter | Flush bowl and suspended Selenephos uplighter |
| Gothic | Desk candlestick and brass urn table lamp with a fluted Selenephos shade | Two or three candles | Eight or twelve candles on a wheel |

**Hang a pendant** under a solid ceiling. Place another of the same pendant on its underside to lower the fitting one block. Repeat to lengthen the drop. Break the lowest section to shorten it. The Gothic chandelier and Georgian bowl each have one central extension chain, with three supports fanning out from the bottom. The Modern bar hangs from two cables. The two flush ceiling lights stay against the ceiling.

**Switch any fitting** by right-clicking it. You can keep a block or tool in hand. Sneak with a block to build against the fitting. The debug stick still edits properties. On a pendant you can click the ceiling plate, the drop or the fitting itself. The whole pendant switches together and keeps its setting as you extend it. A pickaxe removes a fitting. Ceiling and tabletop fittings drop if you remove their support. Picture lights and sconces stay in place.

**Enlarge a Gothic candle fitting** with the debug stick. Left-click to select `size`, then right-click to change `standard` to `large`. The desk and wall versions gain a taller centre candle. The chandelier gains a wider wheel and four more candles. You can change its size from any part of the drop.

**Mount a picture light or sconce** by clicking a side or the underside of an overhang. A top or bottom click turns the fitting towards you. You can remove a temporary mounting block and rotate the fitting with the debug stick. Leave the adjacent space clear. The plate follows the wood from 1/8 to 8/8 as you add layers. Place a picture light a block above the frame. The [Georgian Picture Light](docs/georgian-picture-light.png) has a stepped rose on Georgian panelling, a quatrefoil on Gothic and a plain disc on Modern. Its bronze shade houses [two frosted candle bulbs](docs/georgian-picture-light-bulbs.png).

**Light an alcove** by placing a wall fitting in the air just in front of its upper section. Select `offset` with the debug stick and right-click to slide the whole fitting inward, in eighths of a block. Start with `4` on an ERYDON alcove. The default `0` follows the wall or panelling. The deepest setting is 7/8 including any automatic panel recess. The click target and light source follow the fitting.

**Light a sculpture** by setting `extended=true` on either picture light. The longer arm puts the aperture 55/64 of a block out from the plate. The Modern light also aims more steeply downwards. Use the short arm for paintings. DAEDALON busts and statues cast shadows from a smaller solid core so that light can reach the carved surface.

**Place a desk lamp, table lamp or candlestick** on a bedside table, either half of a dressing table, a coffee or dining table, a solid top face, a slab or a flat horizontal layer. Leave the block above the surface free. The base, click target and light follow the exact height of the top, even on the thinnest board.

**Choose a table lamp** by searching for `Table Lamp` in Creative. The Modern lamp has a square linen shade on a 25 cm cube of polished bronze. Left-click with a debug stick to select `shade`, then right-click to alternate between `square` and `round`. The Georgian lamp has a slender brass stem and a small toggle at the foot. Use `facing` to choose which side the toggle sits on. The Gothic lamp carries the fluted shade and turned brass base of the earlier Georgian design.

Existing Georgian and Gothic table lamps keep their positions and switch links. After the update, a placed Georgian lamp takes the new slender design and a Gothic table lantern becomes the urn lamp.

**For visible light on nearby surfaces**, use Iris 1.7.6 and Complementary Unbound r5 for Minecraft 1.20.1. Select labPBR under RP Support for the polished metal. Directional Blocklight controls how surfaces catch light. Georgian sconces and suspended bowls send most light upwards, with a softer glow through the bowl. The flush bowl spreads light down and to the sides. Picture lights wash the frame, desk lamps light the work surface and the Modern pendant casts a broad strip along the table. Table lamps cast light down onto the top and a softer glow through the shade. Opaque shades keep the light below them. The Gothic tapers give off a soft glow in every direction. The wax scatters light around the candle body while the flame, wick and metalwork keep their own finishes.

![Georgian, Gothic and Modern table lamps at the same scale](docs/table-lamps.png)

The effect is visual. Minecraft light levels and mob spawning stay unchanged. Without a compatible shader, fittings still switch, but leave the surrounding surfaces unlit. Oikos applies the lighting in memory and leaves the installed pack unchanged.

![Modern bar, Georgian bowl and Gothic chandelier suspended above Oikos tables](docs/lighting.png)

## Light switches

1. Stand in the room and press **J** in Creative, or right-click a blank switch. The shortcut is under **ERYDON Oikos** in Controls. In Survival it opens an existing switch in your inventory.
2. Drag to turn the room, or choose **Plan** for a view from above. Use the slider or scroll over the room to set a radius of 2–12 blocks. The teal diamond marks your position. Walls, windows and closed bookcases limit the view. Reopen the designer after moving or adding fittings.
3. Click a **+** to link a fitting. Click its tick or its name to unlink it. **Link all** adds the lights in range, up to 64 per switch. Reducing the radius preserves earlier choices.
4. **Test switch** operates the real lights. Press it again to switch them back as a group. Give the switch a name of up to 28 characters, choose Georgian, Gothic or Modern and select **Add to inventory**. Editing a switch item updates that item in its existing slot.
5. Place the switch on a solid wall or either broad face of panelling, within 48 blocks of its linked positions in the same dimension. The plate sits against the carving on all eight layer thicknesses. Right-click to operate it. Sneak and right-click with an empty hand to change the name or links. To change its design, edit the item by using it in the air. A switch mined in Survival keeps its settings.

**Making room for a switch.** In Creative, the designer tries the hotbar, any extra Lithotheca slots, then the main inventory. If they are all full, select a slot and check the stack shown. **Drop and save** drops the entire stack at your feet and puts your switch in its place. **Back** or **Esc** returns to the editor with your name and links intact. If the chosen stack changes, the designer asks you to choose again.

**Finding a saved switch.** The switch you just saved appears first, with its slot shown beneath its name. Press **J** and choose **Inventory** to see every switch you carry, including those made in earlier builds. Lithotheca numbers start at 1 in its extra strip. Count bag rows from the top and slots from the left. Click the name to edit its links.

Choose **Hold** to close the designer with the switch in hand. A switch in either hotbar stays in its slot. A switch in your bag or offhand moves to a free hotbar slot. If the hotbar is full, the two items trade places.

**Two switches for one room.** In Creative, place the same saved item by two doors. Either switch can turn the room on or off. Edit one plate to control just the desk lamps. A press checks the available lights each time. If all are on, they turn off. If any are off, the whole group comes on. You can still use individual light controls.

You can mix Oikos fittings, ERYDON wall lights, Modern lights and pendants, and DAEDALON lanterns. The other mods are optional. Pendant sections share a marker. Switching a lantern preserves its brightness setting. Missing or unloaded fittings are skipped, and switches do not load chunks. The designer previews block models and uses simplified lighting. Test in the room to see the actual shader result.

![The switch designer in Room view with a desk lamp and two sconces linked](docs/light-switches.png)

## Coffered ceilings

Search **Coffered Ceiling** in Creative. Choose Georgian dentils, Gothic lozenges or a Modern stepped frame in oak or walnut. Each block makes one square bay with the carved side facing down. Lay them side by side for a continuous grid.

Click the underside with an Oikos pendant or flush light. The finished ceiling rose sits directly against the recessed wood. The Modern bar fits inside the moulding and its two cables splay out to the light. Pendants hang at the same height as on a flat ceiling. Add another pendant underneath to lengthen the drop.

![Georgian oak coffers with a suspended bowl and flush lights](docs/coffered-ceiling.png)

## Fitting cornices

Search **Cornice** in Creative. Choose Georgian dentils, Gothic arches with contrasting diamonds or a stepped Modern profile. All three come in oak and walnut.

Click the wall in the top row immediately below the ceiling, or click the underside of the ceiling near the wall. Click an exposed end to continue a straight run. Allow one free block in front of the wall for each length. Place picture lights and sconces on the row below.

- For an inside corner, take the first run to the end of the wall. Start the next run on the adjoining wall beside the last piece. The piece at the turn mitres itself.
- For an outside corner, extend one run one block past the wall. Continue around the other face with the same cornice. The extra length becomes a short return.

The cornice drops a quarter of a block and projects 3/16 into the room. It follows either face of a panel at any thickness. The panel underneath makes space for the moulding on the fitted side and returns to its original proportions when the cornice is removed. Both the turn and the corner extensions come from nearby blocks at mesh time.

![Georgian, Gothic and Modern cornices against matching oak and walnut panelling and coffered ceilings](docs/cornices.png)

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
- Only the two halves of a double cupboard share `open`, `facing` and any `inlay`. The stack sets each section’s position automatically. To toggle the inlay on Georgian or Gothic cabinets, you can also sneak and right-click with both hands empty.

| Room | Arrangements |
| --- | --- |
| Kitchen | Blue willow, The larder, Copper & pewter, Glassware |
| Office | The writing desk, The map room, The counting house |
| Bedroom | House linen, The dressing table, The milliner |

## Building a hidden door

Search for **Hidden Bookshelf Door** in Creative. Use the ordinary shelf for the fixed wall and the matching door blocks for the part that opens. The door has deeper false books on the room side and a solid wood panel with a brass pull on the passage side. The bookcase and its frame sit flush with the front of the wall and take up **1/4 of a block** in depth.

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

## Debug stick controls

Left-click with a debug stick to select a property and right-click to change it. Sneak to cycle backwards. You can target either half of a chair. On a hidden bookshelf door, the stick edits the selected property even when you click the front.

| Furniture | Available settings |
| --- | --- |
| Horizontal layers | `layers` and `top` |
| Vertical layers and slices | `layers` and `facing` |
| Stairs | `facing` and, on regular stairs, `half` |
| Tables | `height` (low or full) |
| Mirrors and bedsides | `facing` |
| Four-poster beds and dressing tables | Automatic assembly, no editable properties |
| Chairs | `facing`, plus `tucked` when the chair can slide in or out |
| Cabinets | `display`, `facing`, `open` and, on carved doors, `inlay` |
| Panelling | `facing`, `layers` and `inlay` where the panel has a decorative motif |
| Hidden bookshelf doors | `facing` and `open` |
| Fixed bookshelves | `facing` |
| Wall lights | `facing`, `lit` and `offset`, plus `extended` on picture lights and `size` on the Gothic sconce |
| Flush ceiling lights and Gothic table lamp | `lit` |
| Modern table lamp | `lit` and `shade` (square or round) |
| Georgian table lamp | `lit` and `facing` |
| Desk lamps and pendants | `lit` and `facing`, plus `size` on Gothic fittings |

Oikos manages chair halves, stack positions and the swing direction of hidden doors. The stick skips those properties. If it remembers a setting that is unavailable on the targeted block, the first click selects an available setting and leaves the block unchanged.

## Materials

Walnut has a deep chocolate grain and oak is light honey. Each collection uses one flat gold colour for lettering and ornament. A [LabPBR](https://shaderlabs.org/wiki/LabPBR_Material_Standard) shader supplies the reflections on the gold, soft sheen on the bindings and polish on the wood. The pages stay matte. Select LabPBR in your shader's resource pack settings to see these reflections.

Cabinet sides, tops, doors and inlays use the same 6×6 Synapheia grain maps as the bookshelves. The grain stays on the boards as the doors move. The brass fittings and glass use flat colours and LabPBR maps. Moulding, angled shoulders, ring pulls and facets are modelled in the mesh. The panes use translucent rendering.

The specular and normal maps use the same texel grid as the colour artwork. The normals round the book spines and pick out the ribs and tooling. The height channel stays flat to keep the lettering and grain aligned. A namespace-specific atlas filter keeps the shader maps out of the base colour atlas.

## Requirements

- Minecraft 1.20.1, Java 17, Fabric Loader 0.16.10 or later and Fabric API 0.92.11+1.20.1 or later for the same game version.
- The 64× textures and Synapheia logic are included. ERYDON and the Collection packs are optional. If ERYDON, Themelios or Daedalon are installed, use compatible generation 3 builds.
- Plain Fabric uses Indigo from Fabric API. With Sodium 0.5.13, Oikos includes Indium 1.0.36 for Minecraft 1.20.1. Fabric Loader selects one compatible copy across the Collection. You can keep an existing Indium installation.
- If a warning appears about missing details, check the renderer before building. For older builds with Sodium 0.5.13, install [Indium 1.0.36](https://modrinth.com/mod/indium/version/nQHYSjxO) and restart Minecraft. To switch back to plain Fabric, remove standalone Indium along with Sodium and its add-ons. Iris and shaders are optional.
- In a world, the renderer supplies shelf joins, wood grain and hidden door leaves. Inventory icons and positionless previews use simplified models.

## Building with Axiom

Oikos checks the edited cabinet and panelling columns when Axiom finishes writing a block buffer. This covers Stack and bulk removals. The server selects the new fronts from the height of each run and keeps each cabinet’s own display. Each connected run is processed once, even across vertical section boundaries. Shelves and hidden doors already select their visible joins from neighbouring blocks when the chunk mesh is built.

Axiom is optional. For multiplayer, install the matching Oikos build on the server and clients. Existing misaligned stacks can be refreshed by removing and replacing a block in the affected column.

## How it works

Switch plates keep their name and links in a block entity with no ticker. A brief press animates the control. Lights store their own power state and can be linked to any number of switches. The server validates the selected positions, owner item or placed switch, and modification rights. Room discovery runs on opening the editor. The preview keeps a local vertex buffer and releases it on close.

Oikos ceiling lights select their recessed mounting geometry at mesh time. Coffers retain a timber support for fixed-height vanilla chains and lanterns, Erydon pendants and Daedalon hanging lights. No extra block, block entity or stored mount property is needed. Both woods use the 36 Synapheia grain tiles. The underside of the solid deck stops the light from an uplighter.

Fittings use baked meshes. Pendant blocks share the ceiling plate, extension and lower assembly between switch states. Only the lowest block emits. The metal stays opaque. The bulbs, diffusers and flames use separate emissive LabPBR sprites. Lights have no block entities or tickers.

The optional Iris integration tracks sources through chunk palettes and edits. A long opening uses the nearest point on the aperture for lighting. Diffusers share a shadow test with the main beam. Each group of flames shares one lighting calculation. The shader models a single flame, a group or a ring, depending on the fitting. Adjacent shadow boxes merge along continuous surfaces. Each fitting stores the first four boxes alongside its beam and reads extra groups of four as needed. Recessed cupboard fronts receive light, while the back boards and ends of shelves block light from the other side. Glass lets light through.

Beds and dressing tables cast shadows from their individual parts, leaving the space above the mattress and under the drawers open to light. The Modern lamp’s bronze base blocks light from other fittings even when the lamp itself is off.

A 3D grid groups lights into cells 2.5 blocks across. For each surface the shader looks up the fittings that can reach its cell. There is no fixed count of eight lights per room. Lighting fades at 30–32 blocks. Overlapping lights still add work. The grid uses a single texture managed through Iris. Moving the camera within a few blocks only changes the view offset unless the lights or their surroundings change.

Both woods share 12 book models per binding collection, baked in four rotations. The two collections share wooden panels, hinged cases and brass pulls across each resource reload. Four shelf types and four facings give 16 ordinary shelf states. Doors also store whether they are open and which way they swung, giving 64 door states. During a chunk rebuild, the renderer checks above, below and to either side. A matching side neighbour gets up to two diagonal checks so the shelf heights line up. Bookshelves and hidden doors have no saved join flags, block entities or ticks.

On Sodium 0.5.13 without Indium, Oikos uses the render worker’s block position and world view for connected textures. Each worker borrows up to 1,024 arrays of vertex data for one block at a time, including its translucent glass pass. Positionless previews and inventory models keep their own data. These compatibility hooks are disabled when Indium is installed and on other versions of Sodium. They only cover Oikos furniture.

Nearby hidden doors briefly draw their hinged sections between the two baked poses. The open doors share rotated book rows across timbers. Each pose is built on demand and expires when resources reload. Changing direction mid-swing reverses the motion. Server collision and clearance checks use the original block states.

Cabinet cases, resting doors and visible contents use shared meshes in the chunk buffers. The independent cupboards below a pair reuse the single doors in both poses, with separate frames for the base and intermediate rails. Closed glazed cabinets use a reduced display mesh. Closed solid cabinets skip the display entirely. An opaque full block immediately in front of a closed cabinet hides its doors and contents. During the seven-tick swing only the moving doors need per-frame drawing. The block state stores the stack position, open state, display and optional inlay. Cabinets have no block entities, inventory screens or tickers.

Each half of a chair design shares four rotated meshes across both woods per resource reload. The frame, inlay and contrasting Shell edges follow the same Synapheia grid as the panelling. Moving a chair translates the same mesh and its hitbox together. Smaller meshes supply the inventory icons. Chairs have no entities or tickers.

Table sections read four neighbours and check diagonals only between two connected sides. Collision and rendering use the same 47 layouts at each height so the inlay, mitred rails and corner legs move together. A fully surrounded section needs just two quads, one each for the top and underside. Both woods share the same baked rails and legs. Table joins use no saved properties, entities or ticking.

The Modern table lamp base, cabinet brass and the Thronos gilt use ERYDON’s flat bronze colour (`#e5a01d`) and LabPBR specular map (`255, 255, 0, 255`). With a compatible ERYDON metal renderer and Complementary Unbound in LabPBR mode, Oikos registers its sprites for the same coloured reflections as ERYDON bronze. The lookup is built at atlas upload. Polished bronze fittings, pulls and the Thronos crest use the bronze profile. Georgian and Gothic table lamps retain their lighter brass finish. Both book collections use the embedded profile with a 70% mask for the gold leaf. Their LabPBR map uses `213, 255, 0, 255` for about 70% smoothness after Complementary squares the red channel. The green channel keeps the metallic material code. Without ERYDON, the reduced smoothness still applies but the embedded coverage adjustment is unavailable. A separate sprite keeps cabinet brass independent of copper, glass and silver. Oikos also works without ERYDON, using the shader pack’s native response.

Breaking a piece of Oikos furniture creates up to 16 dust particles, regardless of how many boxes make up its outline. Each half of a chair gets eight. Ordinary mining hits and other mods’ particles are unchanged.

Panelling uses static chunk geometry and the same 6×6 Synapheia wood maps and LabPBR finish. The renderer caches each profile on first use and shares the geometry across both woods. Both faces come from the same carving, with a single surface around each exposed edge. An opaque full block against a face hides its carving. Layers one and two compress the deepest grooves to make room for both faces. The cornice keeps its full relief at every thickness. All eight depths use the grain tile at the panel’s position. Collision and selection follow the chosen thickness in all four directions. Vertical joins use neighbour updates, with no block entities or tickers.

Closed doors have a shallow case. A single bank of books fills the front of the case. The deepest books reach 13.5/64 of a block in from the front. The backing board starts at 14/64 and carries a second brass pull on the passage side. At the edge of a doorway, a narrow volume fills the adjoining shelf up to the jamb and a double-sided end board closes the gap behind the binding. Synapheia projects the wood at the leaf's physical dimensions before the hinge rotation, so the UVs stay on the wood and books outside the block. Fully enclosed open sections emit no geometry. The server walks the connected panel only on interaction and checks for unloaded edges and permissions before changing blocks. When closing, it checks the front quarter of the panel for occupants. A rectangle takes one check. Irregular panels still check each cell. Collision uses one precomputed cuboid for a fully open single leaf and stepped shapes for angled leaves.

Oikos uses the single-cell portion of ERYDON's Synapheia code. `SynapheiaRepeatSelection.STAGGERED_RANDOM` selects a pair of upper rows from two pools of six by position. The six-cell grid shifts the lower row within the same pool. This gives 72 arrangements per face. Adjacent blocks along any axis use opposite pools. A complete arrangement cannot repeat within a straight six-block run, even when a shelf is reversed.

Each wood starts as one continuous 384×384 grain map cut into 36 tiles. Oak has fine, straight fibres and scattered pores. Walnut has longer dark streaks and a gentler sweep. The world-aligned grid and surface projection from ERYDON's `ErydonCtmService` and `SpiralStairCtmGeometry` operate on the final rotated cabinet. The texture phase follows the world, including at negative coordinates. Book covers keep their own UVs.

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
- `node tools/bedroom/generate.cjs` cuts the four-posters, dressing tables, bedsides and mirror frames into block-sized meshes. Both woods share the same rotations. Run the main Python generator for the silver and linen maps.
- `node tools/lights/generate.cjs` rebuilds the light fittings and switch plates, including the suspension sections and inventory icons. The main Python generator uses `tools/lights/fixture.py` and `tools/lights/collection.py` for the material maps and fallback models.
- `python tools/parquet/generate.py` cuts the five parquet and floorboard sheets into matching colour, normal and specular tiles.
- `python tools/parquet/inlay.py` generates the six sets of 47 connected overlays and their LabPBR maps.
- `node tools/cornices/generate.cjs` builds the three cornice profiles, their mitres, short extensions and inventory models.
- `node tools/coffers/generate.cjs` rebuilds the ceiling carvings, fitting mounts and inventory views.
- `node tools/switches/icons.cjs` rebuilds the switch designer icons using the Node.js package `sharp`.
- `node tools/tables/generate.cjs` rebuilds the table tops, legs and edging.
- `python tools/tables/preview.py` renders both table heights and joined pairs.
- `node tools/chairs/generate.cjs` rebuilds all five chair designs and their inventory silhouettes.
- `python tools/chairs/preview.py` renders the chair views.
- `node tools/panelling/generate.cjs` rebuilds the shared panelling meshes.
- `python tools/panelling/preview.py` renders the panelling and thickness examples.
- `python tools/preview.py` renders the illustrations from the generated assets.
- `python tools/alum_tawed.py` renders the alum-tawed shelves, connected library and hidden doors from the generated assets.

## Licence

The source and original artwork are available under [Oliver’s Minecraft Mods Restricted License 1.0](LICENSE). See the [notices](THIRD_PARTY_NOTICES.md) for the Gradle wrapper and the earlier MIT grant covering parts of Synapheia.
