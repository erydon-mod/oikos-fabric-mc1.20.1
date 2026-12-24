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
    private final Casework casework;
    private final BookshelfModel.Bank north, south;

    record Casework(BookshelfModel.Panels[] narrow, BookshelfModel.Panels[] wide, Mesh leftPull, Mesh rightPull) {
        static Casework bake(BakedModel shelf, Renderer renderer, Sprite[] tiles, Mesh pull) {
            return new Casework(
                    BookshelfModel.bakeCabinet(shelf, renderer, tiles, false, DoorSwing.NARROW),
                    BookshelfModel.bakeCabinet(shelf, renderer, tiles, false, DoorSwing.WIDE),
                    mount(renderer, pull, false), mount(renderer, pull, true));
        }
    }

    DoorLeaves(BakedModel shelf, Renderer renderer, Sprite[] tiles,
               BookshelfModel.Bank northBooks, BookshelfModel.Bank southBooks, BakedModel handle) {
        this(Casework.bake(shelf, renderer, tiles, BookshelfModel.bakePull(handle, renderer)), northBooks, southBooks);
    }

    DoorLeaves(Casework casework, BookshelfModel.Bank northBooks, BookshelfModel.Bank southBooks) {
        this.casework = casework;
        north = northBooks;
        south = southBooks;
    }

    // Bake the recessed grip on the free stile. A half turn exchanges both
    // faces for a right-hinged leaf without reversing the winding of the quads.
    private static Mesh mount(Renderer renderer, Mesh pull, boolean rightHinge) {
        var builder = renderer.meshBuilder();
        var out = builder.getEmitter();
        pull.forEach(q -> {
            out.copyFrom(q).nominalFace(null);
            for (int i = 0; i < 4; i++) {
                float x = rightHinge ? (float) DoorSwing.WIDE.width - q.x(i) : q.x(i);
                float z = rightHinge ? 1 - q.z(i) : q.z(i);
                out.pos(i, x, q.y(i), z * (float) DoorSwing.DEPTH);
            }
            out.emit();
        });
        return builder.build();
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
        // Both jambs in this cell mean one complete door, hinged on the fixed front's left.
        leaf(out, pos, opening, mask, size, (sides & LEFT) != 0, pair, phase, reversed);
    }

    private void leaf(QuadEmitter out, BlockPos pos, Direction opening, int mask, DoorSwing size,
                      boolean left, Synapheia.BookPair pair, int phase, boolean reversed) {
        var transform = new Hinge(out, size, opening, left, mask);
        int joins = ~mask & (TOP | BOTTOM);
        for (var panels : size == DoorSwing.NARROW ? casework.narrow : casework.wide) {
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
        boolean lower = (joins & BOTTOM) != 0;
        if (!lower) (left ? casework.leftPull : casework.rightPull).forEach(transform);
        transform.books = true;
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
        private final float ox, oz, xx, xz, zx, zz, bookScale;
        private boolean books;

        Hinge(QuadEmitter out, DoorSwing size, Direction opening, boolean left, int mask) {
            this.out = out;
            this.mask = mask;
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
            bookScale = (width - 2 * RIM) / (1 - 2 * RIM);
        }

        @Override
        public void accept(QuadView q) {
            if (!books && ((q.cullFace() == Direction.UP && (mask & TOP) == 0)
                    || (q.cullFace() == Direction.DOWN && (mask & BOTTOM) == 0))) return;
            out.copyFrom(q).cullFace(null).nominalFace(null);
            Direction normal = q.lightFace();
            float ax = normal.getOffsetX(), az = normal.getOffsetZ();
            for (int i = 0; i < 4; i++) {
                float x = q.x(i), z = q.z(i);
                if (books) {
                    x = RIM + (x - RIM) * bookScale;
                    z *= (float) DoorSwing.DEPTH;
                }
                out.pos(i, ox + xx * x + zx * z, q.y(i), oz + xz * x + zz * z);
                out.normal(i, xx * ax + zx * az, normal.getOffsetY(), xz * ax + zz * az);
            }
            out.emit();
        }
    }
}
