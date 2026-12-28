package com.oliver.oikos;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A momentary action avoids a stale on/off indication when several switches share a lamp. */
public final class SwitchBlock extends HorizontalFacingBlock implements BlockEntityProvider {
    public static final BooleanProperty PRESSED = Properties.POWERED;

    // Wood at the centre of the field in panelling/design.cjs and gothic.cjs.
    // A plate spans the raised tracery where it crosses the mounting point.
    private enum Seat {
        MODERN(8.2f), GEORGIAN(4.03f), GEORGIAN_BASE(4.25f),
        LANCET(3.31f), QUATREFOIL(3.68f), RIB(3.82f), LOZENGE(5.51f);

        final float texels;
        Seat(float texels) { this.texels = texels; }

        int index(int layers, boolean growingFace) {
            return ordinal() * 16 + (growingFace ? 8 : 0) + layers;
        }
    }

    // Slot zero is an ordinary wall. The remaining slots cover both faces
    // of every thickness, including relief on the anchored face.
    private static final float[] INSETS = new float[1 + 16 * Seat.values().length];
    static {
        for (Seat seat : Seat.values()) for (int layers = 1; layers <= 8; layers++) {
            float recess = PanellingBlock.recess(seat.texels / 64, layers, false);
            INSETS[seat.index(layers, false)] = recess;
            INSETS[seat.index(layers, true)] = recess + (8 - layers) / 8f;
        }
    }

    private final String style;
    private final VoxelShape[][] outlines = new VoxelShape[4][INSETS.length];

    public SwitchBlock(Settings settings, String style) {
        super(settings.noCollision().nonOpaque().dynamicBounds().pistonBehavior(PistonBehavior.BLOCK));
        this.style = style;
        setDefaultState(getDefaultState().with(FACING, Direction.NORTH).with(PRESSED, false));
        boolean gothic = style.equals("gothic"), rocker = style.equals("modern");
        double width = (gothic ? 8 : 6.25) / 64;
        double height = (rocker ? 7 : gothic ? 8 : 6.25) / 64;
        double depth = (rocker ? 4 : 8) / 64.0;
        for (var front : Direction.Type.HORIZONTAL) {
            int dx = front.getOffsetX(), dz = front.getOffsetZ();
            var side = outlines[front.getHorizontal()];
            for (int i = 0; i < side.length; i++) {
                double centre = (depth - 1) / 2 - INSETS[i];
                double x = .5 + dx * centre, z = .5 + dz * centre;
                double rx = dx == 0 ? width : depth / 2, rz = dz == 0 ? width : depth / 2;
                side[i] = VoxelShapes.cuboid(x-rx, .5-height, z-rz, x+rx, .5+height, z+rz);
            }
        }
    }

    public String style() { return style; }
    public String path() { return style + "_light_switch"; }

    @Override
    public SwitchBlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new SwitchBlockEntity(pos, state);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, PRESSED);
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
    @Nullable
    public BlockState getPlacementState(ItemPlacementContext context) {
        var side = context.getSide();
        return side.getAxis().isHorizontal() ? getDefaultState().with(FACING, side) : null;
    }

    @Override
    public boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        var face = state.get(FACING);
        var support = pos.offset(face.getOpposite());
        return PictureLightBlock.supports(world.getBlockState(support), world, support, face);
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction side, BlockState neighbour,
                                                WorldAccess world, BlockPos pos, BlockPos neighbourPos) {
        return side == state.get(FACING).getOpposite() && !PictureLightBlock.supports(neighbour, world, neighbourPos, state.get(FACING))
                ? Blocks.AIR.getDefaultState() : state;
    }

    private int mount(BlockView world, BlockPos pos, Direction front) {
        var wall = world.getBlockState(pos.offset(front.getOpposite()));
        if (!(wall.getBlock() instanceof PanellingBlock panel)
                || wall.get(FACING).getAxis() != front.getAxis()) return 0;
        var part = wall.get(PanellingBlock.PART);
        var seat = switch (panel.style()) {
            case "georgian" -> part == PanellingBlock.Part.DADO || part == PanellingBlock.Part.EXTRA
                    ? Seat.GEORGIAN_BASE : Seat.GEORGIAN;
            case "gothic" -> switch (part) {
                // Only the wide points of the cross reach the flanking ribs.
                case DADO, EXTRA -> style.equals("gothic") ? Seat.RIB : Seat.LOZENGE;
                case TOP, CROWN -> Seat.QUATREFOIL;
                case SINGLE -> style.equals("modern") ? Seat.LANCET : Seat.QUATREFOIL;
                case BOTTOM, MIDDLE -> Seat.LANCET;
            };
            default -> Seat.MODERN;
        };
        return seat.index(wall.get(PanellingBlock.LAYERS), wall.get(FACING) == front);
    }

    float inset(BlockView world, BlockPos pos, Direction front) {
        return INSETS[mount(world, pos, front)];
    }

    @Override
    public boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
        return state.getFluidState().isEmpty();
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        var face = state.get(FACING);
        return outlines[face.getHorizontal()][mount(world, pos, face)];
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player,
                              Hand hand, BlockHitResult hit) {
        if (player.getStackInHand(hand).isOf(Items.DEBUG_STICK)) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        if (!(player instanceof ServerPlayerEntity server) || player.isSpectator()
                || !player.canModifyBlocks() || !world.canPlayerModifyAt(player, pos)) return ActionResult.FAIL;
        if (player.isSneaking()) {
            SwitchNetwork.open(server, SwitchNetwork.PLACED, pos);
        } else if (SwitchNetwork.toggle(server, pos)) {
            world.setBlockState(pos, state.with(PRESSED, true), Block.NOTIFY_LISTENERS);
            world.scheduleBlockTick(pos, this, 4);
            world.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, .3f, .82f);
        }
        return ActionResult.CONSUME;
    }

    @Override
    public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        world.setBlockState(pos, state.with(PRESSED, false), Block.NOTIFY_LISTENERS);
    }

    @Override
    public List<ItemStack> getDroppedStacks(BlockState state, LootContextParameterSet.Builder builder) {
        var drops = super.getDroppedStacks(state, builder);
        if (builder.getOptional(LootContextParameters.BLOCK_ENTITY) instanceof SwitchBlockEntity plate
                && plate.data() != null) {
            for (var stack : drops) if (stack.isOf(asItem())) plate.data().write(stack);
        }
        return drops;
    }
}
