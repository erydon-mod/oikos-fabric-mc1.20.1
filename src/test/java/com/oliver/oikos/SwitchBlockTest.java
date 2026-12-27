package com.oliver.oikos;

import com.oliver.oikos.client.DoorTargeting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.oliver.oikos.SwitchBlock.*;
import static org.junit.jupiter.api.Assertions.*;

class SwitchBlockTest {
    private static final BlockPos WALL = new BlockPos(-16, 71, 15);

    @BeforeAll
    static void register() {
        BookshelfBlockTest.registerFurniture();
    }

    @Test
    void plateOwnsItsDataAcrossMechanicalClicksWithoutBroadcastingIt() {
        var data = new SwitchData("Evening reading", List.of(WALL.up(), WALL.south()), new Identifier("overworld"));
        assertEquals(List.of("georgian", "gothic", "modern"), Oikos.SWITCHES.stream().map(SwitchBlock::style).toList());
        for (var block : Oikos.SWITCHES) {
            var item = assertInstanceOf(SwitchItem.class, block.asItem());
            assertEquals(1, item.getMaxCount());
            var state = block.getDefaultState();
            assertFalse(state.get(PRESSED));
            assertTrue(state.hasBlockEntity());
            var plate = block.createBlockEntity(WALL, state);
            assertSame(Oikos.SWITCH_ENTITY, plate.getType());
            assertNull(plate.data());
            plate.setData(data);
            assertTrue(plate.toInitialChunkDataNbt().isEmpty());
            var after = block.createBlockEntity(WALL, state.cycle(PRESSED));
            after.readNbt(plate.createNbt());
            assertEquals(data, after.data());
            var stack = item.getDefaultStack();
            after.data().write(stack);
            assertEquals(data, SwitchData.read(stack));
            assertEquals(data.name(), stack.getName().getString());
            after.readNbt(new NbtCompound());
            assertNull(after.data());
        }
    }

    @Test
    void targetTracksBothSidesOfEachPanelEvenWhenTheRayMissesTheOwnerCell() {
        var world = new Wall();
        var air = Blocks.AIR.getDefaultState();
        for (var block : Oikos.SWITCHES) for (var front : Direction.Type.HORIZONTAL) {
            var state = block.getDefaultState().with(FACING, front);
            var owner = WALL.offset(front);
            world.blocks.put(owner, state);
            assertTrue(state.getCollisionShape(world, owner).isEmpty());
            assertSame(state, state.getStateForNeighborUpdate(front, air, null, owner, owner.offset(front)));
            assertTrue(state.getStateForNeighborUpdate(front.getOpposite(), air, null, owner, WALL).isAir());
            for (var panel : Oikos.PANELLING) for (int layers = 1; layers <= 8; layers++) {
                for (var growth : List.of(front, front.getOpposite())) {
                    var backing = panel.getDefaultState().with(FACING, growth).with(PanellingBlock.LAYERS, layers);
                    world.blocks.put(WALL, backing);
                    assertSame(state, state.getStateForNeighborUpdate(front.getOpposite(), backing, null, owner, WALL));
                    var shape = state.getOutlineShape(world, owner);
                    assertSame(shape, state.cycle(PRESSED).getOutlineShape(world, owner));
                    double inset = PictureLightBlock.inset(world, owner, state);
                    assertTrue(inset > (front == growth ? 1 - layers/8.0 : 0));
                    var point = Vec3d.ofCenter(WALL).offset(front, .5 - inset + 1/64.);
                    assertTrue(shape.getBoundingBox().offset(owner).contains(point));
                    var across = front.rotateYClockwise();
                    var eye = point.offset(across, -1.5);
                    var end = point.offset(across, 1.5);
                    var miss = BlockHitResult.createMissed(end, across, BlockPos.ofFloored(end));
                    var hit = DoorTargeting.pick(world, eye, miss, null);
                    assertEquals(HitResult.Type.BLOCK, hit.getType());
                    assertEquals(owner, hit.getBlockPos());
                    assertEquals(WALL, BlockPos.ofFloored(hit.getPos()));
                    assertEquals(owner, BlockPos.ofFloored(DoorTargeting.interactionHit(world, hit).getPos()));

                    // The flat panel outline is in front of a recessed rocker.
                    // The pick must reach the real plate from this face only.
                    var outside = point.offset(front, 2);
                    var through = point.offset(front, -2);
                    var panelBox = backing.getOutlineShape(world, WALL);
                    var wallHit = panelBox.raycast(outside, through, WALL);
                    var picked = DoorTargeting.pick(world, outside, wallHit, null, 3);
                    assertEquals(owner, picked.getBlockPos());
                    var expected = shape.raycast(outside, through, owner);
                    assertNotNull(expected);
                    assertEquals(0, expected.getPos().distanceTo(picked.getPos()), 1e-6);
                    assertEquals(owner, BlockPos.ofFloored(DoorTargeting.interactionHit(world, picked).getPos()));
                    var reverse = panelBox.raycast(through, outside, WALL);
                    assertEquals(WALL, DoorTargeting.pick(world, through, reverse, null, 3).getBlockPos());
                    double reach = outside.distanceTo(wallHit.getPos()) + .001;
                    if (outside.distanceTo(picked.getPos()) > reach) {
                        assertEquals(WALL, DoorTargeting.pick(world, outside, wallHit, null, reach).getBlockPos());
                    }
                }
            }
            world.blocks.clear();
        }
    }

    @Test
    void surveyStopsAtClosedDoorsAndThinPartitionsButSeesThroughOpenDoors() {
        var world = new Wall();
        var eye = WALL.north(3);
        var lamp = WALL.south(4);
        var door = net.minecraft.registry.Registries.BLOCK.get(new Identifier("oikos", "oak_leather_bookshelf_door"))
                .getDefaultState();
        for (var state : List.of(door, Blocks.GLASS_PANE.getDefaultState(), Blocks.GLASS.getDefaultState(),
                Oikos.CABINETS.get(0).getDefaultState(), Oikos.PANELLING.get(0).getDefaultState(),
                Oikos.COFFERS.get(0).getDefaultState(), Blocks.OAK_PLANKS.getDefaultState())) {
            world.blocks.put(WALL, state);
            assertTrue(SwitchSurvey.visible(world, eye, WALL));
            assertFalse(SwitchSurvey.visible(world, eye, lamp));
            assertFalse(SwitchSurvey.visible(world, lamp, eye));
        }
        world.blocks.put(WALL, door.with(BookshelfDoorBlock.OPEN, true));
        assertTrue(SwitchSurvey.visible(world, eye, lamp));
        world.blocks.put(WALL, Oikos.SWITCHES.get(0).getDefaultState());
        assertTrue(SwitchSurvey.visible(world, lamp, eye));
    }

    private static final class Wall implements BlockView {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        public int getBottomY() { return -64; }
        public int getHeight() { return 384; }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
    }
}
