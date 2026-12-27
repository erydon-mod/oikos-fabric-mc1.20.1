package com.oliver.oikos;

import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;

import static net.minecraft.block.enums.BedPart.FOOT;
import static net.minecraft.block.enums.BedPart.HEAD;
import static net.minecraft.block.enums.ChestType.LEFT;
import static net.minecraft.block.enums.ChestType.RIGHT;
import static net.minecraft.block.enums.ChestType.SINGLE;

/** One two-by-three vertical slice per sleeping place. Paired beds share only their frame. */
public final class FourPosterBedBlock extends BedBlock implements BedroomFurniture {
    public static final IntProperty SECTION = IntProperty.of("section", 0, 2);
    public static final EnumProperty<ChestType> TYPE = Properties.CHEST_TYPE;
    private static final Map<String, VoxelShape[][][][]> PROFILES = new ConcurrentHashMap<>();
    private final String wood, style;
    private final VoxelShape[][][][] shapes;

    public FourPosterBedBlock(Settings settings, String wood, String style) {
        super(DyeColor.WHITE, settings.nonOpaque().suffocates((state, world, pos) -> false)
                .pistonBehavior(PistonBehavior.DESTROY));
        this.wood = wood;
        this.style = style;
        setDefaultState(getDefaultState().with(SECTION, 0).with(TYPE, SINGLE));
        shapes = PROFILES.computeIfAbsent(style, FourPosterBedBlock::profiles);
    }

