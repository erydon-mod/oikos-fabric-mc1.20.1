package com.oliver.oikos.client;

import com.oliver.oikos.BookshelfDoorBlock;
import com.oliver.oikos.DoorSwing;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.function.Consumer;

import static com.oliver.oikos.BookshelfDoorBlock.*;

/** Reuse the shelf's banks. Size the boards in their own texture space, then
 * swing the finished meshes into the room once per chunk rebuild. */
final class DoorLeaves {
    private static final float RIM = 3 / 64f;
    private final BookshelfModel.Panels[] narrow, wide;
    private final BookshelfModel.Bank north, south;

    DoorLeaves(BakedModel shelf, Renderer renderer, Sprite[] tiles,
               BookshelfModel.Bank northBooks, BookshelfModel.Bank southBooks) {
        narrow = BookshelfModel.bakeCabinet(shelf, renderer, tiles, false, DoorSwing.NARROW);
        wide = BookshelfModel.bakeCabinet(shelf, renderer, tiles, false, DoorSwing.WIDE);
        north = northBooks;
        south = southBooks;
    }

    void emit(QuadEmitter out, BlockState state, BlockPos pos, int mask) {
        int sides = mask & (LEFT | RIGHT);
        if (sides == 0) return;
        Direction facing = state.get(FACING);
        Direction opening = BookshelfDoorBlock.openingSide(state);
        boolean reversed = opening != facing;
        if (reversed) sides = ((sides & LEFT) << 1) | ((sides & RIGHT) >> 1);
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        var pair = Synapheia.books(x, y, z);
        int phase = Synapheia.rowPhase(x, y, z);
        var size = sides == (LEFT | RIGHT) ? DoorSwing.NARROW : DoorSwing.WIDE;
        if ((sides & LEFT) != 0) leaf(out, pos, opening, mask, size, true, pair, phase, reversed);
        if ((sides & RIGHT) != 0) leaf(out, pos, opening, mask, size, false, pair, phase, reversed);
    }

    private void leaf(QuadEmitter out, BlockPos pos, Direction opening, int mask, DoorSwing size,
                      boolean left, Synapheia.BookPair pair, int phase, boolean reversed) {
        var transform = new Hinge(out, size, opening, left, mask);
        int joins = ~mask & (TOP | BOTTOM);
        for (var panels : size == DoorSwing.NARROW ? narrow : wide) {
            Direction face = switch (panels.face()) {
                case NORTH -> opening;
                case SOUTH -> opening.getOpposite();
                case EAST -> opening.rotateYClockwise();
                case WEST -> opening.rotateYCounterclockwise();
                default -> panels.face();
            };
            int tile = Synapheia.repeatTileIndex(pos.getX(), pos.getY(), pos.getZ(), face);
            for (var part : panels.parts()) part.heights()[joins >> 2][tile].forEach(transform);
        }
        transform.books = true;
        boolean lower = (joins & BOTTOM) != 0;
        rows(north, reversed ? pair.back() : pair.front(), phase, lower, transform);
        rows(south, reversed ? pair.front() : pair.back(), phase, lower, transform);
    }

    private static void rows(BookshelfModel.Bank bank, int index, int phase, boolean lower, Hinge transform) {
        bank.books()[index].upper().forEach(transform);
        Mesh base = bank.books()[Synapheia.lowerRow(index, phase)].bottom(lower);
        base.forEach(transform);
    }

    /** Rigid rotation of the finished leaf. No per-vertex allocation or atlas lookup. */
    private static final class Hinge implements Consumer<QuadView> {
        private final QuadEmitter out;
        private final int mask;
        private final float ox, oz, xx, xz, zx, zz, bookScale, bookStart;
        private final boolean split, left;
        private boolean books;

        Hinge(QuadEmitter out, DoorSwing size, Direction opening, boolean left, int mask) {
            this.out = out;
            this.mask = mask;
            this.left = left;
            split = size == DoorSwing.NARROW;
            float dir = left ? -1 : 1;
            float nx = opening.getOffsetX(), nz = opening.getOffsetZ();
            float ix = -nz * dir, iz = nx * dir;
            float cos = (float) size.cos, sin = (float) size.sin;
            float width = (float) size.width, depth = (float) DoorSwing.DEPTH;
            // Flat X points from screen right to left, flat Z from front to back.
            xx = dir * (ix * cos + nx * sin);
            xz = dir * (iz * cos + nz * sin);
            zx = ix * sin - nx * cos;
            zz = iz * sin - nz * cos;
            ox = .5f + nx * .5f + ix * (RIM - .5f) - zx * depth - (left ? xx * width : 0);
            oz = .5f + nz * .5f + iz * (RIM - .5f) - zz * depth - (left ? xz * width : 0);
            bookScale = (width - 2 * RIM) / ((split ? .5f : 1) - (split ? RIM : 2 * RIM));
            bookStart = split && left ? .5f : RIM;
        }

        @Override
        public void accept(QuadView q) {
            if (!books && ((q.cullFace() == Direction.UP && (mask & TOP) == 0)
                    || (q.cullFace() == Direction.DOWN && (mask & BOTTOM) == 0))) return;
            boolean clip = books && split;
            if (clip) {
                // A narrow door divides one selection between its two leaves.
                // The meeting stiles cap the cut and hide the inside of the book.
                float min = Math.min(q.x(0), q.x(2)), max = Math.max(q.x(0), q.x(2));
                if (left ? max <= .5f : min >= .5f) return;
                clip = min < .5f && max > .5f;
            }
            out.copyFrom(q).cullFace(null).nominalFace(null);
            Direction normal = q.lightFace();
            float ax = normal.getOffsetX(), az = normal.getOffsetZ();
            for (int i = 0; i < 4; i++) {
                float x = q.x(i), z = q.z(i);
                if (clip && (left ? x < .5f : x > .5f)) {
                    int j = q.x(i ^ 1) == x ? i ^ 3 : i ^ 1;
                    float f = (.5f - x) / (q.x(j) - x);
                    out.uv(i, q.u(i) + f * (q.u(j) - q.u(i)), q.v(i) + f * (q.v(j) - q.v(i)));
                    x = .5f;
                }
                if (books) {
                    x = RIM + (x - bookStart) * bookScale;
                    z *= (float) DoorSwing.DEPTH;
                }
                out.pos(i, ox + xx * x + zx * z, q.y(i), oz + xz * x + zz * z);
                out.normal(i, xx * ax + zx * az, normal.getOffsetY(), xz * ax + zz * az);
            }
            out.emit();
        }
    }
}
