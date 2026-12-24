package com.oliver.oikos;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.pathing.NavigationType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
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

/** A connected panel retracts into its perimeter. Only OPEN and FACING are saved. */
public final class BookshelfDoorBlock extends BookshelfBlock {
    public static final BooleanProperty OPEN = Properties.OPEN;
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
        setDefaultState(getDefaultState().with(OPEN, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        super.appendProperties(builder);
        builder.add(OPEN);
    }

    public boolean matches(Block block) {
        return shelf == block;
    }

    public static boolean isOpen(BlockState state) {
        return state != null && state.getBlock() instanceof BookshelfDoorBlock && state.get(OPEN);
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

    // The frame is the collision surface. The two small pulls are separately targetable.
    private record Frame(VoxelShape collision, VoxelShape outline) {}

    private static Frame[][] frames() {
        var frames = new Frame[4][16];
        var top = VoxelShapes.cuboid(0, 61 / 64.0, 0, 1, 1, 1);
        var bottom = VoxelShapes.cuboid(0, 0, 0, 1, 3 / 64.0, 1);
        for (Direction front : new Direction[]{Direction.NORTH, Direction.EAST}) {
            boolean ns = front == Direction.NORTH;
            var low = part(ns, 0, 0, 0, 3, 64, 64);
            var high = part(ns, 61, 0, 0, 64, 64, 64);
            var pulls = VoxelShapes.union(part(ns, 3, 49, 0, 5.5, 59.5, 1.75),
                    part(ns, 3, 49, 62.25, 5.5, 59.5, 64));
            for (int mask = 0; mask <= ALL; mask++) {
                var shape = VoxelShapes.union(
                        (mask & LEFT) != 0 ? high : VoxelShapes.empty(),
                        (mask & RIGHT) != 0 ? low : VoxelShapes.empty(),
                        (mask & TOP) != 0 ? top : VoxelShapes.empty(),
                        (mask & BOTTOM) != 0 ? bottom : VoxelShapes.empty());
                boolean handle = (mask & (RIGHT | BOTTOM)) == (RIGHT | BOTTOM);
                var frame = new Frame(shape, handle ? VoxelShapes.union(shape, pulls) : shape);
                frames[front.getHorizontal()][mask] = frame;
                // Reversing a block swaps its local left and right, keeping the physical jamb fixed.
                int reverse = (mask & (TOP | BOTTOM)) | (mask & LEFT) << 1 | (mask & RIGHT) >> 1;
                frames[front.getOpposite().getHorizontal()][reverse] = frame;
            }
        }
        return frames;
    }

    private static VoxelShape part(boolean ns, double x, double y, double z, double x2, double y2, double z2) {
        return ns ? VoxelShapes.cuboid(x / 64, y / 64, z / 64, x2 / 64, y2 / 64, z2 / 64)
                : VoxelShapes.cuboid(z / 64, y / 64, x / 64, z2 / 64, y2 / 64, x2 / 64);
    }

    private static Frame frame(BlockState state, BlockView world, BlockPos pos) {
        return FRAMES[state.get(FACING).getHorizontal()][frameMask(state, world, pos)];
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
        return state.get(OPEN) ? frame(state, world, pos).collision : super.getCullingShape(state, world, pos);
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

    private record Cell(BlockPos pos, BlockState before) {}

    static boolean togglePanel(PanelAccess world, BlockPos pos) {
        if (!world.inBounds(pos) || !world.loaded(pos)) return false;
        BlockState start = world.state(pos);
        if (start == null || !(start.getBlock() instanceof BookshelfDoorBlock)) return false;
        boolean opening = !start.get(OPEN);
        Direction left = start.get(FACING).rotateYClockwise();
        Direction[] plane = {Direction.UP, Direction.DOWN, left, left.getOpposite()};
        var seen = new LongOpenHashSet();
        var panel = new ArrayList<Cell>();
        seen.add(pos.asLong());
        panel.add(new Cell(pos.toImmutable(), start));

        // The growing list is also the traversal queue. An unloaded edge could hide
        // more of the same door, so preflight every reachable cell before writing.
        var probe = new BlockPos.Mutable();
        for (int i = 0; i < panel.size(); i++) {
            Cell cell = panel.get(i);
            if (!world.mayModify(cell.pos) || (!opening && world.occupied(cell.pos))) return false;
            for (Direction side : plane) {
                probe.set(cell.pos, side);
                if (!world.inBounds(probe) || !seen.add(probe.asLong())) continue;
                if (!world.loaded(probe)) return false;
                var state = world.state(probe);
                if (samePanel(start, state)) panel.add(new Cell(probe.toImmutable(), state));
            }
        }

        for (int i = 0; i < panel.size(); i++) {
            Cell cell = panel.get(i);
            if (cell.before.get(OPEN) == opening) continue;
            if (world.state(cell.pos) == cell.before && world.set(cell.pos, cell.before.with(OPEN, opening))) {
                continue;
            }
            // A neighbour update or write refusal must not leave half a panel toggled.
            // Only undo our own writes, preserving unrelated replacements.
            for (int j = i - 1; j >= 0; j--) {
                Cell old = panel.get(j);
                if (old.before.get(OPEN) != opening && world.state(old.pos) == old.before.with(OPEN, opening)) {
                    world.set(old.pos, old.before);
                }
            }
            return false;
        }
        return true;
    }
}
