package com.oliver.oikos.client;

import com.oliver.oikos.Oikos;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Map;

import static com.oliver.oikos.WindowBlock.*;
import static com.oliver.oikos.client.BookshelfDoorPreviewTest.render;
import static com.oliver.oikos.client.BookshelfPreviewTest.*;
import static org.junit.jupiter.api.Assertions.*;

class WindowModelTest {
    private static final BlockPos POS = new BlockPos(-16, 63, 15);
    private static final int PANE = 900, LEAD = 901, SILVER = 902;

    private static int slot(String path) {
        return switch (path) {
            case "block/wine/glass" -> PANE;
            case "block/window/lead" -> LEAD;
            case "block/bedroom/silver" -> SILVER;
            default -> {
                String[] tokens = path.split("/");
                yield timberOffset(tokens[1]) + Integer.parseInt(tokens[2]);
            }
        };
    }

    private static void check(WindowModel model, Map<BlockPos, BlockState> wall, Sprite[] atlas) {
        var state = wall.get(POS);
        var view = (BlockRenderView) Proxy.newProxyInstance(WindowModelTest.class.getClassLoader(),
                new Class<?>[]{BlockRenderView.class}, (proxy, method, args) -> {
                    assertEquals("getBlockState", method.getName());
                    return wall.getOrDefault(args[0], Blocks.AIR.getDefaultState());
                });
        var solid = new ArrayList<BakedQuad>();
        var panes = new ArrayList<BakedQuad>();
        new SodiumTerrain(view, POS, new SodiumTerrain.Scratch()).render(() -> {
            var quads = model.getQuads(state, null, null);
            (SodiumTerrain.glassPass() ? panes : solid).addAll(quads);
        });
        assertTrue(solid.stream().noneMatch(q -> q.getSprite() == atlas[PANE]));
        assertTrue(panes.stream().allMatch(q -> q.getSprite() == atlas[PANE]));
        var counts = new int[2];
        render(wall, POS, model).forEach(q -> {
            assertEquals(1, q.faceNormal().length(), .01);
            boolean glass = q.material().blendMode() == BlendMode.TRANSLUCENT;
            counts[glass ? 1 : 0]++;
            for (int i = 0; i < 4; i++) {
                assertTrue(Float.isFinite(q.u(i)) && Float.isFinite(q.v(i)));
                if (glass) assertEquals(PANE + .5, q.u(i) * SLOTS, .501);
            }
        });
        assertEquals(solid.size(), counts[0]);
        assertEquals(panes.size(), counts[1]);
        long silver = solid.stream().filter(q -> q.getSprite() == atlas[SILVER]).count();
        assertEquals(state.get(GLASS).isTwoWay() ? panes.size() : 0L, silver);
        if (!state.get(OPEN) || !wall.containsKey(POS.up())) {
            assertFalse(panes.isEmpty());
            assertTrue(solid.stream().anyMatch(q -> q.getSprite() == atlas[LEAD]));
            Direction outside = state.get(FACING);
            if (state.get(SILL_SIDE) == SillSide.INWARD) outside = outside.getOpposite();
            if (state.get(GLASS) == Glass.TWO_WAY_REVERSED) outside = outside.getOpposite();
            if (state.get(GLASS).isTwoWay())
                for (var q : solid) if (q.getSprite() == atlas[SILVER] && q.getFace().getAxis() == outside.getAxis())
                    assertEquals(outside, q.getFace());
        }
    }

    @Test void allFinishesCornersAndCasementsSeparateGlassOnBothRenderers() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(null);
            Oikos.WINDOWS.forEach((path, block) -> {
                var fallback = bake(path, Direction.NORTH, atlas[timberOffset(block.wood)]);
                var item = models.wrap(fallback, new ModelIdentifier("oikos", path, "inventory"), null,
                        id -> atlas[slot(id.getTextureId().getPath())]);
                assertTrue(item.getQuads(null, null, null).stream().anyMatch(q -> q.getSprite() == atlas[PANE]));
                for (var state : block.getStateManager().getStates()) {
                    var model = assertInstanceOf(WindowModel.class, models.wrap(fallback, BlockModels.getModelId(state),
                            null, id -> atlas[slot(id.getTextureId().getPath())]));
                    assertTrue(SodiumTerrain.furniture(model));
                    check(model, Map.of(POS, state), atlas);
                    check(model, Map.of(POS, state, POS.up(), state), atlas);
                    if (state.get(OPEN) && secondaryFacing(state) == null) {
                        Direction side = state.get(FACING).rotateYClockwise();
                        check(model, Map.of(POS, state, POS.down(), state, POS.offset(side), state), atlas);
                        check(model, Map.of(POS, state, POS.up(), state, POS.offset(side), state,
                                POS.offset(side.getOpposite()), state), atlas);
                    }
                }
            });
        });
    }
}
