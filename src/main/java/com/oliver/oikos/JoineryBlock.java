package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.world.WorldAccess;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

/** The same four local neighbours choose a section for terrain, targeting and collision.
 * A horizontal run makes the arch or lintel. Fill down for jambs or the niche lining. */
public final class JoineryBlock extends HorizontalFacingBlock {
    public final String wood, style, form;
    private static final IntProperty JAMB = IntProperty.of("jamb", 0, 2);
    public static final int LEFT = 1, RIGHT = 2, ABOVE = 4, BELOW = 8;
    private final VoxelShape[][] shapes = new VoxelShape[4][16];

    JoineryBlock(Settings settings, String wood, String style, String form) {
        super(settings.nonOpaque().dynamicBounds());
        this.wood = wood;
        this.style = style;
        this.form = form;
        for (var side : Direction.Type.HORIZONTAL) for (int mask = 0; mask < 16; mask++) {
            shapes[side.getHorizontal()][mask] = shape(side, mask);
        }
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, JAMB);
    }

    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        var side = context.getSide();
        var other = context.getWorld().getBlockState(context.getBlockPos().offset(side.getOpposite()));
        var facing = other.isOf(this) && other.get(FACING).getAxis() != side.getAxis()
                ? other.get(FACING) : context.getHorizontalPlayerFacing().getOpposite();
        return jamb(context.getWorld(), context.getBlockPos(), getDefaultState().with(FACING, facing));
    }

    private static boolean same(BlockState a, BlockState b) {
        return a.isOf(b.getBlock()) && a.get(FACING) == b.get(FACING);
    }

    private static int links(BlockView world, BlockPos pos, BlockState state) {
        var left = state.get(FACING).rotateYClockwise();
        return (same(state, world.getBlockState(pos.offset(left))) ? LEFT : 0)
                | (same(state, world.getBlockState(pos.offset(left.getOpposite()))) ? RIGHT : 0);
    }

    // An open U has no neighbours at the sides of its supporting posts. Pass
    // handedness down the column so render workers never read outside their slice.
    private BlockState jamb(BlockView world, BlockPos pos, BlockState state) {
        if (form.equals("alcove")) return state;
        int side = links(world, pos, state);
        if (side == 0) {
            var above = world.getBlockState(pos.up());
            if (same(state, above)) side = above.get(JAMB);
        }
        return state.with(JAMB, side == 3 ? 0 : side);
    }

    @Override public BlockState getStateForNeighborUpdate(BlockState state, Direction side, BlockState neighbour,
                                                         WorldAccess world, BlockPos pos, BlockPos neighbourPos) {
        return side == Direction.DOWN ? state : jamb(world, pos, state);
    }

    public static int mask(BlockView world, BlockPos pos, BlockState state) {
        if (world == null || state == null || pos == null) return 0;
        int mask = links(world, pos, state);
        var above = world.getBlockState(pos.up());
        if (same(state, above)) {
            if (mask == 0 && !((JoineryBlock) state.getBlock()).form.equals("alcove")) mask = above.get(JAMB);
            mask |= ABOVE;
        }
        if (same(state, world.getBlockState(pos.down()))) mask |= BELOW;
        return mask;
    }

    static VoxelShape box(Direction front, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (front) {
            case NORTH -> VoxelShapes.cuboid(1-x2/64, y1/64, 1-z2/64, 1-x1/64, y2/64, 1-z1/64);
            case SOUTH -> VoxelShapes.cuboid(x1/64, y1/64, z1/64, x2/64, y2/64, z2/64);
            case WEST -> VoxelShapes.cuboid(1-z2/64, y1/64, x1/64, 1-z1/64, y2/64, x2/64);
            case EAST -> VoxelShapes.cuboid(z1/64, y1/64, 1-x2/64, z2/64, y2/64, 1-x1/64);
            default -> throw new IllegalArgumentException();
        };
    }

    private VoxelShape shape(Direction side, int mask) {
        boolean niche = form.equals("alcove"), mantel = form.equals("surround");
        int back = !mantel && !niche ? 3 : 0, depth = mantel ? 14 : 64;
        VoxelShape result = niche ? box(side, 0, 0, 0, 64, 64, 4) : VoxelShapes.empty();
        if ((mask & LEFT) == 0) result = VoxelShapes.union(result, box(side, 0, 0, back, 7, 64, depth));
        if ((mask & RIGHT) == 0) result = VoxelShapes.union(result, box(side, 57, 0, back, 64, 64, depth));
        if ((mask & ABOVE) == 0) {
            result = VoxelShapes.union(result, box(side, 0, 55, back, 64, 64, mantel ? 21 : depth));
            if (!mantel && !style.equals("modern")) {
                double half = (mask & 3) == 0 ? 25 : 57;
                for (int i = 0; i < 8; i++) {
                    double x = (i + .5) / 8;
                    double rise = style.equals("gothic") ? Math.sqrt(x * (1.3 - .3 * x)) : Math.sqrt(x * (2 - x));
                    double y = 55 - (style.equals("gothic") ? 42 : 25) * (1 - rise);
                    double a = 7 + half * i / 8, b = 7 + half * (i + 1) / 8;
                    if ((mask & LEFT) == 0) result = VoxelShapes.union(result, box(side, a, y, back, b, 55, depth));
                    if ((mask & RIGHT) == 0) result = VoxelShapes.union(result, box(side, 64-b, y, back, 64-a, 55, depth));
                }
            }
        }
        if ((mask & BELOW) == 0 && (mantel || niche))
            result = VoxelShapes.union(result, box(side, 0, 0, 0, 64, 4, mantel ? 18 : 64));
        return result;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapes[state.get(FACING).getHorizontal()][mask(world, pos, state)];
    }

    @Override
    public boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
        return state.getFluidState().isEmpty();
    }

    @Override public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        var shape = getCollisionShape(state, world, pos, context);
        return shape.isEmpty() ? box(state.get(FACING), 0, 0, 0, 64, 64, 1) : shape;
    }
}
