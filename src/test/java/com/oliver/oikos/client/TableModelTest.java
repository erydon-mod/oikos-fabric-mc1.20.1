package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;
import com.oliver.oikos.TableBlock;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.function.Function;

import static com.oliver.oikos.client.BookshelfDoorPreviewTest.render;
import static com.oliver.oikos.client.BookshelfPreviewTest.*;
import static org.junit.jupiter.api.Assertions.*;

class TableModelTest {
    private static final BlockPos POS = new BlockPos(-13, 63, -8);

    private static BlockRenderView view(Map<BlockPos, BlockState> cells) {
        return (BlockRenderView) Proxy.newProxyInstance(TableModelTest.class.getClassLoader(),
                new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> {
                    assertEquals("getBlockState", method.getName());
                    return cells.getOrDefault(args[0], Blocks.AIR.getDefaultState());
                });
    }

    private static TableModel wrap(OikosClient.Models models, Sprite[] atlas, TableBlock table, boolean item) {
        Function<SpriteIdentifier, Sprite> texture = id -> {
            String path = id.getTextureId().getPath();
            return atlas[(path.startsWith("block/oak/") ? 36 : 0)
                    + Integer.parseInt(path.substring(path.lastIndexOf('/') + 1))];
        };
        var original = bake(table.path(), Direction.NORTH, atlas[0]);
        var id = item ? new ModelIdentifier("oikos", table.path(), "inventory")
                : BlockModels.getModelId(table.getDefaultState());
        return assertInstanceOf(TableModel.class, models.wrap(original, id, null, texture));
    }

