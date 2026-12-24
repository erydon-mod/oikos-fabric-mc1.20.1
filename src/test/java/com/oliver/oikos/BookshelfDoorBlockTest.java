package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.oliver.oikos.BookshelfDoorBlock.*;
import static net.minecraft.block.HorizontalFacingBlock.FACING;
import static net.minecraft.state.property.Properties.OPEN;
import static org.junit.jupiter.api.Assertions.*;

class BookshelfDoorBlockTest {
    private static final BlockPos ORIGIN = new BlockPos(-16, 64, 15);
    private static BlockState oak, walnut, ordinary;

    @BeforeAll
    static void registeredDoors() {
        BookshelfBlockTest.registerFurniture();
        oak = state("oak_leather_bookshelf_door");
        walnut = state("walnut_leather_bookshelf_door");
        ordinary = state("oak_leather_bookshelf");
    }

    private static BlockState state(String path) {
        return Registries.BLOCK.get(new Identifier("oikos", path)).getDefaultState();
    }

    @Test
    void openAndCloseAnIrregularPanelAcrossSignedChunkEdgesWithoutMovingAdjacentShelves() {
        for (Direction front : Direction.Type.HORIZONTAL) {
            var side = front.rotateYClockwise();
            var closed = oak.with(FACING, front);
            var reversed = closed.with(FACING, front.getOpposite());
            var wall = new Wall();
            // A hollow rectangle with a projecting cell. Alternate the placement direction.
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y < 4; y++) {
                    if (Math.abs(x) == 2 || y == 0 || y == 3) {
                        wall.blocks.put(ORIGIN.offset(side, x).up(y), ((x + y) & 1) == 0 ? closed : reversed);
                    }
                }
            }
            BlockPos tip = ORIGIN.offset(side, 3).up(2);
            wall.blocks.put(tip, reversed);
            // Lowest Y wins, then lowest Z or X along that row, even with an overhang.
            var low = front.getAxis() == Direction.Axis.Z ? Direction.WEST : Direction.NORTH;
            var anchor = ORIGIN.offset(low, 2);
            wall.blocks.put(anchor, reversed);
            wall.blocks.put(anchor.up().offset(low), closed);
            var panel = Map.copyOf(wall.blocks);
            wall.blocks.put(ORIGIN.up(), ordinary.with(FACING, front));
            wall.blocks.put(ORIGIN.down(), walnut.with(FACING, front));
            wall.blocks.put(ORIGIN.up(4), closed.with(FACING, side));
            wall.blocks.put(ORIGIN.offset(front), closed);
            wall.blocks.put(ORIGIN.offset(front.getOpposite()), reversed);
            wall.blocks.put(ORIGIN.offset(side, 4).up(3), closed); // Diagonal contact only.
            var before = Map.copyOf(wall.blocks);
            assertFalse(togglePanel(wall, ORIGIN.up()));
            var swing = reversed.get(FACING);
            for (var clicked : List.of(ORIGIN, tip)) {
                assertTrue(togglePanel(wall, clicked));
                before.forEach((pos, state) -> {
                    var actual = wall.state(pos);
                    if (panel.containsKey(pos)) {
                        assertSame(state.with(OPEN, true).with(SWING_BACK, state.get(FACING) != swing), actual);
                        assertEquals(swing, openingSide(actual));
                    } else {
                        assertSame(state, actual, pos::toString);
                    }
                });
                assertTrue(togglePanel(wall, anchor));
                assertEquals(before, wall.blocks);
            }
            assertEquals(4 * panel.size(), wall.writes);
        }
    }

    @Test
    void placementInheritsOnlyMatchingDoorFacingsInDownUpLeftRightOrder() {
        for (Direction front : Direction.Type.HORIZONTAL) {
            var placed = oak.with(FACING, front);
            var reversed = placed.with(FACING, front.getOpposite());
            var left = ORIGIN.offset(front.rotateYClockwise());
            var right = ORIGIN.offset(front.rotateYCounterclockwise());
            var wall = new Wall();
            wall.blocks.put(ORIGIN.down(), ordinary.with(FACING, front.getOpposite()));
            wall.blocks.put(ORIGIN.up(), walnut.with(FACING, front.getOpposite()));
            wall.blocks.put(left, oak.with(FACING, front.rotateYClockwise()));
            wall.blocks.put(ORIGIN.offset(front), reversed);
            assertSame(placed, alignPlacement(placed, wall, ORIGIN));

            // Add neighbours in reverse priority. Only the facing is inherited from an open door.
            wall.blocks.put(right, reversed.with(OPEN, true).with(SWING_BACK, true));
            assertSame(reversed, alignPlacement(placed, wall, ORIGIN));
            wall.blocks.put(left, placed);
            assertSame(placed, alignPlacement(placed, wall, ORIGIN));
            wall.blocks.put(ORIGIN.up(), reversed);
            assertSame(reversed, alignPlacement(placed, wall, ORIGIN));
            wall.blocks.put(ORIGIN.down(), placed);
            assertSame(placed, alignPlacement(placed, wall, ORIGIN));
        }
    }

    @Test
    void differentBindingsInTheSameWoodKeepIndependentFacingsFramesAndPanels() {
        for (String wood : List.of("oak", "walnut")) {
            var leather = state(wood + "_leather_bookshelf_door").with(FACING, Direction.NORTH);
            var tawed = state(wood + "_alum_tawed_bookshelf_door").with(FACING, Direction.SOUTH);
            var wall = new Wall();
            var beside = ORIGIN.east();
            wall.blocks.put(ORIGIN, leather);
            assertSame(tawed, alignPlacement(tawed, wall, beside));
            wall.blocks.put(beside, tawed);
            assertSame(leather, alignPlacement(leather, wall, ORIGIN));
            assertSame(tawed, alignPlacement(tawed.with(FACING, Direction.NORTH), wall, beside.up()));
            assertFalse(samePanel(leather, tawed));

            assertTrue(togglePanel(wall, beside));
            assertSame(leather, wall.state(ORIGIN));
            assertTrue(togglePanel(wall, ORIGIN));
            assertSame(tawed.with(OPEN, true), wall.state(beside));
            for (var pos : List.of(ORIGIN, beside)) {
                assertEquals(LEFT | RIGHT | TOP | BOTTOM, frameMask(wall.state(pos), wall, pos));
            }
            assertTrue(togglePanel(wall, beside));
            assertSame(leather.with(OPEN, true), wall.state(ORIGIN));
            assertSame(tawed, wall.state(beside));
        }
    }

    @Test
    void mixedOpenStatesFollowWhicheverDoorWasClicked() {
        var wall = new Wall();
        var closed = walnut.with(FACING, Direction.EAST);
        var open = walnut.with(FACING, Direction.WEST).with(OPEN, true);
        assertTrue(samePanel(open, closed));
        assertFalse(samePanel(open, ordinary));
        assertFalse(samePanel(open, oak.with(FACING, Direction.EAST)));
        for (boolean opening : List.of(true, false)) {
            wall.blocks.put(ORIGIN, closed);
            wall.blocks.put(ORIGIN.up(), open);
            assertTrue(togglePanel(wall, opening ? ORIGIN : ORIGIN.up()));
            assertSame(closed.with(OPEN, opening), wall.state(ORIGIN));
            assertSame(open.with(OPEN, opening).with(SWING_BACK, opening), wall.state(ORIGIN.up()));
        }
    }

    @Test
    void largePanelHasNoSmallSizeOrRecursionLimitAndStopsAtWorldHeight() {
        var wall = new Wall();
        var door = oak.with(FACING, Direction.NORTH);
        for (int x = -128; x <= 128; x++) {
            for (int y = -64; y <= -32; y++) wall.blocks.put(new BlockPos(x, y, 16), door);
        }
        assertTrue(togglePanel(wall, new BlockPos(128, -64, 16)));
        assertTrue(wall.blocks.values().stream().allMatch(BookshelfDoorBlock::isOpen));
        assertTrue(togglePanel(wall, new BlockPos(-128, -32, 16)));
        assertTrue(wall.blocks.values().stream().allMatch(s -> s == door));
        assertEquals(2 * 257 * 33, wall.writes);
        var highest = new BlockPos(0, 319, 0);
        wall.blocks.put(highest, door);
        assertTrue(togglePanel(wall, highest));
    }

    @Test
    void toggleNeedsLoadedAndPermittedCellsAndCannotCloseOnAnOccupant() {
        var wall = new Wall();
        var door = oak.with(FACING, Direction.NORTH);
        var end = ORIGIN.east(4);
        for (int i = 0; i <= 4; i++) wall.blocks.put(ORIGIN.east(i),
                i % 2 == 0 ? door : door.with(FACING, Direction.SOUTH));
        var before = Map.copyOf(wall.blocks);
        wall.unloaded = ORIGIN.west();
        assertFalse(togglePanel(wall, end));
        wall.unloaded = null;
        wall.denied = end;
        assertFalse(togglePanel(wall, ORIGIN));
        assertEquals(0, wall.writes);
        assertEquals(before, wall.blocks);

        wall.denied = null;
        wall.occupied = end;
        assertTrue(togglePanel(wall, ORIGIN.east()));
        var opened = Map.copyOf(wall.blocks);
        assertTrue(opened.values().stream().allMatch(s -> isOpen(s) && openingSide(s) == Direction.NORTH));
        assertFalse(togglePanel(wall, ORIGIN));
        assertEquals(opened, wall.blocks);
        assertEquals(5, wall.writes);
        wall.occupied = null;
        wall.failWrite = end;
        assertFalse(togglePanel(wall, ORIGIN));
        assertEquals(opened, wall.blocks, "a failed write must roll the other cells back");
        wall.failWrite = null;
        assertTrue(togglePanel(wall, end));
        assertEquals(before, wall.blocks);
        // A failure half-way through opening must also restore any pre-existing mixed swing.
        wall.blocks.put(ORIGIN.east(), door.with(FACING, Direction.SOUTH).with(OPEN, true));
        var mixed = Map.copyOf(wall.blocks);
        wall.failWrite = end;
        assertFalse(togglePanel(wall, ORIGIN));
        assertEquals(mixed, wall.blocks);
    }

    @Test
    void standingPlayerCanCrossATwoHighOpeningAndCloseItByTheFrameFromEitherSide() {
        for (String name : BookshelfBlockTest.SHELVES) checkPassage(state(name + "_door"));
    }

    private static void checkPassage(BlockState door) {
        for (Direction front : Direction.Type.HORIZONTAL) {
            var wall = new Wall();
            var closed = door.with(FACING, front);
            wall.blocks.put(ORIGIN, closed);
            wall.blocks.put(ORIGIN.up(), closed.with(FACING, front.getOpposite()));
            var beside = ORIGIN.offset(front).offset(front.rotateYClockwise());
            wall.blocks.put(beside, Blocks.STONE.getDefaultState());
            var center = Vec3d.ofCenter(ORIGIN);
            var hit = closed.getOutlineShape(wall, ORIGIN).raycast(center.offset(front, 1),
                    center.offset(front.getOpposite(), 1), ORIGIN);
            assertNotNull(hit);
            assertEquals(front, hit.getSide());
            assertTrue(togglePanel(wall, hit.getBlockPos()));

            var lower = wall.state(ORIGIN);
            var upper = wall.state(ORIGIN.up());
            assertEquals(front, openingSide(lower));
            assertEquals(front, openingSide(upper));
            var frame = VoxelShapes.union(lower.getCollisionShape(wall, ORIGIN),
                    upper.getCollisionShape(wall, ORIGIN.up()).offset(0, 1, 0));
            // Sweep the full passage in both directions, including close to each jamb.
            double foot = 3 / 64.0, halfWidth = .6f / 2;
            for (double across : new double[]{.5 - .14, .5, .5 + .14}) {
                double min = across - halfWidth, max = across + halfWidth;
                var passage = front.getAxis() == Direction.Axis.Z
                        ? VoxelShapes.cuboid(min, foot, -1, max, foot + 1.8f, 2)
                        : VoxelShapes.cuboid(-1, foot, min, 2, foot + 1.8f, max);
                assertFalse(VoxelShapes.matchesAnywhere(frame, passage, BooleanBiFunction.AND));
            }
            // The free jamb stays reachable from either side after the pull swings away.
            var jamb = center.offset(front.rotateYCounterclockwise(), 30.5 / 64.0);
            wall.occupied = ORIGIN.offset(front); // Outside the opening, close to the leaf.
            for (var side : List.of(front.getOpposite(), front)) {
                if (side == front) assertTrue(togglePanel(wall, ORIGIN.up()));
                assertSame(lower, wall.state(ORIGIN));
                assertSame(upper, wall.state(ORIGIN.up()));
                var target = wall.state(ORIGIN).getOutlineShape(wall, ORIGIN).raycast(
                        jamb.offset(side, 1), jamb.offset(side.getOpposite(), 1), ORIGIN);
                assertNotNull(target);
                assertEquals(side, target.getSide());
                assertTrue(togglePanel(wall, target.getBlockPos()));
                assertSame(closed, wall.state(ORIGIN));
                assertSame(closed.with(FACING, front.getOpposite()), wall.state(ORIGIN.up()));
            }
            assertSame(Blocks.STONE.getDefaultState(), wall.state(beside));
            assertEquals(8, wall.writes);
        }
    }

    @Test
    void narrowDoorsHingeOnTheFixedLeftAndWideDoorsKeepBothOuterLeaves() {
        assertEquals(58 / 64.0, DoorSwing.NARROW.width);
        assertEquals(0, DoorSwing.NARROW.cos, 1e-8);
        assertEquals(1, DoorSwing.NARROW.sin, 1e-8);
        assertEquals(.25, DoorSwing.DEPTH);
        for (Direction front : Direction.Type.HORIZONTAL) {
            var left = front.rotateYClockwise();
            var right = left.getOpposite();
            for (boolean back : List.of(false, true)) {
                var open = oak.with(FACING, front).with(OPEN, true).with(SWING_BACK, back);
                var neighbour = open.with(FACING, front.getOpposite()).with(SWING_BACK, !back);
                var outward = back ? front.getOpposite() : front;
                var ends = Map.of(LEFT, left, RIGHT, right, TOP, Direction.UP, BOTTOM, Direction.DOWN);
                for (int mask = 0; mask < 16; mask++) {
                    var wall = new Wall();
                    wall.blocks.put(ORIGIN, open);
                    for (var end : ends.entrySet()) {
                        if ((mask & end.getKey()) == 0) wall.blocks.put(ORIGIN.offset(end.getValue()), neighbour);
                    }
                    assertEquals(mask, frameMask(open, wall, ORIGIN));
                    var shape = open.getCollisionShape(wall, ORIGIN);
                    var outline = open.getOutlineShape(wall, ORIGIN);
                    var culling = open.getCullingShape(wall, ORIGIN);
                    var axis = front.getAxis();
                    for (var dimension : Direction.Axis.values()) {
                        assertTrue(culling.getMin(dimension) >= 0 && culling.getMax(dimension) <= 1);
                        assertTrue(outline.getMin(dimension) >= -.5 && outline.getMax(dimension) <= 1.5);
                    }
                    boolean leaves = (mask & (LEFT | RIGHT)) != 0;
                    for (var geometry : List.of(shape, outline)) {
                        assertEquals(leaves && outward.getDirection() == Direction.AxisDirection.NEGATIVE,
                                geometry.getMin(axis) < 0);
                        assertEquals(leaves && outward.getDirection() == Direction.AxisDirection.POSITIVE,
                                geometry.getMax(axis) > 1);
                    }
                    boolean single = (mask & (LEFT | RIGHT)) == (LEFT | RIGHT);
                    var swing = single ? DoorSwing.NARROW : DoorSwing.WIDE;
                    if (single) {
                        double projection = outward.getDirection() == Direction.AxisDirection.POSITIVE
                                ? shape.getMax(axis) - 1 : -shape.getMin(axis);
                        assertEquals(58 / 64.0, projection, 1e-8);
                    }
                    for (var jamb : List.of(left, right)) {
                        // A single leaf hinges on the left viewed from the fixed swing side.
                        boolean present = single ? jamb == outward.rotateYClockwise()
                                : (mask & (jamb == left ? LEFT : RIGHT)) != 0;
                        for (double fraction : new double[]{.5, .96}) {
                            // Tips are physical but beyond the server's allowed interaction bounds.
                            double s = swing.width * fraction, t = DoorSwing.DEPTH / 2;
                            double projection = swing.sin * s + swing.cos * t;
                            var point = Vec3d.ofCenter(ORIGIN)
                                    .offset(jamb, .5 - (3 / 64.0 + swing.cos * s - swing.sin * t))
                                    .offset(outward, .5 + projection);
                            var from = point.offset(outward, .01);
                            var to = point.offset(outward.getOpposite(), .01);
                            assertEquals(present, shape.raycast(from, to, ORIGIN) != null);
                            assertEquals(present && projection < .5, outline.raycast(from, to, ORIGIN) != null);
                            assertNull(culling.raycast(from, to, ORIGIN));
                        }
                    }
                }
            }
        }
    }

    @Test
    void bothSidesOfTheClosedPanelAndEveryOpenFrameMaskHaveMatchingHitAndCollisionShapes() {
        for (Direction front : Direction.Type.HORIZONTAL) {
            var closed = walnut.with(FACING, front);
            var open = closed.with(OPEN, true);
            var wall = new Wall();
            wall.blocks.put(ORIGIN, closed);
            var center = Vec3d.ofCenter(ORIGIN);
            assertTrue(Block.isShapeFullCube(closed.getCollisionShape(wall, ORIGIN)));
            assertTrue(closed.isSolidBlock(wall, ORIGIN));
            assertEquals(15, closed.getOpacity(wall, ORIGIN));
            checkRays(closed.getOutlineShape(wall, ORIGIN), front, center, true);

            var ends = Map.of(LEFT, front.rotateYClockwise(), RIGHT, front.rotateYCounterclockwise(),
                    TOP, Direction.UP, BOTTOM, Direction.DOWN);
            wall.blocks.put(ORIGIN, open);
            assertFalse(open.isOpaque());
            assertFalse(open.isReplaceable());
            assertFalse(open.canReplace(null));
            var stone = ORIGIN.offset(front);
            wall.blocks.put(stone, Blocks.STONE.getDefaultState());
            for (int mask = 0; mask < 16; mask++) {
                for (var end : ends.entrySet()) {
                    wall.blocks.put(ORIGIN.offset(end.getValue()), (mask & end.getKey()) == 0
                            ? open.with(FACING, front.getOpposite()).with(SWING_BACK, true) : closed);
                }
                assertEquals(mask, frameMask(open, wall, ORIGIN));
                assertTrue(Block.shouldDrawSide(wall.state(stone), wall, stone, front.getOpposite(), ORIGIN));
                assertFalse(open.isSolidBlock(wall, ORIGIN));
                assertEquals(0, open.getOpacity(wall, ORIGIN));
                var outline = open.getOutlineShape(wall, ORIGIN);
                var collision = open.getCollisionShape(wall, ORIGIN);
                var culling = open.getCullingShape(wall, ORIGIN);
                for (var shape : List.of(outline, collision, culling)) {
                    assertEquals(mask == 0, shape.isEmpty());
                    checkRays(shape, front, center, false);
                    for (var end : ends.entrySet()) {
                        checkRays(shape, front, center.offset(end.getValue(), 31 / 64.0), (mask & end.getKey()) != 0);
                    }
                }
                // The pull is on the moving leaf. No invisible target stays beside either jamb.
                for (var edge : List.of(ends.get(LEFT), ends.get(RIGHT))) {
                    var oldPull = center.offset(edge, 28 / 64.0).offset(Direction.UP, 22 / 64.0);
                    checkRays(outline, front, oldPull, false);
                    checkRays(collision, front, oldPull, false);
                }
            }
        }
    }

    private static void checkRays(VoxelShape shape, Direction front, Vec3d point, boolean hit) {
        for (var side : List.of(front, front.getOpposite())) {
            // Stay inside the frame, independently of any outward-projecting leaves.
            var result = shape.raycast(point.offset(side, .495), point.offset(side.getOpposite(), .495), ORIGIN);
            assertEquals(hit, result != null, () -> side + " at " + point + " in " + shape);
        }
    }

    /** In-memory block and permission queries. The production code performs the entire traversal. */
    private static final class Wall implements PanelAccess, BlockView {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        BlockPos unloaded, denied, occupied, failWrite;
        int writes;

        public int getBottomY() { return -64; }
        public int getHeight() { return 384; }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public FluidState getFluidState(BlockPos pos) { return state(pos).getFluidState(); }
        public BlockState getBlockState(BlockPos pos) { return state(pos); }
        public boolean inBounds(BlockPos pos) { return !isOutOfHeightLimit(pos); }
        public boolean loaded(BlockPos pos) { return !pos.equals(unloaded); }
        public boolean mayModify(BlockPos pos) { return !pos.equals(denied); }
        public boolean occupied(BlockPos pos) { return pos.equals(occupied); }

        public BlockState state(BlockPos pos) {
            assertTrue(inBounds(pos) && loaded(pos), pos::toString);
            return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState());
        }

        public boolean set(BlockPos pos, BlockState state) {
            if (pos.equals(failWrite)) return false;
            writes++;
            blocks.put(pos.toImmutable(), state);
            return true;
        }
    }
}
