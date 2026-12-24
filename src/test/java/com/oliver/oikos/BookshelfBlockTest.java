package com.oliver.oikos;

import com.google.gson.JsonParser;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookshelfBlockTest {
    @Test
    void furnitureRegistersWithFourStatesAndTwoOpenFacesPerWood() throws IOException {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        new Oikos().onInitialize();
        assertTrue(Registries.ITEM_GROUP.containsId(new Identifier("oikos", "furniture")));
        assertEquals(2, Registries.BLOCK.getIds().stream().filter(id -> id.getNamespace().equals("oikos")).count());
        assertEquals(2, Registries.ITEM.getIds().stream().filter(id -> id.getNamespace().equals("oikos")).count());
        for (String wood : List.of("walnut", "oak")) {
            Identifier id = new Identifier("oikos", wood + "_leather_bookshelf");
            var block = assertInstanceOf(BookshelfBlock.class, Registries.BLOCK.get(id));
            var item = assertInstanceOf(BlockItem.class, Registries.ITEM.get(id));
            assertSame(block, item.getBlock());
            assertEquals(4, block.getStateManager().getStates().size());
            for (var state : block.getStateManager().getStates()) {
                var facing = state.get(HorizontalFacingBlock.FACING);
                assertEquals(facing.rotateYClockwise(), state.rotate(BlockRotation.CLOCKWISE_90)
                        .get(HorizontalFacingBlock.FACING));
                for (var mirror : BlockMirror.values()) {
                    assertEquals(mirror.apply(facing), state.mirror(mirror).get(HorizontalFacingBlock.FACING));
                }
                for (var side : Direction.values()) {
                    var face = state.getCullingFace(EmptyBlockView.INSTANCE, BlockPos.ORIGIN, side);
                    assertEquals(side.getAxis() != facing.getAxis(), Block.isShapeFullCube(face));
                }
            }
            for (String locale : List.of("en_us", "fr_fr", "de_de", "es_es", "ja_jp")) {
                try (var input = getClass().getResourceAsStream("/assets/oikos/lang/" + locale + ".json")) {
                    assertNotNull(input);
                    var lang = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
                    assertFalse(lang.get(item.getTranslationKey()).getAsString().isBlank());
                    assertEquals("ERYDON Oikos", lang.get("itemGroup.oikos.furniture").getAsString());
                }
            }
        }
    }
}
