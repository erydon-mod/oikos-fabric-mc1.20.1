package com.oliver.oikos.client;

import net.minecraft.util.math.Direction;

/**
 * Single-cell subset of Oliver's ERYDON Synapheia (erydon-mod/erydon, 5d7ef84).
 * Each cabinet stays inside its block, so no cross-cell splitting is necessary.
 */
final class Synapheia {
    static final int TILES = 36;
    static final int LAYOUTS = 12;
    private static final int POOL_SIZE = LAYOUTS / 2;
    private static final BookPair[][] PAIRS = pairs();

    private Synapheia() {}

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

    record BookPair(int front, int back) {}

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
