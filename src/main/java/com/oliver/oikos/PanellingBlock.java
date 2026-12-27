package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.jetbrains.annotations.Nullable;

/** Double-sided panelling. FACING records which way the next eighth grows. */
public class PanellingBlock extends HorizontalFacingBlock {
    public enum Part implements StringIdentifiable {
        SINGLE("single"), BOTTOM("bottom"), TOP("top"), DADO("dado"),
        EXTRA("extra"), MIDDLE("middle"), CROWN("crown");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String asString() {
            return name;
        }

        private boolean hasAbove() {
            return this == BOTTOM || this == DADO || this == EXTRA || this == MIDDLE;
        }

        private boolean hasBelow() {
            return this == TOP || this == EXTRA || this == MIDDLE || this == CROWN;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.of("part", Part.class);
    public static final BooleanProperty INLAY = CabinetBlock.INLAY;
    public static final IntProperty LAYERS = Properties.LAYERS;
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][8];

    static {
        for (int i = 0; i < 8; i++) {
            int depth = 2 * (i + 1);
            SHAPES[Direction.NORTH.getHorizontal()][i] = createCuboidShape(0, 0, 16 - depth, 16, 16, 16);
            SHAPES[Direction.SOUTH.getHorizontal()][i] = createCuboidShape(0, 0, 0, 16, 16, depth);
            SHAPES[Direction.EAST.getHorizontal()][i] = createCuboidShape(0, 0, 0, depth, 16, 16);
            SHAPES[Direction.WEST.getHorizontal()][i] = createCuboidShape(16 - depth, 0, 0, 16, 16, 16);
        }
    }

    private final String wood, style;

    static PanellingBlock create(Settings settings, String wood, String style) {
        return switch (style) {
            case "georgian", "gothic" -> new Inlaid(settings, wood, style);
            default -> new PanellingBlock(settings, wood, style);
        };
    }

    private PanellingBlock(Settings settings, String wood, String style) {
        super(settings.nonOpaque());
        this.wood = wood;
        this.style = style;
        setDefaultState(getDefaultState().with(FACING, Direction.NORTH).with(PART, Part.SINGLE).with(LAYERS, 1));
    }

    private static final class Inlaid extends PanellingBlock {
        private Inlaid(Settings settings, String wood, String style) {
            super(settings, wood, style);
            setDefaultState(getDefaultState().with(INLAY, true));
        }

        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            super.appendProperties(builder);
            builder.add(INLAY);
        }
    }

    public String wood() {
        return wood;
    }

    public String style() {
        return style;
    }

    /** Distance from an adjacent fitting to the exposed face, measured in layers. */
    public static int insetEighths(BlockView world, BlockPos pos, Direction front) {
        var wall = world.getBlockState(pos.offset(front.getOpposite()));
        return wall.getBlock() instanceof PanellingBlock && wall.get(FACING) == front
                ? 8 - wall.get(PanellingBlock.LAYERS) : 0;
    }

    public static boolean inlay(BlockState state) {
        return state.contains(INLAY) && state.get(INLAY);
    }

