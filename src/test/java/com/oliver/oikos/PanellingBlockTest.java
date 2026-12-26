package com.oliver.oikos;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.EmptyBlockView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.oliver.oikos.PanellingBlock.*;
import static com.oliver.oikos.PanellingBlock.Part.*;
import static org.junit.jupiter.api.Assertions.*;

class PanellingBlockTest {
    private static final BlockPos BASE = new BlockPos(12, 78, -3);

    @BeforeAll
    static void register() {
        BookshelfBlockTest.registerFurniture();
    }

    private static PanellingBlock panel(String wood, String style) {
        var id = new Identifier("oikos", wood + "_" + style + "_panelling");
        return assertInstanceOf(PanellingBlock.class, Registries.BLOCK.get(id));
    }

    @Test
    void selectionAndCollisionGrowFromTheBackWallInEighths() {
        assertEquals(6, Oikos.PANELLING.size());
        for (String wood : List.of("oak", "walnut")) {
            for (String style : List.of("modern", "gothic", "georgian")) {
                var panel = panel(wood, style);
                assertTrue(Oikos.PANELLING.contains(panel));
                assertEquals(wood, panel.wood());
                assertEquals(style, panel.style());
                assertSame(panel, assertInstanceOf(BlockItem.class, panel.asItem()).getBlock());
                boolean carved = !style.equals("modern");
                assertEquals(carved, inlay(panel.getDefaultState()));
                assertEquals(1, panel.getDefaultState().get(LAYERS).intValue());
                assertEquals(carved ? 448 : 224, panel.getStateManager().getStates().size());
                for (var state : panel.getStateManager().getStates()) {
                    var front = state.get(FACING);
                    double depth = state.get(LAYERS) / 8.0;
                    var expected = List.of(switch (front) {
                        case NORTH -> new Box(0, 0, 1 - depth, 1, 1, 1);
                        case SOUTH -> new Box(0, 0, 0, 1, 1, depth);
                        case WEST -> new Box(1 - depth, 0, 0, 1, 1, 1);
                        case EAST -> new Box(0, 0, 0, depth, 1, 1);
                        default -> throw new AssertionError(front);
                    });
                    assertEquals(expected, state.getOutlineShape(EmptyBlockView.INSTANCE, BASE).getBoundingBoxes());
                    assertEquals(expected, state.getCollisionShape(EmptyBlockView.INSTANCE, BASE).getBoundingBoxes());
                    assertFalse(state.hasBlockEntity());
                    assertEquals(carved, state.contains(INLAY));
                    for (var rotation : BlockRotation.values()) {
                        assertSame(state.with(FACING, rotation.rotate(front)), state.rotate(rotation));
                    }
                    for (var mirror : BlockMirror.values()) {
                        assertSame(state.with(FACING, mirror.apply(front)), state.mirror(mirror));
                    }
                }
            }
        }
    }

    @Test
    void ordinaryWallsUseSneakForTheOuterEdgeAndHorizontalSurfacesUseTheHitHalf() {
        var panel = panel("walnut", "gothic");
        var wall = new Wall();
        wall.blocks.put(BASE, Blocks.STONE.getDefaultState());
        for (var front : Direction.Type.HORIZONTAL) {
            var pos = BASE.offset(front);
            var hit = Vec3d.ofCenter(BASE).offset(front, .5);
            for (var player : Direction.Type.HORIZONTAL) {
                assertEquals(front, panel.placement(wall, pos, front, player, hit, false).get(FACING));
                assertEquals(front.getOpposite(), panel.placement(wall, pos, front, player, hit, true).get(FACING));
            }
            for (var side : List.of(Direction.UP, Direction.DOWN)) {
                var centre = Vec3d.ofCenter(BASE).offset(side, .5);
                for (double distance : List.of(-.375, 0., .375)) {
                    var next = panel.placement(wall, BASE.offset(side), side, front.getOpposite(),
                            centre.offset(front, distance), false);
                    assertEquals(distance > 0 ? front.getOpposite() : front, next.get(FACING));
                    assertEquals(SINGLE, next.get(PART));
                }
            }
        }
    }

