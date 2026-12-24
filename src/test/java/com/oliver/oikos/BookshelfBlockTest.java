package com.oliver.oikos;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.minecraft.block.HorizontalFacingBlock.FACING;
import static net.minecraft.state.property.Properties.OPEN;
import static org.junit.jupiter.api.Assertions.*;

class BookshelfBlockTest {
    static final List<String> SHELVES = List.of(
            "walnut_leather_bookshelf", "oak_leather_bookshelf",
            "walnut_alum_tawed_bookshelf", "oak_alum_tawed_bookshelf");

    @BeforeAll
    static void registerFurniture() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        if (!Registries.ITEM_GROUP.containsId(new Identifier("oikos", "furniture"))) {
            new Oikos().onInitialize();
        }
    }

    @Test
    void furnitureRegistersEachShelfAndItsMatchingDoor() {
        assertTrue(Registries.ITEM_GROUP.containsId(new Identifier("oikos", "furniture")));
        int count = 2 * SHELVES.size();
        assertEquals(count, Registries.BLOCK.getIds().stream().filter(id -> id.getNamespace().equals("oikos")).count());
        assertEquals(count, Registries.ITEM.getIds().stream().filter(id -> id.getNamespace().equals("oikos")).count());
        for (String name : SHELVES) {
            var shelf = registered(name, BookshelfBlock.class);
            var door = registered(name + "_door", BookshelfDoorBlock.class);
            for (String other : SHELVES) {
                var candidate = Registries.BLOCK.get(new Identifier("oikos", other));
                assertEquals(name.equals(other), door.matches(candidate), name + "_door with " + other);
            }
            assertEquals(4, shelf.getStateManager().getStates().size());
            assertEquals(16, door.getStateManager().getStates().size());
            for (var block : List.of(shelf, door)) {
                for (Direction player : Direction.Type.HORIZONTAL) {
                    var placed = block.placedFacing(player);
                    assertEquals(player.getOpposite(), placed.get(FACING));
                    assertFalse(BookshelfDoorBlock.isOpen(placed));
                    if (block == door) assertFalse(placed.get(BookshelfDoorBlock.SWING_BACK));
                }
                for (var state : block.getStateManager().getStates()) {
                    var facing = state.get(FACING);
                    for (var rotation : BlockRotation.values()) {
                        assertSame(state.with(FACING, rotation.rotate(facing)), state.rotate(rotation));
                    }
                    for (var mirror : BlockMirror.values()) {
                        assertSame(state.with(FACING, mirror.apply(facing)), state.mirror(mirror));
                    }
                    if (state.contains(OPEN) && state.get(OPEN)) continue;
                    for (var side : Direction.values()) {
                        var face = state.getCullingFace(EmptyBlockView.INSTANCE, BlockPos.ORIGIN, side);
                        assertEquals(side.getAxis() != facing.getAxis(), Block.isShapeFullCube(face));
                    }
                }
            }
        }
    }

    private static <T extends BookshelfBlock> T registered(String path, Class<T> type) {
        var id = new Identifier("oikos", path);
        var block = assertInstanceOf(type, Registries.BLOCK.get(id));
        var item = assertInstanceOf(BlockItem.class, Registries.ITEM.get(id));
        assertSame(block, item.getBlock());
        assertEquals("block.oikos." + path, item.getTranslationKey());
        return block;
    }

    @Test
    void namesDropsAndTagsKeepDoorsDistinctFromOrdinaryShelves() throws IOException {
        var furniture = new HashSet<String>();
        for (String name : SHELVES) furniture.add("oikos:" + name);
        assertEquals(furniture, tag("minecraft/tags/blocks/enchantment_power_provider"));
        for (String name : SHELVES) furniture.add("oikos:" + name + "_door");
        for (String tag : List.of("minecraft/tags/blocks/mineable/axe", "oikos/tags/items/bookshelves",
                "oikos/tags/blocks/bookshelves")) {
            assertEquals(furniture, tag(tag));
        }
        for (String name : furniture) {
            var loot = json("/data/oikos/loot_tables/blocks/" + new Identifier(name).getPath());
            var entries = loot.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries");
            assertEquals(1, entries.size());
            var entry = entries.get(0).getAsJsonObject();
            assertEquals("minecraft:item", entry.get("type").getAsString());
            assertEquals(name, entry.get("name").getAsString());
        }
        for (String locale : List.of("en_us", "fr_fr", "de_de", "es_es", "ja_jp")) {
            var lang = json("/assets/oikos/lang/" + locale);
            assertEquals("ERYDON Oikos", lang.get("itemGroup.oikos.furniture").getAsString());
            var labels = new HashSet<String>();
            for (String name : furniture) {
                String key = Registries.ITEM.get(new Identifier(name)).getTranslationKey();
                assertTrue(lang.has(key), locale + " missing " + key);
                String label = lang.get(key).getAsString();
                assertTrue(!label.isBlank() && labels.add(label), locale + " " + key);
            }
        }
    }

    private static Set<String> tag(String path) throws IOException {
        var tag = json("/data/" + path);
        assertFalse(tag.get("replace").getAsBoolean());
        var names = new HashSet<String>();
        tag.getAsJsonArray("values").forEach(value -> assertTrue(names.add(value.getAsString())));
        return names;
    }

    private static JsonObject json(String path) throws IOException {
        try (var input = BookshelfBlockTest.class.getResourceAsStream(path + ".json")) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
