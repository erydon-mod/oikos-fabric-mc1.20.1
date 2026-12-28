package com.oliver.oikos.client;

import com.oliver.oikos.CeilingLightBlock;
import com.oliver.oikos.BlindBlock;
import com.oliver.oikos.DressingTableBlock;
import com.oliver.oikos.FourPosterBedBlock;
import com.oliver.oikos.LightFixture;
import com.oliver.oikos.Oikos;
import com.oliver.oikos.PanellingBlock;
import com.oliver.oikos.PictureLightBlock;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.minecraft.block.HorizontalFacingBlock.FACING;
import static org.junit.jupiter.api.Assertions.*;

class PictureLightingTest {
    @BeforeAll
    static void prepare() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        if (!Registries.ITEM_GROUP.containsId(new Identifier("oikos", "furniture"))) new Oikos().onInitialize();
    }

    @Test
    void adaptOnlyAnUnambiguousComplementaryLightingPassAndPreserveOtherMaterialHooks() {
        String source = """
                void DoLighting(inout vec4 color, vec3 playerPos, vec3 worldGeoNormal) {
                    vec3 blockLighting = lightmapXM * blocklightCol;
                    blockLighting *= 1.00;
                    vec3 finalDiffuse = ao * (blockLighting + ambient);
                    color.rgb *= finalDiffuse;
                    erydonMetalResponse(color);
                }
                """;
        for (String pass : List.of("gbuffers_terrain", "gbuffers_entities", "gbuffers_block")) {
            String out = PictureLightShader.adapt(pass, source, null);
            assertTrue(out.contains("float oikosPictureWash("));
            assertFalse(out.contains("OIKOS_DIRECTIONAL"));
            assertFalse(out.contains("OIKOS_WAX"));
            assertFalse(out.contains("oikosWaxBounds"));
            String terrain = PictureLightShader.adapt(pass, "in vec2 texCoord;\n" + source, null);
            assertEquals(pass.equals("gbuffers_terrain"), terrain.contains("greaterThan(texCoord, oikosWaxBounds.xy)"));
            assertTrue(terrain.indexOf("if (wax) return") < terrain.indexOf("float cosine ="));
            assertTrue(out.contains("erydonMetalResponse(color)"));
            assertEquals(1, out.split("uniform sampler2D oikosLightGrid").length - 1);
            assertEquals(1, out.split("uniform vec4 oikosLightView").length - 1);
            assertEquals(1, out.split("uniform float oikosIntensity").length - 1);
            assertTrue(out.contains("oikosLightAt(playerPos, worldGeoNormal)"));
            assertTrue(out.indexOf("blockLighting +=") < out.indexOf("blockLighting *="));
            assertSame(out, PictureLightShader.adapt(pass, out, null));
            var held = source.replace("blockLighting *= 1.00;", "blockLighting *= 0.5;\nblockLighting *= 1.00;");
            String both = PictureLightShader.adapt(pass, held, null);
            assertTrue(both.indexOf("blockLighting *=") < both.indexOf("blockLighting +="));
            assertTrue(both.indexOf("blockLighting +=") < both.lastIndexOf("blockLighting *="));
            for (String unsupported : List.of(source + source, source.replace("worldGeoNormal", "n"),
                    source.replace("blockLighting *=", "ambient *="), source.replace("finalDiffuse", "diffuse"))) {
                assertSame(unsupported, PictureLightShader.adapt(pass, unsupported, null));
            }
        }
        assertSame(source, PictureLightShader.adapt("shadow", source, null));
        assertNull(PictureLightShader.adapt("gbuffers_terrain", null, null));
    }

    @Test
    void anInsetApertureDoesNotOccludeItselfButAShelfCastsAShadow() {
        BlockPos panelPos = new BlockPos(16907133, -38, -17009012);
        for (Direction front : Direction.Type.HORIZONTAL) {
            for (int depth = 1; depth <= 8; depth++) {
                var world = new Scene();
                var panel = Oikos.PANELLING.get(0).getDefaultState().with(FACING, front).with(PanellingBlock.LAYERS, depth);
                var light = Oikos.GEORGIAN_PICTURE_LIGHT.getDefaultState().with(FACING, front);
                var pos = panelPos.offset(front);
                for (int y = 0; y < 4; y++) world.blocks.put(panelPos.down(y), panel);
                world.blocks.put(pos, light);
                Vec3d origin = PictureLightBlock.source(world, pos, light);
                var data = PictureLighting.volume(world, origin, front, LightFixture.GEORGIAN_PICTURE);
                assertEquals(front.getHorizontal() + 1, (int) data.m03());
                float recess = 2 * (data.m03() % 1) - 30.5f/64;
                assertTrue(recess >= PanellingMeshes.woodRecess(8.2f, depth));
                assertTrue(recess <= depth / 16f, "wash must stop at the panel midplane");
                assertEquals(0, data.m10(), "the mount is behind the wash");
                BlockPos shelf = BlockPos.ofFloored(origin).down();
                world.blocks.put(shelf, Blocks.OAK_SLAB.getDefaultState());
                var shadow = PictureLighting.volume(world, origin, front, LightFixture.GEORGIAN_PICTURE);
                assertNotEquals(0, shadow.m10());
                double top = shadow.m20() % 2048 / 256.0 - 4;
                assertEquals(shelf.getY() + .5, origin.y + top, 1e-7);
                world.blocks.put(shelf, Blocks.GLASS.getDefaultState());
                assertEquals(0, PictureLighting.volume(world, origin, front, LightFixture.GEORGIAN_PICTURE).m10());
            }
        }
    }

    @Test
    void onlyOneEmitterPerPendantEvenWhenTheWholeChainIsLit() {
        assertFalse(PictureLighting.lit(Blocks.AIR.getDefaultState()));
        for (var light : Oikos.LIGHTS) {
            for (var state : light.getStateManager().getStates()) {
                boolean emitter = !light.fixture().pendant() || switch (state.get(CeilingLightBlock.PART)) {
                    case SINGLE, BOTTOM -> true;
                    case TOP, ROD -> false;
                };
                assertEquals(emitter && state.get(PictureLightBlock.LIT), PictureLighting.lit(state), state::toString);
            }
        }
    }

    @Test
    void onlyCandlesAndDiffusersReachBothSidesOfTheAperture() {
        BlockPos pos = new BlockPos(0, 70, 0);
        for (var light : Oikos.LIGHTS) {
            var f = light.fixture();
            var params = PictureLighting.profile(f);
            boolean radial = switch (f) {
                case GOTHIC_DESK, GOTHIC_WALL, GOTHIC_PENDANT -> true;
                default -> false;
            };
            boolean diffuser = f == LightFixture.GEORGIAN_WALL || f == LightFixture.GEORGIAN_PENDANT
                    || f == LightFixture.GEORGIAN_FLUSH || f == LightFixture.GEORGIAN_TABLE
                    || f == LightFixture.GOTHIC_TABLE || f == LightFixture.MODERN_TABLE;
            assertEquals(diffuser, PictureLighting.optics(f).y > 0, f.id);
            assertEquals(diffuser, PictureLighting.optics(f).z > 0, f.id);
            boolean up = f == LightFixture.GEORGIAN_WALL || f == LightFixture.GEORGIAN_PENDANT;
            assertEquals(radial, params.w < 0, f.id);
            assertEquals(radial || up, params.y > 0, f.id);
            assertTrue(params.z > 0 && params.isFinite());
            var world = new Scene();
            var state = light.getDefaultState().with(FACING, Direction.SOUTH);
            var origin = PictureLightBlock.source(world, pos, state);
            for (int dy : new int[]{-1, 1}) {
                world.blocks.clear();
                world.blocks.put(pos.add(0, dy, 0), Blocks.STONE.getDefaultState());
                var m = PictureLighting.volume(world, origin, Direction.SOUTH, f);
                assertEquals(radial || diffuser || (dy > 0) == up, m.m10() != 0, f.id + " " + dy);
            }
        }
        assertEquals(0, PictureLighting.profile(LightFixture.GOTHIC_DESK).x);
        assertEquals(11 / 64f, PictureLighting.profile(LightFixture.GOTHIC_WALL).x);
        assertEquals(31.92f / 64f, PictureLighting.profile(LightFixture.GOTHIC_PENDANT).x);
    }

    @Test
    void allWallLightsClearTheirMountsEvenAtTheWorldBorder() {
        var pos = new BlockPos(-23000000, 70, 23000000);
        for (var light : Oikos.LIGHTS) {
            var f = light.fixture();
            if (f.mount != LightFixture.Mount.WALL) continue;
            for (var front : Direction.Type.HORIZONTAL) for (int depth = 1; depth <= 8; depth++) {
                var world = new Scene();
                var panel = Oikos.PANELLING.get(0).getDefaultState().with(FACING, front).with(PanellingBlock.LAYERS, depth);
                var state = light.getDefaultState().with(FACING, front);
                for (int i = -3; i <= 3; i++) world.blocks.put(pos.offset(front.getOpposite()).up(i), panel);
                var origin = PictureLightBlock.source(world, pos, state);
                var m = PictureLighting.volume(world, origin, front, f);
                assertEquals(0, m.m10(), f.id);
                assertEquals(front.getHorizontal(), ((int) m.m03() - 1) % 4);
            }
        }
    }

    @Test
    void allOffsetsKeepTheWallPlaneAndAimingAxisAligned() {
        var world = new Scene();
        var pos = new BlockPos(-120, 43, 57);
        for (var light : Oikos.LIGHTS) {
            if (!light.wallMounted()) continue;
            for (var state : light.getStateManager().getStates()) {
                var lamp = PictureLighting.describe(world, pos, state);
                var front = state.get(FACING);
                float tag = lamp.data().m03();
                assertEquals(front.getHorizontal(), ((int) tag - 1) % 4);
                assertEquals(PictureLightBlock.sourceDepth(state), 2 * (tag % 1), 1e-6);
                assertEquals(PictureLightBlock.source(world, pos, state), lamp.origin());
                assertTrue(lamp.bounds().contains(lamp.origin()) || lamp.cone().y < 0);
                if (light.fixture() == LightFixture.MODERN_PICTURE && state.get(PictureLightBlock.EXTENDED)) {
                    assertEquals(-.32f, lamp.cone().x);
                }
            }
        }
    }

    @Test
    void nicheCentreHasNoJambsAndSculptureReceiversKeepAnOpaqueCore() {
        var cell = new Box(BlockPos.ORIGIN);
        var boxes = new java.util.ArrayList<Box>();
        for (var front : Direction.Type.HORIZONTAL) {
            boxes.clear();
            PictureLighting.alcoveShadows(cell, front, "triple_center", "middle", boxes, cell, Vec3d.ZERO);
            assertEquals(1, boxes.size());
            boxes.clear();
            PictureLighting.alcoveShadows(cell, front, "single", "top", boxes, cell, Vec3d.ZERO);
            assertEquals(4, boxes.size());
            var aperture = cell.getCenter().offset(front, .34);
            var lining = cell.getCenter().offset(front, -.087);
            for (var box : boxes) assertTrue(box.raycast(aperture, lining).isEmpty());
            assertTrue(boxes.get(0).raycast(aperture, cell.getCenter().offset(front, -.5)).isPresent());
        }
        assertTrue(PictureLighting.isSculpture(new Identifier("daedalon", "calacattum_hermes_bust")));
        assertFalse(PictureLighting.isSculpture(new Identifier("daedalon", "calacattum_bathron_plinth")));
        assertFalse(PictureLighting.isSculpture(new Identifier("other", "marble_bust")));
        var core = PictureLighting.sculptureCore(cell);
        assertTrue(core.contains(.5, .5, .5));
        assertFalse(core.contains(.5, .7, .9));
    }

    @Test
    void bedroomLightPassesBetweenPostsAndUnderTheDressingTableButStopsAtTheBronzeCube() {
        var scene = new Scene();
        var pos = BlockPos.ORIGIN;
        for (var piece : Oikos.BEDROOM) {
            BlockState state;
            if (piece instanceof DressingTableBlock table) state = table.getDefaultState();
            else if (piece instanceof FourPosterBedBlock bed) state = bed.getDefaultState();
            else continue;
            scene.blocks.put(pos, state);
            // Clip the shadow query to a narrow strip of air above the bed
            // or in front of the chair. Both strips lie inside the overall outline.
            double y = piece instanceof FourPosterBedBlock ? .8 : .3;
            var air = new Box(.4, y, .4, .6, y + .1, .6);
            assertTrue(state.getOutlineShape(scene, pos).getBoundingBox().intersects(air));
            assertEquals(0, PictureLighting.shadows(scene, Vec3d.ZERO, Direction.SOUTH,
                    LightFixture.GEORGIAN_TABLE, air, .5).data().m10());
        }
        var cube = Oikos.LIGHTS.stream().filter(b -> b.fixture() == LightFixture.MODERN_TABLE)
                .findFirst().orElseThrow().getDefaultState();
        scene.blocks.put(pos.down(), Blocks.OAK_SLAB.getDefaultState());
        for (var state : List.of(cube, cube.cycle(PictureLightBlock.LIT).cycle(PictureLightBlock.SHADE))) {
            scene.blocks.put(pos, state);
            var data = PictureLighting.describe(scene, pos, state).data();
            assertEquals(PictureLighting.pack(-7.81/64, 7.81/64), data.m10());
            assertEquals(PictureLighting.pack((.57 - 28.94)/128, (16.19 - 28.94)/128), data.m20());
            assertEquals(data.m10(), data.m30());
        }
    }

    @Test
    void anEntireCeilingCountsAsOneBlockerAndLeavesRoomForAShelf() {
        var scene = new Scene();
        for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++) {
            scene.blocks.put(new BlockPos(i, 2, j), Blocks.STONE.getDefaultState());
        }
        var source = new Vec3d(.5, .5, .5);
        var f = LightFixture.GOTHIC_PENDANT;
        var data = PictureLighting.volume(scene, source, Direction.WEST, f);
        assertNotEquals(0, data.m10());
        assertEquals(0, data.m11());
        scene.blocks.put(new BlockPos(0, -1, 0), Blocks.OAK_SLAB.getDefaultState());
        data = PictureLighting.volume(scene, source, Direction.WEST, f);
        assertNotEquals(0, data.m11());
        assertEquals(0, data.m12());
    }

    @Test
    void uplightersReachTheCarvingButStopAtTheSolidCeilingDeck() {
        var scene = new Scene();
        var volume = new Box(-2,-1,-2,3,2,3);
        for (var coffer : Oikos.COFFERS) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                scene.blocks.put(new BlockPos(x, 0, z), coffer.getDefaultState());
            }
            var data = PictureLighting.shadows(scene, Vec3d.ZERO, Direction.NORTH,
                    LightFixture.GEORGIAN_PENDANT, volume, .5).data();
            assertEquals(PictureLighting.pack(3.0 / 32, .5), data.m20());
            assertEquals(0, data.m21(), "the nine coffers share one solid deck");
        }
    }

    @Test
    void cabinetReliefReceivesLightWhileTheBackStillBlocksIt() {
        var scene = new Scene();
        var volume = new Box(-1,-1,-1,2,2,2);
        for (var cabinet : Oikos.CABINETS) for (var front : Direction.Type.HORIZONTAL) {
            var state = cabinet.getDefaultState().with(FACING, front);
            scene.blocks.put(BlockPos.ORIGIN, state);
            var data = PictureLighting.shadows(scene, Vec3d.ZERO, Direction.NORTH,
                    LightFixture.GOTHIC_DESK, volume, .5).data();
            float packed = front.getAxis() == Direction.Axis.X ? data.m10() : data.m30();
            double remaining = cabinet.style().equals("glazed") ? .0625 : .8125;
            assertEquals(front.getDirection() == Direction.AxisDirection.POSITIVE
                    ? PictureLighting.pack(0, remaining) : PictureLighting.pack(1 - remaining, 1), packed);
        }
    }

    @Test
    void theEndBoardClosesDiagonalGapsBetweenDeepAndShallowBookcases() {
        var shelf = Registries.BLOCK.get(new Identifier("oikos", "oak_leather_bookshelf"));
        var door = Registries.BLOCK.get(new Identifier("oikos", "oak_leather_bookshelf_door"));
        var volume = new Box(-2, -2, -2, 2, 2, 2);
        for (var front : Direction.Type.HORIZONTAL) {
            for (var side : List.of(front.rotateYClockwise(), front.rotateYCounterclockwise(), Direction.UP, Direction.DOWN)) {
                var scene = new Scene();
                scene.blocks.put(BlockPos.ORIGIN, shelf.getDefaultState().with(FACING, front));
                scene.blocks.put(BlockPos.ORIGIN.offset(side), door.getDefaultState().with(FACING, front));
                var data = PictureLighting.shadows(scene, Vec3d.ZERO, front,
                        LightFixture.GOTHIC_WALL, volume, .25).data();
                int across = side.getOffsetY() != 0 ? 2 : side.getOffsetX() != 0 ? 1 : 3;
                int depth = front.getOffsetX() != 0 ? 1 : 3;
                float edge = side.getDirection() == Direction.AxisDirection.POSITIVE
                        ? PictureLighting.pack(61.0 / 64, 1) : PictureLighting.pack(0, 3.0 / 64);
                boolean sealed = false;
                for (int i = 0; i < 4; i++) {
                    if (data.get(across, i) == edge && data.get(depth, i) == PictureLighting.pack(0, 1)) sealed = true;
                }
                assertTrue(sealed, front + " shelf against a door on the " + side);
            }
        }
    }

    @Test
    void aHiddenBookcaseStillShadowsTheRoomBehindEightNearerPosts() {
        var scene = new Scene();
        var post = Oikos.POLISHED.get("oak_polished_slice_vertical").getDefaultState();
        for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) {
            if (x!=0 || z!=0) scene.blocks.put(new BlockPos(x,0,z), post);
        }
        var door = Registries.BLOCK.get(new Identifier("oikos","oak_leather_bookshelf_door"));
        scene.blocks.put(new BlockPos(0,0,3), door.getDefaultState().with(FACING, Direction.NORTH));
        var volume = new Box(-2,0,-2,2,1,3.75);
        var shadows = PictureLighting.shadows(scene, Vec3d.ZERO, Direction.SOUTH,
                LightFixture.GOTHIC_PENDANT, volume, .5);
        assertEquals(24, shadows.extra().length);
        assertEquals(PictureLighting.pack(3+13.5/64, 3+15.25/64), shadows.extra()[20]);
        assertEquals(0, shadows.extra()[21]);
    }

    @Test
    void widerLampsIncreaseReachAndRetainTheirDirectionAndWallCutoff() {
        var world = new Scene();
        for (var light : Oikos.LIGHTS) {
            var state = light.getDefaultState();
            var a = PictureLighting.describe(world, BlockPos.ORIGIN, state);
            var b = PictureLighting.describe(world, BlockPos.ORIGIN, state.cycle(PictureLightBlock.SIZE));
            assertEquals(Math.signum(a.cone().y), Math.signum(b.cone().y));
            assertTrue(Math.abs(b.cone().y) > Math.abs(a.cone().y), state::toString);
            assertEquals(a.optics().y > 0, b.optics().y > 0);
            if (light.fixture().picture()) {
                assertTrue(a.optics().x > 0);
                assertEquals(2 * a.optics().x, b.optics().x);
                assertEquals(0, b.optics().y);
            }
        }
    }

    @Test
    void woodAlcovesReceiveTheWashOnTheirLiningAndDoNotFillTheOpening() {
        var world = new Scene();
        var lamp = Oikos.GEORGIAN_PICTURE_LIGHT.getDefaultState();
        var wall = BlockPos.ORIGIN;
        for (var front : Direction.Type.HORIZONTAL) {
            var niche = Registries.BLOCK.get(new Identifier("oikos", "walnut_georgian_alcove"))
                    .getDefaultState().with(FACING, front);
            world.blocks.put(wall, niche);
            var pos = wall.offset(front);
            for (int offset : new int[]{0, 4, 7}) {
                var state = lamp.with(FACING, front).with(PictureLightBlock.OFFSET, offset);
                var light = PictureLighting.describe(world, pos, state);
                double back = PictureLightBlock.sourceDepth(state) + 60 / 64. - offset / 8.;
                assertEquals(back, 2 * (light.data().m03() % 1), 1e-6);
                var empty = new Box(.45, .3, .45, .55, .5, .55);
                var shadow = PictureLighting.shadows(world, light.origin(), front, LightFixture.GEORGIAN_PICTURE, empty, back);
                assertEquals(0, shadow.data().m10());
            }
        }
    }

    @Test
    void slatsCastIndividualShadowsWhenTiltedAndNoneWhenRaised() {
        var world = new Scene();
        var blind = Registries.BLOCK.get(new Identifier("oikos", "oak_blinds")).getDefaultState();
        var origin = new Vec3d(.5, 1, .5);
        var pos = new BlockPos(1, 0, 0);
        var bounds = new Box(-1,-1,-1, 3,2,2);
        for (var option : BlindBlock.Position.values()) {
            world.blocks.put(pos, blind.with(BlindBlock.POSITION, option));
            var shadows = PictureLighting.shadows(world, origin, Direction.NORTH,
                    LightFixture.GOTHIC_PENDANT, bounds, .5);
            assertEquals(option == BlindBlock.Position.RAISED, shadows.data().m10() == 0);
            assertEquals(option == BlindBlock.Position.TILTED, shadows.extra().length > 0);
        }
    }

    @Test
    void largerCandleGroupsHaveWiderReachAndRemainRadial() {
        for (var f : LightFixture.values()) if (f.flames != null) {
            var a = PictureLighting.profile(f);
            var b = PictureLighting.profile(f, true);
            assertTrue(b.w < a.w && a.w < 0);
            assertTrue(b.y > a.y);
            assertTrue(b.x > a.x);
        }
    }

    private static class Scene implements BlockView {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        public int getBottomY() { return -64; }
        public int getHeight() { return 384; }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
    }
}
