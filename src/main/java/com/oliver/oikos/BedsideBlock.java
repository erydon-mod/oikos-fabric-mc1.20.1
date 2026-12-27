package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** The lamp rests on the top at five eighths. Drawers and cupboards are decorative. */
public final class BedsideBlock extends HorizontalFacingBlock implements BedroomFurniture {
    public static final int HEIGHT = 40;
    private final String wood, style;
    private final VoxelShape[] shapes = new VoxelShape[4];

    public BedsideBlock(Settings settings, String wood, String style) {
        super(settings.nonOpaque());
        this.wood = wood;
        this.style = style;
        for (var front : Direction.Type.HORIZONTAL) {
            var shape = new BedroomShape(front, 0, 0, 0);
            if (style.equals("georgian")) {
                shape.box(-22, 37, -18.5, 22, HEIGHT, 18.5);
                shape.box(-20, 6, -17, 20, 37, 17.5);
            } else {
                boolean gothic = style.equals("gothic");
                shape.box(-21, 38, -18, 21, HEIGHT, 18);
                shape.box(-20, gothic ? 13 : 25, -17, 20, 38, 17);
                shape.box(-18, gothic ? 4 : 6, -16, 18, gothic ? 6 : 8, 16);
            }
            for (int x : new int[]{-17, 17}) for (int z : new int[]{-14, 14}) {
                shape.box(x - 2, 0, z - 2, x + 2, 25, z + 2);
            }
            shapes[front.getHorizontal()] = shape.build();
        }
    }

    public String wood() { return wood; }
    public String style() { return style; }
    public String path() { return wood + "_" + style + "_bedside_table"; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return getDefaultState().with(FACING, context.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapes[state.get(FACING).getHorizontal()];
    }
}
