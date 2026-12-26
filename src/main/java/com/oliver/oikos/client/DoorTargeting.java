package com.oliver.oikos.client;

import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

import java.util.IdentityHashMap;
import java.util.List;

import static com.oliver.oikos.BookshelfDoorBlock.*;

/** Vanilla only tests the shapes of blocks the ray enters. A swung shelf can
 * instead occupy the next cell out from its jamb and the diagonal beside it. */
public final class DoorTargeting {
    // BookshelfDoorBlock precomputes four facings × sixteen frame masks.
    // Reuse their decompositions on the client thread, with no world references.
    private static final IdentityHashMap<VoxelShape, List<Box>> OPEN_BOXES = new IdentityHashMap<>(64);
    private final BlockView world;
    private final Vec3d eye;
    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private final ShapeContext obstructionContext;
    private BlockHitResult nearest;

    // Each DDA step moves one cell along one axis. Within the same Y layer,
    // remember which positions of the previous 3×3 window held no open door.
    // One padding bit per row keeps horizontal shifts from wrapping.
    private static final int WINDOW = 0x777, CENTER = 0x020;
    private int previousY, previousOffset, clear;

    private DoorTargeting(BlockView world, Vec3d eye, BlockHitResult vanilla, Entity camera) {
        this.world = world;
        this.eye = eye;
        nearest = vanilla;
        // From the passage, vanilla can reach the owner first and return an
        // outlying leaf before testing a solid block between it and the eye.
        obstructionContext = projectedDoor(world, vanilla)
                ? (camera == null ? ShapeContext.absent() : ShapeContext.of(camera)) : null;
    }

    public static BlockHitResult pick(BlockView world, Vec3d eye, BlockHitResult vanilla, Entity camera) {
        var ray = new DoorTargeting(world, eye, vanilla, camera);
        return BlockView.raycast(eye, vanilla.getPos(), ray, DoorTargeting::visit, r -> r.nearest);
    }

    private BlockHitResult visit(BlockPos cell) {
        if (obstructionContext != null && !cell.equals(nearest.getBlockPos())) {
            var state = world.getBlockState(cell);
            if (!state.isAir()) test(cell, state.getOutlineShape(world, cell, obstructionContext));
        }
        int offset = 4 * cell.getX() + cell.getZ();
        clear = cell.getY() == previousY ? Integer.rotateRight(clear, offset - previousOffset) & WINDOW : 0;
        previousY = cell.getY();
        previousOffset = offset;
        int candidates = WINDOW & ~CENTER & ~clear;
        for (; candidates != 0; candidates &= candidates - 1) {
            int slot = Integer.numberOfTrailingZeros(candidates);
            int dx = (slot >> 2) - 1, dz = (slot & 3) - 1;
            probe.set(cell.getX() + dx, cell.getY(), cell.getZ() + dz);
            var state = world.getBlockState(probe);
            if (!isOpen(state)) {
                clear |= 1 << slot;
                continue;
            }
            if (nearest.getType() == HitResult.Type.BLOCK && probe.equals(nearest.getBlockPos())) continue;
            // An open door can face a later cell, so keep checking its direction.
            var front = openingSide(state);
            if (dx * front.getOffsetX() + dz * front.getOffsetZ() != -1) continue;
            testDoor(probe, state.getOutlineShape(world, probe));
        }
        // A neighbouring shape can extend into a later cell. Keep checking
        // for a nearer hit until the ray reaches the selected surface.
        var p = nearest.getPos();
        return MathHelper.floor(p.x) == cell.getX() && MathHelper.floor(p.y) == cell.getY()
                && MathHelper.floor(p.z) == cell.getZ() ? nearest : null;
    }

    private void test(BlockPos owner, VoxelShape shape) {
        var hit = shape.raycast(eye, nearest.getPos(), owner.toImmutable());
        if (hit != null) nearest = hit;
    }

    private void testDoor(BlockPos owner, VoxelShape shape) {
        if (shape.isEmpty()) return;
        var boxes = OPEN_BOXES.get(shape);
        if (boxes == null) {
            // Other mods may supply dynamic shapes. Never grow this cache for them.
            if (OPEN_BOXES.size() >= 64) {
                test(owner, shape);
                return;
            }
            OPEN_BOXES.put(shape, boxes = shape.getBoundingBoxes());
        }
        var end = nearest.getPos();
        var delta = end.subtract(eye);
        if (delta.lengthSquared() < 1e-7) return;
        // Preserve vanilla's special case for rays starting inside the leaf.
        var start = eye.add(delta.multiply(.001));
        for (var box : boxes) {
            if (box.contains(start.x - owner.getX(), start.y - owner.getY(), start.z - owner.getZ())) {
                nearest = new BlockHitResult(start, Direction.getFacing(delta.x, delta.y, delta.z).getOpposite(),
                        owner.toImmutable(), true);
                return;
            }
        }
        var hit = Box.raycast(boxes, eye, end, owner.toImmutable());
        if (hit != null) nearest = hit;
    }

    private static boolean projectedDoor(BlockView world, BlockHitResult hit) {
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        var owner = hit.getBlockPos();
        var p = hit.getPos();
        return (Math.abs(p.x - owner.getX() - .5) > .5000001 || Math.abs(p.z - owner.getZ() - .5) > .5000001)
                && isOpen(world.getBlockState(owner));
    }

    /** The 1.20.1 server rejects hits over one block from the owner centre
     * on any axis. Keep the real surface for aiming and entity occlusion,
     * then use the physical hinge for both predicted use and its packet. */
    public static BlockHitResult interactionHit(BlockView world, BlockHitResult hit) {
        if (!projectedDoor(world, hit)) return hit;
        var pos = hit.getBlockPos();
        var state = world.getBlockState(pos);
        var front = openingSide(state);
        int mask = frameMask(state, world, pos);
        if (state.get(SWING_BACK)) mask = reversed(mask);
        var jamb = (mask & LEFT) != 0 ? front.rotateYClockwise() : front.rotateYCounterclockwise();
        var hinge = Vec3d.ofCenter(pos).offset(front, .5).offset(jamb, .5 - 1.5 / 64)
                .withAxis(Direction.Axis.Y, hit.getPos().y);
        return new BlockHitResult(hinge, hit.getSide(), pos, hit.isInsideBlock());
    }
}
