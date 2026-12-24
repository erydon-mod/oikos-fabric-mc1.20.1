package com.oliver.oikos.client;

import com.oliver.oikos.BookshelfBlock;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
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
                    bank[i] = BookshelfModel.Books.bake(bake("books/"+i, facing, ink), facing, renderer);
                }
                books.put(facing, bank);
            }
            var other = new BookshelfBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF));
            for (String wood : List.of("walnut", "mahogany", "oak")) {
                var block = new BookshelfBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF));
                for (Direction front : Direction.Type.HORIZONTAL) {
                    var frame = bake(wood + "_leather_bookshelf", front, tiles[0]);
                    var shelf = new BookshelfModel(frame, front, renderer, tiles,
                            books.get(front), books.get(front.getOpposite()));
                    assertFalse(shelf.isVanillaAdapter());
                    var state = block.getDefaultState().with(HorizontalFacingBlock.FACING, front);
                    var reversed = state.with(HorizontalFacingBlock.FACING, front.getOpposite());
                    var across = state.with(HorizontalFacingBlock.FACING, front.rotateYClockwise());
                    var different = other.getDefaultState().with(HorizontalFacingBlock.FACING, front);
                    var air = Blocks.AIR.getDefaultState();
                    // Rebuild the same positions with changing neighbours. Include a chunk boundary.
                    for (var pos : List.of(BlockPos.ORIGIN, new BlockPos(-17, 64, -1), new BlockPos(4, -12, 7),
                            new BlockPos(11, 64, 3), new BlockPos(12, 64, 3), new BlockPos(13, 64, 3),
                            new BlockPos(11, 65, 3), new BlockPos(12, 65, 3), new BlockPos(13, 65, 3))) {
                        check(shelf, books, state, pos, state, air, 1, false, false);
                        check(shelf, books, state, pos, air, reversed, 2, false, false);
                        check(shelf, books, state, pos, reversed, state, 3, true, false);
                        check(shelf, books, state, pos, different, across, 0, false, false);
                        check(shelf, books, state, pos, air, air, 0, true, false);
                        check(shelf, books, state, pos, air, air, 0, true, true);
                    }
                }
            }
        }
    }

    private void check(BookshelfModel shelf, EnumMap<Direction, BookshelfModel.Books[]> books,
                       BlockState state, BlockPos pos, BlockState left, BlockState right,
                       int mask, boolean covered, boolean transformed) {
        Direction front = state.get(HorizontalFacingBlock.FACING);
        Direction leftSide = front.rotateYClockwise(), rightSide = front.rotateYCounterclockwise();
        int[] reads = new int[1];
        var world = (BlockRenderView) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> {
                    assertEquals("getBlockState", method.getName());
                    reads[0]++;
                    if (pos.offset(leftSide).equals(args[0])) return left;
                    if (pos.offset(rightSide).equals(args[0])) return right;
                    assertEquals(pos.offset(front.getOpposite()), args[0]);
                    return Blocks.STONE.getDefaultState();
                });
        var sink = IndigoRenderer.INSTANCE.meshBuilder();
        var context = (RenderContext) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{RenderContext.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getEmitter" -> sink.getEmitter();
                    case "hasTransform" -> transformed;
                    case "isFaceCulled" -> {
                        assertFalse(transformed);
                        yield covered && args[0] == front.getOpposite();
                    }
                    default -> throw new AssertionError(method);
                });
        shelf.emitBlockQuads(world, state, pos, null, context);
        boolean skipBack = mask == 0 && covered && !transformed;
        assertEquals(skipBack ? 3 : 2, reads[0]);
        var pair = Synapheia.books(pos.getX(), pos.getY(), pos.getZ());
        var a = books.get(front)[pair.front()].model().getQuads(null, null, Random.create(0));
        var b = books.get(front.getOpposite())[pair.back()].model().getQuads(null, null, Random.create(0));
        int[] counts = new int[5];
        sink.build().forEach(q -> {
            assertEquals(-1, q.colorIndex());
            int slot = (int) ((q.u(0) + q.u(1) + q.u(2) + q.u(3)) * 16);
            if (slot >= 36) {
                if (slot == 36 + pair.front()) checkBook(q, a.get(counts[1]++), front, mask);
                else if (slot == 36 + pair.back()) checkBook(q, b.get(counts[2]++), front, mask);
                else fail("Unexpected book model " + slot);
                return;
            }
            counts[0]++;
            if (q.cullFace() == leftSide) counts[3]++;
            if (q.cullFace() == rightSide) counts[4]++;
            Direction face = q.lightFace();
            assertEquals(Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), face), slot);
            for (int i = 0; i < 4; i++) {
                assertEquals(Synapheia.u(face, q.x(i), q.z(i)), q.u(i) * 64 - slot, .002);
                assertEquals(Synapheia.v(face, q.y(i), q.z(i)), q.v(i), .002);
            }
        });
        assertArrayEquals(new int[]{28 - 7 * Integer.bitCount(mask), a.size(), skipBack ? 0 : b.size(),
                (mask & 1) == 0 ? 1 : 0, (mask & 2) == 0 ? 1 : 0}, counts);
        assertTrue(a.size() <= 63 && b.size() <= 63);
        assertTrue(a.size() + b.size() <= 124);
        assertTrue(counts[0] + counts[1] + counts[2] <= 152);
    }

    private void checkBook(QuadView q, BakedQuad original, Direction front, int mask) {
        // Measure both banks in the front view. The reverse bank must expand on the same physical side.
        float left = (mask & 1) == 0 ? 3 : 0;
        float right = (mask & 2) == 0 ? 61 : 64;
        int[] vertices = original.getVertexData();
        assertEquals(original.getFace(), q.lightFace());
        for (int i = 0; i < 4; i++) {
            float x = Float.intBitsToFloat(vertices[8 * i]);
            float z = Float.intBitsToFloat(vertices[8 * i + 2]);
            float width = (Synapheia.u(front, x, z) * 64 - 3) / 58;
            assertEquals(left + width * (right - left), Synapheia.u(front, q.x(i), q.z(i)) * 64, .0001);
            assertEquals(front.getAxis() == Direction.Axis.X ? x : z,
                    front.getAxis() == Direction.Axis.X ? q.x(i) : q.z(i));
            assertEquals(Float.intBitsToFloat(vertices[8 * i + 1]), q.y(i));
            assertEquals(Float.intBitsToFloat(vertices[8 * i + 4]), q.u(i));
            assertEquals(Float.intBitsToFloat(vertices[8 * i + 5]), q.v(i));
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
                        new BookshelfModel.Books[]{BookshelfModel.Books.bake(a, facing, null)},
                        new BookshelfModel.Books[]{null, BookshelfModel.Books.bake(b, facing.getOpposite(), null)});
                assertTrue(shelf.isVanillaAdapter());
                Random random = Random.create(0);
                for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
                    Direction cull = ModelHelper.faceFromIndex(i);
                    var quads = shelf.getQuads(null, cull, random);
                    assertSame(quads, shelf.getQuads(null, cull, random));
                    assertTrue(quads.stream().noneMatch(BakedQuad::hasColor));
                    assertEquals(frame.getQuads(null, cull, random).size() + a.getQuads(null, cull, random).size()
                            + b.getQuads(null, cull, random).size(), quads.size());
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