    @Test
    void furnitureEdgesUseTheFurnitureAxisRegardlessOfPlayerDirection() {
        var panel = panel("oak", "georgian");
        var wall = new Wall();
        for (var name : List.of("oak_modern_cabinet", "walnut_leather_bookshelf", "oak_alum_tawed_bookshelf_door")) {
            var furniture = Registries.BLOCK.get(new Identifier("oikos", name));
            for (var front : Direction.Type.HORIZONTAL) {
                wall.blocks.put(BASE, furniture.getDefaultState().with(FACING, front));
                for (var side : Direction.values()) {
                    var centre = Vec3d.ofCenter(BASE).offset(side, .5);
                    for (var player : Direction.Type.HORIZONTAL) {
                        if (side.getAxis() == front.getAxis()) {
                            assertEquals(side, panel.placement(wall, BASE.offset(side), side, player, centre, true).get(FACING));
                            continue;
                        }
                        for (double distance : List.of(-.375, 0., .375)) {
                            for (boolean sneak : List.of(true, false)) {
                                var next = panel.placement(wall, BASE.offset(side), side, player,
                                        centre.offset(front, distance), sneak);
                                assertEquals(distance > 0 ? front.getOpposite() : front, next.get(FACING));
                                assertEquals(1, next.get(LAYERS).intValue());
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void thinEdgesAlwaysExtendTheExistingAnchorFromEitherSide() {
        var panel = panel("walnut", "gothic");
        for (var front : Direction.Type.HORIZONTAL) {
            var wall = new Wall();
            var placed = panel.getDefaultState().with(FACING, front);
            wall.blocks.put(BASE, placed);
            for (var player : Direction.Type.HORIZONTAL) {
                for (var side : List.of(Direction.UP, Direction.DOWN, front.rotateYClockwise(), front.rotateYCounterclockwise())) {
                    var hit = Vec3d.ofCenter(BASE).offset(side, .5).offset(front, -.45);
                    for (boolean sneak : List.of(true, false)) {
                        var next = panel.placement(wall, BASE.offset(side), side, player, hit, sneak);
                        assertEquals(front, next.get(FACING));
                        assertEquals(side == Direction.DOWN ? BOTTOM : side == Direction.UP ? TOP : SINGLE, next.get(PART));
                    }
                }
            }
            wall.blocks.put(BASE, placed.with(LAYERS, 5));
            var fresh = panel.placement(wall, BASE.up(), Direction.UP, front, Vec3d.ofCenter(BASE), false);
            assertEquals(1, fresh.get(LAYERS).intValue());
            assertEquals(SINGLE, fresh.get(PART));
        }
    }

    @Test
    void layeringRequiresAMatchingItemAndDirectBroadFaceHitAndStopsAtEight() {
        var panel = panel("oak", "georgian");
        var stack = new ItemStack(panel);
        var otherWood = new ItemStack(panel("walnut", "georgian"));
        var otherStyle = new ItemStack(panel("oak", "gothic"));
        for (var front : Direction.Type.HORIZONTAL) {
            var state = panel.getDefaultState().with(FACING, front).with(INLAY, false);
            for (int depth = 1; depth <= 8; depth++) {
                var current = state.with(LAYERS, depth);
                assertNull(addLayer(current, front, stack, false));
                assertNull(addLayer(current, front, otherWood, true));
                assertNull(addLayer(current, front, otherStyle, true));
                for (var side : Direction.values()) {
                    var next = addLayer(current, side, stack, true);
                    if (side.getAxis() == front.getAxis() && depth < 8) {
                        assertSame(state.with(LAYERS, depth + 1), next);
                    } else assertNull(next);
                }
            }
        }
    }

    @Test
    void thickeningAnInteriorPanelSplitsTheRunUntilItsNeighboursCatchUp() {
        var panel = panel("oak", "georgian");
        var wall = new Wall();
        wall.blocks.put(BASE, panel.getDefaultState().with(INLAY, false));
        for (int y = 1; y < 5; ++y) wall.place(y, panel, true);
        wall.expect(31);
        var stack = new ItemStack(panel);
        for (int y : List.of(2, 1, 3, 0, 4)) {
            var next = addLayer(wall.at(y), Direction.NORTH, stack, true);
            assertNotNull(next);
            wall.blocks.put(BASE.up(y), join(next, wall.at(y - 1), wall.at(y + 1)));
            wall.update(BASE.up(y), true);
            if (y == 2) {
                assertEquals(BOTTOM, wall.at(0).get(PART));
                assertEquals(TOP, wall.at(1).get(PART));
                assertEquals(SINGLE, wall.at(2).get(PART));
                assertEquals(BOTTOM, wall.at(3).get(PART));
                assertEquals(TOP, wall.at(4).get(PART));
            }
        }
        wall.expect(31);
        for (int y = 0; y < 5; ++y) {
            assertEquals(2, wall.at(y).get(LAYERS).intValue());
            assertFalse(inlay(wall.at(y)));
        }
    }

    @Test
    void everyInsertionAndRemovalInASevenCellRunConvergesInEitherUpdateOrder() {
        var panel = panel("oak", "modern");
        for (boolean upwards : List.of(true, false)) {
            for (int mask = 0; mask < 128; mask++) {
                var wall = new Wall();
                for (int i = 0; i < 7; ++i) {
                    int y = upwards ? i : 6 - i;
                    if ((mask & (1 << y)) != 0) wall.place(y, panel, upwards);
                }
                wall.expect(mask);
                for (int y = 0; y < 7; ++y) {
                    boolean filled = (mask & (1 << y)) != 0;
                    if (filled) wall.remove(y, upwards);
                    else wall.place(y, panel, upwards);
                    wall.expect(mask ^ (1 << y));
                    if (filled) wall.place(y, panel, upwards);
                    else wall.remove(y, upwards);
                    wall.expect(mask);
                }
            }
        }
    }

    @Test
    void woodStyleFacingAndThicknessAllBreakTheVerticalRun() {
        var panel = panel("oak", "georgian");
        var state = panel.getDefaultState();
        for (var other : List.of(panel("walnut", "georgian").getDefaultState(),
                panel("oak", "gothic").getDefaultState(), state.with(FACING, Direction.SOUTH), state.with(LAYERS, 2))) {
            assertSame(state, join(state, other, other));
            var wall = new Wall();
            wall.blocks.put(BASE.up(), other.with(PART, TOP));
            assertNull(partner(wall, BASE, state.with(PART, BOTTOM)));
        }
    }

    @Test
    void oppositeAnchorsJoinOnlyAtFullDepthAndOnTheSameAxis() {
        var panel = panel("oak", "georgian");
        for (var front : Direction.Type.HORIZONTAL) {
            for (int depth = 1; depth <= 8; depth++) {
                var lower = panel.getDefaultState().with(FACING, front).with(LAYERS, depth);
                var upper = lower.with(FACING, front.getOpposite()).with(INLAY, false);
                assertEquals(depth == 8, matches(lower, upper));
                assertFalse(matches(lower, upper.with(FACING, front.rotateYClockwise())));
                var wall = new Wall();
                wall.blocks.put(BASE, lower);
                wall.blocks.put(BASE.up(), join(upper, lower, wall.at(2)));
                wall.update(BASE.up(), false);
                assertEquals(depth == 8 ? BOTTOM : SINGLE, wall.at(0).get(PART));
                assertEquals(depth == 8 ? TOP : SINGLE, wall.at(1).get(PART));
                assertEquals(depth == 8 ? BASE.up() : null, partner(wall, BASE, wall.at(0)));
                assertEquals(depth != 8, inlay(wall.at(0)));
                // Turning a full panel across the run should split the arch again.
                var turned = wall.at(1).with(FACING, front.rotateYClockwise());
                wall.blocks.put(BASE.up(), join(turned, wall.at(0), wall.at(2)));
                wall.update(BASE.up(), false);
                assertEquals(SINGLE, wall.at(0).get(PART));
                assertEquals(SINGLE, wall.at(1).get(PART));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"georgian", "gothic"})
    void onlyTheTwoPartsOfThisArchShareInlay(String style) {
        var panel = panel("walnut", style);
        var wall = new Wall();
        wall.blocks.put(BASE, panel.getDefaultState().with(INLAY, false));
        wall.blocks.put(BASE.east(), panel.getDefaultState());
        assertNull(partner(wall, BASE, wall.at(0)));
        for (int height = 2; height <= 6; height++) {
            wall.place(height - 1, panel, true);
            int foot = height - 2, head = height - 1;
            assertEquals(BASE.up(head), partner(wall, BASE.up(foot), wall.at(foot)));
            assertEquals(BASE.up(foot), partner(wall, BASE.up(head), wall.at(head)));
            for (int y = 0; y < foot; ++y) assertNull(partner(wall, BASE.up(y), wall.at(y)));
            assertFalse(inlay(wall.at(foot)));
            assertFalse(inlay(wall.at(head)));
        }
        // Inserting a new foot under an existing single also retains its inlay.
        var other = new Wall();
        other.blocks.put(BASE.up(), panel.getDefaultState().with(INLAY, false));
        other.place(0, panel, false);
        assertFalse(inlay(other.at(0)));
        assertFalse(inlay(other.at(1)));
    }

    @Test
    void sneakingWithBothHandsEmptyAtEitherFaceOfACarvedPanelTogglesIt() {
        var empty = ItemStack.EMPTY;
        var stick = new ItemStack(Items.DEBUG_STICK);
        for (var panel : Oikos.PANELLING) {
            for (var state : panel.getStateManager().getStates()) {
                for (var face : Direction.values()) {
                    var part = state.get(PART);
                    boolean target = state.contains(INLAY) && face.getAxis() == state.get(FACING).getAxis()
                            && (panel.style().equals("gothic") || part != DADO && part != EXTRA);
                    assertEquals(target, canToggle(state, face, true, empty, empty));
                    assertFalse(canToggle(state, face, false, empty, empty));
                    assertFalse(canToggle(state, face, true, stick, empty));
                    assertFalse(canToggle(state, face, true, empty, stick));
                }
            }
        }
    }

    private static final class Wall implements BlockView {
        private final Map<BlockPos, BlockState> blocks = new HashMap<>();

        BlockState at(int y) {
            return getBlockState(BASE.up(y));
        }

        void place(int y, PanellingBlock panel, boolean upwards) {
            var pos = BASE.up(y);
            blocks.put(pos, panel.placement(this, pos, upwards ? Direction.UP : Direction.DOWN,
                    Direction.SOUTH, Vec3d.ofCenter(pos), false));
            update(pos, upwards);
        }

        void remove(int y, boolean upwards) {
            var pos = BASE.up(y);
            blocks.remove(pos);
            update(pos, upwards);
        }

        // Only changed neighbours can propagate another update. A full sweep
        // would mask stale parts left behind after a split or insertion.
        private void update(BlockPos pos, boolean upwards) {
            var queue = new ArrayDeque<BlockPos>();
            queue.add(pos);
            int updates = 0;
            while (!queue.isEmpty()) {
                assertTrue(++updates < 32, "Panel updates did not converge");
                var changed = queue.remove();
                var first = upwards ? Direction.UP : Direction.DOWN;
                for (var side : List.of(first, first.getOpposite())) {
                    var p = changed.offset(side);
                    var old = getBlockState(p);
                    if (!(old.getBlock() instanceof PanellingBlock)) continue;
                    var next = join(old, getBlockState(p.down()), getBlockState(p.up()));
                    if (old != next) {
                        blocks.put(p, next);
                        queue.add(p);
                    }
                }
            }
        }

        void expect(int mask) {
            for (int y = 0; y < 7; ++y) {
                if ((mask & (1 << y)) == 0) {
                    assertTrue(at(y).isAir());
                    continue;
                }
                int bottom = y, top = y;
                while (bottom > 0 && (mask & (1 << (bottom - 1))) != 0) bottom--;
                while ((mask & (1 << (top + 1))) != 0) top++;
                Part expected;
                if (top == bottom) expected = SINGLE;
                else if (top == bottom + 1) expected = y == bottom ? BOTTOM : TOP;
                else if (y == bottom) expected = DADO;
                else if (y == top) expected = CROWN;
                else expected = y == top - 1 ? MIDDLE : EXTRA;
                assertEquals(expected, at(y).get(PART));
            }
        }

        public int getBottomY() { return -64; }
        public int getHeight() { return 384; }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
    }
}
