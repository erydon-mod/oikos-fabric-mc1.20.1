package com.oliver.oikos;

import net.minecraft.block.AbstractGlassBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One bounded room survey per editor opening. No chunk loads and no background discovery. */
public final class SwitchSurvey {
    public static final int RADIUS = 12;
    public static final int MAX_FOUND = 256;
    private SwitchSurvey() {}

    public record Room(BlockPos origin, int floor, List<BlockPos> blocks) {}

    static boolean wall(BlockView world, BlockPos pos, BlockState state) {
        if (state.isAir() || BookshelfDoorBlock.isOpen(state)) return false;
        var block = state.getBlock();
        if (block instanceof DoorBlock) return !state.get(DoorBlock.OPEN);
        return block instanceof BookshelfBlock || block instanceof CabinetBlock || block instanceof PanellingBlock
                || block instanceof CofferedCeilingBlock || block instanceof AbstractGlassBlock || block instanceof PaneBlock
                || state.isFullCube(world, pos);
    }

    // Keep both the model and the markers on the player's side of the first
    // wall. Light through a pane does not imply permission to wire through it.
    static boolean visible(BlockView world, BlockPos eye, BlockPos target) {
        int dx = target.getX()-eye.getX(), dy = target.getY()-eye.getY(), dz = target.getZ()-eye.getZ();
        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) * 2;
        var cursor = new BlockPos.Mutable();
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            cursor.set(eye.getX()+.5+dx*t, eye.getY()+.5+dy*t, eye.getZ()+.5+dz*t);
            if (cursor.equals(target)) break;
            if (cursor.equals(eye)) continue;
            if (world instanceof World level && !level.isChunkLoaded(cursor)) return false;
            if (wall(world, cursor, world.getBlockState(cursor))) return false;
        }
        return true;
    }

    public static Room room(World world, BlockPos origin) {
        var eye = origin.up();
        int floor = origin.getY()-1;
        for (int d = 1; d <= 4; d++) {
            var below = origin.down(d);
            if (!world.getBlockState(below).getCollisionShape(world, below).isEmpty()) {
                floor = below.getY();
                break;
            }
        }
        int ceiling = origin.getY()+8;
        for (var p = eye.up(); p.getY() <= ceiling; p = p.up()) {
            if (wall(world, p, world.getBlockState(p))) {
                ceiling = p.getY()-1;
                break;
            }
        }
        var blocks = new ArrayList<BlockPos>();
        var cursor = new BlockPos.Mutable();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) for (int dz = -RADIUS; dz <= RADIUS; dz++) {
            if (dx*dx+dz*dz > RADIUS*RADIUS) continue;
            cursor.set(origin.getX()+dx, floor, origin.getZ()+dz);
            if (!world.isChunkLoaded(cursor)) continue;
            for (int y = floor; y <= ceiling; y++) {
                cursor.setY(y);
                if (!world.isInBuildLimit(cursor) || world.getBlockState(cursor).isAir()) continue;
                // Aim at the top of the floor. A ray to the centre of a floor
                // block crosses several adjacent floor blocks at a shallow angle.
                if (visible(world, eye, y == floor ? cursor.up() : cursor)) blocks.add(cursor.toImmutable());
            }
        }
        blocks.sort(java.util.Comparator.comparingDouble(p -> p.getSquaredDistance(origin)));
        return new Room(origin, floor, List.copyOf(blocks));
    }

    public static Map<BlockPos,BlockPos> discover(World world, Room room) {
        var result = new LinkedHashMap<BlockPos,BlockPos>();
        for (var pos : room.blocks()) {
            if (!SwitchLights.candidate(world.getBlockState(pos))) continue;
            var key = SwitchLights.anchor(world, pos);
            if (key == null || result.containsKey(key) || !SwitchNetwork.inReach(room.origin(), key)) continue;
            var body = SwitchLights.body(world, key);
            if (body != null && SwitchNetwork.inReach(room.origin(), body)) result.put(key, body);
            if (result.size() >= MAX_FOUND) break;
        }
        return result;
    }
}
