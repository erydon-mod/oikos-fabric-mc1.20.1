package com.oliver.oikos;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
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
import net.minecraft.client.texture.atlas.AtlasSource;
import net.minecraft.client.texture.atlas.AtlasSourceManager;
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
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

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
            checkCabinet(model);
        }

        var item = load(new Identifier("oikos", "item/" + block));
        assertTrue(bake(item, ModelRotation.X0_Y0).contains(firstTile));
        assertTrue(item.getElements().stream().flatMap(e -> e.faces.values().stream())
                .allMatch(face -> face.tintIndex == -1), "inventory contains a removable-panel marker");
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

    private static void checkCabinet(JsonUnbakedModel model) {
        // Facing north, the viewer's left is east. Only the two end panels disappear on joins.
        var counts = new HashMap<Integer, Integer>();
        var outer = new HashSet<Direction>();
        for (var e : model.getElements()) {
            int marker = e.from.x == 15.25f ? 1 : e.to.x == 0.75f ? 2 : -1;
            assertEquals(marker == 1 ? 15.25f : 0, e.from.x);
            assertEquals(marker == 2 ? 0.75f : 16, e.to.x);
            assertTrue(e.from.y >= 0 && e.from.y < e.to.y && e.to.y <= 16);
            assertTrue(e.from.z >= 0 && e.from.z < e.to.z && e.to.z <= 16);
            e.faces.forEach((side, face) -> {
                assertEquals(marker, face.tintIndex, "wrong end marker on " + side);
                counts.merge(marker, 1, Integer::sum);
                if (side.getAxis() == Direction.Axis.Z) {
                    assertEquals(e.from.z == 0 && e.to.z == 16 ? side : null, face.cullFace);
                    return;
                }
                if (face.cullFace == null) return;
                assertEquals(side, face.cullFace);
                assertTrue(outer.add(side), "repeated outer panel " + side);
                assertEquals(16, e.to.z - e.from.z);
                assertEquals(16, e.to.y - e.from.y);
                assertEquals(side == Direction.EAST ? 1 : side == Direction.WEST ? 2 : -1, marker);
            });
        }
        assertEquals(Map.of(-1, 14, 1, 7, 2, 7), counts);
        assertEquals(Set.of(Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST), outer);
    }

    @Test
    void keepShaderMapsAvailableWithoutStitchingThemAsExtraColourSprites() throws IOException {
        try (var reader = reader("/assets/minecraft/atlases/blocks.json")) {
            var sources = AtlasSourceManager.LIST_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
                    .getOrThrow(false, message -> fail(message));
            assertEquals(1, sources.size());
            assertEquals(AtlasSourceManager.FILTER, sources.get(0).getType());
            sources.get(0).load(null, new AtlasSource.SpriteRegions() {
                @Override public void add(Identifier id, AtlasSource.SpriteRegion region) {
                    fail("Unexpected extra atlas entry " + id);
                }

                @Override public void removeIf(Predicate<Identifier> filter) {
                    for (String dir : List.of("walnut", "mahogany", "oak", "leather")) {
                        for (int i = 0; i < (dir.equals("leather") ? 12 : 36); i++) {
                            var id = new Identifier("oikos", "block/" + dir + "/" + i);
                            assertFalse(filter.test(id));
                            assertTrue(filter.test(id.withSuffixedPath("_s")));
                            assertTrue(filter.test(id.withSuffixedPath("_n")));
                        }
                    }
                    assertFalse(filter.test(new Identifier("erydon", "block/walnut/0_s")));
                    assertFalse(filter.test(new Identifier("oikos", "block/leather/trim_s")));
                }
            });
        }
    }

    @Test
    void allThreeRepeatMapsHaveUniqueTilesAndPolishedWoodSpeculars() {
        var pixels = new HashSet<IntBuffer>();
        for (var wood : List.of("walnut", "mahogany", "oak")) {
            for (int tile = 0; tile < 36; tile++) {
                var id = new Identifier("oikos", "block/" + wood + "/" + tile);
                try (var image = image(id)) {
                    assertTrue(pixels.add(IntBuffer.wrap(image.copyPixelsRgba())), "duplicate tile " + id);
                }
                for (int pixel : checkMaterials(id)) {
                    int r = pixel & 255, g = pixel >>> 8 & 255, b = pixel >>> 16 & 255;
                    assertTrue(r >= 160 && r <= 220 && g == 10 && b <= 12, id::toString);
                }
            }
        }
    }

    // NativeImage packs RGBA as 0xAABBGGRR. Blue and alpha in the normals keep AO and height neutral.
    private static int[] checkMaterials(Identifier id) {
        try (var normal = image(id.withSuffixedPath("_n")); var spec = image(id.withSuffixedPath("_s"))) {
            for (int p : normal.copyPixelsRgba()) assertEquals(0xffff, p >>> 16, id::toString);
            int[] pixels = spec.copyPixelsRgba();
            for (int p : pixels) assertEquals(255, p >>> 24, id::toString);
            return pixels;
        }
    }

    @Test
    void onlyTheTwelveSpinesAndTheirCoversCarryGoldTooling() {
        var examples = new HashMap<Identifier, ModelElement>();
        for (int layout = 0; layout < 12; layout++) {
            var model = load(new Identifier("oikos", "block/books/" + layout));
            for (var book : model.getElements()) {
                var face = book.faces.get(Direction.NORTH);
                examples.putIfAbsent(model.resolveSprite(face.textureId).getTextureId(), book);
            }
        }
        var masks = new HashSet<BitSet>();
        examples.forEach((id, book) -> {
            // Spine at (0,0), cover at (16,0), leaf edges at (0,32). UVs remain the same for flat books.
            var uv = book.faces.get(Direction.NORTH).textureData.uvs;
            int w = Math.round(4 * uv[2]), h = Math.round(4 * uv[3]), d = Math.round(4 * (book.to.z - book.from.z));
            var spine = new BitSet();
            boolean cover = false, leather = false, pages = false;
            int[] pixels = checkMaterials(id);
            for (int i = 0; i < pixels.length; i++) {
                int p = pixels[i], x = i % 64, y = i / 64;
                int r = p & 255, g = p >>> 8 & 255, b = p >>> 16 & 255;
                assertTrue(b <= 64, id::toString);
                if (g == 231) {
                    // Only allow metal outside the sampled rectangle where its edge was replicated.
                    int right = x < 16 ? w : 16 + d;
                    assertTrue(r >= 215 && x < right + 4 && y < h + 4, id::toString);
                    assertEquals(pixels[Math.min(y, h - 1) * 64 + Math.min(x, right - 1)], p, id::toString);
                    if (y < h && x < w) spine.set(i);
                    if (y < h && x >= 16 && x < right) cover = true;
                } else if (g == 6) {
                    assertTrue(r <= 60 && y >= 32 && y < 32 + d && x < w, id::toString);
                    pages = true;
                } else {
                    assertTrue(r < 215 && (g == 9 || g == 10), id::toString);
                    leather |= x < w && y < h;
                }
            }
            assertTrue(leather && pages && cover && !spine.isEmpty(), id::toString);
            assertTrue(masks.add(spine), "duplicate spine tooling " + id);
        });
        assertEquals(12, masks.size());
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
            assertTrue(faceCount(model) <= 68, "book quad budget per side");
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
                if (bounds.minX == 0.75) assertTrue(book.faces.containsKey(Direction.WEST));
                if (bounds.maxX == 15.25) assertTrue(book.faces.containsKey(Direction.EAST));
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
