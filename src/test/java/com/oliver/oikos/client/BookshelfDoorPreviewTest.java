package com.oliver.oikos.client;

import com.oliver.oikos.BookshelfBlock;
import com.oliver.oikos.BookshelfDoorBlock;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.oliver.oikos.client.BookshelfPreviewTest.*;
import static org.junit.jupiter.api.Assertions.*;

class BookshelfDoorPreviewTest {
    private record Models(BookshelfModel closed, OpenDoorModel open) {}

    @Test
    void mixedFacingDoorsSwingTwoBookcaseLeavesTowardsThePlayerAndKeepOneDoubleSidedPull() {
        withAtlas(sprites -> {
            var banks = new EnumMap<Direction, BookshelfModel.Bank>(Direction.class);
            for (Direction facing : Direction.Type.HORIZONTAL) banks.put(facing, bank(facing, sprites));
            for (var wood : List.of("walnut", "oak")) {
                var shelf = new BookshelfBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF));
                var door = new BookshelfDoorBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF), shelf);
                for (var front : List.of(Direction.NORTH, Direction.EAST)) {
                    checkPanel(wood, shelf, door, front, banks, sprites);
                }
            }
        });
    }

    private void checkPanel(String wood, BookshelfBlock shelf, BookshelfDoorBlock door, Direction front,
                            Map<Direction, BookshelfModel.Bank> banks, Sprite[] sprites) {
        var renderer = IndigoRenderer.INSTANCE;
        var tiles = Arrays.copyOf(sprites, 36);
        var models = new EnumMap<Direction, Models>(Direction.class);
        var leaves = new DoorLeaves(bake(wood + "_leather_bookshelf", Direction.NORTH, tiles[0]),
                renderer, tiles, banks.get(Direction.NORTH), banks.get(Direction.SOUTH));
        var handle = bake("door_pull", front, sprites[BRASS]);
        int handleFaces = handle.getQuads(null, null, Random.create(0)).size();
        assertTrue(handleFaces > 0);
        for (Direction facing : List.of(front, front.getOpposite())) {
            var frame = bake(wood + "_leather_bookshelf", facing, tiles[0]);
            var open = bake(wood + "_leather_bookshelf_door_open", facing, tiles[0]);
            var a = banks.get(facing);
            var b = banks.get(facing.getOpposite());
            // The loader shares one model for the regular shelf and the closed door.
            models.put(facing, new Models(new BookshelfModel(frame, facing, renderer, tiles, a, b, handle),
                    new OpenDoorModel(open, facing, renderer, tiles, handle, leaves)));
        }
        for (int width : List.of(1, 2, 4)) {
            for (int parity : List.of(0, 1)) {
                exercise(shelf, door, front, models, width, parity, handleFaces);
            }
        }
    }

    private void exercise(BookshelfBlock shelf, BookshelfDoorBlock door, Direction front,
                          Map<Direction, Models> models, int width, int parity, int handleFaces) {
        // Straddle chunk boundaries and reverse alternate placements. The physical opening
        // direction must agree across the entire panel, including the reversed cells.
        var origin = new BlockPos(16, 63, 16);
        Direction right = front.rotateYCounterclockwise();
        var wall = new HashMap<BlockPos, BlockState>();
        for (Direction opening : new Direction[]{null, front, front.getOpposite(), null}) {
            for (int x = -1; x <= width; x++) {
                for (int y = -1; y <= 3; y++) {
                    Direction facing = ((x + y + parity) & 1) == 0 ? front : front.getOpposite();
                    boolean inside = x >= 0 && x < width && y >= 0 && y < 3;
                    var state = inside ? door.getDefaultState().with(BookshelfDoorBlock.OPEN, opening != null)
                            .with(BookshelfDoorBlock.SWING_BACK, opening != null && facing != opening)
                            : shelf.getDefaultState();
                    wall.put(origin.offset(right, x).up(y), state.with(HorizontalFacingBlock.FACING, facing));
                }
            }
            for (int x = -1; x <= width; x++) {
                for (int y = -1; y <= 3; y++) {
                    var pos = origin.offset(right, x).up(y);
                    var state = wall.get(pos);
                    var model = models.get(state.get(HorizontalFacingBlock.FACING));
                    if (state.isOf(door)) {
                        if (opening != null) assertEquals(opening, BookshelfDoorBlock.openingSide(state));
                        var mesh = render(wall, pos, opening != null ? model.open : model.closed);
                        checkDoor(mesh, pos, front, x, y, width, opening, x == width - 1 && y == 0 ? handleFaces : 0);
                    } else if (y >= 0 && y < 3) {
                        checkBesideDoor(render(wall, pos, model.closed), front, x == -1);
                    } else if (x >= 0 && x < width) {
                        checkAboveOrBelow(render(wall, pos, model.closed), front, y == 3);
                    }
                }
            }
        }
    }

    private Mesh render(Map<BlockPos, BlockState> wall, BlockPos pos, BakedModel model) {
        var world = (BlockRenderView) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> {
                    assertEquals("getBlockState", method.getName());
                    return wall.getOrDefault(args[0], Blocks.AIR.getDefaultState());
                });
        var sink = IndigoRenderer.INSTANCE.meshBuilder();
        var context = (RenderContext) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{RenderContext.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getEmitter" -> sink.getEmitter();
                    case "hasTransform", "isFaceCulled" -> false;
                    default -> throw new AssertionError(method);
                });
        assertFalse(model.isVanillaAdapter());
        model.emitBlockQuads(world, wall.get(pos), pos, null, context);
        return sink.build();
    }

    private void checkDoor(Mesh mesh, BlockPos pos, Direction front, int x, int y, int width,
                           Direction opening, int brass) {
        boolean open = opening != null;
        Leaf left = new Leaf(width), right = new Leaf(width);
        int[] counts = new int[5]; // frame, bank, seam, near pull, far pull
        BitSet[] frame = { new BitSet(), new BitSet() };
        mesh.forEach(q -> {
            if (open && x > 0 && x < width - 1 && y == 1) fail("interior door piece");
            int slot = slot(q);
            if (outside(q, front)) {
                assertTrue(open, "closed door extends outside its block");
                boolean atLeft = width == 1 ? across(front, q, 0) < 32 : x == 0;
                assertEquals(atLeft ? 0 : width - 1, x, "leaf attached in middle of panel");
                (atLeft ? left : right).accept(q, slot, front, opening, atLeft);
                return;
            }
            if (slot == BRASS) {
                boolean near = depth(front, q, 0) < 32;
                counts[near ? 3 : 4]++;
                for (int i = 0; i < 4; i++) {
                    float across = Synapheia.u(front, q.x(i), q.z(i)) * 64;
                    float d = depth(front, q, i);
                    assertTrue(across >= 58.499 && across <= 61.001);
                    assertTrue(q.y(i) * 64 >= 48.999 && q.y(i) * 64 <= 59.501);
                    assertTrue(near ? d >= .249 && d <= 1.751 : d >= 62.249 && d <= 63.751);
                }
            } else if (slot < 36) {
                counts[0]++;
                assertEquals(Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), q.lightFace()), slot);
                if (open) {
                    // Every vertex of a quad must lie within the same outer strip.
                    int strip = 15;
                    for (int i = 0; i < 4; i++) {
                        float u = (x + Synapheia.u(front, q.x(i), q.z(i))) * 64;
                        float v = (y + q.y(i)) * 64;
                        if (u > 3.001) strip &= ~1;
                        if (u < 64 * width - 3.001) strip &= ~2;
                        if (v > 3.001) strip &= ~4;
                        if (v < 188.999) strip &= ~8;
                    }
                    assertNotEquals(0, strip, "internal frame across the open doorway");
                    if (q.lightFace().getAxis() == front.getAxis()) {
                        var face = frame[q.lightFace() == front ? 0 : 1];
                        int u0 = Math.round(64 * Synapheia.u(front, q.x(0), q.z(0)));
                        int u2 = Math.round(64 * Synapheia.u(front, q.x(2), q.z(2)));
                        int v0 = Math.round(64 * q.y(0)), v2 = Math.round(64 * q.y(2));
                        for (int row = Math.min(v0, v2); row < Math.max(v0, v2); row++) {
                            face.set(row * 64 + Math.min(u0, u2), row * 64 + Math.max(u0, u2));
                        }
                    }
                }
            } else {
                assertFalse(open, "books remain in open doorway");
                assertTrue(slot < EDGE_LEFT, "door jamb replaced with a slim edge book");
                if (slot >= 48) {
                    for (int i = 0; i < 4; i++) {
                        float across = Synapheia.u(front, q.x(i), q.z(i)) * 64;
                        assertTrue((x > 0 && across <= 3.001) || (x < width - 1 && across >= 60.999),
                                "wrong seam end");
                    }
                }
                counts[slot < 48 ? 1 : 2]++;
            }
        });
        assertEquals(brass / 2, counts[3]);
        assertEquals(brass / 2, counts[4]);
        if (open) {
            // The outer strip test above excludes stray quads. Count unique texels on
            // both faces to detect holes where a missing rail meets a continuous jamb.
            left.verify(x == 0);
            right.verify(x == width - 1);
            int jamb = (x == 0 ? 3 : 0) + (x == width - 1 ? 3 : 0);
            int area = jamb * 64 + (y == 1 ? 0 : 3 * (64 - jamb));
            assertEquals(area, frame[0].cardinality());
            assertEquals(area, frame[1].cardinality());
        } else {
            int seams = (x > 0 ? 1 : 0) + (x < width - 1 ? 1 : 0);
            assertEquals(28 - 7 * seams, counts[0]);
            assertTrue(counts[1] > 0);
            assertEquals(12 * seams, counts[2]);
        }
    }

    private static boolean outside(QuadView q, Direction front) {
        for (int i = 0; i < 4; i++) {
            float d = depth(front, q, i);
            if (d < -.001 || d > 64.001) return true;
        }
        return false;
    }

    private static float across(Direction front, QuadView q, int i) {
        // Unlike a wood UV, this coordinate can be negative or exceed one block.
        return (1 - (front == Direction.NORTH ? q.x(i) : q.z(i))) * 64;
    }

    /** Undo the rotation in texels. Measure the mesh itself, independently of the swing helper. */
    private static final class Leaf {
        private final double cos, sin;
        private final int width;
        private double minSpan = 64, maxSpan, minDepth = 64, maxDepth;
        private int rows, wood;

        Leaf(int columns) {
            width = columns == 1 ? 29 : 61;
            double angle = Math.toRadians(columns == 1 ? 74 : 60);
            cos = Math.cos(angle);
            sin = Math.sin(angle);
        }

        void accept(QuadView q, int slot, Direction front, Direction opening, boolean left) {
            assertNull(q.cullFace(), "a neighbour beside the hinge could hide this leaf");
            assertTrue(slot >= 0 && slot < BRASS);
            if (slot < 36) wood++;
            else rows |= q.y(0) < .5f ? 1 : 2;
            float minU = 1, maxU = 0, minV = 1, maxV = 0;
            for (int i = 0; i < 4; i++) {
                double u = across(front, q, i);
                double inward = (left ? u : 64 - u) - 3;
                double d = depth(front, q, i);
                double out = opening == front ? -d : d - 64;
                assertTrue(out >= -.001, "swung away from the player");
                assertTrue(q.y(i) >= -.0001 && q.y(i) <= 1.0001);
                double span = inward * cos + out * sin;
                double thickness = out * cos - inward * sin;
                minSpan = Math.min(minSpan, span);
                maxSpan = Math.max(maxSpan, span);
                minDepth = Math.min(minDepth, thickness);
                maxDepth = Math.max(maxDepth, thickness);
                // Vertices beyond the original cell still use a single, non-collapsed atlas sprite.
                float localU = q.u(i) * SLOTS - slot, localV = q.v(i);
                minU = Math.min(minU, localU);
                maxU = Math.max(maxU, localU);
                minV = Math.min(minV, localV);
                maxV = Math.max(maxV, localV);
            }
            assertTrue(minU >= -.0001 && maxU <= 1.0001 && minU < maxU, "invalid leaf U range");
            assertTrue(minV >= -.0001 && maxV <= 1.0001 && minV < maxV, "invalid leaf V range");
        }

        void verify(boolean expected) {
            assertEquals(expected ? 3 : 0, rows, "book rows on swung leaf");
            assertEquals(expected, wood > 0, "wooden casing on swung leaf");
            if (expected) {
                assertEquals(0, minSpan, .002);
                assertEquals(width, maxSpan, .002);
                assertEquals(0, minDepth, .002);
                assertEquals(16, maxDepth, .002, "leaf must be a quarter block deep");
            }
        }
    }

    private void checkBesideDoor(Mesh mesh, Direction front, boolean onLeft) {
        int[] edges = new int[2];
        Direction join = onLeft ? front.rotateYCounterclockwise() : front.rotateYClockwise();
        mesh.forEach(q -> {
            int slot = slot(q);
            assertNotEquals(join, q.cullFace(), "ordinary upright retained against jamb");
            if (slot < 48) return;
            assertTrue(slot == EDGE_LEFT || slot == EDGE_RIGHT, "ordinary shelf needs a complete slim binding");
            edges[slot - EDGE_LEFT]++;
            for (int i = 0; i < 4; i++) {
                float u = Synapheia.u(front, q.x(i), q.z(i)) * 64;
                assertTrue(onLeft ? u >= 60.999 : u <= 3.001);
            }
        });
        assertArrayEquals(new int[]{6, 6}, edges);
    }

    private void checkAboveOrBelow(Mesh mesh, Direction front, boolean above) {
        int[] rim = new int[1];
        mesh.forEach(q -> {
            int slot = slot(q);
            assertNotEquals(BRASS, slot);
            if (slot >= 36 || q.cullFace() != front) return;
            for (int i = 0; i < 4; i++) {
                int y = Math.round(q.y(i) * 64);
                assertNotEquals(above ? 3 : 61, y);
                if (y == (above ? 1 : 63)) rim[0]++;
            }
        });
        assertTrue(rim[0] > 0, "ordinary shelf failed to join vertically to the door");
    }

    private static int slot(QuadView q) {
        assertEquals(-1, q.colorIndex());
        return (int) ((q.u(0) + q.u(1) + q.u(2) + q.u(3)) * SLOTS / 4);
    }

    private static float depth(Direction front, QuadView q, int i) {
        return (front == Direction.NORTH ? q.z(i) : 1 - q.x(i)) * 64;
    }
}
