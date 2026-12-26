package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.function.BiConsumer;

/**
 * Select the vertical models once after a bulk edit which bypasses neighbour
 * updates. A column belongs to one chunk, even across section boundaries.
 * The saved part also controls paired doors, individual displays and inlays.
 */
public final class SynapheiaColumns {
    private final BitSet dirty = new BitSet();
    private final int bottom, height;
    private ChunkSection previous;
    private int sectionBase;

    public SynapheiaColumns(int bottom, int height) {
        this.bottom = bottom;
        this.height = height;
    }

    public static boolean grouped(BlockState state) {
        return state.getBlock() instanceof CabinetBlock || state.getBlock() instanceof PanellingBlock;
    }

    public void mark(WorldChunk chunk, ChunkSection section, int x, int y, int z) {
        if (section != previous) {
            var sections = chunk.getSectionArray();
            int index = 0;
            while (index < sections.length && sections[index] != section) index++;
            if (index == sections.length) return;
            sectionBase = index << 4;
            previous = section;
        }
        mark(x, sectionBase + y, z);
    }

    // Section-local X/Z and height above the world floor. Include both sides
    // of a cut, even when the edited cells are now air.
    void mark(int x, int level, int z) {
        int base = (z * 16 + x) * height;
        dirty.set(base + Math.max(0, level - 1), base + Math.min(height, level + 2));
    }

    public void finish(WorldChunk chunk) {
        var world = chunk.getWorld();
        apply(chunk, chunk.getPos(), (pos, state) -> world.setBlockState(pos, state,
                Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
    }

    void apply(BlockView view, ChunkPos chunk, BiConsumer<BlockPos, BlockState> write) {
        var probe = new BlockPos.Mutable();
        var run = new ArrayList<BlockState>();
        for (int bit = dirty.nextSetBit(0); bit >= 0; ) {
            int column = bit / height;
            int x = chunk.getStartX() + (column & 15), z = chunk.getStartZ() + (column >> 4);
            int first = bottom + bit % height;
            var state = view.getBlockState(probe.set(x, first, z));
            if (!grouped(state)) {
                bit = dirty.nextSetBit(bit + 1);
                continue;
            }
            while (first > bottom && matches(state, view.getBlockState(probe.setY(first - 1)))) first--;
            run.clear();
            int end = first;
            while (end < bottom + height) {
                var next = view.getBlockState(probe.setY(end));
                if (!matches(state, next)) break;
                run.add(next);
                end++;
            }
            for (int i = 0; i < run.size(); i++) {
                var old = run.get(i);
                BlockState above = i + 1 < run.size() ? run.get(i + 1) : null;
                var joined = old.getBlock() instanceof CabinetBlock
                        ? CabinetBlock.select(old, above, i > 0, above != null, i > 1, i + 2 < run.size())
                        : PanellingBlock.select(old, above, i > 0, above != null, i > 1, i + 2 < run.size());
                if (joined != old) write.accept(new BlockPos(x, first + i, z), joined);
            }
            // Skip every edited cell in this run. No repeated scans from the base.
            bit = dirty.nextSetBit(column * height + end - bottom);
        }
    }

    private static boolean matches(BlockState state, BlockState other) {
        return state.getBlock() instanceof CabinetBlock ? CabinetBlock.matches(state, other)
                : PanellingBlock.matches(state, other);
    }
}
