package com.oliver.oikos.client;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;
import java.util.List;

/**
 * One RGBA32F texture: cell headers, lamp records, then groups of four lamp addresses.
 * All shader addresses count texels, while the CPU write cursors count float components.
 * Reused by the client thread whenever the visible lighting changes.
 */
final class LightGrid {
    static final int WIDTH = 1024;
    private static final int SIDE = 32;
    private static final int CELLS = SIDE * SIDE * SIDE;
    private static final double SIZE = 2.5, MARGIN = .01;
    private static final float[] ZERO = new float[WIDTH * 4];

    // During counting each entry holds a lamp count. During writing it points
    // to the next free component in that cell's list.
    private final int[] cursor = new int[CELLS];
    private final int[] touched = new int[CELLS];
    private int used;
    private int height = CELLS / WIDTH;
    private FloatBuffer pixels = BufferUtils.createFloatBuffer(CELLS * 4);

    int height() {
        return height;
    }

    FloatBuffer pixels() {
        return pixels.rewind();
    }

    void pack(List<PictureLighting.Lamp> lamps, BlockPos corner) {
        // Empty cells stay zero across updates. Only clear headers used last time.
        pixels.clear();
        for (int i = 0; i < used; i++) {
            int cell = touched[i];
            cursor[cell] = 0;
            pixels.put(cell * 4, 0).put(cell * 4 + 1, 0);
        }
        used = 0;

        int lists = CELLS;
        for (var lamp : lamps) {
            if (assign(lamp, corner, 0)) lists += lamp.texels();
        }
        int end = lists;
        for (int i = 0; i < used; i++) end += (cursor[touched[i]] + 3) / 4;
        height = (end + WIDTH - 1) / WIDTH;
        int floats = height * WIDTH * 4;
        if (pixels.capacity() < floats) {
            pixels = BufferUtils.createFloatBuffer(Math.max(floats, pixels.capacity() + pixels.capacity() / 2));
        }
        pixels.limit(floats);
        pixels.put(end * 4, ZERO, 0, floats - end * 4);

        int start = lists;
        for (int i = 0; i < used; i++) {
            int cell = touched[i], count = cursor[cell];
            pixels.put(cell * 4, start).put(cell * 4 + 1, count);
            cursor[cell] = start * 4;
            start += (count + 3) / 4;
            int padding = start * 4 - count - cursor[cell];
            if (padding != 0) pixels.put(start * 4 - padding, ZERO, 0, padding);
        }

        int address = CELLS;
        for (var lamp : lamps) {
            if (!assign(lamp, corner, address)) continue;
            var origin = lamp.origin();
            int p = address * 4;
            // Subtract before narrowing to float, even near the world border.
            pixels.put(p, (float) (origin.x - corner.getX()))
                    .put(p + 1, (float) (origin.y - corner.getY()))
                    .put(p + 2, (float) (origin.z - corner.getZ()))
                    .put(p + 3, lamp.data().m03() + 16 * (lamp.extra().length / 12));
            // A rack's one texel gives the strip position and its facing.
            if (lamp.strip()) {
                address++;
                continue;
            }
            // JOML writes column-major. Replace column zero with the cone,
            // leaving the three packed occlusion columns in their own texels.
            lamp.data().get(p + 4, pixels);
            lamp.cone().get(p + 4, pixels);
            lamp.optics().get(p + 20, pixels);
            if (lamp.extra().length != 0) pixels.put(p + 24, lamp.extra());
            address += lamp.texels();
        }
    }

    // The two passes use identical clipped ranges. A zero address counts
    // references; a real lamp address fills the space reserved for them.
    private boolean assign(PictureLighting.Lamp lamp, BlockPos corner, int address) {
        Box bounds = lamp.bounds();
        int x0 = low(bounds.minX - corner.getX()), x1 = high(bounds.maxX - corner.getX());
        int y0 = low(bounds.minY - corner.getY()), y1 = high(bounds.maxY - corner.getY());
        int z0 = low(bounds.minZ - corner.getZ()), z1 = high(bounds.maxZ - corner.getZ());
        if (x0 > x1 || y0 > y1 || z0 > z1) return false;
        // A candle's eight-block sphere can touch hundreds of cells. Find
        // its X interval once per row so empty corners cost no shader reads.
        boolean radial = lamp.cone().w < 0 && lamp.cone().y > 0;
        double radius = lamp.cone().y + MARGIN;
        double ox = lamp.origin().x - corner.getX();
        double oy = lamp.origin().y - corner.getY();
        double oz = lamp.origin().z - corner.getZ();
        boolean assigned = false;
        for (int z = z0; z <= z1; z++) {
            double dz = radial ? cellDistance(oz, z) : 0;
            for (int y = y0; y <= y1; y++) {
                int row = SIDE * (y + SIDE * z);
                int first = x0, last = x1;
                if (radial) {
                    double dy = cellDistance(oy, y);
                    double width2 = radius * radius - dz * dz - dy * dy;
                    if (width2 <= 0) continue;
                    double width = Math.sqrt(width2);
                    first = Math.max(first, low(ox - width));
                    last = Math.min(last, high(ox + width));
                    if (first > last) continue;
                }
                assigned = true;
                if (address == 0) {
                    for (int c = row + first; c <= row + last; c++) {
                        if (cursor[c]++ == 0) touched[used++] = c;
                    }
                } else {
                    for (int c = row + first; c <= row + last; c++) pixels.put(cursor[c]++, address);
                }
            }
        }
        return assigned;
    }

    private static double cellDistance(double origin, int cell) {
        return Math.max(0, Math.abs(origin - (cell + .5) * SIZE) - .5 * SIZE);
    }

    private static int low(double coordinate) {
        return Math.max(0, (int) Math.floor((coordinate - MARGIN) / SIZE));
    }

    private static int high(double coordinate) {
        return Math.min(SIDE - 1, (int) Math.floor((coordinate + MARGIN) / SIZE));
    }
}
