package com.oliver.oikos.client;

import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** An independent top-face pass. Plain timber can complete a run without drawing any trim itself. */
final class FloorInlay {
    static final int TILES = 47;
    private static final int CENTRE = 26;

    // Inverse of Erydon Synapheia's connectedTileIndex, W, SW, S, SE, E, NE, N, NW.
    private static final int[] INDEX = indices();

    private static int[] indices() {
        int[] masks = {
                0, 16, 17, 1, 20, 5, 84, 21, 117, 93, 215, 245,
                4, 28, 31, 7, 80, 65, 81, 69, 213, 87, 95, 125,
                68, 124, 255, 199, 92, 23, 116, 29, 247, 253, 119, 221,
                64, 112, 241, 193, 113, 197, 209, 71, 223, 127, 85
        };
        var index = new int[256];
        for (int i = 0; i < masks.length; i++) index[masks[i]] = i;
        return index;
    }

    static int tile(int neighbours) {
        // A diagonal contributes only between two connected edges.
        int edges = neighbours & 0x55;
        int eligible = (edges << 1) & ((edges >>> 1) | (edges << 7));
        return INDEX[edges | (neighbours & eligible)];
    }

    // Heights in eighths, sampled in the four half-block squares. Derive these
    // once from the actual treads, including upside down stairs and every turn.
    private record Floor(String pattern, String trim, int[] heights) {
        boolean matches(Floor other) {
            return other != null && pattern.equals(other.pattern) && (other.trim == null || trim.equals(other.trim));
        }
    }

    static final class Layouts {
        private final Map<BlockState, Floor> floors = new IdentityHashMap<>();

        void register(BlockState state, String pattern, String trim) {
            var heights = new int[4];
            for (var face : PolishedGeometry.of(state)) {
                if (face.side() != Direction.UP) continue;
                int x0 = (int) (2 * Math.min(face.a().x(), face.c().x()));
                int z0 = (int) (2 * Math.min(face.a().z(), face.c().z()));
                for (int z = z0; z < 2 * Math.max(face.a().z(), face.c().z()); z++) {
                    for (int x = x0; x < 2 * Math.max(face.a().x(), face.c().x()); x++) {
                        heights[x + 2*z] = (int) (face.a().y() * 8);
                    }
                }
            }
            floors.put(state, new Floor(pattern, trim, heights));
        }
    }

    // One cache per trim, shared across the four grain libraries and all shapes.
    static final class Library {
        private final RenderMaterial material;
        private final BakedQuad[][] full = new BakedQuad[9][TILES];
        private final BakedQuad[][][] steps = new BakedQuad[9][4][TILES];

        Library(Renderer renderer, Sprite[] tiles) {
            material = renderer.materialFinder().blendMode(BlendMode.CUTOUT_MIPPED).find();
            for (int i = 0; i < TILES; i++) {
                if (i == CENTRE) continue;
                for (int h = 1; h <= 8; h++) {
                    full[h][i] = bake(tiles[i], h, 0, 0, 1);
                    if (h == 4 || h == 8) {
                        for (int k = 0; k < 4; k++) {
                            steps[h][k][i] = bake(tiles[i], h, (k%2)*.5f, (k/2)*.5f, .5f);
                        }
                    }
                }
            }
        }

        private static BakedQuad bake(Sprite sprite, int height, float x, float z, float size) {
            var data = new int[32];
            for (int i = 0; i < 4; i++) {
                int v = 8*i;
                int u = i >= 2 ? 1 : 0, t = i == 1 || i == 2 ? 1 : 0;
                data[v] = Float.floatToRawIntBits(x + u*size);
                // Two Sodium position steps above the substrate, also safe on Indigo.
                data[v+1] = Float.floatToRawIntBits(height/8f + 1/1024f);
                data[v+2] = Float.floatToRawIntBits(z + t*size);
                data[v+3] = -1;
                data[v+4] = Float.floatToRawIntBits(sprite.getFrameU(16*u));
                data[v+5] = Float.floatToRawIntBits(sprite.getFrameV(16*t));
                data[v+7] = 127 << 8;
            }
            return new BakedQuad(data, -1, Direction.UP, sprite, true);
        }
    }

    private final Layouts layouts;
    private final Floor self;
    private final Library library;
    final Direction cull;
    final List<BakedQuad> icon;

    FloorInlay(Layouts layouts, BlockState state, Library library) {
        this.layouts = layouts;
        this.library = library;
        self = layouts.floors.get(state);
        cull = uniform(self.heights) && self.heights[0] == 8 ? Direction.UP : null;
        icon = select(null, null);
    }

    RenderMaterial material() {
        return library.material;
    }

    private static boolean uniform(int[] h) {
        return h[0] == h[1] && h[1] == h[2] && h[2] == h[3];
    }

    private static final int[] DX = {-1,-1, 0, 1, 1, 1, 0,-1};
    private static final int[] DZ = { 0, 1, 1, 1, 0,-1,-1,-1};

    List<BakedQuad> select(BlockView world, BlockPos pos) {
        // Centre plus the touching half-cells on the perimeter of a 4x4 grid.
        int[] grid = new int[16];
        int[] h = self.heights;
        grid[5] = h[0]; grid[6] = h[1]; grid[9] = h[2]; grid[10] = h[3];
        if (world != null) {
            var at = new BlockPos.Mutable();
            for (int i = 0; i < 8; i++) {
                var neighbour = layouts.floors.get(world.getBlockState(at.set(pos, DX[i], 0, DZ[i])));
                if (!self.matches(neighbour)) continue;
                int[] top = neighbour.heights;
                for (int k = 0; k < 4; k++) {
                    int x = 1 + 2*DX[i] + k%2, z = 1 + 2*DZ[i] + k/2;
                    if (x >= 0 && x < 4 && z >= 0 && z < 4) grid[x + 4*z] = top[k];
                }
            }
        }
        // Use a single full-sized motif unless a tread bisects this face or one of its edges.
        int y = h[0];
        if (uniform(h) && (grid[1] == y) == (grid[2] == y) && (grid[4] == y) == (grid[8] == y)
                && (grid[7] == y) == (grid[11] == y) && (grid[13] == y) == (grid[14] == y)) {
            int mask = 0;
            for (int i = 0; i < 8; i++) {
                int x = DX[i] == 0 ? 1 : DX[i] < 0 ? 0 : 3;
                int z = DZ[i] == 0 ? 1 : DZ[i] < 0 ? 0 : 3;
                if (grid[x + 4*z] == y) mask |= 1 << i;
            }
            int index = tile(mask);
            return index == CENTRE ? List.of() : List.of(library.full[y][index]);
        }
        var parts = new ArrayList<BakedQuad>(4);
        for (int k = 0; k < 4; k++) {
            int center = 5 + k%2 + 4*(k/2), mask = 0;
            for (int i = 0; i < 8; i++) {
                if (grid[center + DX[i] + 4*DZ[i]] == h[k]) mask |= 1 << i;
            }
            int index = tile(mask);
            if (index != CENTRE) parts.add(library.steps[h[k]][k][index]);
        }
        return parts;
    }
}
