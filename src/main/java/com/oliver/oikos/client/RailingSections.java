package com.oliver.oikos.client;

import com.oliver.oikos.RailingBlock;
import com.oliver.oikos.SpiralStairBlock;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.chunk.WorldChunk;

/** Client-thread section hints for projecting rails and spiral stairs. No chunk loads or block
 * scans. A removal may leave a harmless extra candidate until chunk unload. */
public final class RailingSections {
    private static final LongOpenHashSet SECTIONS = new LongOpenHashSet();
    private static BlockView owner;

    private RailingSections() {}

    static void register() {
        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            use(world);
            index(chunk, true);
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
            if (world == owner) index(chunk, false);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> use(client.world));
    }

    static void use(BlockView world) {
        if (world == owner) return;
        owner = world;
        SECTIONS.clear();
    }

    private static void index(WorldChunk chunk, boolean loaded) {
        var sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            long id = ChunkSectionPos.asLong(chunk.getPos().x, chunk.sectionIndexToCoord(i), chunk.getPos().z);
            var section = sections[i];
            if (loaded && !section.isEmpty() && section.hasAny(s ->
                    s.getBlock() instanceof RailingBlock || s.getBlock() instanceof SpiralStairBlock)) {
                SECTIONS.add(id);
            } else SECTIONS.remove(id);
        }
    }

    static boolean near(BlockView world, BlockPos pos) {
        if (world != owner || SECTIONS.isEmpty()) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        for (int sx = (x-1)>>4; sx <= (x+1)>>4; sx++)
            for (int sy = (y-1)>>4; sy <= (y+1)>>4; sy++)
                for (int sz = (z-1)>>4; sz <= (z+1)>>4; sz++)
                    if (SECTIONS.contains(ChunkSectionPos.asLong(sx, sy, sz))) return true;
        return false;
    }

    private static boolean crossesExtraSection(int coordinate) {
        int local = coordinate & 15;
        return local == 1 || local == 14;
    }

    static void mark(BlockView world, BlockPos pos) {
        use(world);
        SECTIONS.add(ChunkSectionPos.asLong(pos.getX()>>4, pos.getY()>>4, pos.getZ()>>4));
    }

    public static void changed(ClientWorld world, BlockPos pos, BlockState before, BlockState after) {
        if (before == after) return;
        if (after.getBlock() instanceof SpiralStairBlock) mark(world, pos);
        if (after.getBlock() instanceof RailingBlock) {
            mark(world, pos);
            // Spacing and stair profiles all use the same JSON model.
            if (before.isOf(after.getBlock())) world.updateListeners(pos, before, after, Block.NOTIFY_LISTENERS);
        }
        redraw(world, pos, (x,y,z) -> MinecraftClient.getInstance().worldRenderer.scheduleBlockRender(x,y,z));
    }

    interface Redraw { void schedule(int x, int y, int z); }

    static void redraw(BlockView world, BlockPos pos, Redraw refresh) {
        if (SECTIONS.isEmpty() || world != owner) return;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (!crossesExtraSection(x) && !crossesExtraSection(y) && !crossesExtraSection(z)) return;
        // Ordinary edits already refresh the immediately touching sections.
        // Oblique endpoints and their supports can be two cells away.
        for (int sx = (x-2)>>4; sx <= (x+2)>>4; sx++) {
            for (int sy = (y-2)>>4; sy <= (y+2)>>4; sy++) {
                for (int sz = (z-2)>>4; sz <= (z+2)>>4; sz++) {
                    if (sx >= (x-1)>>4 && sx <= (x+1)>>4 && sy >= (y-1)>>4 && sy <= (y+1)>>4
                            && sz >= (z-1)>>4 && sz <= (z+1)>>4) continue;
                    if (SECTIONS.contains(ChunkSectionPos.asLong(sx,sy,sz)))
                        refresh.schedule(sx,sy,sz);
                }
            }
        }
    }
}
