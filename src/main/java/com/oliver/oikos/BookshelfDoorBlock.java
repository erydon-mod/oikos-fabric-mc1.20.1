package com.oliver.oikos;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.pathing.NavigationType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

import java.util.ArrayList;

/** A connected panel keeps its placement side and can be operated from either room. */
public final class BookshelfDoorBlock extends BookshelfBlock {
    public static final BooleanProperty OPEN = Properties.OPEN;
    public static final BooleanProperty SWING_BACK = BooleanProperty.of("swing_back");
    public static final int LEFT = 1, RIGHT = 2, TOP = 4, BOTTOM = 8;
    private static final int ALL = LEFT | RIGHT | TOP | BOTTOM;
    private static final Frame[][] FRAMES = frames();
    private static final ThreadLocal<BlockPos.Mutable> FRAME_PROBE = ThreadLocal.withInitial(BlockPos.Mutable::new);
    private final BookshelfBlock shelf;

    public BookshelfDoorBlock(Settings settings) {
        this(settings, null);
    }

    public BookshelfDoorBlock(Settings settings, BookshelfBlock shelf) {
        // Vanilla's neighbouring face cache is keyed by the two states and direction
        // alone. Never let a position-dependent frame hide a neighbouring block.
        super(settings.dynamicBounds().nonOpaque()
                .solidBlock((state, world, pos) -> !state.get(OPEN))
                .suffocates((state, world, pos) -> !state.get(OPEN))
                .blockVision((state, world, pos) -> !state.get(OPEN))
                .allowsSpawning((state, world, pos, type) -> !state.get(OPEN)));
        this.shelf = shelf;
        setDefaultState(getDefaultState().with(OPEN, false).with(SWING_BACK, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(OPEN, SWING_BACK);
    }

    public boolean matches(Block block) {
        return shelf == block;
    }

    public static boolean isOpen(BlockState state) {
        return state != null && state.getBlock() instanceof BookshelfDoorBlock && state.get(OPEN);
    }

    public static Direction openingSide(BlockState state) {
        Direction front = state.get(FACING);
        return state.get(SWING_BACK) ? front.getOpposite() : front;
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        return alignPlacement(super.getPlacementState(context), context.getWorld(), context.getBlockPos());
    }

    static BlockState alignPlacement(BlockState placed, BlockView world, BlockPos pos) {
        Direction left = placed.get(FACING).rotateYClockwise();
        var probe = new BlockPos.Mutable();
        for (Direction side : new Direction[]{Direction.DOWN, Direction.UP, left, left.getOpposite()}) {
            probe.set(pos, side);
            if (world instanceof World level && (!level.isInBuildLimit(probe) || !level.isChunkLoaded(probe))) continue;
            BlockState neighbour = world.getBlockState(probe);
            if (samePanel(placed, neighbour)) return placed.with(FACING, neighbour.get(FACING));
        }
        return placed;
    }

    public static boolean samePanel(BlockState a, BlockState b) {
        return a != null && b != null && a.getBlock() instanceof BookshelfDoorBlock && b.isOf(a.getBlock())
                && a.get(FACING).getAxis() == b.get(FACING).getAxis();
    }

    /** Frame bits are relative to the chosen front, even for a reversed neighbour. */
    public static int frameMask(BlockState state, BlockView world, BlockPos pos) {
        if (world == null || pos == null) return ALL;
        Direction left = state.get(FACING).rotateYClockwise();
        var probe = FRAME_PROBE.get();
        int mask = ALL;
        if (continues(state, world, probe.set(pos, left))) mask &= ~LEFT;
        if (continues(state, world, probe.set(pos, left.getOpposite()))) mask &= ~RIGHT;
        if (continues(state, world, probe.set(pos, Direction.UP))) mask &= ~TOP;
        if (continues(state, world, probe.set(pos, Direction.DOWN))) mask &= ~BOTTOM;
        return mask;
    }

    private static boolean continues(BlockState state, BlockView world, BlockPos pos) {
        if (world instanceof World level && (!level.isInBuildLimit(pos) || !level.isChunkLoaded(pos))) return false;
        BlockState neighbour = world.getBlockState(pos);
        return samePanel(state, neighbour) && state.get(OPEN).equals(neighbour.get(OPEN));
    }

    private record Frame(VoxelShape casing, VoxelShape collision, VoxelShape outline) {}

    private static int reversed(int mask) {
        return (mask & (TOP | BOTTOM)) | (mask & LEFT) << 1 | (mask & RIGHT) >> 1;
    }

    private static Frame[][] frames() {
        var frames = new Frame[4][16];
        var top = VoxelShapes.cuboid(0, 61 / 64.0, 0, 1, 1, 1);
        var bottom = VoxelShapes.cuboid(0, 0, 0, 1, 3 / 64.0, 1);
        // 1.20.1 accepts an interaction at most one block from the owning cell's
        // centre on each axis. Projected tips beyond that still block movement.
        var reach = VoxelShapes.cuboid(-0.5, 0, -0.5, 1.5, 1, 1.5);
        for (Direction front : new Direction[]{Direction.NORTH, Direction.EAST}) {
            boolean ns = front == Direction.NORTH;
            var low = part(ns, 0, 0, 0, 3, 64, 64);
            var high = part(ns, 61, 0, 0, 64, 64, 64);
            var outward = leaves(front);
            var inward = leaves(front.getOpposite());
            for (int mask = 0; mask <= ALL; mask++) {
                var shape = VoxelShapes.union(
                        (mask & LEFT) != 0 ? high : VoxelShapes.empty(),
                        (mask & RIGHT) != 0 ? low : VoxelShapes.empty(),
                        (mask & TOP) != 0 ? top : VoxelShapes.empty(),
                        (mask & BOTTOM) != 0 ? bottom : VoxelShapes.empty());
                int jambs = mask & (LEFT | RIGHT);
                frames[front.getHorizontal()][mask] = withLeaves(shape, outward[jambs], reach);
                // Reversing a block swaps its local left and right, keeping the physical jamb fixed.
                frames[front.getOpposite().getHorizontal()][reversed(mask)] =
                        withLeaves(shape, inward[jambs], reach);
            }
        }
        return frames;
    }

    private static Frame withLeaves(VoxelShape casing, VoxelShape leaves, VoxelShape reach) {
        if (leaves.isEmpty()) return new Frame(casing, casing, casing);
        var collision = VoxelShapes.combine(casing, leaves, BooleanBiFunction.OR);
        var target = VoxelShapes.combine(leaves, reach, BooleanBiFunction.AND);
        return new Frame(casing, collision, VoxelShapes.combine(casing, target, BooleanBiFunction.OR));
    }

    // The table uses the same physical jambs for either swing. On north/east
    // facing cabinets LEFT is at high X/Z and RIGHT is at low X/Z.
    private static VoxelShape[] leaves(Direction side) {
        return new VoxelShape[]{
                VoxelShapes.empty(), leaf(side, false, DoorSwing.WIDE), leaf(side, true, DoorSwing.WIDE),
                // Both jambs in one cell put the single leaf on the left of the fixed front.
                leaf(side, side == Direction.SOUTH || side == Direction.WEST, DoorSwing.NARROW)
        };
    }

    private static VoxelShape leaf(Direction side, boolean low, DoorSwing swing) {
        boolean ns = side.getAxis() == Direction.Axis.Z;
        boolean positive = side == Direction.EAST || side == Direction.SOUTH;
        if (swing == DoorSwing.NARROW) {
            // A 90-degree leaf sits completely outside the passage, flush with the jamb.
            double x = low ? 3 / 64.0 - DoorSwing.DEPTH : 61 / 64.0;
            double z = positive ? 1 : -swing.width;
            return ns ? VoxelShapes.cuboid(x, 0, z, x + DoorSwing.DEPTH, 1, z + swing.width)
                    : VoxelShapes.cuboid(z, 0, x, z + swing.width, 1, x + DoorSwing.DEPTH);
        }
        double end = swing.width * swing.sin + DoorSwing.DEPTH * swing.cos;
        var shape = VoxelShapes.empty();
        // Intersect the rotated rectangle with 1/16-block strips parallel to the
        // wall. The extrema of across = cos*s - sin*t occur at maximum t and s.
        for (double d0 = 0; d0 < end; d0 += 1 / 16.0) {
            double d1 = Math.min(d0 + 1 / 16.0, end);
            double tMax = Math.min(DoorSwing.DEPTH, d1 / swing.cos);
            double sMax = Math.min(swing.width, d1 / swing.sin);
            double sMin = Math.max(0, (d0 - tMax * swing.cos) / swing.sin);
            double tMin = Math.max(0, (d0 - sMax * swing.sin) / swing.cos);
            double a = 3 / 64.0 + swing.cos * sMin - swing.sin * tMax;
            double b = 3 / 64.0 + swing.cos * sMax - swing.sin * tMin;
            double x0 = low ? a : 1 - b, x1 = low ? b : 1 - a;
            double z0 = positive ? 1 + d0 : -d1, z1 = positive ? 1 + d1 : -d0;
            var strip = ns ? VoxelShapes.cuboid(x0, 0, z0, x1, 1, z1)
                    : VoxelShapes.cuboid(z0, 0, x0, z1, 1, x1);
            shape = VoxelShapes.combine(shape, strip, BooleanBiFunction.OR);
        }
        return shape;
    }

    private static VoxelShape part(boolean ns, double x, double y, double z, double x2, double y2, double z2) {
        return ns ? VoxelShapes.cuboid(x / 64, y / 64, z / 64, x2 / 64, y2 / 64, z2 / 64)
                : VoxelShapes.cuboid(z / 64, y / 64, x / 64, z2 / 64, y2 / 64, x2 / 64);
    }

    private static Frame frame(BlockState state, BlockView world, BlockPos pos) {
        int mask = frameMask(state, world, pos);
        if (state.get(SWING_BACK)) mask = reversed(mask);
        return FRAMES[openingSide(state).getHorizontal()][mask];
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(OPEN) ? frame(state, world, pos).outline : VoxelShapes.fullCube();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(OPEN) ? frame(state, world, pos).collision : VoxelShapes.fullCube();
    }

    @Override
    public VoxelShape getCullingShape(BlockState state, BlockView world, BlockPos pos) {
        return state.get(OPEN) ? frame(state, world, pos).casing : super.getCullingShape(state, world, pos);
    }

    @Override
    public boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
        return state.get(OPEN);
    }

    @Override
    public int getOpacity(BlockState state, BlockView world, BlockPos pos) {
        return state.get(OPEN) ? 0 : world.getMaxLightLevel();
    }

    @Override
    public float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) {
        return state.get(OPEN) ? 1.0f : 0.2f;
    }

