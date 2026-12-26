package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

/** One solid top per cell. The apron and legs belong to the exposed perimeter. */
public final class TableBlock extends Block {
    private final String wood, style;
    private final VoxelShape[] shapes = new VoxelShape[256];

    public TableBlock(Settings settings, String wood, String style) {
        super(settings.nonOpaque().dynamicBounds());
        this.wood = wood;
        this.style = style;
        for (int mask = 0; mask < 16; mask++) {
            int possible = possibleCorners(mask);
            for (int corners = possible; ; corners = (corners - 1) & possible) {
                shapes[mask | (corners << 4)] = shape(mask, corners);
                if (corners == 0) break;
            }
        }
    }

    public String wood() { return wood; }
    public String style() { return style; }
    public String path() { return wood + "_" + style + "_table"; }

    // Query just the immediate neighbours, even on long runs. No join flags
    // to go stale when cells are cloned, pasted or removed by a builder.
    public static int connections(BlockView world, BlockPos pos, BlockState state) {
        if (world == null || pos == null || state == null) return 0;
        int mask = 0;
        for (Direction side : Direction.Type.HORIZONTAL) {
            if (world.getBlockState(pos.offset(side)).isOf(state.getBlock())) {
                mask |= 1 << side.getHorizontal();
            }
        }
        return mask;
    }

    public static boolean exposed(int mask, Direction side) {
        return (mask & (1 << side.getHorizontal())) == 0;
    }

    // A missing diagonal only matters if both of its sides are present.
    public static int possibleCorners(int mask) {
        return mask & ((mask >> 1) | ((mask & 1) << 3));
    }

    // The low four bits select the edges. The high four turn the inlay
    // through each inside elbow, indexed by its first clockwise edge.
    public static int layout(BlockView world, BlockState state, BlockPos pos, int mask) {
        int top = mask;
        if (mask == 0) return top;
        for (Direction side : Direction.Type.HORIZONTAL) {
            Direction next = side.rotateYClockwise();
            if (exposed(mask, side) || exposed(mask, next)) continue;
            if (!world.getBlockState(pos.offset(side).offset(next)).isOf(state.getBlock())) {
                top |= 16 << side.getHorizontal();
            }
        }
        return top;
    }

    private VoxelShape shape(int mask, int corners) {
        VoxelShape result = createCuboidShape(0, 15, 0, 16, 16, 16);
        for (Direction side : Direction.Type.HORIZONTAL) {
            Direction next = side.rotateYClockwise();
            boolean inside = (corners & (1 << side.getHorizontal())) != 0;
            if (inside || (exposed(mask, side) && exposed(mask, next))) {
                double x = 8 + 7.25 * (side.getOffsetX() + next.getOffsetX());
                double z = 8 + 7.25 * (side.getOffsetZ() + next.getOffsetZ());
                result = VoxelShapes.union(result, createCuboidShape(
                        x-.4375, 0, z-.4375, x+.4375, 15, z+.4375));
            }
            if (exposed(mask, side) && !style.equals("modern")) {
                int x = 8 + 7 * side.getOffsetX(), z = 8 + 7 * side.getOffsetZ();
                int dx = side.getOffsetX() == 0 ? 8 : 0;
                int dz = side.getOffsetZ() == 0 ? 8 : 0;
                result = VoxelShapes.union(result, createCuboidShape(
                        Math.max(0, x-dx-.75), style.equals("gothic") ? 12.125 : 12.5, Math.max(0, z-dz-.75),
                        Math.min(16, x+dx+.75), 15, Math.min(16, z+dz+.75)));
            }
        }
        return result.simplify();
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapes[layout(world, state, pos, connections(world, pos, state))];
    }
}
