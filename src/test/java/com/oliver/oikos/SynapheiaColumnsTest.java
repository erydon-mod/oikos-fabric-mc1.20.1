package com.oliver.oikos;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static com.oliver.oikos.CabinetBlock.*;
import static org.junit.jupiter.api.Assertions.*;

class SynapheiaColumnsTest {
    private static final BlockPos BASE = new BlockPos(-17, -50, 15);

    @BeforeAll
    static void register() {
        BookshelfBlockTest.registerFurniture();
    }

    @Test
    void pastedCabinetsPairAtTheTopAcrossSectionsWithoutMovingDisplays() {
        for (var cabinet : Oikos.CABINETS) {
            var world = new Edits();
            for (int i = 63; i >= 0; i--) {
                var state = cabinet.getDefaultState().with(DISPLAY, i % 10).with(OPEN, i % 3 == 0);
                if (state.contains(INLAY)) state = state.with(INLAY, i % 2 == 0);
                world.paste(BASE.up(i), state);
            }
            world.finish();
            // A full render-time scan to the foot of each of these 64 cabinets
            // would read at least 1+...+64=2080 cells for each remesh.
            assertEquals(69, world.reads);
            for (int i = 0; i < 64; i++) {
                var s = world.getBlockState(BASE.up(i));
                assertEquals(switch (i) {
                    case 0 -> Part.BASE;
                    case 62 -> Part.MIDDLE;
                    case 63 -> Part.CROWN;
                    default -> Part.EXTRA;
                }, s.get(PART));
                assertEquals(i % 10, displayId(s));
                int front = i == 62 ? 63 : i;
                assertEquals(front % 3 == 0, s.get(OPEN));
                if (s.contains(INLAY)) assertEquals(front % 2 == 0, inlay(s));
            }
            world.paste(BASE.up(7), Blocks.AIR.getDefaultState());
            world.finish();
            assertEquals(Part.EXTRA, world.getBlockState(BASE.up(4)).get(PART));
            assertEquals(Part.MIDDLE, world.getBlockState(BASE.up(5)).get(PART));
            assertEquals(Part.CROWN, world.getBlockState(BASE.up(6)).get(PART));
            assertEquals(Part.BASE, world.getBlockState(BASE.up(8)).get(PART));
            assertEquals(Part.EXTRA, world.getBlockState(BASE.up(9)).get(PART));
            assertTrue(world.getBlockState(BASE.up(5)).get(OPEN));
            assertEquals(5, displayId(world.getBlockState(BASE.up(5))));
            assertEquals(6, displayId(world.getBlockState(BASE.up(6))));
            assertEquals(9, displayId(world.getBlockState(BASE.up(9))));

            // Pasting just the missing cell must dissolve the lower pair and
            // preserve the displayed objects, even in its former crown.
            world.paste(BASE.up(7), cabinet.getDefaultState().with(DISPLAY, 7));
            world.finish();
            for (int i = 5; i <= 8; i++) {
                var state = world.getBlockState(BASE.up(i));
                assertEquals(Part.EXTRA, state.get(PART));
                assertEquals(i, displayId(state));
            }
            assertEquals(Part.CROWN, world.getBlockState(BASE.up(63)).get(PART));
        }
    }

