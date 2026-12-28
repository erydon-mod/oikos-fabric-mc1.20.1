package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;

/** A carved soffit with a solid deck. Oikos fittings seat directly against the deck. */
public final class CofferedCeilingBlock extends Block {
    public static final double RECESS = 3 / 16.0;

    public enum Mount {
        NONE(""), FLUSH("_flush"), PENDANT("_pendant");

        public final String suffix;
        Mount(String suffix) { this.suffix = suffix; }
    }

    private static final VoxelShape[] SHAPES = profiles();
    private final String wood, style;

    public CofferedCeilingBlock(Settings settings, String wood, String style) {
        super(settings.dynamicBounds());
        this.wood = wood;
        this.style = style;
    }

    public String wood() { return wood; }
    public String style() { return style; }
    public String path() { return wood + "_" + style + "_coffered_ceiling"; }

    public static Mount mount(BlockState below) {
        if (below == null || below.isAir()) return Mount.NONE;
        // Oikos fittings bring their own rose up to the deck. Only fixed-height
        // external models need a timber seat to avoid hanging in mid-air.
        if (below.getBlock() instanceof PictureLightBlock) return Mount.NONE;
        if (below.isOf(Blocks.CHAIN) && below.get(Properties.AXIS) == Direction.Axis.Y
                || below.getBlock() instanceof LanternBlock && below.get(Properties.HANGING)) return Mount.PENDANT;
        var id = Registries.BLOCK.getId(below.getBlock());
        if (id.getNamespace().equals("erydon") && id.getPath().endsWith("_light_pendant")) return Mount.FLUSH;
        if (id.getNamespace().equals("daedalon")) {
            if (id.getPath().equals("lantern_chain")) return Mount.PENDANT;
            var prop = below.getBlock().getStateManager().getProperty("mount");
            if (id.getPath().endsWith("_lantern") && prop != null
                    && below.get(prop) instanceof StringIdentifiable value && value.asString().equals("hanging"))
                return Mount.PENDANT;
        }
        return Mount.NONE;
    }

    private static VoxelShape[] profiles() {
        VoxelShape frame = createCuboidShape(0, 3, 0, 16, 16, 16);
        for (int y = 0; y < 3; y++) {
            double w = 1.5 + .5*y;
            frame = VoxelShapes.union(frame,
                    createCuboidShape(0,y,0,16,y+1,w), createCuboidShape(0,y,16-w,16,y+1,16),
                    createCuboidShape(0,y,w,w,y+1,16-w), createCuboidShape(16-w,y,w,16,y+1,16-w));
        }
        VoxelShape[] profiles = new VoxelShape[Mount.values().length];
        profiles[Mount.NONE.ordinal()] = frame;
        profiles[Mount.FLUSH.ordinal()] = boss(frame, 4.5);
        profiles[Mount.PENDANT.ordinal()] = boss(frame, 2.25);
        return profiles;
    }

    private static VoxelShape boss(VoxelShape frame, double r) {
        double t = r * .52;
        return VoxelShapes.union(frame, createCuboidShape(8-r, 0, 8-t, 8+r, 3, 8+t),
                createCuboidShape(8-t, 0, 8-r, 8+t, 3, 8+r),
                createCuboidShape(8-.8*r, 0, 8-.8*r, 8+.8*r, 3, 8+.8*r));
    }

    @Override
    public boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
        return state.getFluidState().isEmpty();
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPES[mount(world.getBlockState(pos.down())).ordinal()];
    }

    // A light can attach before its mounting block exists. Keep the recessed outline for picking.
    @Override
    public VoxelShape getSidesShape(BlockState state, BlockView world, BlockPos pos) {
        return VoxelShapes.fullCube();
    }

    @Override
    public VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return SHAPES[Mount.NONE.ordinal()];
    }

    @Override
    public int getOpacity(BlockState state, BlockView world, BlockPos pos) {
        return world.getMaxLightLevel();
    }
}
