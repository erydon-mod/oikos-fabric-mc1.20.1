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
            var panel = Map.copyOf(wall.blocks);
            wall.blocks.put(ORIGIN.up(), ordinary.with(FACING, front));
            wall.blocks.put(ORIGIN.down(), walnut.with(FACING, front));
            wall.blocks.put(ORIGIN.up(4), closed.with(FACING, side));
            wall.blocks.put(ORIGIN.offset(front), closed);
            wall.blocks.put(ORIGIN.offset(front.getOpposite()), reversed);
            wall.blocks.put(ORIGIN.offset(side, 4).up(3), closed); // Diagonal contact only.
            var before = Map.copyOf(wall.blocks);
            assertFalse(togglePanel(wall, ORIGIN.up()));
            assertTrue(togglePanel(wall, ORIGIN));
            before.forEach((pos, state) -> assertSame(panel.containsKey(pos) ? state.with(OPEN, true) : state,
                    wall.state(pos), pos::toString));
            assertTrue(togglePanel(wall, tip));
            assertEquals(before, wall.blocks);
            assertEquals(2 * panel.size(), wall.writes);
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
            assertSame(open.with(OPEN, opening), wall.state(ORIGIN.up()));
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
        for (int i = 0; i <= 4; i++) wall.blocks.put(ORIGIN.east(i), door);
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
        assertTrue(togglePanel(wall, ORIGIN));
        var opened = Map.copyOf(wall.blocks);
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
    }

    @Test
    void standingPlayerCanCrossATwoHighOpeningAndCloseItFromTheOtherSide() {
        for (Direction front : Direction.Type.HORIZONTAL) {
            var wall = new Wall();
            var closed = oak.with(FACING, front);
            wall.blocks.put(ORIGIN, closed);
            wall.blocks.put(ORIGIN.up(), closed.with(FACING, front.getOpposite()));
            var center = Vec3d.ofCenter(ORIGIN);
            var hit = closed.getOutlineShape(wall, ORIGIN).raycast(center.offset(front, 1),
                    center.offset(front.getOpposite(), 1), ORIGIN);
            assertNotNull(hit);
            assertEquals(front, hit.getSide());
            assertTrue(togglePanel(wall, hit.getBlockPos()));

            var lower = wall.state(ORIGIN);
            var upper = wall.state(ORIGIN.up());
            var frame = VoxelShapes.union(lower.getCollisionShape(wall, ORIGIN),
                    upper.getCollisionShape(wall, ORIGIN.up()).offset(0, 1, 0));
            // Sweep a 0.6 by 1.8 player through the full depth, standing on the sill.
            double foot = 3 / 64.0;
            var passage = front.getAxis() == Direction.Axis.Z
                    ? VoxelShapes.cuboid(.2, foot, 0, .8, foot + 1.8, 1)
                    : VoxelShapes.cuboid(0, foot, .2, 1, foot + 1.8, .8);
            assertFalse(VoxelShapes.matchesAnywhere(frame, passage, BooleanBiFunction.AND));
            var edge = front.getAxis() == Direction.Axis.Z ? Direction.WEST : Direction.NORTH;
            var pull = center.offset(edge, 28 / 64.0).offset(Direction.UP, 22 / 64.0);
            var back = lower.getOutlineShape(wall, ORIGIN).raycast(pull.offset(front.getOpposite(), 1),
                    pull.offset(front, 1), ORIGIN);
            assertNotNull(back);
            assertEquals(front.getOpposite(), back.getSide());
            assertTrue(togglePanel(wall, back.getBlockPos()));
            assertSame(closed, wall.state(ORIGIN));
            assertFalse(isOpen(wall.state(ORIGIN.up())));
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
                            ? open.with(FACING, front.getOpposite()) : closed);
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
                var edge = front.getAxis() == Direction.Axis.Z ? Direction.WEST : Direction.NORTH;
                var handle = center.offset(edge, 28 / 64.0).offset(Direction.UP, 22 / 64.0);
                boolean onJamb = (mask & (edge == ends.get(LEFT) ? LEFT : RIGHT)) != 0;
                checkRays(outline, front, handle, onJamb && (mask & BOTTOM) != 0);
                checkRays(collision, front, handle, false);
            }
        }
    }

    private static void checkRays(VoxelShape shape, Direction front, Vec3d point, boolean hit) {
        for (var side : List.of(front, front.getOpposite())) {
            var result = shape.raycast(point.offset(side, 1), point.offset(side.getOpposite(), 1), ORIGIN);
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