    @Override
    public boolean canPathfindThrough(BlockState state, BlockView world, BlockPos pos, NavigationType type) {
        return state.get(OPEN) && type != NavigationType.WATER;
    }

    @Override
    public boolean canMobSpawnInside(BlockState state) {
        return state.get(OPEN);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
                              Hand hand, BlockHitResult hit) {
        if (player.isSneaking() && player.getStackInHand(hand).getItem() instanceof BlockItem) {
            return ActionResult.PASS;
        }
        if (world.isClient) return ActionResult.SUCCESS;
        if (!player.canModifyBlocks() || !togglePanel(new ServerPanel(world, player), pos)) {
            return ActionResult.FAIL;
        }
        boolean opening = !state.get(OPEN);
        world.playSound(null, pos, opening ? SoundEvents.BLOCK_WOODEN_DOOR_OPEN : SoundEvents.BLOCK_WOODEN_DOOR_CLOSE,
                SoundCategory.BLOCKS, 1.0f, 1.0f);
        world.emitGameEvent(player, opening ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        return ActionResult.CONSUME;
    }

    interface PanelAccess {
        boolean inBounds(BlockPos pos);
        boolean loaded(BlockPos pos);
        BlockState state(BlockPos pos);
        boolean mayModify(BlockPos pos);
        boolean occupied(BlockPos pos);
        boolean set(BlockPos pos, BlockState state);
    }

    private record ServerPanel(World world, PlayerEntity player) implements PanelAccess {
        public boolean inBounds(BlockPos pos) { return world.isInBuildLimit(pos); }
        public boolean loaded(BlockPos pos) { return world.isChunkLoaded(pos); }
        public BlockState state(BlockPos pos) { return world.getBlockState(pos); }
        public boolean mayModify(BlockPos pos) { return world.canPlayerModifyAt(player, pos); }

        public boolean occupied(BlockPos pos) {
            return !world.getEntitiesByClass(LivingEntity.class, new Box(pos),
                    entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
        }

        public boolean set(BlockPos pos, BlockState state) {
            return world.setBlockState(pos, state, Block.NOTIFY_ALL);
        }
    }

    private record Cell(BlockPos pos, BlockState before) {
        BlockState after(boolean opening, Direction swing) {
            return before.with(OPEN, opening).with(SWING_BACK, opening && before.get(FACING) != swing);
        }
    }

    static boolean togglePanel(PanelAccess world, BlockPos pos) {
        if (!world.inBounds(pos) || !world.loaded(pos)) return false;
        BlockState start = world.state(pos);
        if (start == null || !(start.getBlock() instanceof BookshelfDoorBlock)) return false;
        boolean opening = !start.get(OPEN);
        Direction front = start.get(FACING);
        Direction left = front.rotateYClockwise();
        Direction[] plane = {Direction.UP, Direction.DOWN, left, left.getOpposite()};
        var seen = new LongOpenHashSet();
        var panel = new ArrayList<Cell>();
        seen.add(pos.asLong());
        Cell anchor = new Cell(pos.toImmutable(), start);
        panel.add(anchor);

        // The growing list is also the traversal queue. An unloaded edge could hide
        // more of the same door, so preflight every reachable cell before writing.
        var probe = new BlockPos.Mutable();
        for (int i = 0; i < panel.size(); i++) {
            Cell cell = panel.get(i);
            // Old saves and pasted panels can mix facings. Pick a stable bottom
            // corner (Y, then Z, then X) regardless of which piece was clicked.
            if (cell.pos.compareTo(anchor.pos) < 0) anchor = cell;
            if (!world.mayModify(cell.pos) || (!opening && world.occupied(cell.pos))) return false;
            for (Direction side : plane) {
                probe.set(cell.pos, side);
                if (!world.inBounds(probe) || !seen.add(probe.asLong())) continue;
                if (!world.loaded(probe)) return false;
                var state = world.state(probe);
                if (samePanel(start, state)) panel.add(new Cell(probe.toImmutable(), state));
            }
        }

        Direction swing = anchor.before.get(FACING);
        for (int i = 0; i < panel.size(); i++) {
            Cell cell = panel.get(i);
            BlockState after = cell.after(opening, swing);
            if (world.loaded(cell.pos) && world.state(cell.pos) == cell.before
                    && (cell.before == after || world.set(cell.pos, after))) {
                continue;
            }
            // A neighbour update or write refusal must not leave half a panel toggled.
            // Only undo our own writes, preserving unrelated replacements.
            for (int j = i - 1; j >= 0; j--) {
                Cell old = panel.get(j);
                BlockState written = old.after(opening, swing);
                if (old.before != written && world.loaded(old.pos) && world.state(old.pos) == written) {
                    world.set(old.pos, old.before);
                }
            }
            return false;
        }
        return true;
    }
}
