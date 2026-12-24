package com.oliver.oikos.client;

import net.fabricmc.fabric.api.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BakedQuadFactory;
import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.render.model.json.JsonUnbakedModel;
import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookshelfPreviewTest {
    @Test
    void indigoEmitsOnlyTheChosenBooksAndWorldAlignedWood() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        var renderer = IndigoRenderer.INSTANCE;
        var atlas = new Identifier("oikos", "render_test");
        // An atlas strip lets us identify each emitted tile from its U coordinate.
        try (var data = new SpriteContents(atlas, new SpriteDimensions(64, 64), new NativeImage(64, 64, false),
                AnimationResourceMetadata.EMPTY)) {
            var tiles = new Sprite[36];
            for (int i = 0; i < 36; i++) {
                tiles[i] = new Sprite(atlas, data, 4096, 64, 64*i, 0) {};
            }
            var books = new EnumMap<Direction, BookshelfModel.Books[]>(Direction.class);
            for (Direction facing : Direction.Type.HORIZONTAL) {
                var bank = new BookshelfModel.Books[12];
                for (int i = 0; i < bank.length; i++) {
                    var ink = new Sprite(atlas, data, 4096, 64, 64*(36+i), 0) {};
                    bank[i] = BookshelfModel.Books.bake(bake("books/"+i, facing, ink), renderer);
                }
                books.put(facing, bank);
            }
            var wall = (BlockRenderView) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> {
                        if (method.getName().equals("getBlockState")) return Blocks.STONE.getDefaultState();
                        throw new AssertionError(method);
                    });
            for (Direction front : Direction.Type.HORIZONTAL) {
                var frame = bake("walnut_leather_bookshelf", front, tiles[0]);
                var shelf = new BookshelfModel(frame, front, renderer, tiles,
                        books.get(front), books.get(front.getOpposite()));
                assertFalse(shelf.isVanillaAdapter());
                for (var pos : List.of(BlockPos.ORIGIN, new BlockPos(-17, 64, -1), new BlockPos(4, -12, 7))) {
                    var pair = Synapheia.books(pos.getX(), pos.getY(), pos.getZ());
                    for (boolean covered : List.of(false, true)) {
                        var sink = renderer.meshBuilder();
                        var context = (RenderContext) Proxy.newProxyInstance(getClass().getClassLoader(),
                                new Class<?>[]{RenderContext.class}, (proxy, method, args) -> switch (method.getName()) {
                                    case "getEmitter" -> sink.getEmitter();
                                    case "hasTransform" -> false;
                                    case "isFaceCulled" -> covered && args[0] == front.getOpposite();
                                    default -> throw new AssertionError(method);
                                });
                        shelf.emitBlockQuads(wall, null, pos, null, context);
                        int[] counts = new int[3];
                        sink.build().forEach(q -> {
                            int slot = (int)((q.u(0)+q.u(1)+q.u(2)+q.u(3))*16);
                            if (slot >= 36) {
                                if (slot == 36+pair.front()) counts[1]++;
                                else if (slot == 36+pair.back()) counts[2]++;
                                else fail("Unexpected book model " + slot);
                                return;
                            }
                            counts[0]++;
                            Direction face = q.lightFace();
                            assertEquals(Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), face), slot);
                            for (int i = 0; i < 4; i++) {
                                assertEquals(Synapheia.u(face, q.x(i), q.z(i)), q.u(i)*64-slot, .002);
                                assertEquals(Synapheia.v(face, q.y(i), q.z(i)), q.v(i), .002);
                            }
                        });
                        assertEquals(22, counts[0]);
                        assertTrue(counts[1] > 0);
                        assertEquals(covered, counts[2] == 0);
                        assertTrue(counts[0]+counts[1]+counts[2] <= 142);
                    }
                }
            }
        }
    }

    @Test
    void positionlessPreviewsPreserveTheFrameAndTwoFullyBakedFacesWithoutARenderer() {
        var atlas = new Identifier("oikos", "test_atlas");
        try (var data = new SpriteContents(atlas, new SpriteDimensions(64, 64), new NativeImage(64, 64, false),
                AnimationResourceMetadata.EMPTY)) {
            var wood = new Sprite(atlas, data, 256, 64, 0, 0) {};
            var front = new Sprite(atlas, data, 256, 64, 64, 0) {};
            var back = new Sprite(atlas, data, 256, 64, 128, 0) {};
            for (Direction facing : Direction.Type.HORIZONTAL) {
                var frame = bake("walnut_leather_bookshelf", facing, wood);
                var a = bake("books/0", facing, front);
                var b = bake("books/1", facing.getOpposite(), back);
                var shelf = new BookshelfModel(frame, facing, null, null,
                        new BookshelfModel.Books[]{BookshelfModel.Books.bake(a, null)},
                        new BookshelfModel.Books[]{null, BookshelfModel.Books.bake(b, null)});
                assertTrue(shelf.isVanillaAdapter());
                Random random = Random.create(0);
                for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
                    Direction cull = ModelHelper.faceFromIndex(i);
                    var quads = shelf.getQuads(null, cull, random);
                    assertSame(quads, shelf.getQuads(null, cull, random));
                    for (var part : new BakedModel[]{frame, a, b}) {
                        assertTrue(quads.containsAll(part.getQuads(null, cull, random)));
                    }
                }
                var interior = shelf.getQuads(null, null, random);
                assertTrue(interior.stream().anyMatch(q -> q.getSprite() == front && q.getFace() == facing));
                assertTrue(interior.stream().anyMatch(q -> q.getSprite() == back && q.getFace() == facing.getOpposite()));
            }
        }
    }

    private BakedModel bake(String path, Direction facing, Sprite sprite) {
        var id = new Identifier("oikos", "block/" + path);
        var model = read(id);
        model.setParents(BookshelfPreviewTest::read);
        // Bake quads directly so this test has no dependency on the live game's item registry.
        var factory = new BakedQuadFactory();
        var rotation = OikosClient.rotation(facing);
        var free = new ArrayList<BakedQuad>();
        var culled = new EnumMap<Direction, List<BakedQuad>>(Direction.class);
        for (Direction side : Direction.values()) {
            culled.put(side, new ArrayList<>());
        }
        for (var element : model.getElements()) {
            element.faces.forEach((side, face) -> {
                var list = face.cullFace == null ? free :
                        culled.get(Direction.transform(rotation.getRotation().getMatrix(), face.cullFace));
                list.add(factory.bake(element.from, element.to, face, sprite, side, rotation,
                        element.rotation, element.shade, id));
            });
        }
        return new BasicBakedModel(free, culled, true, true, true, sprite, model.getTransformations(), null);
    }

    private static JsonUnbakedModel read(Identifier id) {
        String path = "/assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json";
        try (var reader = new InputStreamReader(BookshelfPreviewTest.class.getResourceAsStream(path),
                StandardCharsets.UTF_8)) {
            return JsonUnbakedModel.deserialize(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
