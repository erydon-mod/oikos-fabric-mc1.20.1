package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;
import com.oliver.oikos.WoodLayerBlock;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.StairShape;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static com.oliver.oikos.client.BookshelfDoorPreviewTest.render;
import static com.oliver.oikos.client.BookshelfPreviewTest.bake;
import static com.oliver.oikos.client.BookshelfPreviewTest.withAtlas;
import static org.junit.jupiter.api.Assertions.*;

class FloorInlayTest {
    private static final BlockPos POS = new BlockPos(-13, 64, 5);
    private static final String FLOOR = "walnut_herringbone_georgian";
    private static final int TRIM = 36;

    private static BakedModel model(OikosClient.Models models, Sprite[] atlas, ModelIdentifier id) {
        return models.wrap(bake("oak_polished_block", Direction.NORTH, atlas[0]), id, null, sprite -> {
            var path = sprite.getTextureId().getPath();
            int tile = Integer.parseInt(path.substring(path.lastIndexOf('/')+1));
            return atlas[(path.startsWith("block/inlay/") ? TRIM : 0) + tile];
        });
    }

    private static BlockRenderView view(Map<BlockPos, BlockState> wall) {
        return (BlockRenderView) Proxy.newProxyInstance(FloorInlayTest.class.getClassLoader(),
                new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> {
                    assertEquals("getBlockState", method.getName());
                    return wall.getOrDefault(args[0], Blocks.AIR.getDefaultState());
                });
    }

