package com.oliver.oikos.client;

import com.oliver.oikos.PanellingBlock;
import com.oliver.oikos.TableBlock;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;

import java.util.ArrayList;

/**
 * Single-cell subset of Oliver's ERYDON Synapheia (erydon-mod/erydon, 5d7ef84).
 * Panel carving stays within the same grain tile at all eight depths.
 */
final class Synapheia {
    static final int TILES = 36;
    static final int LAYOUTS = 12;
    private static final int POOL_SIZE = LAYOUTS / 2;
    private static final BookPair[][] PAIRS = pairs();

    private Synapheia() {}

    // Select references to shared, pre-rotated parts. The east end of a
    // north rail is its clockwise neighbour. The leg belongs to that end.
    static Mesh[] tableParts(FurnitureMeshes library, String prefix, String style, int mask) {
        String path = prefix + style + "/";
        var parts = new ArrayList<Mesh>();
        for (Direction side : Direction.Type.HORIZONTAL) {
            if (!TableBlock.exposed(mask, side)) continue;
            int rotation = side.getHorizontal();
            boolean east = TableBlock.exposed(mask, side.rotateYClockwise());
            boolean west = TableBlock.exposed(mask, side.rotateYCounterclockwise());
            int ends = (east ? 1 : 0) | (west ? 2 : 0);
            parts.add(library.group(path + "rail" + ends)[rotation]);
            if (style.equals("georgian")) parts.add(library.group(path + "ornament")[rotation]);
            if (east) parts.add(library.group(path + "leg")[rotation]);
        }
        return parts.toArray(Mesh[]::new);
    }

    // Mirror bits are left, right, below and above as seen from the room.
    // Check the mounting surface too so a change of panelling depth ends a frame.
    static int mirrorMask(BlockRenderView world, BlockPos pos, BlockState state, Direction front, int inset) {
        return mirrorEdge(world, pos.offset(front.rotateYClockwise()), state, front, inset, 1)
                | mirrorEdge(world, pos.offset(front.rotateYCounterclockwise()), state, front, inset, 2)
                | mirrorEdge(world, pos.down(), state, front, inset, 4)
                | mirrorEdge(world, pos.up(), state, front, inset, 8);
    }

    private static int mirrorEdge(BlockRenderView world, BlockPos neighbor, BlockState state,
                                  Direction front, int inset, int bit) {
        return world.getBlockState(neighbor) == state && PanellingBlock.insetEighths(world, neighbor, front) == inset
                ? bit : 0;
    }

    // Only query a diagonal if both of its rails continue. Order is
    // lower left, lower right, upper left, upper right, seen from the front.
    static boolean mirrorReturn(BlockRenderView world, BlockPos pos, BlockState state, Direction front,
                                int inset, int mask, int corner) {
        int rails = (1 << (corner & 1)) | (4 << (corner >> 1));
        if ((mask & rails) != rails) return false;
        var side = (corner & 1) == 0 ? front.rotateYClockwise() : front.rotateYCounterclockwise();
        var diagonal = pos.offset(side).up(corner < 2 ? -1 : 1);
        return mirrorEdge(world, diagonal, state, front, inset, 1) == 0;
    }

    // Stepped runs need their exposed moulding ends. The optional inlay is
    // local to the arch and never interrupts the joint between matching bays.
    static boolean joinsPanel(BlockState panel, BlockState other) {
        return PanellingBlock.matches(panel, other)
                && other.get(PanellingBlock.PART) == panel.get(PanellingBlock.PART);
    }

    // SynapheiaRepeatSelection.GRID -> ErydonCtmService.repeatTileIndex.
    static int repeatTileIndex(int x, int y, int z, Direction face) {
        int tileX = switch (face) {
            case NORTH -> -x - 1;
            case WEST -> z;
            case EAST -> -z - 1;
            default -> x;
        };
        int tileY = switch (face) {
            case DOWN -> -z - 1;
            case UP -> z;
            default -> -y;
        };
        return Math.floorMod(tileY, 6) * 6 + Math.floorMod(tileX, 6);
    }

    // SynapheiaCellGeometry and SpiralStairCtmGeometry, after the model's Y rotation.
    static float u(Direction face, float x, float z) {
        float s = clamp(switch (face) {
            case EAST, WEST -> z;
            default -> x;
        });
        return face == Direction.NORTH || face == Direction.EAST ? 1 - s : s;
    }

    static float v(Direction face, float y, float z) {
        float t = clamp(face.getAxis() == Direction.Axis.Y ? z : y);
        return face == Direction.UP ? t : 1 - t;
    }

    private static float clamp(float coordinate) {
        return Math.max(0, Math.min(1, coordinate));
    }

    // SynapheiaRepeatSelection.STAGGERED_RANDOM, adapted to two groups of six.
    // Both sides use the same pool, so even reversed neighbours cannot repeat.
    static BookPair books(int x, int y, int z) {
        int pool = (x ^ y ^ z) & 1;
        int hash = x * 0x8da6b343 ^ y * 0xd8163841 ^ z * 0xcb1ab31f;
        hash = (hash ^ (hash >>> 16)) * 0x7feb352d;
        hash = (hash ^ (hash >>> 15)) * 0x846ca68b;
        hash ^= hash >>> 16;
        return PAIRS[pool][Integer.remainderUnsigned(hash, PAIRS[pool].length)];
    }

    // Shift within the same staggered pool using the six-cell grid. Moving two
    // or four cells along any axis changes this phase, so a whole bay cannot
    // repeat within six blocks even if the hash picks the same top row again.
    static int rowPhase(int x, int y, int z) {
        return Math.floorMod(x + 2 * y + z, POOL_SIZE);
    }

    static int lowerRow(int upper, int phase) {
        int shifted = upper + phase;
        return shifted % POOL_SIZE + (upper < POOL_SIZE ? 0 : POOL_SIZE);
    }

    record BookPair(int front, int back) {
        int outward(Direction face) {
            return switch (face) {
                case NORTH, WEST -> front;
                case SOUTH, EAST -> back;
                default -> throw new IllegalArgumentException("Book spines face horizontally");
            };
        }
    }

    // The lesser X/Z block owns a seam. The two halves use the world face rather than
    // the facing of either block, so turning one block cannot mismatch the bindings.
    static BookPair joint(int x, int y, int z) {
        return books(x, y ^ 0x7813, z);
    }

    private static BookPair[][] pairs() {
        BookPair[][] pairs = new BookPair[2][POOL_SIZE * (POOL_SIZE - 1)];
        for (int pool = 0; pool < pairs.length; pool++) {
            int base = pool * POOL_SIZE;
            for (int i = 0; i < pairs[pool].length; i++) {
                int front = i % POOL_SIZE;
                int back = (front + 1 + i / POOL_SIZE) % POOL_SIZE;
                pairs[pool][i] = new BookPair(base + front, base + back);
            }
        }
        return pairs;
    }
}
