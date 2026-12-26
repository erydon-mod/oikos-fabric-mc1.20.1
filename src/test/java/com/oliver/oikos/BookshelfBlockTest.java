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
import java.util.Locale;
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
        int count = 2 * SHELVES.size() + Oikos.CABINETS.size() + Oikos.PANELLING.size()
                + Oikos.CHAIRS.size() + Oikos.TABLES.size();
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
                        boolean solid = block == door ? side == facing : side.getAxis() != facing.getAxis();
                        assertEquals(solid, Block.isShapeFullCube(face));
                    }
                }
            }
        }
    }

    @Test
    void eachTableHasOneStateAndAMatchingItem() throws IOException {
        assertEquals(6, Oikos.TABLES.size());
        for (String style : List.of("modern", "georgian", "gothic")) {
            for (String wood : Oikos.WOODS) {
                String path = wood + "_" + style + "_table";
                var table = registered(path, TableBlock.class);
                assertTrue(Oikos.TABLES.contains(table));
                assertEquals(wood, table.wood());
                assertEquals(style, table.style());
                assertEquals(1, table.getStateManager().getStates().size());
                var variants = json("/assets/oikos/blockstates/" + path).getAsJsonObject("variants");
                assertEquals(Set.of(""), variants.keySet());
                String model = "oikos:block/" + path;
                assertEquals(model, variants.getAsJsonObject("").get("model").getAsString());
                assertEquals(model, json("/assets/oikos/models/item/" + path).get("parent").getAsString());
            }
        }
    }

    private static <T extends Block> T registered(String path, Class<T> type) {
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
        assertEquals(furniture, tag("oikos/tags/items/bookshelves"));
        assertEquals(furniture, tag("oikos/tags/blocks/bookshelves"));
        var cabinets = new HashSet<String>();
        for (var cabinet : Oikos.CABINETS) cabinets.add(Registries.BLOCK.getId(cabinet).toString());
        assertEquals(cabinets, tag("oikos/tags/items/cabinets"));
        assertEquals(cabinets, tag("oikos/tags/blocks/cabinets"));
        furniture.addAll(cabinets);
        var panels = new HashSet<String>();
        for (var panel : Oikos.PANELLING) panels.add(Registries.BLOCK.getId(panel).toString());
        assertEquals(panels, tag("oikos/tags/items/panelling"));
        assertEquals(panels, tag("oikos/tags/blocks/panelling"));
        furniture.addAll(panels);
        var chairs = new HashSet<String>();
        for (var chair : Oikos.CHAIRS) chairs.add(Registries.BLOCK.getId(chair).toString());
        assertEquals(chairs, tag("oikos/tags/items/chairs"));
        assertEquals(chairs, tag("oikos/tags/blocks/chairs"));
        furniture.addAll(chairs);
        var tables = new HashSet<String>();
        for (var table : Oikos.TABLES) tables.add(Registries.BLOCK.getId(table).toString());
        assertEquals(tables, tag("oikos/tags/items/tables"));
        assertEquals(tables, tag("oikos/tags/blocks/tables"));
        furniture.addAll(tables);
        assertEquals(furniture, tag("minecraft/tags/blocks/mineable/axe"));
        for (String name : furniture) {
            var loot = json("/data/oikos/loot_tables/blocks/" + new Identifier(name).getPath());
            var entries = loot.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries");
            assertEquals(1, entries.size());
            var entry = entries.get(0).getAsJsonObject();
            assertEquals("minecraft:item", entry.get("type").getAsString());
            assertEquals(name, entry.get("name").getAsString());
            if (chairs.contains(name)) {
                var rule = entry.getAsJsonArray("conditions").get(0).getAsJsonObject();
                assertEquals("minecraft:block_state_property", rule.get("condition").getAsString());
                assertEquals(name, rule.get("block").getAsString());
                assertEquals("lower", rule.getAsJsonObject("properties").get("half").getAsString());
            }
        }
        for (String locale : List.of("en_us", "fr_fr", "de_de", "es_es", "ja_jp")) {
            var lang = json("/assets/oikos/lang/" + locale);
            assertEquals("ERYDON Oikos", lang.get("itemGroup.oikos.furniture").getAsString());
            for (int i = 0; i < 10; i++) assertTrue(lang.has("oikos.display." + i));
            assertTrue(lang.has("oikos.inlay.on") && lang.has("oikos.inlay.off"));
            var labels = new HashSet<String>();
            for (String name : furniture) {
                String key = Registries.ITEM.get(new Identifier(name)).getTranslationKey();
                assertTrue(lang.has(key), locale + " missing " + key);
                String label = lang.get(key).getAsString();
                assertTrue(!label.isBlank() && labels.add(label), locale + " " + key);
            }
        }
    }

    @Test
    void stylesExtendSharedBlockAndItemTagsWithBothFinishes() throws IOException {
        var names = json("/assets/oikos/lang/en_us");
        for (String style : List.of("Modern", "Georgian", "Gothic")) {
            String profile = style.toLowerCase(Locale.ROOT);
            String oak = "oak_" + profile + "_panelling";
            String walnut = "walnut_" + profile + "_panelling";
            assertEquals(style + " Oak Panelling", names.get("block.oikos." + oak).getAsString());
            assertEquals(style + " Walnut Panelling", names.get("block.oikos." + walnut).getAsString());
            var members = new HashSet<>(Set.of("oikos:" + oak, "oikos:" + walnut));
            for (String wood : Oikos.WOODS) {
                String id = wood + "_" + profile + "_cabinet";
                members.add("oikos:" + id);
                String label = style + (wood.equals("oak") ? " Oak" : " Walnut");
                assertEquals(label + " Cabinet", names.get("block.oikos." + id).getAsString());
                String table = wood + "_" + profile + "_table";
                members.add("oikos:" + table);
                assertEquals(label + " Table", names.get("block.oikos." + table).getAsString());
                boolean modern = profile.equals("modern");
                String chair = wood + "_" + (modern ? "shell" : profile) + "_chair";
                members.add("oikos:" + chair);
                assertEquals(label + (modern ? " Shell Chair" : " Chair"),
                        names.get("block.oikos." + chair).getAsString());
            }
            for (String kind : List.of("items", "blocks")) {
                assertEquals(members, tag("style/tags/" + kind + "/" + profile));
            }
        }
        for (String kind : List.of("items", "blocks")) {
            assertEquals(Set.of("oikos:oak_klismos_chair", "oikos:walnut_klismos_chair",
                            "oikos:oak_thronos_chair", "oikos:walnut_thronos_chair"),
                    tag("style/tags/" + kind + "/greek"));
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
