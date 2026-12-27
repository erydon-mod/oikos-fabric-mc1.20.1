package com.oliver.oikos;

import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.BlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.oliver.oikos.FourPosterBedBlock.*;
import static org.junit.jupiter.api.Assertions.*;

class BedroomBlockTest {
    @BeforeAll
    static void register() {
        BookshelfBlockTest.registerFurniture();
    }

    private static final class Room implements BlockView {
        private final Map<BlockPos, BlockState> blocks = new HashMap<>();

        public int getBottomY() { return -64; }
        public int getHeight() { return 384; }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState()); }

        // Propagate shape updates to the rest of a bed when one cell changes.
        boolean put(BlockPos pos, BlockState state) {
            if (getBlockState(pos) == state) return false;
            if (state.isAir()) blocks.remove(pos);
            else blocks.put(pos, state);
            for (var side : Direction.values()) {
                var near = pos.offset(side);
                var next = getBlockState(near);
                if (next.isAir()) continue;
                put(near, next.getStateForNeighborUpdate(side.getOpposite(), state, null, near, pos));
            }
            return true;
        }

        // Intercept the small WorldAccess surface used for a staged placement.
        int notifications;

        WorldAccess world(BlockPos reject) {
            return (WorldAccess) Proxy.newProxyInstance(Room.class.getClassLoader(),
                    new Class<?>[]{WorldAccess.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "getBlockState" -> getBlockState((BlockPos) args[0]);
                        case "setBlockState" -> {
                            var at = (BlockPos) args[0];
                            int flags = (int) args[2];
                            assertTrue((flags & Block.FORCE_STATE) != 0);
                            assertEquals(0, flags & Block.NOTIFY_NEIGHBORS);
                            if (at.equals(reject)) yield false;
                            var state = (BlockState) args[1];
                            if (state.isAir()) blocks.remove(at);
                            else blocks.put(at, state);
                            yield true;
                        }
                        case "updateNeighbors" -> {
                            notifications++;
                            yield null;
                        }
                        case "replaceWithStateForNeighborUpdate" -> {
                            var near = ((BlockPos) args[2]).toImmutable();
                            var adjacent = getBlockState(near);
                            if (!adjacent.isAir()) put(near, adjacent.getStateForNeighborUpdate((Direction) args[0],
                                    (BlockState) args[1], null, near, (BlockPos) args[3]));
                            yield null;
                        }
                        default -> throw new AssertionError(method);
                    });
        }

        void bed(BlockPos pos, BlockState state) {
            int count = notifications;
            assertTrue(BedroomItem.assemble(world(null), pos, state));
            assertEquals(count + 6, notifications);
        }
    }

    @Test
    void eachBedroomPieceRegistersWithTheCorrectWoodAndMatchingItem() {
        for (var wood : List.of("oak", "walnut")) for (var style : List.of("modern", "georgian", "gothic")) {
            for (var name : List.of("bedside_table", "dressing_table", "four_poster_bed")) {
                var id = new Identifier("oikos", wood + "_" + style + "_" + name);
                Block block = Registries.BLOCK.get(id);
                var piece = assertInstanceOf(BedroomFurniture.class, block);
                assertTrue(Oikos.BEDROOM.contains(piece));
                assertEquals(wood, piece.wood());
                assertEquals(style, piece.style());
                assertEquals(id.getPath(), piece.path());
                var item = assertInstanceOf(BlockItem.class, Registries.ITEM.get(id));
                assertSame(block, item.getBlock());
                if (!(block instanceof BedsideBlock)) assertInstanceOf(BedroomItem.class, item);
                for (var state : block.getStateManager().getStates()) {
                    assertEquals(BlockRenderType.MODEL, state.getRenderType());
                    for (var rotation : BlockRotation.values()) {
                        assertSame(state.with(FACING, rotation.rotate(state.get(FACING))), state.rotate(rotation));
                    }
                    for (var mirror : BlockMirror.values()) {
                        assertEquals(mirror.apply(state.get(FACING)), state.mirror(mirror).get(FACING));
                        assertSame(state, state.mirror(mirror).mirror(mirror));
                    }
                    var shape = state.getCollisionShape(new Room(), BlockPos.ORIGIN);
                    assertFalse(shape.isEmpty());
                    if (block instanceof FourPosterBedBlock bed) {
                        assertInstanceOf(BedBlock.class, block);
                        assertNull(bed.createBlockEntity(BlockPos.ORIGIN, state));
                        assertFalse(state.shouldSuffocate(new Room(), BlockPos.ORIGIN));
                        assertEquals(state.get(TYPE).getOpposite(), state.mirror(BlockMirror.FRONT_BACK).get(TYPE));
                    } else {
                        assertEquals((block instanceof BedsideBlock ? 40 : 54) / 64.0, shape.getMax(Direction.Axis.Y));
                    }
                }
            }
        }
    }

    @Test
    void adjacentBedsJoinAtEitherEndWithIndependentOccupancyAndSeparateOnBreak() {
        var origin = new BlockPos(-16, 64, 15);
        for (var furniture : Oikos.BEDROOM) {
            if (!(furniture instanceof FourPosterBedBlock bed)) continue;
            for (var facing : Direction.Type.HORIZONTAL) for (var end : BedPart.values()) for (int y = 0; y < 3; ++y) {
                var room = new Room();
                var right = facing.rotateYClockwise();
                var second = origin.offset(right);
                var first = bed.placement(room, origin, facing, Direction.UP);
                room.bed(origin, first);
                var clicked = end == BedPart.HEAD ? origin.offset(facing) : origin;
                var start = clicked.offset(right);
                var next = bed.placement(room, start, right, right);
                assertEquals(end, next.get(PART));
                assertEquals(facing, next.get(FACING));
                room.bed(start, next);
                assertEquals(12, room.blocks.size());
                assertEquals(ChestType.SINGLE, bed.placement(room, second.offset(right), facing, Direction.UP).get(TYPE));
                for (var piece : room.blocks.entrySet()) {
                    var pos = piece.getKey();
                    var state = piece.getValue();
                    assertEquals(pos.getY() - origin.getY(), state.get(SECTION));
                    var type = pos.getComponentAlongAxis(right.getAxis()) == origin.getComponentAlongAxis(right.getAxis())
                            ? ChestType.LEFT : ChestType.RIGHT;
                    assertEquals(type, state.get(TYPE));
                    // No centre post in the gap between the two sleepers.
                    if (state.get(SECTION) == 1 && state.get(PART) == BedPart.FOOT) {
                        var inside = new Vec3d(.5, .5, .5).offset(facing, -.45)
                                .offset(right, type == ChestType.LEFT ? .45 : -.45);
                        assertFalse(state.getOutlineShape(room, pos).getBoundingBoxes().stream()
                                .anyMatch(box -> box.contains(inside)));
                    }
                }
                var pillow = second.offset(facing);
                room.put(pillow, room.getBlockState(pillow).with(OCCUPIED, true));
                assertTrue(room.getBlockState(second).get(OCCUPIED));
                assertFalse(room.getBlockState(origin).get(OCCUPIED));
                room.put(clicked.up(y), Blocks.AIR.getDefaultState());
                assertEquals(6, room.blocks.size());
                assertTrue(room.getBlockState(pillow).get(OCCUPIED));
                assertTrue(room.blocks.values().stream().allMatch(s -> s.get(TYPE) == ChestType.SINGLE));
            }
        }
    }

    @Test
    void aLowCeilingStopsTheEntireBedAndAnotherFinishNeverJoins() {
        var bed = (FourPosterBedBlock) Registries.BLOCK.get(new Identifier("oikos", "oak_modern_four_poster_bed"));
        var room = new Room();
        var pos = BlockPos.ORIGIN;
        var foot = bed.placement(room, pos, Direction.NORTH, Direction.UP);
        room.put(pos.north().up(2), Blocks.STONE.getDefaultState());
        assertFalse(extensions(pos, foot, (at, piece) -> room.getBlockState(at).isAir()));
        room.put(pos.north().up(2), Blocks.AIR.getDefaultState());
        room.bed(pos, foot);
        assertEquals(ChestType.LEFT, bed.placement(room, pos.west(), Direction.NORTH, Direction.UP).get(TYPE));
        for (var piece : Oikos.BEDROOM) if (piece instanceof FourPosterBedBlock other && other != bed) {
            assertEquals(ChestType.SINGLE, other.placement(room, pos.west(), Direction.NORTH, Direction.UP).get(TYPE));
        }
    }

    @Test
    void rejectedWritesRestoreEveryReplacedCellWithoutNotifyingNeighbours() {
        var origin = BlockPos.ORIGIN;
        for (var piece : Oikos.BEDROOM) {
            if (!(piece instanceof FourPosterBedBlock || piece instanceof DressingTableBlock)) continue;
            var state = ((Block) piece).getDefaultState().with(FACING, Direction.NORTH);
            var reject = piece instanceof FourPosterBedBlock ? origin.north().up(2)
                    : origin.offset(DressingTableBlock.towardsCentre(state));
            var room = new Room();
            room.blocks.put(origin, Blocks.GRASS.getDefaultState());
            var before = Map.copyOf(room.blocks);
            assertFalse(BedroomItem.assemble(room.world(reject), origin, state));
            assertEquals(before, room.blocks);
            assertEquals(0, room.notifications);
        }
    }

    @Test
    void everyChairCentresAndClearsTheEntireDressingTableThroughoutItsSlide() {
        var pos = BlockPos.ORIGIN;
        for (var furniture : Oikos.BEDROOM) {
            if (!(furniture instanceof DressingTableBlock table)) continue;
            for (var front : Direction.Type.HORIZONTAL) for (var half : DoorHinge.values()) {
                var room = new Room();
                var desk = table.getDefaultState().with(FACING, front).with(DressingTableBlock.HALF, half);
                var side = DressingTableBlock.towardsCentre(desk);
                var other = pos.offset(side);
                var mate = desk.cycle(DressingTableBlock.HALF);
                assertTrue(BedroomItem.assemble(room.world(null), pos, desk));
                assertSame(mate, room.getBlockState(other));
                assertEquals(2, room.notifications);
                assertEquals(mate.get(DressingTableBlock.HALF), desk.mirror(BlockMirror.LEFT_RIGHT).get(DressingTableBlock.HALF));
                var base = pos.offset(front);
                for (var chair : Oikos.CHAIRS) {
                    var seat = chair.placement(room, base, side, front);
                    var upper = seat.with(ChairBlock.HALF, DoubleBlockHalf.UPPER);
                    assertEquals(front.getOpposite(), seat.get(FACING));
                    assertTrue(ChairBlock.canTuck(room, base, seat));
                    float offset = half == DoorHinge.LEFT ? .5f : -.5f;
                    assertEquals(offset, ChairBlock.lateral(room, base, seat));
                    assertEquals(offset, ChairBlock.lateral(room, base.up(), upper));
                    float slide = ChairBlock.travel(seat.cycle(ChairBlock.TUCKED));
                    for (var box : seat.getCollisionShape(room, base).getBoundingBoxes()) {
                        var sweep = box.offset(base).stretch(-front.getOffsetX() * slide, 0, -front.getOffsetZ() * slide);
                        for (var at : List.of(pos, other)) {
                            var tableShape = room.getBlockState(at).getCollisionShape(room, at);
                            assertFalse(tableShape.getBoundingBoxes().stream().anyMatch(b -> sweep.intersects(b.offset(at))),
                                    () -> chair.path() + " overlaps " + table.path());
                        }
                    }
                    room.put(base.offset(side).up(), Blocks.STONE.getDefaultState());
                    assertFalse(ChairBlock.canTuck(room, base, seat));
                    assertEquals(0, ChairBlock.lateral(room, base.up(), upper));
                    room.put(base.offset(side).up(), Blocks.AIR.getDefaultState());
                }
                room.put(pos, Blocks.AIR.getDefaultState());
                assertTrue(room.blocks.isEmpty());
            }
        }
    }
}
