package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;
import com.oliver.oikos.WoodLayerBlock;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
                int tile = FloorInlay.tile(mask);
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
            assertEquals(0, FloorInlay.tile(170)); // diagonals alone
            assertEquals(13, FloorInlay.tile(28)); // north-west outside corner
            assertEquals(26, FloorInlay.tile(255));
            assertEquals(45, FloorInlay.tile(127)); // missing north-west diagonal
            var centre = model(models, atlas, BlockModels.getModelId(plain));
            terrain.render(() -> assertEquals(1, centre.getQuads(plain, Direction.UP, null).size()));
        });
    }

    @Test
    void fullBlocksAndLayersRespectElevationWoodPatternAndBorder() {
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
                        Oikos.PARQUET.get("walnut_floorboards_block").getDefaultState(),
                        Oikos.INLAID.get("walnut_herringbone_gothic_block").block().getDefaultState()}) {
                    map.put(POS.east(), neighbour);
                    assertSame(atlas[TRIM], model.getQuads(self, Direction.UP, null).get(1).getSprite());
                }
                for (var neighbour : new BlockState[]{layer.with(WoodLayerBlock.TOP, true),
                        layer.with(WoodLayerBlock.LAYERS, 8)}) {
                    map.put(POS.east(), neighbour);
                    assertSame(atlas[TRIM+1], model.getQuads(self, Direction.UP, null).get(1).getSprite());
                }
            });
        });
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
                else trim.add(y - 1/1024f);
            }
        }
        assertEquals(at, trim);
        return !trim.isEmpty();
    }
}