    @Test
    void stalePairsRegroupAcrossTheWorldLimitsAndASectionBoundary() {
        var world = new Edits();
        var cabinet = Oikos.CABINETS.stream().filter(c -> c.style().equals("georgian")).findFirst().orElseThrow();
        var upper = cabinet.getDefaultState().with(PART, Part.UPPER).with(DISPLAY, 2)
                .with(OPEN, true).with(INLAY, false);
        var lower = cabinet.getDefaultState().with(PART, Part.LOWER).with(DISPLAY, 3);
        var floor = BASE.withY(-64);
        var ceiling = BASE.withY(319);
        var seam = BASE.withY(-48);
        world.paste(floor, upper);
        world.paste(seam.down(), lower);
        world.paste(seam, upper);
        world.paste(ceiling.down(2), upper);
        world.paste(ceiling.down(), lower);
        world.paste(ceiling, upper);
        world.finish();
        assertTrue(world.reads < 30, "sparse edits must skip the untouched stretch of column");
        assertEquals(Part.SINGLE, world.getBlockState(floor).get(PART));
        assertEquals(9, displayId(world.getBlockState(floor)));
        assertEquals(Part.LOWER, world.getBlockState(seam.down()).get(PART));
        assertEquals(Part.UPPER, world.getBlockState(seam).get(PART));
        assertEquals(Part.BASE, world.getBlockState(ceiling.down(2)).get(PART));
        assertEquals(Part.MIDDLE, world.getBlockState(ceiling.down()).get(PART));
        assertEquals(Part.CROWN, world.getBlockState(ceiling).get(PART));
        assertEquals(9, displayId(world.getBlockState(ceiling.down(2))));
        for (var pos : new BlockPos[]{seam, ceiling}) {
            assertTrue(world.getBlockState(pos.down()).get(OPEN));
            assertFalse(inlay(world.getBlockState(pos.down())));
            assertEquals(3, displayId(world.getBlockState(pos.down())));
            assertEquals(9, displayId(world.getBlockState(pos)));
        }
    }

    @Test
    void panelSelectionRespectsCutsDepthAnchorsAndInlayAtWorldLimits() {
        for (var panel : Oikos.PANELLING) {
            var world = new Edits();
            var full = panel.getDefaultState().with(PanellingBlock.LAYERS, 8);
            var thin = full.with(PanellingBlock.LAYERS, 1);
            var top = BASE.withY(319);
            var bottom = BASE.withY(-64);
            for (int i = 0; i < 5; i++) {
                world.paste(top.down(i), i == 1 ? full.with(FACING, Direction.SOUTH)
                        : i == 0 && full.contains(INLAY) ? full.with(INLAY, false) : full);
            }
            world.paste(bottom, thin);
            world.paste(bottom.up(), thin.with(FACING, Direction.SOUTH));
            world.paste(bottom.up(2), full);
            world.paste(bottom.up(3), full);
            world.finish();
            assertTrue(world.reads < 25, "sparse edits must skip the untouched stretch of column");
            String[] parts = {"crown", "middle", "extra", "extra", "dado"};
            for (int i = 0; i < 5; i++) {
                assertEquals(parts[i], world.getBlockState(top.down(i)).get(PanellingBlock.PART).asString());
            }
            assertFalse(PanellingBlock.inlay(world.getBlockState(top.down())));
            assertEquals(PanellingBlock.Part.SINGLE, world.getBlockState(bottom).get(PanellingBlock.PART));
            assertEquals(PanellingBlock.Part.SINGLE, world.getBlockState(bottom.up()).get(PanellingBlock.PART));
            assertEquals(PanellingBlock.Part.BOTTOM, world.getBlockState(bottom.up(2)).get(PanellingBlock.PART));
            assertEquals(PanellingBlock.Part.TOP, world.getBlockState(bottom.up(3)).get(PanellingBlock.PART));
        }
    }

    private static final class Edits implements BlockView {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        SynapheiaColumns columns = new SynapheiaColumns(getBottomY(), getHeight());
        int reads;

        void paste(BlockPos pos, BlockState state) {
            columns.mark(pos.getX() & 15, pos.getY() - getBottomY(), pos.getZ() & 15);
            blocks.put(pos, state);
        }

        void finish() {
            reads = 0;
            columns.apply(this, new ChunkPos(BASE), (pos, state) -> assertNotSame(state, blocks.put(pos, state)));
            columns = new SynapheiaColumns(getBottomY(), getHeight());
        }

        public int getBottomY() { return -64; }
        public int getHeight() { return 384; }
        public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        public BlockState getBlockState(BlockPos pos) {
            assertTrue(pos.getY() >= getBottomY() && pos.getY() < getTopY());
            assertEquals(BASE.getX(), pos.getX());
            assertEquals(BASE.getZ(), pos.getZ());
            reads++;
            return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState());
        }
    }
}