    public String wood() { return wood; }
    public String style() { return style; }
    public String path() { return wood + "_" + style + "_four_poster_bed"; }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(SECTION, TYPE);
    }

    // BedBlock supplies vanilla sleep, waking, respawn and dimension checks. Its
    // block entity only serves the vanilla bed renderer. Oikos bakes static meshes.
    @Override
    @Nullable
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    private static VoxelShape[][][][] profiles(String style) {
        var shapes = new VoxelShape[3][2][3][4];
        for (var type : ChestType.values()) for (var part : BedPart.values()) {
            int centre = type == SINGLE ? 0 : type == LEFT ? -32 : 32;
            for (int level = 0; level < 3; level++) for (var facing : Direction.Type.HORIZONTAL) {
                var shape = new BedroomShape(facing.getOpposite(), centre, level * 64, part == HEAD ? -32 : 32);
                addFrame(shape, style, type == SINGLE ? 32 : 64);
                shapes[type.ordinal()][part.ordinal()][level][facing.getHorizontal()] = shape.build();
            }
        }
        return shapes;
    }

    private static void addFrame(BedroomShape shape, String style, int half) {
        boolean modern = style.equals("modern");
        boolean gothic = style.equals("gothic");
        int deck = modern ? 17 : gothic ? 22 : 23;
        int board = modern ? 65 : gothic ? 121 : 86;
        int post = modern ? 137 : gothic ? 155 : 152;
        int depth = modern ? 5 : 8;
        int width = half - 1;
        int end = 63;
        int rail = modern ? 133 : gothic ? 136 : 135;
        int crest = modern ? 137 : gothic ? 150 : 142;
        // Mattress and boards. No box bridges the open space above the bed.
        shape.box(-width, deck - 8, -58, width, deck + 14, 58);
        shape.box(-width, deck - 8, -end, width, board, -end + depth);
        shape.box(-width, deck - 8, end - depth, width, modern ? deck : gothic ? 38 : 36, end);
        for (int side : new int[]{-1, 1}) {
            int x = side * width - (side > 0 ? depth : 0);
            int z = side * end - (side > 0 ? depth : 0);
            shape.box(x, 0, -end, x + depth, post, -end + depth);
            shape.box(x, 0, end - depth, x + depth, post, end);
            shape.box(x, rail, -end, x + depth, crest, end);
            shape.box(-width, rail, z, width, crest, z + depth);
        }
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shapes[state.get(TYPE).ordinal()][state.get(PART).ordinal()]
                [state.get(SECTION)][state.get(FACING).getHorizontal()];
    }

    @Override
    @Nullable
    public BlockState getPlacementState(ItemPlacementContext context) {
        var state = placement(context.getWorld(), context.getBlockPos(), context.getHorizontalPlayerFacing(),
                context.canReplaceExisting() ? Direction.UP : context.getSide());
        return extensions(context.getBlockPos(), state,
                (at, piece) -> BedroomItem.canExtend(context, at, piece)) ? state : null;
    }

    BlockState placement(BlockView world, BlockPos pos, Direction facing, Direction side) {
        var part = FOOT;
        if (side.getAxis().isHorizontal()) {
            var clicked = world.getBlockState(pos.offset(side.getOpposite()));
            if (clicked.isOf(this) && clicked.get(SECTION) == 0 && clicked.get(FACING).getAxis() != side.getAxis()) {
                facing = clicked.get(FACING);
                part = clicked.get(PART);
            }
        }
        var state = getDefaultState().with(FACING, facing).with(PART, part);
        // Prefer the clicked side if the new bed could join either neighbour.
        var right = facing.rotateYClockwise();
        var first = side == right ? right.getOpposite() : right;
        for (var toward : new Direction[]{first, first.getOpposite()}) {
            var neighbor = world.getBlockState(pos.offset(toward));
            if (aligned(state, neighbor) && neighbor.get(TYPE) == SINGLE) {
                return state.with(TYPE, toward == right ? LEFT : RIGHT);
            }
        }
        return state;
    }

    /** Check and place exactly the same five additional pieces, even when starting at the head. */
    static boolean extensions(BlockPos pos, BlockState state, BiPredicate<BlockPos, BlockState> visit) {
        var other = pos.offset(getOppositePartDirection(state));
        for (int level = 0; level < 3; level++) {
            var piece = state.with(SECTION, level);
            if (level > 0 && !visit.test(pos.up(level), piece)) return false;
            if (!visit.test(other.up(level), piece.cycle(PART))) return false;
        }
        return true;
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        // BedroomItem already installed all six cells. The vanilla implementation
        // assumes the clicked end was the foot and would add a spurious head.
    }

    private static boolean aligned(BlockState state, BlockState neighbor) {
        return neighbor.isOf(state.getBlock()) && state.get(FACING) == neighbor.get(FACING)
                && state.get(PART) == neighbor.get(PART) && state.get(SECTION).equals(neighbor.get(SECTION));
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction side, BlockState neighbor,
                                                WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        if (side.getAxis().isVertical()) {
            int level = state.get(SECTION) + side.getOffsetY();
            return level < 0 || level > 2 || aligned(state.with(SECTION, level), neighbor)
                    ? state : Blocks.AIR.getDefaultState();
        }
        if (side == getOppositePartDirection(state)) {
            if (!aligned(state.cycle(PART), neighbor)) return Blocks.AIR.getDefaultState();
            // Only the mattress carries occupancy, independently for each sleeping place.
            return state.get(SECTION) == 0 ? state.with(OCCUPIED, neighbor.get(OCCUPIED)) : state;
        }
        if (side.getAxis() == state.get(FACING).getAxis()) return state;
        var ownSide = side == state.get(FACING).rotateYClockwise() ? LEFT : RIGHT;
        if (aligned(state, neighbor) && neighbor.get(TYPE) == ownSide.getOpposite()) {
            return state.get(TYPE) == SINGLE ? state.with(TYPE, ownSide) : state;
        }
        return state.get(TYPE) == ownSide ? state.with(TYPE, SINGLE) : state;
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
                              Hand hand, BlockHitResult hit) {
        if (player.getStackInHand(hand).isOf(asItem())) return ActionResult.PASS;
        var base = pos.down(state.get(SECTION));
        var mattress = world.getBlockState(base);
        if (!aligned(state.with(SECTION, 0), mattress)) return ActionResult.PASS;
        return super.onUse(mattress, world, base, player, hand, hit);
    }

    @Override
    public void onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        // Vanilla already handles creative breaks at mattress level. For posts
        // and rails remove the only loot-bearing piece before updates cascade.
        if (!world.isClient && player.isCreative() && state.get(SECTION) > 0) {
            var head = pos.down(state.get(SECTION));
            if (state.get(PART) == FOOT) head = head.offset(state.get(FACING));
            if (aligned(state.with(SECTION, 0).with(PART, HEAD), world.getBlockState(head))) {
                world.setBlockState(head, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.SKIP_DROPS);
            }
        }
        super.onBreak(world, pos, state, player);
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return mirror == BlockMirror.NONE ? state : super.mirror(state, mirror).with(TYPE, state.get(TYPE).getOpposite());
    }
}