    @Test
    void plainAndInlaidNeighboursSelectTheSame47TilesWithoutChangingTheGrain() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            var self = Oikos.INLAID.get(FLOOR + "_block").block().getDefaultState();
            var plain = Oikos.PARQUET.get("walnut_herringbone_block").getDefaultState();
            var model = model(models, atlas, BlockModels.getModelId(self));
            int grain = Synapheia.repeatTileIndex(POS.getX(), POS.getY(), POS.getZ(), Direction.UP);
            var seen = new HashSet<Integer>();
            var map = new HashMap<BlockPos, BlockState>();
            var terrain = new SodiumTerrain(view(map), POS);
            var ring = new BlockPos[]{POS.west(), POS.south().west(), POS.south(), POS.south().east(),
                    POS.east(), POS.east().north(), POS.north(), POS.north().west()};
            for (int mask = 0; mask < 256; mask++) {
                int tile = Synapheia.connectedTileIndex(mask);
                seen.add(tile);
                for (var neighbour : new BlockState[]{plain, self}) {
                    map.clear();
                    map.put(POS, self);
                    for (int i = 0; i < 8; i++) if ((mask & (1 << i)) != 0) map.put(ring[i], neighbour);
                    terrain.render(() -> {
                        var top = model.getQuads(self, Direction.UP, null);
                        assertSame(atlas[grain], top.get(0).getSprite());
                        assertEquals(tile == 26 ? 1 : 2, top.size());
                        if (tile != 26) assertSame(atlas[TRIM+tile], top.get(1).getSprite());
                    });
                    int[] count = new int[1];
                    render(map, POS, model).forEach(q -> {
                        if (q.lightFace() != Direction.UP) return;
                        int index = q.y(0) > 1 ? TRIM+tile : grain;
                        assertEquals(atlas[index].getFrameU(0), q.u(0));
                        assertEquals(Direction.UP, q.cullFace());
                        count[0]++;
                    });
                    assertEquals(tile == 26 ? 1 : 2, count[0]);
                }
            }
            assertEquals(47, seen.size());
            assertEquals(0, Synapheia.connectedTileIndex(170)); // diagonals alone
            assertEquals(13, Synapheia.connectedTileIndex(28)); // north-west outside corner
            assertEquals(26, Synapheia.connectedTileIndex(255));
            assertEquals(45, Synapheia.connectedTileIndex(127)); // missing north-west diagonal
            var centre = model(models, atlas, BlockModels.getModelId(plain));
            terrain.render(() -> assertEquals(1, centre.getQuads(plain, Direction.UP, null).size()));
        });
    }

    @Test
    void compatibleFloorsCanChangePatternWithoutAddingAnInsideBorder() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            var self = Oikos.INLAID.get(FLOOR + "_block").block().getDefaultState();
            var model = model(models, atlas, BlockModels.getModelId(self));
            var layer = Oikos.PARQUET.get("walnut_herringbone_layer").getDefaultState();
            var map = new HashMap<BlockPos, BlockState>();
            map.put(POS, self);
            var terrain = new SodiumTerrain(view(map), POS);
            terrain.render(() -> {
                for (var neighbour : new BlockState[]{layer, Oikos.PARQUET.get("oak_herringbone_block").getDefaultState(),
                        Oikos.INLAID.get("walnut_herringbone_gothic_block").block().getDefaultState()}) {
                    map.put(POS.east(), neighbour);
                    assertSame(atlas[TRIM], model.getQuads(self, Direction.UP, null).get(1).getSprite());
                }
                for (var neighbour : new BlockState[]{layer.with(WoodLayerBlock.TOP, true),
                        layer.with(WoodLayerBlock.LAYERS, 8),
                        Oikos.PARQUET.get("walnut_floorboards_block").getDefaultState(),
                        Oikos.PARQUET.get("basketweave_block").getDefaultState(),
                        Oikos.POLISHED.get("walnut_polished_block").getDefaultState(),
                        Oikos.INLAID.get("walnut_polished_georgian_block").block().getDefaultState()}) {
                    map.put(POS.east(), neighbour);
                    assertSame(atlas[TRIM+1], model.getQuads(self, Direction.UP, null).get(1).getSprite());
                }
            });
        });
    }

    @Test
    void onlyPolishedBordersFollowAnUnambiguousMatchingHerringboneField() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            var base = bake("oak_polished_block", Direction.NORTH, atlas[0]);
            for (var wood : Oikos.WOODS) for (var style : List.of("modern", "georgian", "gothic")) {
                var plain = Oikos.PARQUET.get(wood + "_herringbone_block").getDefaultState();
                var other = Oikos.PARQUET.get(Oikos.inlayWood(wood) + "_herringbone_block").getDefaultState();
                for (String shape : List.of("block","layer","stairs")) {
                    var border = Oikos.INLAID.get(wood + "_polished_" + style + "_" + shape).block().getDefaultState();
                    if (shape.equals("layer")) border = border.with(WoodLayerBlock.LAYERS,8);
                    var model = models.wrap(base, BlockModels.getModelId(border), null, id -> {
                        String path = id.getTextureId().getPath();
                        int tile = Integer.parseInt(path.substring(path.lastIndexOf('/')+1));
                        return atlas[(path.contains("herringbone") ? 96 : path.startsWith("block/inlay/") ? TRIM : 0)+tile];
                    });
                    var map = new HashMap<BlockPos,BlockState>();
                    map.put(POS,border);
                    map.put(POS.east(),plain);
                    checkTreads(atlas,model,map,96);
                    map.put(POS.west(),Oikos.PARQUET.get(wood + "_floorboards_block").getDefaultState());
                    checkTreads(atlas,model,map,0);
                    map.remove(POS.west());
                    map.put(POS.east(),other);
                    checkTreads(atlas,model,map,0);
                    map.remove(POS.east());
                    map.put(POS.east().north(),plain);
                    checkTreads(atlas,model,map,0);
                }
            }
        });
    }

    private static void checkTreads(Sprite[] atlas, BakedModel model, Map<BlockPos,BlockState> map, int offset) {
        var state = map.get(POS);
        var top = atlas[offset + Synapheia.repeatTileIndex(POS.getX(),POS.getY(),POS.getZ(),Direction.UP)];
        int[] hits = {0};
        new SodiumTerrain(view(map),POS).render(() -> {
            for (Direction side : new Direction[]{Direction.UP,null}) {
                for (var q : model.getQuads(state,side,null)) {
                    if (q.getFace() != Direction.UP || Float.intBitsToFloat(q.getVertexData()[1])*8 % 1 != 0) continue;
                    assertSame(top,q.getSprite());
                    hits[0]++;
                }
            }
        });
        assertEquals(state.getBlock() instanceof StairsBlock ? 2 : 1,hits[0]);
        render(map,POS,model).forEach(q -> {
            if (q.lightFace() != Direction.UP || q.y(0)*8 % 1 != 0) return;
            assertEquals(top.getFrameU(16*q.x(0)),q.u(0));
            hits[0]--;
        });
        assertEquals(0,hits[0]);
    }

    @Test
    void fullLandingAndEveryStairTurnUseOneContinuousBorderOnBothRenderers() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            var landing = Oikos.INLAID.get("oak_polished_gothic_block").block().getDefaultState();
            var stairs = Oikos.INLAID.get("oak_polished_gothic_stairs").block().getDefaultState();
            var map = new HashMap<BlockPos, BlockState>();
            // The seam crosses a chunk boundary. Both ends of the stair side
            // must keep the scale of the landing even if just one end rises.
            var start = new BlockPos(-1,66,-1);
            map.put(start, landing);
            for (var facing : Direction.Type.HORIZONTAL) for (var turn : StairShape.values()) {
                var step = stairs.with(StairsBlock.FACING,facing).with(StairsBlock.SHAPE,turn);
                map.put(start.east(),step);
                assertOverlay(models,atlas,map,start,1);
                assertOverlay(models,atlas,map,start.east(),3);
            }
            // A thin, top-hung layer does not fill the riser at the low end.
            map.put(start.east(),stairs.with(StairsBlock.FACING,Direction.EAST));
            var lip = Oikos.INLAID.get("oak_polished_gothic_layer").block().getDefaultState()
                    .with(WoodLayerBlock.TOP,true);
            map.put(start,lip);
            assertOverlay(models,atlas,map,start,0);
            assertOverlay(models,atlas,map,start.east(),0);
            map.put(start,lip.with(WoodLayerBlock.LAYERS,8));
            assertOverlay(models,atlas,map,start,1);
            assertOverlay(models,atlas,map,start.east(),3);
        });
    }

    private static void assertOverlay(OikosClient.Models models, Sprite[] atlas,
                                      Map<BlockPos, BlockState> map, BlockPos pos, int tile) {
        var state = map.get(pos);
        var model = model(models,atlas,BlockModels.getModelId(state));
        var sprite = atlas[TRIM+tile];
        var terrain = new SodiumTerrain(view(map),pos);
        int[] count = {0};
        terrain.render(() -> {
            for (Direction side : new Direction[]{Direction.UP, null}) {
                for (var quad : model.getQuads(state,side,null)) {
                    if (quad.getFace() != Direction.UP) continue;
                    var data = quad.getVertexData();
                    if (Float.intBitsToFloat(data[1])*8 % 1 == 0) continue;
                    assertSame(sprite,quad.getSprite());
                    for (int i = 0; i < 32; i += 8) {
                        assertEquals(sprite.getFrameU(16*Float.intBitsToFloat(data[i])),Float.intBitsToFloat(data[i+4]));
                        assertEquals(sprite.getFrameV(16*Float.intBitsToFloat(data[i+2])),Float.intBitsToFloat(data[i+5]));
                    }
                    count[0]++;
                }
            }
        });
        assertTrue(count[0] >= 1 && count[0] <= 3);
        render(map,pos,model).forEach(q -> {
            if (q.lightFace() != Direction.UP || q.y(0)*8 % 1 == 0) return;
            for (int i = 0; i < 4; i++) {
                assertEquals(sprite.getFrameU(16*q.x(i)),q.u(i));
                assertEquals(sprite.getFrameV(16*q.z(i)),q.v(i));
            }
            count[0]--;
        });
        assertEquals(0,count[0]);
    }

    @Test
    void everyInventoryShapeAndEveryTreadGetsTheCorrectBorderHeight() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            Oikos.INLAID.forEach((id, floor) -> {
                var icon = model(models, atlas, new ModelIdentifier("oikos", id, "inventory"));
                assertTrue(icon.isVanillaAdapter());
                assertTrue(hasTrim(icon, atlas, null));
                for (var state : floor.block().getStateManager().getStates()) {
                    var model = model(models, atlas, BlockModels.getModelId(state));
                    assertTrue(SodiumTerrain.furniture(model));
                    assertTrue(hasTrim(model, atlas, state));
                }
            });
        });
    }

    private static boolean hasTrim(BakedModel model, Sprite[] atlas, BlockState state) {
        var at = new HashSet<Float>();
        var trim = new HashSet<Float>();
        for (Direction side : new Direction[]{Direction.UP, null}) {
            for (BakedQuad q : model.getQuads(state, side, null)) {
                if (q.getFace() != Direction.UP) continue;
                float y = Float.intBitsToFloat(q.getVertexData()[1]);
                if (q.getSprite() == atlas[0]) at.add(y);
                else {
                    trim.add(y - 1/1024f);
                    assertSame(atlas[TRIM], q.getSprite());
                    int[] data = q.getVertexData();
                    for (int i = 0; i < 32; i += 8) {
                        assertEquals(atlas[TRIM].getFrameU(16*Float.intBitsToFloat(data[i])),
                                Float.intBitsToFloat(data[i+4]), "Tread U must use the whole block");
                        assertEquals(atlas[TRIM].getFrameV(16*Float.intBitsToFloat(data[i+2])),
                                Float.intBitsToFloat(data[i+5]), "Tread V must use the whole block");
                    }
                }
            }
        }
        assertEquals(at, trim);
        return !trim.isEmpty();
    }
}