    /** Shared by the carved mesh and the switches seated on it. Preserve the
     * first 2.5 texels, compressing deeper cuts to fit both faces of thin walls. */
    public static float recess(float z, int layers, boolean inlay) {
        if (layers >= 3 || z <= 2.5f / 64) return z;
        float scale = layers == 1 ? .21875f : .90625f;
        // Retain the veneer clearance after chunk vertex quantisation.
        return 2.5f / 64 + (z - 2.5f / 64) * scale - (inlay ? (1 - scale) / 1024 : 0);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LAYERS);
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
        return rotate(state, mirror.getRotation(state.get(FACING)));
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        // The default collision shape also uses this outline.
        return SHAPES[state.get(FACING).getHorizontal()][state.get(LAYERS) - 1];
    }

    // ItemPlacementContext makes a second replacement probe at the offset
    // position when the clicked block refuses placement. Never thicken that cell.
    @Nullable
    static BlockState addLayer(BlockState state, Direction side, ItemStack stack, boolean direct) {
        int layers = state.get(LAYERS);
        if (!direct || side.getAxis() != state.get(FACING).getAxis() || layers == 8
                || !stack.isOf(state.getBlock().asItem())) return null;
        return state.with(LAYERS, layers + 1);
    }

    @Override
    public boolean canReplace(BlockState state, ItemPlacementContext context) {
        return addLayer(state, context.getSide(), context.getStack(), context.canReplaceExisting()) != null;
    }

    @Override
    @Nullable
    public BlockState getPlacementState(ItemPlacementContext context) {
        var world = context.getWorld();
        var pos = context.getBlockPos();
        var current = world.getBlockState(pos);
        if (current.isOf(this)) {
            var thicker = addLayer(current, context.getSide(), context.getStack(), context.canReplaceExisting());
            return thicker == null ? null : join(thicker, world.getBlockState(pos.down()), world.getBlockState(pos.up()));
        }
        return placement(world, pos, context.getSide(), context.getHorizontalPlayerFacing(),
                context.getHitPos(), context.shouldCancelInteraction());
    }

    // Aiming at the front half anchors the panel at the front, so it grows
    // back into the cell. An exact centre hit retains the usual rear anchor.
    private static Direction growthFromHit(BlockPos pos, Vec3d hit, Direction front) {
        double offset = (hit.x - pos.getX() - .5) * front.getOffsetX()
                + (hit.z - pos.getZ() - .5) * front.getOffsetZ();
        return offset > 0 ? front.getOpposite() : front;
    }

    BlockState placement(BlockView world, BlockPos pos, Direction side, Direction playerFacing,
                         Vec3d hit, boolean sneaking) {
        var below = world.getBlockState(pos.down());
        var above = world.getBlockState(pos.up());
        var support = world.getBlockState(pos.offset(side.getOpposite()));
        Direction growth;
        if (support.getBlock() instanceof PanellingBlock && support.get(FACING).getAxis() != side.getAxis()) {
            // The thin edge always extends the existing panel, from either side.
            growth = support.get(FACING);
        } else if (side.getAxis() == Direction.Axis.Y && (below.isOf(this) || above.isOf(this))) {
            growth = (below.isOf(this) ? below : above).get(FACING);
        } else if (support.getBlock() instanceof CabinetBlock || support.getBlock() instanceof BookshelfBlock) {
            // The shelf or cabinet defines the front-to-back axis, independent
            // of where the player stands. Broad faces still act as a wall.
            var front = support.get(FACING);
            growth = side.getAxis() == front.getAxis() ? side : growthFromHit(pos, hit, front);
        } else if (side.getAxis().isHorizontal()) {
            growth = sneaking ? side.getOpposite() : side;
        } else {
            growth = growthFromHit(pos, hit, playerFacing.getOpposite());
        }
        var placed = join(getDefaultState().with(FACING, growth), below, above);
        // A new arch head inherits its foot's decoration. On subsequent height
        // changes the existing head keeps its decoration and the foot follows.
        if (placed.contains(INLAY) && (placed.get(PART) == Part.TOP || placed.get(PART) == Part.CROWN)) {
            return placed.with(INLAY, below.get(INLAY));
        }
        return placed;
    }

    public static boolean matches(BlockState state, BlockState other) {
        if (!other.isOf(state.getBlock()) || !state.get(LAYERS).equals(other.get(LAYERS))) return false;
        // Opposite anchors coincide only when both cells are full.
        return state.get(FACING) == other.get(FACING) || state.get(LAYERS) == 8
                && state.get(FACING).getAxis() == other.get(FACING).getAxis();
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction side, BlockState neighbour,
                                                WorldAccess world, BlockPos pos, BlockPos neighbourPos) {
        if (side.getAxis() != Direction.Axis.Y) return state;
        return join(state, world.getBlockState(pos.down()), world.getBlockState(pos.up()));
    }

    // Each neighbour's part tells us whether the run continues one cell further.
    // No height limit, column scan or additional connection flags are needed.
    static BlockState join(BlockState state, BlockState below, BlockState above) {
        boolean down = matches(state, below), up = matches(state, above);
        return select(state, above, down, up, down && below.get(PART).hasBelow(), up && above.get(PART).hasAbove());
    }

    static BlockState select(BlockState state, BlockState above, boolean down, boolean up,
                             boolean twoBelow, boolean twoAbove) {
        Part part;
        if (!down && !up) part = Part.SINGLE;
        else if (!down) part = twoAbove ? Part.DADO : Part.BOTTOM;
        else if (!up) part = twoBelow ? Part.CROWN : Part.TOP;
        else part = twoAbove ? Part.EXTRA : Part.MIDDLE;
        var joined = state.with(PART, part);
        if (state.contains(INLAY) && (part == Part.BOTTOM || part == Part.MIDDLE)) {
            return joined.with(INLAY, above.get(INLAY));
        }
        return joined;
    }

    @Nullable
    static BlockPos partner(BlockView world, BlockPos pos, BlockState state) {
        Part part = state.get(PART);
        Part mate = switch (part) {
            case BOTTOM -> Part.TOP;
            case TOP -> Part.BOTTOM;
            case MIDDLE -> Part.CROWN;
            case CROWN -> Part.MIDDLE;
            default -> null;
        };
        if (mate == null) return null;
        var other = part == Part.BOTTOM || part == Part.MIDDLE ? pos.up() : pos.down();
        var candidate = world.getBlockState(other);
        return matches(state, candidate) && candidate.get(PART) == mate ? other : null;
    }

    private static boolean rejoin(World world, BlockPos pos, BlockState state) {
        var joined = join(state, world.getBlockState(pos.down()), world.getBlockState(pos.up()));
        return joined != state && world.setBlockState(pos, joined, Block.NOTIFY_LISTENERS);
    }

    @Override
    public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (world.isClient) return;
        // The debug stick uses FORCE_STATE. Restore the edited cell's role,
        // or refresh its old and new neighbours if the role stayed the same.
        // Each actual role change propagates through normal vertical updates.
        if (oldState.isOf(this) && (oldState.get(FACING) != state.get(FACING)
                || !oldState.get(LAYERS).equals(state.get(LAYERS)))) {
            if (rejoin(world, pos, state)) return;
            for (var side : Direction.Type.VERTICAL) {
                var at = pos.offset(side);
                var neighbour = world.getBlockState(at);
                if (matches(oldState, neighbour) || matches(state, neighbour)) rejoin(world, at, neighbour);
            }
        }
        // Check the resulting pair even when editing part or facing brings
        // the two halves back together.
        if (!state.contains(INLAY)) return;
        BlockPos other = partner(world, pos, state);
        if (other == null) return;
        var previous = world.getBlockState(other);
        if (previous.get(INLAY) != state.get(INLAY)) {
            world.setBlockState(other, previous.with(INLAY, state.get(INLAY)), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
    }

    public static boolean hasVeneer(BlockState state) {
        if (!(state.getBlock() instanceof Inlaid panel)) return false;
        Part part = state.get(PART);
        return panel.style().equals("gothic") || part != Part.DADO && part != Part.EXTRA;
    }

    static boolean canToggle(BlockState state, Direction face, boolean sneaking, ItemStack main, ItemStack off) {
        return hasVeneer(state) && face.getAxis() == state.get(FACING).getAxis()
                && sneaking && main.isEmpty() && off.isEmpty();
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
                              Hand hand, BlockHitResult hit) {
        if (!canToggle(state, hit.getSide(), player.isSneaking(), player.getMainHandStack(), player.getOffHandStack())) {
            return ActionResult.PASS;
        }
        if (world.isClient) return ActionResult.SUCCESS;
        BlockPos other = partner(world, pos, state);
        if (player.isSpectator() || !player.canModifyBlocks() || !world.canPlayerModifyAt(player, pos)
                || other != null && !world.canPlayerModifyAt(player, other)) return ActionResult.FAIL;
        var changed = state.cycle(INLAY);
        if (!world.setBlockState(pos, changed, Block.NOTIFY_ALL)) return ActionResult.FAIL;
        player.sendMessage(Text.translatable(inlay(changed) ? "oikos.inlay.on" : "oikos.inlay.off"), true);
        return ActionResult.CONSUME;
    }
}
