package com.oliver.oikos.client;

import com.oliver.oikos.BlindBlock;
import com.oliver.oikos.DebugStickProperties;
import com.oliver.oikos.JoineryBlock;
import com.oliver.oikos.Oikos;
import net.fabricmc.fabric.impl.client.indigo.renderer.IndigoRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.WorldAccess;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.oliver.oikos.client.BookshelfDoorPreviewTest.render;
import static com.oliver.oikos.client.BookshelfPreviewTest.bake;
import static com.oliver.oikos.client.BookshelfPreviewTest.withAtlas;
import static net.minecraft.block.HorizontalFacingBlock.FACING;
import static org.junit.jupiter.api.Assertions.*;

class JoineryModelTest {
    private static final BlockPos P = new BlockPos(15, 63, -16);

    @Test void allSectionsRenderWithSharedNormalsAndCorrectlySidedTrim() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            Oikos.JOINERY.forEach((path, block) -> {
                var fallback = bake(path, Direction.NORTH, atlas[0]);
                var icon = models.wrap(fallback, new ModelIdentifier("oikos",path,"inventory"),null,id -> atlas[0]);
                assertFalse(icon.getQuads(null,null,null).isEmpty());
                for (var state : block.getStateManager().getStates()) {
                    var model = models.wrap(fallback, BlockModels.getModelId(state),null,id -> atlas[0]);
                    assertTrue(SodiumTerrain.furniture(model));
                    boolean fixed = false;
                    if (block instanceof JoineryBlock frame) {
                        assertEquals(List.of(FACING), DebugStickProperties.visible(block.getStateManager().getProperties(),
                                state, EmptyBlockView.INSTANCE, P));
                        fixed = frame.index(state) >= 0;
                        if (!fixed && state != block.getDefaultState().with(FACING, state.get(FACING))) continue;
                    }
                    var left = state.get(FACING).rotateYClockwise();
                    int masks = fixed ? 1 : block instanceof JoineryBlock ? 16 : 2;
                    for (int m = 0; m < masks; m++) {
                        var wall = new HashMap<BlockPos, BlockState>();
                        wall.put(P,state);
                        if (masks == 16) {
                            if ((m & 1) != 0) wall.put(P.offset(left),state);
                            if ((m & 2) != 0) wall.put(P.offset(left.getOpposite()),state);
                            if ((m & 4) != 0) wall.put(P.up(),state);
                            if ((m & 8) != 0) wall.put(P.down(),state);
                        } else if (m == 1) wall.put(P.up(), state);
                        // ERYDON's carved relief crosses the seam. In particular,
                        // the Georgian cap and the sides of an alcove project.
                        float lip = block instanceof BlindBlock ? 0 : path.endsWith("surround") ? .03f
                                : path.endsWith("arch") ? .31f : .53f;
                        int[] count = {0};
                        render(wall,P,model).forEach(q -> {
                            ++count[0];
                            assertEquals(1f,q.faceNormal().length(),.015f,state::toString);
                            for (int i=0;i<4;i++) {
                                assertTrue(q.x(i)>=-lip && q.x(i)<=1+lip && q.y(i)>=-lip && q.y(i)<=1+lip
                                        && q.z(i)>=-lip && q.z(i)<=1+lip,state::toString);
                                assertTrue(q.u(i)>=atlas[0].getMinU() && q.u(i)<=atlas[0].getMaxU()
                                        && q.v(i)>=atlas[0].getMinV() && q.v(i)<=atlas[0].getMaxV(),state::toString);
                            }
                        });
                        boolean blank = fixed ? state.getCollisionShape(EmptyBlockView.INSTANCE, P).isEmpty()
                                : masks == 2 ? m == 1 && state.get(BlindBlock.POSITION) == BlindBlock.Position.RAISED
                                : m == 15 && !path.endsWith("alcove") || m == 7 && path.endsWith("arch");
                        assertEquals(blank, count[0]==0, state+" mask "+m);
                    }
                }
            });
        });
    }

    @Test void gothicArchHasMatchingInlaidSpandrelsOnBothFacesOnlyAboveTheOpening() {
        withAtlas(atlas -> {
            for (var wood : Oikos.WOODS) {
                // A cached tile can be the main wood in one test and the inlay in the next.
                var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
                String path = wood+"_gothic_arch";
                var frame = (JoineryBlock) Oikos.JOINERY.get(path);
                var fallback = bake(path, Direction.NORTH, atlas[0]);
                for (var front : Direction.Type.HORIZONTAL) for (int column : new int[]{0,1}) {
                    // The medium corners are the two sections of a two-wide Gothic head.
                    int index = column == 0 ? 2 : 3;
                    var state = frame.getStateManager().getStates().stream()
                            .filter(s -> s.get(FACING) == front && frame.index(s) == index).findFirst().orElseThrow();
                    var model = models.wrap(fallback,BlockModels.getModelId(state),null,id -> {
                        String[] fields = id.getTextureId().getPath().split("/");
                        // Keep the inlay separate from the timber UV boundary.
                        return atlas[fields[1].equals(wood) ? 0 : 4];
                    });
                    int[] count = {0,0};
                    render(Map.of(P,state), P, model).forEach(q -> {
                        if (q.u(0) < atlas[4].getMinU()) return;
                        float depth = 64*(.5f-front.getOffsetX()*(q.x(0)-.5f)-front.getOffsetZ()*(q.z(0)-.5f));
                        assertTrue(depth < 0 || depth > 64, "The stringing sits over the timber");
                        var side = depth < 0 ? front : front.getOpposite();
                        assertEquals(side, q.lightFace());
                        count[depth < 0 ? 0 : 1]++;
                    });
                    assertTrue(count[0] >= 24, "Four carved lobes plus the inlaid diamonds");
                    assertEquals(count[0], count[1]);
                }
            }
        });
    }

    @Test void openJambInheritsTheCorrectSideFromTheLintelAndLeavesAWalkableOpening() {
        withAtlas(atlas -> {
            for (var form : List.of("arch","surround")) for (var front : Direction.Type.HORIZONTAL) {
                var block = Oikos.JOINERY.get("walnut_gothic_"+form);
                var state = block.getDefaultState().with(FACING,front);
                Map<BlockPos, BlockState> cells = new HashMap<>();
                var world = (WorldAccess) Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[]{WorldAccess.class}, (proxy, method, args) -> {
                            assertEquals("getBlockState",method.getName());
                            return cells.getOrDefault(args[0], Blocks.AIR.getDefaultState());
                        });
                var side = front.rotateYClockwise();
                cells.put(P.offset(side),state);
                for (int i=0;i<40;i++) {
                    var pos = P.down(i);
                    var current = block.getStateForNeighborUpdate(state, Direction.UP,state,world,pos,pos.up());
                    cells.put(pos,current);
                    if (i>0) {
                        assertEquals(JoineryBlock.LEFT | JoineryBlock.ABOVE, JoineryBlock.mask(world,pos,current));
                        var shape = current.getCollisionShape(world,pos);
                        assertFalse(shape.isEmpty());
                        assertTrue(shape.getBoundingBoxes().stream().noneMatch(box->box.contains(.5,.5,.5)));
                    }
                }
            }
        });
    }

    @Test void openSlatsSlopeDownTowardsTheFrontFromHeadrailToBottom() {
        withAtlas(atlas -> {
            var models = new OikosClient.Models(IndigoRenderer.INSTANCE);
            for (var wood : Oikos.WOODS) {
                String path = wood + "_blinds";
                var fallback = bake(path, Direction.NORTH, atlas[0]);
                for (var front : Direction.Type.HORIZONTAL) {
                    var state = Oikos.JOINERY.get(path).getDefaultState().with(FACING, front)
                            .with(BlindBlock.POSITION, BlindBlock.Position.TILTED);
                    var model = models.wrap(fallback, BlockModels.getModelId(state), null, id -> atlas[0]);
                    var run = Map.of(P, state, P.up(), state);
                    for (var pos : run.keySet()) {
                        int[] slats = {0};
                        render(run, pos, model).forEach(q -> {
                            var n = q.faceNormal();
                            if (q.lightFace() != Direction.UP || n.y() > .99f) return;
                            // Each sloping top faces forward. The flat headrail is excluded.
                            assertTrue(n.x() * front.getOffsetX() + n.z() * front.getOffsetZ() > 0);
                            slats[0]++;
                        });
                        assertEquals(pos.equals(P) ? 8 : 7, slats[0]);
                    }
                }
            }
        });
    }

    @Test void blindsHaveZeroHalfOrFullAperturesAndNeverObstructAnOpenPassage() {
        withAtlas(atlas -> {
            var world = EmptyBlockView.INSTANCE;
            for (var state : Oikos.JOINERY.get("oak_blinds").getStateManager().getStates()) {
                var position = state.get(BlindBlock.POSITION);
                int height = switch(position){case CLOSED -> 64; case TILTED -> 32; case RAISED -> 0;};
                assertEquals(height, 64 * BlindBlock.shadow(state).getBoundingBoxes().stream()
                        .mapToDouble(box -> box.maxY - box.minY).sum(), .0001);
                assertEquals(height != 64, state.getCollisionShape(world,P).isEmpty());
                assertEquals(height * 15 / 64,state.getOpacity(world,P));
                assertFalse(state.getOutlineShape(world,P).isEmpty());
            }
        });
    }

    @Test void dimmerClampsAndProvidesAnExactDefault() {
        assertEquals(25,LightingControl.fromTrack(-10));
        assertEquals(100,LightingControl.fromTrack(1/3.0));
        assertEquals(250,LightingControl.fromTrack(20));
    }
}
