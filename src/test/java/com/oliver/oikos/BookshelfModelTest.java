package com.oliver.oikos;

import net.minecraft.client.render.model.BakedQuadFactory;
import net.minecraft.client.render.model.ModelBakeSettings;
import net.minecraft.client.render.model.ModelRotation;
import net.minecraft.client.render.model.json.JsonUnbakedModel;
import net.minecraft.client.render.model.json.ModelElement;
import net.minecraft.client.render.model.json.ModelVariantMap;
import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteDimensions;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Test the shipped assets with Minecraft's model parser and quad baker, without a client or GPU. */
class BookshelfModelTest {
    private final Map<Identifier, JsonUnbakedModel> models = new HashMap<>();
    private final Map<Identifier, Sprite> sprites = new HashMap<>();
    private final BakedQuadFactory factory = new BakedQuadFactory();

    @AfterEach
    void closeSprites() {
        sprites.values().forEach(sprite -> sprite.getContents().close());
    }

    @ParameterizedTest
    @ValueSource(strings = {"walnut", "mahogany", "oak"})
    void placedCaseAndDoubleSidedInventory(String wood) throws IOException {
        String block = wood + "_leather_bookshelf";
        var firstTile = new Identifier("oikos", "block/" + wood + "/0");
        ModelVariantMap states;
        try (var reader = reader("/assets/oikos/blockstates/" + block + ".json")) {
            states = ModelVariantMap.fromJson(new ModelVariantMap.DeserializationContext(), reader);
        }
        assertEquals(4, states.getVariantMap().size());
        for (Direction front : Direction.Type.HORIZONTAL) {
            var variants = states.getVariant("facing=" + front.asString()).getVariants();
            assertEquals(1, variants.size(), "Synapheia selects the books");
            var state = variants.get(0);
            assertEquals(front, Direction.transform(state.getRotation().getMatrix(), Direction.NORTH));
            var model = load(state.getLocation());
            assertEquals(Set.of(firstTile), bake(model, state));
            assertTrue(faceCount(model) <= 24, "cabinet quad budget");
            for (var side : List.of(Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST)) {
                assertTrue(model.getElements().stream().anyMatch(e ->
                        e.from.equals(0, 0, 0) && e.to.equals(16, 16, 16)
                                && e.faces.containsKey(side) && e.faces.get(side).cullFace == side),
                        "missing full, cullable panel on " + side);
            }
        }

        var item = load(new Identifier("oikos", "item/" + block));
        assertTrue(bake(item, ModelRotation.X0_Y0).contains(firstTile));
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH)) {
            var rows = new HashSet<Boolean>();
            for (var element : item.getElements()) {
                var face = element.faces.get(side);
                if (face != null && item.resolveSprite(face.textureId).getTextureId().getPath().startsWith("block/leather/")) {
                    rows.add(element.from.y >= 8);
                }
            }
            assertEquals(2, rows.size(), "item book rows on " + side);
        }
    }

    @Test
    void allThreeRepeatMapsHaveUniqueTiles() {
        var pixels = new HashSet<IntBuffer>();
        for (var wood : List.of("walnut", "mahogany", "oak")) {
            for (int tile = 0; tile < 36; tile++) {
                var id = new Identifier("oikos", "block/" + wood + "/" + tile);
                try (var image = image(id)) {
                    assertTrue(pixels.add(IntBuffer.wrap(image.copyPixelsRgba())), "duplicate tile " + id);
                }
            }
        }
    }

    @Test
    void twelveDifferentLayoutsFitOneHalfOfTheCaseAndRotateInPlace() {
        var seen = new HashSet<Map<Box, Identifier>>();
        var bindings = new HashSet<Identifier>();
        for (int layout = 0; layout < 12; layout++) {
            var model = load(new Identifier("oikos", "block/books/" + layout));
            for (int y = 0; y < 360; y += 90) {
                bindings.addAll(bake(model, ModelRotation.get(0, y)));
            }
            assertTrue(faceCount(model) <= 64, "book quad budget per side");
            var books = new HashMap<Box, Identifier>();
            var rows = new HashSet<Boolean>();
            for (var book : model.getElements()) {
                Box bounds = new Box(book.from.x, book.from.y, book.from.z, book.to.x, book.to.y, book.to.z);
                assertTrue(bounds.minZ > 0 && bounds.maxZ <= 7.5 && bounds.getZLength() > 0);
                assertTrue(bounds.minX >= 0.75 && bounds.maxX <= 15.25 && bounds.getXLength() > 0);
                assertTrue(bounds.getYLength() > 0);
                assertTrue((bounds.minY >= 0.75 && bounds.maxY <= 7.5)
                        || (bounds.minY >= 8.5 && bounds.maxY <= 15.25));
                assertTrue(books.keySet().stream().noneMatch(bounds::intersects), "overlapping books in " + layout);
                var spine = book.faces.get(Direction.NORTH);
                assertNotNull(spine);
                books.put(bounds, model.resolveSprite(spine.textureId).getTextureId());
                rows.add(bounds.minY >= 8);
            }
            assertEquals(2, rows.size());
            assertTrue(seen.add(books), "duplicated layout " + layout);
        }
        assertEquals(12, bindings.size());
        for (int i = 0; i < 12; i++) {
            assertTrue(bindings.contains(new Identifier("oikos", "block/leather/" + i)));
        }
    }

    private static int faceCount(JsonUnbakedModel model) {
        return model.getElements().stream().mapToInt(e -> e.faces.size()).sum();
    }

    private Set<Identifier> bake(JsonUnbakedModel model, ModelBakeSettings settings) {
        var textures = new HashSet<Identifier>();
        var rotation = settings.getRotation().getMatrix();
        for (ModelElement element : model.getElements()) {
            element.faces.forEach((side, face) -> {
                var texture = model.resolveSprite(face.textureId).getTextureId();
                assertEquals("oikos", texture.getNamespace(), face.textureId);
                textures.add(texture);
                var quad = factory.bake(element.from, element.to, face, sprite(texture), side, settings,
                        element.rotation, element.shade, new Identifier(model.id));
                assertEquals(Direction.transform(rotation, side), quad.getFace());
                for (float uv : face.textureData.uvs) {
                    assertTrue(uv >= 0 && uv <= 16, model.id);
                }
            });
        }
        return textures;
    }

    private Sprite sprite(Identifier texture) {
        return sprites.computeIfAbsent(texture, id -> {
            var contents = new SpriteContents(id, new SpriteDimensions(64, 64), image(id), AnimationResourceMetadata.EMPTY);
            return new Sprite(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, contents, 512, 512, 64, 64) {};
        });
    }

    private static NativeImage image(Identifier id) {
        try (var stream = resource("/assets/oikos/textures/" + id.getPath() + ".png")) {
            var image = NativeImage.read(stream);
            assertEquals(64, image.getWidth(), id.toString());
            assertEquals(64, image.getHeight(), id.toString());
            return image;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private JsonUnbakedModel load(Identifier id) {
        var model = models.computeIfAbsent(id, BookshelfModelTest::read);
        model.setParents(parent -> models.computeIfAbsent(parent, BookshelfModelTest::read));
        return model;
    }

    private static JsonUnbakedModel read(Identifier id) {
        try (var reader = reader("/assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json")) {
            var model = JsonUnbakedModel.deserialize(reader);
            model.id = id.toString();
            return model;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static InputStreamReader reader(String path) {
        return new InputStreamReader(resource(path), StandardCharsets.UTF_8);
    }

    private static InputStream resource(String path) {
        var stream = BookshelfModelTest.class.getResourceAsStream(path);
        assertNotNull(stream, path);
        return stream;
    }
}