    @Test
    void everyArrangementHasOneCompleteTopAndOnlyTheExposedCornerLegs() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            for (var table : Oikos.TABLES) {
                var state = table.getDefaultState();
                var model = wrap(models, atlas, table, false);
                assertTrue(SodiumTerrain.furniture(model));
                int base = table.wood().equals("oak") ? 36 : 0;
                var item = wrap(models, atlas, table, true);
                assertTrue(item.isVanillaAdapter());
                assertSame(item.getQuads(null, null, null), item.getQuads(null, null, null));
                for (int mask = 0; mask < 16; mask++) {
                    var cells = new HashMap<BlockPos, BlockState>();
                    cells.put(POS, state);
                    for (Direction side : Direction.Type.HORIZONTAL) {
                        if ((mask & (1 << side.getHorizontal())) != 0) cells.put(POS.offset(side), state);
                    }
                    for (Direction side : Direction.Type.HORIZONTAL) {
                        cells.put(POS.offset(side).offset(side.rotateYClockwise()), state);
                    }
                    var world = view(cells);
                    assertEquals(mask, TableBlock.connections(world, POS, state));
                    var shape = state.getCollisionShape(world, POS);
                    var expected = new HashSet<Integer>();
                    for (int corner = 0; corner < 4; corner++) {
                        int x = (corner & 1) == 0 ? -1 : 1;
                        int z = (corner & 2) == 0 ? -1 : 1;
                        boolean leg = !cells.containsKey(POS.add(x, 0, 0)) && !cells.containsKey(POS.add(0, 0, z));
                        if (leg) expected.add(corner);
                        assertEquals(leg, shape.getBoundingBoxes().stream().anyMatch(b ->
                                b.contains(.5+x*29./64, .125, .5+z*29./64)));
                    }
                    var feet = new HashSet<Integer>();
                    var baked = new ArrayList<BakedQuad>();
                    new SodiumTerrain(world, POS).render(() -> baked.addAll(model.getQuads(state, null, null)));
                    int[] emitted = {0};
                    double[] area = {0};
                    render(cells, POS, model).forEach(q -> {
                        assertEquals(1, q.faceNormal().length(), .015);
                        int wood = q.tag() == FurnitureMeshes.INLAY ? 36-base : base;
                        int slot = wood + Synapheia.repeatTileIndex(POS.getX(), POS.getY(), POS.getZ(), q.lightFace());
                        var quad = baked.get(emitted[0]++);
                        assertSame(atlas[slot], quad.getSprite());
                        for (int i = 0; i < 4; i++) {
                            float x = q.x(i), y = q.y(i), z = q.z(i);
                            assertTrue(x >= 0 && x <= 1 && y >= 0 && y <= 1 && z >= 0 && z <= 1);
                            int stride = quad.getVertexData().length/4;
                            assertEquals(x, Float.intBitsToFloat(quad.getVertexData()[i*stride]));
                            assertEquals(y, Float.intBitsToFloat(quad.getVertexData()[i*stride+1]));
                            assertEquals(z, Float.intBitsToFloat(quad.getVertexData()[i*stride+2]));
                            assertEquals(slot + Synapheia.u(q.lightFace(), x, z), q.u(i)*SLOTS, .003);
                            if (y == 0) feet.add((x > .5 ? 1 : 0) + (z > .5 ? 2 : 0));
                            if (y < 45f/64) {
                                assertTrue(Math.max(Math.min(x, 1-x), Math.min(z, 1-z)) <= 4.75f/64);
                            }
                            if (q.y(0)==1 && q.y(1)==1 && q.y(2)==1 && q.y(3)==1) {
                                assertEquals(Direction.UP, q.lightFace());
                                int j = (i + 1) % 4;
                                area[0] += (z*q.x(j) - x*q.z(j)) / 2;
                            }
                        }
                    });
                    assertEquals(baked.size(), emitted[0]);
                    assertEquals(1, area[0], 1e-6);
                    assertEquals(expected, feet);
                    if (mask == 15) assertEquals(2, emitted[0]);
                    if (mask == 0) {
                        assertEquals(item.getQuads(null, null, null).size(), emitted[0]);
                        assertTrue(emitted[0] < 1000);
                    }
                }
            }
        });
    }

    @Test
    void missingDiagonalsTurnTheStringingAndSupportBothRailsWithOnePost() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            for (var table : Oikos.TABLES) {

                var state = table.getDefaultState();
                var model = wrap(models, atlas, table, false);
                var cells = new HashMap<BlockPos, BlockState>();
                cells.put(POS, state);
                var world = view(cells);
                var seen = new HashSet<Integer>();
                for (int pattern = 0; pattern < 256; pattern++) {
                    for (Direction d : Direction.Type.HORIZONTAL) {
                        int bit = 1 << d.getHorizontal();
                        var next = POS.offset(d);
                        var corner = next.offset(d.rotateYClockwise());
                        if ((pattern & bit) != 0) cells.put(next, state);
                        else cells.remove(next);
                        if ((pattern & (bit << 4)) != 0) cells.put(corner, state);
                        else cells.remove(corner);
                    }
                    int mask = TableBlock.connections(world, POS, state);
                    int top = TableBlock.layout(world, state, POS, mask);
                    if (!seen.add(top)) continue;
                    double[] area = {0, 0};
                    int[] footFaces = new int[4];
                    render(cells, POS, model).forEach(q -> {
                        assertEquals(1, q.faceNormal().length(), .015);
                        if (q.y(0)==0 && q.y(1)==0 && q.y(2)==0 && q.y(3)==0) {
                            footFaces[(q.x(0) > .5 ? 1 : 0) + (q.z(0) > .5 ? 2 : 0)]++;
                        }
                        if (q.y(0)!=1 || q.y(1)!=1 || q.y(2)!=1 || q.y(3)!=1) return;
                        assertEquals(Direction.UP, q.lightFace());
                        for (int i = 0; i < 4; i++) {
                            int j = (i + 1) % 4;
                            area[q.tag()] += (q.z(i)*q.x(j) - q.x(i)*q.z(j))/2;
                        }
                    });
                    assertEquals(1, area[0] + area[1], 1e-6);
                    assertEquals(!table.style().equals("modern") && top != 15, area[FurnitureMeshes.INLAY] > 0);
                    var boxes = state.getCollisionShape(world, POS).getBoundingBoxes();
                    for (int corner = 0; corner < 4; corner++) {
                        int x = (corner & 1) == 0 ? -1 : 1;
                        int z = (corner & 2) == 0 ? -1 : 1;
                        boolean a = cells.containsKey(POS.add(x, 0, 0));
                        boolean b = cells.containsKey(POS.add(0, 0, z));
                        boolean leg = (!a && !b) || (a && b && !cells.containsKey(POS.add(x, 0, z)));
                        // Each octagonal foot is capped with three quads.
                        assertEquals(leg ? 3 : 0, footFaces[corner]);
                        assertEquals(leg, boxes.stream().anyMatch(box ->
                                box.contains(.5+x*29./64, .125, .5+z*29./64)));
                    }
                }
                assertEquals(47, seen.size());
            }
        });
    }

    @Test
    void gothicRailsMeetThroughTheMiddleOfAnInlayAndCloseAtEveryInsideBend() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            for (var table : Oikos.TABLES) {
                if (!table.style().equals("gothic")) continue;
                var state = table.getDefaultState();
                var model = wrap(models, atlas, table, false);
                for (Direction side : Direction.Type.HORIZONTAL) {
                    Direction end = side.rotateYClockwise();
                    var other = POS.offset(end);
                    var wall = Map.of(POS, state, other, state);
                    var left = seam(wall, POS, model, side, end);
                    var right = seam(wall, other, model, side, end.getOpposite());
                    assertEquals(left, right);
                    assertTrue(left.contains(new Edge(FurnitureMeshes.INLAY, Math.round(1.87f*256),
                            Math.round(55.65f*256))));
                    assertTrue(left.contains(new Edge(FurnitureMeshes.WOOD, 3*256, Math.round(48.5f*256))));

                    // At a concave corner the central cell must carry both
                    // apron ends all the way down to the pendant's bottom.
                    var elbow = Map.of(POS, state, POS.offset(side), state, other, state);
                    var bevel = new Edge(FurnitureMeshes.WOOD, Math.round(1.25f*256), 61*256);
                    assertTrue(seam(elbow, POS, model, side, end).contains(bevel));
                    assertTrue(seam(elbow, POS, model, end, side).contains(bevel));
                    assertTrue(seam(elbow, POS, model, side, end).contains(new Edge(
                            FurnitureMeshes.WOOD, 3*256, Math.round(48.5f*256))));
                    assertTrue(seam(elbow, POS, model, end, side).contains(new Edge(
                            FurnitureMeshes.WOOD, 3*256, Math.round(48.5f*256))));
                }
            }
        });
    }

    private record Edge(int kind, int inset, int height) {}

    private static HashSet<Edge> seam(Map<BlockPos, BlockState> cells, BlockPos pos, TableModel model,
                                      Direction side, Direction end) {
        var vertices = new HashSet<Edge>();
        render(cells, pos, model).forEach(q -> {
            for (int i = 0; i < 4; i++) {
                float dx = q.x(i) - .5f, dz = q.z(i) - .5f;
                if (dx*end.getOffsetX() + dz*end.getOffsetZ() != .5f) continue;
                float inset = .5f - dx*side.getOffsetX() - dz*side.getOffsetZ();
                if (inset < .125f && q.y(i) < 1) {
                    vertices.add(new Edge(q.tag(), Math.round(inset * 16384), Math.round(q.y(i) * 16384)));
                }
            }
        });
        return vertices;
    }

    private static int count(Map<BlockPos, BlockState> cells, TableModel model) {
        int[] size = {0};
        render(cells, POS, model).forEach(q -> size[0]++);
        return size[0];
    }

    @Test
    void extendingAndCuttingAnInsideCornerNeedsNoChangeToTheOriginalState() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            for (var table : Oikos.TABLES) {
                var state = table.getDefaultState();
                var model = wrap(models, atlas, table, false);
                var cells = new HashMap<BlockPos, BlockState>();
                cells.put(POS, state);
                var world = view(cells);
                for (var other : Oikos.TABLES) {
                    cells.put(POS.west(), other.getDefaultState());
                    assertEquals(other == table ? 2 : 0, TableBlock.connections(world, POS, state));
                }
                cells.put(POS.west(), state);
                int straight = count(cells, model);
                cells.put(POS.west().north(), state);
                // The two edges carry no end caps, the elbow owns the return.
                assertEquals(straight, count(cells, model));
                assertTrue(TableBlock.layout(world, state, POS.west(), TableBlock.connections(
                        world, POS.west(), state)) >= 16);
                cells.remove(POS.west());
                assertEquals(0, TableBlock.connections(world, POS, state));
                assertTrue(count(cells, model) > straight);
            }
        });
    }
}
