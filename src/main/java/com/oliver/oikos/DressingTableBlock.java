package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

import static net.minecraft.block.enums.DoorHinge.LEFT;
import static net.minecraft.block.enums.DoorHinge.RIGHT;

/** One dressing table spans two cells. Left and right are seen from the chair. */
public final class DressingTableBlock extends HorizontalFacingBlock implements BedroomFurniture {
    public static final int HEIGHT = 54;
    public static final EnumProperty<DoorHinge> HALF = Properties.DOOR_HINGE;
    private final String wood, style;
    private final VoxelShape[][] shapes = new VoxelShape[2][4];

    public DressingTableBlock(Settings settings, String wood, String style) {
        super(settings.nonOpaque().pistonBehavior(PistonBehavior.DESTROY));
        this.wood = wood;
        this.style = style;
        setDefaultState(getDefaultState().with(HALF, LEFT));
        for (var front : Direction.Type.HORIZONTAL) for (var half : DoorHinge.values()) {
            int sign = half == LEFT ? -1 : 1;
            var shape = new BedroomShape(front, sign * 32, 0, 0);
            boolean modern = style.equals("modern");
            boolean gothic = style.equals("gothic");
            int x = sign * (modern ? 51 : 50);
            int radius = modern ? 2 : 3;
            for (int z : new int[]{-19, 19}) {
                shape.box(x - radius, 0, z - radius, x + radius, modern ? 46 : 35, z + radius);
            }
            if (gothic) shape.box(x - 1.5, 6, -19, x + 1.5, 9, 19);
            if (modern) {
                shape.box(-56, 46, -24, 56, HEIGHT, 24);
            } else {
                shape.box(-58, 49.625, -26, 58, HEIGHT, 26);
                shape.box(sign * 43.5 - 11.5, 34, -23, sign * 43.5 + 11.5, 50, 23);
                if (!gothic) shape.box(-32, 46.5, -23, 32, 50, 24);
            }
            shapes[half.ordinal()][front.getHorizontal()] = shape.build();
        }
    }

    public String wood() { return wood; }
    public String style() { return style; }
    public String path() { return wood + "_" + style + "_dressing_table"; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    static Direction towardsCentre(BlockState state) {
        Direction front = state.get(FACING);
        return state.get(HALF) == LEFT ? front.rotateYCounterclockwise() : front.rotateYClockwise();
    }

    @Override
    @Nullable
    public BlockState getPlacementState(ItemPlacementContext context) {
        var state = getDefaultState().with(FACING, context.getHorizontalPlayerFacing().getOpposite());
        // Grow to the right, or to the left when placing against a wall.
        for (var half : DoorHinge.values()) {
            state = state.with(HALF, half);
            var other = context.getBlockPos().offset(towardsCentre(state));
            if (BedroomItem.canExtend(context, other, state.cycle(HALF))) return state;
        }
        return null;
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction side, BlockState neighbor,
                                                WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        if (side == towardsCentre(state) && neighbor != state.cycle(HALF)) return Blocks.AIR.getDefaultState();
        return state;
    }

    @Override
    public void onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        // Only the left half owns loot. Remove it first for creative picks on the right.
        if (!world.isClient && player.isCreative() && state.get(HALF) == RIGHT) {
            var left = pos.offset(towardsCentre(state));
            if (world.getBlockState(left) == state.with(HALF, LEFT)) {
                world.setBlockState(left, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.SKIP_DROPS);
            }
        }
        super.onBreak(world, pos, state, player);
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return mirror == BlockMirror.NONE ? state : super.mirror(state, mirror).cycle(HALF);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapes[state.get(HALF).ordinal()][state.get(FACING).getHorizontal()];
    }
}
